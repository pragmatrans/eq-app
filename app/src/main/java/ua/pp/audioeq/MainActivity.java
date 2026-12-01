package ua.pp.audioeq;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/**
 * Один екран: заголовок, перемикач, вертикальні фейдери (як у Dolby Atmos) і «Пласко».
 * Ніяких списків, вкладок і налаштувань — щоб не переучуватись.
 */
public class MainActivity extends Activity {

    private static final int BG = Color.parseColor("#0B0D10");
    private static final int FG = Color.parseColor("#E8EAED");
    private static final int DIM = Color.parseColor("#8A9099");

    private FadersView faders;
    private TextView status;
    private SeekBar spatialBar;
    private TextView spatialStatus;
    private String spatialDir = "ms:spreadr";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        EqEngine.init(getApplicationContext());
        setContentView(buildUi());
        EqEngine.setOnChange(this::refresh);
        refresh();
    }

    @Override protected void onResume() {
        super.onResume();
        EqEngine.verify();     // одноразова проба живності на поверненні в застосунок
        if (faders != null) faders.invalidate();
        refresh();
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);

        TextView title = new TextView(this);
        title.setText("Еквалайзер");
        title.setTextColor(FG);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(title);

        Switch onOff = new Switch(this);
        onOff.setText("Увімкнено");
        onOff.setTextColor(FG);
        onOff.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        onOff.setChecked(EqEngine.isWanted());
        onOff.setOnCheckedChangeListener((v, checked) -> {
            EqEngine.setWanted(checked);
            refresh();
        });
        head.addView(onOff);
        root.addView(head);

        status = new TextView(this);
        status.setTextColor(DIM);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        root.addView(status);

        faders = new FadersView(this);
        faders.setOnChanged(this::refresh);
        root.addView(faders, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(buildSpatialSection());

        Button flat = new Button(this);
        flat.setText("Пласко");
        flat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        flat.setOnClickListener(v -> {
            EqEngine.setFlat();
            faders.invalidate();
        });
        root.addView(flat);

        Button probe = new Button(this);
        probe.setText("Діагностика ▸");
        probe.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        probe.setOnClickListener(v ->
                startActivity(new android.content.Intent(this, ProbeActivity.class)));
        root.addView(probe);

        return root;
    }

    /** Секція «Простір»: пише конфіг системного ефекту transaur. */
    private View buildSpatialSection() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView label = new TextView(this);
        label.setText("Простір (системний ефект)");
        label.setTextColor(FG);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        col.addView(label);

        spatialBar = new SeekBar(this);
        spatialBar.setMax(60);
        spatialBar.setProgress(60);
        col.addView(spatialBar);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[][] modes = {{"Простір", "ms:spreadr"}, {"Об'єм", "ms:max"}, {"Вимкнути", "off"}};
        for (String[] m : modes) {
            Button b = new Button(this);
            b.setText(m[0]);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            b.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            final String dir = m[1];
            b.setOnClickListener(v -> {
                spatialDir = dir;
                if ("off".equals(dir)) spatialBar.setProgress(0);
                else if (spatialBar.getProgress() == 0) spatialBar.setProgress(60);
                applySpatial();
            });
            row.addView(b);
        }
        col.addView(row);

        spatialStatus = new TextView(this);
        spatialStatus.setTextColor(DIM);
        spatialStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        String cur = TransaurConf.read();
        spatialStatus.setText(cur.isEmpty() ? "конфіг ще не записано" : cur);
        col.addView(spatialStatus);

        spatialBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser) applySpatial();
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });

        return col;
    }

    private void applySpatial() {
        int p = spatialBar.getProgress();
        String err = TransaurConf.writeAndRemember(this, p, p == 0 ? "off" : spatialDir);
        if (err == null) {
            spatialStatus.setTextColor(DIM);
            spatialStatus.setText("записано: " + TransaurConf.read());
        } else {
            spatialStatus.setTextColor(Color.parseColor("#D24B45"));
            spatialStatus.setText(err);
        }
    }

    private void refresh() {
        if (status == null) return;
        if (EqEngine.isAlive()) {
            status.setText("Активний · " + EqEngine.engineName() + " · " + EqEngine.bandCount() + " смуг");
            status.setTextColor(DIM);
        } else {
            String err = EqEngine.lastError();
            status.setText("Немає доступу до ефекту" + (err.isEmpty() ? "" : ": " + err)
                    + " — виправлю при першій же дії");
            status.setTextColor(Color.parseColor("#D24B45"));
        }
    }
}
