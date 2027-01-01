# Pwn Phone 2 (raphael / Redmi K20 Pro)

**Pwn Phone 2** brings the classic one-tap Pwn Phone experience to modern Android (`raphael` / `raphaelin`, Android 17) powered by the **[RockzzZ v1](https://github.com/not-so-vishal/raphael-nh-kernel)** NetHunter kernel.

Instead of fighting touch keyboards or juggling fragmented scripts, Pwn Phone 2 ships:
1. **Pwn Phone 2 Android Launcher APK** (`android-app/`): Dark Material 3 dashboard with live kernel/radio status, pin-to-home-screen shortcuts for every tool, a built-in streaming console with quick-input chips (`1`, `2`, `3`, `q`, `Enter`), and a one-tap **`STOP + Restore`** button.
2. **Kali Tool Suite** (`kali-scripts/`): Clean wrappers wired to `RockzzZ v1`'s internal hardware drivers and auto-restore guards.
3. **Companion Magisk Module** (`magisk-module/`): Installs `/system/bin/pwn2` (`pwn2 status`, `pwn2 run <script>`, `pwn2 stop-all`) and deploys `/opt/pwnphone2/scripts` inside the Kali `kali-arm64` chroot on boot.

## Supported Suites
- **Wi-Fi (`wlan0` internal or external USB `wlan1`):**
  - `wifi-evilap.sh`: Native `hostapd` + `dnsmasq` SoftAP on `wlan0` (or `airbase-ng` on external `wlan1`), with clean Android Wi-Fi restore on `q + Enter` / `Ctrl+C`.
  - `wifi-wifite.sh`, `wifi-airodump.sh`, `wifi-kismet.sh`, `wifi-mon.sh`: Monitor mode (`con_mode=4`) + frame test (`aireplay-ng --test`) using `nh_raphael_extras` wrappers so Android Wi-Fi is disabled cleanly before entering monitor mode and re-enabled on exit.
- **Bluetooth (`WCN3990` / `hci0`):**
  - `bt-suite.sh`: Uses `bt-on`, `bt-off`, `bt-scan`, `bt-status`, `bt-auto`, `l2ping`, `bluelog`, and `bluetoothctl`.
- **USB Gadget & Automotive (`g2` HID / CAN):**
  - `usb-hid.sh`: Switches `/config/usb_gadget/g2` HID (`/dev/hidg0`, `/dev/hidg1`) and restores stock ADB (`g1`) via `usbarsenal`.
  - `car-can.sh`: SocketCAN helpers (`vcan0` test setup, `slcan_attach`, `candump`, `cansniffer`).
- **Network & Shell:**
  - `net-recon.sh`: Subnet/service diagnostics (`nmap`, `tcpdump`, `tshark`) + `kali-shell.sh`.

## Prerequisites
- **Device:** Redmi K20 Pro / Mi 9T Pro (`raphael` / `raphaelin`)
- **Kernel & Extras:** [RockzzZ v1 (`raphael-nh-kernel`)](https://github.com/not-so-vishal/raphael-nh-kernel) + `nh_raphael_extras` Magisk module
- **Root & Chroot:** Magisk + Kali NetHunter `kali-arm64` chroot at `/data/local/nhsystem/kali-arm64`

## Quick Install (From Releases or Source)
1. Download `pwnphone2-magisk-v1.0.0.zip` and `pwnphone2-launcher-v1.0.0-debug.apk` from **Actions / Releases**.
2. Flash `pwnphone2-magisk-v1.0.0.zip` in Magisk (or run `./install.sh` from Termux as root) and reboot (or deploy immediately via `./install.sh`).
3. Install `pwnphone2-launcher-v1.0.0-debug.apk`, open **Pwn Phone 2**, and grant root access.

## Build From Source
```bash
# Package Magisk module zip into out/
./install.sh --zip

# Build Android Launcher APK (requires JDK 17 + Android SDK + Gradle 8.9)
cd android-app && gradle assembleDebug
```

## Disclaimer
Built for authorized security testing, education, and hardware/network diagnostics on devices and networks you own or have explicit permission to test.
