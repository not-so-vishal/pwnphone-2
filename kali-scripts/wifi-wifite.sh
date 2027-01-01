#!/bin/bash
# Pwn Phone 2 Wifite launcher (delegates to raphael auto-restoring wifite wrapper)

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

pwn2_banner "Wifite Auto-Audit"
EXT_IF=$(has_ext_wifi || true)
cd "$PWN2_CAP_DIR/handshakes" || exit 1

if [ -n "$EXT_IF" ]; then
  echo "[i] Using external adapter: $EXT_IF"
  wifite -i "$EXT_IF"
else
  echo "[i] Using internal wlan0 (auto-restoring Android Wi-Fi on exit)"
  wifite -i wlan0
fi
pwn2_pause
