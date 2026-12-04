package dev.example.brightnesslink;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Standalone LSPosed settings UI; no KernelSU WebUI or companion ZIP required. */
public final class RangeActivity extends Activity {
    private static final int BG = 0xff10151f;
    private static final int CARD = 0xff1c2432;
    private static final int ACCENT = 0xff5b9eff;
    private static final int WHITE = 0xfff2f5fc;
    private static final int SECONDARY = 0xffa9b8cb;
    private static final String ENABLED = "brightnesslink_auto_enabled";
    private static final String MIN = "brightnesslink_auto_min";
    private static final String MAX = "brightnesslink_auto_cap";

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private int min = 1;
    private int max = 100;
    private boolean enabled = false;
    private boolean loaded = false;
    private TextView lowText, highText, status;
    private RangeBar bar;
    private Switch toggle;
    private Button retry;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildUi();
        readSettings();
    }

    private int dp(float value) {
        return (int) (getResources().getDisplayMetrics().density * value + 0.5f);
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView text(String value, int sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(null, android.graphics.Typeface.BOLD);
        return v;
    }

    private LinearLayout vertical() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        LinearLayout root = vertical();
        root.setPadding(dp(20), dp(30), dp(20), dp(24));
        scroll.addView(root);
        setContentView(scroll);

        TextView eyebrow = text("HYPEROS  /  LSPOSED", 12, ACCENT, true);
        root.addView(eyebrow);
        TextView title = text("自动亮度范围", 27, WHITE, true);
        LinearLayout.LayoutParams titleP = new LinearLayout.LayoutParams(-1, -2);
        titleP.topMargin = dp(10);
        root.addView(title, titleP);
        TextView subtitle = text("限制系统自动亮度的最低值与最高值。手动亮度和 AOD 不受影响。", 13, SECONDARY, false);
        LinearLayout.LayoutParams subtitleP = new LinearLayout.LayoutParams(-1, -2);
        subtitleP.topMargin = dp(9);
        root.addView(subtitle, subtitleP);

        LinearLayout card = vertical();
        card.setPadding(dp(18), dp(20), dp(18), dp(20));
        card.setBackground(rounded(CARD, 20));
        LinearLayout.LayoutParams cardP = new LinearLayout.LayoutParams(-1, -2);
        cardP.topMargin = dp(24);
        root.addView(card, cardP);

        LinearLayout switchRow = new LinearLayout(this);
        switchRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView switchLabel = text("启用自动亮度范围", 16, WHITE, true);
        switchRow.addView(switchLabel, new LinearLayout.LayoutParams(0, -2, 1f));
        toggle = new Switch(this);
        toggle.setEnabled(false);
        switchRow.addView(toggle);
        card.addView(switchRow);

        View divider = new View(this);
        divider.setBackgroundColor(0xff344052);
        LinearLayout.LayoutParams dividerP = new LinearLayout.LayoutParams(-1, dp(1));
        dividerP.topMargin = dp(20);
        dividerP.bottomMargin = dp(20);
        card.addView(divider, dividerP);

        LinearLayout values = new LinearLayout(this);
        values.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout lowBox = vertical();
        lowBox.addView(text("最低亮度", 13, SECONDARY, false));
        lowText = text("1%", 29, WHITE, true);
        lowBox.addView(lowText);
        values.addView(lowBox, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout highBox = vertical();
        highBox.setGravity(Gravity.RIGHT);
        highBox.addView(text("最高亮度", 13, SECONDARY, false));
        highText = text("100%", 29, WHITE, true);
        highBox.addView(highText);
        values.addView(highBox, new LinearLayout.LayoutParams(0, -2, 1f));
        card.addView(values);

        bar = new RangeBar();
        bar.setEnabled(false);
        LinearLayout.LayoutParams barP = new LinearLayout.LayoutParams(-1, dp(78));
        barP.topMargin = dp(12);
        card.addView(bar, barP);
        bar.setListener((low, high, done) -> {
            min = low;
            max = high;
            redrawLabels();
            if (done) writeSettings();
        });

        LinearLayout ends = new LinearLayout(this);
        TextView l = text("1%", 12, SECONDARY, false);
        TextView r = text("100%", 12, SECONDARY, false);
        ends.addView(l, new LinearLayout.LayoutParams(0, -2, 1f));
        r.setGravity(Gravity.RIGHT);
        ends.addView(r, new LinearLayout.LayoutParams(0, -2, 1f));
        card.addView(ends);

        TextView hint = text("拖动左右两个圆点，设置允许的亮度范围。百分比代表近似系统亮度滑块位置，不是 nits 的线性比例。", 12, SECONDARY, false);
        LinearLayout.LayoutParams hintP = new LinearLayout.LayoutParams(-1, -2);
        hintP.topMargin = dp(18);
        card.addView(hint, hintP);

        status = text("正在读取 Root 设置…", 13, SECONDARY, false);
        LinearLayout.LayoutParams statP = new LinearLayout.LayoutParams(-1, -2);
        statP.topMargin = dp(20);
        root.addView(status, statP);

        retry = new Button(this);
        retry.setText("重新读取");
        LinearLayout.LayoutParams retryP = new LinearLayout.LayoutParams(-1, -2);
        retryP.topMargin = dp(10);
        root.addView(retry, retryP);
        retry.setOnClickListener(v -> readSettings());

        TextView footer = text("作用域：系统框架（System Framework） · 需要 KernelSU / su 授权 · 修改后无需重新安装控制面板", 12, SECONDARY, false);
        LinearLayout.LayoutParams footP = new LinearLayout.LayoutParams(-1, -2);
        footP.topMargin = dp(16);
        root.addView(footer, footP);

        toggle.setOnCheckedChangeListener((CompoundButton button, boolean checked) -> {
            if (!loaded) return;
            enabled = checked;
            writeSettings();
        });
    }

    private void redrawLabels() {
        lowText.setText(min + "%");
        highText.setText(max + "%");
        bar.updateRange(min, max);
    }

    private static final class ShellOutput {
        final int exit;
        final String output;
        ShellOutput(int exit, String output) { this.exit = exit; this.output = output; }
    }

    private ShellOutput runRoot(String cmd) throws Exception {
        Process process = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
        StringBuilder result = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) result.append(line).append('\n');
        }
        return new ShellOutput(process.waitFor(), result.toString());
    }

    private int parse(String[] lines, int idx, int def) {
        if (idx >= lines.length) return def;
        try { return Integer.parseInt(lines[idx].trim()); }
        catch (NumberFormatException e) { return def; }
    }

    private void readSettings() {
        loaded = false;
        toggle.setEnabled(false);
        bar.setEnabled(false);
        status.setText("正在读取 Root 设置…");
        worker.execute(() -> {
            try {
                ShellOutput shell = runRoot("settings get global " + ENABLED
                        + "; settings get global " + MIN + "; settings get global " + MAX);
                if (shell.exit != 0) throw new Exception(shell.output.trim());
                String[] lines = shell.output.trim().split("\\r?\\n");
                if (lines.length < 3) throw new Exception("未能读取系统设置：" + shell.output.trim());
                int e = parse(lines, 0, 0);
                int low = Math.max(1, Math.min(99, parse(lines, 1, 1)));
                int high = Math.max(low + 1, Math.min(100, parse(lines, 2, 100)));
                runOnUiThread(() -> {
                    min = low;
                    max = high;
                    enabled = e == 1;
                    redrawLabels();
                    toggle.setChecked(enabled);
                    loaded = true;
                    toggle.setEnabled(true);
                    bar.setEnabled(true);
                    status.setText("已连接 Root · " + (enabled ? "限制已启用" : "限制已关闭"));
                });
            } catch (Exception e) {
                runOnUiThread(() ->
                        status.setText("Root 读取失败：" + e.getMessage()
                                + "\n请在 KernelSU 中允许本应用使用 Root，然后点重新读取。"));
            }
        });
    }

    private void writeSettings() {
        if (!loaded) return;
        final int low = min, high = max;
        final int on = enabled ? 1 : 0;
        status.setText("正在保存…");
        worker.execute(() -> {
            try {
                String cmd = "settings put global " + MIN + " " + low
                        + " && settings put global " + MAX + " " + high
                        + " && settings put global " + ENABLED + " " + on;
                ShellOutput result = runRoot(cmd);
                if (result.exit != 0) throw new Exception(result.output.trim());
                runOnUiThread(() -> {
                    if (min == low && max == high && (enabled ? 1 : 0) == on)
                        status.setText("已保存 · " + low + "% ～ " + high + "%"
                                + (on == 1 ? "（启用中）" : "（已关闭）"));
                });
            } catch (Exception ex) {
                runOnUiThread(() ->
                        status.setText("保存失败：" + ex.getMessage() + "，请检查 Root 权限。"));
            }
        });
    }

    @Override protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }

    private interface OnRangeChanged { void changed(int low, int high, boolean completed); }

    private final class RangeBar extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private OnRangeChanged listener;
        private int low = 1, high = 100;
        private int active = -1;
        private float startX, endX;

        RangeBar() {
            super(RangeActivity.this);
            setContentDescription("自动亮度区间，最低 1%，最高 100%");
            setFocusable(true);
        }

        void setListener(OnRangeChanged cb) { listener = cb; }
        void updateRange(int l, int h) {
            low = l;
            high = h;
            setContentDescription("自动亮度区间，最低 " + l + "%，最高 " + h + "%");
            invalidate();
        }

        private float x(int pct) {
            return startX + (pct - 1) * (endX - startX) / 99f;
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            startX = dp(15);
            endX = Math.max(startX + 1, getWidth() - dp(15));
            float y = getHeight() * 0.5f;
            float radius = dp(5);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff3d495a);
            c.drawRoundRect(new RectF(startX, y - radius, endX, y + radius),
                    radius, radius, paint);
            paint.setColor(ACCENT);
            c.drawRoundRect(new RectF(x(low), y - radius, x(high), y + radius),
                    radius, radius, paint);
            drawThumb(c, x(low), y);
            drawThumb(c, x(high), y);
        }

        private void drawThumb(Canvas c, float x, float y) {
            paint.setColor(WHITE);
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(x, y, dp(12), paint);
            paint.setColor(ACCENT);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            c.drawCircle(x, y, dp(12), paint);
            paint.setStyle(Paint.Style.FILL);
        }

        @Override public boolean onTouchEvent(MotionEvent ev) {
            if (!isEnabled()) return false;
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                active = Math.abs(ev.getX() - x(low)) <= Math.abs(ev.getX() - x(high))
                        ? 0 : 1;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
            if (ev.getActionMasked() == MotionEvent.ACTION_MOVE
                    || ev.getActionMasked() == MotionEvent.ACTION_UP) {
                if (active == -1) return false;
                int p = Math.max(1, Math.min(100,
                        1 + Math.round(99f * (ev.getX() - startX) / (endX - startX))));
                if (active == 0) low = Math.max(1, Math.min(high - 1, p));
                else high = Math.min(100, Math.max(low + 1, p));
                invalidate();
                boolean done = ev.getActionMasked() == MotionEvent.ACTION_UP;
                if (listener != null) listener.changed(low, high, done);
                if (done) {
                    active = -1;
                    getParent().requestDisallowInterceptTouchEvent(false);
                    performClick();
                }
                return true;
            }
            if (ev.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                active = -1;
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            }
            return super.onTouchEvent(ev);
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }
    }
}
