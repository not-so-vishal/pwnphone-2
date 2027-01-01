#!/bin/bash
# Shared helpers for Pwn Phone 2 Kali scripts (/opt/pwnphone2/scripts/lib/common.sh)

PWN2_CAP_DIR="/opt/pwnphone2/captures"
mkdir -p "$PWN2_CAP_DIR/wireless" "$PWN2_CAP_DIR/handshakes" "$PWN2_CAP_DIR/net" "$PWN2_CAP_DIR/can" 2>/dev/null

# Execute a shell command inside the Android root namespace from Kali chroot.
android_sh() {
  local cmd="export PATH=/system/bin:/system/xbin:/sbin:/vendor/bin; unset LD_PRELOAD; $1"
  if [ -x /usr/bin/nsenter ] && [ -e /proc/1/ns/mnt ]; then
    nsenter -t 1 -m -- /system/bin/sh -c "$cmd" </dev/null
  elif [ -d /proc/1/root/system/bin ]; then
    chroot /proc/1/root /system/bin/sh -c "$cmd" </dev/null
  else
    echo "[!] Cannot reach Android namespace (missing nsenter /proc/1)." >&2
    return 127
  fi
}

has_ext_wifi() {
  for iface in /sys/class/net/wlan*; do
    [ -e "$iface" ] || continue
    local name="${iface##*/}"
    [ "$name" = "wlan0" ] && continue
    local drv
    drv=$(readlink -f "$iface/device/driver" 2>/dev/null)
    case "${drv##*/}" in
      icnss|icnss2|cnss2|wlan) ;;
      *) echo "$name"; return 0 ;;
    esac
  done
  return 1
}

pwn2_banner() {
  clear 2>/dev/null || true
  echo "=========================================="
  echo "  PWN PHONE 2  //  $1"
  echo "=========================================="
}

# Wait interactively until user types q/quit/exit/stop + Enter, or Ctrl+C / SIGHUP / SIGTERM.
# Args: <logfile_to_tail> <cleanup_fn>
pwn2_tail_until_quit() {
  local logf="$1"
  local cleanup_fn="$2"
  local tail_pid=""
  if [ -n "$logf" ]; then
    touch "$logf"
    tail -f "$logf" &
    tail_pid=$!
  fi
  echo
  echo "[!] Type q + Enter (or Ctrl+C / STOP button) to stop and restore radio state."
  local quit=0
  while IFS= read -r line; do
    case "$line" in
      q|Q|quit|exit|stop) quit=1; break ;;
    esac
  done
  if [ "$quit" -eq 0 ] && [ ! -t 0 ] && [ -n "$tail_pid" ]; then
    wait "$TAIL_PID" 2>/dev/null || wait "$tail_pid" 2>/dev/null || true
  fi
  [ -n "$tail_pid" ] && kill "$tail_pid" 2>/dev/null || true
  "$cleanup_fn"
}

pwn2_pause() {
  echo
  read -r -p "Press Enter to finish..." _ 2>/dev/null || true
}
