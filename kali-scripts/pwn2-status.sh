#!/bin/bash
# Hardware & environment snapshot for Pwn Phone 2 (text or --json)

JSON=0
[ "$1" = "--json" ] && JSON=1

KERNEL=$(uname -r)
WIFI_TYPE=$(cat /sys/class/net/wlan0/type 2>/dev/null || echo "down")
WIFI_CON_MODE=$(cat /sys/module/wlan/parameters/con_mode 2>/dev/null || echo "n/a")
WIFI_MODE="STA"
[ "$WIFI_TYPE" = "803" ] && WIFI_MODE="MONITOR"

HCI_DEV="none"
for h in /sys/class/bluetooth/hci*; do
  [ -e "$h" ] && HCI_DEV="${h##*/}" && break
done

HID_STATUS="off"
[ -c /dev/hidg0 ] && [ -c /dev/hidg1 ] && HID_STATUS="on"

CAN_DEVS=""
for n in /sys/class/net/*can*; do
  [ -e "$n" ] && CAN_DEVS="${CAN_DEVS} ${n##*/}"
done
CAN_DEVS=${CAN_DEVS# }
[ -z "$CAN_DEVS" ] && CAN_DEVS="none"

EXT_WIFI="none"
for iface in /sys/class/net/wlan*; do
  [ -e "$iface" ] || continue
  name="${iface##*/}"
  [ "$name" = "wlan0" ] && continue
  drv=$(readlink -f "$iface/device/driver" 2>/dev/null || true)
  case "${drv##*/}" in
    icnss|icnss2|cnss2|wlan) continue ;;
  esac
  EXT_WIFI="$name"; break
done

if [ "$JSON" -eq 1 ]; then
  printf '{"kernel":"%s","wifi_mode":"%s","con_mode":"%s","ext_wifi":"%s","bt_hci":"%s","usb_hid":"%s","can":"%s"}\n' \
    "$KERNEL" "$WIFI_MODE" "$WIFI_CON_MODE" "$EXT_WIFI" "$HCI_DEV" "$HID_STATUS" "$CAN_DEVS"
else
  echo "Kernel     : $KERNEL"
  echo "Wi-Fi wlan0: $WIFI_MODE (type=$WIFI_TYPE con_mode=$WIFI_CON_MODE)"
  echo "Ext Wi-Fi  : $EXT_WIFI"
  echo "BT Internal: $HCI_DEV"
  echo "USB HID    : $HID_STATUS (/dev/hidg0,/dev/hidg1)"
  echo "CAN Ifaces : $CAN_DEVS"
fi
