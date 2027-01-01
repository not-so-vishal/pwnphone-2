#!/bin/bash
# Pwn Phone 2 Internal Bluetooth (WCN3990 / hci0) Diagnostics & Tools

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

pwn2_banner "Bluetooth Suite (WCN3990)"
bt-status 2>&1 || true
echo
echo "  1. Start Internal BT (bt-on)"
echo "  2. Stop Internal BT & Restore Android BT (bt-off)"
echo "  3. Scan Classic + BLE (bt-scan 8)"
echo "  4. Toggle Lazy Auto-Start (bt-auto)"
echo "  5. L2CAP Link Ping (l2ping)"
echo "  6. Bluelog Passive Survey"
echo "  7. Interactive bluetoothctl"
read -r -p "Choice [1-7]: " ch

case "$ch" in
  1) bt-on ;;
  2) bt-off ;;
  3) bt-scan 8 ;;
  4) bt-auto ;;
  5)
    read -r -p "Target BD_ADDR (XX:XX:XX:XX:XX:XX): " mac
    [ -n "$mac" ] && l2ping -c 5 "$mac"
    ;;
  6)
    cd "$PWN2_CAP_DIR" || exit 1
    bluelog -i hci0 -o "$PWN2_CAP_DIR/bluelog-$(date +%s).log"
    ;;
  7) bluetoothctl ;;
  *) echo "Cancelled." ;;
esac
pwn2_pause
