package dev.ironlog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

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
class ProfilePlanningTest {
    @Autowired MockMvc mvc;

    @Test void editaPerfilESalvaSemanaSemVazarParaOutraConta() throws Exception {
        register("d@teste.dev");
        register("e@teste.dev");

        mvc.perform(put("/api/profile").with(user("d@teste.dev")).with(csrf()).contentType("application/json")
                .content("{\"name\":\"Novo Nome\",\"timezone\":\"America/Manaus\"}"))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/me").with(user("d@teste.dev")))
            .andExpect(jsonPath("$.name").value("Novo Nome"));

        var days = IntStream.rangeClosed(1, 7)
            .mapToObj(i -> "{\"weekday\":%d,\"kind\":\"REST\"}".formatted(i))
            .collect(Collectors.joining(",", "{\"days\":[", "]}"));
        mvc.perform(put("/api/availability").with(user("d@teste.dev")).with(csrf())
                .contentType("application/json").content(days))
            .andExpect(status().isNoContent());

        mvc.perform(get("/api/availability").with(user("d@teste.dev")))
            .andExpect(jsonPath("$.length()").value(7));
        mvc.perform(get("/api/availability").with(user("e@teste.dev")))
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test void bloqueiaNaSextaTentativa() throws Exception {
        for (int i = 0; i < 5; i++) tryLogin().andExpect(status().isUnauthorized());
        tryLogin().andExpect(status().isTooManyRequests());
    }

    private org.springframework.test.web.servlet.ResultActions tryLogin() throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf())
            .param("username", "alvo@teste.dev").param("password", "errada-12345"));
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content("""
                {"email":"%s","password":"senha-forte-123","name":"Teste","timezone":"America/Sao_Paulo"}
                """.formatted(email)))
            .andExpect(status().isCreated());
    }
}
