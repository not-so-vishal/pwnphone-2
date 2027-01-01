package com.notsovishal.pwnphone2

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import java.io.BufferedWriter
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

object GuiShell {
    val ANSI_REGEX = Regex("\u001B\\[[;?0-9]*[a-zA-Z]|\u001B\\][^\u0007\u001B]*(?:\u0007|\u001B\\\\)|\u001B\\([AB012]")
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pool = Executors.newCachedThreadPool()

    fun runRootCapture(cmd: String, onDone: (Int, String) -> Unit) {
        pool.execute {
            try {
                val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
                val out = p.inputStream.bufferedReader().readText().replace(ANSI_REGEX, "")
                val rc = p.waitFor()
                mainHandler.post { onDone(rc, out) }
            } catch (e: Exception) {
                mainHandler.post { onDone(-1, "su error: ${e.message}") }
            }
        }
    }

    fun startRootStream(
        cmd: String,
        onChunk: (String) -> Unit,
        onExit: (Int) -> Unit
    ): ProcessHandle {
        val handle = ProcessHandle()
        pool.execute {
            try {
                val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
                handle.proc = p
                handle.writer = BufferedWriter(OutputStreamWriter(p.outputStream))
                val reader = p.inputStream.bufferedReader()
                val buf = CharArray(512)
                var n: Int
                while (reader.read(buf).also { n = it } != -1) {
                    val s = String(buf, 0, n)
                        .replace("\r\n", "\n")
                        .replace("\r", "\n")
                        .replace(ANSI_REGEX, "")
                    mainHandler.post { onChunk(s) }
                }
                val rc = p.waitFor()
                mainHandler.post { onExit(rc) }
            } catch (e: Exception) {
                mainHandler.post {
                    onChunk("\n[!] Error: ${e.message}\n")
                    onExit(-1)
                }
            }
        }
        return handle
    }

    fun chrootCmd(innerCmd: String): String {
        return """
            CH=/data/local/nhsystem/kali-arm64
            if [ -x /data/data/com.offsec.nethunter/scripts/bootkali_init ] && ! grep -q " ${'$'}CH/dev/pts " /proc/mounts 2>/dev/null; then
              sh /data/data/com.offsec.nethunter/scripts/bootkali_init >/dev/null 2>&1
            fi
            grep -q " ${'$'}CH/dev " /proc/mounts 2>/dev/null || mount -o bind /dev "${'$'}CH/dev" 2>/dev/null
            grep -q " ${'$'}CH/dev/pts " /proc/mounts 2>/dev/null || mount -t devpts -o rw,nosuid,noexec,relatime,mode=620,ptmxmode=666 devpts "${'$'}CH/dev/pts" 2>/dev/null
            grep -q " ${'$'}CH/proc " /proc/mounts 2>/dev/null || mount -t proc proc "${'$'}CH/proc" 2>/dev/null
            grep -q " ${'$'}CH/sys " /proc/mounts 2>/dev/null || mount -t sysfs sysfs "${'$'}CH/sys" 2>/dev/null
            unset LD_PRELOAD
            exec chroot "${'$'}CH" /usr/bin/env HOME=/root TERM=xterm-256color PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin /bin/bash -c ${shellQuote(innerCmd)}
        """.trimIndent()
    }

    fun shellQuote(s: String): String = "'" + s.replace("'", "'\"'\"'") + "'"

    class ProcessHandle {
        @Volatile var proc: Process? = null
        @Volatile var writer: BufferedWriter? = null

        fun sendLine(s: String) {
            pool.execute {
                try {
                    writer?.apply {
                        write(s)
                        newLine()
                        flush()
                    }
                } catch (_: Exception) {
                }
            }
        }

        fun stop() {
            try {
                writer?.apply {
                    write("q\n\u0003")
                    flush()
                }
            } catch (_: Exception) {
            }
            proc?.destroy()
        }
    }
}

object GuiUi {
    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun applyEdgeToEdgeInsets(root: LinearLayout, ctx: Context) {
        val h = dp(ctx, 14)
        val v = dp(ctx, 10)
        root.setPadding(h, v, h, v)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
                    or WindowInsetsCompat.Type.displayCutout()
                    or WindowInsetsCompat.Type.ime()
            )
            view.setPadding(h + bars.left, v + bars.top, h + bars.right, v + bars.bottom)
            insets
        }
        root.post { installGlobalButtonInfo(root) }
    }

    fun cardBg(ctx: Context, fillHex: String = "#141B24", strokeHex: String = "#243040"): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            cornerRadius = dp(ctx, 12).toFloat()
            setStroke(dp(ctx, 1), Color.parseColor(strokeHex))
        }
    }

    fun topBar(
        ctx: Context,
        title: String,
        actionLabel: String,
        onClear: (() -> Unit)? = null,
        onActionBtnCreated: ((MaterialButton) -> Unit)? = null,
        onAction: () -> Unit
    ): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(ctx, 8))
        }
        val tv = TextView(ctx).apply {
            text = title
            textSize = 17f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E676"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { rightMargin = dp(ctx, 6) }
        }
        row.addView(tv)
        if (onClear != null) {
            val clearBtn = MaterialButton(ctx).apply {
                text = "Clear"
                textSize = 11.5f
                minimumWidth = 0
                setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
                setBackgroundColor(Color.parseColor("#37474F"))
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(ctx, 6) }
                setOnClickListener { onClear() }
            }
            row.addView(clearBtn)
        }
        val btn = MaterialButton(ctx).apply {
            text = actionLabel
            textSize = 11.5f
            minimumWidth = 0
            setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
            setBackgroundColor(Color.parseColor("#C62828"))
            setTextColor(Color.WHITE)
            setOnClickListener { onAction() }
        }
        onActionBtnCreated?.invoke(btn)
        row.addView(btn)
        return row
    }

    fun logBox(ctx: Context): Pair<ScrollView, TextView> {
        val tv = TextView(ctx).apply {
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#D1F7C4"))
            setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10))
            setTextIsSelectable(true)
        }
        val sv = ScrollView(ctx).apply {
            background = cardBg(ctx, "#06080B", "#1F2A38")
            addView(tv)
        }
        return sv to tv
    }

    fun appendLog(sv: ScrollView, tv: TextView, chunk: String) {
        tv.append(chunk)
        val len = tv.length()
        if (len > 22000) {
            tv.editableText?.delete(0, len - 18000)
        }
        sv.post { sv.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private const val TAG_INFO_INSTALLED = 0x50776E01

    private val buttonHelp: List<Pair<(String) -> Boolean, Pair<String, String>>> = listOf(
        { s: String -> s == "clear" } to ("Clear Output" to "Clears all text from the current log/console view."),
        { s: String -> s == "stop" || s.startsWith("stop ") } to ("Stop Active Command" to "Stops the currently running tool or background scan and restores normal state where applicable."),
        { s: String -> s == "sync" } to ("Sync Status" to "Refreshes Magisk root status and live hardware state (Wi-Fi, Bluetooth, HID, CAN)."),
        { s: String -> s == "restore" } to ("Restore Stock State" to "Stops active tools and restores normal Android Wi-Fi, Bluetooth, and USB settings."),
        { s: String -> s == "request root" } to ("Request Root" to "Triggers a Magisk superuser prompt so Pwn Phone 2 can control kernel interfaces."),
        { s: String -> s == "open magisk" } to ("Open Magisk" to "Opens the Magisk app so you can grant superuser permission manually."),
        { s: String -> s == "send" } to ("Send Input" to "Sends the typed command or line to the running interactive shell."),
        { s: String -> s.startsWith("bt:") } to ("Bluetooth Mode Status" to "Shows whether Kali hci0 is active (red) or normal Android Bluetooth is active (blue). Tap to toggle hci0 on/off."),
        { s: String -> s == "list" } to ("Device List" to "Expands or collapses the list of discovered Bluetooth devices. Tap any row to select its MAC address."),
        { s: String -> s == "show ble" } to ("Show BLE / Unnamed Devices" to "Toggles whether Low Energy (BLE) and unnamed devices are included in the device list and scans. Keep unchecked to reduce clutter."),
        { s: String -> s == "bt on" } to ("BT On (hci0)" to "Hands Bluetooth from Android to Kali BlueZ (hci0) so raw BT/BLE tools can run."),
        { s: String -> s == "auto-start" } to ("Auto-Start" to "Toggles lazy auto-start for Kali Bluetooth services."),
        { s: String -> s == "l2ping" } to ("L2CAP Ping" to "Sends 5 L2CAP echo requests to the selected MAC address to test reachability and latency.\n\nUsage: Select a target MAC first."),
        { s: String -> s == "sdp browse" } to ("SDP Service Browse" to "Queries Classic Bluetooth SDP profiles (A2DP, HFP, SPP, AVRCP, etc.) advertised by the target MAC.\n\nUsage: Select a target MAC first."),
        { s: String -> s == "bt info" } to ("BT Device Info" to "Runs hcitool info & name against the selected MAC to read manufacturer, features, and device name.\n\nUsage: Select a target MAC first."),
        { s: String -> s == "adapter info" } to ("Adapter Info" to "Displays local hci0 BD_ADDR, link mode, and btmgmt controller capabilities."),
        { s: String -> s == "rfcomm scan" } to ("RFCOMM Channel Scan" to "Probes Classic RFCOMM channels 1-30 on the target MAC to find open serial/HFP/HSP ports.\n\nUsage: Select a target MAC first."),
        { s: String -> s == "ble recon" } to ("BLE Recon" to "Runs a 10-second Bettercap BLE discovery scan to enumerate nearby Bluetooth Low Energy devices and UUIDs."),
        { s: String -> s == "btmon sniff" } to ("btmon HCI Sniffer" to "Captures live HCI packets on hci0 in real time. Tap Stop to end capture."),
        { s: String -> s == "bluelog" } to ("Bluelog Survey" to "Passively logs nearby Classic Bluetooth devices into /opt/pwnphone2/captures/."),
        { s: String -> s == "hidden scan" } to ("Hidden Classic BT Scan" to "Runs fang for 20s to discover non-discoverable Classic Bluetooth devices."),
        { s: String -> s == "spoof mac" } to ("Spoof BD_ADDR" to "Clones the selected target MAC address onto your local hci0 adapter using spooftooph.\n\nUsage: Select a target MAC first."),
        { s: String -> s == "random mac" } to ("Randomize BD_ADDR" to "Assigns a random Bluetooth MAC address to hci0 using spooftooph."),
        { s: String -> s == "l2cap dos" } to ("L2CAP Flood (15s)" to "Runs a 15-second L2CAP packet flood against the selected target MAC.\n\nUsage: Authorized testing only; select a target MAC first."),
        { s: String -> s == "l2test" } to ("L2CAP Link Test" to "Opens an 8-second l2test connection check to the selected target MAC.\n\nUsage: Select a target MAC first."),
        { s: String -> s == "hfp control" } to ("HFP Hands-Free Probe" to "Connects to an open HFP/HSP RFCOMM channel on the target speaker/headset to inspect AT capabilities and send hands-free test commands.\n\nUsage: Select a target MAC first."),
        { s: String -> s == "bluetoothctl" } to ("Open bluetoothctl (GUI)" to "Opens the interactive BlueZ controller to pair, trust, connect, and stream PipeWire Bluetooth audio."),
        { s: String -> s == "pair" } to ("Pair Device" to "Discovers the target BD_ADDR in BlueZ (if needed) and initiates Bluetooth pairing.\n\nUsage: Enter or pass Target BD_ADDR."),
        { s: String -> s == "trust" } to ("Trust Device" to "Marks the target BD_ADDR as trusted in BlueZ so it can reconnect automatically.\n\nUsage: Enter Target BD_ADDR."),
        { s: String -> s == "connect" } to ("Connect Device" to "Connects BlueZ + PipeWire audio profiles to the target BD_ADDR.\n\nUsage: Pair/Trust first, then tap Connect."),
        { s: String -> s == "disconnect" } to ("Disconnect Device" to "Disconnects the active BlueZ link to the target BD_ADDR."),
        { s: String -> s == "remove" } to ("Remove Pairing" to "Unpairs and deletes the target BD_ADDR from BlueZ's paired device list."),
        { s: String -> s == "info" } to ("BlueZ Device Info" to "Displays paired/connected state, RSSI, and supported UUID profiles for the target BD_ADDR."),
        { s: String -> s == "scan 6s" } to ("6-Second BlueZ Scan" to "Runs a 6-second BR/EDR discovery scan inside bluetoothctl so devices become visible for pairing."),
        { s: String -> s == "paired list" } to ("List BlueZ Devices" to "Lists devices currently known/paired in BlueZ."),
        { s: String -> s == "discoverable" } to ("Toggle Discoverable" to "Makes your phone visible/hidden to nearby Classic Bluetooth scans."),
        { s: String -> s == "pairable" } to ("Toggle Pairable" to "Allows or blocks incoming Bluetooth pairing requests."),
        { s: String -> s.startsWith("bt audio") } to ("Bluetooth Audio (PipeWire)" to "Stream custom TTS speech, any audio file (MP3/WAV/M4A/OGG), or a quick chime+TTS test demo to the connected speaker.\n\nUsage: Establish a Bluetooth connection first (Connect) to unlock."),
        { s: String -> s == "audio sink" } to ("PipeWire Audio Sinks" to "Shows active PipeWire/WirePlumber Bluetooth audio devices, sinks, and current volume."),
        { s: String -> s.startsWith("speak custom") } to ("Speak Custom Text (TTS)" to "Converts the entered text to speech with espeak and plays it to the connected Bluetooth speaker."),
        { s: String -> s.startsWith("choose any audio") } to ("Choose Any Audio File" to "Opens Android's file picker for any audio file, decodes it to WAV if needed, and plays it over the connected Bluetooth speaker."),
        { s: String -> s.startsWith("play test demo") } to ("Play Test Demo" to "Plays a short 2-tone chime and spoken test message to verify your Bluetooth audio link works."),
        { s: String -> s == "sink status" } to ("Sink Status" to "Prints WirePlumber (wpctl status) Bluetooth audio devices and active sink."),
        { s: String -> s.startsWith("vol ") } to ("Set Volume" to "Sets the default Bluetooth PipeWire audio sink volume."),
        { s: String -> s == "stop audio" } to ("Stop Audio Playback" to "Stops any currently playing pw-play or espeak audio stream."),
        { s: String -> s == "monitor on" } to ("Enable Monitor Mode" to "Switches wlan0 into monitor mode for packet capture and injection."),
        { s: String -> s == "monitor off" } to ("Disable Monitor Mode" to "Exits monitor mode and restores normal Android Wi-Fi."),
        { s: String -> s == "set ch" } to ("Set Wi-Fi Channel" to "Tunes wlan0 in monitor mode to the specified 2.4/5 GHz channel."),
        { s: String -> s == "inj test" } to ("Packet Injection Test" to "Runs aireplay-ng injection test on wlan0 to verify frame injection works."),
        { s: String -> s == "start evilap" || s.startsWith("stop evilap") } to ("EvilAP Toggle" to "Starts or stops the rogue Wi-Fi access point + DHCP server (and restores Android Wi-Fi on stop)."),
        { s: String -> s == "tcpdump capture" } to ("Tcpdump Capture" to "Captures live network traffic on the selected interface."),
        { s: String -> s == "nmap ping (-sn)" } to ("Nmap Host Discovery" to "Scans the target subnet for live hosts without port scanning."),
        { s: String -> s == "service scan (-sv)" } to ("Nmap Service Scan" to "Probes open ports and service versions on the target host/subnet."),
        { s: String -> s == "enable hid (g2)" } to ("Enable USB HID" to "Switches USB gadget to keyboard/mouse HID mode for BadUSB payloads."),
        { s: String -> s == "stock usb (g1)" } to ("Restore Stock USB" to "Restores default Android MTP/ADB USB gadget mode."),
        { s: String -> s == "attach slcan" } to ("Attach SLCAN" to "Attaches a USB serial CAN adapter as a SocketCAN interface."),
        { s: String -> s == "start candump" } to ("CAN Dump" to "Logs live CAN bus frames from the selected CAN interface."),
        { s: String -> s == "setup vcan0" } to ("Setup vcan0" to "Creates a virtual SocketCAN interface (vcan0) for testing."),
        { s: String -> s == "remove vcan0" } to ("Remove vcan0" to "Deletes the virtual vcan0 interface.")
    )

    fun showButtonInfoDialog(ctx: Context, title: String, message: String) {
        AlertDialog.Builder(ctx)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
    }

    fun installGlobalButtonInfo(root: View) {
        if (root is Button) {
            if (root.getTag(TAG_INFO_INSTALLED) != true && !root.hasOnLongClickListeners()) {
                root.setTag(TAG_INFO_INSTALLED, true)
                root.setOnLongClickListener {
                    val raw = root.text?.toString()?.trim().orEmpty()
                    val key = raw.lowercase()
                    val match = buttonHelp.firstOrNull { it.first(key) }?.second
                    val title = match?.first ?: (if (raw.isNotEmpty()) raw else "Button Info")
                    val msg = match?.second ?: "Tap '$raw' to run this action."
                    showButtonInfoDialog(root.context, title, msg)
                    true
                }
            }
            return
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                installGlobalButtonInfo(root.getChildAt(i))
            }
        }
    }
}
