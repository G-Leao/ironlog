package dev.ironlog.progression;

import dev.ironlog.identity.AppUserRepository;
import java.security.Principal;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

@RestController
class ProgressionController {
    record Entry(int amount, String reason, Instant createdAt) {}
    record Progression(long totalXp, int level, String rank, long levelStartXp, long nextLevelXp, List<Entry> history) {}

    private final AppUserRepository users;
    private final JdbcClient db;
    ProgressionController(AppUserRepository users, JdbcClient db) { this.users = users; this.db = db; }

    @GetMapping("/api/progression")
    Progression get(Principal principal) {
        var id = users.findByEmail(principal.getName()).orElseThrow().getId();
        long xp = db.sql("select total_xp from player_profile where user_id = ?").param(id).query(Long.class).single();
        int level = LevelRules.levelFor(xp);
        var history = db.sql("select amount, reason, created_at from xp_transaction where user_id = ? order by created_at desc limit 20")
            .param(id)
            .query((rs, i) -> new Entry(rs.getInt(1), rs.getString(2), rs.getTimestamp(3).toInstant()))
            .list();
        return new Progression(xp, level, LevelRules.rankFor(level),
            LevelRules.xpForLevel(level), LevelRules.xpForLevel(level + 1), history);
    }
}
