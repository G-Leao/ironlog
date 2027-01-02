package dev.ironlog;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthIsolationTest.Db.class)
class AccountPrivacyTest {
    @Autowired MockMvc mvc;

    @Test void exportaOsPropriosDadosSemSenhaNemHash() throws Exception {
        register("exporta@teste.dev").andExpect(status().isCreated());
        mvc.perform(get("/api/account/export").with(user("exporta@teste.dev")))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(header().string("Permissions-Policy", containsString("geolocation=()")))
            .andExpect(content().string(containsString("exporta@teste.dev")))
            .andExpect(content().string(not(containsString("password"))))
            .andExpect(content().string(not(containsString("$argon2"))));
    }

    @Test void exportacaoEExclusaoExigemLogin() throws Exception {
        mvc.perform(get("/api/account/export")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/account").with(csrf()).contentType("application/json")
                .content("{\"password\":\"senha-forte-123\"}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin").with(user("qualquer@teste.dev"))).andExpect(status().isNotFound());
    }

    @Test void exclusaoExigeSenhaCertaEApagaAConta() throws Exception {
        register("apaga@teste.dev").andExpect(status().isCreated());
        mvc.perform(delete("/api/account").with(user("apaga@teste.dev")).with(csrf())
                .contentType("application/json").content("{\"password\":\"senha-errada-123\"}"))
            .andExpect(status().isForbidden());
        mvc.perform(delete("/api/account").with(user("apaga@teste.dev")).with(csrf())
                .contentType("application/json").content("{\"password\":\"senha-forte-123\"}"))
            .andExpect(status().isNoContent());
        // Sem conta, o login volta a ser recusado e o e-mail pode ser reutilizado.
        mvc.perform(post("/api/auth/login").with(csrf())
                .param("username", "apaga@teste.dev").param("password", "senha-forte-123"))
            .andExpect(status().isUnauthorized());
        register("apaga@teste.dev").andExpect(status().isCreated());
    }

    private org.springframework.test.web.servlet.ResultActions register(String email) throws Exception {
        return mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content("""
            {"email":"%s","password":"senha-forte-123","name":"Teste","timezone":"America/Sao_Paulo"}
            """.formatted(email)));
    }
}
