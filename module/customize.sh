[ "${BOOTMODE:-false}" = true ] && [ "$(id -u)" = 0 ] ||
    abort "! Install from a running rooted Android system with Magisk."

fingerprint=onn/jarvis/SNA:14/URO4.260304.092/16202347:user/release-keys
[ "$(getprop ro.build.fingerprint)" = "$fingerprint" ] &&
    [ "$(getprop ro.vendor.build.fingerprint)" = "$fingerprint" ] ||
    abort "! Requires the tested onn. 4K Pro (SNA) Android and vendor builds."

target=/vendor/etc/aml_audio_config.json
overlay=$MODPATH/system/vendor/etc/aml_audio_config.json
stock_sha=e4f5bc692c98ff80178a91487673d136e5528c7a1245311f40a84c5289a719ca
[ -s "$overlay" ] || abort "! Missing vendor audio configuration overlay."
[ -s "$MODPATH/setparam.dex" ] || abort "! Missing the standalone ADB helper."
if [ "$(sha256sum "$target" | cut -d ' ' -f 1)" != "$stock_sha" ] &&
        ! cmp -s "$target" "$overlay"; then
    abort "! An unrecognized vendor audio configuration is active."
fi

set_perm "$overlay" 0 0 0644 u:object_r:vendor_configs_file:s0 ||
    abort "! Could not label the vendor audio configuration."
set_perm "$MODPATH/setparam.dex" 0 0 0644 ||
    abort "! Could not set permissions on the standalone ADB helper."
ui_print "- Reboot to expose the stock Passthrough option."
