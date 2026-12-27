package fr.perso.pompes;

/** Compte les squats vus de côté (pixels, y vers le bas). Java pur. */
public final class SquatCounter extends Counter {
    public static final double UP = 155, DOWN = 105;

    public SquatCounter() { hint = "Mets-toi debout, de côté."; }

    public boolean add(float[] shoulder, float[] hip, float[] knee, float[] ankle, long now) {
        // Buste relevé et pieds sous les hanches : allongé ou assis par terre, rien ne compte.
        if (Math.abs(shoulder[1] - hip[1]) < Math.abs(shoulder[0] - hip[0]) * 0.8f || shoulder[1] >= hip[1])
            return refuse("Tiens-toi debout, le buste droit.", now);
        if (ankle[1] <= hip[1]) return refuse("Garde les pieds au sol.", now);
        return step(angle(hip, knee, ankle), UP, DOWN, "Descends les fesses.", "Remonte, jambes tendues.", now);
    }
}
