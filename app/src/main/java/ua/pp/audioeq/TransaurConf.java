package ua.pp.audioeq;

import android.util.Log;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Файл конфігу системного ефекту transaur — резервний шлях керування.
 *
 * Основний шлях — параметри ефекту (див. {@link TransaurEffect}); файл лишається на випадок,
 * коли рефлексія до прихованого API не пройшла (не та прошивка, політика, ефект не створено).
 * Тоді пишемо сюди всі чотири поля, як було до 05.12.
 *
 * Ефект перечитує файл раз на секунду й бере лише присутні ключі, стартуючи від поточних
 * значень — тому файл із самим `hrir=` не затирає числа, виставлені параметрами.
 *
 * Записати сюди застосунок може лише тоді, коли в ROM є SELinux-політика для нашого
 * пакета (див. rom/sepolicy у репо transaur); інакше буде EACCES — і ми чесно покажемо
 * це в UI.
 */
final class TransaurConf {

    private static final String TAG = "Transaur";
    static final String PATH = "/data/misc/audio/transaur.conf";   /* каталог, який читає audioserver */

    private TransaurConf() {
    }

    /** Лише hrir — коли числа йдуть параметрами ефекту. @return null або текст помилки. */
    static String writeHrir(String hrir) {
        return write("hrir=" + dir(hrir) + "\n");
    }

    /** Повний рядок — резервний шлях, коли параметри недоступні. g у відсотках (0..60). */
    static String writeAll(int strengthPercent, String hrir) {
        int g = Math.max(0, Math.min(60, strengthPercent));
        String line = String.format(java.util.Locale.US,
                "g=%.2f delay=12 fc=1200 hrir=%s", g / 100.0f, dir(hrir));
        return write(line + "\n");
    }

    private static String dir(String hrir) {
        return (hrir == null || hrir.isEmpty()) ? "off" : hrir;
    }

    private static String write(String line) {
        try (FileOutputStream out = new FileOutputStream(PATH, false)) {
            out.write(line.getBytes(StandardCharsets.UTF_8));
            out.flush();
            /* файл створюємо ми (uid застосунку), а читає audioserver — тому мусить бути
               світово-читабельним, інакше ефект його не побачить */
            new java.io.File(PATH).setReadable(true, false);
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

    /** Поточний вміст файлу — щоб показати стан в UI. */
    static String read() {
        try (java.io.FileInputStream in = new java.io.FileInputStream(PATH)) {
            byte[] buf = new byte[128];
            int n = in.read(buf);
            return n > 0 ? new String(buf, 0, n, StandardCharsets.UTF_8).trim() : "";
        } catch (Exception e) {
            return "";
        }
    }
}
