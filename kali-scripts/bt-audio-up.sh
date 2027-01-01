#!/bin/bash
# Start PipeWire + WirePlumber in Kali chroot for BlueZ A2DP/HFP audio, or play TTS/audio

export XDG_RUNTIME_DIR=/tmp/pw-runtime
export DBUS_SESSION_BUS_ADDRESS=unix:path=/run/dbus/system_bus_socket
mkdir -p "$XDG_RUNTIME_DIR" && chmod 700 "$XDG_RUNTIME_DIR"

start_audio_daemons() {
  if [ ! -e /sys/class/bluetooth/hci0 ]; then
    command -v bt-on >/dev/null 2>&1 && bt-on >/dev/null 2>&1 || true
  fi
  pgrep -x pipewire >/dev/null 2>&1 || { pipewire >/tmp/pw.log 2>&1 & sleep 1; }
  pgrep -x pipewire-pulse >/dev/null 2>&1 || { pipewire-pulse >/tmp/pwp.log 2>&1 & }
  pgrep -x wireplumber >/dev/null 2>&1 || { wireplumber >/tmp/wp.log 2>&1 & sleep 2; }
}

start_audio_daemons

case "$1" in
  --speak)
    shift
    TEXT="${*:-Hello from Pwn Phone 2}"
    echo "[*] Speaking to default Bluetooth sink: $TEXT"
    espeak --stdout "$TEXT" | pw-play -
    ;;
  --play)
    shift
    FILE="$1"
    [ -f "$FILE" ] || { echo "[!] File not found: $FILE"; exit 1; }
    echo "[*] Playing $FILE..."
    pw-play "$FILE"
    ;;
  --vol)
    shift
    PCT="${1:-70}"
    wpctl set-volume @DEFAULT_AUDIO_SINK@ "${PCT}%"
    wpctl get-volume @DEFAULT_AUDIO_SINK@
    ;;
  --status|"")
    wpctl status 2>&1 | head -n 30
    ;;
esac
