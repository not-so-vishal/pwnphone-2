package com.notsovishal.pwnphone2

import org.json.JSONObject

enum class ToolCategory(val label: String) {
    ALL("All"),
    WIFI("Wi-Fi"),
    BLUETOOTH("Bluetooth"),
    USB_CAN("USB / CAN"),
    NETWORK("Network")
}

data class PwnTool(
    val id: String,
    val title: String,
    val subtitle: String,
    val script: String,
    val category: ToolCategory,
    val accentHex: Int
)

data class HardwareStatus(
    val kernel: String = "checking...",
    val wifiMode: String = "?",
    val extWifi: String = "none",
    val btHci: String = "none",
    val usbHid: String = "off",
    val can: String = "none",
    val rootOk: Boolean = false,
    val rootMessage: String = ""
)

object ToolCatalog {
    val TOOLS = listOf(
        PwnTool(
            id = "evilap",
            title = "EvilAP",
            subtitle = "hostapd SoftAP + dnsmasq DHCP (wlan0 / wlan1)",
            script = "wifi-evilap.sh",
            category = ToolCategory.WIFI,
            accentHex = 0xFF00E676.toInt()
        ),
        PwnTool(
            id = "wifite",
            title = "Wifite",
            subtitle = "Auto Wi-Fi audit (restores Android Wi-Fi)",
            script = "wifi-wifite.sh",
            category = ToolCategory.WIFI,
            accentHex = 0xFF00E676.toInt()
        ),
        PwnTool(
            id = "airodump",
            title = "Airodump-ng",
            subtitle = "802.11 passive scan & capture",
            script = "wifi-airodump.sh",
            category = ToolCategory.WIFI,
            accentHex = 0xFF00E676.toInt()
        ),
        PwnTool(
            id = "kismet",
            title = "Kismet",
            subtitle = "Wireless survey & logging",
            script = "wifi-kismet.sh",
            category = ToolCategory.WIFI,
            accentHex = 0xFF00E676.toInt()
        ),
        PwnTool(
            id = "wifi_mon",
            title = "Wi-Fi Monitor",
            subtitle = "con_mode=4 toggle, channel & test",
            script = "wifi-mon.sh",
            category = ToolCategory.WIFI,
            accentHex = 0xFF00B0FF.toInt()
        ),
        PwnTool(
            id = "bt_suite",
            title = "Bluetooth Suite",
            subtitle = "WCN3990 hci0 on/off/scan, l2ping, bluelog",
            script = "bt-suite.sh",
            category = ToolCategory.BLUETOOTH,
            accentHex = 0xFF00B0FF.toInt()
        ),
        PwnTool(
            id = "usb_hid",
            title = "USB Gadget (g2)",
            subtitle = "Switch HID (/dev/hidg0,1) <-> Stock ADB",
            script = "usb-hid.sh",
            category = ToolCategory.USB_CAN,
            accentHex = 0xFFFFAB40.toInt()
        ),
        PwnTool(
            id = "car_can",
            title = "CARsenal CAN",
            subtitle = "vcan0 loopback, slcan, candump, cansniffer",
            script = "car-can.sh",
            category = ToolCategory.USB_CAN,
            accentHex = 0xFFFFAB40.toInt()
        ),
        PwnTool(
            id = "net_recon",
            title = "Network Recon",
            subtitle = "Nmap discovery, tcpdump & tshark captures",
            script = "net-recon.sh",
            category = ToolCategory.NETWORK,
            accentHex = 0xFFCE93D8.toInt()
        ),
        PwnTool(
            id = "kali_shell",
            title = "Kali Root Shell",
            subtitle = "Interactive chroot shell + hardware check",
            script = "kali-shell.sh",
            category = ToolCategory.NETWORK,
            accentHex = 0xFFCE93D8.toInt()
        )
    )

    fun findById(id: String?): PwnTool? = TOOLS.firstOrNull { it.id == id }

    fun queryHardwareStatus(): HardwareStatus {
        val cmd = """
            if [ -x /system/bin/pwn2 ]; then
              /system/bin/pwn2 status --json
            elif [ -x /data/local/nhsystem/kali-arm64/opt/pwnphone2/scripts/pwn2-status.sh ]; then
              /system/bin/sh /data/local/nhsystem/kali-arm64/opt/pwnphone2/scripts/pwn2-status.sh --json
            else
              echo '{"kernel":"scripts_not_deployed","wifi_mode":"?","ext_wifi":"none","bt_hci":"none","usb_hid":"off","can":"none"}'
            fi
        """.trimIndent()
        return try {
            val proc = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().readText().trim()
            val rc = proc.waitFor()
            val jsonLine = out.lineSequence().lastOrNull { it.startsWith("{") }
            if (rc != 0 || jsonLine == null) {
                return HardwareStatus(
                    kernel = "Magisk root not granted yet",
                    rootOk = false,
                    rootMessage = "This app hasn't received Magisk root permission yet. Grant Superuser access in Magisk or tap Request Root."
                )
            }
            val obj = JSONObject(jsonLine)
            HardwareStatus(
                kernel = obj.optString("kernel", "?"),
                wifiMode = obj.optString("wifi_mode", "?"),
                extWifi = obj.optString("ext_wifi", "none"),
                btHci = obj.optString("bt_hci", "none"),
                usbHid = obj.optString("usb_hid", "off"),
                can = obj.optString("can", "none"),
                rootOk = true
            )
        } catch (e: Exception) {
            HardwareStatus(
                kernel = "Magisk root not granted yet",
                rootOk = false,
                rootMessage = "This app hasn't received Magisk root permission yet (${e.message ?: "su unavailable"})."
            )
        }
    }

    fun buildRunCommand(script: String): String {
        return """
            if [ -x /system/bin/pwn2 ]; then
              exec /system/bin/pwn2 run '$script'
            else
              CH=/data/local/nhsystem/kali-arm64
              if [ -x /data/data/com.offsec.nethunter/scripts/bootkali_init ] && ! grep -q " ${'$'}CH/dev/pts " /proc/mounts 2>/dev/null; then
                sh /data/data/com.offsec.nethunter/scripts/bootkali_init >/dev/null 2>&1
              fi
              grep -q " ${'$'}CH/dev " /proc/mounts 2>/dev/null || mount -o bind /dev "${'$'}CH/dev" 2>/dev/null
              grep -q " ${'$'}CH/dev/pts " /proc/mounts 2>/dev/null || mount -t devpts -o rw,nosuid,noexec,relatime,mode=620,ptmxmode=666 devpts "${'$'}CH/dev/pts" 2>/dev/null
              grep -q " ${'$'}CH/proc " /proc/mounts 2>/dev/null || mount -t proc proc "${'$'}CH/proc" 2>/dev/null
              grep -q " ${'$'}CH/sys " /proc/mounts 2>/dev/null || mount -t sysfs sysfs "${'$'}CH/sys" 2>/dev/null
              unset LD_PRELOAD
              if [ -x "${'$'}CH/usr/bin/python3" ] && [ -f "${'$'}CH/opt/pwnphone2/scripts/lib/pty_run.py" ]; then
                exec chroot "${'$'}CH" /usr/bin/env HOME=/root TERM=xterm-256color PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin /usr/bin/python3 /opt/pwnphone2/scripts/lib/pty_run.py "/opt/pwnphone2/scripts/$script"
              fi
              exec chroot "${'$'}CH" /usr/bin/env HOME=/root TERM=xterm-256color PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin "/opt/pwnphone2/scripts/$script"
            fi
        """.trimIndent()
    }

    fun buildEmergencyStopCommand(): String {
        return """
            if [ -x /system/bin/pwn2 ]; then
              exec /system/bin/pwn2 stop-all
            else
              pkill -f "/tmp/pwn2_" 2>/dev/null
              pkill -f airodump-ng 2>/dev/null
              pkill -f wifite 2>/dev/null
              svc wifi enable 2>/dev/null
              echo "[+] Fallback cleanup finished."
            fi
        """.trimIndent()
    }
}
