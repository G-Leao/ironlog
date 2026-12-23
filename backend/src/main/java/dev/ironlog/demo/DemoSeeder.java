package dev.ironlog.demo;

import dev.ironlog.achievements.AchievementService;
import dev.ironlog.progression.*;
import dev.ironlog.progression.ProgressionService.Reward;
import java.sql.Timestamp;
import java.time.*;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Recria a conta pública de demonstração a cada inicialização, com datas relativas a hoje. */
@Component
@ConditionalOnProperty(name = "demo.enabled", havingValue = "true")
class DemoSeeder implements ApplicationRunner {
    static final String EMAIL = "demo@ironlog.dev";
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    private final JdbcClient db;
    private final PasswordEncoder encoder;
    private final ProgressionService progression;
    private final AchievementService achievements;

    DemoSeeder(JdbcClient db, PasswordEncoder encoder, ProgressionService progression, AchievementService achievements) {
        this.db = db; this.encoder = encoder; this.progression = progression; this.achievements = achievements;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Apagar a conta leva junto todos os dados dela (on delete cascade).
        db.sql("delete from app_user where email = ?").param(EMAIL).update();
        var user = UUID.randomUUID();
        var today = LocalDate.now(ZONE);
        db.sql("insert into app_user (id, email, password_hash, timezone) values (?,?,?,?)")
            .params(user, EMAIL, encoder.encode("Demo@2026"), ZONE.getId()).update();
        db.sql("insert into player_profile (user_id, name, joined_at) values (?,?,?)")
            .params(user, "Atleta Demo", at(today.minusDays(60))).update();
        week(user, today.minusDays(42));

        for (int ago = 42; ago >= 1; ago--) {
            var date = today.minusDays(ago);
            String modality = switch (ago % 7) {
                case 1 -> "STRENGTH"; case 3, 6 -> "RUNNING"; case 5 -> "CALISTHENICS"; default -> null;
            };
            if (modality == null) continue;
            if (ago % 17 == 0) { mission(user, modality, date, "MISSED"); continue; }
            training(user, modality, date, ago);
        }
        mission(user, "STRENGTH", today, "PENDING");
        mission(user, "MOBILITY", today, "PENDING");

        challenge(user, "10 km em duas semanas", "RUN_DISTANCE", 10_000, "m", today.minusDays(30), today.minusDays(16), "COMPLETED");
        challenge(user, "Plano de 8 treinos", "SESSIONS", 8, "treinos", today.minusDays(6), today.plusDays(10), "ACTIVE");

        for (int i = 0; i < 3; i++) {
            assessment(user, "PULLUPS_MAX", 6 + 2 * i, today.minusDays(40 - 18L * i));
            assessment(user, "RUN_5K_TIME", 1680 - 60 * i, today.minusDays(39 - 18L * i));
        }
        achievements.evaluate(user, ZONE);
    }

    private void week(UUID user, LocalDate from) {
        // Os dias de treino seguem o mesmo ciclo usado no histórico.
        var today = LocalDate.now(ZONE);
        for (int ago = 0; ago < 7; ago++) {
            String activity = switch (ago) { case 1 -> "STRENGTH"; case 3, 6 -> "RUNNING"; case 5 -> "CALISTHENICS"; default -> ""; };
            db.sql("insert into availability (user_id, valid_from, weekday, kind, activities) values (?,?,?,?,?)")
                .params(user, from, today.minusDays(ago).getDayOfWeek().getValue(),
                    activity.isEmpty() ? "REST" : "TRAINING", activity).update();
        }
    }

    private void training(UUID user, String modality, LocalDate date, int ago) {
        var id = UUID.randomUUID();
        boolean run = modality.equals("RUNNING");
        Integer distance = run ? 4000 + (42 - ago) * 50 : null;
        int duration = run ? distance * (360 - (42 - ago)) / 1000 : 3000;
        int xp = progression.grant(new Reward(user, Category.ACTIVITY, id, Difficulty.MODERATE, Instant.now(), date, "Treino de demonstração"));
        db.sql("insert into training_session (id, user_id, modality, performed_at, registered_at, duration_s, distance_m, xp_awarded) values (?,?,?,?,?,?,?,?)")
            .params(id, user, modality, at(date), at(date), duration, distance, xp).update();
        if (!run) {
            boolean weights = modality.equals("STRENGTH");
            db.sql("insert into exercise_set (session_id, position, exercise, reps, load_kg) values (?,0,?,?,?)")
                .params(id, weights ? "Agachamento" : "Barra fixa", weights ? 8 : 5 + (42 - ago) / 7,
                    weights ? 50 + (42 - ago) / 2 : null).update();
        }
        var mission = mission(user, modality, date, "COMPLETED");
        db.sql("insert into mission_completion values (?, ?)").params(mission, id).update();
    }

    private UUID mission(UUID user, String category, LocalDate date, String status) {
        var id = UUID.randomUUID();
        db.sql("""
                insert into mission (id, user_id, title, category, origin, difficulty, planned_date, due_date, status, planned_at, completed_at)
                values (?,?,?,?,'PERSONAL','MODERATE',?,?,?,?,?)""")
            .params(id, user, title(category), category, date, date, status, at(date.minusDays(1)),
                status.equals("COMPLETED") ? at(date) : null).update();
        return id;
    }

    private void challenge(UUID user, String name, String metric, long target, String unit,
                           LocalDate start, LocalDate end, String status) {
        var id = UUID.randomUUID();
        boolean done = status.equals("COMPLETED");
        db.sql("""
                insert into challenge (id, user_id, name, origin, metric, target, unit, starts_at, ends_at,
                  difficulty, requested_difficulty, xp_reward, status, completed_at)
                values (?,?,?,'PERSONAL',?,?,?,?,?,'MODERATE','MODERATE',60,?,?)""")
            .params(id, user, name, metric, target, unit, start, end, status, done ? at(end) : null).update();
        if (done) progression.grant(new Reward(user, Category.CHALLENGE, id, Difficulty.MODERATE, Instant.now(), end, "Desafio: " + name));
    }

    private void assessment(UUID user, String code, int value, LocalDate date) {
        db.sql("insert into attribute_assessment (id, user_id, test_code, value, assessed_at) values (?,?,?,?,?)")
            .params(UUID.randomUUID(), user, code, value, date).update();
    }

    private static String title(String category) {
        return switch (category) {
            case "STRENGTH" -> "Treino de força"; case "RUNNING" -> "Corrida";
            case "CALISTHENICS" -> "Calistenia"; default -> "Mobilidade";
        };
    }

    private static Timestamp at(LocalDate date) { return Timestamp.from(date.atTime(7, 0).atZone(ZONE).toInstant()); }
}
