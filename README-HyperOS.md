# Brightness Link — HyperOS auto brightness min/max

This branch provides a separate **HyperOS** LSPosed build with a self-contained launcher activity.
PixelOS remains unchanged on `main`.

## Installation

1. Install the APK. The package name is `dev.example.brightnesslink`, the same as the earlier variant.
2. Grant **System Framework** scope in LSPosed, and reboot once for hooks.
3. Open **Brightness Link (HyperOS)** from your launcher and grant **Root (su)** access in KernelSU.
4. Enable the feature and drag the left/right handles to select minimum/maximum automatic brightness.

**No KernelSU WebUI / ZIP is necessary**. The prior KernelSU companion module can be removed. Both
interfaces use the same Settings.Global keys: `brightnesslink_auto_enabled`,
`brightnesslink_auto_min`, and `brightnesslink_auto_cap`.

Only Android's `AutomaticBrightnessController` is hooked; manual brightness and AOD are untouched.
The UI controls approximate gamma-corrected brightness slider percentages, not linear physical nits.
HyperOS vendor paths may bypass the standard automatic-brightness hook; verify LSPosed log lines
containing `BrightnessLinkHyperOS:`. Requires a working `su` implementation.

Note: This GitHub Actions debug build may use a different signing key than a previously installed
debug build. If Android reports `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, uninstall the existing
BrightnessLink APK (disable the old LSPosed module first) and install the new one.
