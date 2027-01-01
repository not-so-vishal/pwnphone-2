#!/usr/bin/env python3
"""Active RFCOMM channel scanner (1-30) + SDP channel summary for Pwn Phone 2."""
import os
import socket
import subprocess
import sys

if len(sys.argv) < 2:
    print("usage: bt-rfcomm-scan.py <BD_ADDR>")
    sys.exit(2)

mac = sys.argv[1].strip()

if not os.path.exists("/sys/class/bluetooth/hci0"):
    print("[*] hci0 not up; starting internal WCN3990 Bluetooth...")
    subprocess.run(["bt-on"], check=False)

print(f"=== SDP RFCOMM Channels for {mac} ===")
try:
    sdp = subprocess.run(
        ["sdptool", "browse", mac],
        capture_output=True,
        text=True,
        timeout=12,
    )
    svc = None
    found_sdp = False
    for line in sdp.stdout.splitlines():
        s = line.strip()
        if s.startswith("Service Name:"):
            svc = s.split(":", 1)[1].strip()
        elif s.startswith("Channel:"):
            ch = s.split(":", 1)[1].strip()
            print(f"  SDP ch {ch:>2} : {svc or 'Unknown'}")
            found_sdp = True
    if not found_sdp:
        print("  (no SDP RFCOMM channels advertised or device unreachable)")
except Exception as e:
    print(f"  SDP lookup failed: {e}")

print(f"\n=== Active RFCOMM Probe (channels 1..30) on {mac} ===")
open_channels = []
for ch in range(1, 31):
    sock = socket.socket(socket.AF_BLUETOOTH, socket.SOCK_STREAM, socket.BTPROTO_RFCOMM)
    sock.settimeout(1.2)
    try:
        sock.connect((mac, ch))
        print(f"  [OPEN] ch {ch:>2}")
        open_channels.append((ch, "OPEN"))
    except OSError as e:
        # EACCES (13) / ECONNREFUSED (111) / EHOSTDOWN (112) / ETIMEDOUT (110)
        if e.errno in (13, 16):
            print(f"  [AUTH/BUSY] ch {ch:>2} ({e.strerror})")
            open_channels.append((ch, e.strerror))
    finally:
        sock.close()

print(f"\n[*] Scan complete: {len(open_channels)} responsive RFCOMM channel(s).")
