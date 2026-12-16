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
class ChallengeTest {
    @Autowired MockMvc mvc;
    private final LocalDate today = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Test void progressoAutomaticoRecompensaUnicaEEstornoAoCorrigir() throws Exception {
        var u = "c1@teste.dev";
        register(u);
        mvc.perform(post("/api/challenges").with(user(u)).with(csrf()).contentType("application/json")
            .content(body("10 km em 7 dias", "RUN_DISTANCE", 10000, today, today.plusDays(6), "EXTREME")))
            .andExpect(status().isCreated());
        mvc.perform(get("/api/challenges").with(user(u)))
            .andExpect(jsonPath("$[0].difficulty").value("MODERATE")).andExpect(jsonPath("$[0].xpReward").value(60));

        run(u, 3000); run(u, 4000);
        mvc.perform(get("/api/challenges").with(user(u)))
            .andExpect(jsonPath("$[0].progress").value(7000)).andExpect(jsonPath("$[0].status").value("ACTIVE"));
        var last = run(u, 3000);
        mvc.perform(get("/api/challenges").with(user(u)))
            .andExpect(jsonPath("$[0].progress").value(10000)).andExpect(jsonPath("$[0].status").value("COMPLETED"));
        // 60 + 60 de treinos (o terceiro passa do limite diário) + 60 do desafio.
        mvc.perform(get("/api/progression").with(user(u))).andExpect(jsonPath("$.totalXp").value(180));

        mvc.perform(post("/api/training/{id}/void", last).with(user(u)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/challenges").with(user(u)))
            .andExpect(jsonPath("$[0].progress").value(7000)).andExpect(jsonPath("$[0].status").value("ACTIVE"));
        mvc.perform(get("/api/progression").with(user(u))).andExpect(jsonPath("$.totalXp").value(120));
    }

    @Test void validaDatasMetaEIsolaContas() throws Exception {
        register("c2@teste.dev");
        register("c3@teste.dev");
        createChallenge("c2@teste.dev", body("Passado", "RUN_DISTANCE", 10000, today.minusDays(1), today.plusDays(3), "EASY")).andExpect(status().isBadRequest());
        createChallenge("c2@teste.dev", body("Sem exercício", "EXERCISE_REPS", 50, today, today.plusDays(6), "EASY")).andExpect(status().isBadRequest());
        createChallenge("c2@teste.dev", body("Longo", "SESSIONS", 3, today, today.plusDays(120), "EASY")).andExpect(status().isBadRequest());
        var id = createChallenge("c2@teste.dev", body("Treinos", "SESSIONS", 3, today, today.plusDays(13), "EASY"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString().split("\"")[3];
        mvc.perform(post("/api/challenges/{id}/cancel", id).with(user("c3@teste.dev")).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/challenges").with(user("c3@teste.dev"))).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(post("/api/challenges/{id}/cancel", id).with(user("c2@teste.dev")).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(post("/api/challenges/{id}/cancel", id).with(user("c2@teste.dev")).with(csrf())).andExpect(status().isConflict());
    }

    private ResultActions createChallenge(String email, String json) throws Exception {
        return mvc.perform(post("/api/challenges").with(user(email)).with(csrf()).contentType("application/json").content(json));
    }

    private String body(String name, String metric, long target, LocalDate from, LocalDate to, String difficulty) {
        return "{\"name\":\"%s\",\"metric\":\"%s\",\"target\":%d,\"startsAt\":\"%s\",\"endsAt\":\"%s\",\"difficulty\":\"%s\"}"
            .formatted(name, metric, target, from, to, difficulty);
    }

    private String run(String email, int meters) throws Exception {
        return mvc.perform(post("/api/training").with(user(email)).with(csrf()).contentType("application/json").content("""
                {"modality":"RUNNING","performedAt":"%s","durationSeconds":1500,"distanceMeters":%d}"""
                .formatted(Instant.now().minusSeconds(30), meters)))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString().split("\"")[3];
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content("""
                {"email":"%s","password":"senha-forte-123","name":"Teste","timezone":"America/Sao_Paulo"}
                """.formatted(email))).andExpect(status().isCreated());
    }
}
