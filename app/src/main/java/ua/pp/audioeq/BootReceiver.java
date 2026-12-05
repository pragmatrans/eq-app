package ua.pp.audioeq;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Після ребута init кладе у /data/vendor/transaur.conf дефолт із /vendor/etc,
 * затираючи вибір користувача. Тут повертаємо збережений вибір — інакше «Простір»
 * тихо зникав би після кожного перезавантаження.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            TransaurControl.reapply(ctx);
        }
    }
}
