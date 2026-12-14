package dev.ironlog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.*;
import java.util.stream.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthIsolationTest.Db.class)
class SuggestionTest {
    @Autowired MockMvc mvc;

    @Test void sugerePelaSemanaEAceitaUmaUnicaVez() throws Exception {
        var email = "s1@teste.dev";
        mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content("""
                {"email":"%s","password":"senha-forte-123","name":"Teste","timezone":"America/Sao_Paulo"}
                """.formatted(email))).andExpect(status().isCreated());
        var week = IntStream.rangeClosed(1, 7)
            .mapToObj(i -> "{\"weekday\":%d,\"kind\":\"TRAINING\",\"activities\":[\"RUNNING\"]}".formatted(i))
            .collect(Collectors.joining(",", "{\"days\":[", "]}"));
        mvc.perform(put("/api/availability").with(user(email)).with(csrf()).contentType("application/json").content(week))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/suggestions").with(user(email))).andExpect(jsonPath("$.length()").value(1));

        var url = "/api/suggestions/" + LocalDate.now(ZoneId.of("America/Sao_Paulo")) + "/RUNNING/accept";
        mvc.perform(post(url).with(user(email)).with(csrf())).andExpect(status().isCreated());
        mvc.perform(post(url).with(user(email)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/missions").with(user(email))).andExpect(jsonPath("$[0].origin").value("SYSTEM"));
    }
}
