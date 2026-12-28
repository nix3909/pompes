package fr.perso.pompes;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Regarde chaque seconde quelle appli est devant, compte son temps et la bloque quand il est fini. */
public class MonitorService extends Service {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String current = "", blocked, synced = "";
    private View overlay;
    private long lastEvent, lastTick, carry, testUntil;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            try { check(); } catch (RuntimeException e) { note("error", e.toString()); }
            handler.postDelayed(this, 1000);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("watch", "Surveillance", NotificationManager.IMPORTANCE_MIN));
        Notification note = new Notification.Builder(this, "watch")
                .setSmallIcon(R.drawable.icon).setContentTitle("Pompes surveille ton temps").setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, note);
        lastEvent = System.currentTimeMillis() - 3600_000;
        note("error", "");
        lastTick = SystemClock.elapsedRealtime();
        handler.post(tick);
    }

    private void check() {
        long now = System.currentTimeMillis(), clock = SystemClock.elapsedRealtime();
        diag().edit().putLong("beat", now).apply();
        // On relit les 10 dernières secondes (certains évènements arrivent en retard) sans revenir en arrière.
        UsageEvents events = getSystemService(UsageStatsManager.class).queryEvents(Math.min(lastEvent, now - 10_000), now);
        UsageEvents.Event event = new UsageEvents.Event();
        while (events != null && events.hasNextEvent()) {
            events.getNextEvent(event);
            if (event.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED && event.getTimeStamp() >= lastEvent) {
                current = event.getPackageName();
                lastEvent = event.getTimeStamp();
                if (!current.equals(getPackageName())) note("app", current);
            }
        }
        if (clock < testUntil) return; // essai de l'écran de blocage en cours
        long elapsed = Math.min(5000, clock - lastTick);
        lastTick = clock;

        Store store = new Store(this);
        if (!store.hasLimits()) { hide(); stopSelf(); return; }
        if (!getSystemService(PowerManager.class).isInteractive() || store.quota(current) == 0) { hide(); return; }
        if (!current.equals(synced)) {
            synced = current;
            Long spent = Usage.today(this).get(current);
            if (spent != null) store.atLeastUsed(current, spent);
        }
        if (store.remaining(current) > 0) {
            hide();
            if (store.remaining(current) <= 60 && store.quota(current) > 1 && store.warnOnce(current))
                android.widget.Toast.makeText(this, "⏳ Plus qu'une minute !", android.widget.Toast.LENGTH_LONG).show();
            carry += elapsed;
            if (carry >= 1000) { store.addUsed(current, carry / 1000); carry %= 1000; }
        } else show(current, store);
    }

    private void show(String app, Store store) {
        if (overlay != null && app.equals(blocked)) return;
        hide();
        if (!Settings.canDrawOverlays(this)) { note("error", "Permission « afficher par-dessus » manquante."); return; }
        LinearLayout page = Ui.column(this);
        page.setGravity(Gravity.CENTER);
        page.setBackgroundColor(Ui.BG);
        TextView title = Ui.text(this, "Temps écoulé", 32, Ui.MINT);
        title.setGravity(Gravity.CENTER);
        page.addView(title);
        boolean can = store.canUnlock();
        TextView info = Ui.text(this, can ? "Fais du sport pour gagner " + store.minutes() + " minutes."
                : "Plus de déblocage aujourd'hui. Reviens demain.", 18, Ui.INK);
        info.setGravity(Gravity.CENTER);
        page.addView(info);
        if (can) {
            page.addView(Ui.button(this, "💪 Faire " + store.price(Store.PUSHUPS) + " pompes", true, v -> exercise(app, Store.PUSHUPS)));
            page.addView(Ui.button(this, "🦵 Faire " + store.price(Store.SQUATS) + " squats", true, v -> exercise(app, Store.SQUATS)));
        }
        page.addView(Ui.button(this, "Quitter l'application", false, v ->
                startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))));
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE);
        getSystemService(WindowManager.class).addView(page, params);
        overlay = page;
        blocked = app;
    }

    private void exercise(String app, String kind) {
        current = getPackageName();
        startActivity(new Intent(this, PushupActivity.class).putExtra("app", app).putExtra("kind", kind)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        hide();
    }

    private android.content.SharedPreferences diag() { return getSharedPreferences("diag", MODE_PRIVATE); }
    private void note(String key, String value) { diag().edit().putString(key, value).apply(); }

    /** Montre l'écran de blocage 5 secondes, pour vérifier que le téléphone l'autorise. */
    private void test() {
        if (!Settings.canDrawOverlays(this)) return;
        hide();
        TextView text = Ui.text(this, "Essai réussi !\nL'écran de blocage marche.", 28, Ui.MINT);
        text.setGravity(Gravity.CENTER);
        text.setBackgroundColor(Ui.BG);
        try {
            getSystemService(WindowManager.class).addView(text, new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, 0, PixelFormat.OPAQUE));
        } catch (RuntimeException e) { note("error", e.toString()); return; }
        overlay = text;
        testUntil = SystemClock.elapsedRealtime() + 5000;
        handler.postDelayed(this::hide, 5000);
    }

    private void hide() {
        if (overlay != null) getSystemService(WindowManager.class).removeView(overlay);
        overlay = null;
        blocked = null;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getBooleanExtra("test", false)) test();
        return START_STICKY;
    }
    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        hide();
        super.onDestroy();
    }
}
