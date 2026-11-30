package ua.pp.audioeq;

import android.util.Log;

import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Записує конфіг системного ефекту transaur у /data/vendor/transaur.conf.
 *
 * Чому файл, а не параметри ефекту: кастомні параметри аудіоефекту доступні лише через
 * прихований API (заблокований для звичайних застосунків). Тому ефект читає файл раз на
 * секунду. Записати сюди застосунок може лише тоді, коли в ROM є вузька SELinux-політика
 * для нашого пакета (див. rom/sepolicy у репо transaur); інакше буде EACCES — і ми чесно
 * покажемо це в UI, а не вдаватимемо, що все гаразд.
 */
final class TransaurConf {

    private static final String TAG = "Transaur";
    static final String PATH = "/data/vendor/transaur.conf";

    private TransaurConf() {
    }

    /** Збирає рядок конфігу. g у відсотках (0..60), бо вище — резонанс мережі. */
    static String build(int strengthPercent, String hrir) {
        int g = Math.max(0, Math.min(60, strengthPercent));
        String dir = (hrir == null || hrir.isEmpty()) ? "off" : hrir;
        return String.format(java.util.Locale.US,
                "g=%.2f delay=12 fc=1200 hrir=%s", g / 100.0f, dir);
    }

    /** @return null у разі успіху, інакше текст помилки для UI. */
    static String write(int strengthPercent, String hrir) {
        String line = build(strengthPercent, hrir) + "\n";
        try (FileOutputStream out = new FileOutputStream(PATH, false)) {
            out.write(line.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.flush();
            Log.i(TAG, "conf written: " + line.trim());
            return null;
        } catch (SecurityException e) {
            Log.w(TAG, "no permission for " + PATH, e);
            return "немає дозволу на " + PATH + " (потрібна політика в ROM)";
        } catch (IOException e) {
            Log.w(TAG, "write failed", e);
            return e.getClass().getSimpleName() + ": " + e.getMessage();
        }
    }

    /** Читання поточного вмісту — щоб показати стан у UI. */
    static String read() {
        try (java.io.FileInputStream in = new java.io.FileInputStream(PATH)) {
            byte[] buf = new byte[128];
            int n = in.read(buf);
            return n > 0 ? new String(buf, 0, n, java.nio.charset.StandardCharsets.UTF_8).trim() : "";
        } catch (Exception e) {
            return "";
        }
    }
}
