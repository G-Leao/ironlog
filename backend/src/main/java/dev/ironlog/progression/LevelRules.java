package dev.ironlog.progression;

public final class LevelRules {
    private LevelRules() {}

    public static long xpForLevel(int level) { return 25L * (level - 1) * (level + 2); }

    public static int levelFor(long xp) {
        int level = 1;
        while (xpForLevel(level + 1) <= xp) level++;
        return level;
    }

    public static String rankFor(int level) {
        return level >= 35 ? "Tungstênio" : level >= 20 ? "Titânio" : level >= 10 ? "Aço" : level >= 5 ? "Ferro" : "Base";
    }
}
