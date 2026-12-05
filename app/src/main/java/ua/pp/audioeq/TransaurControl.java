package ua.pp.audioeq;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

/**
 * Один вхід для «Простору»: створює ефект на session 0 і пише конфіг файлом.
 *
 * Чому саме так (05.12): на A17 фреймворк не доставляє `EFFECT_CMD_SET_PARAM`, тож числа й
 * режим керуються лише конфігом; від застосунку потрібно — створити ефект і тримати його
 * ввімкненим. Вибір користувача живе в prefs, щоб BootReceiver повернув його після ребута
 * (init перезаписує файл дефолтом).
 */
final class TransaurControl {

    private static final String TAG = "Transaur";

    private static boolean effectOk = false;

    private TransaurControl() {
    }

    /** @return null у разі успіху, інакше текст помилки для UI (файл не записався). */
    static String apply(Context ctx, int strengthPercent, String hrir) {
        effectOk = TransaurEffect.ensure() == null;
        if (!effectOk) {
            Log.w(TAG, "effect unavailable, конфиг усе одно пишемо: " + TransaurEffect.lastError());
        }
        String err = TransaurConf.writeAll(strengthPercent, hrir);
        if (ctx != null && err == null) {
            prefs(ctx).edit().putInt("g", strengthPercent).putString("hrir", hrir).apply();
        }
        return err;
    }

    /** Повертає збережений вибір після ребута (init перезаписує файл дефолтом). */
    static void reapply(Context ctx) {
        SharedPreferences p = prefs(ctx);
        if (!p.contains("g")) return;
        String err = apply(ctx, p.getInt("g", 60), p.getString("hrir", "ms:spreadr"));
        Log.i(TAG, err == null ? "state restored after boot" : "restore failed: " + err);
    }

    /** Один рядок для UI: стан ефекту + поточний конфіг. */
    static String state() {
        String head = effectOk
                ? "ефект створено (session 0)"
                : "ефект недоступний: " + TransaurEffect.lastError();
        String file = TransaurConf.read();
        return head + (file.isEmpty() ? "" : " · " + file);
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("transaur", Context.MODE_PRIVATE);
    }
}
