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
    private String current = "", blocked;
    private View overlay;
    private long lastQuery, lastTick, carry;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            check();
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
        lastQuery = System.currentTimeMillis() - 3600_000;
        lastTick = SystemClock.elapsedRealtime();
        handler.post(tick);
    }

    private void check() {
        long now = System.currentTimeMillis(), clock = SystemClock.elapsedRealtime();
        UsageEvents events = getSystemService(UsageStatsManager.class).queryEvents(lastQuery, now);
        UsageEvents.Event event = new UsageEvents.Event();
        while (events != null && events.hasNextEvent()) {
            events.getNextEvent(event);
            if (event.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) current = event.getPackageName();
        }
        lastQuery = now - 2000; // petit recouvrement : des évènements arrivent en retard
        long elapsed = Math.min(5000, clock - lastTick);
        lastTick = clock;

        Store store = new Store(this);
        if (!store.hasLimits()) { hide(); stopSelf(); return; }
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
        if (!Settings.canDrawOverlays(this)) return;
        LinearLayout page = Ui.column(this);
        page.setGravity(Gravity.CENTER);
        page.setBackgroundColor(Ui.BG);
        TextView title = Ui.text(this, "Temps écoulé", 32, Ui.MINT);
        title.setGravity(Gravity.CENTER);
        page.addView(title);
        boolean can = Rules.canUnlock(store.unlocks());
        TextView info = Ui.text(this, can ? "Fais des pompes pour gagner 15 minutes." : "Plus de déblocage aujourd'hui. Reviens demain.", 18, Ui.INK);
        info.setGravity(Gravity.CENTER);
        page.addView(info);
        if (can) page.addView(Ui.button(this, "Faire " + Rules.price(store.unlocks()) + " pompes", true, v -> {
            hide();
            current = getPackageName();
            startActivity(new Intent(this, PushupActivity.class).putExtra("app", app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        }));
        page.addView(Ui.button(this, "Quitter l'application", false, v ->
                startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))));
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE);
        getSystemService(WindowManager.class).addView(page, params);
        overlay = page;
        blocked = app;
    }

    private void hide() {
        if (overlay != null) getSystemService(WindowManager.class).removeView(overlay);
        overlay = null;
        blocked = null;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) { return START_STICKY; }
    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        hide();
        super.onDestroy();
    }
}
