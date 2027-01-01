#!/bin/bash
# Pwn Phone 2 Safe USB Gadget Controller (g2 HID <-> g1 ADB)

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

pwn2_banner "USB Gadget Controller (g2 HID)"
echo "Current /dev/hidg* nodes:"
ls -l /dev/hidg* 2>&1 || echo "  (none — stock USB mode)"
echo
echo "  1. Enable USB HID Gadget (g2 -> /dev/hidg0, /dev/hidg1)"
echo "  2. Restore Stock USB ADB/MTP (g1 reset)"
echo "  3. Send Single Test Keystroke to /dev/hidg0 (requires HID ON)"
read -r -p "Choice [1-3]: " ch

case "$ch" in
  1)
    android_sh "sh /data/data/com.offsec.nethunter/scripts/usbarsenal hid"
    ls -l /dev/hidg* 2>&1 || true
    ;;
  2)
    android_sh "sh /data/data/com.offsec.nethunter/scripts/usbarsenal reset"
    ;;
  3)
    if [ ! -c /dev/hidg0 ]; then
      echo "[!] /dev/hidg0 not active. Enable USB HID first (option 1)."
    else
      echo "Sending 'hello' test via hid-keyboard..."
      printf 'hello\n' | android_sh "hid-keyboard /dev/hidg0"
    fi
    ;;
  *) echo "Cancelled." ;;
esac
pwn2_pause
