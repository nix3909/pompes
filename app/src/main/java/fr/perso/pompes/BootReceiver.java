package fr.perso.pompes;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Relance la surveillance après un redémarrage du téléphone ou une mise à jour. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (new Store(context).hasLimits()) context.startForegroundService(new Intent(context, MonitorService.class));
    }
}
