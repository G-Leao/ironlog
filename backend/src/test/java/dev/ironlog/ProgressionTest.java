package dev.ironlog;

import static org.junit.jupiter.api.Assertions.*;

import dev.ironlog.progression.*;
import dev.ironlog.progression.ProgressionService.Reward;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

@SpringBootTest
@Import(AuthIsolationTest.Db.class)
class ProgressionTest {
    @Autowired ProgressionService progression;
    @Autowired JdbcClient db;

    @Test void curvaDeNiveisSegueOExemplo() {
        long[] expected = {0, 100, 250, 450, 700};
        for (int i = 0; i < expected.length; i++) assertEquals(expected[i], LevelRules.xpForLevel(i + 1));
        assertEquals(1, LevelRules.levelFor(99));
        assertEquals(2, LevelRules.levelFor(100));
    }

    @Test void enviosSimultaneosPagamUmaVez() throws Exception {
        var user = newUser();
        var reward = reward(user, Category.ACTIVITY, Instant.now());
        try (var pool = Executors.newFixedThreadPool(8)) {
            Callable<Integer> task = () -> progression.grant(reward);
            int sum = 0;
            for (var f : pool.invokeAll(Collections.nCopies(8, task))) sum += f.get();
            assertEquals(120, sum);
        }
        assertEquals(120, total(user));
    }

    @Test void respeitaLimiteDiarioAtrasoEEstorno() {
        var user = newUser();
        var first = reward(user, Category.ACTIVITY, Instant.now());
        assertEquals(120, progression.grant(first));
        assertEquals(120, progression.grant(reward(user, Category.ACTIVITY, Instant.now())));
        assertEquals(0, progression.grant(reward(user, Category.ACTIVITY, Instant.now())));
        assertEquals(0, progression.grant(reward(user, Category.ACTIVITY, Instant.now().minus(Duration.ofHours(73)))));
        assertEquals(60, progression.grant(reward(user, Category.SELF_DECLARED, Instant.now())));

        assertEquals(120, progression.reverse(user, Category.ACTIVITY, first.sourceId(), "Correção"));
        assertEquals(0, progression.reverse(user, Category.ACTIVITY, first.sourceId(), "Correção"));
        assertEquals(0, progression.grant(first));
        assertEquals(180, total(user));
    }

    private Reward reward(UUID user, Category category, Instant when) {
        return new Reward(user, category, UUID.randomUUID(), Difficulty.HARD, when, LocalDate.now(), "Teste");
    }

    private long total(UUID user) {
        return db.sql("select total_xp from player_profile where user_id = ?").param(user).query(Long.class).single();
    }

    private UUID newUser() {
        var id = UUID.randomUUID();
        db.sql("insert into app_user (id, email, password_hash, timezone) values (?, ?, 'x', 'America/Sao_Paulo')")
            .params(id, id + "@teste.dev").update();
        db.sql("insert into player_profile (user_id, name) values (?, 'Teste')").param(id).update();
        return id;
    }
}
