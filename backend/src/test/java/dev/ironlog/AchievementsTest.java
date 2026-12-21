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
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthIsolationTest.Db.class)
class AchievementsTest {
    @Autowired MockMvc mvc;
    private final LocalDate today = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Test void conquistasVemDeFatosRegistradosEFicamNaConta() throws Exception {
        register("v1@teste.dev");
        register("v2@teste.dev");
        mvc.perform(get("/api/achievements").with(user("v1@teste.dev")))
            .andExpect(jsonPath("$.length()").value(11)).andExpect(jsonPath("$[?(@.earnedAt != null)]").doesNotExist());

        mvc.perform(post("/api/training").with(user("v1@teste.dev")).with(csrf()).contentType("application/json").content("""
                {"modality":"MOBILITY","performedAt":"%s","durationSeconds":600}""".formatted(Instant.now().minusSeconds(30))))
            .andExpect(status().isCreated());
        var mission = mvc.perform(post("/api/missions").with(user("v1@teste.dev")).with(csrf()).contentType("application/json").content("""
                {"title":"Teste","category":"CUSTOM","difficulty":"EASY","plannedDate":"%s"}""".formatted(today)))
            .andReturn().getResponse().getContentAsString().split("\"")[3];
        mvc.perform(post("/api/missions/{id}/complete", mission).with(user("v1@teste.dev")).with(csrf())).andExpect(status().isOk());
        mvc.perform(post("/api/assessments").with(user("v1@teste.dev")).with(csrf()).contentType("application/json").content("""
                {"testCode":"PULLUPS_MAX","value":5,"assessedAt":"%s"}""".formatted(today))).andExpect(status().isCreated());

        for (var code : new String[] { "FIRST_TRAINING", "FIRST_MISSION", "FIRST_ASSESSMENT" }) {
            mvc.perform(get("/api/achievements").with(user("v1@teste.dev")))
                .andExpect(jsonPath("$[?(@.code=='" + code + "' && @.earnedAt != null)]").exists());
        }
        mvc.perform(get("/api/achievements").with(user("v1@teste.dev")))
            .andExpect(jsonPath("$[?(@.code=='RUN_50KM' && @.earnedAt != null)]").doesNotExist());
        mvc.perform(get("/api/achievements").with(user("v2@teste.dev"))).andExpect(jsonPath("$[?(@.earnedAt != null)]").doesNotExist());
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content("""
                {"email":"%s","password":"senha-forte-123","name":"Teste","timezone":"America/Sao_Paulo"}
                """.formatted(email))).andExpect(status().isCreated());
    }
}
