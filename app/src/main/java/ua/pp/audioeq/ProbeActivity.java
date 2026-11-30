package ua.pp.audioeq;

import android.app.Activity;
import android.graphics.Color;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.BassBoost;
import android.media.audiofx.LoudnessEnhancer;
import android.media.audiofx.Virtualizer;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Проба просторових ефектів: що з оголошеного в audio_effects.xml реально створюється
 * і чи приймає параметри. Нічого не зберігає; усі ефекти звільняються в кінці.
 *
 * Два шляхи:
 *  1) публічний SDK (Virtualizer / BassBoost / LoudnessEnhancer) — іде через effectProxy;
 *  2) рефлексія на прихований конструктор AudioEffect(UUID,UUID,int,int) — потрібна для
 *     ефектів без класу в SDK (audiosphere, gamedap, dap, spatializer).
 */
public class ProbeActivity extends Activity {

    private static final String TAG = "SPATIAL";

    private static final int BG = Color.parseColor("#0B0D10");
    private static final int FG = Color.parseColor("#E8EAED");

    private final StringBuilder sb = new StringBuilder();
    private TextView out;

    /** impl-uuid кандидатів (type = той самий). */
    private static final String[][] CANDIDATES = {
            {"virtualizer", "1d4033c0-8557-11df-9f2d-0002a5d5c51b"},
            {"bassboost", "8631f300-72e2-11df-b57e-0002a5d5c51b"},
            {"audiosphere (Qualcomm)", "184e62ab-2d19-4364-9d1b-c0a40733866c"},
            {"gamedap (Dolby)", "3783c334-d3a0-4d13-874f-0032e5fb80e2"},
            {"dap (Dolby)", "9d4921da-8225-4f29-aefa-39537a04bcaa"},
            {"spatializer (AOSP слот)", "ccd4cf09-a79d-46c2-9aae-06a1698d6c8f"},
            {"downmix", "93f04452-e4fe-41cc-91f9-e475b6d1d69f"},
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        out = new TextView(this);
        out.setTextColor(FG);
        out.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        out.setTextIsSelectable(true);

        ScrollView sc = new ScrollView(this);
        sc.addView(out);
        root.addView(sc, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        Button run = new Button(this);
        run.setText("Проба просторових ефектів");
        run.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        run.setOnClickListener(v -> {
            sb.setLength(0);
            runProbe();
            out.setText(sb.toString());
        });
        root.addView(run);

        setContentView(root);
        runProbe();
        out.setText(sb.toString());
    }

    private void runProbe() {
        line("Сесія 0 · Android " + android.os.Build.VERSION.RELEASE);
        line("");

        line("— оголошені ефекти (queryEffects) —");
        try {
            AudioEffect.Descriptor[] all = AudioEffect.queryEffects();
            if (all == null || all.length == 0) {
                line("  порожньо");
            } else {
                for (AudioEffect.Descriptor d : all) {
                    line("  " + d.name + "  [" + shortUuid(d.uuid) + "]");
                    Log.i(TAG, "descriptor name=" + d.name + " uuid=" + d.uuid + " type=" + d.type);
                }
            }
        } catch (Throwable t) {
            line("  queryEffects: " + t);
        }

        line("");
        line("— публічний SDK (через effectProxy) —");
        probeVirtualizer();
        probeBassBoost();
        probeLoudness();

        line("");
        line("— рефлексія на прихований конструктор —");
        for (String[] c : CANDIDATES) {
            probeReflect(c[0], UUID.fromString(c[1]));
        }

        line("");
        line("Готово. Ефекти звільнено, еквалайзер не змінювався.");
    }

    private void probeVirtualizer() {
        Virtualizer fx = null;
        try {
            fx = new Virtualizer(0, 0);
            fx.setEnabled(true);
            fx.setStrength((short) 1000);

            int mask = android.media.AudioFormat.CHANNEL_OUT_STEREO;
            boolean trans = fx.canVirtualize(mask, Virtualizer.VIRTUALIZATION_MODE_TRANSAURAL);
            boolean bin = fx.canVirtualize(mask, Virtualizer.VIRTUALIZATION_MODE_BINAURAL);
            int modeBefore = fx.getVirtualizationMode();
            boolean forcedBin = fx.forceVirtualizationMode(Virtualizer.VIRTUALIZATION_MODE_BINAURAL);
            int modeAfterBin = fx.getVirtualizationMode();
            boolean forcedTrans = fx.forceVirtualizationMode(Virtualizer.VIRTUALIZATION_MODE_TRANSAURAL);
            int modeAfterTrans = fx.getVirtualizationMode();

            line("  virtualizer: enabled=" + fx.getEnabled() + ", strength set");
            line("    transaural=" + trans + " binaural=" + bin);
            line("    mode: before=" + modeBefore + " після force(BINAURAL)=" + modeAfterBin
                    + " (ok=" + forcedBin + ")");
            line("    після force(TRANSAURAL)=" + modeAfterTrans + " (ok=" + forcedTrans + ")");
            Log.i(TAG, "Virtualizer trans=" + trans + " bin=" + bin + " before=" + modeBefore
                    + " setBin=" + forcedBin + "->" + modeAfterBin
                    + " setTrans=" + forcedTrans + "->" + modeAfterTrans);
        } catch (Throwable t) {
            line("  virtualizer: " + t);
            Log.w(TAG, "Virtualizer failed", t);
        } finally {
            release(fx);
        }
    }

    private void probeBassBoost() {
        BassBoost fx = null;
        try {
            fx = new BassBoost(0, 0);
            fx.setEnabled(true);
            fx.setStrength((short) 1000);
            line("  bassboost: enabled=" + fx.getEnabled() + ", strength set");
        } catch (Throwable t) {
            line("  bassboost: " + t);
        } finally {
            release(fx);
        }
    }

    private void probeLoudness() {
        LoudnessEnhancer fx = null;
        try {
            fx = new LoudnessEnhancer(0);
            fx.setEnabled(true);
            fx.setTargetGain(500);
            line("  loudness_enhancer: enabled=" + fx.getEnabled() + ", gain=" + fx.getTargetGain());
        } catch (Throwable t) {
            line("  loudness_enhancer: " + t);
        } finally {
            release(fx);
        }
    }

    /** Створює ефект прихованим конструктором і пише «силу» (param id 1). */
    private void probeReflect(String label, UUID uuid) {
        AudioEffect fx = null;
        try {
            Constructor<AudioEffect> c = AudioEffect.class.getDeclaredConstructor(
                    UUID.class, UUID.class, int.class, int.class);
            c.setAccessible(true);
            fx = c.newInstance(uuid, uuid, 0, 0);
            fx.setEnabled(true);

            Method setParam = AudioEffect.class.getDeclaredMethod(
                    "setParameter", byte[].class, byte[].class);
            setParam.setAccessible(true);
            Object rc = setParam.invoke(fx, fxp(1), s16(1000));

            line("  " + label + ": ok, enabled=" + fx.getEnabled() + ", strength→" + rc);
            Log.i(TAG, label + " ok enabled=" + fx.getEnabled() + " rc=" + rc);
        } catch (Throwable t) {
            Throwable cause = (t.getCause() != null) ? t.getCause() : t;
            line("  " + label + ": " + cause.getClass().getSimpleName() + " " + cause.getMessage());
            Log.w(TAG, label + " failed: " + cause);
        } finally {
            release(fx);
        }
    }

    private static String shortUuid(UUID u) {
        return u == null ? "?" : u.toString().substring(0, 8);
    }

    private static void release(AudioEffect fx) {
        if (fx == null) return;
        try {
            fx.setEnabled(false);
        } catch (Throwable ignored) {
        }
        try {
            fx.release();
        } catch (Throwable ignored) {
        }
    }

    /** Заголовок параметра у форматі «fxp»: status(2) + param id(4). */
    private static byte[] fxp(int id) {
        return new byte[]{0, 0,
                (byte) (id & 0xFF), (byte) ((id >> 8) & 0xFF),
                (byte) ((id >> 16) & 0xFF), (byte) ((id >> 24) & 0xFF)};
    }

    private static byte[] s16(int v) {
        return new byte[]{(byte) (v & 0xFF), (byte) ((v >> 8) & 0xFF)};
    }

    private void line(String s) {
        sb.append(s).append('\n');
        Log.i(TAG, s);
    }
}
