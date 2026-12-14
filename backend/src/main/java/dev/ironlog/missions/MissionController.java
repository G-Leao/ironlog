package dev.ironlog.missions;

import dev.ironlog.identity.*;
import dev.ironlog.missions.MissionService.*;
import dev.ironlog.progression.Difficulty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/missions")
class MissionController {
    record Form(@NotBlank @Size(max = 100) String title, @Size(max = 500) String description,
                @NotNull MissionService.Type category, @NotNull Difficulty difficulty,
                @NotNull LocalDate plannedDate, LocalDate dueDate) {
        Data data() { return new Data(title, description, category, difficulty, plannedDate, dueDate); }
    }

    private final AppUserRepository users;
    private final MissionService missions;
    MissionController(AppUserRepository users, MissionService missions) { this.users = users; this.missions = missions; }

    @GetMapping List<Mission> list(Principal p) { var u = user(p); return missions.list(u.getId(), zone(u)); }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    Map<String, UUID> create(@Valid @RequestBody Form f, Principal p) {
        var u = user(p); return Map.of("id", missions.create(u.getId(), zone(u), f.data()));
    }

    @PutMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void edit(@PathVariable UUID id, @Valid @RequestBody Form f, Principal p) {
        var u = user(p); missions.edit(u.getId(), zone(u), id, f.data());
    }

    @PostMapping("/{id}/start") @ResponseStatus(HttpStatus.NO_CONTENT)
    void start(@PathVariable UUID id, Principal p) { var u = user(p); missions.start(u.getId(), zone(u), id); }

    @PostMapping("/{id}/cancel") @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID id, Principal p) { var u = user(p); missions.cancel(u.getId(), zone(u), id); }

    @PostMapping("/{id}/complete")
    Map<String, Integer> complete(@PathVariable UUID id, Principal p) {
        var u = user(p); return Map.of("xp", missions.complete(u.getId(), zone(u), id));
    }

    @GetMapping("/{id}/history")
    List<Change> history(@PathVariable UUID id, Principal p) { return missions.history(user(p).getId(), id); }

    private AppUser user(Principal p) { return users.findByEmail(p.getName()).orElseThrow(); }
    private static ZoneId zone(AppUser u) { return ZoneId.of(u.getTimezone()); }
}
