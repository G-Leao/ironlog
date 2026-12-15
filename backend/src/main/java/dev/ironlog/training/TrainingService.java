package dev.ironlog.training;

import dev.ironlog.missions.MissionLinks;
import dev.ironlog.progression.*;
import dev.ironlog.progression.ProgressionService.Reward;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class TrainingService {
    enum Modality { CALISTHENICS, STRENGTH, RUNNING, JUDO, MOBILITY, CUSTOM }
    record SetIn(String exercise, Integer reps, BigDecimal loadKg, Integer durationSeconds) {}
    record JudoIn(String type, String techniques, Integer randoriRounds) {}
    record Form(Modality modality, Instant performedAt, int durationSeconds, String notes, UUID missionId,
                Integer distanceMeters, List<SetIn> sets, JudoIn judo) {}
    record Result(UUID id, int xp) {}
    record Session(UUID id, Modality modality, Instant performedAt, int durationSeconds, Integer distanceMeters,
                   Integer paceSecondsPerKm, String judoType, String techniques, Integer randoriRounds, String notes,
                   int xpAwarded, boolean voided, UUID missionId, List<SetIn> sets) {}

    private static final Map<Modality, String> NAMES = Map.of(Modality.CALISTHENICS, "calistenia", Modality.STRENGTH, "musculação",
        Modality.RUNNING, "corrida", Modality.JUDO, "judô", Modality.MOBILITY, "mobilidade", Modality.CUSTOM, "atividade personalizada");

    private final JdbcClient db;
    private final ProgressionService progression;
    private final MissionLinks missions;
    TrainingService(JdbcClient db, ProgressionService progression, MissionLinks missions) {
        this.db = db; this.progression = progression; this.missions = missions;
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
        return new Result(id, xp);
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
