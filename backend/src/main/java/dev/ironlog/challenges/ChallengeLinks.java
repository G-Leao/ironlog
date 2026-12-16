package dev.ironlog.challenges;

import java.time.ZoneId;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Porta de entrada do módulo de treinos para os desafios. */
@Service
public class ChallengeLinks {
    private final ChallengeService challenges;
    ChallengeLinks(ChallengeService challenges) { this.challenges = challenges; }

    /** Conclui desafios que atingiram a meta e desfaz os que deixaram de atingir por correção de treino. */
    public void reconcile(UUID user, ZoneId zone) { challenges.reconcile(user, zone); }
}
