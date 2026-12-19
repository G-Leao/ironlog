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
class AnalyticsMessagesTest {
    @Autowired MockMvc mvc;
    private final LocalDate today = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Test void analiticoSoMostraDadosReaisEIsolaContas() throws Exception {
        register("a1@teste.dev");
        register("a2@teste.dev");
        mvc.perform(post("/api/training").with(user("a1@teste.dev")).with(csrf()).contentType("application/json").content("""
                {"modality":"RUNNING","performedAt":"%s","durationSeconds":1800,"distanceMeters":5000}""".formatted(Instant.now().minusSeconds(30))))
            .andExpect(status().isCreated());
        var mission = mvc.perform(post("/api/missions").with(user("a1@teste.dev")).with(csrf()).contentType("application/json").content("""
                {"title":"Teste","category":"CUSTOM","difficulty":"EASY","plannedDate":"%s"}""".formatted(today)))
            .andReturn().getResponse().getContentAsString().split("\"")[3];
        mvc.perform(post("/api/missions/{id}/complete", mission).with(user("a1@teste.dev")).with(csrf())).andExpect(status().isOk());

        mvc.perform(get("/api/analytics").with(user("a1@teste.dev")))
            .andExpect(jsonPath("$.xpByDay.length()").value(30)).andExpect(jsonPath("$.xpByDay[29].value").value(85.0))
            .andExpect(jsonPath("$.sessionsByWeek.length()").value(12)).andExpect(jsonPath("$.sessionsByWeek[11].value").value(1.0))
            .andExpect(jsonPath("$.runDistanceKm[0].value").value(5.0)).andExpect(jsonPath("$.runPace[0].value").value(360.0))
            .andExpect(jsonPath("$.missions.fulfilled").value(1)).andExpect(jsonPath("$.week.sessions").value(1));
        mvc.perform(get("/api/analytics").with(user("a2@teste.dev")))
            .andExpect(jsonPath("$.sessionsByWeek[11].value").value(0.0)).andExpect(jsonPath("$.runDistanceKm.length()").value(0))
            .andExpect(jsonPath("$.missions.rate").doesNotExist());
    }

    @Test void mensagensVariamEAberturaTemIntervalo() throws Exception {
        register("a3@teste.dev");
        register("a4@teste.dev");
        mvc.perform(get("/api/messages/open").with(user("a3@teste.dev"))).andExpect(status().isOk()).andExpect(jsonPath("$.context").value("APP_OPEN"));
        mvc.perform(get("/api/messages/open").with(user("a3@teste.dev"))).andExpect(status().isNoContent());
        mvc.perform(get("/api/messages/open").with(user("a4@teste.dev"))).andExpect(status().isOk());

        var first = text("a3@teste.dev", "MISSION_COMPLETED");
        var second = text("a3@teste.dev", "MISSION_COMPLETED");
        if (first.equals(second)) throw new AssertionError("A mesma mensagem apareceu duas vezes seguidas");
        mvc.perform(get("/api/messages").param("context", "QUALQUER").with(user("a3@teste.dev"))).andExpect(status().isBadRequest());
    }

    private String text(String email, String context) throws Exception {
        return mvc.perform(get("/api/messages").param("context", context).with(user(email)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content("""
                {"email":"%s","password":"senha-forte-123","name":"Teste","timezone":"America/Sao_Paulo"}
                """.formatted(email))).andExpect(status().isCreated());
    }
}
