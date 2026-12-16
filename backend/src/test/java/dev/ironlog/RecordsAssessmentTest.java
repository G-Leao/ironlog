package dev.ironlog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthIsolationTest.Db.class)
class RecordsAssessmentTest {
    @Autowired MockMvc mvc;
    private final LocalDate today = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Test void soSuperarMarcaAnteriorViraRecorde() throws Exception {
        register("r1@teste.dev");
        run("r1@teste.dev", 1800).andExpect(jsonPath("$.records.length()").value(0));
        run("r1@teste.dev", 1700).andExpect(jsonPath("$.records[0].metric").value("RUN_BEST_PACE"));
        mvc.perform(get("/api/training/records").with(user("r1@teste.dev")))
            .andExpect(jsonPath("$[?(@.metric=='RUN_BEST_PACE')].value", org.hamcrest.Matchers.hasItem(340.0)));
    }

    @Test void avaliacoesMostramEvolucaoValidamEIsolam() throws Exception {
        register("r2@teste.dev");
        register("r3@teste.dev");
        assess("r2@teste.dev", "PULLUPS_MAX", "5", today.minusDays(30)).andExpect(status().isCreated());
        assess("r2@teste.dev", "PULLUPS_MAX", "8", today).andExpect(status().isCreated());
        assess("r2@teste.dev", "PULLUPS_MAX", "500", today).andExpect(status().isBadRequest());
        assess("r2@teste.dev", "QUALQUER", "5", today).andExpect(status().isBadRequest());
        assess("r2@teste.dev", "PULLUPS_MAX", "5", today.plusDays(1)).andExpect(status().isBadRequest());

        mvc.perform(get("/api/assessments").with(user("r2@teste.dev")))
            .andExpect(jsonPath("$[0].first").value(5.0)).andExpect(jsonPath("$[0].latest").value(8.0))
            .andExpect(jsonPath("$[0].change").value(3.0)).andExpect(jsonPath("$[1].latest").doesNotExist());
        mvc.perform(get("/api/assessments").with(user("r3@teste.dev"))).andExpect(jsonPath("$[0].entries.length()").value(0));
    }

    private ResultActions assess(String email, String code, String value, LocalDate date) throws Exception {
        return mvc.perform(post("/api/assessments").with(user(email)).with(csrf()).contentType("application/json")
            .content("{\"testCode\":\"%s\",\"value\":%s,\"assessedAt\":\"%s\"}".formatted(code, value, date)));
    }

    private ResultActions run(String email, int seconds) throws Exception {
        return mvc.perform(post("/api/training").with(user(email)).with(csrf()).contentType("application/json").content("""
            {"modality":"RUNNING","performedAt":"%s","durationSeconds":%d,"distanceMeters":5000}"""
            .formatted(Instant.now().minusSeconds(30), seconds))).andExpect(status().isCreated());
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content("""
                {"email":"%s","password":"senha-forte-123","name":"Teste","timezone":"America/Sao_Paulo"}
                """.formatted(email))).andExpect(status().isCreated());
    }
}
