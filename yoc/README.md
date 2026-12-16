# YOC Audio Bypass

**Test build v1.0.7-yoc.1. No release.** This directory targets the onn. 4K Streaming Box (YOC, AMLS905Y4) on Android 14 URO4.260304.092 build 16202347. The Pro build at the repository root is unchanged. Run these commands from `yoc/`.

This module owns the Amlogic Settings overlay, signed picker, SetParam helper and HAL preference hook. Passthrough protects the user's explicit selection against ordinary Auto requests. Choosing Automatic in the picker clears that preference. Android's Manual codec list is a separate control. The optional watchdog defaults to off. No Zygisk is required.

The overlay preserves the YOC HDMI source selectors and enables the Passthrough option. Startup checks for the stock YOC HAL or the optional [YOC TrueHD and DTS-HD MA test build](https://github.com/mihir-io/Onn4K-TrueHD-DTS-HD-MA-enabler/tree/yoc-testing/yoc) v2.6.1-yoc.3. The combined configuration waits for native Auto initialization before applying its own HAL overlay. The stock path still needs standalone hardware testing.

## Build and configuration

Use Python 3, a JDK, Android SDK build tools, android.jar, a D8 or R8 JAR, and private copies of framework-res.apk and DroidTvSettingsTwoPanel.apk from the matching firmware. Use a private keystore for the picker and keep the same signing identity for upgrades. Supply the signing password through the `ONN_MENU_STOREPASS` environment variable.

```sh
python build.py --d8-jar "$R8" --build-tools "$BUILD_TOOLS" \
  --android-jar "$ANDROID_JAR" --framework-res "$FIRMWARE/framework-res.apk" \
  --settings-apk "$FIRMWARE/DroidTvSettingsTwoPanel.apk" --keystore "$KEYSTORE"
```

The local ZIP is created under `build/`. If using both modules, update the native Auto module first with Bypass disabled. Reboot after each install. After boot, verify the YOC serial and that the picker comes from `/product/app/OnnFormatPicker/`. The picker needs the following broad settings permission for user 0 to save audio preferences.

```sh
adb -s SERIAL shell getprop ro.product.device
adb -s SERIAL shell pm path io.mihir.onn.formatpicker
adb -s SERIAL shell pm grant --user 0 io.mihir.onn.formatpicker android.permission.WRITE_SECURE_SETTINGS
```

Open Amlogic additional settings → Sound → Advanced sound settings → Select formats. To revert, select Automatic, disable this module in Magisk and reboot.

## Local verification

Install Keystone, Capstone and Unicorn. Put the matching stock YOC audio HAL in `$INPUTS/stock.so` and the companion's native Auto HAL in `$INPUTS/truehd.so`. These are private inputs. Run `python src/hal/test_mode.py "$INPUTS"` for both mode suites. To regenerate the checked-in HAL deltas, run `python src/hal/build_mode.py "$INPUTS"` and inspect the diff.

See [checks completed and pending](TESTING.md) before any release.
