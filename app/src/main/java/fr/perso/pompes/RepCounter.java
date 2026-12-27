package fr.perso.pompes;

/** Compte les pompes à partir des points du corps vus de côté (pixels, y vers le bas). Java pur. */
public final class RepCounter {
    public static final double UP = 145, DOWN = 110;
    public static final long MIN_REP_MS = 500, LOST_MS = 2000;
    private int count;
    private boolean armed, down, good;
    private long topAt, lastGood;
    private double smooth = -1;
    private String hint = "Mets-toi en position de pompe, de côté.";

    public int count() { return count; }
    public String hint() { return hint; }
    /** Vrai quand la position est bonne (sinon les traits sont rouges). */
    public boolean good() { return good; }

    public static double angle(float[] a, float[] b, float[] c) {
        double x = Math.abs(Math.toDegrees(Math.atan2(c[1] - b[1], c[0] - b[0]) - Math.atan2(a[1] - b[1], a[0] - b[0])));
        return x > 180 ? 360 - x : x;
    }

    /** Ajoute une image ; renvoie vrai quand une pompe vient d'être validée. */
    public boolean add(float[] shoulder, float[] elbow, float[] wrist, float[] hip, float[] knee, long now) {
        float dx = Math.abs(shoulder[0] - hip[0]), dy = Math.abs(shoulder[1] - hip[1]);
        // Corps à l'horizontale, mains sous les épaules, dos et jambes alignés : sinon rien ne compte.
        if (dy > dx) return refuse("Allonge-toi : le corps doit être à l'horizontale.", now);
        if (wrist[1] <= shoulder[1]) return refuse("Pose les mains au sol, sous les épaules.", now);
        if (knee != null && angle(shoulder, hip, knee) < 130) return refuse("Garde le dos et les jambes droits.", now);
        lastGood = now;
        good = true;
        double raw = angle(shoulder, elbow, wrist);
        smooth = smooth < 0 ? raw : (smooth + raw) / 2;
        if (smooth >= UP) {
            boolean done = armed && down && now - topAt >= MIN_REP_MS;
            if (done) count++;
            armed = true; down = false; topAt = now;
            hint = "Descends.";
            return done;
        }
        if (armed && smooth <= DOWN) { down = true; hint = "Remonte, bras tendus."; }
        return false;
    }

    /** Personne n'est visible, ou mauvaise position. */
    public boolean refuse(String why, long now) {
        hint = why;
        good = false;
        if (now - lastGood > LOST_MS) { armed = false; down = false; smooth = -1; }
        return false;
    }
}
