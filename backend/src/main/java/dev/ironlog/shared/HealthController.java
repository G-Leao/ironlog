package dev.ironlog.shared;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Verificação de saúde para a plataforma. Não toca no banco e não expõe dados. */
@RestController
class HealthController {
    @GetMapping("/api/health")
    Map<String, String> health() { return Map.of("status", "UP"); }
}
