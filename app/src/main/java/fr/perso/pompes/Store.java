package fr.perso.pompes;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Réglages et compteurs du jour, gardés sur le téléphone. Tout repart à zéro à minuit. */
final class Store {
    private final SharedPreferences limits, day;

    Store(Context c) {
        limits = c.getSharedPreferences("limits", Context.MODE_PRIVATE);
        day = c.getSharedPreferences("day", Context.MODE_PRIVATE);
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        if (!today.equals(day.getString("date", ""))) day.edit().clear().putString("date", today).commit();
    }

    int quota(String app) { return limits.getInt(app, 0); }
    void setQuota(String app, int minutes) {
        if (minutes > 0) limits.edit().putInt(app, minutes).apply(); else limits.edit().remove(app).apply();
    }
    boolean hasLimits() { return !limits.getAll().isEmpty(); }
    java.util.Set<String> limited() { return limits.getAll().keySet(); }
    long used(String app) { return day.getLong("used:" + app, 0); }
    void addUsed(String app, long seconds) { day.edit().putLong("used:" + app, used(app) + seconds).apply(); }
    long remaining(String app) { return Rules.remaining(quota(app), day.getLong("bonus:" + app, 0), used(app)); }
    int unlocks() { return day.getInt("unlocks", 0); }
    void unlock(String app) {
        if (!Rules.canUnlock(unlocks())) return;
        // Le bonus donne 15 minutes à partir de maintenant, même si la limite avait été dépassée.
        long bonus = day.getLong("bonus:" + app, 0) + Rules.BONUS_SECONDS + Math.max(0, -remaining(app));
        day.edit().putLong("bonus:" + app, bonus).putInt("unlocks", unlocks() + 1).commit();
    }
}
