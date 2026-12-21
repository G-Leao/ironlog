package dev.ironlog.achievements;

import dev.ironlog.progression.LevelRules;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Conquistas vêm de fatos registrados e, uma vez ganhas, são permanentes. Nenhuma depende de dias seguidos de treino. */
@Service
public class AchievementService {
    public record Item(String code, String name, String description, Instant earnedAt) {}
    private record Def(String code, String name, String description) {}
    private record Facts(boolean training, boolean mission, boolean challenge, boolean assessment,
                         long sessions, long runMeters, long done, long missed, long xp) {}

    private static final List<Def> CATALOG = List.of(
        new Def("FIRST_TRAINING", "Primeiro treino", "Registrou o primeiro treino válido."),
        new Def("FIRST_MISSION", "Primeira missão", "Concluiu a primeira missão."),
        new Def("FIRST_CHALLENGE", "Primeiro desafio", "Concluiu o primeiro desafio."),
        new Def("FIRST_ASSESSMENT", "Primeira avaliação", "Registrou a primeira avaliação física."),
        new Def("TRAININGS_10", "10 treinos", "Registrou 10 treinos válidos."),
        new Def("RUN_50KM", "50 km corridos", "Acumulou 50 km de corrida em treinos válidos."),
        new Def("CONSISTENT_MONTH", "Mês consistente", "Chegou a 80% de consistência nos últimos 30 dias, com ao menos 8 compromissos."),
        new Def("RANK_FERRO", "Patente Ferro", "Chegou ao nível 5."),
        new Def("RANK_ACO", "Patente Aço", "Chegou ao nível 10."),
        new Def("RANK_TITANIO", "Patente Titânio", "Chegou ao nível 20."),
        new Def("RANK_TUNGSTENIO", "Patente Tungstênio", "Chegou ao nível 35."));

    private final JdbcClient db;
    AchievementService(JdbcClient db) { this.db = db; }

    /** Idempotente: registra o que o usuário já merece e ainda não tem. */
    @Transactional
    public void evaluate(UUID user, ZoneId zone) {
        var today = LocalDate.now(zone);
        var f = db.sql("""
                select exists(select 1 from training_session where user_id = :u and voided_at is null),
                  exists(select 1 from mission where user_id = :u and status = 'COMPLETED'),
                  exists(select 1 from challenge where user_id = :u and status = 'COMPLETED'),
                  exists(select 1 from attribute_assessment where user_id = :u),
                  (select count(*) from training_session where user_id = :u and voided_at is null),
                  (select coalesce(sum(distance_m), 0) from training_session where user_id = :u and voided_at is null and modality = 'RUNNING'),
                  (select count(*) from mission where user_id = :u and category <> 'REST' and status = 'COMPLETED' and planned_date between :from and :to),
                  (select count(*) from mission where user_id = :u and category <> 'REST' and status = 'MISSED' and planned_date between :from and :to),
                  (select coalesce(max(total_xp), 0) from player_profile where user_id = :u)""")
            .param("u", user).param("from", today.minusDays(29)).param("to", today)
            .query((rs, i) -> new Facts(rs.getBoolean(1), rs.getBoolean(2), rs.getBoolean(3), rs.getBoolean(4),
                rs.getLong(5), rs.getLong(6), rs.getLong(7), rs.getLong(8), rs.getLong(9))).single();
        int level = LevelRules.levelFor(f.xp());
        long commitments = f.done() + f.missed();
        var earned = new ArrayList<String>();
        if (f.training()) earned.add("FIRST_TRAINING");
        if (f.mission()) earned.add("FIRST_MISSION");
        if (f.challenge()) earned.add("FIRST_CHALLENGE");
        if (f.assessment()) earned.add("FIRST_ASSESSMENT");
        if (f.sessions() >= 10) earned.add("TRAININGS_10");
        if (f.runMeters() >= 50_000) earned.add("RUN_50KM");
        if (commitments >= 8 && 100.0 * f.done() / commitments >= 80) earned.add("CONSISTENT_MONTH");
        if (level >= 5) earned.add("RANK_FERRO");
        if (level >= 10) earned.add("RANK_ACO");
        if (level >= 20) earned.add("RANK_TITANIO");
        if (level >= 35) earned.add("RANK_TUNGSTENIO");
        for (var code : earned) {
            db.sql("insert into user_achievement (user_id, code) values (?, ?) on conflict do nothing").params(user, code).update();
        }
    }

    @Transactional
    List<Item> list(UUID user, ZoneId zone) {
        evaluate(user, zone);
        var earned = new HashMap<String, Instant>();
        db.sql("select code, earned_at from user_achievement where user_id = ?").param(user)
            .query((rs, i) -> earned.put(rs.getString(1), rs.getTimestamp(2).toInstant())).list();
        return CATALOG.stream().map(d -> new Item(d.code(), d.name(), d.description(), earned.get(d.code()))).toList();
    }
}
