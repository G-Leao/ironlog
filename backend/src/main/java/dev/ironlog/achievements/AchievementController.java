package dev.ironlog.achievements;

import dev.ironlog.achievements.AchievementService.Item;
import dev.ironlog.identity.AppUserRepository;
import java.security.Principal;
import java.time.ZoneId;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
class AchievementController {
    private final AppUserRepository users;
    private final AchievementService achievements;
    AchievementController(AppUserRepository users, AchievementService achievements) { this.users = users; this.achievements = achievements; }

    @GetMapping("/api/achievements")
    List<Item> list(Principal p) {
        var u = users.findByEmail(p.getName()).orElseThrow();
        return achievements.list(u.getId(), ZoneId.of(u.getTimezone()));
    }
}
