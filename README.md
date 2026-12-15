# onn. 4K Pro Audio Bypass

This Magisk module exposes the built-in **Passthrough** choice in the 2024 onn. 4K Pro’s Amlogic sound settings. It includes the vendor audio configuration and a root ADB helper.

The installer checks for the 2024 model (`SNA` / `jarvis`) and matching stock Android and vendor builds `URO4.260304.092` (`16202347`).

## Audio Bypass v1.0.6

[Download the Magisk ZIP](https://github.com/mihir-io/Onn4K-AudioBypass/releases/download/v1.0.6/onn-stock-passthrough-v1.0.6.zip) · [Installation](#install-or-revert) · [Changes since v1.0.1](docs/release-v1.0.6.md) · [Hardware and test report](docs/testing-v1.0.6.md)

**Upgrading from v1.0.1** requires a one-time ADB permission for the
included format dialog. Install over the existing module and reboot.
The new HAL hook keeps Passthrough selected with the watchdog off.

Use **Amlogic additional settings → Sound → Advanced sound settings →
Select formats → Passthrough** to keep the HDMI output in Bypass.
Choosing **Automatic**, **None**, **Always** or **Manual** there releases
the preference. Back cancels without saving. The format selector is in
English and the rest of the Amlogic application remains in place.

The picker saves a separate yes/no preference for Passthrough. The
firmware can overwrite its own mode value without an explicit action.
Editing codec switches in Android still changes Android's format policy.
Use the Amlogic picker to exit Passthrough before requesting PCM-only
or a fully automatic output. A Bypass preference does not invent codec
support or guarantee that a particular track will be bitstreamed.

This release supports the original SNA URO4.260304.092 HAL
and the exact SNA TrueHD/DTS-HD v2.6.0 HAL. The TrueHD module is optional.
YOC is unsupported. The HAL hook works with the watchdog off.
No Zygisk, persistent root app or SELinux policy change is needed.

The module uses the firmware's own Passthrough capability. A
resource overlay replaces only `xml/advanced_sound` on the verified settings
APK. It reproduces the original screen from the firmware resources, keeps
the original list preference available for the settings fragment to find,
and sends **Select formats** to a small TV dialog. The five choices and
hints in this new dialog are in English. Dolby Audio Processing belongs
to the stock firmware and has not been modified.

### Optional watchdog

Open **Amlogic additional settings → Sound → Advanced sound settings →
Select formats → Watchdog**. Use the remote to switch **Enable watchdog**
on or off and choose a check interval of 2, 5, 10, 30 or 60 seconds.
The default is **Off** with 10 seconds selected. Back returns to Select
formats. Changes are saved immediately. The interval can be set while off.

| Watchdog row | Behavior |
| --- | --- |
| Off | No polling service. The HAL hook handles mode changes directly. |
| Standby | Enabled in settings, waiting for Passthrough. No polling service. |
| On | Passthrough is selected. The picker runs a single optional foreground service. |

Leave the watchdog off for normal use. The HAL still handles normal mode changes
synchronously. The watchdog uses Android AudioManager to read
`digital_output_format`. Only if a reported mode differs from Bypass
and both preferences are still enabled does it reapply Passthrough.
No reboot is needed to turn it on or change the interval. Choosing another
audio mode stops the service, leaving the saved interval intact. Selecting
Passthrough again starts it if enabled. A successful module startup
restores an armed watchdog after HDMI initialization.

The service is private to the picker and uses a low-importance foreground
notification. The APK declares the standard foreground service and special-use
foreground service permissions. No additional ADB grant is required.
Checks use an in-process timer without a wake lock or new shell process.
Sleep, busy audio services and Android scheduling can delay a check. The
watchdog can detect a mode change. It cannot detect silence, a stale
HDMI carrier, or lip sync if the reported mode already says Bypass.

Diagnostics are held in memory for the current service lifetime. There are
no per-check file writes or module log messages. Use the following commands
to inspect the saved preferences and runtime counters.

```sh
adb shell settings get global onn_audio_watchdog_enabled
adb shell settings get global onn_audio_watchdog_seconds
adb shell dumpsys activity service io.mihir.onn.formatpicker/.Watchdog
```

On a fresh install missing settings mean off and 10 seconds. A stopped
service produces no matching service in the dump.

## Install or revert

Use the attached Magisk ZIP from [the v1.0.6 release](https://github.com/mihir-io/Onn4K-AudioBypass/releases/tag/v1.0.6).
GitHub's generated source archives lack the compiled APKs and DEX file.

Audio Bypass works independently. If you also want [TrueHD/DTS-HD
v2.6.0](https://github.com/mihir-io/Onn4K-TrueHD-DTS-HD-MA-enabler/releases/tag/v2.6.0),
install it first and reboot with HDMI connected. Before updating that
underlying module later, disable Audio Bypass and reboot so the
TrueHD/DTS-HD installer can verify the underlying HAL. Re-enable Audio Bypass only with a supported
version and reboot again.

1. In **Magisk → Modules → Install from storage**, choose
   `onn-stock-passthrough-v1.0.6.zip`. Reboot with HDMI connected. No Zygisk or separate app installation
   is required. The ZIP includes the picker under `/product/app`.
2. Check the package path and grant the picker settings access for the
   primary user once. On this firmware the expected path is
   `/product/app/OnnFormatPicker/OnnFormatPicker.apk`.

   ```sh
   adb shell pm path io.mihir.onn.formatpicker
   adb shell pm grant --user 0 io.mihir.onn.formatpicker android.permission.WRITE_SECURE_SETTINGS
   ```

3. Open the Amlogic Sound page and choose **Advanced sound settings →
   Select formats → Passthrough**. The following command opens the Sound page directly.

   ```sh
   adb shell am start -a android.settings.SOUND_SETTINGS -p com.droidlogic.tv.settings
   ```

`WRITE_SECURE_SETTINGS` grants broad access to system settings. Review the
source and trust the signing key before granting it. The picker checks the
grant before saving. It declares normal audio configuration access, has
no root access, network permission or launcher icon,
and ignores incoming extras. The activity requires its caller to hold
`WRITE_SECURE_SETTINGS`. It saves the Amlogic mode, Android surround policy and the separate
Passthrough preference. It reads the saved codec list and never rewrites it.
The module does not grant this permission at boot.

The release ZIP SHA-256 and APK certificate fingerprint are in the
[verification results](docs/testing-v1.0.6.md#release-checks).

### Revert

To release Bypass while keeping the module installed, choose **Automatic**
in the picker. To remove the module, turn the watchdog off, select
Automatic and revoke the grant while the picker is still installed.
Disable or remove Audio Bypass in Magisk and reboot. This restores the
underlying sound menu and HAL. Android can retain previous audio settings.
Uninstall clears the three module preferences. If you want the earlier
menu-only behavior, the [previous public release](https://github.com/mihir-io/Onn4K-AudioBypass/releases/tag/v1.0.1)
is available after removal.

```sh
adb shell pm revoke --user 0 io.mihir.onn.formatpicker android.permission.WRITE_SECURE_SETTINGS
```

## What each selection does

| Selection | Amlogic saved mode | Android surround policy | Observed audio HAL |
| --- | --- | --- | --- |
| Automatic | 1 | 0 (Auto) | AUTO |
| None | 0 | 1 (Never) | PCM |
| Passthrough | 3 | 0 (Auto) | BYPASS |
| Always | 4 | 2 (Always) | AUTO with the firmware's full format list |
| Manual | 2 | 3 (Manual) | AUTO with the saved format list |

## Keeping Passthrough selected

The Android policy uses `encoded_surround_output`, while Amlogic saves
`db_id_droidlogic_audio_digital_mode`. The numeric values differ. This
build records explicit Passthrough selection separately in
`Settings.Global.onn_audio_bypass_preference` (1 for Passthrough, 0 to
follow the stock behavior). It imports the previous selection once on
upgrade. The Amlogic menu reflects this explicit choice even if firmware
rewrites the vendor setting. The menu shows the preference. Use the receiver’s
signal information to verify the current HDMI format.

A paired command from the picker updates the volatile
`vendor.media.audiohal.onn_bypass` value in the audio HAL. This uses the
firmware's own audio parameter and property interfaces. The property
survives an audio service restart and disappears at reboot. The picker
does not write a file per stream. The parameter is an internal convention,
not a security boundary against other software with audio control access.

| Point | What happens |
| --- | --- |
| Boot | A bounded startup script verifies the active HAL, creates or reuses a verified derived image, bind-mounts it, checks the new audio service and exits. |
| First route after boot | Let the firmware set up its default output first. Then apply the saved choice through a real mode transition so the HDMI source follows PCM. |
| Later audio service creation | The constructor uses the volatile value to restore the selected default. |
| HDMI mode request | At the mode setter, the lock keeps known PCM, DD and Auto transport requests in Bypass. Invalid values are left alone. Unlocked behavior is stock. |
| Manual format request | Continue parsing the original list. Change only the transport value that would otherwise unconditionally return to Auto. |
| Streaming | No new hook on stream open, the audio write path or individual frames. No timer in the HAL. The optional watcher runs only when explicitly enabled. |

The Magisk boot script can restart audio once in addition to the
TrueHD module's own startup. It waits up to 120 seconds for Android boot
and up to 90 more for the optional v2.6.0 layer. A missing sink, late
TrueHD startup, unknown library or different TrueHD version can leave
the hook inactive. Check `adb logcat -d -s onn-audio-bypass:I` before
assuming that a radio button proves activation. Booting with a connected
HDMI sink is recommended. Startup emits a brief logcat status. There is
no module-created log file.

The source library is verified by SHA-256 before generating changes.
All replacements are on a systemless copy. The builder retains the
original segment addresses and appends a read/execute segment to store
the small Thumb routines. The generated shell file contains changes
only. The stock and v2.6.0 input libraries are kept out of the ZIP.

## Verification

The [full test report](docs/testing-v1.0.6.md) includes the measured intervals, CPU samples, receiver checks, restart workaround and limits of coverage.

### v1.0.6 watchdog tests

On the SNA connected directly to the LG C5, with TrueHD/DTS-HD v2.6.0
active, verified default Off and no service after boot. Enabled the
watchdog at 2 seconds and deliberately released the HAL lock into Auto
while leaving Passthrough selected. A check detected the mismatch and
restored both the live lock and the PCM output. The service reported one
correction and zero failures. Switching the interval to 5 seconds reset
the schedule without a second service. Choosing Automatic stopped it.
The menu showed Standby. Selecting Passthrough started the service again
at the saved interval.

A second reboot with Passthrough and the watchdog enabled restored one
service at the saved 5-second setting. After a forced Auto override, the
HDMI transmitter returned from DD+ to stereo PCM in about 3.4 seconds.
The service recorded one correction and no failures on this run. Verified
that the 30- and 60-second settings changed the service schedule, without
waiting for a forced fault at those intervals. The switch was then turned
off with the default 10-second interval saved. Verified no service was
running, Bypass remained active, and NHK had live PCM output. The stock
configuration, HAL changes and SetParam helper match v1.0.5 byte for byte.

### v1.0.6 extended playback checks

* Tested the stock HAL on the SNA with the TrueHD module disabled for
  one boot. Passthrough held through Auto and Manual requests. The
  picker could still switch to Automatic and back. The watchdog stayed
  off through the standalone and combined boots.
* With TrueHD/DTS-HD v2.6.0 active, NHK returned with clear picture and
  sound after an LG C5 power cycle, a physical HDMI reconnect and a
  short Android sleep and wake. Only the physical cable test produced
  an observed HDMI disconnect.
* The 30-second and 60-second checks ran at measured intervals of
  30.021-30.026 s and 60.033-60.045 s. Both runs recorded zero
  corrections and zero failures. These measurements cover active use.
* With the Onn connected directly to a Yamaha RX-V571, Plex with Next
  Player off delivered DTS-HD MA 5.1 in Bypass. The receiver confirmed
  clear audio with the watchdog off and on. The two-second run showed
  27 checks and no corrections or failures. An unsolicited Auto request
  left DTS-HD active in both runs.
* **Recovery after a forced audio service restart** varied in Plex.
  TrueHD on the C5 resumed by itself after about 15 seconds. On the
  direct Yamaha connection, Plex released the DTS-HD track and kept
  playing without audio. Pause and play failed to restore it. Back
  out to the title and choose **Resume** to reopen the track. This
  restored clear DTS-HD MA. The HAL stayed in Bypass in both cases.
  The watchdog cannot restore a track that the player has dropped.

### v1.0.5 checks on the SNA

* The offline tests execute the patched Thumb paths against the two
  recognized images with mocked Android library calls. Both passed 322
  cases, including setup, paired menu actions, missing or invalid markers,
  known and invalid modes, and preservation of the Manual-list flag.
* Hardware testing used the LG C5 connected directly with the Yamaha
  downstream. The TrueHD/DTS-HD v2.6.0 module was present for these tests.
  The v1.0.5 run covered the stock HAL in emulation. The v1.0.6 run above also tested it on hardware.
* An early boot experiment had a silent stereo path. Setting Bypass
  before the first native route could leave HDMI on the previous DD+
  source. A real Auto-to-Bypass transition restored the PCM source. After
  changing startup order, a full reboot restored Passthrough, switched
  the transmitter to two-channel PCM, and the listener confirmed clear
  NHK audio. A separate warm audio-service restart with the locked
  HAL also re-established PCM when the PCM source was already selected.
* Exercised all five choices. Selecting Automatic unlocked and restored
  Auto. Manual, Always and None also released the lock. Selecting
  Passthrough locked it again. Simulated a vendor preference rewrite
  and Android policy changes with Manual, Auto, Manual. The HAL stayed
  in Bypass. The saved format list remained `5,6,14`.
* Plex with Next Player off decoded The Odyssey's DTS-HD MA track to
  six-channel 48 kHz PCM. An unsolicited Auto request left HDMI in
  multichannel PCM. Reapplying the Manual list caused a momentary
  two-channel notification followed by six channels 6 ms later. An
  audible interruption was not established. The firmware still handles
  capability changes and can renegotiate audio.
* Evangelion 1.0 used TrueHD 6.1. Plex buffered briefly. Repeating the
  Auto request during active playback kept the TrueHD carrier and did
  not produce a new HDMI notification. Both Plex checks used device
  logs. Only the NHK listening result was confirmed for this build.
* Rebooted with Automatic selected and confirmed the preference was off,
  the live HAL was Auto and NHK used DD+. Restored Passthrough from the
  menu and restored the original Android Manual codec list via ADB.
* Verified the companion source hash, active overlay hash, live mode,
  startup logs, Zygisk off and no running watcher. No physical cable
  swaps, receiver power-cycle tests or exhaustive codec retest in this pass.

### Previous menu experiments

* The abandoned v1.0.3 resource-array experiment exposed the stock Manual
  handler. It saved the mode and then crashed in the settings fragment
  while trying to show two uninitialized preference categories. Do not
  install that prototype. v1.0.4 and later avoid the faulty click handler.
* A standalone trial using the vendor manager failed. Android checked an
  additional settings permission and the unprivileged process had no
  access to the vendor audio service. This build uses the public Android
  audio API and the firmware's normal settings observer. No SELinux
  policy changes or extra special access were required.

## Playback verified over HDMI

These earlier standalone tests used a Yamaha RX-V571 and the stock Onn audio libraries.

| Source | HDMI output |
| --- | --- |
| Dolby Digital 5.1 (AC-3) | Dolby Digital |
| Dolby Digital Plus 5.1 (E-AC-3) | Dolby Digital Plus |
| Core DTS 5.1 | DTS |
| AAC stereo | Stereo PCM |
| Opus 5.1 | 5.1 PCM |
| FLAC 7.1 | 7.1 PCM |

The AC-3 and E-AC-3 checks verified the input and output codec. A byte-for-byte HDMI payload comparison remains unverified. Plex used the DTS core on the DTS-HD MA sample during the standalone test. For the separately tested TrueHD and DTS-HD MA bitstreaming configuration, see the [TrueHD/DTS-HD MA enabler](https://github.com/mihir-io/Onn4K-TrueHD-DTS-HD-MA-enabler).

## Optional ADB inspection

```sh
adb shell settings get global onn_audio_bypass_preference
adb shell settings get global db_id_droidlogic_audio_digital_mode
adb shell settings get global encoded_surround_output
adb shell dumpsys media.audio_flinger | grep digital_audio_mode
adb shell su -M -c 'getprop vendor.media.audiohal.onn_bypass'
```

The selected and live preferences use 1 for locked and 0 for unlocked.
Reading the internal property requires root on this firmware. The
standalone ADB helper remains available for diagnostics. An ordinary
`hdmi_format=5` request cannot unlock an active Passthrough preference.
Use the menu to switch modes. Check the HDMI carrier and audible sound as
well as the mode. The first prototype proved that a Bypass reading alone
can coexist with a stale output source.

## Building the Magisk ZIP

The v1.0.6 build uses Python 3.9+, a JDK, a D8 or R8 JAR, and Android SDK
Build Tools 34.0.0 with the API 34 platform. The overlay uses the stock app's translated labels. The
builder and installer verify the settings APK SHA-256 for this firmware.
Copy the two input APKs from the supported device into a private directory.

```sh
adb pull /system/framework/framework-res.apk /path/to/framework-res.apk
adb pull /system_ext/priv-app/DroidTvSettingsTwoPanel/DroidTvSettingsTwoPanel.apk /path/to/settings.apk
```

Use a dedicated test signing keystore outside the repository. The keystore
must contain a single signing entry with matching key and store passwords.
Set `ONN_MENU_STOREPASS` in the build environment without putting the secret
in source control. Keep this key for future local upgrades. For a new key,
run the following once and answer the password prompts.

```sh
keytool -genkeypair -keystore /path/to/menu.p12 -storetype PKCS12 \
  -alias onnmenu -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Onn Menu Local Test"
```

```sh
python build.py --d8-jar /path/to/r8.jar \
  --build-tools /path/to/android-sdk/build-tools/34.0.0 \
  --android-jar /path/to/android-sdk/platforms/android-34/android.jar \
  --framework-res /path/to/framework-res.apk --settings-apk /path/to/settings.apk \
  --keystore /path/to/menu.p12
```

Use `--java-bin` for the JDK's bin directory if needed. The builder compiles
the overlay and picker, aligns and signs both APKs, verifies their
signatures, and packages them with the existing vendor configuration and
HAL changes in `build/onn-stock-passthrough-v1.0.6.zip`. Keep vendor input APKs
and signing files out of the checkout.

### Rebuilding and testing the HAL delta

The ordinary ZIP build packages `module/mode_delta.sh`. To regenerate it,
place the verified original SNA and v2.6.0 HAL files in a private input
folder as `stock.so` and `truehd.so`. Use the unmodified input copies,
not the visible vendor path while this hook is loaded. The patch builder
checks both hashes. Use Python 3 with Capstone 5, keystone-engine 0.9.2
and Unicorn 2.1. The Python tooling runs only on the development PC.

```sh
python src/hal/build_mode.py /path/to/private-inputs
python src/hal/test_mode.py /path/to/private-inputs
```

`mode.S` is assembled by Keystone. The three SNA sites at 0x7992c,
0x7a950 and 0x7a97c cover initialization, the HDMI mode request and
the Manual transport assignment. The request hook uses the existing
parsed parameter object. The requested integer lives at the entry
stack pointer plus 28 bytes, or plus 60 after the hook saves registers
and allocates a local. The tests verify these calling conventions and
the original Manual control flow. Other firmware requires independent
inspection and validation.
