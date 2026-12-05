package ua.pp.audioeq;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

/**
 * Один вхід для «Простору»: числа — ефекту через параметри, hrir — файлом, вибір — у prefs.
 *
 * Так зроблено, щоб UI не знав двох джерел істини: якщо ефект недоступний, повертається
 * текст помилки, і саме його показує екран (без мовчазного «наче все добре»).
 */
final class TransaurControl {

    private static final String TAG = "Transaur";
    private static final int DELAY = 12;    /* семпли, дефолт власника */
    private static final int FC = 1200;     /* Гц */

    private TransaurControl() {
    }

    /** @return null у разі успіху, інакше текст помилки для UI. */
    static String apply(Context ctx, int strengthPercent, String hrir) {
        String effErr = TransaurEffect.set(strengthPercent, DELAY, FC);
        String fileErr = TransaurConf.writeHrir(hrir);
        if (ctx != null && effErr == null) {
            prefs(ctx).edit().putInt("g", strengthPercent).putString("hrir", hrir).apply();
        }
        if (effErr != null) {
            Log.w(TAG, "effect: " + effErr);
            return effErr;
        }
        return fileErr;
    }

    /** Повертає збережений вибір після ребута (init перезаписує файл дефолтом). */
    static void reapply(Context ctx) {
        SharedPreferences p = prefs(ctx);
        if (!p.contains("g")) return;
        String err = apply(ctx, p.getInt("g", 60), p.getString("hrir", "ms:spreadr"));
        Log.i(TAG, err == null ? "state restored after boot" : "restore failed: " + err);
    }

    /** Один рядок для UI: числа з ефекту + hrir із файлу. */
    static String state() {
        String hrir = TransaurConf.read();
        String head = TransaurEffect.isAlive()
                ? "ефект активний (session 0)"
                : "ефект недоступний: " + TransaurEffect.lastError();
        return head + (hrir.isEmpty() ? "" : " · " + hrir);
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("transaur", Context.MODE_PRIVATE);
    }
}
