package dev.ironlog.missions;

import dev.ironlog.achievements.AchievementService;
import dev.ironlog.progression.*;
import dev.ironlog.progression.ProgressionService.Reward;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class MissionService {
    enum Type { CALISTHENICS, STRENGTH, RUNNING, JUDO, MOBILITY, CUSTOM, PERSONAL, REST }
    record Mission(UUID id, String title, String description, Type category, String origin, Difficulty difficulty,
                   LocalDate plannedDate, LocalDate dueDate, String status, int xpAwarded, Instant plannedAt) {}
    record Change(String change, String oldValue, String newValue, Instant at) {}
    record Data(String title, String description, Type category, Difficulty difficulty,
                LocalDate plannedDate, LocalDate dueDate) {}

    private final JdbcClient db;
    private final ProgressionService progression;
    private final AchievementService achievements;
    MissionService(JdbcClient db, ProgressionService progression, AchievementService achievements) {
        this.db = db; this.progression = progression; this.achievements = achievements;
    }

    @Transactional
    List<Mission> list(UUID user, ZoneId zone) {
        expire(user, today(zone));
        return db.sql("select * from mission where user_id = ? order by planned_date desc, planned_at desc limit 100")
            .param(user).query(this::map).list();
    }

    @Transactional
    UUID create(UUID user, ZoneId zone, Data d) {
        var due = validate(d, today(zone));
        var id = UUID.randomUUID();
        db.sql("""
                insert into mission (id, user_id, title, description, category, origin, difficulty, planned_date, due_date, status)
                values (?,?,?,?,?,'PERSONAL',?,?,?,'PENDING')""")
            .params(id, user, d.title().strip(), text(d), d.category().name(), d.difficulty().name(), d.plannedDate(), due)
            .update();
        history(id, "CREATED", null, summary(d, due));
        return id;
    }

    @Transactional
    void edit(UUID user, ZoneId zone, UUID id, Data d) {
        var m = open(user, zone, id);
        var due = validate(d, today(zone));
        // Mudar data ou categoria é um novo planejamento (afeta o XP de descanso).
        boolean replanned = !m.plannedDate().equals(d.plannedDate()) || m.category() != d.category();
        db.sql("""
                update mission set title = ?, description = ?, category = ?, difficulty = ?, planned_date = ?, due_date = ?,
                planned_at = case when ? then now() else planned_at end where id = ?""")
            .params(d.title().strip(), text(d), d.category().name(), d.difficulty().name(), d.plannedDate(), due, replanned, id)
            .update();
        var before = new Data(m.title(), m.description(), m.category(), m.difficulty(), m.plannedDate(), m.dueDate());
        history(id, "EDITED", summary(before, m.dueDate()), summary(d, due));
    }

    @Transactional
    void start(UUID user, ZoneId zone, UUID id) {
        var m = open(user, zone, id);
        if (!m.status().equals("PENDING") || m.plannedDate().isAfter(today(zone))) throw conflict();
        move(m, "IN_PROGRESS");
    }

    @Transactional
    void cancel(UUID user, ZoneId zone, UUID id) {
        var m = open(user, zone, id);
        if (today(zone).isAfter(m.plannedDate())) throw conflict();
        move(m, "CANCELLED");
    }

    @Transactional
    int complete(UUID user, ZoneId zone, UUID id) {
        var m = open(user, zone, id);
        var today = today(zone);
        if (today.isBefore(m.plannedDate())) throw conflict();
        boolean rest = m.category() == Type.REST;
        // Descanso só rende XP se foi planejado antes do dia começar.
        boolean eligible = !rest || LocalDate.ofInstant(m.plannedAt(), zone).isBefore(m.plannedDate());
        // Sem registro de treino (Etapa 5), a conclusão é autodeclarada.
        int xp = eligible ? progression.grant(new Reward(user, rest ? Category.REST : Category.SELF_DECLARED, id,
            Ceiling.apply(m.difficulty(), ceiling(user)), Instant.now(), rest ? m.plannedDate() : today, "Missão: " + m.title())) : 0;
        db.sql("update mission set xp_awarded = ?, completed_at = now() where id = ?").params(xp, id).update();
        move(m, "COMPLETED");
        achievements.evaluate(user, zone);
        return xp;
    }

    /** Conclusão por registro de treino: o XP vem do treino, com o teto de dificuldade aplicado. */
    @Transactional
    int completeBySession(UUID user, ZoneId zone, UUID id, String modality, UUID sessionId, LocalDate date,
                          Function<Difficulty, Integer> grant) {
        var m = open(user, zone, id);
        boolean matches = m.category().name().equals(modality) || m.category() == Type.CUSTOM;
        if (!matches || date.isBefore(m.plannedDate()) || date.isAfter(m.dueDate())) throw conflict();
        int xp = grant.apply(Ceiling.apply(m.difficulty(), ceiling(user)));
        db.sql("insert into mission_completion values (?, ?)").params(id, sessionId).update();
        db.sql("update mission set xp_awarded = ?, completed_at = now() where id = ?").params(xp, id).update();
        move(m, "COMPLETED");
        return xp;
    }

    /** Treino corrigido: a missão volta a ficar aberta (ou perdida, se o prazo já passou). */
    @Transactional
    void reopenBySession(UUID user, ZoneId zone, UUID sessionId) {
        db.sql("select mission_id from mission_completion where session_id = ?").param(sessionId)
            .query(UUID.class).optional().ifPresent(mid -> {
                db.sql("select 1 from mission where id = ? and user_id = ? for update").params(mid, user).query(Integer.class).single();
                db.sql("delete from mission_completion where session_id = ?").param(sessionId).update();
                var due = db.sql("select due_date from mission where id = ?").param(mid)
                    .query((rs, i) -> rs.getObject(1, LocalDate.class)).single();
                var status = due.isBefore(LocalDate.now(zone)) ? "MISSED" : "PENDING";
                db.sql("update mission set status = ?, xp_awarded = 0, completed_at = null where id = ?").params(status, mid).update();
                history(mid, "STATUS", "COMPLETED", status);
            });
    }

    /** Consistência: missões cumpridas contra perdidas. Descanso e cancelamentos ficam fora do cálculo. */
    @Transactional
    MissionLinks.Commitments commitments(UUID user, ZoneId zone, LocalDate from, LocalDate to) {
        expire(user, today(zone));
        return db.sql("""
                select count(*) filter (where status = 'COMPLETED'), count(*) filter (where status = 'MISSED')
                from mission where user_id = ? and category <> 'REST' and planned_date between ? and ?""")
            .params(user, from, to).query((rs, i) -> new MissionLinks.Commitments(rs.getInt(1), rs.getInt(2))).single();
    }

    @Transactional(readOnly = true)
    List<Change> history(UUID user, UUID id) {
        return db.sql("""
                select h.change, h.old_value, h.new_value, h.at from mission_history h
                join mission m on m.id = h.mission_id where m.user_id = ? and m.id = ? order by h.id""")
            .params(user, id)
            .query((rs, i) -> new Change(rs.getString(1), rs.getString(2), rs.getString(3), rs.getTimestamp(4).toInstant()))
            .list();
    }

    Difficulty ceiling(UUID user) {
        return db.sql("""
                select extract(day from now() - p.joined_at)::int,
                  (select count(*) from mission m where m.user_id = p.user_id and m.status = 'COMPLETED'
                     and m.completed_at > now() - interval '28 days')::int
                from player_profile p where p.user_id = ?""")
            .param(user).query((rs, i) -> Ceiling.of(rs.getInt(1), rs.getInt(2))).single();
    }

    // Recalculado no acesso: não depende de tarefa agendada.
    private void expire(UUID user, LocalDate today) {
        db.sql("""
                with expired as (update mission set status = 'MISSED'
                  where user_id = ? and status in ('PENDING','IN_PROGRESS') and due_date < ? returning id)
                insert into mission_history (mission_id, change, new_value) select id, 'STATUS', 'MISSED' from expired""")
            .params(user, today).update();
    }

    // Trava a linha antes de ler o status: dois cliques não passam pela mesma verificação.
    private Mission open(UUID user, ZoneId zone, UUID id) {
        var m = db.sql("select * from mission where id = ? and user_id = ? for update")
            .params(id, user).query(this::map).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        boolean active = m.status().equals("PENDING") || m.status().equals("IN_PROGRESS");
        if (!active || m.dueDate().isBefore(today(zone))) throw conflict();
        return m;
    }

    private void move(Mission m, String status) {
        db.sql("update mission set status = ? where id = ?").params(status, m.id()).update();
        history(m.id(), "STATUS", m.status(), status);
    }

    private void history(UUID id, String change, String before, String after) {
        db.sql("insert into mission_history (mission_id, change, old_value, new_value) values (?,?,?,?)")
            .params(id, change, before, after).update();
    }

    private static LocalDate validate(Data d, LocalDate today) {
        var due = d.dueDate() == null ? d.plannedDate() : d.dueDate();
        if (d.plannedDate().isBefore(today) || due.isBefore(d.plannedDate()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datas inválidas.");
        return due;
    }

    private Mission map(ResultSet rs, int i) throws SQLException {
        return new Mission(rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("description"),
            Type.valueOf(rs.getString("category")), rs.getString("origin"), Difficulty.valueOf(rs.getString("difficulty")),
            rs.getObject("planned_date", LocalDate.class), rs.getObject("due_date", LocalDate.class),
            rs.getString("status"), rs.getInt("xp_awarded"), rs.getTimestamp("planned_at").toInstant());
    }

    private static String text(Data d) { return d.description() == null ? "" : d.description().strip(); }
    private static String summary(Data d, LocalDate due) {
        return "%s | %s | %s | %s até %s".formatted(d.title(), d.category(), d.difficulty(), d.plannedDate(), due);
    }
    private static LocalDate today(ZoneId zone) { return LocalDate.now(zone); }
    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Ação não permitida para esta missão.");
    }
}
