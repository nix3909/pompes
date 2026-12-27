package fr.perso.pompes;

import android.Manifest;
import android.app.Activity;
import android.app.AppOpsManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class MainActivity extends Activity {
    private static final int[] MINUTES = {0, 1, 5, 10, 15, 30, 45, 60, 90, 120, 180};

    @Override protected void onResume() {
        super.onResume();
        build();
        if (ready() && new Store(this).hasLimits()) startForegroundService(new Intent(this, MonitorService.class));
    }

    private boolean usageAllowed() {
        AppOpsManager ops = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }
    private boolean cameraAllowed() { return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED; }
    private boolean ready() { return usageAllowed() && Settings.canDrawOverlays(this) && cameraAllowed(); }

    private boolean helpOpen;

    private void build() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setFitsSystemWindows(true);
        LinearLayout page = Ui.column(this);
        scroll.addView(page);
        Store store = new Store(this);
        page.addView(Ui.text(this, "💪 Pompes", 32, Ui.INK));

        if (!ready()) {
            LinearLayout card = Ui.card(page, "Autorisations à donner");
            step(card, "1. Voir le temps passé sur les applis", usageAllowed(),
                    v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
            step(card, "2. Afficher par-dessus les autres applis", Settings.canDrawOverlays(this),
                    v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
            step(card, "3. Utiliser la caméra", cameraAllowed(), v -> askCamera());
            card.addView(Ui.text(this, "Si 1 ou 2 est grisé : ouvre « Aide » en bas, puis les réglages de l'application, ⋮ → « Autoriser les paramètres restreints ».", 14, Ui.MUTED));
        }

        LinearLayout today = Ui.card(page, "Aujourd'hui");
        today.addView(Ui.text(this, store.today(Store.PUSHUPS) + " pompes   ·   " + store.today(Store.SQUATS) + " squats", 26, Ui.MINT));
        today.addView(Ui.text(this, "🔥 " + store.streak() + " jour(s) d'affilée\n🏆 Record : " + store.record(Store.PUSHUPS) + " pompes, "
                + store.record(Store.SQUATS) + " squats\nDepuis le début : " + store.total(Store.PUSHUPS) + " pompes, "
                + store.total(Store.SQUATS) + " squats", 15, Ui.MUTED));
        today.addView(Ui.button(this, "Entraînement pompes", true, v -> train(Store.PUSHUPS)));
        today.addView(Ui.button(this, "Entraînement squats", true, v -> train(Store.SQUATS)));

        LinearLayout rules = Ui.card(page, "Mes règles");
        choice(rules, "Pompes pour débloquer", Store.PUSHUPS, store.first(Store.PUSHUPS), new int[]{3, 5, 8, 10, 15, 20, 30}, "");
        choice(rules, "Squats pour débloquer", Store.SQUATS, store.first(Store.SQUATS), new int[]{5, 10, 15, 20, 30, 50}, "");
        choice(rules, "En plus à chaque fois", "step", store.step(), new int[]{0, 1, 2, 3, 5, 10}, "+");
        choice(rules, "Minutes gagnées", "minutes", store.minutes(), new int[]{5, 10, 15, 20, 30, 60}, "");
        choice(rules, "Déblocages par jour", "max", store.maxUnlocks(), new int[]{1, 2, 3, 4, 6, 10, 20}, "");
        rules.addView(Ui.text(this, "Utilisés aujourd'hui : " + store.unlocks() + " / " + store.maxUnlocks(), 14, Ui.MUTED));

        apps(Ui.card(page, "Temps permis par jour"), store);

        LinearLayout help = Ui.card(page, null);
        LinearLayout inside = new LinearLayout(this);
        inside.setOrientation(LinearLayout.VERTICAL);
        inside.setVisibility(helpOpen ? View.VISIBLE : View.GONE);
        help.addView(Ui.button(this, "Aide et contrôle", false, v -> {
            helpOpen = !helpOpen;
            inside.setVisibility(helpOpen ? View.VISIBLE : View.GONE);
        }));
        help.addView(inside);
        inside.addView(Ui.text(this, status(store), 15, Ui.MINT));
        if (ready()) inside.addView(Ui.button(this, "Tester l'écran de blocage", false,
                v -> startForegroundService(new Intent(this, MonitorService.class).putExtra("test", true))));
        inside.addView(Ui.text(this, "Sur Xiaomi / Redmi : active « Démarrage automatique », mets la batterie sur « Aucune restriction » "
                + "et autorise les fenêtres en arrière-plan.", 14, Ui.MUTED));
        inside.addView(Ui.button(this, "Ouvrir les réglages de l'application", false,
                v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())))));
        setContentView(scroll);
    }

    private void askCamera() {
        List<String> ask = new ArrayList<>();
        ask.add(Manifest.permission.CAMERA);
        if (Build.VERSION.SDK_INT >= 33) ask.add(Manifest.permission.POST_NOTIFICATIONS);
        requestPermissions(ask.toArray(new String[0]), 1);
    }

    private void train(String kind) {
        if (!cameraAllowed()) askCamera();
        else startActivity(new Intent(this, PushupActivity.class).putExtra("kind", kind));
    }

    private Spinner spinner(String[] choices, int selected, java.util.function.IntConsumer picked) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, choices);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(selected);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long rowId) { picked.accept(position); }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        return spinner;
    }

    private void choice(LinearLayout card, String title, String key, int value, int[] values, String prefix) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(android.view.Gravity.CENTER_VERTICAL);
        line.addView(Ui.text(this, title, 16, Ui.INK), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        String[] names = new String[values.length];
        int selected = 0;
        for (int i = 0; i < values.length; i++) {
            names[i] = prefix + values[i];
            if (values[i] == value) selected = i;
        }
        line.addView(spinner(names, selected, position -> new Store(this).set(key, values[position])));
        card.addView(line);
    }

    private void apps(LinearLayout card, Store store) {
        EditText search = new EditText(this);
        search.setHint("Chercher une application");
        search.setSingleLine(true);
        search.setTextColor(Ui.INK);
        search.setHintTextColor(Ui.MUTED);
        card.addView(search);
        Map<String, ResolveInfo> apps = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        PackageManager pm = getPackageManager();
        for (ResolveInfo info : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String id = info.activityInfo.packageName;
            // Ni nous-mêmes, ni les Réglages (sinon plus moyen de réparer un blocage).
            if (id.equals(getPackageName()) || id.equals("com.android.settings")) continue;
            apps.put((store.quota(id) > 0 ? "0" : "1") + info.loadLabel(pm) + "\n" + id, info);
        }
        List<View> rows = new ArrayList<>();
        for (ResolveInfo info : apps.values()) rows.add(row(card, store, info.loadLabel(pm).toString(), info.activityInfo.packageName, info.loadIcon(pm)));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                String wanted = s.toString().trim().toLowerCase();
                for (View row : rows) row.setVisibility(((String) row.getTag()).contains(wanted) ? View.VISIBLE : View.GONE);
            }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    private void step(LinearLayout page, String title, boolean done, View.OnClickListener click) {
        page.addView(Ui.button(this, (done ? "✓ " : "") + title, !done, click));
    }

    private String status(Store store) {
        if (!ready()) return "Il manque une autorisation (voir en haut).";
        if (!store.hasLimits()) return "Aucune application limitée.";
        long beat = getSharedPreferences("diag", MODE_PRIVATE).getLong("beat", 0), age = (System.currentTimeMillis() - beat) / 1000;
        String error = getSharedPreferences("diag", MODE_PRIVATE).getString("error", "");
        String text = beat == 0 ? "Surveillance : jamais démarrée." : age < 5 ? "Surveillance : active."
                : "Surveillance : arrêtée depuis " + age + " s (le téléphone l'a coupée).";
        return error.isEmpty() ? text : text + "\nErreur : " + error;
    }

    private View row(LinearLayout card, Store store, String name, String id, Drawable picture) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(android.view.Gravity.CENTER_VERTICAL);
        line.setTag(name.toLowerCase());
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(picture);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38));
        size.rightMargin = Ui.dp(this, 12);
        line.addView(icon, size);
        TextView label = Ui.text(this, "", 16, Ui.INK);
        Runnable paint = () -> {
            Store now = new Store(this);
            long rest = Math.max(0, now.remaining(id));
            label.setText(now.quota(id) > 0 ? name + "\nreste " + (rest + 59) / 60 + " min" : name);
        };
        paint.run();
        line.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        String[] choices = new String[MINUTES.length];
        int selected = 0;
        for (int i = 0; i < MINUTES.length; i++) {
            choices[i] = MINUTES[i] == 0 ? "Libre" : MINUTES[i] + " min";
            if (MINUTES[i] == store.quota(id)) selected = i;
        }
        line.addView(spinner(choices, selected, position -> {
            Store now = new Store(this);
            if (MINUTES[position] == now.quota(id)) return;
            now.setQuota(id, MINUTES[position]);
            paint.run();
            if (ready() && now.hasLimits()) startForegroundService(new Intent(this, MonitorService.class));
        }));
        card.addView(line);
        return line;
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) { build(); }
}
