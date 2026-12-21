package dev.ironlog.challenges;

import dev.ironlog.achievements.AchievementService;
import dev.ironlog.missions.MissionLinks;
import dev.ironlog.progression.*;
import dev.ironlog.progression.ProgressionService.Reward;
import java.math.BigDecimal;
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
    enum Metric { RUN_DISTANCE, SESSIONS, EXERCISE_REPS, CONSISTENCY, PR_BEAT }
    record Challenge(UUID id, String name, String description, String origin, Metric metric, String subject, long target,
                     String unit, LocalDate startsAt, LocalDate endsAt, Difficulty difficulty, Difficulty requestedDifficulty,
                     int xpReward, String status, long progress) {}
    record Data(String name, String description, Metric metric, String subject, long target,
                LocalDate startsAt, LocalDate endsAt, Difficulty difficulty) {}
    record Suggestion(String kind, String reason, Data data) {}

    private static final int GRACE_DAYS = 2;
    private static final int MIN_COMMITMENTS = 8;
    private static final Set<String> MODALITIES = Set.of("CALISTHENICS", "STRENGTH", "RUNNING", "JUDO", "MOBILITY", "CUSTOM");
    private static final Set<String> RECORDS = Set.of("RUN_BEST_PACE", "RUN_LONGEST");
    private static final String VALID = "s.user_id = :u and s.voided_at is null";
    private static final String IN_WINDOW = """
        (s.performed_at at time zone cast(:tz as text))::date between :start and :end
        and s.registered_at < ((cast(:end as date) + 3)::timestamp at time zone cast(:tz as text))""";

    private final JdbcClient db;
    private final ProgressionService progression;
    private final MissionLinks missions;
    private final AchievementService achievements;
    ChallengeService(JdbcClient db, ProgressionService progression, MissionLinks missions, AchievementService achievements) {
        this.db = db; this.progression = progression; this.missions = missions; this.achievements = achievements;
    }

    @Transactional
    List<Challenge> list(UUID user, ZoneId zone) {
        reconcile(user, zone);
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
        long[] range = switch (d.metric()) {
            case RUN_DISTANCE -> new long[] { 1000, 500_000 }; case SESSIONS -> new long[] { 1, 100 };
            case EXERCISE_REPS -> new long[] { 1, 5000 }; case CONSISTENCY -> new long[] { 50, 100 }; case PR_BEAT -> new long[] { 1, 1 };
        };
        if (d.target() < range[0] || d.target() > range[1]) throw bad("Meta fora do intervalo permitido.");
        var subject = d.subject() == null ? null : d.subject().strip();
        if (subject != null && subject.isEmpty()) subject = null;
        switch (d.metric()) {
            case EXERCISE_REPS -> { if (subject == null) throw bad("Informe o exercício."); }
            case SESSIONS -> { if (subject != null && !MODALITIES.contains(subject)) throw bad("Modalidade inválida."); }
            case CONSISTENCY -> {
                subject = null;
                if (d.endsAt().isBefore(d.startsAt().plusDays(13))) throw bad("Consistência pede ao menos 14 dias.");
            }
            case PR_BEAT -> {
                if (subject == null || !RECORDS.contains(subject)) throw bad("Escolha o recorde.");
                if (value(prSql(subject, false), user, zone, d.startsAt(), d.endsAt()).isEmpty())
                    throw bad("Você ainda não tem uma marca anterior para melhorar.");
            }
            case RUN_DISTANCE -> subject = null;
        }
        return insert(user, "PERSONAL", new Data(d.name().strip(), d.description(), d.metric(), subject, d.target(),
            d.startsAt(), d.endsAt(), d.difficulty()), d.difficulty());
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
        lockProfile(user);
        var today = LocalDate.now(zone);
        for (var c : db.sql("select * from challenge where user_id = ? and status in ('ACTIVE','COMPLETED') for update").param(user)
                .query((rs, i) -> map(user, zone, rs)).list()) {
            boolean ended = c.endsAt().isBefore(today);
            if (c.status().equals("ACTIVE")) {
                // Consistência só é avaliada quando o período termina.
                boolean ready = c.metric() != Metric.CONSISTENCY || ended;
                if (ready && c.progress() >= c.target()) {
                    progression.grant(new Reward(user, Category.CHALLENGE, c.id(), c.difficulty(), Instant.now(), today, "Desafio: " + c.name()));
                    db.sql("update challenge set status = 'COMPLETED', completed_at = now() where id = ?").param(c.id()).update();
                } else if (c.metric() == Metric.CONSISTENCY && ended) {
                    db.sql("update challenge set status = 'FAILED' where id = ?").param(c.id()).update();
                }
            } else if (c.progress() < c.target()) {
                progression.reverse(user, Category.CHALLENGE, c.id(), "Registro corrigido");
                boolean closed = c.metric() == Metric.CONSISTENCY ? ended : c.endsAt().plusDays(GRACE_DAYS).isBefore(today);
                db.sql("update challenge set status = ?, completed_at = null where id = ?").params(closed ? "FAILED" : "ACTIVE", c.id()).update();
            }
        }
        achievements.evaluate(user, zone);
    }

    // ---- Desafios sugeridos pelo sistema: regras simples e transparentes, sem IA ----

    // Não é somente leitura: calcular a consistência atualiza missões vencidas.
    @Transactional
    List<Suggestion> suggestions(UUID user, ZoneId zone) {
        var today = LocalDate.now(zone);
        var out = new ArrayList<Suggestion>();

        int planned = db.sql("""
                select count(*) from availability where user_id = :u and kind = 'TRAINING' and valid_from =
                  (select max(valid_from) from availability where user_id = :u and valid_from <= :d)""")
            .param("u", user).param("d", today).query(Integer.class).single();
        if (planned > 0) {
            long target = Math.max(2, (long) Math.floor(planned * 2 * 0.75));
            add(out, user, "SESSIONS_PLAN", "Plano de treinos de 14 dias",
                "Sua semana prevê %d dia(s) de treino. A meta é 75%% do planejado em 14 dias.".formatted(planned),
                Metric.SESSIONS, null, target, today, today.plusDays(13));
        }

        long run28 = db.sql("select coalesce(sum(distance_m), 0) from training_session where user_id = ? and voided_at is null and modality = 'RUNNING' and performed_at > now() - interval '28 days'")
            .param(user).query(Long.class).single();
        if (run28 >= 3000) {
            long target = Math.max(1000, Math.round(run28 / 2.0 * 1.1 / 100.0) * 100);
            add(out, user, "RUN_PROGRESS", "Evolução na corrida",
                "Você correu %.1f km nos últimos 28 dias. A meta é 10%% acima da sua média de 14 dias.".formatted(run28 / 1000.0),
                Metric.RUN_DISTANCE, null, target, today, today.plusDays(13));
        }

        var c = missions.commitments(user, zone, today.minusDays(29), today);
        int total = c.fulfilled() + c.missed();
        if (total >= MIN_COMMITMENTS) {
            int rate = (int) Math.floor(100.0 * c.fulfilled() / total);
            long target = Math.min(90, Math.max(60, (long) Math.ceil((rate + 5) / 5.0) * 5));
            add(out, user, "CONSISTENCY", "Consistência de 30 dias",
                "Sua consistência nos últimos 30 dias foi %d%%. A meta é chegar a %d%%, com ao menos %d compromissos no período.".formatted(rate, target, MIN_COMMITMENTS),
                Metric.CONSISTENCY, null, target, today, today.plusDays(29));
        }
        return out;
    }

    @Transactional
    UUID accept(UUID user, ZoneId zone, String kind) {
        lockProfile(user);
        var s = find(user, zone, kind);
        return insert(user, "SYSTEM", s.data(), s.data().difficulty());
    }

    @Transactional
    void dismiss(UUID user, ZoneId zone, String kind) {
        lockProfile(user);
        find(user, zone, kind);
        db.sql("insert into challenge_suggestion_dismissal (user_id, kind) values (?, ?) on conflict (user_id, kind) do update set dismissed_at = now()")
            .params(user, kind).update();
    }

    private Suggestion find(UUID user, ZoneId zone, String kind) {
        return suggestions(user, zone).stream().filter(s -> s.kind().equals(kind)).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private void add(List<Suggestion> out, UUID user, String kind, String name, String reason, Metric metric,
                     String subject, long target, LocalDate start, LocalDate end) {
        boolean hidden = db.sql("""
                select exists(select 1 from challenge where user_id = :u and origin = 'SYSTEM' and name = :n and status = 'ACTIVE')
                or exists(select 1 from challenge_suggestion_dismissal where user_id = :u and kind = :k and dismissed_at > now() - interval '7 days')""")
            .param("u", user).param("n", name).param("k", kind).query(Boolean.class).single();
        if (!hidden) out.add(new Suggestion(kind, reason, new Data(name, reason, metric, subject, target, start, end, threshold(metric, target))));
    }

    // ---- Internos ----

    private UUID insert(UUID user, String origin, Data d, Difficulty requested) {
        // A recompensa segue o menor entre o pedido, o tamanho da meta e o teto pelo histórico.
        var effective = min(requested, min(threshold(d.metric(), d.target()), missions.ceiling(user)));
        var id = UUID.randomUUID();
        var unit = switch (d.metric()) { case RUN_DISTANCE -> "m"; case SESSIONS -> "treinos"; case EXERCISE_REPS -> "reps"; case CONSISTENCY -> "%"; case PR_BEAT -> "rec"; };
        db.sql("""
                insert into challenge (id, user_id, name, description, origin, metric, subject, target, unit, starts_at, ends_at,
                  difficulty, requested_difficulty, xp_reward, status) values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,'ACTIVE')""")
            .params(id, user, d.name(), d.description() == null ? "" : d.description().strip(), origin, d.metric().name(), d.subject(),
                d.target(), unit, d.startsAt(), d.endsAt(), effective.name(), requested.name(), effective.xp()).update();
        return id;
    }

    private void lockProfile(UUID user) {
        db.sql("select 1 from player_profile where user_id = ? for update").param(user).query(Integer.class).single();
    }

    // Progresso sempre calculado dos registros válidos: não existe campo editável.
    private long progress(UUID user, ZoneId zone, Metric metric, String subject, LocalDate start, LocalDate end) {
        if (metric == Metric.CONSISTENCY) {
            var c = missions.commitments(user, zone, start, end);
            int total = c.fulfilled() + c.missed();
            return total < MIN_COMMITMENTS ? 0 : (long) Math.floor(100.0 * c.fulfilled() / total);
        }
        if (metric == Metric.PR_BEAT) {
            var before = value(prSql(subject, false), user, zone, start, end);
            var inside = value(prSql(subject, true), user, zone, start, end);
            if (before.isEmpty() || inside.isEmpty()) return 0;
            return (subject.equals("RUN_BEST_PACE") ? inside.get().compareTo(before.get()) < 0 : inside.get().compareTo(before.get()) > 0) ? 1 : 0;
        }
        var window = VALID + " and " + IN_WINDOW;
        var sql = switch (metric) {
            case RUN_DISTANCE -> "select coalesce(sum(s.distance_m), 0) from training_session s where s.modality = 'RUNNING' and " + window;
            case SESSIONS -> "select count(*) from training_session s where (cast(:subject as text) is null or s.modality = cast(:subject as text)) and " + window;
            default -> "select coalesce(sum(e.reps), 0) from exercise_set e join training_session s on s.id = e.session_id "
                + "where lower(trim(e.exercise)) = lower(trim(cast(:subject as text))) and " + window;
        };
        return db.sql(sql).param("u", user).param("tz", zone.getId()).param("start", start).param("end", end)
            .param("subject", subject).query(Long.class).single();
    }

    // Marca anterior ao início do desafio (inside = false) ou dentro da janela (inside = true).
    private static String prSql(String subject, boolean inside) {
        boolean pace = subject.equals("RUN_BEST_PACE");
        return "select " + (pace ? "min(s.duration_s * 1000.0 / s.distance_m)" : "max(s.distance_m)")
            + " from training_session s where " + VALID + " and s.modality = 'RUNNING'" + (pace ? " and s.distance_m >= 3000" : "")
            + " and " + (inside ? IN_WINDOW : "(s.performed_at at time zone cast(:tz as text))::date < :start");
    }

    private Optional<BigDecimal> value(String sql, UUID user, ZoneId zone, LocalDate start, LocalDate end) {
        return db.sql(sql).param("u", user).param("tz", zone.getId()).param("start", start).param("end", end)
            .query((rs, i) -> Optional.ofNullable(rs.getBigDecimal(1))).single();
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
            case CONSISTENCY -> new long[] { 60, 75, 85, 95 };
            case PR_BEAT -> new long[] { 1 };
        };
        int i = 0;
        while (i < limits.length && target >= limits[i]) i++;
        return Difficulty.values()[i];
    }

    private static Difficulty min(Difficulty a, Difficulty b) { return a.compareTo(b) <= 0 ? a : b; }
    private static ResponseStatusException bad(String m) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }
}
