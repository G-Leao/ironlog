package dev.ironlog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthIsolationTest.Db.class)
class TrainingTest {
    @Autowired MockMvc mvc;
    private final LocalDate today = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Test void corridaRendeXpEEstornoDevolve() throws Exception {
        register("t1@teste.dev");
        var id = run("t1@teste.dev", 1800, 5000, "").andExpect(status().isCreated())
            .andExpect(jsonPath("$.xp").value(60)).andReturn().getResponse().getContentAsString().split("\"")[3];
        mvc.perform(get("/api/progression").with(user("t1@teste.dev"))).andExpect(jsonPath("$.totalXp").value(60));
        mvc.perform(get("/api/training").with(user("t1@teste.dev")))
            .andExpect(jsonPath("$[0].paceSecondsPerKm").value(360));

        mvc.perform(post("/api/training/{id}/void", id).with(user("t1@teste.dev")).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(post("/api/training/{id}/void", id).with(user("t1@teste.dev")).with(csrf())).andExpect(status().isConflict());
        mvc.perform(get("/api/progression").with(user("t1@teste.dev"))).andExpect(jsonPath("$.totalXp").value(0));
    }

    @Test void barraValoresImpossiveisEOutraConta() throws Exception {
        register("t2@teste.dev");
        register("t3@teste.dev");
        run("t2@teste.dev", 600, 5000, "").andExpect(status().isBadRequest());
        run("t2@teste.dev", 1800, 5000, "").andExpect(status().isCreated());
        var id = run("t2@teste.dev", 1800, 5000, "").andReturn().getResponse().getContentAsString().split("\"")[3];
        mvc.perform(post("/api/training/{id}/void", id).with(user("t3@teste.dev")).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/training").with(user("t3@teste.dev"))).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void treinoConcluiMissaoComXpCheioEVoltaAoCorrigir() throws Exception {
        register("t4@teste.dev");
        var mission = mvc.perform(post("/api/missions").with(user("t4@teste.dev")).with(csrf()).contentType("application/json").content("""
                {"title":"Corrida","category":"RUNNING","difficulty":"HARD","plannedDate":"%s"}""".formatted(today)))
            .andReturn().getResponse().getContentAsString().split("\"")[3];
        var link = ",\"missionId\":\"" + mission + "\"";
        var id = run("t4@teste.dev", 1800, 5000, link).andExpect(jsonPath("$.xp").value(120))
            .andReturn().getResponse().getContentAsString().split("\"")[3];
        mvc.perform(get("/api/missions").with(user("t4@teste.dev"))).andExpect(jsonPath("$[0].status").value("COMPLETED"));
        run("t4@teste.dev", 1800, 5000, link).andExpect(status().isConflict());

        mvc.perform(post("/api/training/{id}/void", id).with(user("t4@teste.dev")).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/missions").with(user("t4@teste.dev"))).andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    private ResultActions run(String email, int seconds, int meters, String extra) throws Exception {
        return mvc.perform(post("/api/training").with(user(email)).with(csrf()).contentType("application/json").content("""
            {"modality":"RUNNING","performedAt":"%s","durationSeconds":%d,"distanceMeters":%d%s}"""
            .formatted(Instant.now().minusSeconds(60), seconds, meters, extra)));
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content("""
                {"email":"%s","password":"senha-forte-123","name":"Teste","timezone":"America/Sao_Paulo"}
                """.formatted(email))).andExpect(status().isCreated());
    }
}
