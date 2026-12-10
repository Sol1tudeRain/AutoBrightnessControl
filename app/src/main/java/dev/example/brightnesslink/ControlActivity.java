package dev.example.brightnesslink;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Standalone controller for the original PixelOS BrightnessLink LSPosed hooks.
 * Uses root only to read/write Settings.Global; no KernelSU companion ZIP.
 */
public final class ControlActivity extends Activity {
    private static final String AUTO_ENABLED = "brightnesslink_auto_enabled";
    private static final String AUTO_CAP = "brightnesslink_auto_cap";
    private static final String AOD_ENABLED = "brightnesslink_aod_enabled";
    private static final String AOD_RATIO = "brightnesslink_aod_ratio";

    private static final int BG = 0xff10141e;
    private static final int PANEL = 0xff1c2635;
    private static final int TEXT = 0xfff5f7fc;
    private static final int MUTED = 0xffabbad0;
    private static final int BLUE = 0xff68a6ff;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Switch autoSwitch;
    private Switch aodSwitch;
    private SeekBar autoSlider;
    private SeekBar aodSlider;
    private TextView autoValue;
    private TextView aodValue;
    private TextView status;
    private Button reload;

    private volatile boolean loaded = false;
    private boolean autoOn = false;
    private boolean aodOn = false;
    private int cap = 100;
    private int ratio = 10;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildUi();
        readSettings();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable background(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private LinearLayout column() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    private LinearLayout.LayoutParams withTop(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        return p;
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        LinearLayout root = column();
        root.setPadding(dp(20), dp(28), dp(20), dp(32));
        scroll.addView(root);
        setContentView(scroll);

        root.addView(label("PIXEL OS  /  LSPOSED", 12, BLUE, true));
        root.addView(label("Brightness Link", 29, TEXT, true), withTop(10));
        root.addView(label("自动亮度与 AOD 控制", 15, MUTED, false), withTop(4));

        LinearLayout autoCard = column();
        autoCard.setPadding(dp(18), dp(20), dp(18), dp(22));
        autoCard.setBackground(background(PANEL, 20));
        root.addView(autoCard, withTop(24));

        LinearLayout autoHeader = new LinearLayout(this);
        autoHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView autoTitle = label("自动亮度上限", 18, TEXT, true);
        autoHeader.addView(autoTitle, new LinearLayout.LayoutParams(0, -2, 1f));
        autoSwitch = new Switch(this);
        autoSwitch.setEnabled(false);
        autoHeader.addView(autoSwitch);
        autoCard.addView(autoHeader);

        autoCard.addView(label("仅限制系统自动亮度，不修改手动亮度", 12, MUTED, false),
                withTop(6));
        autoValue = label("100%", 30, BLUE, true);
        autoCard.addView(autoValue, withTop(22));
        autoSlider = new SeekBar(this);
        autoSlider.setMax(99);
        autoSlider.setProgress(99);
        autoSlider.setEnabled(false);
        autoSlider.setProgressTintList(ColorStateList.valueOf(BLUE));
        autoSlider.setThumbTintList(ColorStateList.valueOf(BLUE));
        autoCard.addView(autoSlider, withTop(8));
        autoCard.addView(endpoints("1%", "100%"));

        LinearLayout aodCard = column();
        aodCard.setPadding(dp(18), dp(20), dp(18), dp(22));
        aodCard.setBackground(background(PANEL, 20));
        root.addView(aodCard, withTop(16));

        LinearLayout aodHeader = new LinearLayout(this);
        aodHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView aodTitle = label("AOD 亮度比例", 18, TEXT, true);
        aodHeader.addView(aodTitle, new LinearLayout.LayoutParams(0, -2, 1f));
        aodSwitch = new Switch(this);
        aodSwitch.setEnabled(false);
        aodHeader.addView(aodSwitch);
        aodCard.addView(aodHeader);

        aodCard.addView(label("按保存的普通屏幕亮度计算，最低请求亮度 0.005", 12,
                MUTED, false), withTop(6));
        aodValue = label("10%", 30, BLUE, true);
        aodCard.addView(aodValue, withTop(22));
        aodSlider = new SeekBar(this);
        aodSlider.setMax(99);
        aodSlider.setProgress(9);
        aodSlider.setEnabled(false);
        aodSlider.setProgressTintList(ColorStateList.valueOf(BLUE));
        aodSlider.setThumbTintList(ColorStateList.valueOf(BLUE));
        aodCard.addView(aodSlider, withTop(8));
        aodCard.addView(endpoints("1%", "100%"));

        status = label("正在请求 Root 权限并读取设置…", 13, MUTED, false);
        root.addView(status, withTop(22));

        reload = new Button(this);
        reload.setText("刷新设置");
        root.addView(reload, withTop(8));
        reload.setOnClickListener(v -> readSettings());

        root.addView(label(
                "首次启用 LSPosed 模块后需重启手机。后续滑块调整会立即保存，AOD 新亮度在下一次进入 AOD 时应用。",
                12, MUTED, false), withTop(18));

        autoSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (!loaded) return;
            autoOn = checked;
            saveSettings();
        });
        aodSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (!loaded) return;
            aodOn = checked;
            saveSettings();
        });
        autoSlider.setOnSeekBarChangeListener(new SliderListener(true));
        aodSlider.setOnSeekBarChangeListener(new SliderListener(false));
    }

    private LinearLayout endpoints(String left, String right) {
        LinearLayout row = new LinearLayout(this);
        TextView l = label(left, 12, MUTED, false);
        TextView r = label(right, 12, MUTED, false);
        r.setGravity(Gravity.RIGHT);
        row.addView(l, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(r, new LinearLayout.LayoutParams(0, -2, 1f));
        return row;
    }

    private final class SliderListener implements SeekBar.OnSeekBarChangeListener {
        private final boolean automatic;
        SliderListener(boolean automatic) { this.automatic = automatic; }

        @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            int value = progress + 1;
            if (automatic) {
                autoValue.setText(value + "%");
                if (fromUser) cap = value;
            } else {
                aodValue.setText(value + "%");
                if (fromUser) ratio = value;
            }
        }

        @Override public void onStartTrackingTouch(SeekBar bar) { }
        @Override public void onStopTrackingTouch(SeekBar bar) {
            if (loaded) saveSettings();
        }
    }

    private static final class ShellResult {
        final int exit;
        final String output;
        ShellResult(int exit, String output) {
            this.exit = exit;
            this.output = output;
        }
    }

    private ShellResult rootShell(String command) throws Exception {
        Process p = new ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true).start();
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null)
                output.append(line).append('\n');
        }
        return new ShellResult(p.waitFor(), output.toString());
    }

    private static int fromOutput(String data, String prefix, int fallback) {
        for (String line : data.split("\\r?\\n")) {
            if (!line.startsWith(prefix)) continue;
            try { return Integer.parseInt(line.substring(prefix.length()).trim()); }
            catch (NumberFormatException ignored) { return fallback; }
        }
        return fallback;
    }

    private void setControlsActive(boolean active) {
        autoSwitch.setEnabled(active);
        aodSwitch.setEnabled(active);
        autoSlider.setEnabled(active);
        aodSlider.setEnabled(active);
    }

    private void readSettings() {
        loaded = false;
        setControlsActive(false);
        status.setText("正在请求 Root 权限并读取设置…");
        worker.execute(() -> {
            try {
                String command =
                        "printf 'BL_AUTO_ON='; settings get global " + AUTO_ENABLED
                        + "; printf 'BL_AUTO_CAP='; settings get global " + AUTO_CAP
                        + "; printf 'BL_AOD_ON='; settings get global " + AOD_ENABLED
                        + "; printf 'BL_AOD_RATIO='; settings get global " + AOD_RATIO;
                ShellResult r = rootShell(command);
                if (r.exit != 0 || !r.output.contains("BL_AUTO_ON=")
                        || !r.output.contains("BL_AOD_RATIO="))
                    throw new Exception(r.output.trim());
                boolean newAuto = fromOutput(r.output, "BL_AUTO_ON=", 0) == 1;
                boolean newAod = fromOutput(r.output, "BL_AOD_ON=", 0) == 1;
                int newCap = Math.max(1, Math.min(100,
                        fromOutput(r.output, "BL_AUTO_CAP=", 100)));
                int newRatio = Math.max(1, Math.min(100,
                        fromOutput(r.output, "BL_AOD_RATIO=", 10)));
                runOnUiThread(() -> {
                    autoOn = newAuto;
                    aodOn = newAod;
                    cap = newCap;
                    ratio = newRatio;
                    autoSwitch.setChecked(newAuto);
                    aodSwitch.setChecked(newAod);
                    autoSlider.setProgress(newCap - 1);
                    aodSlider.setProgress(newRatio - 1);
                    loaded = true;
                    setControlsActive(true);
                    status.setText("已读取系统设置 · Root 已授权");
                });
            } catch (Exception ex) {
                runOnUiThread(() -> status.setText(
                        "读取失败：" + ex.getMessage()
                        + "\n请在 KernelSU 中允许本应用使用 Root，再点「刷新设置」。"));
            }
        });
    }

    private void saveSettings() {
        if (!loaded) return;
        final int newCap = cap;
        final int newRatio = ratio;
        final boolean newAuto = autoOn;
        final boolean newAod = aodOn;
        status.setText("正在保存设置…");
        worker.execute(() -> {
            try {
                String command = "settings put global " + AUTO_CAP + " " + newCap
                        + " && settings put global " + AOD_RATIO + " " + newRatio
                        + " && settings put global " + AUTO_ENABLED + " " + (newAuto ? 1 : 0)
                        + " && settings put global " + AOD_ENABLED + " " + (newAod ? 1 : 0);
                ShellResult r = rootShell(command);
                if (r.exit != 0)
                    throw new Exception(r.output.trim());
                runOnUiThread(() -> {
                    if (cap == newCap && ratio == newRatio
                            && autoOn == newAuto && aodOn == newAod)
                        status.setText("已保存 · 自动上限 " + newCap
                                + "% · AOD 比例 " + newRatio + "%");
                });
            } catch (Exception ex) {
                runOnUiThread(() -> status.setText(
                        "保存失败：" + ex.getMessage() + "，请检查 Root 授权。"));
            }
        });
    }

    @Override protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }
}
