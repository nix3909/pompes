package fr.perso.pompes;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import java.util.Calendar;
import java.util.Map;

/** Temps passé sur chaque appli depuis minuit, d'après le téléphone. */
final class Usage {
    static Map<String, Long> today(Context c) {
        Calendar midnight = Calendar.getInstance();
        midnight.set(Calendar.HOUR_OF_DAY, 0);
        midnight.set(Calendar.MINUTE, 0);
        midnight.set(Calendar.SECOND, 0);
        midnight.set(Calendar.MILLISECOND, 0);
        long now = System.currentTimeMillis();
        DayUsage day = new DayUsage();
        UsageEvents events = c.getSystemService(UsageStatsManager.class).queryEvents(midnight.getTimeInMillis(), now);
        UsageEvents.Event e = new UsageEvents.Event();
        while (events != null && events.hasNextEvent()) {
            events.getNextEvent(e);
            int type = e.getEventType();
            // 1 = appli affichée, 2 et 23 = quittée, 16 = écran éteint, 26 = téléphone éteint.
            if (type == 1) day.opened(e.getPackageName(), e.getTimeStamp());
            else if (type == 2 || type == 23) day.closed(e.getPackageName(), e.getTimeStamp());
            else if (type == 16 || type == 26) day.closed(null, e.getTimeStamp());
        }
        return day.seconds(now);
    }
}
