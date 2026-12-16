package dev.ironlog.training;

import dev.ironlog.identity.*;
import dev.ironlog.training.TrainingService.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/training")
class TrainingController {
    record SetBody(@NotBlank @Size(max = 80) String exercise, @Min(1) @Max(1000) Integer reps,
                   @DecimalMin("0") @DecimalMax("1000") BigDecimal loadKg, @Min(1) @Max(7200) Integer durationSeconds) {}
    record JudoBody(@NotBlank String type, @Size(max = 300) String techniques, @Min(0) @Max(100) Integer randoriRounds) {}
    record Body(@NotNull Modality modality, @NotNull Instant performedAt, @Min(300) @Max(21600) int durationSeconds,
                @Size(max = 500) String notes, UUID missionId, @Min(100) @Max(100000) Integer distanceMeters,
                @Size(max = 50) List<@Valid SetBody> sets, @Valid JudoBody judo) {
        Form form() {
            return new Form(modality, performedAt, durationSeconds, notes, missionId, distanceMeters,
                sets == null ? List.of() : sets.stream().map(s -> new SetIn(s.exercise(), s.reps(), s.loadKg(), s.durationSeconds())).toList(),
                judo == null ? null : new JudoIn(judo.type(), judo.techniques(), judo.randoriRounds()));
        }
    }

    private final AppUserRepository users;
    private final TrainingService training;
    TrainingController(AppUserRepository users, TrainingService training) { this.users = users; this.training = training; }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    Result register(@Valid @RequestBody Body b, Principal p) {
        var u = user(p); return training.register(u.getId(), zone(u), b.form());
    }

    @GetMapping List<Session> list(Principal p) { return training.list(user(p).getId()); }

    @GetMapping("/records") List<Best> records(Principal p) { return training.records(user(p).getId()); }

    @PostMapping("/{id}/void") @ResponseStatus(HttpStatus.NO_CONTENT)
    void voidSession(@PathVariable UUID id, Principal p) { var u = user(p); training.voidSession(u.getId(), zone(u), id); }

    private AppUser user(Principal p) { return users.findByEmail(p.getName()).orElseThrow(); }
    private static ZoneId zone(AppUser u) { return ZoneId.of(u.getTimezone()); }
}
