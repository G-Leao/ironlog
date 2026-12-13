package dev.ironlog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockCookie;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthIsolationTest.Db.class)
class AuthIsolationTest {
    @TestConfiguration(proxyBeanMethods = false)
    static class Db {
        @Bean @ServiceConnection PostgreSQLContainer postgres() { return new PostgreSQLContainer("postgres:18"); }
    }

    @Autowired MockMvc mvc;

    @Test void cadaContaSoEnxergaOsPropriosDados() throws Exception {
        register("a@teste.dev", "Ana").andExpect(status().isCreated());
        register("b@teste.dev", "Bruno").andExpect(status().isCreated());
        check("a@teste.dev", "Ana");
        check("b@teste.dev", "Bruno");
    }

    @Test void recusaAnonimoSenhaErradaEEmailRepetido() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        register("c@teste.dev", "Caio").andExpect(status().isCreated());
        register("C@teste.dev", "Outro").andExpect(status().isConflict());
        login("c@teste.dev", "senha-errada-123").andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.ResultActions register(String email, String name) throws Exception {
        return mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content("""
            {"email":"%s","password":"senha-forte-123","name":"%s","timezone":"America/Sao_Paulo"}
            """.formatted(email, name)));
    }

    private org.springframework.test.web.servlet.ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf()).param("username", email).param("password", password));
    }

    private void check(String email, String name) throws Exception {
        var session = login(email, "senha-forte-123").andExpect(status().isNoContent())
            .andReturn().getResponse().getCookie("SESSION");
        mvc.perform(get("/api/me").cookie(new MockCookie("SESSION", session.getValue())))
            .andExpect(jsonPath("$.email").value(email))
            .andExpect(jsonPath("$.name").value(name));
    }
}
