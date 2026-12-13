package dev.ironlog.planning;

import dev.ironlog.identity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/availability")
class AvailabilityController {
    enum Kind { TRAINING, REST, UNPLANNED }
    enum Activity { CALISTHENICS, STRENGTH, RUNNING, JUDO, MOBILITY, CUSTOM }
    record Day(@Min(1) @Max(7) int weekday, @NotNull Kind kind, Set<@NotNull Activity> activities) {
        Day { activities = activities == null ? Set.of() : activities; }
    }
    record Week(@NotNull @Size(min = 7, max = 7) List<@NotNull @Valid Day> days) {}

    private final AppUserRepository users;
    private final JdbcClient db;

    AvailabilityController(AppUserRepository users, JdbcClient db) { this.users = users; this.db = db; }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void save(@Valid @RequestBody Week week, Principal principal) {
        if (week.days().stream().map(Day::weekday).distinct().count() != 7)
            throw bad("Informe cada dia da semana uma única vez.");
        if (week.days().stream().anyMatch(d -> (d.kind() == Kind.TRAINING) == d.activities().isEmpty()))
            throw bad("Só dias de treino têm atividades, e precisam de ao menos uma.");

        var user = current(principal);
        var today = today(user);
        db.sql("delete from availability where user_id = ? and valid_from = ?")
            .params(user.getId(), today).update();
        for (var d : week.days()) {
            db.sql("insert into availability (user_id, valid_from, weekday, kind, activities) values (?,?,?,?,?)")
                .params(user.getId(), today, d.weekday(), d.kind().name(),
                        d.activities().stream().map(Enum::name).sorted().collect(Collectors.joining(",")))
                .update();
        }
    }

    @GetMapping
    List<Day> get(Principal principal) {
        var user = current(principal);
        return db.sql("""
                select weekday, kind, activities from availability
                where user_id = :user and valid_from =
                  (select max(valid_from) from availability where user_id = :user and valid_from <= :today)
                order by weekday""")
            .param("user", user.getId()).param("today", today(user))
            .query((rs, i) -> new Day(rs.getInt("weekday"), Kind.valueOf(rs.getString("kind")),
                Arrays.stream(rs.getString("activities").split(","))
                    .filter(s -> !s.isEmpty()).map(Activity::valueOf).collect(Collectors.toSet())))
            .list();
    }

    private AppUser current(Principal p) { return users.findByEmail(p.getName()).orElseThrow(); }
    private static LocalDate today(AppUser u) { return LocalDate.now(ZoneId.of(u.getTimezone())); }
    private static ResponseStatusException bad(String msg) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
    }
}
