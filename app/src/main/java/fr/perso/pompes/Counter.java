package fr.perso.pompes;

/** Base commune : une répétition = en haut, puis en bas, puis de nouveau en haut. Java pur. */
public class Counter {
    public static final long MIN_REP_MS = 500, LOST_MS = 2000;
    private int count;
    private boolean armed, down, good;
    private long topAt, lastGood;
    private double smooth = -1;
    protected String hint;

    public int count() { return count; }
    public String hint() { return hint; }
    /** Vrai quand la position est bonne (sinon les traits sont rouges). */
    public boolean good() { return good; }

    public static double angle(float[] a, float[] b, float[] c) {
        double x = Math.abs(Math.toDegrees(Math.atan2(c[1] - b[1], c[0] - b[0]) - Math.atan2(a[1] - b[1], a[0] - b[0])));
        return x > 180 ? 360 - x : x;
    }

    protected boolean step(double raw, double up, double low, String goDown, String goUp, long now) {
        lastGood = now;
        good = true;
        smooth = smooth < 0 ? raw : (smooth + raw) / 2;
        if (smooth >= up) {
            boolean done = armed && down && now - topAt >= MIN_REP_MS;
            if (done) count++;
            armed = true; down = false; topAt = now;
            hint = goDown;
            return done;
        }
        if (armed && smooth <= low) { down = true; hint = goUp; }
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
