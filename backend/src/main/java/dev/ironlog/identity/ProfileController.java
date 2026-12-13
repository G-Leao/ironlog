package dev.ironlog.identity;

import dev.ironlog.player.PlayerProfileRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
class ProfileController {
    record ProfileUpdate(@NotBlank @Size(max = 80) String name, @NotBlank String timezone) {}

    private final AppUserRepository users;
    private final PlayerProfileRepository profiles;

    ProfileController(AppUserRepository users, PlayerProfileRepository profiles) {
        this.users = users; this.profiles = profiles;
    }

    @PutMapping("/api/profile")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void update(@Valid @RequestBody ProfileUpdate body, Principal principal) {
        var user = users.findByEmail(principal.getName()).orElseThrow();
        user.changeTimezone(ZoneId.of(body.timezone()).getId());
        profiles.findById(user.getId()).orElseThrow().rename(body.name().strip());
    }
}
