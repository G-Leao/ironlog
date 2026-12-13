package dev.ironlog;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthIsolationTest.Db.class)
class RecoveryPhotoTest {
    @Autowired MockMvc mvc;
    @MockitoBean JavaMailSender mail;

    @Test void redefineSenhaDerrubaSessaoEUsaTokenUmaVez() throws Exception {
        register("f@teste.dev");
        var cookie = login("f@teste.dev", "senha-forte-123").andReturn().getResponse().getCookie("SESSION");
        var old = new MockCookie("SESSION", cookie.getValue());
        mvc.perform(get("/api/me").cookie(old)).andExpect(status().isOk());

        json("/api/auth/password/forgot", "{\"email\":\"f@teste.dev\"}").andExpect(status().isAccepted());
        var sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail, timeout(3000)).send(sent.capture());
        var token = sent.getValue().getText().split("#token=")[1].strip();
        var body = "{\"token\":\"%s\",\"password\":\"outra-senha-456\"}".formatted(token);

        json("/api/auth/password/reset", body).andExpect(status().isNoContent());
        mvc.perform(get("/api/me").cookie(old)).andExpect(status().isUnauthorized());
        login("f@teste.dev", "outra-senha-456").andExpect(status().isNoContent());
        json("/api/auth/password/reset", body).andExpect(status().isBadRequest());
    }

    @Test void fotoEPrivadaEArquivoFalsoERecusado() throws Exception {
        register("g@teste.dev");
        register("h@teste.dev");
        var png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB), "png", png);

        upload("g@teste.dev", png.toByteArray()).andExpect(status().isNoContent());
        upload("g@teste.dev", "nao sou imagem".getBytes()).andExpect(status().isBadRequest());
        mvc.perform(get("/api/profile/photo").with(user("g@teste.dev")))
            .andExpect(content().contentType("image/jpeg"));
        mvc.perform(get("/api/profile/photo").with(user("h@teste.dev"))).andExpect(status().isNotFound());
    }

    private ResultActions upload(String email, byte[] data) throws Exception {
        return mvc.perform(multipart(HttpMethod.PUT, "/api/profile/photo")
            .file(new MockMultipartFile("file", "a.png", "image/png", data))
            .with(user(email)).with(csrf()));
    }

    private ResultActions json(String url, String body) throws Exception {
        return mvc.perform(post(url).with(csrf()).contentType("application/json").content(body));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf()).param("username", email).param("password", password));
    }

    private void register(String email) throws Exception {
        json("/api/auth/register", """
            {"email":"%s","password":"senha-forte-123","name":"Teste","timezone":"America/Sao_Paulo"}
            """.formatted(email)).andExpect(status().isCreated());
    }
}
