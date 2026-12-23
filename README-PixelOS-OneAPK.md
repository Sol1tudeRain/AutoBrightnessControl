# BrightnessLink · PixelOS standalone LSPosed APK

Branch `pixelos-oneapk` is based on the proven PixelOS `main` hooks.
The module retains:

- Automatic brightness minimum and maximum (1–100% system slider positions), via `AutomaticBrightnessController.getAutomaticScreenBrightness`. The percentage follows the live `BrightnessRangeController` min/max values rather than a stale cached range or a fixed [0,1] reference. HBM can change the absolute backlight value corresponding to the same percentage.
- AOD brightness ratio (1–100%) applied at `DreamManagerService.startDozingInternal`.
- Minimum AOD brightness request **0.005**.
- The AOD ratio uses **saved normal brightness** where available, not continuous ambient-light tracking.

This build includes a launcher UI with both toggles and three sliders plus percentage number inputs. Numeric changes apply using the keyboard Done action or the Apply button. It writes the
same four `Settings.Global` keys as the previous KernelSU WebUI: 
`brightnesslink_auto_enabled`, `brightnesslink_auto_min`, `brightnesslink_auto_cap`,
`brightnesslink_aod_enabled`, `brightnesslink_aod_ratio`.

### Install

1. Install this APK. It has the **same application ID** (`dev.example.brightnesslink`) as the older version; you may need to uninstall the prior APK first if the debug signing key changed.
2. In LSPosed scope enable **System Framework / android**. Reboot once to load the hooks.
3. Launch **Brightness Link (PixelOS)** and grant `su` access in KernelSU when requested.
4. Adjust the settings in the APK. After the initial hook load, slider changes are saved instantly. New AOD brightness applies when AOD next starts.
5. Uninstall the previous KernelSU **controller/WebUI module**; you no longer need its ZIP. **Keep KernelSU root management** to grant the standalone APK permission to write global settings.

Existing values in Settings.Global are read and reused, and are not changed merely by launching the app. Defaults for absent keys match the existing hook source.

Original PixelOS branch: `main`; separate HyperOS branch: `hyperos-auto-range`.
