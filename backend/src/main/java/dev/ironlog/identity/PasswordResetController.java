package dev.ironlog.identity;

import dev.ironlog.shared.Logs;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth/password")
class PasswordResetController {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetController.class);
    record Forgot(@NotBlank @Email String email) {}
    record Reset(@NotBlank String token, @NotNull @Size(min = 10, max = 128) String password) {}

    private final AppUserRepository users;
    private final JdbcClient db;
    private final PasswordEncoder encoder;
    private final JavaMailSender mail;
    private final LoginAttempts attempts;
    private final String appUrl, from;

    PasswordResetController(AppUserRepository users, JdbcClient db, PasswordEncoder encoder,
            JavaMailSender mail, LoginAttempts attempts,
            @Value("${APP_URL:http://localhost:5173}") String appUrl,
            @Value("${MAIL_FROM:nao-responda@ironlog.local}") String from) {
        this.users = users; this.db = db; this.encoder = encoder; this.mail = mail;
        this.attempts = attempts; this.appUrl = appUrl; this.from = from;
    }

    // Sempre 202: a resposta não revela se o e-mail existe.
    @PostMapping("/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void forgot(@Valid @RequestBody Forgot body, HttpServletRequest req) {
        var email = body.email().toLowerCase(Locale.ROOT);
        if (!attempts.tryAcquire("reset|" + req.getRemoteAddr() + "|" + email)) return;
        users.findByEmail(email).ifPresent(user -> {
            db.sql("delete from password_reset_token where user_id = ? and expires_at < now()").param(user.getId()).update();
            var bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
            var token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            db.sql("insert into password_reset_token values (?, ?, now() + interval '30 minutes')")
                .params(hash(token), user.getId()).update();

            log.info("auth.reset.requested user={}", Logs.mask(email));
            var msg = new SimpleMailMessage();
            msg.setFrom(from);
            msg.setTo(email);
            msg.setSubject("IRON.LOG: redefinição de senha");
            msg.setText("Redefina sua senha em até 30 minutos:\n" + appUrl + "/redefinir-senha#token=" + token);
            Thread.startVirtualThread(() -> {
                try { mail.send(msg); }
                catch (Exception e) {
                    LoggerFactory.getLogger(PasswordResetController.class)
                        .error("Falha ao enviar e-mail de redefinição: {}", e.getClass().getSimpleName());
                }
            });
        });
    }

    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void reset(@Valid @RequestBody Reset body) {
        var userId = db.sql("delete from password_reset_token where token_hash = ? and expires_at > now() returning user_id")
            .param(hash(body.token())).query(UUID.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link inválido ou expirado."));
        var user = users.findById(userId).orElseThrow();
        user.changePassword(encoder.encode(body.password()));
        db.sql("delete from password_reset_token where user_id = ?").param(userId).update();
        db.sql("delete from spring_session where principal_name = ?").param(user.getEmail()).update();
        log.info("auth.reset.completed user={}", Logs.mask(user.getEmail()));
    }

    private static String hash(String token) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
