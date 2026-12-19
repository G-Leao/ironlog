package dev.ironlog.progression;

import java.time.*;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Único ponto do sistema que altera XP. */
@Service
public class ProgressionService {
    private static final Logger log = LoggerFactory.getLogger(ProgressionService.class);
    private static final int RULE_VERSION = 1;
    private static final Duration LATE_LIMIT = Duration.ofHours(72);

    public record Reward(UUID userId, Category category, UUID sourceId, Difficulty difficulty,
                         Instant performedAt, LocalDate date, String reason) {}

    private final JdbcClient db;
    ProgressionService(JdbcClient db) { this.db = db; }

    /** Retorna o XP concedido; 0 quando alguma regra impede. */
    @Transactional
    public int grant(Reward r) {
        var now = Instant.now();
        if (r.performedAt().isAfter(now)) return 0;
        if (r.category() == Category.ACTIVITY && r.performedAt().isBefore(now.minus(LATE_LIMIT))) return 0;
        lock(r.userId());

        boolean repeated = db.sql("""
                select exists(select 1 from xp_transaction
                where user_id = ? and category = ? and source_id = ?)""")
            .params(r.userId(), r.category().name(), r.sourceId()).query(Boolean.class).single();
        if (repeated) return 0;

        int today = db.sql("""
                select count(*) from xp_transaction g
                where g.user_id = ? and g.category = ? and g.reference_date = ? and g.kind = 'GRANT'
                and not exists (select 1 from xp_transaction v where v.user_id = g.user_id
                    and v.category = g.category and v.source_id = g.source_id and v.kind = 'REVERSAL')""")
            .params(r.userId(), r.category().name(), r.date()).query(Integer.class).single();
        if (today >= r.category().dailyLimit) return 0;

        int amount = r.category().xpFor(r.difficulty());
        record(r.userId(), amount, "GRANT", r.category(), r.sourceId(), r.date(), r.reason());
        return amount;
    }

    /** Estorno por correção do próprio registro. Nunca usado como punição por falha. */
    @Transactional
    public int reverse(UUID userId, Category category, UUID sourceId, String reason) {
        lock(userId);
        var rows = db.sql("""
                select amount, kind, reference_date from xp_transaction
                where user_id = ? and category = ? and source_id = ?""")
            .params(userId, category.name(), sourceId)
            .query((rs, i) -> new Object[] { rs.getInt(1), rs.getString(2), rs.getDate(3).toLocalDate() })
            .list();
        if (rows.size() != 1) return 0;
        int amount = (int) rows.getFirst()[0];
        record(userId, -amount, "REVERSAL", category, sourceId, (LocalDate) rows.getFirst()[2], reason);
        log.info("xp.reversal user={} category={} amount={}", userId, category, amount);
        return amount;
    }

    // Serializa concessões do mesmo usuário até o commit.
    private void lock(UUID userId) {
        db.sql("select total_xp from player_profile where user_id = ? for update")
            .param(userId).query(Long.class).single();
    }

    private void record(UUID userId, int amount, String kind, Category category, UUID sourceId,
                        LocalDate date, String reason) {
        db.sql("""
                insert into xp_transaction
                (id, user_id, amount, kind, category, source_id, reference_date, reason, rule_version)
                values (?,?,?,?,?,?,?,?,?)""")
            .params(UUID.randomUUID(), userId, amount, kind, category.name(), sourceId, date, reason, RULE_VERSION)
            .update();
        db.sql("update player_profile set total_xp = total_xp + ? where user_id = ?")
            .params(amount, userId).update();
    }
}
