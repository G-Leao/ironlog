package dev.ironlog.analytics;

import dev.ironlog.identity.AppUserRepository;
import dev.ironlog.missions.MissionLinks;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

/** Só lê dados reais já registrados. Séries sem dados voltam vazias ou zeradas, nunca preenchidas. */
@RestController
class AnalyticsController {
    record Point(String date, Double value) {}
    record Summary(int sessions, long xp, long runMeters) {}
    record MissionStats(int fulfilled, int missed, int cancelled, Integer rate) {}
    record Done(String name, String difficulty, int xpReward, Instant completedAt) {}
    record Result(Summary week, List<Point> xpByDay, List<Point> sessionsByWeek, List<Point> consistencyByWeek,
                  List<Point> runDistanceKm, List<Point> runPace, Map<String, List<Point>> loadByExercise,
                  MissionStats missions, List<Done> completedChallenges) {}

    private final AppUserRepository users;
    private final MissionLinks missions;
    private final JdbcClient db;
    AnalyticsController(AppUserRepository users, MissionLinks missions, JdbcClient db) { this.users = users; this.missions = missions; this.db = db; }

    @GetMapping("/api/analytics")
    Result get(Principal principal) {
        var u = users.findByEmail(principal.getName()).orElseThrow();
        var id = u.getId();
        var zone = ZoneId.of(u.getTimezone());
        var tz = zone.getId();
        var today = LocalDate.now(zone);
        missions.commitments(id, zone, today, today); // atualiza as missões vencidas antes de contar
        var day = "(performed_at at time zone cast(:tz as text))::date";

        var week = new Summary(
            q("select count(*) from training_session where user_id = :u and voided_at is null and " + day + " >= :from", id, tz)
                .param("from", today.minusDays(6)).query(Integer.class).single(),
            q("select coalesce(sum(amount), 0) from xp_transaction where user_id = :u and reference_date >= :from", id, tz)
                .param("from", today.minusDays(6)).query(Long.class).single(),
            q("select coalesce(sum(distance_m), 0) from training_session where user_id = :u and voided_at is null and modality = 'RUNNING' and " + day + " >= :from", id, tz)
                .param("from", today.minusDays(6)).query(Long.class).single());

        var xp = new HashMap<LocalDate, Double>();
        q("select reference_date, sum(amount) from xp_transaction where user_id = :u and reference_date >= :from group by 1", id, tz)
            .param("from", today.minusDays(29)).query((rs, i) -> xp.put(rs.getObject(1, LocalDate.class), rs.getDouble(2))).list();
        var xpByDay = today.minusDays(29).datesUntil(today.plusDays(1)).map(d -> new Point(d.toString(), xp.getOrDefault(d, 0.0))).toList();

        var firstWeek = today.with(DayOfWeek.MONDAY).minusWeeks(11);
        var perWeek = new HashMap<LocalDate, Double>();
        q("""
            select p.d - (extract(isodow from p.d)::int - 1) as w, count(*)
            from (select %s as d from training_session where user_id = :u and voided_at is null) p
            where p.d >= :from group by w""".formatted(day), id, tz)
            .param("from", firstWeek).query((rs, i) -> perWeek.put(rs.getObject(1, LocalDate.class), rs.getDouble(2))).list();
        var sessionsByWeek = firstWeek.datesUntil(today.plusDays(1), Period.ofWeeks(1))
            .map(w -> new Point(w.toString(), perWeek.getOrDefault(w, 0.0))).toList();

        var firstConsistencyWeek = today.with(DayOfWeek.MONDAY).minusWeeks(7);
        var rates = new HashMap<LocalDate, Double>();
        q("""
            select p.d - (extract(isodow from p.d)::int - 1) as w,
              count(*) filter (where p.status = 'COMPLETED'), count(*) filter (where p.status = 'MISSED')
            from (select planned_date as d, status from mission where user_id = :u and category <> 'REST') p
            where p.d >= :from and p.d <= :to group by w""", id, tz)
            .param("from", firstConsistencyWeek).param("to", today)
            .query((rs, i) -> {
                int total = rs.getInt(2) + rs.getInt(3);
                if (total > 0) rates.put(rs.getObject(1, LocalDate.class), Math.floor(100.0 * rs.getInt(2) / total));
                return 0;
            }).list();
        var consistencyByWeek = firstConsistencyWeek.datesUntil(today.plusDays(1), Period.ofWeeks(1))
            .map(w -> new Point(w.toString(), rates.get(w))).toList();

        var runs = new ArrayList<>(q("select " + day + ", distance_m, duration_s from training_session where user_id = :u and voided_at is null and modality = 'RUNNING' and distance_m > 0 order by performed_at desc limit 30", id, tz)
            .query((rs, i) -> new Object[] { rs.getObject(1, LocalDate.class), rs.getInt(2), rs.getInt(3) }).list());
        Collections.reverse(runs);
        var distance = new ArrayList<Point>();
        var pace = new ArrayList<Point>();
        for (var r : runs) {
            int meters = (int) r[1], seconds = (int) r[2];
            distance.add(new Point(r[0].toString(), meters / 1000.0));
            if (meters >= 1000) pace.add(new Point(r[0].toString(), seconds * 1000.0 / meters));
        }

        var byExercise = new LinkedHashMap<String, List<Point>>();
        q("""
            select lower(trim(e.exercise)), (s.performed_at at time zone cast(:tz as text))::date, max(e.load_kg)
            from exercise_set e join training_session s on s.id = e.session_id
            where s.user_id = :u and s.voided_at is null and e.load_kg > 0
            group by 1, 2, s.id order by 2, s.performed_at""", id, tz)
            .query((rs, i) -> byExercise.computeIfAbsent(rs.getString(1), k -> new ArrayList<>())
                .add(new Point(rs.getObject(2, LocalDate.class).toString(), rs.getDouble(3)))).list();
        var loads = new LinkedHashMap<String, List<Point>>();
        byExercise.entrySet().stream().sorted((a, b) -> b.getValue().size() - a.getValue().size()).limit(5)
            .forEach(e -> loads.put(e.getKey(), e.getValue().subList(Math.max(0, e.getValue().size() - 30), e.getValue().size())));

        var stats = q("""
            select count(*) filter (where status = 'COMPLETED'), count(*) filter (where status = 'MISSED'),
              count(*) filter (where status = 'CANCELLED')
            from mission where user_id = :u and category <> 'REST' and planned_date between :from and :to""", id, tz)
            .param("from", today.minusDays(29)).param("to", today)
            .query((rs, i) -> {
                int f = rs.getInt(1), m = rs.getInt(2);
                return new MissionStats(f, m, rs.getInt(3), f + m == 0 ? null : (int) Math.floor(100.0 * f / (f + m)));
            }).single();

        var done = db.sql("select name, difficulty, xp_reward, completed_at from challenge where user_id = ? and status = 'COMPLETED' order by completed_at desc limit 20")
            .param(id).query((rs, i) -> new Done(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getTimestamp(4).toInstant())).list();

        return new Result(week, xpByDay, sessionsByWeek, consistencyByWeek, distance, pace, loads, stats, done);
    }

    private JdbcClient.StatementSpec q(String sql, UUID user, String tz) { return db.sql(sql).param("u", user).param("tz", tz); }
}
