package dev.ironlog;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.stream.*;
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
class ConsistencyChallengesTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcClient db;
    private final LocalDate today = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Test void consistenciaIgnoraDescansoEContaPerdidas() throws Exception {
        var u = "k1@teste.dev";
        register(u);
        var done = mission(u, "CUSTOM");
        var late = mission(u, "CUSTOM");
        var rest = mission(u, "REST");
        mvc.perform(post("/api/missions/{id}/complete", done).with(user(u)).with(csrf())).andExpect(status().isOk());
        mvc.perform(post("/api/missions/{id}/complete", rest).with(user(u)).with(csrf())).andExpect(status().isOk());
        db.sql("update mission set planned_date = ?, due_date = ? where id = ?")
            .params(today.minusDays(2), today.minusDays(1), UUID.fromString(late)).update();
        mvc.perform(get("/api/consistency").with(user(u)))
            .andExpect(jsonPath("$.week.fulfilled").value(1)).andExpect(jsonPath("$.week.missed").value(1))
            .andExpect(jsonPath("$.week.rate").value(50));
    }

    @Test void avisaAposSeisDiasSeguidosDeTreino() throws Exception {
        var u = "k2@teste.dev";
        register(u);
        for (int n = 0; n < 6; n++) {
            mvc.perform(post("/api/training").with(user(u)).with(csrf()).contentType("application/json").content("""
                    {"modality":"MOBILITY","performedAt":"%s","durationSeconds":600}""".formatted(Instant.now().minus(n, ChronoUnit.DAYS).minusSeconds(30))))
                .andExpect(status().isCreated());
        }
        mvc.perform(get("/api/recovery").with(user(u)))
            .andExpect(jsonPath("$.consecutiveDays").value(6)).andExpect(jsonPath("$.warning").value(true));
    }

    @Test void sistemaSugereDesafioPelaSemanaEAceitaUmaVez() throws Exception {
        var u = "k3@teste.dev";
        register(u);
        var week = IntStream.rangeClosed(1, 7).mapToObj(i -> i <= 4
            ? "{\"weekday\":%d,\"kind\":\"TRAINING\",\"activities\":[\"RUNNING\"]}".formatted(i)
            : "{\"weekday\":%d,\"kind\":\"REST\"}".formatted(i)).collect(Collectors.joining(",", "{\"days\":[", "]}"));
        mvc.perform(put("/api/availability").with(user(u)).with(csrf()).contentType("application/json").content(week)).andExpect(status().isNoContent());

        mvc.perform(get("/api/challenges/suggestions").with(user(u)))
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[?(@.kind=='SESSIONS_PLAN')].target", hasItem(6)));
        mvc.perform(post("/api/challenges/suggestions/SESSIONS_PLAN/accept").with(user(u)).with(csrf())).andExpect(status().isCreated());
        mvc.perform(post("/api/challenges/suggestions/SESSIONS_PLAN/accept").with(user(u)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/challenges").with(user(u))).andExpect(jsonPath("$[0].origin").value("SYSTEM"));
    }

    @Test void melhorarRecordeExigeMarcaAnteriorEConcluiAoSuperar() throws Exception {
        var u = "k4@teste.dev";
        register(u);
        challenge(u).andExpect(status().isBadRequest());
        run(u, Instant.now().minus(10, ChronoUnit.DAYS), 1800).andExpect(status().isCreated());
        challenge(u).andExpect(status().isCreated());
        run(u, Instant.now().minusSeconds(30), 1700).andExpect(status().isCreated());
        mvc.perform(get("/api/challenges").with(user(u)))
            .andExpect(jsonPath("$[0].status").value("COMPLETED")).andExpect(jsonPath("$[0].progress").value(1));
    }

    private ResultActions challenge(String email) throws Exception {
        return mvc.perform(post("/api/challenges").with(user(email)).with(csrf()).contentType("application/json").content("""
            {"name":"Melhorar ritmo","metric":"PR_BEAT","subject":"RUN_BEST_PACE","target":1,"startsAt":"%s","endsAt":"%s","difficulty":"HARD"}"""
            .formatted(today, today.plusDays(6))));
    }

    private ResultActions run(String email, Instant when, int seconds) throws Exception {
        return mvc.perform(post("/api/training").with(user(email)).with(csrf()).contentType("application/json").content("""
            {"modality":"RUNNING","performedAt":"%s","durationSeconds":%d,"distanceMeters":5000}""".formatted(when, seconds)));
    }

    private String mission(String email, String category) throws Exception {
        return mvc.perform(post("/api/missions").with(user(email)).with(csrf()).contentType("application/json").content("""
                {"title":"Teste","category":"%s","difficulty":"EASY","plannedDate":"%s"}""".formatted(category, today)))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString().split("\"")[3];
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content("""
                {"email":"%s","password":"senha-forte-123","name":"Teste","timezone":"America/Sao_Paulo"}
                """.formatted(email))).andExpect(status().isCreated());
    }
}
