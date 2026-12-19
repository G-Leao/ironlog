package dev.ironlog.identity;

import dev.ironlog.player.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.ZoneId;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
class RegistrationController {
    private static final Logger log = LoggerFactory.getLogger(RegistrationController.class);
    record Registration(@NotBlank @Email @Size(max = 254) String email,
                        @NotNull @Size(min = 10, max = 128) String password,
                        @NotBlank @Size(max = 80) String name,
                        @NotBlank String timezone) {}

    private final AppUserRepository users;
    private final PlayerProfileRepository profiles;
    private final PasswordEncoder encoder;

    RegistrationController(AppUserRepository users, PlayerProfileRepository profiles, PasswordEncoder encoder) {
        this.users = users; this.profiles = profiles; this.encoder = encoder;
    }

    @PostMapping("/api/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    void register(@Valid @RequestBody Registration r) {
        var user = users.saveAndFlush(new AppUser(r.email().toLowerCase(Locale.ROOT),
            encoder.encode(r.password()), ZoneId.of(r.timezone()).getId()));
        profiles.save(new PlayerProfile(user.getId(), r.name().strip()));
        log.info("auth.registered user={}", user.getId());
    }
}
