package ua.pp.audioeq;

import android.util.Log;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Файл конфігу системного ефекту transaur — **лише для `hrir`**.
 *
 * Чому тільки hrir: числа (g/delay/fc) з 05.12 ідуть штатним `AudioEffect.setParameter`,
 * а параметра для вибору HRIR в ефекті немає. Ефект перечитує файл раз на секунду, але
 * бере з нього лише ті ключі, що там є, і стартує від поточних значень — тому файл із
 * самим `hrir=` не затирає числа, виставлені через параметри.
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

    /** @return null у разі успіху, інакше текст помилки для UI. */
    static String writeHrir(String hrir) {
        String dir = (hrir == null || hrir.isEmpty()) ? "off" : hrir;
        String line = "hrir=" + dir + "\n";
        try (FileOutputStream out = new FileOutputStream(PATH, false)) {
            out.write(line.getBytes(StandardCharsets.UTF_8));
            out.flush();
            /* файл створюємо ми (uid застосунку), а читає audioserver — тому мусить бути
               світово-читабельним, інакше ефект його не побачить */
            new java.io.File(PATH).setReadable(true, false);
            Log.i(TAG, "hrir written: " + dir);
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
