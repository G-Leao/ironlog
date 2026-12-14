package dev.ironlog.progression;

public enum Category {
    ACTIVITY(2), SELF_DECLARED(1), REST(1), CHALLENGE(Integer.MAX_VALUE);
    final int dailyLimit;
    Category(int dailyLimit) { this.dailyLimit = dailyLimit; }

    int xpFor(Difficulty d) {
        return switch (this) {
            case REST -> 10;
            case SELF_DECLARED -> Math.min(d.xp, Difficulty.MODERATE.xp);
            case ACTIVITY, CHALLENGE -> d.xp;
        };
    }
}
