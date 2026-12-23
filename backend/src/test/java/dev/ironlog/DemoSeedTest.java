package dev.ironlog;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "demo.enabled=true")
@AutoConfigureMockMvc
@Import(AuthIsolationTest.Db.class)
class DemoSeedTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcClient db;
    @Autowired @Qualifier("demoSeeder") ApplicationRunner seeder;

    @Test void seedRodaDuasVezesSemDuplicar() throws Exception {
        var before = counts();
        seeder.run(null);
        assertEquals(before, counts());
        assertFalse(before.startsWith("0"));
        mvc.perform(post("/api/auth/login").with(csrf()).param("username", "demo@ironlog.dev").param("password", "Demo@2026"))
            .andExpect(status().isNoContent());
    }

    @Test void visitanteNaoAlteraOPerfilDaDemo() throws Exception {
        mvc.perform(put("/api/profile").with(csrf()).with(user("demo@ironlog.dev")).contentType("application/json")
                .content("{\"name\":\"Outro\",\"timezone\":\"America/Sao_Paulo\"}"))
            .andExpect(status().isForbidden());
    }

    private String counts() {
        return db.sql("""
                select concat_ws(',', (select count(*) from training_session), (select count(*) from mission),
                  (select count(*) from challenge), (select count(*) from xp_transaction), (select count(*) from app_user))""")
            .query(String.class).single();
    }
}
