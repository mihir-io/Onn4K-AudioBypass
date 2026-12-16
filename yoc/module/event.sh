# One systemless layer over the approved active HAL. No edits to either input.
LIB=/vendor/lib/hw/audio.primary.amlogic.so
AUDIO=android.hardware.audio.service-droidlogic
PROP=vendor.media.audiohal.onn_bypass
CHOICE=onn_audio_bypass_preference
MODE=db_id_droidlogic_audio_digital_mode
IMAGE=$MODDIR/mode-hal.so
. "$MODDIR/mode_delta.sh"

digest() {
    sha256sum "$1" | cut -d ' ' -f 1
}

apply_changes() {
    local at encoded
    while read -r at encoded; do
        printf '%s' "$encoded" | base64 -d |
            dd of="$IMAGE.tmp" bs=1 seek="$at" conv=notrunc 2>/dev/null || return 1
    done
}

prepare_image() {
    case "$(digest "$LIB")" in
        "$TRUEHD_SHA") base=truehd; target=$TRUEHD_LOCK_SHA ;;
        "$STOCK_SHA") base=stock; target=$STOCK_LOCK_SHA ;;
        *) return 1 ;;
    esac
    if [ ! -f "$IMAGE" ] || [ "$(digest "$IMAGE")" != "$target" ]; then
        cat "$LIB" > "$IMAGE.tmp" &&
            mode_delta "$base" &&
            [ "$(digest "$IMAGE.tmp")" = "$target" ] &&
            chmod 0644 "$IMAGE.tmp" &&
            chcon u:object_r:vendor_file:s0 "$IMAGE.tmp" &&
            mv -f "$IMAGE.tmp" "$IMAGE" || return 1
    fi
    [ "$(digest "$IMAGE")" = "$target" ]
}

mapped() {
    local pid inode
    pid=$(pidof "$AUDIO") || return 1
    inode=$(stat -c %i "$1") || return 1
    awk -v i="$inode" -v path="$LIB" '$5 == i && $6 == path { ok=1 } END { exit !ok }' "/proc/$pid/maps"
}

restart_with_check() {
    local old pid count
    old=$(pidof audioserver) || return 1
    # Magisk's original file bind can share propagation with its source.
    # Restrict the second bind to this exact mount before adding the layer.
    if [ "$base" = truehd ]; then
        grep -Fq " $LIB " /proc/self/mountinfo || return 1
        /data/adb/magisk/busybox mount --make-private "$LIB" || return 1
    fi
    mount -o bind "$IMAGE" "$LIB" || return 1
    if setprop ctl.restart audioserver; then
        count=0
        while [ "$count" -lt 14 ]; do
            sleep 1
            count=$((count+1))
            pid=$(pidof audioserver) || continue
            [ "$pid" != "$old" ] && mapped "$IMAGE" &&
                [ "$(service check media.audio_policy)" = 'Service media.audio_policy: found' ] || continue
            sleep 2
            if [ "$(pidof audioserver)" = "$pid" ] && mapped "$IMAGE"; then
                return 0
            fi
            break
        done
    fi
    # Remove this layer only. Never unmount the underlying stock/TrueHD image.
    if [ "$(stat -c %d:%i "$LIB")" = "$(stat -c %d:%i "$IMAGE")" ]; then
        umount "$LIB" && setprop ctl.restart audioserver
    fi
    return 1
}
