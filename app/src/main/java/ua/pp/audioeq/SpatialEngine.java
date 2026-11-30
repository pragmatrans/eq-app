package ua.pp.audioeq;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.audiofx.Virtualizer;
import android.util.Log;

/**
 * Просторовий ефект (AOSP Virtualizer, session 0) — окремо від еквалайзера.
 *
 * Чому саме він: з усіх оголошених у прошивці «просторових» ефектів тільки Virtualizer
 * доступний через публічний SDK і реально приймає параметри (перевірено пробою 30.11.2026:
 * `enabled=true`, strength записався; Dolby DAP/gamedap/spatializer створюються, але параметрів
 * не приймають через закритий hidden API).
 *
 * Той самий принцип, що в EqEngine: жоден виклик не кидає назовні; живість перевіряємо записом,
 * а не читанням стану.
 */
public final class SpatialEngine {

    private static final String TAG = "AudioEq";
    private static final String PREFS = "spatial";
    private static final String KEY_ON = "on";
    private static final String KEY_STRENGTH = "strength";

    private static Virtualizer fx;
    private static SharedPreferences prefs;
    private static boolean wanted = false;
    private static int strength = 60;      // 0..100 у UI, 0..1000 у ефекті
    private static String lastError = "";

    private SpatialEngine() {
    }

    static synchronized void init(Context ctx) {
        if (prefs == null) {
            prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            wanted = prefs.getBoolean(KEY_ON, false);
            strength = prefs.getInt(KEY_STRENGTH, 60);
        }
        attach();
    }

    private static synchronized void attach() {
        release();
        try {
            fx = new Virtualizer(0, 0);
            fx.setEnabled(wanted);
            fx.setStrength((short) (strength * 10));
            lastError = "";
        } catch (Throwable t) {
            lastError = String.valueOf(t.getMessage());
            Log.w(TAG, "Virtualizer attach failed: " + t);
            fx = null;
        }
    }

    private static synchronized void release() {
        if (fx == null) return;
        try {
            fx.setEnabled(false);
        } catch (Throwable ignored) {
        }
        try {
            fx.release();
        } catch (Throwable ignored) {
        }
        fx = null;
    }

    /** Живність — дією: запис сили. Відмова = ефект мертвий, переприєднуємось. */
    static synchronized void verify() {
        if (fx == null) {
            attach();
            return;
        }
        try {
            fx.setStrength((short) (strength * 10));
        } catch (Throwable t) {
            Log.w(TAG, "Virtualizer write failed, re-attaching: " + t);
            attach();
        }
    }

    static synchronized void setOn(boolean on) {
        wanted = on;
        if (prefs != null) prefs.edit().putBoolean(KEY_ON, on).apply();
        if (fx == null) {
            attach();
            return;
        }
        try {
            fx.setEnabled(on);
        } catch (Throwable t) {
            lastError = String.valueOf(t.getMessage());
            attach();
        }
    }

    static synchronized void setStrength(int percent) {
        strength = Math.max(0, Math.min(100, percent));
        if (prefs != null) prefs.edit().putInt(KEY_STRENGTH, strength).apply();
        if (fx == null) {
            attach();
            return;
        }
        try {
            fx.setStrength((short) (strength * 10));
        } catch (Throwable t) {
            lastError = String.valueOf(t.getMessage());
            attach();
        }
    }

    static synchronized boolean isOn() {
        return wanted;
    }

    static synchronized int strength() {
        return strength;
    }

    static synchronized boolean isAlive() {
        return fx != null;
    }

    static synchronized String lastError() {
        return lastError == null ? "" : lastError;
    }
}
