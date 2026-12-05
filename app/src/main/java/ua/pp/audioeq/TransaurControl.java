package ua.pp.audioeq;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

/**
 * Один вхід для «Простору»: спершу параметри ефекту (session 0), як не вийшло — файл.
 *
 * Два джерела істини тут не конфліктують: якщо ефект доступний, файл несе лише `hrir`;
 * якщо ні — файл несе всі чотири поля, як до 05.12. Вибір користувача тримаємо в prefs,
 * щоб BootReceiver повернув його після ребута (init перезаписує файл дефолтом).
 */
final class TransaurControl {

    private static final String TAG = "Transaur";
    private static final int DELAY = 12;    /* семпли, дефолт власника */
    private static final int FC = 1200;     /* Гц */

    private static boolean effectMode = false;

    private TransaurControl() {
    }

    /** @return null у разі успіху, інакше текст помилки для UI. */
    static String apply(Context ctx, int strengthPercent, String hrir) {
        String effErr = TransaurEffect.set(strengthPercent, DELAY, FC);
        String fileErr;
        if (effErr == null) {
            effectMode = true;
            fileErr = TransaurConf.writeHrir(hrir);          /* числа вже в ефекті */
        } else {
            effectMode = false;
            Log.w(TAG, "fallback to file: " + effErr);
            fileErr = TransaurConf.writeAll(strengthPercent, hrir);
        }
        if (ctx != null && fileErr == null) {
            prefs(ctx).edit().putInt("g", strengthPercent).putString("hrir", hrir).apply();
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

    /** Один рядок для UI: режим керування + поточний hrir. */
    static String state() {
        String head = effectMode
                ? "ефект активний (session 0)"
                : "файловий режим" + (TransaurEffect.lastError().isEmpty()
                        ? "" : ": " + TransaurEffect.lastError());
        String file = TransaurConf.read();
        return head + (file.isEmpty() ? "" : " · " + file);
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("transaur", Context.MODE_PRIVATE);
    }
}
