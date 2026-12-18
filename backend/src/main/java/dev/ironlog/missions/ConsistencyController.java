package dev.ironlog.missions;

import dev.ironlog.identity.AppUserRepository;
import java.security.Principal;
import java.time.*;
import org.springframework.web.bind.annotation.*;

@RestController
class ConsistencyController {
    record Window(int fulfilled, int missed, Integer rate) {}
    record Result(Window week, Window month) {}

    private final AppUserRepository users;
    private final MissionService missions;
    ConsistencyController(AppUserRepository users, MissionService missions) { this.users = users; this.missions = missions; }

    @GetMapping("/api/consistency")
    Result get(Principal p) {
        var u = users.findByEmail(p.getName()).orElseThrow();
        var zone = ZoneId.of(u.getTimezone());
        var today = LocalDate.now(zone);
        return new Result(window(u.getId(), zone, today.minusDays(6), today), window(u.getId(), zone, today.minusDays(29), today));
    }

    private Window window(java.util.UUID user, ZoneId zone, LocalDate from, LocalDate to) {
        var c = missions.commitments(user, zone, from, to);
        int total = c.fulfilled() + c.missed();
        return new Window(c.fulfilled(), c.missed(), total == 0 ? null : (int) Math.floor(100.0 * c.fulfilled() / total));
    }
}
