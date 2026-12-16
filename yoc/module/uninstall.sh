#!/system/bin/sh
# Delete only our picker preference. Leave the user's own Android settings alone.
settings delete global onn_audio_bypass_preference >/dev/null 2>&1
settings delete global onn_audio_watchdog_enabled >/dev/null 2>&1
settings delete global onn_audio_watchdog_seconds >/dev/null 2>&1
