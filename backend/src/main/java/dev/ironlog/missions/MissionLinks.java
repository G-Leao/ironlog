package dev.ironlog.missions;

import dev.ironlog.progression.Difficulty;
import java.time.*;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Service;

/** Porta de entrada do módulo de treinos para as missões. */
@Service
public class MissionLinks {
    private final MissionService missions;
    public record Commitments(int fulfilled, int missed) {}

    MissionLinks(MissionService missions) { this.missions = missions; }

    public int completeBySession(UUID user, ZoneId zone, UUID missionId, String modality, UUID sessionId,
                                 LocalDate date, Function<Difficulty, Integer> grant) {
        return missions.completeBySession(user, zone, missionId, modality, sessionId, date, grant);
    }

    public Commitments commitments(UUID user, ZoneId zone, LocalDate from, LocalDate to) {
        return missions.commitments(user, zone, from, to);
    }

    public Difficulty ceiling(UUID user) { return missions.ceiling(user); }

    public void reopenBySession(UUID user, ZoneId zone, UUID sessionId) {
        missions.reopenBySession(user, zone, sessionId);
    }
}
