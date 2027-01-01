#!/bin/bash
# Pwn Phone 2 Network Diagnostics & Packet Capture (Nmap / Tcpdump / Tshark)

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
# shellcheck source=lib/common.sh
. "$SCRIPT_DIR/lib/common.sh"

pwn2_banner "Network Recon & Capture"
ip -4 -br addr show 2>&1 || ip -4 addr show | grep -E "inet |^[0-9]+:"
echo
echo "  1. Nmap Ping Sweep (Subnet Discovery)"
echo "  2. Nmap Service/Version Scan (-sV -T4)"
echo "  3. Tcpdump Live Capture (save pcap)"
echo "  4. Tshark Live Summary"
read -r -p "Choice [1-4]: " ch

case "$ch" in
  1)
    read -r -p "Target CIDR/IP (e.g. 192.168.1.0/24): " tgt
    [ -n "$tgt" ] && nmap -sn "$tgt"
    ;;
  2)
    read -r -p "Target IP/Host: " tgt
    [ -n "$tgt" ] && nmap -sV -T4 "$tgt"
    ;;
  3)
    read -r -p "Interface [wlan0]: " iface
    OUT="$PWN2_CAP_DIR/net/cap-$(date +%s).pcap"
    echo "[+] Saving to $OUT (Ctrl+C to stop)"
    tcpdump -i "${iface:-wlan0}" -w "$OUT"
    ;;
  4)
    read -r -p "Interface [wlan0]: " iface
    tshark -i "${iface:-wlan0}"
    ;;
  *) echo "Cancelled." ;;
esac
pwn2_pause
