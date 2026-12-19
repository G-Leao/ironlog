package dev.ironlog.training;

import dev.ironlog.challenges.ChallengeLinks;
import dev.ironlog.missions.MissionLinks;
import dev.ironlog.progression.*;
import dev.ironlog.progression.ProgressionService.Reward;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class TrainingService {
    private static final Logger log = LoggerFactory.getLogger(TrainingService.class);
    enum Modality { CALISTHENICS, STRENGTH, RUNNING, JUDO, MOBILITY, CUSTOM }
    record SetIn(String exercise, Integer reps, BigDecimal loadKg, Integer durationSeconds) {}
    record JudoIn(String type, String techniques, Integer randoriRounds) {}
    record Form(Modality modality, Instant performedAt, int durationSeconds, String notes, UUID missionId,
                Integer distanceMeters, List<SetIn> sets, JudoIn judo) {}
    record NewRecord(String metric, String subject, double value) {}
    record Best(String metric, String subject, double value) {}
    record Result(UUID id, int xp, List<NewRecord> records) {}
    record Session(UUID id, Modality modality, Instant performedAt, int durationSeconds, Integer distanceMeters,
                   Integer paceSecondsPerKm, String judoType, String techniques, Integer randoriRounds, String notes,
                   int xpAwarded, boolean voided, UUID missionId, List<SetIn> sets) {}

    private static final Map<Modality, String> NAMES = Map.of(Modality.CALISTHENICS, "calistenia", Modality.STRENGTH, "musculação",
        Modality.RUNNING, "corrida", Modality.JUDO, "judô", Modality.MOBILITY, "mobilidade", Modality.CUSTOM, "atividade personalizada");

    private final JdbcClient db;
    private final ProgressionService progression;
    private final MissionLinks missions;
    private final ChallengeLinks challenges;
    TrainingService(JdbcClient db, ProgressionService progression, MissionLinks missions, ChallengeLinks challenges) {
        this.db = db; this.progression = progression; this.missions = missions; this.challenges = challenges;
    }

    @Transactional
    Result register(UUID user, ZoneId zone, Form f) {
        validate(f);
        var id = UUID.randomUUID();
        var date = LocalDate.ofInstant(f.performedAt(), zone);
        var judo = f.modality() == Modality.JUDO ? f.judo() : null;
        db.sql("""
                insert into training_session (id, user_id, modality, performed_at, duration_s, distance_m,
                  judo_type, techniques, randori_rounds, notes) values (?,?,?,?,?,?,?,?,?,?)""")
            .params(id, user, f.modality().name(), java.sql.Timestamp.from(f.performedAt()), f.durationSeconds(),
                f.modality() == Modality.RUNNING ? f.distanceMeters() : null,
                judo == null ? null : judo.type(), judo == null ? null : judo.techniques(),
                judo == null ? null : judo.randoriRounds(), f.notes() == null ? "" : f.notes().strip())
            .update();
        if (f.modality() == Modality.STRENGTH || f.modality() == Modality.CALISTHENICS) {
            int pos = 0;
            for (var s : f.sets()) {
                db.sql("insert into exercise_set (session_id, position, exercise, reps, load_kg, duration_s) values (?,?,?,?,?,?)")
                    .params(id, pos++, s.exercise().strip(), s.reps(), s.loadKg(), s.durationSeconds()).update();
            }
        }
        java.util.function.Function<Difficulty, Integer> grant = d -> progression.grant(new Reward(user, Category.ACTIVITY, id, d,
            f.performedAt(), date, "Treino de " + NAMES.get(f.modality())));
        int xp = f.missionId() != null
            ? missions.completeBySession(user, zone, f.missionId(), f.modality().name(), id, date, grant)
            : grant.apply(f.durationSeconds() >= 1200 ? Difficulty.MODERATE : Difficulty.EASY);
        db.sql("update training_session set xp_awarded = ? where id = ?").params(xp, id).update();
        challenges.reconcile(user, zone);
        return new Result(id, xp, newRecords(user, id, f));
    }

    /** Recordes atuais, calculados dos treinos válidos: corrigir um treino ajusta os recordes sozinho. */
    @Transactional(readOnly = true)
    List<Best> records(UUID user) {
        var out = new ArrayList<Best>();
        best("select max(distance_m) from training_session where user_id = ? and modality = 'RUNNING' and voided_at is null", user)
            .ifPresent(v -> out.add(new Best("RUN_LONGEST", "corrida", v.doubleValue())));
        best("select min(duration_s * 1000.0 / distance_m) from training_session where user_id = ? and modality = 'RUNNING' and distance_m >= 3000 and voided_at is null", user)
            .ifPresent(v -> out.add(new Best("RUN_BEST_PACE", "corrida", v.doubleValue())));
        for (var q : List.of(new String[] { "MAX_LOAD", "e.load_kg > 0", "e.load_kg" },
                             new String[] { "MAX_REPS", "(e.load_kg is null or e.load_kg = 0) and e.reps is not null", "e.reps" })) {
            db.sql("select lower(trim(e.exercise)), max(" + q[2] + ") from exercise_set e join training_session s on s.id = e.session_id "
                    + "where s.user_id = ? and s.voided_at is null and " + q[1] + " group by 1 order by 1")
                .param(user).query((rs, i) -> new Best(q[0], rs.getString(1), rs.getBigDecimal(2).doubleValue())).list().forEach(out::add);
        }
        return out;
    }

    // Só conta como recorde superar uma marca anterior, não a primeira marca.
    private List<NewRecord> newRecords(UUID user, UUID id, Form f) {
        var out = new ArrayList<NewRecord>();
        if (f.modality() == Modality.RUNNING) {
            int d = f.distanceMeters();
            best("select max(distance_m) from training_session where user_id = ? and modality = 'RUNNING' and voided_at is null and id <> ?", user, id)
                .filter(prev -> d > prev.doubleValue()).ifPresent(p -> out.add(new NewRecord("RUN_LONGEST", "corrida", d)));
            double pace = f.durationSeconds() * 1000.0 / d;
            if (d >= 3000) best("select min(duration_s * 1000.0 / distance_m) from training_session where user_id = ? and modality = 'RUNNING' and distance_m >= 3000 and voided_at is null and id <> ?", user, id)
                .filter(prev -> pace < prev.doubleValue()).ifPresent(p -> out.add(new NewRecord("RUN_BEST_PACE", "corrida", pace)));
        }
        for (var q : List.of(new String[] { "MAX_LOAD", "e.load_kg > 0", "e.load_kg" },
                             new String[] { "MAX_REPS", "(e.load_kg is null or e.load_kg = 0) and e.reps is not null", "e.reps" })) {
            db.sql("select lower(trim(e.exercise)), max(" + q[2] + ") from exercise_set e where e.session_id = ? and " + q[1] + " group by 1")
                .param(id).query((rs, i) -> new Best(q[0], rs.getString(1), rs.getBigDecimal(2).doubleValue())).list().forEach(now -> {
                    best("select max(" + q[2] + ") from exercise_set e join training_session s on s.id = e.session_id where s.user_id = ? and s.voided_at is null and s.id <> ? and lower(trim(e.exercise)) = ? and " + q[1], user, id, now.subject())
                        .filter(prev -> now.value() > prev.doubleValue()).ifPresent(p -> out.add(new NewRecord(now.metric(), now.subject(), now.value())));
                });
        }
        return out;
    }

    private Optional<BigDecimal> best(String sql, Object... params) {
        return db.sql(sql).params(params).query((rs, i) -> Optional.ofNullable(rs.getBigDecimal(1))).single();
    }

    @Transactional
    void voidSession(UUID user, ZoneId zone, UUID id) {
        var voided = db.sql("select voided_at is not null from training_session where id = ? and user_id = ? for update")
            .params(id, user).query(Boolean.class).optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (voided) throw new ResponseStatusException(HttpStatus.CONFLICT, "Treino já corrigido.");
        db.sql("update training_session set voided_at = now() where id = ?").param(id).update();
        // Mesma ordem de travas do registro: missão antes do perfil.
        missions.reopenBySession(user, zone, id);
        progression.reverse(user, Category.ACTIVITY, id, "Registro corrigido");
        challenges.reconcile(user, zone);
        log.info("training.voided user={} session={}", user, id);
    }

    @Transactional(readOnly = true)
    List<Session> list(UUID user) {
        var rows = db.sql("""
                select s.*, c.mission_id from training_session s left join mission_completion c on c.session_id = s.id
                where s.user_id = ? order by s.performed_at desc limit 50""").param(user)
            .query((rs, i) -> {
                var distance = (Integer) rs.getObject("distance_m");
                int duration = rs.getInt("duration_s");
                return new Session(rs.getObject("id", UUID.class), Modality.valueOf(rs.getString("modality")),
                    rs.getTimestamp("performed_at").toInstant(), duration, distance,
                    distance == null ? null : (int) Math.round(duration / (distance / 1000.0)),
                    rs.getString("judo_type"), rs.getString("techniques"), (Integer) rs.getObject("randori_rounds"),
                    rs.getString("notes"), rs.getInt("xp_awarded"), rs.getTimestamp("voided_at") != null,
                    rs.getObject("mission_id", UUID.class), new ArrayList<>());
            }).list();
        if (rows.isEmpty()) return rows;
        var byId = new HashMap<UUID, Session>();
        rows.forEach(r -> byId.put(r.id(), r));
        db.sql("select session_id, exercise, reps, load_kg, duration_s from exercise_set where session_id in (:ids) order by session_id, position")
            .param("ids", byId.keySet())
            .query((rs, i) -> {
                byId.get(rs.getObject(1, UUID.class)).sets().add(new SetIn(rs.getString(2), (Integer) rs.getObject(3),
                    rs.getBigDecimal(4), (Integer) rs.getObject(5)));
                return 0;
            }).list();
        return rows;
    }

    // Validação de plausibilidade: o sistema não prova o treino, mas barra valores impossíveis.
    private static void validate(Form f) {
        if (f.performedAt().isAfter(Instant.now().plusSeconds(60))) throw bad("O treino não pode estar no futuro.");
        if (f.modality() == Modality.RUNNING) {
            if (f.distanceMeters() == null) throw bad("Informe a distância.");
            if (f.distanceMeters() >= 1000 && f.durationSeconds() / (f.distanceMeters() / 1000.0) < 150)
                throw bad("Ritmo impossível: mais rápido que 2:30 por km.");
        }
        if (f.modality() == Modality.STRENGTH || f.modality() == Modality.CALISTHENICS) {
            if (f.sets() == null || f.sets().isEmpty()) throw bad("Registre ao menos uma série.");
            for (var s : f.sets()) {
                if (s.exercise() == null || s.exercise().isBlank() || s.exercise().length() > 80
                    || (s.reps() == null && s.durationSeconds() == null)) throw bad("Cada série precisa de exercício e repetições ou tempo.");
            }
        }
        if (f.modality() == Modality.JUDO && (f.judo() == null || !Set.of("AULA", "TECNICA", "RANDORI").contains(f.judo().type())))
            throw bad("Informe o tipo de atividade de judô.");
    }

    private static ResponseStatusException bad(String m) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }
}
