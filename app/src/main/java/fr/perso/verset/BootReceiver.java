package fr.perso.verset;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Relance les versets après un redémarrage du téléphone ou une mise à jour. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (new Store(context).active()) context.startForegroundService(new Intent(context, VerseService.class));
    }
}
