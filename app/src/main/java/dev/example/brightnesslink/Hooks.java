package dev.example.brightnesslink;

import android.content.Context;
import android.provider.Settings;
import android.view.Display;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * HyperOS auto brightness range. Only touches automatic-brightness calculations
 * in system_server; no AOD or manual brightness override.
 */
public final class Hooks implements IXposedHookLoadPackage {
    private static final String TAG = "BrightnessLinkHyperOS: ";
    private static final String KEY_ENABLED = "brightnesslink_auto_enabled";
    private static final String KEY_MIN = "brightnesslink_auto_min";
    private static final String KEY_MAX = "brightnesslink_auto_cap";
    private static int loggedChanges = 0;
    private static int loggedSkips = 0;

    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        if (!"android".equals(p.packageName)) return;
        if (!"android".equals(p.processName) && !"system_server".equals(p.processName)) return;
        installHooks(p.classLoader);
    }

    private static int globalInt(Context ctx, String key, int def) {
        try { return Settings.Global.getInt(ctx.getContentResolver(), key, def); }
        catch (Throwable ignored) { return def; }
    }

    private static float gammaToLinear(int percent) {
        float x = Math.max(0f, Math.min(1f, percent / 100f));
        float value = x <= 0.5f
                ? (x / 0.5f) * (x / 0.5f)
                : (float) Math.exp((x - 0.55991073f) / 0.17883277f) + 0.28466892f;
        return Math.max(0f, Math.min(1f, value / 12f));
    }

    private static void installHooks(ClassLoader loader) {
        try {
            Class<?> cls = XposedHelpers.findClass(
                    "com.android.server.display.AutomaticBrightnessController", loader);
            XC_MethodHook rangeHook = new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Object result = param.getResult();
                        if (!(result instanceof Float)) return;
                        float old = ((Float) result).floatValue();
                        // 0 can indicate screen-off; negatives and NaN indicate invalid data.
                        if (!Float.isFinite(old) || old <= 0f || old > 1f) return;

                        Context ctx;
                        try {
                            ctx = (Context) XposedHelpers.getObjectField(param.thisObject, "mContext");
                        } catch (Throwable t) {
                            if (++loggedSkips <= 4)
                                XposedBridge.log(TAG + "skip: no mContext " + t);
                            return;
                        }
                        if (ctx == null) return;
                        if (globalInt(ctx, KEY_ENABLED, 0) != 1) return;
                        // Do not interfere when the system is in manual brightness mode.
                        int mode = Settings.System.getInt(ctx.getContentResolver(),
                                Settings.System.SCREEN_BRIGHTNESS_MODE, 0);
                        if (mode != Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) return;

                        // Skip Doze/AOD if the vendor exposes display state here.
                        try {
                            int state = XposedHelpers.getIntField(param.thisObject, "mDisplayState");
                            if (state == Display.STATE_DOZE
                                    || state == Display.STATE_DOZE_SUSPEND
                                    || state == Display.STATE_OFF) return;
                        } catch (Throwable ignored) { }

                        int min = Math.max(1, Math.min(99, globalInt(ctx, KEY_MIN, 1)));
                        int max = Math.max(min + 1, Math.min(100, globalInt(ctx, KEY_MAX, 100)));
                        float low = gammaToLinear(min);
                        float high = gammaToLinear(max);
                        float target = Math.max(low, Math.min(high, old));
                        if (Math.abs(target - old) > 0.000001f) {
                            param.setResult(Float.valueOf(target));
                            if (++loggedChanges <= 35)
                                XposedBridge.log(TAG + "range applied "
                                        + old + " => " + target
                                        + " min=" + min + "% max=" + max + "%"
                                        + " hook=AutomaticBrightnessController");
                        }
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "range hook error: " + t);
                    }
                }
            };
            int getCount = XposedBridge.hookAllMethods(
                    cls, "getAutomaticScreenBrightness", rangeHook).size();
            int clampCount = XposedBridge.hookAllMethods(
                    cls, "clampScreenBrightness", rangeHook).size();
            XposedBridge.log(TAG + "range hooks installed get=" + getCount
                    + " clamp=" + clampCount + " (System Framework)");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "range hooks unavailable on ROM: " + t);
        }
    }
}
