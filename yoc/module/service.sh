#!/system/bin/sh
# Bounded startup only. Mode changes run in the HAL, never on a timer.
MODDIR=${0%/*}
if [ "${1:-}" != global ]; then
    exec su -M -c "sh '$MODDIR/service.sh' global"
fi
. "$MODDIR/event.sh"

enabled() {
    [ -d "$1" ] && [ ! -e "$1/disable" ] && [ ! -e "$1/remove" ]
}

skip() {
    log -t onn-audio-bypass "Hook inactive: $1"
    exit 0
}

build=onn/onn_4k_gtv/YOC:14/URO4.260304.092/16202347:user/release-keys
[ "$(getprop ro.build.fingerprint)" = "$build" ] &&
    [ "$(getprop ro.vendor.build.fingerprint)" = "$build" ] || skip "firmware changed"

for i in $(seq 1 60); do
    [ "$(getprop sys.boot_completed)" = 1 ] && break
    sleep 2
done
[ "$(getprop sys.boot_completed)" = 1 ] || skip "boot timeout"
enabled "$MODDIR" || exit 0

# Import the last pre-upgrade menu choice once. The vendor's own copy can
# be reset to Manual at startup and is not authoritative after migration.
case "$(settings get global "$CHOICE")" in
    null)
        initial=0
        [ ! -e "$MODDIR/import-bypass" ] || initial=1
        settings put global "$CHOICE" "$initial" || skip "preference import"
        ;;
esac

# If the optional v2.6.1-yoc.3 layer is active, let it finish its own checks and
# restart first. Never alter its files or preempt its stock digest check.
other=/data/adb/modules/onn-truehd-sna
if enabled "$other"; then
    grep -Fqx 'version=v2.6.1-yoc.3' "$other/module.prop" || skip "untested TrueHD release"
    for i in $(seq 1 45); do
        enabled "$MODDIR" || exit 0
        if mapped "$other/audio.primary.amlogic.so"; then break; fi
        sleep 2
    done
    mapped "$other/audio.primary.amlogic.so" || skip "TrueHD layer not ready"
    sleep 10
    [ "$(digest "$LIB")" = "$TRUEHD_SHA" ] || skip "unexpected TrueHD image"
fi
enabled "$MODDIR" || exit 0
prepare_image || skip "unrecognized HAL or failed integrity check"
case "$(settings get global "$CHOICE")" in
    1|0) ;;
    *) skip "invalid menu preference" ;;
esac
# First let the stock route acquire its HDMI source. Constructing a new
# device already in Bypass over an old DD+ path can strand PCM on SPDIF-B.
# The explicit transition below invokes the normal source switch instead.
setprop "$PROP" 0 || skip "could not initialize live preference"
enabled "$MODDIR" || exit 0
restart_with_check || skip "audio startup failed"
sleep 6
enabled "$MODDIR" || exit 0
# Re-read after framework startup to honor any selection made during boot.
selected=$(settings get global "$CHOICE")
if [ "$selected" = 1 ]; then
    CLASSPATH="$MODDIR/setparam.dex" app_process / SetParam "onn_menu_bypass=1;hdmi_format=6" >/dev/null ||
        skip "could not apply initial Passthrough setting"
    if [ "$(settings get global "$CHOICE")" = 1 ]; then
        [ "$(settings get global "$MODE")" = 3 ] || settings put global "$MODE" 3
    else
        # The user changed modes while the one-shot helper was starting.
        CLASSPATH="$MODDIR/setparam.dex" app_process / SetParam "onn_menu_bypass=0;hdmi_format=5" >/dev/null
    fi
fi
if [ "$(settings get global encoded_surround_output)" = 3 ]; then
    formats=$(settings get global encoded_surround_output_enabled_formats)
    [ "$formats" != null ] || formats=
    CLASSPATH="$MODDIR/setparam.dex" app_process / SetParam --manual "$formats" ||
        log -t onn-audio-bypass "Manual HDMI refresh unavailable"
fi
log -t onn-audio-bypass "Loaded $base HDMI mode hook"
# No idle service when disabled. Only restore an explicitly armed watchdog
# after the audio route and user preference have both been initialized.
if enabled "$MODDIR" && [ "$(settings get global "$CHOICE")" = 1 ] &&
        [ "$(settings get global onn_audio_watchdog_enabled)" = 1 ]; then
    am start-foreground-service --user 0 -n io.mihir.onn.formatpicker/.Watchdog >/dev/null ||
        log -t onn-audio-bypass "Optional watchdog did not start"
fi
