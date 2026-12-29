package fr.perso.verset;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class MainActivity extends Activity {
    private ScrollView shown;

    @Override protected void onResume() {
        super.onResume();
        build();
        start();
    }

    private boolean usageAllowed() {
        AppOpsManager ops = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }
    private boolean ready() { return usageAllowed() && Settings.canDrawOverlays(this); }

    private void start() {
        if (ready() && new Store(this).active()) startForegroundService(new Intent(this, VerseService.class));
    }

    private void build() {
        int position = shown == null ? 0 : shown.getScrollY();
        ScrollView scroll = new ScrollView(this);
        shown = scroll;
        scroll.setBackgroundColor(Ui.BG);
        scroll.setFitsSystemWindows(true);
        LinearLayout page = Ui.column(this);
        scroll.addView(page);
        Store store = new Store(this);
        page.addView(Ui.text(this, "📖 Verset", 32, Ui.INK));
        page.addView(Ui.text(this, "Bible Louis Segond 1910 · versets lus aujourd'hui : " + store.readToday(), 14, Ui.MUTED));

        if (!ready()) {
            LinearLayout card = Ui.card(page, "Autorisations à donner");
            card.addView(Ui.button(this, (usageAllowed() ? "✓ " : "") + "1. Voir quelle appli est ouverte", !usageAllowed(),
                    v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))));
            card.addView(Ui.button(this, (Settings.canDrawOverlays(this) ? "✓ " : "") + "2. Afficher par-dessus les autres applis", !Settings.canDrawOverlays(this),
                    v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())))));
            card.addView(Ui.text(this, "Dans chaque liste, active seulement « Verset ». Si c'est grisé : « Réglages de l'application » (en bas), "
                    + "⋮ → « Autoriser les paramètres restreints ».", 14, Ui.MUTED));
        }

        LinearLayout settings = Ui.card(page, "Réglages");
        Switch active = new Switch(this);
        active.setText("Versets activés");
        active.setTextColor(Ui.INK);
        active.setTextSize(16);
        active.setChecked(store.active());
        active.setOnCheckedChangeListener((b, on) -> {
            new Store(this).prefs.edit().putBoolean("active", on).apply();
            if (on) start(); else stopService(new Intent(this, VerseService.class));
        });
        settings.addView(active);
        choice(settings, "Durée du verset", "seconds", 15, new int[]{5, 10, 15, 20, 30, 45, 60},
                new String[]{"5 s", "10 s", "15 s", "20 s", "30 s", "45 s", "60 s"});
        choice(settings, "Quand", "again", 0, new int[]{0, 1, 5, 15, 30, 60},
                new String[]{"Chaque ouverture", "Après 1 min", "Après 5 min", "Après 15 min", "Après 30 min", "Après 1 h"});
        choice(settings, "Bouton Continuer", "skip", VerseScreen.NEVER, new int[]{VerseScreen.NEVER, 5, 10, 0},
                new String[]{"Jamais", "Après 5 s", "Après 10 s", "Tout de suite"});
        choice(settings, "Taille du texte", "size", 24, new int[]{18, 24, 30, 36}, new String[]{"Petit", "Moyen", "Grand", "Très grand"});
        choice(settings, "Couleurs", "look", 0, new int[]{0, 1, 2, 3}, new String[]{"Nuit", "Parchemin", "Ciel", "Forêt"});
        List<String> themes = Verses.themes(this);
        LinearLayout line = line(settings, "Thème");
        line.addView(spinner(themes.toArray(new String[0]), Math.max(0, themes.indexOf(store.theme())),
                i -> new Store(this).prefs.edit().putString("theme", themes.get(i)).apply()));
        settings.addView(Ui.button(this, "Voir un verset", true, v -> preview()));

        LinearLayout mine = Ui.card(page, "Mes versets");
        mine.addView(Ui.text(this, "Colle ici des versets (Segond 21 par exemple), puis choisis le thème « Mes versets ».", 14, Ui.MUTED));
        EditText reference = field(mine, "Référence (ex. Jean 3:16)");
        EditText words = field(mine, "Texte du verset");
        mine.addView(Ui.button(this, "Ajouter", true, v -> {
            String text = words.getText().toString().replaceAll("\\s+", " ").trim();
            if (text.isEmpty()) return;
            new Store(this).mine(reference.getText().toString().replaceAll("\\s+", " ").trim() + "\t" + text, true);
            build();
        }));
        for (String verse : store.mine()) remover(mine, verse, () -> new Store(this).mine(verse, false));
        if (!store.favorites().isEmpty()) {
            LinearLayout favorites = Ui.card(page, "Mes favoris (" + store.favorites().size() + ")");
            for (String verse : store.favorites()) remover(favorites, verse, () -> new Store(this).favorite(verse, false));
        }

        apps(Ui.card(page, "Sur quelles applications"));

        LinearLayout help = Ui.card(page, "Aide");
        help.addView(Ui.text(this, "Jamais de verset sur les appels, le réveil, les réglages et l'écran d'accueil.\nSur Redmi : active « Démarrage automatique » "
                + "et mets la batterie sur « Aucune restriction ».", 14, Ui.MUTED));
        help.addView(Ui.button(this, "Réglages de l'application", false,
                v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())))));
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            help.addView(Ui.button(this, "Autoriser la notification", false,
                    v -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1)));
        setContentView(scroll);
        scroll.post(() -> scroll.scrollTo(0, position));
    }

    private void preview() {
        Dialog dialog = new Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar_Fullscreen);
        VerseScreen screen = new VerseScreen(this, Verses.next(this), dialog::dismiss, null);
        dialog.setContentView(screen.view);
        Handler handler = new Handler(Looper.getMainLooper());
        long start = SystemClock.elapsedRealtime();
        Runnable tick = new Runnable() {
            @Override public void run() {
                if (!dialog.isShowing()) return;
                if (screen.update(SystemClock.elapsedRealtime() - start)) dialog.dismiss();
                else handler.postDelayed(this, 200);
            }
        };
        dialog.show();
        handler.post(tick);
    }

    private EditText field(LinearLayout card, String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextColor(Ui.INK);
        e.setHintTextColor(Ui.MUTED);
        card.addView(e);
        return e;
    }

    private void remover(LinearLayout card, String verse, Runnable remove) {
        card.addView(Ui.text(this, verse.replace("\t", " — "), 14, Ui.INK));
        card.addView(Ui.button(this, "Retirer", false, v -> new AlertDialog.Builder(this).setMessage("Retirer ce verset ?")
                .setPositiveButton("Oui", (d, w) -> { remove.run(); build(); }).setNegativeButton("Non", null).show()));
    }

    private LinearLayout line(LinearLayout card, String title) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(android.view.Gravity.CENTER_VERTICAL);
        line.addView(Ui.text(this, title, 16, Ui.INK), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(line);
        return line;
    }

    private Spinner spinner(String[] choices, int selected, java.util.function.IntConsumer picked) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, choices);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(selected);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { picked.accept(position); }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        return spinner;
    }

    private void choice(LinearLayout card, String title, String key, int fallback, int[] values, String[] names) {
        int value = new Store(this).get(key, fallback), selected = 0;
        for (int i = 0; i < values.length; i++) if (values[i] == value) selected = i;
        line(card, title).addView(spinner(names, selected, i -> new Store(this).set(key, values[i])));
    }

    private void apps(LinearLayout card) {
        Store store = new Store(this);
        PackageManager pm = getPackageManager();
        Map<String, String[]> apps = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (ResolveInfo info : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String id = info.activityInfo.packageName;
            if (id.equals(getPackageName()) || id.equals("com.android.settings") || id.equals("fr.perso.pompes")) continue;
            String name = info.loadLabel(pm).toString();
            apps.put(name + id, new String[]{name, id});
        }
        List<CheckBox> boxes = new ArrayList<>();
        card.addView(Ui.button(this, "Tout cocher", false, v -> { for (CheckBox b : boxes) b.setChecked(true); }));
        card.addView(Ui.button(this, "Tout décocher", false, v -> { for (CheckBox b : boxes) b.setChecked(false); }));
        for (String[] app : apps.values()) {
            CheckBox box = new CheckBox(this);
            box.setText(app[0]);
            box.setTextColor(Ui.INK);
            box.setTextSize(16);
            box.setChecked(store.wants(app[1]));
            box.setOnCheckedChangeListener((b, on) -> new Store(this).want(app[1], on));
            boxes.add(box);
            card.addView(box);
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) { build(); }
}
