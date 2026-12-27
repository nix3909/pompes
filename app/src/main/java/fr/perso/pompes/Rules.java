package fr.perso.pompes;

/** Règles des déblocages. Java pur, testable sans téléphone. */
public final class Rules {
    /** Nombre à faire au prochain déblocage : le prix de départ, plus l'augmentation à chaque fois. */
    public static int price(int first, int step, int unlocksToday) { return first + step * unlocksToday; }
    public static long remaining(int quotaMinutes, long bonusSeconds, long usedSeconds) {
        return quotaMinutes * 60L + bonusSeconds - usedSeconds;
    }
}
