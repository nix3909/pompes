package fr.perso.pompes;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Regarde quelle appli est ouverte, compte son temps et la bloque quand il est fini. */
public class BlockService extends AccessibilityService {
    static BlockService running;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String current = "", blocked;
    private View overlay;
    private long lastTick, carry, testUntil;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            try { check(); } catch (RuntimeException e) { note("error", e.toString()); }
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onServiceConnected() {
        running = this;
        lastTick = SystemClock.elapsedRealtime();
        note("error", "");
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getPackageName() == null || event.getClassName() == null) return;
        // Seulement les vraies pages d'application, pas le clavier ni les petites fenêtres.
        try {
            getPackageManager().getActivityInfo(new android.content.ComponentName(
                    event.getPackageName().toString(), event.getClassName().toString()), 0);
        } catch (android.content.pm.PackageManager.NameNotFoundException e) { return; }
        see(event.getPackageName().toString());
    }

    private void see(String app) {
        // Notre écran de blocage et la barre du téléphone ne comptent pas comme un changement d'appli.
        if (app.equals("com.android.systemui") || app.equals(getPackageName()) && overlay != null) return;
        current = app;
        if (!app.equals(getPackageName())) note("app", app);
    }

    private void check() {
        long clock = SystemClock.elapsedRealtime(), elapsed = Math.min(5000, clock - lastTick);
        lastTick = clock;
        if (clock < testUntil) return;
        AccessibilityNodeInfo window = getRootInActiveWindow();
        if (window != null && window.getPackageName() != null) see(window.getPackageName().toString());

        Store store = new Store(this);
        if (!getSystemService(PowerManager.class).isInteractive() || store.quota(current) == 0) { hide(); return; }
        if (store.remaining(current) > 0) {
            hide();
            carry += elapsed;
            if (carry >= 1000) { store.addUsed(current, carry / 1000); carry %= 1000; }
        } else show(current, store);
    }

    private void show(String app, Store store) {
        if (overlay != null && app.equals(blocked)) return;
        hide();
        LinearLayout page = Ui.column(this);
        page.setGravity(Gravity.CENTER);
        page.setBackgroundColor(Ui.BG);
        TextView title = Ui.text(this, "Temps écoulé", 32, Ui.MINT);
        title.setGravity(Gravity.CENTER);
        page.addView(title);
        boolean can = Rules.canUnlock(store.unlocks());
        TextView info = Ui.text(this, can ? "Tu ne peux plus utiliser cette application. Fais des pompes pour gagner 15 minutes."
                : "Plus de déblocage aujourd'hui. Reviens demain.", 18, Ui.INK);
        info.setGravity(Gravity.CENTER);
        page.addView(info);
        if (can) page.addView(Ui.button(this, "Faire " + Rules.price(store.unlocks()) + " pompes", true, v -> {
            startActivity(new Intent(this, PushupActivity.class).putExtra("app", app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            current = getPackageName();
            hide();
        }));
        page.addView(Ui.button(this, "Quitter l'application", false, v -> {
            current = "";
            hide();
            performGlobalAction(GLOBAL_ACTION_HOME);
        }));
        if (add(page)) blocked = app;
    }

    private boolean add(View view) {
        try {
            getSystemService(WindowManager.class).addView(view, new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE));
        } catch (RuntimeException e) { note("error", e.toString()); return false; }
        overlay = view;
        return true;
    }

    /** Montre l'écran de blocage 5 secondes, pour vérifier que le téléphone l'autorise. */
    void test() {
        hide();
        TextView text = Ui.text(this, "Essai réussi !\nL'écran de blocage marche.", 28, Ui.MINT);
        text.setGravity(Gravity.CENTER);
        text.setBackgroundColor(Ui.BG);
        if (!add(text)) return;
        testUntil = SystemClock.elapsedRealtime() + 5000;
        handler.postDelayed(this::hide, 5000);
    }

    private void hide() {
        if (overlay != null) getSystemService(WindowManager.class).removeView(overlay);
        overlay = null;
        blocked = null;
    }

    private void note(String key, String value) {
        SharedPreferences diag = getSharedPreferences("diag", MODE_PRIVATE);
        diag.edit().putString(key, value).apply();
    }

    @Override public void onInterrupt() { }
    @Override public boolean onUnbind(Intent intent) {
        handler.removeCallbacks(tick);
        hide();
        running = null;
        return false;
    }
}
