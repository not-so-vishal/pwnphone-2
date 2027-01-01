#!/bin/bash
# Pwn Phone 2 Airodump-ng scanner (auto-toggles monitor mode & restores Android Wi-Fi)

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

EXT_IF=$(has_ext_wifi || true)
TARGET_IF="${EXT_IF:-wlan0}"
MON_IF="$TARGET_IF"
DID_MON=0

cleanup() {
  trap - EXIT INT TERM HUP
  if [ "$DID_MON" -eq 1 ]; then
    echo
    echo "[-] Stopping monitor mode on $MON_IF..."
    airmon-ng stop "$MON_IF" >/dev/null 2>&1 || true
  fi
  exit 0
}
trap cleanup EXIT INT TERM HUP

pwn2_banner "Airodump-ng ($TARGET_IF)"
if [ "$(cat /sys/class/net/"$TARGET_IF"/type 2>/dev/null)" != "803" ]; then
  airmon-ng start "$TARGET_IF" || exit 1
  DID_MON=1
  [ -n "$EXT_IF" ] && ip link show "${EXT_IF}mon" >/dev/null 2>&1 && MON_IF="${EXT_IF}mon"
fi

read -r -p "Save capture to $PWN2_CAP_DIR/wireless/? [y/N]: " save_ans
cd "$PWN2_CAP_DIR/wireless" || exit 1
case "$save_ans" in
  y|Y) airodump-ng --manufacturer -w "airodump-$(date +%s)" "$MON_IF" ;;
  *) airodump-ng --manufacturer "$MON_IF" ;;
esac
