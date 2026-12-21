package dev.ironlog.identity;

import dev.ironlog.player.PlayerProfileRepository;
import java.security.Principal;
import org.springframework.web.bind.annotation.*;

@RestController
class MeController {
    record Me(String email, String timezone, String name, long totalXp, java.time.Instant joinedAt) {}

    private final AppUserRepository users;
    private final PlayerProfileRepository profiles;

    MeController(AppUserRepository users, PlayerProfileRepository profiles) {
        this.users = users; this.profiles = profiles;
    }

    // A identidade vem só da sessão: nenhum id é aceito do cliente.
    @GetMapping("/api/me")
    Me me(Principal principal) {
        var u = users.findByEmail(principal.getName()).orElseThrow();
        var p = profiles.findById(u.getId()).orElseThrow();
        return new Me(u.getEmail(), u.getTimezone(), p.getName(), p.getTotalXp(), p.getJoinedAt());
    }
}
