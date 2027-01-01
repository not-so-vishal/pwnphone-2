package com.notsovishal.pwnphone2

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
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
    private var activeProc: GuiShell.ProcessHandle? = null
    private var discOn = false
    private var pairOn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                activeProc?.stop()
                GuiUi.appendLog(logSv, logTv, "\n[*] Stopped.\n")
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
            "Pair" to "#00897B" to { withMac { m -> runBtCtl("pair $m", "Pairing with $m...") } },
            "Trust" to "#1976D2" to { withMac { m -> runBtCtl("trust $m", "Trusting $m...") } },
            "Connect" to "#2E7D32" to { withMac { m -> runBtCtl("connect $m", "Connecting to $m...") } }
        ))

        root.addView(btnRow(
            "Disconnect" to "#EF6C00" to { withMac { m -> runBtCtl("disconnect $m", "Disconnecting $m...") } },
            "Remove" to "#C62828" to { withMac { m -> runBtCtl("remove $m", "Removing $m...") } },
            "Info" to "#283593" to { withMac { m -> runBtCtl("info $m", "Getting BlueZ info for $m...") } }
        ))

        root.addView(btnRow(
            "Scan 6s" to "#00838F" to { runBtCtlRaw("--timeout 6 scan on", "Scanning via BlueZ (6s)...") },
            "Paired List" to "#37474F" to { runBtCtlRaw("-- devices", "Listing BlueZ devices...") },
            "Discoverable" to "#455A64" to {
                discOn = !discOn
                val flag = if (discOn) "on" else "off"
                runBtCtlRaw("-- discoverable $flag", "Setting discoverable $flag...")
            }
        ))

        root.addView(btnRow(
            "Pairable" to "#455A64" to {
                pairOn = !pairOn
                val flag = if (pairOn) "on" else "off"
                runBtCtlRaw("-- pairable $flag", "Setting pairable $flag...")
            }
        ))

        setContentView(root)
        runBtCtlRaw("-- devices", "Checking BlueZ devices...")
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

    private fun withMac(block: (String) -> Unit) {
        val mac = macEt.text.toString().trim()
        if (mac.isEmpty()) {
            GuiUi.appendLog(logSv, logTv, "[!] Enter a Target BD_ADDR first.\n")
            return
        }
        block(mac)
    }

    private fun runBtCtlRaw(args: String, banner: String) {
        activeProc?.stop()
        GuiUi.appendLog(logSv, logTv, "\n[*] $banner\n")
        val cmd = "timeout 18 bluetoothctl $args 2>&1"
        activeProc = GuiShell.startRootStream(
            GuiShell.chrootCmd(cmd),
            onChunk = { GuiUi.appendLog(logSv, logTv, it) },
            onExit = { rc -> GuiUi.appendLog(logSv, logTv, "\n[*] Done (rc=$rc).\n") }
        )
    }

    private fun runBtCtl(subCmd: String, banner: String) {
        activeProc?.stop()
        GuiUi.appendLog(logSv, logTv, "\n[*] $banner\n")
        val mac = macEt.text.toString().trim()
        val ensureDisc = if (mac.isNotEmpty()) {
            "if ! bluetoothctl -- info ${GuiShell.shellQuote(mac)} 2>/dev/null | grep -qE 'Name:|Alias:|Paired:'; then echo '[*] Discovering $mac in BlueZ (5s)...'; bluetoothctl --timeout 5 scan on >/dev/null 2>&1; fi; "
        } else ""
        val cmd = "${ensureDisc}timeout 15 bluetoothctl -- $subCmd 2>&1 || printf '%s\\n' ${GuiShell.shellQuote(subCmd)} | timeout 15 bluetoothctl 2>&1"
        activeProc = GuiShell.startRootStream(
            GuiShell.chrootCmd(cmd),
            onChunk = { GuiUi.appendLog(logSv, logTv, it) },
            onExit = { rc -> GuiUi.appendLog(logSv, logTv, "\n[*] Done (rc=$rc).\n") }
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        activeProc?.stop()
    }
}
