package dev.ironlog;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthIsolationTest.Db.class)
class SecurityTest {
    @Autowired MockMvc mvc;

    @Test void cabecalhosDeSegurancaEmTodaResposta() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized())
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("Referrer-Policy", "no-referrer"))
            .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")));
    }

    @Test void todoEndpointDeDadosExigeLogin() throws Exception {
        for (var path : List.of("/api/me", "/api/missions", "/api/training", "/api/training/records", "/api/challenges",
                "/api/challenges/suggestions", "/api/suggestions", "/api/analytics", "/api/progression", "/api/availability",
                "/api/assessments", "/api/messages/open", "/api/consistency", "/api/recovery", "/api/profile/photo")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
    }

    @Test void escritaSemTokenCsrfEBloqueada() throws Exception {
        mvc.perform(post("/api/missions").with(user("qualquer@teste.dev")).contentType("application/json").content("{}"))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/login").param("username", "a@teste.dev").param("password", "x"))
            .andExpect(status().isForbidden());
    }
}
