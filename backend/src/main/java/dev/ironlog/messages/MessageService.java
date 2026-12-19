package dev.ironlog.messages;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class MessageService {
    record Message(String context, String text) {}
    private final JdbcClient db;
    MessageService(JdbcClient db) { this.db = db; }

    @Transactional
    Message event(UUID user, String context) { return pick(user, context); }

    /** Mensagem de abertura: no máximo uma a cada 12 horas por contexto. */
    @Transactional
    Optional<Message> open(UUID user, ZoneId zone) {
        var yesterday = LocalDate.now(zone).minusDays(1);
        boolean missed = db.sql("select exists(select 1 from mission where user_id = ? and category <> 'REST' and due_date = ? and status in ('MISSED','PENDING','IN_PROGRESS'))")
            .params(user, yesterday).query(Boolean.class).single();
        var context = missed ? "MISSION_MISSED" : "APP_OPEN";
        boolean recent = db.sql("""
                select exists(select 1 from message_delivery d join message_template t on t.id = d.template_id
                where d.user_id = ? and t.context = ? and d.shown_at > now() - interval '12 hours')""")
            .params(user, context).query(Boolean.class).single();
        return recent ? Optional.empty() : Optional.of(pick(user, context));
    }

    // A mensagem menos exibida recentemente vence: o mesmo texto não se repete em sequência.
    private Message pick(UUID user, String context) {
        var row = db.sql("""
                select t.id, t.text from message_template t where t.context = ?
                order by (select max(d.shown_at) from message_delivery d where d.user_id = ? and d.template_id = t.id) nulls first, t.id
                limit 1""").params(context, user).query((rs, i) -> new Object[] { rs.getInt(1), rs.getString(2) }).single();
        db.sql("insert into message_delivery (user_id, template_id) values (?, ?)").params(user, row[0]).update();
        return new Message(context, (String) row[1]);
    }
}
