package dev.ironlog.identity;

import dev.ironlog.shared.Logs;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Direitos do titular: exportação dos próprios dados e exclusão da conta.
 * A identidade vem só da sessão; nenhum identificador é aceito do cliente.
 */
@RestController
class AccountController {
    private static final Logger log = LoggerFactory.getLogger(AccountController.class);
    private static final String DEMO_EMAIL = "demo@ironlog.dev";

    record DeleteAccount(@NotBlank @Size(max = 128) String password) {}

    private final AppUserRepository users;
    private final JdbcClient db;
    private final PasswordEncoder encoder;
    private final boolean demoEnabled;

    AccountController(AppUserRepository users, JdbcClient db, PasswordEncoder encoder,
            @Value("${demo.enabled:false}") boolean demoEnabled) {
        this.users = users;
        this.db = db;
        this.encoder = encoder;
        this.demoEnabled = demoEnabled;
    }

    @GetMapping("/api/account/export")
    Map<String, Object> export(Principal principal) {
        var user = users.findByEmail(principal.getName()).orElseThrow();
        var id = user.getId();
        var data = new LinkedHashMap<String, Object>();
        data.put("exportedAt", Instant.now().toString());
        data.put("account", Map.of("email", user.getEmail(), "timezone", user.getTimezone()));
        // A senha (nem o hash) e os bytes da foto nunca entram na exportação.
        data.put("profile", rows("select name, total_xp, joined_at from player_profile where user_id = ?", id));
        data.put("photo", rows("select mime_type from profile_photo where user_id = ?", id));
        data.put("availability", rows("select valid_from, weekday, kind, activities from availability where user_id = ? order by valid_from, weekday", id));
        data.put("missions", rows("select * from mission where user_id = ? order by planned_date", id));
        data.put("missionHistory", rows("select h.* from mission_history h join mission m on m.id = h.mission_id where m.user_id = ? order by h.at", id));
        data.put("trainingSessions", rows("select * from training_session where user_id = ? order by performed_at", id));
        data.put("exerciseSets", rows("select s.* from exercise_set s join training_session t on t.id = s.session_id where t.user_id = ?", id));
        data.put("assessments", rows("select test_code, value, assessed_at, created_at from attribute_assessment where user_id = ? order by assessed_at", id));
        data.put("challenges", rows("select * from challenge where user_id = ? order by starts_at", id));
        data.put("xpTransactions", rows("select amount, kind, category, reference_date, reason, created_at from xp_transaction where user_id = ? order by created_at", id));
        data.put("achievements", rows("select code, earned_at from user_achievement where user_id = ? order by earned_at", id));
        data.put("suggestionDismissals", rows("select planned_date, category from suggestion_dismissal where user_id = ?", id));
        data.put("challengeSuggestionDismissals", rows("select kind, dismissed_at from challenge_suggestion_dismissal where user_id = ?", id));
        data.put("messageDeliveries", rows("select template_id, shown_at from message_delivery where user_id = ? order by shown_at", id));
        log.info("account.exported user={}", Logs.mask(user.getEmail()));
        return data;
    }

    @DeleteMapping("/api/account")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void delete(@Valid @RequestBody DeleteAccount body, Principal principal, HttpServletRequest req) {
        var user = users.findByEmail(principal.getName()).orElseThrow();
        if (demoEnabled && DEMO_EMAIL.equals(user.getEmail())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A conta de demonstração não pode ser excluída.");
        }
        if (!encoder.matches(body.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Senha incorreta.");
        }
        // Sessões primeiro; apagar a conta leva todos os dados dela (on delete cascade).
        db.sql("delete from spring_session where principal_name = ?").param(user.getEmail()).update();
        db.sql("delete from app_user where id = ?").param(user.getId()).update();
        var session = req.getSession(false);
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext();
        log.info("account.deleted user={}", Logs.mask(user.getEmail()));
    }

    private List<Map<String, Object>> rows(String sql, UUID userId) {
        return db.sql(sql).param(userId).query().listOfRows().stream()
            .map(row -> {
                Map<String, Object> clean = new LinkedHashMap<>();
                row.forEach((key, value) -> {
                    if (!"user_id".equals(key)) clean.put(key, printable(value));
                });
                return clean;
            })
            .toList();
    }

    private static Object printable(Object value) {
        if (value == null || value instanceof Number || value instanceof Boolean) return value;
        if (value instanceof byte[]) return "[conteúdo binário omitido]";
        return value.toString();
    }
}
