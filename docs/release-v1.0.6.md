# Audio Bypass v1.0.6

**Passthrough now stays selected without a polling service.** This release adds a five-choice format dialog and an optional watchdog. The default is **Off**. Use **Automatic** in the same dialog to release Passthrough.

[Download the Magisk ZIP](https://github.com/mihir-io/Onn4K-AudioBypass/releases/download/v1.0.6/onn-stock-passthrough-v1.0.6.zip) · [Setup and rollback](https://github.com/mihir-io/Onn4K-AudioBypass/blob/v1.0.6/README.md#install-or-revert) · [Test results](https://github.com/mihir-io/Onn4K-AudioBypass/blob/v1.0.6/docs/testing-v1.0.6.md)

## Install or upgrade

For the **2024 onn. 4K Pro** (`SNA` / `jarvis`) on Android 14 **URO4.260304.092** (16202347). The installer checks the Android and vendor builds, Amlogic Settings APK, vendor audio configuration and supported audio HAL. Zygisk is unnecessary. YOC is unsupported.

1. Install **onn-stock-passthrough-v1.0.6.zip** in Magisk on the running device. You can upgrade directly from v1.0.1. Reboot with HDMI connected.
2. **New since v1.0.1** — the bundled dialog needs a one-time ADB grant. This permission allows broad changes to Android settings. Grant it only if you trust the installed package. Check that its path is `/product/app/OnnFormatPicker/OnnFormatPicker.apk` first.

   ```sh
   adb shell pm path io.mihir.onn.formatpicker
   adb shell pm grant --user 0 io.mihir.onn.formatpicker android.permission.WRITE_SECURE_SETTINGS
   ```

3. Open **Amlogic additional settings → Sound → Advanced sound settings → Select formats**. Choose **Passthrough**. Leave **Watchdog** off unless you observe an unexpected mode change.

Audio Bypass works on stock SNA audio libraries or alongside [TrueHD/DTS-HD v2.6.0](https://github.com/mihir-io/Onn4K-TrueHD-DTS-HD-MA-enabler/releases/tag/v2.6.0). The separate module supplies the lossless format changes. When installing both from scratch, install TrueHD/DTS-HD and reboot first. To change the underlying TrueHD module later, disable Audio Bypass in Magisk and reboot before updating it. Re-enable Audio Bypass only with a supported HAL.

## Changes since v1.0.1

* The Amlogic **Select formats** row opens a TV dialog with **Automatic**, **None**, **Passthrough**, **Always** and **Manual**. The English dialog displays the saved codec selection. Manual reuses Android's codec list and refreshes the Sound screen to show the firmware switches. The rest of the Amlogic app and Dolby Audio Processing remain stock.
* A separate saved preference records an explicit Passthrough choice. A systemless audio HAL hook handles initialization, HDMI mode changes and Manual format requests. The hook preserves the Manual list and keeps unsolicited Auto requests from changing the transport. Selecting any other mode in the dialog releases the lock.
* Startup lets the firmware establish its audio route before applying Passthrough. This fixes a silent PCM path seen during development. A one-time Manual profile refresh follows the audio restart. The module checks the running audio service and can roll back its own failed mount.
* The optional watchdog checks the reported HDMI mode every **2, 5, 10, 30 or 60 seconds**. The saved default is 10 seconds. The menu explains its purpose and indicates when it is waiting for Passthrough. It runs only while enabled with Passthrough selected and permission granted. It keeps diagnostic counters in memory and creates no per-check file logs.
* The installer, build tools and tests cover the stock and v2.6.0 HAL variants. The module generates a verified image on the device and leaves the underlying library intact. Uninstall removes the three module preferences.

## Tested on hardware

| Test | Result |
| --- | --- |
| Stock SNA audio, then TrueHD/DTS-HD v2.6.0 | Both booted in Bypass with the watchdog off. The stock configuration also switched to Automatic and back. |
| Direct LG C5 | Picture and clear NHK audio returned after a TV power cycle, a separate HDMI unplug/replug and a short Onn sleep/wake. |
| Plex, Next Player off, direct Yamaha RX-V571 | The receiver confirmed clear DTS-HD MA 5.1 with the watchdog off and on. Auto requests left the carrier active. The two-second run recorded 27 checks, zero corrections and zero failures. |
| Watchdog recovery | Deliberately releasing the live lock triggered recovery at 2 and 5 seconds. Standby, reboot restoration, disabling and longer intervals were checked. |
| Offline HAL tests | 322 cases passed on each input, 644 total. The rebuilt payloads matched the tested ZIP apart from independent test signing. |

**Known limitation during a forced Android audio-service restart.** Plex resumed TrueHD on the C5 after about 15 seconds. With DTS-HD MA on the Yamaha, Plex released its audio track and continued silently. Pause and play did not recover it. Back out to the title and select **Resume**. This restored clear DTS-HD MA. The watchdog monitors mode changes and cannot restore a track dropped by the player.

**ZIP SHA-256** `bfc4e16b41310b8512585982d55371143971362bbb44cf1c8316663830ada4a4`
