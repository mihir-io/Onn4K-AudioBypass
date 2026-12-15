# Audio Bypass v1.0.6 test report

Tested on 15 December 2026 with the 2024 onn. 4K Pro SNA running Android 14 URO4.260304.092, build 16202347. Zygisk was off. Tests used stock audio and, separately, [TrueHD/DTS-HD v2.6.0](https://github.com/mihir-io/Onn4K-TrueHD-DTS-HD-MA-enabler/releases/tag/v2.6.0). Plex used HDMI passthrough and Next Player off. Most tests used the LG C5 directly with the Yamaha RX-V571 downstream. The direct Yamaha tests used the receiver's HDMI input and the LG as its display.

We checked the saved settings, live HAL mode, AudioFlinger track, HDMI transmitter events and, where indicated, listener feedback and the receiver's **Option → Signal Info → Format**. A menu selection or a Plex passthrough label alone cannot confirm the HDMI format. Times below are local to the device. The watchdog was off except during its own tests.

## Release checks

* The Magisk ZIP SHA-256 is `bfc4e16b41310b8512585982d55371143971362bbb44cf1c8316663830ada4a4`. Both APK signatures verified with the same certificate, SHA-256 `08991e45c09d4d6911cc8fae7ecaafd65c0c695d58df4111e04c3eb6207caed1`.
* Rebuilt the staged code in isolation with a temporary verification key. All ten ZIP entries matched after comparing the signed APKs by their internal manifests, resources and code, excluding signatures. The release asset retains the original signatures tested on the Onn.
* Regenerated the HAL delta from the two verified input libraries. It matched the packaged script. The Thumb emulation tests passed 322 cases per input, including initialization, mode transitions, missing and invalid markers and preservation of the Manual list flag. Android library calls are mocked in this test.
* Compared the tested ZIP and the downloaded TrueHD/DTS-HD v2.6.0 release against the SNA installation. All 27 installed and live path checks matched. These include the expected hashes for the generated policy, decoder and HAL images. Verified the running audio service mapped the derived HAL and decoder. Installer-only files and the YOC-only helper are excluded from the SNA runtime comparison.

## Changes tested during development

The v1.0.1 results give the previous public baseline. Versions v1.0.2 through v1.0.5 were development milestones. Each row describes only the indicated build.

| Build | Checks and observations |
| --- | --- |
| v1.0.1 | The earlier standalone Yamaha test passed AC-3, E-AC-3, core DTS, stereo AAC to PCM, 5.1 Opus to PCM and 7.1 FLAC to PCM. Standalone Plex used the DTS core for the DTS-HD MA sample. Codec readouts do not establish byte-for-byte payload identity. |
| v1.0.2 | A timer reapplied Bypass when the vendor setting still requested Passthrough. The [TrueHD/DTS-HD test matrix](https://github.com/mihir-io/Onn4K-TrueHD-DTS-HD-MA-enabler/blob/v2.6.0/docs/sna-2.6.0.md) used this earlier module to test enabled and disabled formats. |
| v1.0.3 | The stock Manual handler saved the selection and then crashed on missing preference categories. This experiment was discarded. |
| v1.0.4 | Tested all five menu choices, the codec summary, TrueHD switch changes, reopening Sound to show all six switches with the companion module, and persistence of the permission after an upgrade and reboot. A live stream stalled during repeated menu transitions and was restarted. |
| v1.0.5 | Tested the same HAL hook used in v1.0.6. All four alternate modes released the lock. Rebooted separately with Passthrough and Automatic. A simulated vendor rewrite and Manual → Auto → Manual policy changes preserved explicit Passthrough. Initial boot silence was resolved by letting the firmware establish the route first. |
| v1.0.5 playback | On the direct C5, Plex sent six-channel PCM for DTS-HD MA and TrueHD 6.1 for a supported TrueHD track. Ordinary Auto requests preserved both outputs. Replaying the Manual list briefly signaled stereo before six channels returned 6 ms later. These were transmitter checks. |

## v1.0.6 menu and watchdog

| Test | Result |
| --- | --- |
| Default and explicit Off | No polling service after reboot. The selected interval could be changed while off. |
| Two-second recovery | Kept the menu set to Passthrough but deliberately cleared the live lock and switched to Auto. The watchdog restored Bypass and PCM. One correction and zero failures. |
| Change to five seconds | The existing service rescheduled checks without starting a second instance. Automatic stopped the service and showed Standby. Reselecting Passthrough started it again. |
| Reboot with watchdog enabled | One service returned at the saved five-second setting. A second deliberate override recovered from DD+ to PCM in about 3.4 seconds. One correction and zero failures. |
| Disable and restore | Restored the ten-second default and disabled polling. Bypass stayed active with NHK playing. The 30- and 60-second runs measured timing under playback, without forcing faults. |

An ordinary Auto request and deliberate removal of the live lock test different things. The HAL handles an ordinary request synchronously. The optional watchdog intervenes if the reported mode has already drifted away from the selection.

### Independent boot and HDMI

| Check | Evidence |
| --- | --- |
| Explicit Off and reboot | Watchdog enabled setting 0, saved interval 10 seconds. No running service after both the standalone and combined boots. |
| TrueHD module disabled for one boot | Loaded stock-based hook with SHA-256 prefix 6ce9432f, stock libamladecs ef4e85b3, no companion policy or packetizer bind. Bypass held through hdmi_format=5 and a manual list with hdmi_format=7. |
| Stock-based menu | Automatic released Bypass and HDMI changed to DD+. Reselecting Passthrough restored PCM. The stock Sound screen showed four codec rows. |
| TrueHD v2.6.0 restored | Bypass layer 6ecdbfac, original TrueHD module source 175f0d7c, distinct images. LG advertised eight-channel PCM, AC-3, DD+ and MAT, no DTS. |
| TV off / on | Onn stayed awake, no observed hot-plug drop. NHK on the same audio track. |
| Physical HDMI unplug / replug | Kernel HPD low 17:27:54.276 and high 17:28:15.500 local time. The LG connection returned, 2160p60, identical audio capability hash 36134327. Fresh stereo PCM notification at 17:28:16.310. A new NHK audio track was active on recheck. |
| Audio service restart during playback | Plex with Evangelion 1.0, English TrueHD 6.1. Restarted audioserver with an active TrueHD track. New server and HAL PIDs, Bypass retained, player buffered. New HDMI type 12 carrier at 17:30:27.301, about 15 seconds after restart. Listener confirmed clear sound resumed without input. NHK then switched to stereo PCM on the correct source. |

### Timer and CPU

The measured check times come from the service's lastCheckMs field
(Android elapsed realtime). CPU use comes from differences in user and
system ticks in /proc/PID/stat at 100 ticks per second, divided by
elapsed time. Values cover the whole picker process, including any
diagnostic calls. The audio HAL, player and Android audio server are
separate processes. These figures apply to the measured intervals.

* Standalone with 30 s selected. Five successive checks at 162899,
  192924, 222945, 252967 and 282993 ms gave intervals of 30.025, 30.021,
  30.022 and 30.026 seconds. No corrections or failures. One CPU tick
  over the 122.22-second sampling window (about 0.008% of one core).
* With TrueHD active and 60 s selected, ten checks over 605.88 seconds.
  The nine intervals ranged from 60.033 to 60.045 seconds and averaged
  60.038 seconds. NHK track 61 advanced by 605.8 seconds of 48 kHz
  frames. No corrections, failures, audio process restarts or loss of
  Bypass at the sampled points. Picker CPU accumulated 7 ticks (0.07 s,
  about 0.012% of one core). These samples check playback progress.
  They cannot establish uninterrupted sound at the receiver.
* Restored the disabled watchdog and the default 10 s interval.

### Onn sleep

ADB input keyevent KEYCODE_SLEEP and KEYCODE_WAKEUP worked over Wi-Fi.
PowerManager reported Asleep, sleep_button, and then Awake after about
20 s (sleep time 1143041 ms and wake time 1162898 ms). The LG link
was present at both snapshots. NHK created a fresh active 48 kHz stereo
PCM track. HDMI source SPDIF and PCM notification confirmed. Bypass
active, saved Manual 5,6,14, no watchdog. The listener confirmed clear picture and sound after wake. Extended idle and deep suspend remain untested.

### Direct Yamaha RX-V571

Moved the powered Onn from the LG C5 input to a Yamaha input with
the receiver's HDMI output connected to the LG. The Onn changed to
1080p60 and the HDMI audio capabilities gained DTS and eight-channel
DTS-HD. The display identification still included LG. Enabled DTS and
DTS-HD for this test (Android Manual `5,6,7,8,14`). The vendor database
changed to 2, but the explicit Passthrough selection and live hook
stayed at 1 and the HAL reported BYPASS.

Plex played The Odyssey with English DTS-HD MA 5.1. Plex reported Direct Play and
HDMI passthrough. AudioFlinger showed format `0C000000`, six channels
and 48 kHz. The HDMI audio callback logged `type:267 rate:7` on this
firmware. The receiver's Signal Info confirmed the actual decoder.

| Check | Result |
| --- | --- |
| Watchdog off | No service. Track 81 active, HDMI source SPDIF-B. Listener confirmed DTS-HD MA and clear audio. |
| Watchdog on, two seconds | Kept the same playing track. Sent an ordinary Auto request (`hdmi_format=5`) at 17:53:38. Immediate readback was Bypass. 27 checks observed, zero corrections and zero failures. No new HDMI notification during the request. Listener confirmed DTS-HD MA with clear audio throughout. |
| Watchdog turned off again | Restored the saved 10-second interval. Verified there was no running service and the hook stayed active. |
| Restarted audioserver during DTS-HD MA | The HAL remained in Bypass. Plex released its audio track and continued playing without opening a new one. Pause and play did not restore audio. |
| Back to details, then Resume | Track 57 opened, HDMI returned to SPDIF-B and type 267. Listener confirmed clear DTS-HD MA. Another ordinary Auto request at 17:56:38 left the same track and HDMI carrier active with no watchdog. |

#### Recovery after the forced restart

At 17:54:36 the test restarted `audioserver`. The server and HAL
both received new process IDs. Plex logged
`AudioTrack write failed: -6`, a recoverable renderer error, then
`audioDisabled` and `audioTrackReleased` at 17:54:38. The DTS-HD
track was marked supported but unselected. Playback returned to READY
with no active Plex audio track. Pause and play at 17:55:34–35 had
no effect on audio. The player still lacked an audio track at 17:55:42.
Reopening the title at 17:56:05 restored the DTS-HD carrier at 17:56:13.

This test deliberately killed the running audio service. Normal playback
and the simulated Auto request did not cause the failure. The watchdog
compares modes and cannot reselect an audio track inside Plex. The
TrueHD run and the DTS-HD run used different HDMI connections and
different media. This comparison cannot isolate the reason they recovered
differently. For a repeat, check Plex track selection alongside the
HDMI and HAL state before changing any settings.

### Back on the C5

Restored Android Manual `5,6,14` (AC-3, DD+ and TrueHD), vendor mode 3
and full-screen NHK World. On the cable move the Onn went to sleep with
`mLastSleepReason=hdmi`. Sent the ADB wake key. During reconnection the
C5 first advertised two PCM channels (17:58:55 to at least 17:59:19).
A further HDMI disconnect and reconnect at 17:59:31–32 brought back
the original eight-channel PCM, AC-3, DD+ and MAT capabilities, no DTS,
and 2160p60. The audio capability hash again started with 36134327.
Allow HDMI negotiation to settle before checking multichannel formats.

Verified Audio Bypass v1.0.6, TrueHD/DTS-HD v2.6.0, explicit Passthrough
and live hook both 1, HAL BYPASS, Zygisk off, watchdog disabled with
10 seconds saved and no matching service. NHK opened a new 48 kHz
stereo PCM track. The listener confirmed clear picture and sound on the C5.

## Appendix · 60-second timer samples

| Uptime (s) | Cumulative picker CPU ticks | Checks | Last check (ms) | NHK frame counter (hex) |
| ---: | ---: | ---: | ---: | ---: |
| 495.33 | 56 | 0 | 0 | 000A7580 |
| 556.01 | 62 | 1 | 535892 | 0036D800 |
| 616.55 | 62 | 2 | 595937 | 00633300 |
| 677.26 | 62 | 3 | 655970 | 008FC280 |
| 737.95 | 62 | 4 | 716008 | 00BC19C0 |
| 798.54 | 63 | 5 | 776048 | 00E87880 |
| 859.08 | 63 | 6 | 836088 | 0114D380 |
| 919.65 | 63 | 7 | 896124 | 01412AC0 |
| 980.16 | 63 | 8 | 956159 | 016D7A80 |
| 1040.70 | 63 | 9 | 1016200 | 0199D580 |
| 1101.21 | 63 | 10 | 1076236 | 01C62900 |

## Limits

The sleep check covered a short Android sleep. Extended deep suspend and receiver power cycling were outside this run. The two audio-service restart tests used different sources and HDMI paths. They establish a recovery workaround but cannot isolate a codec-specific cause. The earlier disabled-format matrix and standalone codec checks were not repeated in full on v1.0.6. No YOC tests were performed for this module.
