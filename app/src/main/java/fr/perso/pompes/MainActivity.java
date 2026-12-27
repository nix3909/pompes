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

    private void build() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setFitsSystemWindows(true);
        LinearLayout page = Ui.column(this);
        scroll.addView(page);
        Store store = new Store(this);
        page.addView(Ui.text(this, "Pompes", 30, Ui.INK));

        if (!ready()) {
            page.addView(Ui.text(this, "Avant de commencer, donne ces autorisations :", 16, Ui.MUTED));
            step(page, "1. Voir le temps passé sur les applis", usageAllowed(),
                    v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
            step(page, "2. Afficher par-dessus les autres applis", Settings.canDrawOverlays(this),
                    v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
            page.addView(Ui.text(this, "Si 1 ou 2 est grisé : bouton « Ouvrir les réglages de l'application » plus bas, "
                    + "puis les ⋮ en haut → « Autoriser les paramètres restreints », et recommence.", 14, Ui.MUTED));
            step(page, "3. Utiliser la caméra", cameraAllowed(), v -> {
                List<String> ask = new ArrayList<>();
                ask.add(Manifest.permission.CAMERA);
                if (Build.VERSION.SDK_INT >= 33) ask.add(Manifest.permission.POST_NOTIFICATIONS);
                requestPermissions(ask.toArray(new String[0]), 1);
            });
        }

        page.addView(Ui.text(this, "Contrôle", 20, Ui.INK));
        page.addView(Ui.text(this, status(store), 15, Ui.MINT));
        if (ready()) page.addView(Ui.button(this, "Tester l'écran de blocage", false,
                v -> startForegroundService(new Intent(this, MonitorService.class).putExtra("test", true))));
        page.addView(Ui.button(this, "Actualiser", false, v -> build()));

        page.addView(Ui.text(this, "Sur Xiaomi / Redmi (important)", 18, Ui.INK));
        page.addView(Ui.text(this, "Dans les réglages de l'application : active « Démarrage automatique », mets la batterie sur « Aucune restriction », "
                + "et dans « Autres autorisations » autorise les fenêtres en arrière-plan.", 14, Ui.MUTED));
        page.addView(Ui.button(this, "Ouvrir les réglages de l'application", false,
                v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())))));

        if (cameraAllowed()) page.addView(Ui.button(this, "Essayer le compteur de pompes", true,
                v -> startActivity(new Intent(this, PushupActivity.class))));

        page.addView(Ui.text(this, "Temps permis par jour", 20, Ui.INK));
        page.addView(Ui.text(this, "Déblocages utilisés aujourd'hui : " + store.unlocks() + " / " + Rules.MAX_UNLOCKS, 14, Ui.MUTED));

        Map<String, String[]> apps = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        PackageManager pm = getPackageManager();
        for (ResolveInfo info : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String id = info.activityInfo.packageName;
            // Ni nous-mêmes, ni les Réglages (sinon plus moyen de réparer un blocage).
            if (id.equals(getPackageName()) || id.equals("com.android.settings")) continue;
            String name = info.loadLabel(pm).toString();
            apps.put((store.quota(id) > 0 ? "0" : "1") + name + id, new String[]{name, id});
        }
        for (String[] app : apps.values()) row(page, store, app[0], app[1]);
        setContentView(scroll);
    }

    private String status(Store store) {
        if (!ready()) return "Il manque une autorisation (voir ci-dessus).";
        if (!store.hasLimits()) return "Aucune application limitée.";
        android.content.SharedPreferences diag = getSharedPreferences("diag", MODE_PRIVATE);
        long beat = diag.getLong("beat", 0), age = (System.currentTimeMillis() - beat) / 1000;
        String text = beat == 0 ? "Surveillance : jamais démarrée." : age < 5 ? "Surveillance : active."
                : "Surveillance : arrêtée depuis " + age + " s (le téléphone l'a coupée).";
        String app = diag.getString("app", "");
        if (app.isEmpty()) text += "\nAucune autre appli détectée.";
        else {
            String name = app;
            try { name = getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(app, 0)).toString(); }
            catch (PackageManager.NameNotFoundException ignored) { }
            text += "\nDernière appli détectée : " + name + (store.quota(app) > 0 ? " (compté : " + store.used(app) + " s)" : "");
        }
        for (String id : store.limited()) text += "\nLimite " + id + " : " + store.used(id) + " s / " + store.quota(id) * 60 + " s";
        String error = diag.getString("error", "");
        return error.isEmpty() ? text : text + "\nErreur : " + error;
    }

    private void step(LinearLayout page, String title, boolean done, View.OnClickListener click) {
        page.addView(Ui.button(this, (done ? "✓ " : "") + title, !done, click));
    }

    private void row(LinearLayout page, Store store, String name, String id) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(android.view.Gravity.CENTER_VERTICAL);
        long left = Math.max(0, store.remaining(id));
        TextView label = Ui.text(this, store.quota(id) > 0 ? name + "\nreste " + (left + 59) / 60 + " min" : name, 16, Ui.INK);
        line.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        String[] choices = new String[MINUTES.length];
        int selected = 0;
        for (int i = 0; i < MINUTES.length; i++) {
            choices[i] = MINUTES[i] == 0 ? "Libre" : MINUTES[i] + " min";
            if (MINUTES[i] == store.quota(id)) selected = i;
        }
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, choices));
        spinner.setSelection(selected);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long rowId) {
                Store now = new Store(MainActivity.this);
                if (MINUTES[position] == now.quota(id)) return;
                now.setQuota(id, MINUTES[position]);
                long rest = Math.max(0, now.remaining(id));
                label.setText(MINUTES[position] > 0 ? name + "\nreste " + (rest + 59) / 60 + " min" : name);
                if (ready() && now.hasLimits()) startForegroundService(new Intent(MainActivity.this, MonitorService.class));
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        line.addView(spinner);
        page.addView(line);
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) { build(); }
}
