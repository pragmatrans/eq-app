package ua.pp.audioeq;

import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Створення системного ефекту transaur **явно на session 0** (спільний вихідний мікс).
 *
 * Чому рефлексія: у `android-34/android.jar` (перевірено `javap`) публічних конструкторів у
 * `android.media.audiofx.AudioEffect` немає — вони приховані (`@hide`). На userdebug-прошивці
 * застосунок debuggable (assembleDebug), тож обмеження прихованого API його не ріжуть; якщо
 * все ж не вийшло — {@link TransaurControl} пише конфіг файлом, і звук лишається керованим.
 *
 * Чому **без** `setParameter`: на A17 фреймворк більше не доставляє `EFFECT_CMD_SET_PARAM`
 * (підтверджено 05.12), тому числа й режим ідуть конфігом — див. {@link TransaurConf}.
 * Тут рівно те, що потрібно: створити ефект і ввімкнути його.
 */
final class TransaurEffect {

    private static final String TAG = "Transaur";

    /** Ті самі uuid, що в effect/transaur_effect.c (kType / kImpl) на origin/main. */
    static final UUID TYPE = UUID.fromString("d3467faa-acc7-4d34-acaf-0002a5d5c51b");
    static final UUID IMPL = UUID.fromString("7a1f0c2f-9b21-4c33-9a55-1e2b3c4d5e6f");

    private static Object eff;          /* android.media.audiofx.AudioEffect */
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
            mSetEnabled.invoke(eff, true);
            lastError = "";
            Log.i(TAG, "transaur effect created on session 0");
            return null;
        } catch (Throwable t) {
            eff = null;
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            Log.w(TAG, "transaur effect unavailable: " + lastError);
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
            if (mRelease != null) mRelease.invoke(eff);
        } catch (Throwable ignored) {
        }
        eff = null;
    }
}
