[ "${BOOTMODE:-false}" = true ] && [ "$(id -u)" = 0 ] ||
    abort "! Install from a running rooted Android system with Magisk."

fingerprint=onn/onn_4k_gtv/YOC:14/URO4.260304.092/16202347:user/release-keys
[ "$(getprop ro.build.fingerprint)" = "$fingerprint" ] &&
    [ "$(getprop ro.vendor.build.fingerprint)" = "$fingerprint" ] ||
    abort "! Requires the tested onn. 4K Streaming Box (YOC) Android and vendor builds."

[ "$(getprop ro.product.device)" = YOC ] && [ "$(getprop ro.soc.model)" = AMLS905Y4 ] ||
    abort "! This package is for YOC only."
other=/data/adb/modules/onn-truehd-sna
if [ -f "$other/module.prop" ] && [ ! -e "$other/disable" ] && [ ! -e "$other/remove" ]; then
    grep -Fqx 'version=v2.6.1-yoc.3' "$other/module.prop" ||
        abort "! Update the YOC TrueHD module first or disable it and reboot."
fi
settings=/system_ext/priv-app/DroidTvSettingsTwoPanel/DroidTvSettingsTwoPanel.apk
expected=899183e330f23e79fcb6ab4845817c36a030b1c482263ff03d14d74bbeb9029a
[ "$(sha256sum "$settings" | cut -d ' ' -f 1)" = "$expected" ] ||
    abort "! The Amlogic Settings app differs from the tested version."
menu=$MODPATH/system/product/overlay/OnnManualFormats.apk
[ -s "$menu" ] || abort "! Missing the Manual formats overlay."
set_perm "$menu" 0 0 0644 || abort "! Could not apply permissions to the menu."

picker=$MODPATH/system/product/app/OnnFormatPicker/OnnFormatPicker.apk
[ -s "$picker" ] || abort "! Missing the formats picker."
set_perm "$picker" 0 0 0644 || abort "! Could not apply permissions to the picker."

target=/vendor/etc/aml_audio_config.json
overlay=$MODPATH/system/vendor/etc/aml_audio_config.json
stock_sha=47529bddf83e24b79821ce529181a318aeaa6776aeee223bbc7ab1e137dc7ebd
[ -s "$overlay" ] || abort "! Missing vendor audio configuration overlay."
[ -s "$MODPATH/setparam.dex" ] || abort "! Missing the standalone ADB helper."
[ -s "$MODPATH/service.sh" ] || abort "! Missing the one-shot audio startup script."
if [ "$(sha256sum "$target" | cut -d ' ' -f 1)" != "$stock_sha" ] &&
        ! cmp -s "$target" "$overlay"; then
    abort "! An unrecognized vendor audio configuration is active."
fi

set_perm "$overlay" 0 0 0644 u:object_r:vendor_configs_file:s0 ||
    abort "! Could not label the vendor audio configuration."
set_perm "$MODPATH/setparam.dex" 0 0 0644 ||
    abort "! Could not set permissions on the standalone ADB helper."
set_perm "$MODPATH/service.sh" 0 0 0755 ||
    abort "! Could not set permissions on the one-shot audio startup script."
for script in event.sh mode_delta.sh uninstall.sh; do
    [ -s "$MODPATH/$script" ] || abort "! Missing audio hook support file."
done
set_perm "$MODPATH/uninstall.sh" 0 0 0755 || abort "! Cannot set uninstall permissions."
. "$MODPATH/mode_delta.sh"
hal=/vendor/lib/hw/audio.primary.amlogic.so
case "$(sha256sum "$hal" | cut -d ' ' -f 1)" in
    "$STOCK_SHA"|"$TRUEHD_SHA"|"$STOCK_LOCK_SHA"|"$TRUEHD_LOCK_SHA") ;;
    *) abort "! Unverified audio HAL. Requires stock YOC or the supported v2.6.1-yoc.3 HAL." ;;
esac
if [ "$(settings get global db_id_droidlogic_audio_digital_mode)" = 3 ]; then
    touch "$MODPATH/import-bypass" || abort "! Cannot stage current Passthrough preference."
fi
ui_print "- Reboot, then run this once from your computer if not already granted"
ui_print "  adb shell pm grant io.mihir.onn.formatpicker android.permission.WRITE_SECURE_SETTINGS"
