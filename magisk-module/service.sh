#!/system/bin/sh
# Boot setup for Pwn Phone 2 (deploys Kali scripts into /data/local/nhsystem/kali-arm64)
MODDIR=${0%/*}
LOG=/data/local/tmp/pwnphone2-boot.log

(
  echo "$(date) === pwnphone2 service.sh start ===" > "$LOG"
  n=0
  while [ "$n" -lt 60 ]; do
    [ "$(getprop sys.boot_completed)" = "1" ] && break
    sleep 2
    n=$((n + 1))
  done
  sleep 5

  CH=/data/local/nhsystem/kali-arm64
  DEST="$CH/opt/pwnphone2/scripts"
  if [ -d "$CH/usr/bin" ] && [ -d "$MODDIR/kali-scripts" ]; then
    mkdir -p "$DEST/lib" "$CH/opt/pwnphone2/captures/wireless" \
      "$CH/opt/pwnphone2/captures/handshakes" \
      "$CH/opt/pwnphone2/captures/net" \
      "$CH/opt/pwnphone2/captures/can"
    cp -f "$MODDIR/kali-scripts/"*.sh "$MODDIR/kali-scripts/"*.py "$DEST/" 2>/dev/null
    cp -f "$MODDIR/kali-scripts/lib/"* "$DEST/lib/" 2>/dev/null
    chmod 755 "$DEST/"*.sh "$DEST/"*.py "$DEST/lib/"* 2>/dev/null
    echo "deployed kali-scripts to $DEST" >> "$LOG"
  else
    echo "kali-arm64 chroot not found at $CH" >> "$LOG"
  fi
  echo "$(date) === pwnphone2 service.sh done ===" >> "$LOG"
) >/dev/null 2>&1 &
