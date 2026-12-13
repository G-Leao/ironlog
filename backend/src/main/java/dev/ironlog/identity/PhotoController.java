package dev.ironlog.identity;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.*;
import java.security.Principal;
import java.util.*;
import javax.imageio.ImageIO;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/profile/photo")
class PhotoController {
    private static final int SIZE = 256;
    private final AppUserRepository users;
    private final JdbcClient db;

    PhotoController(AppUserRepository users, JdbcClient db) { this.users = users; this.db = db; }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void upload(@RequestParam("file") MultipartFile file, Principal p) throws IOException {
        db.sql("""
                insert into profile_photo (user_id, content, mime_type) values (?, ?, 'image/jpeg')
                on conflict (user_id) do update set content = excluded.content""")
            .params(id(p), squareJpeg(file)).update();
    }

    @GetMapping
    ResponseEntity<byte[]> get(Principal p) {
        return db.sql("select content from profile_photo where user_id = ?").param(id(p))
            .query((rs, i) -> rs.getBytes(1)).optional()
            .map(b -> ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.noStore()).body(b))
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(Principal p) {
        db.sql("delete from profile_photo where user_id = ?").param(id(p)).update();
    }

    private UUID id(Principal p) { return users.findByEmail(p.getName()).orElseThrow().getId(); }

    // Recodificar descarta metadados (inclusive GPS) e qualquer conteúdo que não seja imagem.
    private static byte[] squareJpeg(MultipartFile file) throws IOException {
        try (var in = ImageIO.createImageInputStream(file.getInputStream())) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw invalid();
            var reader = readers.next();
            try {
                var format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!Set.of("jpeg", "png").contains(format)) throw invalid();
                reader.setInput(in);
                // Confere as dimensões antes de decodificar, para evitar estouro de memória.
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 25_000_000L) throw invalid();
                var src = reader.read(0);
                int side = Math.min(src.getWidth(), src.getHeight());
                int x = (src.getWidth() - side) / 2, y = (src.getHeight() - side) / 2;
                var out = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
                var g = out.createGraphics();
                g.drawImage(src, 0, 0, SIZE, SIZE, x, y, x + side, y + side, Color.BLACK, null);
                g.dispose();
                var bytes = new ByteArrayOutputStream();
                ImageIO.write(out, "jpeg", bytes);
                return bytes.toByteArray();
            } finally {
                reader.dispose();
            }
        }
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Envie uma imagem JPEG ou PNG válida.");
    }
}
