package fr.perso.pompes;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

/** Réglages, compteurs du jour et records, gardés sur le téléphone. Les compteurs repartent à zéro à minuit. */
final class Store {
    static final String PUSHUPS = "pompes", SQUATS = "squats";
    private final SharedPreferences limits, day, settings, stats;

    Store(Context c) {
        limits = c.getSharedPreferences("limits", Context.MODE_PRIVATE);
        day = c.getSharedPreferences("day", Context.MODE_PRIVATE);
        settings = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
        stats = c.getSharedPreferences("stats", Context.MODE_PRIVATE);
        String today = date(new Date());
        if (!today.equals(day.getString("date", ""))) day.edit().clear().putString("date", today).commit();
    }

    private static String date(Date d) { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d); }

    int get(String key, int fallback) { return settings.getInt(key, fallback); }
    void set(String key, int value) { settings.edit().putInt(key, value).apply(); }
    int first(String kind) { return get(kind, kind.equals(SQUATS) ? 20 : 10); }
    int step() { return get("step", 0); }
    int minutes() { return get("minutes", 15); }
    int maxUnlocks() { return get("max", 4); }
    int price(String kind) { return Rules.price(first(kind), step(), unlocks()); }
    boolean canUnlock() { return unlocks() < maxUnlocks(); }

    int quota(String app) { return limits.getInt(app, 0); }
    void setQuota(String app, int quota) {
        if (quota > 0) limits.edit().putInt(app, quota).apply(); else limits.edit().remove(app).apply();
    }
    boolean hasLimits() { return !limits.getAll().isEmpty(); }
    java.util.Set<String> limited() { return limits.getAll().keySet(); }
    long used(String app) { return day.getLong("used:" + app, 0); }
    void addUsed(String app, long seconds) { day.edit().putLong("used:" + app, used(app) + seconds).apply(); }
    /** Si le téléphone a compté plus de temps que nous aujourd'hui, on prend le sien. */
    void atLeastUsed(String app, long seconds) {
        if (seconds > used(app)) day.edit().putLong("used:" + app, seconds).apply();
    }
    /** Minutes gagnées aujourd'hui grâce au sport. */
    int earned(String app) { return day.getInt("earned:" + app, 0); }
    void removeBonus(String app) { day.edit().remove("bonus:" + app).remove("earned:" + app).apply(); }
    void removeAllLimits() { limits.edit().clear().apply(); }
    long remaining(String app) { return Rules.remaining(quota(app), day.getLong("bonus:" + app, 0), used(app)); }
    int unlocks() { return day.getInt("unlocks", 0); }
    void unlock(String app) {
        if (!canUnlock()) return;
        // Le temps gagné compte à partir de maintenant, même si la limite avait été dépassée.
        long bonus = day.getLong("bonus:" + app, 0) + minutes() * 60L + Math.max(0, -remaining(app));
        day.edit().putLong("bonus:" + app, bonus).putInt("unlocks", unlocks() + 1).putInt("earned:" + app, earned(app) + minutes()).remove("warned:" + app).commit();
    }
    /** Vrai une seule fois : pour prévenir qu'il reste une minute. */
    boolean warnOnce(String app) {
        if (day.getBoolean("warned:" + app, false)) return false;
        day.edit().putBoolean("warned:" + app, true).apply();
        return true;
    }

    void addRep(String kind) {
        String key = kind + ":" + date(new Date());
        stats.edit().putInt(key, stats.getInt(key, 0) + 1).apply();
    }
    int today(String kind) { return stats.getInt(kind + ":" + date(new Date()), 0); }
    int total(String kind) {
        int sum = 0;
        for (Map.Entry<String, ?> e : stats.getAll().entrySet()) if (e.getKey().startsWith(kind + ":")) sum += (Integer) e.getValue();
        return sum;
    }
    int record(String kind) {
        int best = 0;
        for (Map.Entry<String, ?> e : stats.getAll().entrySet()) if (e.getKey().startsWith(kind + ":")) best = Math.max(best, (Integer) e.getValue());
        return best;
    }
    /** Jours d'affilée avec au moins un exercice (aujourd'hui peut encore être vide). */
    int streak() {
        Calendar c = Calendar.getInstance();
        int days = 0;
        for (int i = 0; i < 3650; i++) {
            String d = date(c.getTime());
            if (stats.contains(PUSHUPS + ":" + d) || stats.contains(SQUATS + ":" + d)) days++;
            else if (i > 0) break;
            c.add(Calendar.DAY_OF_MONTH, -1);
        }
        return days;
    }
}
