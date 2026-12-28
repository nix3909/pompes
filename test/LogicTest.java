import fr.perso.pompes.Advice;
import fr.perso.pompes.DayUsage;
import fr.perso.pompes.RepCounter;
import fr.perso.pompes.Rules;
import fr.perso.pompes.SquatCounter;

public class LogicTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    static float[] p(float x, float y) { return new float[]{x, y}; }
    static long t = 10000;

    /** Corps de côté, mains au sol ; « elbow » = angle du coude voulu. */
    static void pose(RepCounter c, double elbow, int frames) {
        double half = Math.toRadians(elbow / 2);
        float arm = 100, rise = (float) (2 * arm * Math.sin(half)), out = (float) (arm * Math.cos(half));
        float[] wrist = p(100, 500), shoulder = p(100, 500 - rise), bend = p(100 + out, 500 - rise / 2);
        for (int i = 0; i < frames; i++)
            c.add(shoulder, bend, wrist, p(300, 500 - rise * 0.6f), p(400, 500 - rise * 0.4f), t += 100);
    }

    public static void main(String[] args) {
        check(Rules.price(10, 0, 3) == 10 && Rules.price(10, 5, 3) == 25, "prix");
        check(Rules.remaining(30, 900, 1800) == 900, "temps restant");

        RepCounter c = new RepCounter();
        pose(c, 170, 6);
        for (int i = 0; i < 10; i++) { pose(c, 70, 6); pose(c, 170, 6); }
        check(c.count() == 10, "10 pompes, compté " + c.count());
        for (int i = 0; i < 5; i++) { pose(c, 125, 6); pose(c, 170, 6); }
        check(c.count() == 10, "les demi-pompes ne comptent pas");
        for (int i = 0; i < 5; i++) { pose(c, 70, 1); pose(c, 170, 1); }
        check(c.count() == 10, "les gestes trop rapides ne comptent pas");

        // Debout en pliant les bras : refusé.
        RepCounter up = new RepCounter();
        for (int i = 0; i < 40; i++)
            up.add(p(200, 100), p(i % 10 < 5 ? 260 : 200, 180), p(200, 260), p(200, 300), p(200, 420), t += 200);
        check(up.count() == 0, "debout");
        // Genoux hors de l'image : les pompes comptent quand même.
        RepCounter near = new RepCounter();
        for (int i = 0; i < 4; i++) {
            float y = i % 2 == 0 ? 300 : 440;
            for (int k = 0; k < 6; k++)
                near.add(p(100, y), p(i % 2 == 0 ? 100 : 200, (y + 500) / 2), p(100, 500), p(300, y + 40), null, t += 100);
        }
        check(near.count() == 1 && near.good(), "sans les genoux, compté " + near.count());
        // Squats : debout, accroupi, debout.
        SquatCounter squat = new SquatCounter();
        for (int i = 0; i < 11; i++) {
            boolean low = i % 2 == 1;
            float[] ankle = p(200, 500), knee = p(low ? 270 : 200, 400), hip = p(low ? 180 : 200, low ? 390 : 300);
            for (int k = 0; k < 6; k++) squat.add(p(hip[0] + 20, hip[1] - 150), hip, knee, ankle, t += 100);
        }
        check(squat.count() == 5, "5 squats, compté " + squat.count());
        DayUsage day = new DayUsage();
        day.opened("a", 1000); day.closed("a", 61000);
        day.opened("b", 61000); day.opened("b", 70000); day.closed("a", 80000); day.closed(null, 121000);
        day.opened("a", 200000);
        check(day.seconds(230000).get("a") == 90 && day.seconds(230000).get("b") == 60, "temps passé " + day.seconds(230000));
        check(Advice.minutes("com.google.android.youtube", 2) == 60 && Advice.minutes("jeu", 0) == 30
                && Advice.minutes("com.whatsapp", 4) == 0 && Advice.minutes("agenda", -1) == 0, "conseils");
        System.out.println("Logique : OK");
    }
}
