package dev.example.brightnesslink;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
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
 * Standalone PixelOS controller for automatic brightness min/max and AOD ratio.
 * Both sliders and editable percentage fields write the same Settings.Global keys.
 */
public final class ControlActivity extends Activity {
    private static final String AUTO_ENABLED = "brightnesslink_auto_enabled";
    private static final String AUTO_MIN = "brightnesslink_auto_min";
    private static final String AUTO_CAP = "brightnesslink_auto_cap";
    private static final String AOD_ENABLED = "brightnesslink_aod_enabled";
    private static final String AOD_RATIO = "brightnesslink_aod_ratio";

    private static final int BG = 0xff10141e;
    private static final int PANEL = 0xff1c2635;
    private static final int TEXT = 0xfff5f7fc;
    private static final int MUTED = 0xffabbad0;
    private static final int BLUE = 0xff68a6ff;
    private static final int FIELD_BG = 0xff121b29;

    private static final int MIN_FIELD = 0;
    private static final int MAX_FIELD = 1;
    private static final int AOD_FIELD = 2;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final SeekBar[] sliders = new SeekBar[3];
    private final EditText[] inputs = new EditText[3];

    private Switch autoSwitch;
    private Switch aodSwitch;
    private TextView status;
    private Button applyButton;
    private boolean loaded = false;
    private boolean rendering = false;
    private boolean autoOn = false;
    private boolean aodOn = false;
    private int min = 1;
    private int max = 100;
    private int ratio = 10;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildUi();
        readSettings();
    }

    private int dp(float value) {
        return (int) (getResources().getDisplayMetrics().density * value + 0.5f);
    }

    private GradientDrawable background(int color, int radius, boolean outlined) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        if (outlined) g.setStroke(dp(1), 0xff465b78);
        return g;
    }

    private TextView text(String content, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(content);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(null, Typeface.BOLD);
        return v;
    }

    private LinearLayout column() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        return c;
    }

    private LinearLayout.LayoutParams marginTop(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        return p;
    }

    private LinearLayout card() {
        LinearLayout card = column();
        card.setPadding(dp(17), dp(18), dp(17), dp(20));
        card.setBackground(background(PANEL, 20, false));
        return card;
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout root = column();
        root.setPadding(dp(18), dp(25), dp(18), dp(30));
        scroll.addView(root);
        setContentView(scroll);

        root.addView(text("PIXEL OS  /  LSPOSED", 12, BLUE, true));
        root.addView(text("Brightness Link", 28, TEXT, true), marginTop(9));
        root.addView(text("自动亮度上下限与 AOD 比例", 14, MUTED, false), marginTop(4));

        LinearLayout autoCard = card();
        root.addView(autoCard, marginTop(22));
        LinearLayout autoHeader = new LinearLayout(this);
        autoHeader.setGravity(Gravity.CENTER_VERTICAL);
        autoHeader.addView(text("自动亮度范围", 18, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        autoSwitch = new Switch(this);
        autoSwitch.setEnabled(false);
        autoHeader.addView(autoSwitch);
        autoCard.addView(autoHeader);
        autoCard.addView(text("仅限制自动亮度计算值，手动亮度不变", 12, MUTED, false),
                marginTop(5));

        addField(autoCard, "最低自动亮度", MIN_FIELD, 1, 12);
        addField(autoCard, "最高自动亮度", MAX_FIELD, 100, 17);
        autoCard.addView(text("拖动滑块，或在右侧输入 1～100 的整数百分比。",
                12, MUTED, false), marginTop(6));

        LinearLayout aodCard = card();
        root.addView(aodCard, marginTop(15));
        LinearLayout aodHeader = new LinearLayout(this);
        aodHeader.setGravity(Gravity.CENTER_VERTICAL);
        aodHeader.addView(text("AOD 亮度比例", 18, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        aodSwitch = new Switch(this);
        aodSwitch.setEnabled(false);
        aodHeader.addView(aodSwitch);
        aodCard.addView(aodHeader);
        aodCard.addView(text("基于保存的普通亮度计算；最低 AOD 请求值 0.005",
                12, MUTED, false), marginTop(5));
        addField(aodCard, "AOD 比例", AOD_FIELD, 10, 15);

        applyButton = new Button(this);
        applyButton.setText("应用输入的数字");
        applyButton.setEnabled(false);
        root.addView(applyButton, marginTop(20));

        status = text("正在请求 Root 权限并读取设置…", 13, MUTED, false);
        root.addView(status, marginTop(15));

        Button reload = new Button(this);
        reload.setText("刷新系统设置");
        root.addView(reload, marginTop(10));
        reload.setOnClickListener(v -> readSettings());

        root.addView(text("输入数字后，按键盘「完成」或「应用输入的数字」。"
                + " 滑块松手后自动保存；AOD 的新比例在下一次进入 AOD 时应用。",
                12, MUTED, false), marginTop(17));
        root.addView(text("只需 LSPosed APK；需要 KernelSU 提供 su 授权，不需要控制面板 ZIP。",
                12, MUTED, false), marginTop(9));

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
        applyButton.setOnClickListener(v -> applyTypedValues());
    }

    private void addField(LinearLayout parent, String title, int field,
                          int initial, int top) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(text(title, 15, TEXT, false),
                new LinearLayout.LayoutParams(0, -2, 1f));
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setInputType(InputType.TYPE_CLASS_NUMBER);
        edit.setImeOptions(EditorInfo.IME_ACTION_DONE);
        edit.setSelectAllOnFocus(true);
        edit.setTextSize(17);
        edit.setTextColor(TEXT);
        edit.setGravity(Gravity.CENTER);
        edit.setPadding(dp(9), dp(8), dp(9), dp(8));
        edit.setBackground(background(FIELD_BG, 10, true));
        edit.setText(String.valueOf(initial));
        edit.setEnabled(false);
        row.addView(edit, new LinearLayout.LayoutParams(dp(78), -2));
        TextView pct = text("%", 15, MUTED, false);
        LinearLayout.LayoutParams pctParams = new LinearLayout.LayoutParams(-2, -2);
        pctParams.leftMargin = dp(8);
        row.addView(pct, pctParams);
        parent.addView(row, marginTop(top));

        SeekBar slider = new SeekBar(this);
        slider.setMin(1);
        slider.setMax(100);
        slider.setProgress(initial);
        slider.setEnabled(false);
        slider.setProgressTintList(ColorStateList.valueOf(BLUE));
        slider.setThumbTintList(ColorStateList.valueOf(BLUE));
        parent.addView(slider, marginTop(7));
        inputs[field] = edit;
        sliders[field] = slider;

        edit.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE && loaded) {
                applyTypedValues();
                edit.clearFocus();
                return true;
            }
            return false;
        });
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress,
                                                     boolean fromUser) {
                if (!loaded || !fromUser || rendering) return;
                int p = Math.max(1, Math.min(100, progress));
                if (field == MIN_FIELD) {
                    min = p;
                    if (min > max) max = min;
                } else if (field == MAX_FIELD) {
                    max = p;
                    if (max < min) min = max;
                } else {
                    ratio = p;
                }
                renderNumbers();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                if (loaded) saveSettings();
            }
        });
    }

    private void renderNumbers() {
        rendering = true;
        int[] values = {min, max, ratio};
        for (int i = 0; i < values.length; i++) {
            sliders[i].setProgress(values[i]);
            inputs[i].setText(String.valueOf(values[i]));
        }
        rendering = false;
    }

    private void enableControls(boolean enable) {
        autoSwitch.setEnabled(enable);
        aodSwitch.setEnabled(enable);
        applyButton.setEnabled(enable);
        for (int i = 0; i < sliders.length; i++) {
            sliders[i].setEnabled(enable);
            inputs[i].setEnabled(enable);
        }
    }

    private int getInput(int field) throws NumberFormatException {
        String v = inputs[field].getText().toString().trim();
        int n = Integer.parseInt(v);
        if (n < 1 || n > 100) {
            throw new NumberFormatException("请输入 1～100 的整数");
        }
        return n;
    }

    private void applyTypedValues() {
        if (!loaded) return;
        int newMin, newMax, newRatio;
        try {
            newMin = getInput(MIN_FIELD);
            newMax = getInput(MAX_FIELD);
            newRatio = getInput(AOD_FIELD);
        } catch (NumberFormatException ex) {
            status.setText("请输入 1～100 之间的整数百分比，未保存。");
            return;
        }
        if (newMin > newMax) {
            inputs[MIN_FIELD].setError("最低自动亮度不能超过最高自动亮度");
            status.setText("最低自动亮度不能大于最高自动亮度，未保存。");
            return;
        }
        min = newMin;
        max = newMax;
        ratio = newRatio;
        renderNumbers();
        saveSettings();
    }

    private static final class ShellResult {
        final int exit;
        final String output;
        ShellResult(int code, String output) {
            this.exit = code;
            this.output = output;
        }
    }

    private ShellResult rootShell(String command) throws Exception {
        Process p = new ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true).start();
        StringBuilder result = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) result.append(line).append('\n');
        }
        return new ShellResult(p.waitFor(), result.toString());
    }

    private static int parseKey(String output, String key, int fallback) {
        for (String line : output.split("\\r?\\n")) {
            if (!line.startsWith(key)) continue;
            try {
                return Integer.parseInt(line.substring(key.length()).trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private void readSettings() {
        loaded = false;
        enableControls(false);
        status.setText("正在读取 Root 设置…");
        worker.execute(() -> {
            try {
                String cmd = "printf 'BL_AUTO_ON='; settings get global " + AUTO_ENABLED
                        + "; printf 'BL_AUTO_MIN='; settings get global " + AUTO_MIN
                        + "; printf 'BL_AUTO_CAP='; settings get global " + AUTO_CAP
                        + "; printf 'BL_AOD_ON='; settings get global " + AOD_ENABLED
                        + "; printf 'BL_AOD_RATIO='; settings get global " + AOD_RATIO;
                ShellResult r = rootShell(cmd);
                if (r.exit != 0 || !r.output.contains("BL_AUTO_ON=")
                        || !r.output.contains("BL_AOD_RATIO=")) {
                    throw new Exception(r.output.trim());
                }
                boolean nextAuto = parseKey(r.output, "BL_AUTO_ON=", 0) == 1;
                boolean nextAod = parseKey(r.output, "BL_AOD_ON=", 0) == 1;
                int nextMax = Math.max(1, Math.min(100,
                        parseKey(r.output, "BL_AUTO_CAP=", 100)));
                int nextMin = Math.max(1, Math.min(nextMax,
                        parseKey(r.output, "BL_AUTO_MIN=", 1)));
                int nextRatio = Math.max(1, Math.min(100,
                        parseKey(r.output, "BL_AOD_RATIO=", 10)));
                runOnUiThread(() -> {
                    autoOn = nextAuto;
                    aodOn = nextAod;
                    min = nextMin;
                    max = nextMax;
                    ratio = nextRatio;
                    autoSwitch.setChecked(nextAuto);
                    aodSwitch.setChecked(nextAod);
                    renderNumbers();
                    loaded = true;
                    enableControls(true);
                    status.setText("Root 已授权，设置已读取。");
                });
            } catch (Exception ex) {
                runOnUiThread(() -> status.setText(
                        "读取失败：" + ex.getMessage()
                        + "\n请在 KernelSU 中授予本应用 Root 权限，然后点「刷新系统设置」。"));
            }
        });
    }

    private void saveSettings() {
        if (!loaded) return;
        final int currentMin = min, currentMax = max, currentRatio = ratio;
        final boolean currentAuto = autoOn, currentAod = aodOn;
        status.setText("正在保存设置…");
        worker.execute(() -> {
            try {
                String cmd = "settings put global " + AUTO_MIN + " " + currentMin
                        + " && settings put global " + AUTO_CAP + " " + currentMax
                        + " && settings put global " + AOD_RATIO + " " + currentRatio
                        + " && settings put global " + AUTO_ENABLED + " " + (currentAuto ? 1 : 0)
                        + " && settings put global " + AOD_ENABLED + " " + (currentAod ? 1 : 0);
                ShellResult r = rootShell(cmd);
                if (r.exit != 0) throw new Exception(r.output.trim());
                runOnUiThread(() -> {
                    if (min == currentMin && max == currentMax && ratio == currentRatio
                            && autoOn == currentAuto && aodOn == currentAod) {
                        status.setText("已保存：自动亮度 " + currentMin + "%～" + currentMax
                                + "%，AOD 比例 " + currentRatio + "%");
                    }
                });
            } catch (Exception ex) {
                runOnUiThread(() -> status.setText(
                        "保存失败：" + ex.getMessage() + "，请检查 Root 权限。"));
            }
        });
    }

    @Override protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }
}
