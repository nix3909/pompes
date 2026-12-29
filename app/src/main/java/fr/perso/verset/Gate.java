package fr.perso.verset;

import java.util.HashMap;
import java.util.Map;

/** Décide quand montrer un verset. Java pur. */
public final class Gate {
    private static final long QUICK_RETURN_MS = 3000;
    private final Map<String, Long> left = new HashMap<>(), read = new HashMap<>();
    private String last = "";

    /** « app » est passée devant. Vrai s'il faut montrer un verset. */
    public boolean opened(String app, boolean wanted, long cooldownMs, long now) {
        if (app.equals(last)) return false;
        left.put(last, now);
        last = app;
        if (!wanted) return false;
        Long away = left.get(app), seen = read.get(app);
        // Un aller-retour éclair (appareil photo, autorisation) n'est pas une nouvelle ouverture.
        if (away != null && now - away < QUICK_RETURN_MS && seen != null) return false;
        return seen == null || now - seen >= cooldownMs;
    }

    /** Le verset a été lu jusqu'au bout. */
    public void finished(String app, long now) { read.put(app, now); }

    /** Écran éteint : la prochaine ouverture compte comme une nouvelle. */
    public void reset() {
        last = "";
        left.clear();
    }
}
