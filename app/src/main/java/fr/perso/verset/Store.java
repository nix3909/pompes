package fr.perso.verset;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Réglages, favoris et versets personnels, gardés sur le téléphone. */
final class Store {
    final SharedPreferences prefs;

    Store(Context c) { prefs = c.getSharedPreferences("verset", Context.MODE_PRIVATE); }

    boolean active() { return prefs.getBoolean("active", true); }
    int get(String key, int fallback) { return prefs.getInt(key, fallback); }
    void set(String key, int value) { prefs.edit().putInt(key, value).apply(); }
    String theme() { return prefs.getString("theme", Verses.ALL); }

    private Set<String> strings(String key) { return new HashSet<>(prefs.getStringSet(key, new HashSet<>())); }
    private void toggle(String key, String value, boolean on) {
        Set<String> set = strings(key);
        if (on) set.add(value); else set.remove(value);
        prefs.edit().putStringSet(key, set).apply();
    }
    boolean wants(String app) { return !strings("off").contains(app); }
    void want(String app, boolean on) { toggle("off", app, !on); }
    Set<String> favorites() { return strings("favorites"); }
    void favorite(String verse, boolean on) { toggle("favorites", verse, on); }
    Set<String> mine() { return strings("mine"); }
    void mine(String verse, boolean on) { toggle("mine", verse, on); }

    private String today() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }
    int readToday() { return today().equals(prefs.getString("day", "")) ? prefs.getInt("count", 0) : 0; }
    void countRead() { prefs.edit().putInt("count", readToday() + 1).putString("day", today()).apply(); }
}
