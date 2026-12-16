package dev.ironlog.challenges;

import dev.ironlog.challenges.ChallengeService.*;
import dev.ironlog.identity.*;
import dev.ironlog.progression.Difficulty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/challenges")
class ChallengeController {
    record Form(@NotBlank @Size(max = 100) String name, @Size(max = 500) String description, @NotNull Metric metric,
                @Size(max = 80) String subject, @Positive long target, @NotNull LocalDate startsAt,
                @NotNull LocalDate endsAt, @NotNull Difficulty difficulty) {
        Data data() { return new Data(name, description, metric, subject, target, startsAt, endsAt, difficulty); }
    }

    private final AppUserRepository users;
    private final ChallengeService challenges;
    ChallengeController(AppUserRepository users, ChallengeService challenges) { this.users = users; this.challenges = challenges; }

    @GetMapping List<Challenge> list(Principal p) { var u = user(p); return challenges.list(u.getId(), zone(u)); }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    Map<String, UUID> create(@Valid @RequestBody Form f, Principal p) {
        var u = user(p); return Map.of("id", challenges.create(u.getId(), zone(u), f.data()));
    }

    @PostMapping("/{id}/cancel") @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID id, Principal p) { challenges.cancel(user(p).getId(), id); }

    private AppUser user(Principal p) { return users.findByEmail(p.getName()).orElseThrow(); }
    private static ZoneId zone(AppUser u) { return ZoneId.of(u.getTimezone()); }
}
