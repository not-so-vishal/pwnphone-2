package com.notsovishal.pwnphone2

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.google.android.material.button.MaterialButton

class BluetoothctlGuiActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_MAC = "extra_mac"
    }

    private lateinit var macEt: EditText
    private lateinit var logSv: ScrollView
    private lateinit var logTv: android.widget.TextView
    private var btctlProc: GuiShell.ProcessHandle? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var discOn = false
    private var pairOn = false
    private var isBtConnected = false
    private var btAudioBtn: MaterialButton? = null
    private val seenMacs = HashSet<String>()
    private lateinit var btAudio: BtAudioHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        btAudio = BtAudioHelper(
            this,
            onLog = { msg -> GuiUi.appendLog(logSv, logTv, msg) },
            onRunChroot = { cmd, banner -> runOneShot(cmd, banner) }
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0F14"))
        }
        GuiUi.applyEdgeToEdgeInsets(root, this)

        root.addView(GuiUi.topBar(
            this,
            "bluetoothctl (GUI)",
            "Stop",
            onClear = { logTv.text = "" },
            onAction = {
                sendCtl("scan off")
                GuiUi.appendLog(logSv, logTv, "\n[*] Sent 'scan off'.\n")
            }
        ))

        val (sv, tv) = GuiUi.logBox(this)
        logSv = sv
        logTv = tv
        logSv.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ).apply { bottomMargin = GuiUi.dp(this@BluetoothctlGuiActivity, 8) }
        root.addView(logSv)

        macEt = EditText(this).apply {
            hint = "Target BD_ADDR (XX:XX:XX:XX:XX:XX)"
            setText(intent.getStringExtra(EXTRA_MAC).orEmpty())
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            typeface = Typeface.MONOSPACE
            textSize = 12.5f
            setSingleLine(true)
        }
        root.addView(macEt)

        root.addView(btnRow(
            "Pair" to "#00897B" to { withMac { m -> ensureSeenAndRun(m, "pair $m", "Pairing with $m...") } },
            "Trust" to "#1976D2" to { withMac { m -> ensureSeenAndRun(m, "trust $m", "Trusting $m...") } },
            "Connect" to "#2E7D32" to { withMac { m -> ensureSeenAndRun(m, "connect $m", "Connecting to $m...") } }
        ))

        root.addView(btnRow(
            "Disconnect" to "#EF6C00" to { withMac { m -> sendCtl("disconnect $m", "Disconnecting $m...") } },
            "Remove" to "#C62828" to { withMac { m -> sendCtl("remove $m", "Removing $m...") } },
            "Info" to "#283593" to { withMac { m -> ensureSeenAndRun(m, "info $m", "Getting BlueZ info for $m...") } }
        ))

        root.addView(btnRow(
            "Scan 6s" to "#00838F" to { runTimedScan(6) },
            "Paired List" to "#37474F" to { sendCtl("devices", "Listing BlueZ devices...") },
            "Discoverable" to "#455A64" to {
                discOn = !discOn
                val flag = if (discOn) "on" else "off"
                sendCtl("discoverable $flag", "Setting discoverable $flag...")
            }
        ))

        val audioRow = btnRow(
            "Pairable" to "#455A64" to {
                pairOn = !pairOn
                val flag = if (pairOn) "on" else "off"
                sendCtl("pairable $flag", "Setting pairable $flag...")
            },
            "BT Audio" to "#8E24AA" to {
                if (!isBtConnected) {
                    GuiUi.appendLog(logSv, logTv, "\n[!] Connect to a Bluetooth speaker/device first to unlock BT Audio.\n")
                } else {
                    btAudio.showDialog()
                }
            },
            "Audio Sink" to "#00695C" to { runOneShot("/opt/pwnphone2/scripts/bt-audio-up.sh --status", "Checking PipeWire Bluetooth audio sinks...") }
        )
        btAudioBtn = audioRow.getChildAt(1) as? MaterialButton
        setBtAudioConnected(false)
        root.addView(audioRow)

        setContentView(root)
        startPersistentSession()
    }

    private fun startPersistentSession() {
        GuiUi.appendLog(logSv, logTv, "[*] Starting BlueZ + PipeWire Bluetooth audio...\n")
        val cmd = "/opt/pwnphone2/scripts/bt-audio-up.sh >/dev/null 2>&1; exec bluetoothctl"
        btctlProc = GuiShell.startRootStream(
            GuiShell.chrootCmd(cmd),
            onChunk = { chunk ->
                GuiUi.appendLog(logSv, logTv, chunk)
                val upper = chunk.uppercase()
                val m = macEt.text.toString().trim().uppercase()
                if (m.isNotEmpty() && upper.contains(m) && (upper.contains("DEVICE ") || upper.contains("[NEW]") || upper.contains("[CHG]"))) {
                    seenMacs.add(m)
                }
                if (chunk.contains("Connection successful", ignoreCase = true) ||
                    chunk.contains("Connected: yes", ignoreCase = true)
                ) {
                    setBtAudioConnected(true)
                } else if (chunk.contains("Successful disconnected", ignoreCase = true) ||
                    chunk.contains("Connected: no", ignoreCase = true)
                ) {
                    setBtAudioConnected(false)
                }
                if (chunk.contains("Confirm passkey", ignoreCase = true) || chunk.contains("(yes/no)", ignoreCase = true)) {
                    btctlProc?.sendLine("yes")
                }
            },
            onExit = { rc ->
                GuiUi.appendLog(logSv, logTv, "\n[*] bluetoothctl exited (rc=$rc).\n")
            }
        )
        mainHandler.postDelayed({
            sendCtl("agent on")
            sendCtl("default-agent")
            sendCtl("devices")
            val m = macEt.text.toString().trim()
            if (m.isNotEmpty()) {
                sendCtl("info $m")
            }
        }, 800)
    }

    private fun btnRow(vararg items: Pair<Pair<String, String>, () -> Unit>): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@BluetoothctlGuiActivity, 6) }
        }
        items.forEach { (meta, action) ->
            row.addView(MaterialButton(this).apply {
                text = meta.first
                textSize = 11.5f
                minimumWidth = 0
                setPadding(GuiUi.dp(this@BluetoothctlGuiActivity, 4), GuiUi.dp(this@BluetoothctlGuiActivity, 6), GuiUi.dp(this@BluetoothctlGuiActivity, 4), GuiUi.dp(this@BluetoothctlGuiActivity, 6))
                setBackgroundColor(Color.parseColor(meta.second))
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(GuiUi.dp(this@BluetoothctlGuiActivity, 3), 0, GuiUi.dp(this@BluetoothctlGuiActivity, 3), 0)
                }
                setOnClickListener { action() }
            })
        }
        return row
    }

    private fun setBtAudioConnected(connected: Boolean) {
        isBtConnected = connected
        btAudioBtn?.let { btn ->
            btn.alpha = if (connected) 1.0f else 0.42f
            btn.text = if (connected) "BT Audio" else "BT Audio (Locked)"
        }
    }

    private fun withMac(block: (String) -> Unit) {
        val mac = macEt.text.toString().trim()
        if (mac.isEmpty()) {
            GuiUi.appendLog(logSv, logTv, "[!] Enter a Target BD_ADDR first.\n")
            return
        }
        block(mac)
    }

    private fun runTimedScan(secs: Int) {
        GuiUi.appendLog(logSv, logTv, "\n[*] Scanning BR/EDR + LE in bluetoothctl (${secs}s)...\n")
        sendCtl("scan bredr")
        mainHandler.postDelayed({
            sendCtl("scan off")
            GuiUi.appendLog(logSv, logTv, "\n[*] Discovery paused.\n")
        }, secs * 1000L)
    }

    private fun ensureSeenAndRun(mac: String, subCmd: String, banner: String) {
        if (seenMacs.contains(mac.uppercase())) {
            sendCtl(subCmd, banner)
            return
        }
        GuiUi.appendLog(logSv, logTv, "\n[*] Discovering $mac in BlueZ (5s) before '$subCmd'...\n")
        sendCtl("scan bredr")
        mainHandler.postDelayed({
            sendCtl(subCmd, banner)
            mainHandler.postDelayed({ sendCtl("scan off") }, 1500L)
        }, 5000L)
    }

    private fun sendCtl(cmd: String, banner: String? = null) {
        if (banner != null) GuiUi.appendLog(logSv, logTv, "\n[*] $banner\n")
        btctlProc?.sendLine(cmd)
    }

    private fun runOneShot(cmd: String, banner: String) {
        GuiUi.appendLog(logSv, logTv, "\n[*] $banner\n")
        GuiShell.startRootStream(
            GuiShell.chrootCmd(cmd),
            onChunk = { GuiUi.appendLog(logSv, logTv, it) },
            onExit = { rc -> GuiUi.appendLog(logSv, logTv, "[*] Done (rc=$rc).\n") }
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        mainHandler.removeCallbacksAndMessages(null)
        btctlProc?.sendLine("scan off")
        btctlProc?.sendLine("quit")
        btctlProc?.stop()
    }
}
