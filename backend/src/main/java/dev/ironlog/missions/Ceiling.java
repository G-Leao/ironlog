package dev.ironlog.missions;

import dev.ironlog.progression.Difficulty;

/** Teto de dificuldade pelo histórico recente. */
final class Ceiling {
    private Ceiling() {}

    static Difficulty of(int daysSinceJoin, int completedLast28Days) {
        if (daysSinceJoin < 14 || completedLast28Days < 4) return Difficulty.HARD;
        return completedLast28Days < 12 ? Difficulty.ELITE : Difficulty.EXTREME;
    }

    static Difficulty apply(Difficulty chosen, Difficulty ceiling) {
        return chosen.compareTo(ceiling) <= 0 ? chosen : ceiling;
    }
}
