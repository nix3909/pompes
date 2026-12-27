package fr.perso.pompes;

/** Compte les pompes à partir des points du corps vus de côté (pixels, y vers le bas). Java pur. */
public final class RepCounter extends Counter {
    public static final double UP = 145, DOWN = 110;

    public RepCounter() { hint = "Mets-toi en position de pompe, de côté."; }

    /** Ajoute une image ; renvoie vrai quand une pompe vient d'être validée. */
    public boolean add(float[] shoulder, float[] elbow, float[] wrist, float[] hip, float[] knee, long now) {
        float dx = Math.abs(shoulder[0] - hip[0]), dy = Math.abs(shoulder[1] - hip[1]);
        // Corps à l'horizontale, mains sous les épaules, dos et jambes alignés : sinon rien ne compte.
        if (dy > dx) return refuse("Allonge-toi : le corps doit être à l'horizontale.", now);
        if (wrist[1] <= shoulder[1]) return refuse("Pose les mains au sol, sous les épaules.", now);
        if (knee != null && angle(shoulder, hip, knee) < 130) return refuse("Garde le dos et les jambes droits.", now);
        return step(angle(shoulder, elbow, wrist), UP, DOWN, "Descends.", "Remonte, bras tendus.", now);
    }
}
