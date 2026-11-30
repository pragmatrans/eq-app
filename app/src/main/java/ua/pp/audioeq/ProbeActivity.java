package ua.pp.audioeq;

import android.app.Activity;
import android.graphics.Color;
import android.media.audiofx.AudioEffect;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.UUID;

/**
 * Проба просторових ефектів: які взагалі створюються і чи приймають параметри.
 * Нічого не зберігає й не міняє в еквалайзері — усі ефекти звільняються в кінці.
 *
 * Мета: з'ясувати, чи є на цьому ROM робочий ефект просторовості, крім мертвого Dolby DAP.
 */
public class ProbeActivity extends Activity {

    private static final String TAG = "SPATIAL";

    private static final int BG = Color.parseColor("#0B0D10");
    private static final int FG = Color.parseColor("#E8EAED");
    private static final int DIM = Color.parseColor("#8A9099");
    private static final int OK = Color.parseColor("#4CC38A");
    private static final int BAD = Color.parseColor("#D24B45");

    private final StringBuilder sb = new StringBuilder();
    private TextView out;

    /** Кандидати: підпис, type-uuid, impl-uuid. Для більшості вони однакові. */
    private static final String[][] CANDIDATES = {
            // AOSP bundle через effectProxy (те, що мало б працювати «штатно»)
            {"virtualizer (proxy)", "1d4033c0-8557-11df-9f2d-0002a5d5c51b", "1d4033c0-8557-11df-9f2d-0002a5d5c51b"},
            {"bassboost (proxy)", "8631f300-72e2-11df-b57e-0002a5d5c51b", "8631f300-72e2-11df-b57e-0002a5d5c51b"},
            // Qualcomm 3D
            {"audiosphere (Qualcomm)", "184e62ab-2d19-4364-9d1b-c0a40733866c", "184e62ab-2d19-4364-9d1b-c0a40733866c"},
            // Dolby
            {"gamedap (Dolby)", "3783c334-d3a0-4d13-874f-0032e5fb80e2", "3783c334-d3a0-4d13-874f-0032e5fb80e2"},
            {"dap (Dolby)", "9d4921da-8225-4f29-aefa-39537a04bcaa", "9d4921da-8225-4f29-aefa-39537a04bcaa"},
            {"spatializer (AOSP-слот)", "ccd4cf09-a79d-46c2-9aae-06a1698d6c8f", "ccd4cf09-a79d-46c2-9aae-06a1698d6c8f"},
            // інші, щоб мати повну картину
            {"loudness_enhancer", "fa415329-2034-4bea-b5dc-5b381c8d1e2c", "fa415329-2034-4bea-b5dc-5b381c8d1e2c"},
            {"downmix", "93f04452-e4fe-41cc-91f9-e475b6d1d69f", "93f04452-e4fe-41cc-91f9-e475b6d1d69f"},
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
        out.setTextColor(DIM);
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
            out.setText("");
            runProbe();
            out.setText(sb.toString());
            out.setTextColor(FG);
        });
        root.addView(run);

        setContentView(root);
        runProbe();
        out.setText(sb.toString());
        out.setTextColor(FG);
    }

    private void runProbe() {
        line("Сесія 0 · Android " + android.os.Build.VERSION.RELEASE, FG);
        line("");

        // 1. Що взагалі оголошено в audio_effects.xml і завантажується системою
        line("— зареєстровані ефекти —", FG);
        try {
            AudioEffect.Descriptor[] all = AudioEffect.queryEffects();
            if (all == null || all.length == 0) {
                line("  (порожньо)", BAD);
            } else {
                for (AudioEffect.Descriptor d : all) {
                    line("  " + d.name + "  [" + d.uuid.toString().substring(0, 8) + "]", DIM);
                    Log.i(TAG, "descriptor " + d.name + " uuid=" + d.uuid + " type=" + d.type);
                }
            }
        } catch (Throwable t) {
            line("  queryEffects: " + t, BAD);
        }

        line("");
        line("— спроба створити й записати параметр —", FG);
        for (String[] c : CANDIDATES) {
            probe(c[0], UUID.fromString(c[1]), UUID.fromString(c[2]));
        }

        line("");
        line("Готово. Ефекти звільнено, еквалайзер не змінювався.", DIM);
    }

    private void probe(String label, UUID type, UUID impl) {
        AudioEffect fx = null;
        try {
            fx = new AudioEffect(type, impl, 0, 0);
            Log.i(TAG, label + ": created");

            String enabled;
            try {
                fx.setEnabled(true);
                enabled = "enabled=" + fx.getEnabled();
            } catch (Throwable t) {
                enabled = "setEnabled: " + t.getMessage();
            }

            // Запис «сили» (param id 1 = strength, 1000 = максимум) — саме він показує,
            // чи ефект живий, а не лише зареєстрований.
            int rc = -999;
            String note = "";
            try {
                rc = fx.setParameter(fxp(1), s16(1000));
            } catch (Throwable t) {
                note = " (" + t.getMessage() + ")";
            }

            boolean ok = (rc == 0) && enabled.contains("enabled=true");
            line((ok ? "  OK   " : "  —    ") + label + ": " + enabled
                    + ", strength→" + rc + note, ok ? OK : DIM);
            Log.i(TAG, label + ": " + enabled + " setParam rc=" + rc + note);
        } catch (Throwable t) {
            line("  FAIL " + label + ": " + t.getMessage(), BAD);
            Log.w(TAG, label + ": create failed: " + t);
        } finally {
            if (fx != null) {
                try {
                    fx.setEnabled(false);
                } catch (Throwable ignored) {
                }
                try {
                    fx.release();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /** Заголовок параметра у форматі «fxp»: status(2) + param id(4). */
    private static byte[] fxp(int id) {
        return new byte[]{
                (byte) 0, (byte) 0,
                (byte) (id & 0xFF), (byte) ((id >> 8) & 0xFF),
                (byte) ((id >> 16) & 0xFF), (byte) ((id >> 24) & 0xFF)
        };
    }

    private static byte[] s16(int v) {
        return new byte[]{(byte) (v & 0xFF), (byte) ((v >> 8) & 0xFF)};
    }

    private void line(String s, int color) {
        sb.append(s).append('\n');
        Log.i(TAG, s);
    }
}
