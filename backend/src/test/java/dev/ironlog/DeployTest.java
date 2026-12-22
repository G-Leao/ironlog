package dev.ironlog;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
class DeployTest {
    @Autowired MockMvc mvc;

    @Test void saudeEPublicaEPaginasTemPoliticaPropria() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        // Rotas fora de /api não exigem login (a página decide) e levam a política de conteúdo da página.
        mvc.perform(get("/qualquer-rota")).andExpect(result -> assertNotEquals(401, result.getResponse().getStatus()))
            .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")));
    }

    @Test void apiInexistenteContinuaProtegidaEComPoliticaRestrita() throws Exception {
        mvc.perform(get("/api/nao-existe")).andExpect(status().isUnauthorized())
            .andExpect(header().string("Content-Security-Policy", containsString("default-src 'none'")));
    }
}
