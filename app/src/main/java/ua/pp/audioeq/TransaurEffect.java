package ua.pp.audioeq;

import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Пряме керування системним ефектом transaur — через **рефлексію**, бо публічного API немає.
 *
 * Перевірено на `android-34/android.jar` (`javap`): у `android.media.audiofx.AudioEffect`
 * публічні лише `setEnabled/release/getId/...`; конструктор `(UUID, UUID, int, int)` і
 * `setParameter` — приховані (`@hide`), у stub-jar їх просто немає. Тому:
 *   - створюємо ефект рефлексивно, **явно на session 0** (спільний вихідний мікс);
 *   - числа ставимо `setParameter(int,int)` (fallback — `(int, byte[])` з int16 LE, як читає C-код).
 *
 * Практика: на userdebug-прошивці застосунок debuggable (assembleDebug), тож обмеження
 * прихованого API його не ріжуть. Якщо все ж не вийшло — повертаємо помилку, і
 * {@link TransaurControl} відкочується на файл конфігу, щоб звук не лишився без контролю.
 */
final class TransaurEffect {

    private static final String TAG = "Transaur";

    /** Ті самі uuid, що в effect/transaur_effect.c (kType / kImpl). */
    static final UUID TYPE = UUID.fromString("7a1f0c2e-9b21-4c33-9a55-1e2b3c4d5e6f");
    static final UUID IMPL = UUID.fromString("7a1f0c2f-9b21-4c33-9a55-1e2b3c4d5e6f");

    static final int P_STRENGTH = 0;   /* int16 0..1000 -> g = v/1000 */
    static final int P_DELAY = 1;      /* семпли 4..32 */
    static final int P_FC = 2;         /* Гц 200..3000 */

    private static Object eff;          /* android.media.audiofx.AudioEffect */
    private static Method mSetInt;
    private static Method mSetBytes;
    private static Method mSetEnabled;
    private static Method mRelease;
    private static String lastError = "";

    private TransaurEffect() {
    }

    /** Створює ефект, якщо його ще немає. Повертає текст помилки або null. */
    static synchronized String ensure() {
        if (eff != null) return null;
        try {
            Class<?> c = Class.forName("android.media.audiofx.AudioEffect");
            Constructor<?> k = c.getDeclaredConstructor(
                    UUID.class, UUID.class, int.class, int.class);
            k.setAccessible(true);
            eff = k.newInstance(TYPE, IMPL, 0 /* priority */, 0 /* session 0 = global mix */);
            mSetEnabled = c.getMethod("setEnabled", boolean.class);
            mRelease = c.getMethod("release");
            mSetInt = find(c, "setParameter", int.class, int.class);
            mSetBytes = find(c, "setParameter", int.class, byte[].class);
            mSetEnabled.invoke(eff, true);
            lastError = "";
            Log.i(TAG, "transaur effect created on session 0 (reflection)");
            return null;
        } catch (Throwable t) {
            eff = null;
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            Log.w(TAG, "transaur effect unavailable: " + lastError);
            return lastError;
        }
    }

    private static Method find(Class<?> c, String name, Class<?>... sig) {
        try {
            Method m = c.getMethod(name, sig);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /**
     * Ставить числа: сила у відсотках (0..100 -> 0..1000 проміле), затримка в семплах, fc у Гц.
     *
     * @return null у разі успіху, інакше текст помилки (виклик тоді має піти файловим шляхом).
     */
    static synchronized String set(int strengthPercent, int delay, int fc) {
        String err = ensure();
        if (err != null) return err;
        int strength = Math.max(0, Math.min(1000, strengthPercent * 10));
        try {
            if (mSetInt != null) {
                mSetInt.invoke(eff, P_STRENGTH, strength);
                mSetInt.invoke(eff, P_DELAY, delay);
                mSetInt.invoke(eff, P_FC, fc);
            } else if (mSetBytes != null) {
                /* C-код читає int16 зі значення: передаємо саме два байти, LE */
                mSetBytes.invoke(eff, P_STRENGTH, shortLe(strength));
                mSetBytes.invoke(eff, P_DELAY, shortLe(delay));
                mSetBytes.invoke(eff, P_FC, shortLe(fc));
            } else {
                lastError = "setParameter недоступний навіть через рефлексію";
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

    private static byte[] shortLe(int v) {
        return new byte[]{(byte) (v & 0xff), (byte) ((v >> 8) & 0xff)};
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
            if (mRelease != null) mRelease.invoke(eff);
        } catch (Throwable ignored) {
        }
        eff = null;
    }
}
