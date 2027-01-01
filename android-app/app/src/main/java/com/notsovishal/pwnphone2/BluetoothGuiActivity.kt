package com.notsovishal.pwnphone2

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.google.android.material.button.MaterialButton

class BluetoothGuiActivity : AppCompatActivity() {

    private lateinit var statusTv: TextView
    private lateinit var devicesBox: LinearLayout
    private lateinit var macEt: EditText
    private lateinit var logSv: ScrollView
    private lateinit var logTv: TextView
    private var activeProc: GuiShell.ProcessHandle? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0F14"))
        }
        GuiUi.applyEdgeToEdgeInsets(root, this)

        root.addView(GuiUi.topBar(this, "Bluetooth (WCN3990)", "BT Off") {
            runAction("bt-off", "Stopping Kali BT & restoring Android Bluetooth...")
        })

        // Status card
        statusTv = TextView(this).apply {
            text = "Checking hci0 & Android BT..."
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#00B0FF"))
            background = GuiUi.cardBg(this@BluetoothGuiActivity)
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 12), GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 12), GuiUi.dp(this@BluetoothGuiActivity, 10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = GuiUi.dp(this@BluetoothGuiActivity, 10) }
        }
        root.addView(statusTv)

        // Primary action grid (2 rows x 2 buttons)
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(actionBtn("BT On (hci0)", "#00897B") {
            runAction("bt-on", "Starting WCN3990 hci0...")
        })
        row1.addView(actionBtn("Scan BLE+Classic", "#1976D2") {
            runScan()
        })
        root.addView(row1)

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@BluetoothGuiActivity, 6) }
        }
        row2.addView(actionBtn("Toggle Auto-Start", "#455A64") {
            runAction("bt-auto", "Toggling lazy auto-start...")
        })
        row2.addView(actionBtn("Refresh Status", "#37474F") {
            refreshStatus()
        })
        root.addView(row2)

        // Target MAC + L2ping / Bluelog
        val macRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@BluetoothGuiActivity, 10) }
        }
        macEt = EditText(this).apply {
            hint = "Target BD_ADDR (XX:XX:XX:XX:XX:XX)"
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            typeface = Typeface.MONOSPACE
            textSize = 12.5f
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val pingBtn = MaterialButton(this).apply {
            text = "L2Ping"
            textSize = 12f
            setOnClickListener {
                val mac = macEt.text.toString().trim()
                if (mac.isEmpty()) {
                    log("[!] Enter or tap a device MAC first.\n")
                } else {
                    runAction("l2ping -c 5 ${GuiShell.shellQuote(mac)}", "Pinging $mac...")
                }
            }
        }
        macRow.addView(macEt)
        macRow.addView(pingBtn)
        root.addView(macRow)

        // Discovered devices list (clickable to fill MAC)
        val devHeader = TextView(this).apply {
            text = "Discovered Devices (tap any row to select MAC)"
            textSize = 11.5f
            setTextColor(Color.parseColor("#8B949E"))
            setPadding(0, GuiUi.dp(this@BluetoothGuiActivity, 8), 0, GuiUi.dp(this@BluetoothGuiActivity, 4))
        }
        root.addView(devHeader)

        devicesBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GuiUi.cardBg(this@BluetoothGuiActivity)
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 8), GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 8))
        }
        val devScroll = ScrollView(this).apply {
            addView(devicesBox)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                GuiUi.dp(this@BluetoothGuiActivity, 130)
            ).apply { bottomMargin = GuiUi.dp(this@BluetoothGuiActivity, 8) }
        }
        root.addView(devScroll)
        showPlaceholderDevice("Run 'Scan BLE+Classic' to discover nearby devices.")

        // Live log drawer
        val (sv, tv) = GuiUi.logBox(this)
        logSv = sv
        logTv = tv
        logSv.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        )
        root.addView(logSv)

        setContentView(root)
        refreshStatus()
    }

    private fun actionBtn(label: String, hexColor: String, onClick: () -> Unit): MaterialButton {
        return MaterialButton(this).apply {
            text = label
            textSize = 12f
            setBackgroundColor(Color.parseColor(hexColor))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(GuiUi.dp(this@BluetoothGuiActivity, 3), 0, GuiUi.dp(this@BluetoothGuiActivity, 3), 0)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun refreshStatus() {
        GuiShell.runRootCapture(GuiShell.chrootCmd("bt-status")) { _, out ->
            val clean = out.trim().ifEmpty { "bt-status unavailable" }
            statusTv.text = clean
        }
    }

    private fun runAction(cmd: String, banner: String) {
        activeProc?.stop()
        log("\n[*] $banner\n")
        activeProc = GuiShell.startRootStream(
            GuiShell.chrootCmd(cmd),
            onChunk = { log(it) },
            onExit = { rc ->
                log("[*] Done (rc=$rc).\n")
                refreshStatus()
            }
        )
    }

    private fun runScan() {
        activeProc?.stop()
        log("\n[*] Scanning BLE + Classic (8s)...\n")
        val collected = StringBuilder()
        activeProc = GuiShell.startRootStream(
            GuiShell.chrootCmd("bt-scan 8"),
            onChunk = { chunk ->
                collected.append(chunk)
                log(chunk)
            },
            onExit = { rc ->
                log("[*] Scan finished (rc=$rc).\n")
                parseAndPopulateDevices(collected.toString())
                refreshStatus()
            }
        )
    }

    private fun parseAndPopulateDevices(output: String) {
        devicesBox.removeAllViews()
        val macRegex = Regex("([0-9A-Fa-f]{2}(?::[0-9A-Fa-f]{2}){5})\\s+(.*)")
        var count = 0
        output.lineSequence().forEach { line ->
            val m = macRegex.find(line.trim())
            if (m != null) {
                val mac = m.groupValues[1]
                val info = m.groupValues[2].trim()
                count++
                val row = TextView(this).apply {
                    text = "$mac  $info"
                    textSize = 11.5f
                    typeface = Typeface.MONOSPACE
                    setTextColor(Color.parseColor("#E6EDF3"))
                    setPadding(GuiUi.dp(this@BluetoothGuiActivity, 4), GuiUi.dp(this@BluetoothGuiActivity, 6), GuiUi.dp(this@BluetoothGuiActivity, 4), GuiUi.dp(this@BluetoothGuiActivity, 6))
                    setOnClickListener {
                        macEt.setText(mac)
                        log("[+] Selected target MAC: $mac\n")
                    }
                }
                val div = View(this).apply {
                    setBackgroundColor(Color.parseColor("#243040"))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
                }
                devicesBox.addView(row)
                devicesBox.addView(div)
            }
        }
        if (count == 0) {
            showPlaceholderDevice("No devices parsed in last scan.")
        }
    }

    private fun showPlaceholderDevice(msg: String) {
        devicesBox.removeAllViews()
        devicesBox.addView(TextView(this).apply {
            text = msg
            textSize = 11.5f
            setTextColor(Color.parseColor("#8B949E"))
        })
    }

    private fun log(msg: String) = GuiUi.appendLog(logSv, logTv, msg)

    override fun onDestroy() {
        super.onDestroy()
        activeProc?.stop()
    }
}
