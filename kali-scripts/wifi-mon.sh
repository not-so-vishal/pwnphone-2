#!/bin/bash
# Pwn Phone 2 Wi-Fi Monitor Mode & Diagnostics Controller (wlan0 / external USB)

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

pwn2_banner "Wi-Fi Monitor Controller"
EXT_IF=$(has_ext_wifi || true)
TARGET_IF="${EXT_IF:-wlan0}"

echo "Interface: $TARGET_IF"
iw dev "$TARGET_IF" info 2>&1 || true
echo "con_mode : $(cat /sys/module/wlan/parameters/con_mode 2>/dev/null || echo n/a)"
echo
echo "  1. Enable Monitor Mode ($TARGET_IF)"
echo "  2. Disable Monitor Mode (Restore Android Wi-Fi)"
echo "  3. Set Channel"
echo "  4. Interface Frame Test (aireplay-ng --test)"
read -r -p "Choice [1-4]: " ch

case "$ch" in
  1)
    airmon-ng start "$TARGET_IF"
    iw dev "$TARGET_IF" info 2>&1 || true
    ;;
  2)
    airmon-ng stop "$TARGET_IF"
    ;;
  3)
    read -r -p "Channel (1-14 / 36-165): " chan
    [ -n "$chan" ] && iw dev "$TARGET_IF" set channel "$chan" && iw dev "$TARGET_IF" info
    ;;
  4)
    if [ "$(cat /sys/class/net/"$TARGET_IF"/type 2>/dev/null)" != "803" ]; then
      trap 'airmon-ng stop "$TARGET_IF" >/dev/null 2>&1 || true' EXIT INT TERM HUP
      airmon-ng start "$TARGET_IF" || exit 1
    fi
    read -r -p "Channel [1]: " chan
    iw dev "$TARGET_IF" set channel "${chan:-1}"
    aireplay-ng --test "$TARGET_IF"
    ;;
  *)
    echo "Cancelled."
    ;;
esac
pwn2_pause
