package dev.ironlog.assessment;

import dev.ironlog.achievements.AchievementService;
import dev.ironlog.identity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Indicadores físicos vêm só de avaliações registradas: XP não altera nenhum deles. */
@RestController
@RequestMapping("/api/assessments")
class AssessmentController {
    record Test(String code, String attribute, String label, String unit, boolean lowerIsBetter, double min, double max) {}
    record Body(@NotBlank String testCode, @NotNull BigDecimal value, @NotNull LocalDate assessedAt) {}
    record Entry(UUID id, BigDecimal value, LocalDate assessedAt) {}
    record Result(Test test, List<Entry> entries, BigDecimal first, BigDecimal latest, BigDecimal change) {}

    static final List<Test> TESTS = List.of(
        new Test("PULLUPS_MAX", "STRENGTH", "Barras fixas, máximo de repetições", "reps", false, 0, 100),
        new Test("RUN_5K_TIME", "ENDURANCE", "Corrida de 5 km, tempo", "s", true, 600, 7200),
        new Test("RUN_400M_TIME", "SPEED", "Corrida de 400 m, tempo", "s", true, 40, 300),
        new Test("SIT_AND_REACH", "MOBILITY", "Sentar e alcançar, alcance", "cm", false, -30, 60));

    private final AppUserRepository users;
    private final JdbcClient db;
    private final AchievementService achievements;
    AssessmentController(AppUserRepository users, JdbcClient db, AchievementService achievements) {
        this.users = users; this.db = db; this.achievements = achievements;
    }

    @GetMapping
    List<Result> list(Principal p) {
        var id = user(p).getId();
        return TESTS.stream().map(t -> {
            var entries = db.sql("select id, value, assessed_at from attribute_assessment where user_id = ? and test_code = ? order by assessed_at, created_at")
                .params(id, t.code())
                .query((rs, i) -> new Entry(rs.getObject(1, UUID.class), rs.getBigDecimal(2), rs.getObject(3, LocalDate.class))).list();
            if (entries.isEmpty()) return new Result(t, entries, null, null, null);
            var first = entries.getFirst().value();
            var latest = entries.getLast().value();
            return new Result(t, entries, first, latest, entries.size() > 1 ? latest.subtract(first) : null);
        }).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    void create(@Valid @RequestBody Body b, Principal p) {
        var u = user(p);
        var test = TESTS.stream().filter(t -> t.code().equals(b.testCode())).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Teste desconhecido."));
        if (b.value().doubleValue() < test.min() || b.value().doubleValue() > test.max())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valor fora do intervalo plausível.");
        if (b.assessedAt().isAfter(LocalDate.now(ZoneId.of(u.getTimezone()))))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A data não pode estar no futuro.");
        db.sql("insert into attribute_assessment (id, user_id, test_code, value, assessed_at) values (?,?,?,?,?)")
            .params(UUID.randomUUID(), u.getId(), test.code(), b.value(), b.assessedAt()).update();
        achievements.evaluate(u.getId(), ZoneId.of(u.getTimezone()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id, Principal p) {
        if (db.sql("delete from attribute_assessment where id = ? and user_id = ?").params(id, user(p).getId()).update() == 0)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private AppUser user(Principal p) { return users.findByEmail(p.getName()).orElseThrow(); }
}
