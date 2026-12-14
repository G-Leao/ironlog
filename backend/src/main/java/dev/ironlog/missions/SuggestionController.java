package dev.ironlog.missions;

import dev.ironlog.identity.*;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/suggestions")
class SuggestionController {
    record Suggestion(LocalDate date, String category, String title, String reason) {}
    private static final Map<String, String> NAMES = Map.of("CALISTHENICS", "Calistenia", "STRENGTH", "Musculação",
        "RUNNING", "Corrida", "JUDO", "Judô", "MOBILITY", "Mobilidade", "CUSTOM", "Atividade personalizada", "REST", "Descanso");

    private final AppUserRepository users;
    private final JdbcClient db;
    SuggestionController(AppUserRepository users, JdbcClient db) { this.users = users; this.db = db; }

    @GetMapping
    List<Suggestion> list(Principal p) { return compute(user(p)); }

    // O cliente só escolhe entre o que o servidor sugeriu: não dá para forjar uma missão do sistema.
    @PostMapping("/{date}/{category}/accept")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    void accept(@PathVariable LocalDate date, @PathVariable String category, Principal p) {
        var u = user(p);
        var s = find(u, date, category);
        var id = UUID.randomUUID();
        db.sql("""
                insert into mission (id, user_id, title, category, origin, difficulty, planned_date, due_date, status)
                values (?,?,?,?,'SYSTEM','MODERATE',?,?,'PENDING')""")
            .params(id, u.getId(), s.title(), s.category(), date, date).update();
        db.sql("insert into mission_history (mission_id, change, new_value) values (?, 'CREATED', ?)")
            .params(id, s.reason()).update();
    }

    @PostMapping("/{date}/{category}/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void dismiss(@PathVariable LocalDate date, @PathVariable String category, Principal p) {
        var u = user(p);
        find(u, date, category);
        db.sql("insert into suggestion_dismissal values (?,?,?)").params(u.getId(), date, category).update();
    }

    private Suggestion find(AppUser u, LocalDate date, String category) {
        db.sql("select 1 from player_profile where user_id = ? for update").param(u.getId()).query(Integer.class).single();
        return compute(u).stream().filter(s -> s.date().equals(date) && s.category().equals(category)).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private List<Suggestion> compute(AppUser u) {
        var today = LocalDate.now(ZoneId.of(u.getTimezone()));
        var result = new ArrayList<Suggestion>();
        for (var date : List.of(today, today.plusDays(1))) {
            db.sql("""
                    select kind, activities from availability where user_id = :u and weekday = :w and valid_from =
                      (select max(valid_from) from availability where user_id = :u and valid_from <= :d)""")
                .param("u", u.getId()).param("w", date.getDayOfWeek().getValue()).param("d", today)
                .query((rs, i) -> new String[] { rs.getString(1), rs.getString(2) }).optional()
                .ifPresent(day -> {
                    // Hoje: treinos. Amanhã: descanso, para ser planejado na véspera.
                    if (date.equals(today) && day[0].equals("TRAINING")) {
                        for (var a : day[1].split(",")) add(result, u, date, a, "Sua semana prevê " + NAMES.get(a) + " hoje.");
                    } else if (!date.equals(today) && day[0].equals("REST")) {
                        add(result, u, date, "REST", "Sua semana prevê descanso amanhã.");
                    }
                });
        }
        return result;
    }

    private void add(List<Suggestion> result, AppUser u, LocalDate date, String category, String reason) {
        boolean handled = db.sql("""
                select exists(select 1 from mission where user_id = :u and planned_date = :d and category = :c)
                or exists(select 1 from suggestion_dismissal where user_id = :u and planned_date = :d and category = :c)""")
            .param("u", u.getId()).param("d", date).param("c", category).query(Boolean.class).single();
        if (!handled) result.add(new Suggestion(date, category, NAMES.get(category), reason));
    }

    private AppUser user(Principal p) { return users.findByEmail(p.getName()).orElseThrow(); }
}
