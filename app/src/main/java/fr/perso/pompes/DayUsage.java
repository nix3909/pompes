package fr.perso.pompes;

import java.util.HashMap;
import java.util.Map;

/** Additionne le temps passé devant chaque appli à partir des évènements du téléphone. Java pur. */
public final class DayUsage {
    private final Map<String, Long> millis = new HashMap<>();
    private String current;
    private long since;

    public void opened(String app, long time) {
        if (app.equals(current)) return;
        closed(current, time);
        current = app;
        since = time;
    }

    /** app = null : l'écran s'est éteint. */
    public void closed(String app, long time) {
        if (current == null || app != null && !app.equals(current)) return;
        millis.merge(current, Math.max(0, time - since), Long::sum);
        current = null;
    }

    public Map<String, Long> seconds(long now) {
        Map<String, Long> out = new HashMap<>();
        for (Map.Entry<String, Long> e : millis.entrySet()) out.put(e.getKey(), e.getValue() / 1000);
        if (current != null) out.merge(current, Math.max(0, now - since) / 1000, Long::sum);
        return out;
    }
}
