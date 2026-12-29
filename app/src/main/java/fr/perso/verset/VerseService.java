package fr.perso.verset;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import java.util.HashSet;
import java.util.Set;

/** Regarde quelle appli est devant et affiche un verset à son ouverture. */
public class VerseService extends Service {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Gate gate = new Gate();
    private final Set<String> passing = new HashSet<>(), never = new HashSet<>();
    private final Set<String> home = new HashSet<>();
    private String current = "", shownFor;
    private VerseScreen screen;
    private long lastEvent, shownAt;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            try { check(); } catch (RuntimeException e) { getSharedPreferences("diag", MODE_PRIVATE).edit().putString("error", e.toString()).apply(); }
            handler.postDelayed(this, 400);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("watch", "Versets", NotificationManager.IMPORTANCE_MIN));
        Notification note = new Notification.Builder(this, "watch")
                .setSmallIcon(R.drawable.icon).setContentTitle("Verset est actif").setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, note);

        // Fenêtres qui passent devant sans qu'on change vraiment d'appli : clavier, barre du haut, demandes d'autorisation.
        passing.add("com.android.systemui");
        passing.add("com.android.permissioncontroller");
        passing.add("com.google.android.permissioncontroller");
        passing.add("com.miui.securitycenter");
        InputMethodManager keyboards = getSystemService(InputMethodManager.class);
        for (InputMethodInfo k : keyboards.getEnabledInputMethodList()) passing.add(k.getPackageName());
        // Jamais de verset ici : appels, réveil, réglages, écran d'accueil et l'appli Pompes.
        java.util.Collections.addAll(never, getPackageName(), "fr.perso.pompes", "com.android.settings", "com.android.phone",
                "com.android.incallui", "com.android.server.telecom", "com.android.deskclock", "com.google.android.deskclock",
                "com.android.packageinstaller", "com.google.android.packageinstaller", "com.miui.packageinstaller",
                "com.google.android.dialer", "com.android.dialer", "com.android.contacts", "com.android.emergency");
        for (ResolveInfo r : getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0))
            home.add(r.activityInfo.packageName);
        TelecomManager phone = getSystemService(TelecomManager.class);
        if (phone.getDefaultDialerPackage() != null) never.add(phone.getDefaultDialerPackage());

        lastEvent = System.currentTimeMillis();
        handler.post(tick);
    }

    private void check() {
        Store store = new Store(this);
        if (!store.active()) { hide(); stopSelf(); return; }
        if (!getSystemService(PowerManager.class).isInteractive()) {
            hide();
            gate.reset();
            current = "";
            lastEvent = System.currentTimeMillis();
            return;
        }
        long now = System.currentTimeMillis(), clock = SystemClock.elapsedRealtime();
        UsageEvents events = getSystemService(UsageStatsManager.class).queryEvents(Math.min(lastEvent, now - 5000), now);
        UsageEvents.Event event = new UsageEvents.Event();
        while (events != null && events.hasNextEvent()) {
            events.getNextEvent(event);
            if (event.getEventType() != UsageEvents.Event.ACTIVITY_RESUMED || event.getTimeStamp() <= lastEvent) continue;
            lastEvent = event.getTimeStamp();
            String app = event.getPackageName();
            if (passing.contains(app)) continue;
            current = app;
            // Seules les applis avec une icône comptent (pas les fenêtres internes du téléphone).
            boolean wanted = !never.contains(app) && !home.contains(app) && store.wants(app)
                    && getPackageManager().getLaunchIntentForPackage(app) != null;
            boolean show = gate.opened(app, wanted, store.get("again", 0) * 60_000L, clock);
            if (shownFor != null && !app.equals(shownFor)) hide();
            if (show) show(app, store);
        }
        if (screen != null && screen.update(clock - shownAt)) {
            gate.finished(shownFor, clock);
            store.countRead();
            hide();
        }
    }

    private void show(String app, Store store) {
        hide();
        if (!Settings.canDrawOverlays(this)) return;
        screen = new VerseScreen(this, Verses.next(this), () -> {
            gate.finished(shownFor, SystemClock.elapsedRealtime());
            new Store(this).countRead();
            hide();
        }, () -> {
            hide();
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        getSystemService(WindowManager.class).addView(screen.view, new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE));
        shownFor = app;
        shownAt = SystemClock.elapsedRealtime();
    }

    private void hide() {
        if (screen != null) getSystemService(WindowManager.class).removeView(screen.view);
        screen = null;
        shownFor = null;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) { return START_STICKY; }
    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        hide();
        super.onDestroy();
    }
}
