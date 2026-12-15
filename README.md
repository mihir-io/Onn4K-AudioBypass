# onn. 4K Pro Audio Bypass

This Magisk module exposes the built-in **Passthrough** choice in the 2024 onn. 4K Pro’s Amlogic sound settings. It supplies the firmware’s Passthrough configuration and includes an optional root ADB helper.

The installer checks for the 2024 model (`SNA` / `jarvis`) and matching stock Android and vendor builds `URO4.260304.092` (`16202347`).

## Installation

1. Download the Magisk ZIP from [Releases](../../releases).
2. Install the ZIP from **Modules → Install from storage** in Magisk, then reboot the Onn.
3. In Amlogic **Sound → Advanced sound settings → Select formats**, choose **Passthrough**.

If you need to open the Amlogic Sound screen from ADB, run this command.

```sh
adb shell am start -a android.settings.SOUND_SETTINGS -p com.droidlogic.tv.settings
```

Choose **Automatic** in the same menu to return to Auto. Disable the module in Magisk and reboot to restore the original menu.

## Playback verified over HDMI

These tests used a Yamaha RX-V571 and the stock Onn audio libraries.

| Source | HDMI output |
| --- | --- |
| Dolby Digital 5.1 (AC-3) | Dolby Digital |
| Dolby Digital Plus 5.1 (E-AC-3) | Dolby Digital Plus |
| Core DTS 5.1 | DTS |
| AAC stereo | Stereo PCM |
| Opus 5.1 | 5.1 PCM |
| FLAC 7.1 | 7.1 PCM |

The AC-3 and E-AC-3 checks verified the input and output codec. A byte-for-byte HDMI payload comparison remains unverified. Plex used the DTS core on the DTS-HD MA sample during the standalone test. For the separately tested TrueHD and DTS-HD MA bitstreaming configuration, see the [TrueHD/DTS-HD MA enabler](https://github.com/mihir-io/Onn4K-TrueHD-DTS-HD-MA-enabler).

## Optional root ADB control

The helper can reapply Bypass to the live audio service. Select Passthrough in the stock menu to save the preference. An audio-service restart can reset the live mode to Auto even while the menu still shows Passthrough. If you reapply Bypass mid-playback and HDMI stays in stereo, reopen the stream to renegotiate its channels.

```sh
adb shell -n 'su -M -c "CLASSPATH=/data/adb/modules/onn-stock-passthrough/setparam.dex app_process / SetParam hdmi_format=6"'
```

Use `hdmi_format=5` to select Auto through the helper.

## Build

Use Python 3, a JDK, and a D8 or R8 JAR. Pass `--java-bin` if the JDK is outside your `PATH`.

```sh
python build.py --d8-jar /path/to/r8.jar
```

The script writes the installable ZIP to `build/`.
