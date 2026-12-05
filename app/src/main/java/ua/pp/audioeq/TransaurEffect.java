package ua.pp.audioeq;

import android.media.audiofx.AudioEffect;
import android.util.Log;

import java.util.UUID;

/**
 * Пряме керування системним ефектом transaur (без файлу конфігу).
 *
 * Ефект реєструється в ROM (vendor/etc/audio/audio_effects.xml) з типом/реалізацією нижче;
 * створюємо його **явно на session 0** — тобто на спільний вихідний мікс, як і задумано для
 * системного просторового ефекту. Для цього з Android 10+ потрібен MODIFY_AUDIO_ROUTING
 * (він у маніфесті; діє, бо застосунок priv-app із whitelist-ом у ROM).
 *
 * Числа (g/delay/fc) передаються штатним публічним API `AudioEffect.setParameter(int,int)`,
 * без прихованих викликів: ефект читає їх як int16 зі значення параметра.
 * `hrir` параметра не має — для нього лишається файл (див. {@link TransaurConf}).
 */
final class TransaurEffect {

    private static final String TAG = "Transaur";

    /** Ті самі uuid, що в effect/transaur_effect.c (kType / kImpl). */
    static final UUID TYPE = UUID.fromString("7a1f0c2e-9b21-4c33-9a55-1e2b3c4d5e6f");
    static final UUID IMPL = UUID.fromString("7a1f0c2f-9b21-4c33-9a55-1e2b3c4d5e6f");

    static final int P_STRENGTH = 0;   /* int16 0..1000 -> g = v/1000 */
    static final int P_DELAY = 1;      /* семпли 4..32 */
    static final int P_FC = 2;         /* Гц 200..3000 */

    private static AudioEffect eff;
    private static String lastError = "";

    private TransaurEffect() {
    }

    /** Створює ефект, якщо його ще немає. Повертає текст помилки або null. */
    static synchronized String ensure() {
        if (eff != null) return null;
        try {
            eff = new AudioEffect(TYPE, IMPL, 0 /* priority */, 0 /* session: global mix */);
            eff.setEnabled(true);
            lastError = "";
            Log.i(TAG, "transaur effect created on session 0");
            return null;
        } catch (Throwable t) {           /* немає ефекту в ROM, немає дозволу, зайнято — усе сюди */
            eff = null;
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            Log.w(TAG, "transaur effect unavailable: " + lastError);
            return lastError;
        }
    }

    /**
     * Ставить числа: сила у відсотках (0..100 = 0..1000 проміле), затримка в семплах, fc у Гц.
     *
     * @return null у разі успіху, інакше текст помилки для UI.
     */
    static synchronized String set(int strengthPercent, int delay, int fc) {
        String err = ensure();
        if (err != null) return err;
        int strength = Math.max(0, Math.min(1000, strengthPercent * 10));
        try {
            int a = eff.setParameter(P_STRENGTH, strength);
            int b = eff.setParameter(P_DELAY, delay);
            int c = eff.setParameter(P_FC, fc);
            if (a != 0 || b != 0 || c != 0) {
                lastError = "setParameter: " + a + "/" + b + "/" + c;
                Log.w(TAG, lastError);
                return lastError;
            }
            lastError = "";
            Log.i(TAG, "params set: g=" + strength + " delay=" + delay + " fc=" + fc);
            return null;
        } catch (Throwable t) {
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            Log.w(TAG, "setParameter failed", t);
            return lastError;
        }
    }

    static synchronized boolean isAlive() {
        return eff != null;
    }

    static synchronized String lastError() {
        return lastError;
    }

    static synchronized void release() {
        if (eff == null) return;
        try {
            eff.release();
        } catch (Throwable ignored) {
        }
        eff = null;
    }
}
