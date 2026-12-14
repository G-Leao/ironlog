package dev.ironlog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthIsolationTest.Db.class)
class MissionTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcClient db;
    private final LocalDate today = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Test void concluiUmaVezRespeitaLimiteEIsolaContas() throws Exception {
        register("m1@teste.dev");
        register("m2@teste.dev");
        var first = create("m1@teste.dev", "CUSTOM");
        var second = create("m1@teste.dev", "CUSTOM");

        act("m2@teste.dev", first, "complete").andExpect(status().isNotFound());
        act("m1@teste.dev", first, "complete").andExpect(jsonPath("$.xp").value(60));
        act("m1@teste.dev", first, "complete").andExpect(status().isConflict());
        act("m1@teste.dev", second, "complete").andExpect(jsonPath("$.xp").value(0));
    }

    @Test void descansoPlanejadoNoMesmoDiaNaoRendeXp() throws Exception {
        register("m3@teste.dev");
        act("m3@teste.dev", create("m3@teste.dev", "REST"), "complete").andExpect(jsonPath("$.xp").value(0));
    }

    @Test void prazoVencidoViraPerdida() throws Exception {
        register("m4@teste.dev");
        var id = create("m4@teste.dev", "RUNNING");
        db.sql("update mission set planned_date = ?, due_date = ? where id = ?")
            .params(today.minusDays(2), today.minusDays(1), UUID.fromString(id)).update();
        mvc.perform(get("/api/missions").with(user("m4@teste.dev")))
            .andExpect(jsonPath("$[0].status").value("MISSED"));
        act("m4@teste.dev", id, "complete").andExpect(status().isConflict());
    }

    private String create(String email, String category) throws Exception {
        var body = mvc.perform(post("/api/missions").with(user(email)).with(csrf()).contentType("application/json").content("""
                {"title":"Teste","category":"%s","difficulty":"HARD","plannedDate":"%s"}""".formatted(category, today)))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return body.split("\"")[3];
    }

    private ResultActions act(String email, String id, String action) throws Exception {
        return mvc.perform(post("/api/missions/{id}/{action}", id, action).with(user(email)).with(csrf()));
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content("""
                {"email":"%s","password":"senha-forte-123","name":"Teste","timezone":"America/Sao_Paulo"}
                """.formatted(email)))
            .andExpect(status().isCreated());
    }
}
