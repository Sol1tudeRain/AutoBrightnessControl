# Brightness Link — HyperOS auto brightness min/max

This branch provides a separate **HyperOS** LSPosed build. PixelOS remains unchanged on `main`.

- Scope: **System Framework** (`android`) only.
- Automatic brightness output is clamped between `brightnesslink_auto_min` and `brightnesslink_auto_cap`, expressed as approximate AOSP slider percentages.
- Enable with `settings put global brightnesslink_auto_enabled 1` or the accompanying KernelSU WebUI.
- Values default to **1–100%**, and the feature defaults **off** unless inherited from an earlier installation.
- This build contains **no AOD hooks** and does not modify manual brightness.
- HyperOS vendor-specific brightness paths may bypass the standard hook; inspect LSPosed logs for `BrightnessLinkHyperOS:`.

The LSPosed APK keeps the same application ID as the PixelOS build so it can update that module on the same device. Do not enable two copies of BrightnessLink simultaneously.
