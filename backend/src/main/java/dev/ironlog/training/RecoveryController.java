package dev.ironlog.training;

import dev.ironlog.identity.AppUserRepository;
import java.security.Principal;
import java.time.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

/** Alerta informativo: muitos dias seguidos de treino. Não é orientação médica. */
@RestController
class RecoveryController {
    record Result(int consecutiveDays, boolean warning) {}
    private final AppUserRepository users;
    private final JdbcClient db;
    RecoveryController(AppUserRepository users, JdbcClient db) { this.users = users; this.db = db; }

    @GetMapping("/api/recovery")
    Result get(Principal p) {
        var u = users.findByEmail(p.getName()).orElseThrow();
        var zone = ZoneId.of(u.getTimezone());
        var today = LocalDate.now(zone);
        var days = db.sql("""
                select distinct (performed_at at time zone cast(? as text))::date as d from training_session
                where user_id = ? and voided_at is null and performed_at > now() - interval '15 days' order by d desc""")
            .params(zone.getId(), u.getId()).query((rs, i) -> rs.getObject(1, LocalDate.class)).list();
        var cursor = days.contains(today) ? today : today.minusDays(1);
        int n = 0;
        while (days.contains(cursor)) { n++; cursor = cursor.minusDays(1); }
        return new Result(n, n >= 6);
    }
}
