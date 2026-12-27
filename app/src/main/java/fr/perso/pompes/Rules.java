package fr.perso.pompes;

/** Règles des déblocages. Java pur, testable sans téléphone. */
public final class Rules {
    public static final int FIRST_PRICE = 10, PRICE_STEP = 5, MAX_UNLOCKS = 4, BONUS_SECONDS = 15 * 60;

    /** Nombre de pompes du prochain déblocage : 10, 15, 20, 25. */
    public static int price(int unlocksToday) { return FIRST_PRICE + PRICE_STEP * unlocksToday; }
    public static boolean canUnlock(int unlocksToday) { return unlocksToday < MAX_UNLOCKS; }
    public static long remaining(int quotaMinutes, long bonusSeconds, long usedSeconds) {
        return quotaMinutes * 60L + bonusSeconds - usedSeconds;
    }
}
