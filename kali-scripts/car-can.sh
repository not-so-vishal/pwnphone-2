#!/bin/bash
# Pwn Phone 2 CARsenal / SocketCAN Diagnostics

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

pwn2_banner "CARsenal CAN Diagnostics"
ip -br link show type can 2>&1 || ip link show | grep -i can || echo "No active CAN interfaces."
echo
echo "  1. Setup Virtual vcan0 (Kernel Loopback Test)"
echo "  2. Attach Serial SLCAN (/dev/ttyACM0 or custom)"
echo "  3. Live candump"
echo "  4. Live cansniffer"
read -r -p "Choice [1-4]: " ch

case "$ch" in
  1)
    ip link add dev vcan0 type vcan 2>/dev/null || true
    ip link set up vcan0 && ip link show vcan0
    ;;
  2)
    read -r -p "Serial device [/dev/ttyACM0]: " ttydev
    read -r -p "Speed flag (-s0..s8) [-s6]: " spd
    slcan_attach -f -o "${spd:--s6}" "${ttydev:-/dev/ttyACM0}"
    ip link set up slcan0 2>/dev/null || true
    ;;
  3)
    read -r -p "CAN interface [can0]: " cif
    candump -L "${cif:-can0}" | tee "$PWN2_CAP_DIR/can/candump-$(date +%s).log"
    ;;
  4)
    read -r -p "CAN interface [can0]: " cif
    cansniffer -c "${cif:-can0}"
    ;;
  *) echo "Cancelled." ;;
esac
pwn2_pause
