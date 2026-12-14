package dev.ironlog.progression;

public enum Difficulty {
    EASY(25), MODERATE(60), HARD(120), ELITE(220), EXTREME(400);
    final int xp;
    Difficulty(int xp) { this.xp = xp; }
}
