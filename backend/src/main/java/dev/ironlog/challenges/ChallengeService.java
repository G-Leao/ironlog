package dev.ironlog.challenges;

import dev.ironlog.missions.MissionLinks;
import dev.ironlog.progression.*;
import dev.ironlog.progression.ProgressionService.Reward;
import java.sql.*;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class ChallengeService {
    enum Metric { RUN_DISTANCE, SESSIONS, EXERCISE_REPS }
    record Challenge(UUID id, String name, String description, String origin, Metric metric, String subject, long target,
                     String unit, LocalDate startsAt, LocalDate endsAt, Difficulty difficulty, Difficulty requestedDifficulty,
                     int xpReward, String status, long progress) {}
    record Data(String name, String description, Metric metric, String subject, long target,
                LocalDate startsAt, LocalDate endsAt, Difficulty difficulty) {}

    private static final int GRACE_DAYS = 2;
    private static final Set<String> MODALITIES = Set.of("CALISTHENICS", "STRENGTH", "RUNNING", "JUDO", "MOBILITY", "CUSTOM");

    private final JdbcClient db;
    private final ProgressionService progression;
    private final MissionLinks missions;
    ChallengeService(JdbcClient db, ProgressionService progression, MissionLinks missions) {
        this.db = db; this.progression = progression; this.missions = missions;
    }

    @Transactional
    List<Challenge> list(UUID user, ZoneId zone) {
        db.sql("update challenge set status = 'FAILED' where user_id = ? and status = 'ACTIVE' and ends_at + ? < ?")
            .params(user, GRACE_DAYS, LocalDate.now(zone)).update();
        return db.sql("select * from challenge where user_id = ? order by created_at desc limit 100").param(user)
            .query((rs, i) -> map(user, zone, rs)).list();
    }

    @Transactional
    UUID create(UUID user, ZoneId zone, Data d) {
        var today = LocalDate.now(zone);
        // Sem início no passado: treinos antigos não podem gerar recompensa retroativa.
        if (d.startsAt().isBefore(today) || d.endsAt().isBefore(d.startsAt()) || d.endsAt().isAfter(d.startsAt().plusDays(89)))
            throw bad("Datas inválidas: comece hoje ou depois, com até 90 dias de duração.");
        long[] range = switch (d.metric()) { case RUN_DISTANCE -> new long[] { 1000, 500_000 }; case SESSIONS -> new long[] { 1, 100 }; case EXERCISE_REPS -> new long[] { 1, 5000 }; };
        if (d.target() < range[0] || d.target() > range[1]) throw bad("Meta fora do intervalo permitido.");
        var subject = d.subject() == null ? null : d.subject().strip();
        if (d.metric() == Metric.EXERCISE_REPS && (subject == null || subject.isEmpty())) throw bad("Informe o exercício.");
        if (d.metric() == Metric.SESSIONS && subject != null && !subject.isEmpty() && !MODALITIES.contains(subject)) throw bad("Modalidade inválida.");
        if (subject != null && subject.isEmpty()) subject = null;
        if (d.metric() == Metric.RUN_DISTANCE) subject = null;

        // A recompensa segue o menor entre o pedido, o tamanho da meta e o teto pelo histórico.
        var effective = min(d.difficulty(), min(threshold(d.metric(), d.target()), missions.ceiling(user)));
        var id = UUID.randomUUID();
        var unit = switch (d.metric()) { case RUN_DISTANCE -> "m"; case SESSIONS -> "treinos"; case EXERCISE_REPS -> "reps"; };
        db.sql("""
                insert into challenge (id, user_id, name, description, origin, metric, subject, target, unit, starts_at, ends_at,
                  difficulty, requested_difficulty, xp_reward, status) values (?,?,?,?,'PERSONAL',?,?,?,?,?,?,?,?,?,'ACTIVE')""")
            .params(id, user, d.name().strip(), d.description() == null ? "" : d.description().strip(), d.metric().name(), subject,
                d.target(), unit, d.startsAt(), d.endsAt(), effective.name(), d.difficulty().name(), effective.xp()).update();
        return id;
    }

    @Transactional
    void cancel(UUID user, UUID id) {
        var status = db.sql("select status from challenge where id = ? and user_id = ? for update").params(id, user)
            .query(String.class).optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!status.equals("ACTIVE")) throw new ResponseStatusException(HttpStatus.CONFLICT, "Só desafios ativos podem ser cancelados.");
        db.sql("update challenge set status = 'CANCELLED' where id = ?").param(id).update();
    }

    @Transactional
    void reconcile(UUID user, ZoneId zone) {
        // Ordem de travas do sistema: perfil antes de desafios.
        db.sql("select 1 from player_profile where user_id = ? for update").param(user).query(Integer.class).single();
        var today = LocalDate.now(zone);
        for (var c : db.sql("select * from challenge where user_id = ? and status in ('ACTIVE','COMPLETED') for update").param(user)
                .query((rs, i) -> map(user, zone, rs)).list()) {
            if (c.status().equals("ACTIVE") && c.progress() >= c.target()) {
                progression.grant(new Reward(user, Category.CHALLENGE, c.id(), c.difficulty(), Instant.now(), today, "Desafio: " + c.name()));
                db.sql("update challenge set status = 'COMPLETED', completed_at = now() where id = ?").param(c.id()).update();
            } else if (c.status().equals("COMPLETED") && c.progress() < c.target()) {
                progression.reverse(user, Category.CHALLENGE, c.id(), "Registro corrigido");
                var reopened = c.endsAt().plusDays(GRACE_DAYS).isBefore(today) ? "FAILED" : "ACTIVE";
                db.sql("update challenge set status = ?, completed_at = null where id = ?").params(reopened, c.id()).update();
            }
        }
    }

    // Progresso sempre calculado dos treinos válidos da janela: não existe campo editável.
    private long progress(UUID user, ZoneId zone, Metric metric, String subject, LocalDate start, LocalDate end) {
        var window = """
            s.user_id = :u and s.voided_at is null
            and (s.performed_at at time zone cast(:tz as text))::date between :start and :end
            and s.registered_at < ((cast(:end as date) + 3)::timestamp at time zone cast(:tz as text))""";
        var sql = switch (metric) {
            case RUN_DISTANCE -> "select coalesce(sum(s.distance_m), 0) from training_session s where s.modality = 'RUNNING' and " + window;
            case SESSIONS -> "select count(*) from training_session s where (cast(:subject as text) is null or s.modality = cast(:subject as text)) and " + window;
            case EXERCISE_REPS -> "select coalesce(sum(e.reps), 0) from exercise_set e join training_session s on s.id = e.session_id "
                + "where lower(trim(e.exercise)) = lower(trim(cast(:subject as text))) and " + window;
        };
        return db.sql(sql).param("u", user).param("tz", zone.getId()).param("start", start).param("end", end)
            .param("subject", subject).query(Long.class).single();
    }

    private Challenge map(UUID user, ZoneId zone, ResultSet rs) throws SQLException {
        var metric = Metric.valueOf(rs.getString("metric"));
        var start = rs.getObject("starts_at", LocalDate.class);
        var end = rs.getObject("ends_at", LocalDate.class);
        var subject = rs.getString("subject");
        return new Challenge(rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("description"), rs.getString("origin"),
            metric, subject, rs.getLong("target"), rs.getString("unit"), start, end, Difficulty.valueOf(rs.getString("difficulty")),
            Difficulty.valueOf(rs.getString("requested_difficulty")), rs.getInt("xp_reward"), rs.getString("status"),
            progress(user, zone, metric, subject, start, end));
    }

    // Tamanho mínimo da meta para cada dificuldade (valores iniciais, a calibrar).
    static Difficulty threshold(Metric metric, long target) {
        long[] limits = switch (metric) {
            case RUN_DISTANCE -> new long[] { 10_000, 25_000, 50_000, 100_000 };
            case SESSIONS -> new long[] { 3, 6, 10, 16 };
            case EXERCISE_REPS -> new long[] { 30, 100, 250, 500 };
        };
        int i = 0;
        while (i < limits.length && target >= limits[i]) i++;
        return Difficulty.values()[i];
    }

    private static Difficulty min(Difficulty a, Difficulty b) { return a.compareTo(b) <= 0 ? a : b; }
    private static ResponseStatusException bad(String m) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }
}
