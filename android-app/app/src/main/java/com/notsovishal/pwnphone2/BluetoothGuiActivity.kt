package com.notsovishal.pwnphone2

import android.content.Intent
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
    private lateinit var devHeader: TextView
    private lateinit var devScroll: ScrollView
    private lateinit var devicesBox: LinearLayout
    private lateinit var macEt: EditText
    private lateinit var logSv: ScrollView
    private lateinit var logTv: TextView
    private var activeProc: GuiShell.ProcessHandle? = null
    private var deviceCount = 0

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
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#00B0FF"))
            background = GuiUi.cardBg(this@BluetoothGuiActivity)
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 12), GuiUi.dp(this@BluetoothGuiActivity, 8), GuiUi.dp(this@BluetoothGuiActivity, 12), GuiUi.dp(this@BluetoothGuiActivity, 8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = GuiUi.dp(this@BluetoothGuiActivity, 8) }
        }
        root.addView(statusTv)

        // Radio control buttons (2x2)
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
        row2.addView(actionBtn("Adapter Info", "#37474F") {
            runAction("hciconfig -a; bt-adapter -i 2>/dev/null || true", "Reading hci0 adapter info...")
        })
        root.addView(row2)

        // Target MAC input + Clear
        val macRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@BluetoothGuiActivity, 8) }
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
        macRow.addView(macEt)
        macRow.addView(MaterialButton(this).apply {
            text = "List"
            textSize = 11.5f
            minimumWidth = 0
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 4), GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 4))
            setOnClickListener { toggleDeviceList() }
        })
        root.addView(macRow)

        // Collapsible Discovered Devices list (auto-closes when a MAC is selected)
        devHeader = TextView(this).apply {
            text = "▸ Discovered Devices (0) — tap to expand"
            textSize = 11.5f
            setTextColor(Color.parseColor("#8B949E"))
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 2), GuiUi.dp(this@BluetoothGuiActivity, 6), 0, GuiUi.dp(this@BluetoothGuiActivity, 4))
            setOnClickListener { toggleDeviceList() }
        }
        root.addView(devHeader)

        devicesBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GuiUi.cardBg(this@BluetoothGuiActivity)
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 8), GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 8))
        }
        devScroll = ScrollView(this).apply {
            visibility = View.GONE
            addView(devicesBox)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                GuiUi.dp(this@BluetoothGuiActivity, 130)
            ).apply { bottomMargin = GuiUi.dp(this@BluetoothGuiActivity, 6) }
        }
        root.addView(devScroll)
        showPlaceholderDevice("Run 'Scan BLE+Classic' to discover nearby devices.")

        // Target & Survey BT Tools (2 rows of 3)
        val btToolsRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@BluetoothGuiActivity, 4) }
        }
        btToolsRow1.addView(actionBtn("L2Ping", "#00897B") {
            withTargetMac { mac ->
                runAction("l2ping -c 5 ${GuiShell.shellQuote(mac)}", "Pinging $mac...")
            }
        })
        btToolsRow1.addView(actionBtn("SDP Browse", "#1565C0") {
            withTargetMac { mac ->
                runAction("sdptool browse ${GuiShell.shellQuote(mac)}", "Browsing SDP services on $mac...")
            }
        })
        btToolsRow1.addView(actionBtn("BT Info", "#283593") {
            withTargetMac { mac ->
                runAction("hcitool info ${GuiShell.shellQuote(mac)} && hcitool name ${GuiShell.shellQuote(mac)}", "Querying info/name for $mac...")
            }
        })
        root.addView(btToolsRow1)

        val btToolsRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@BluetoothGuiActivity, 6) }
        }
        btToolsRow2.addView(actionBtn("Spoof MAC", "#6A1B9A") {
            withTargetMac { mac ->
                runAction("spooftooph -i hci0 -a ${GuiShell.shellQuote(mac)}", "Spoofing hci0 to $mac...")
            }
        })
        btToolsRow2.addView(actionBtn("Bluelog", "#EF6C00") {
            runAction("mkdir -p /opt/pwnphone2/captures && bluelog -i hci0 -o /opt/pwnphone2/captures/bluelog-\$(date +%s).log", "Running Bluelog passive survey (tap BT Off or Stop to end)...")
        })
        btToolsRow2.addView(actionBtn("bluetoothctl", "#455A64") {
            val intent = Intent(this, ConsoleActivity::class.java).apply {
                putExtra(ConsoleActivity.EXTRA_TOOL_ID, "kali_shell")
            }
            startActivity(intent)
        })
        root.addView(btToolsRow2)

        // Live log drawer
        val (sv, tv) = GuiUi.logBox(this)
        logSv = sv
        logTv = tv
        logSv.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ).apply { topMargin = GuiUi.dp(this@BluetoothGuiActivity, 8) }
        root.addView(logSv)

        setContentView(root)
        refreshStatus()
    }

    private fun withTargetMac(block: (String) -> Unit) {
        val mac = macEt.text.toString().trim()
        if (mac.isEmpty()) {
            log("[!] Enter a target MAC or scan & pick a device first.\n")
            if (deviceCount > 0 && devScroll.visibility != View.VISIBLE) {
                setDeviceListOpen(true)
            }
            return
        }
        block(mac)
    }

    private fun toggleDeviceList() {
        setDeviceListOpen(devScroll.visibility != View.VISIBLE)
    }

    private fun setDeviceListOpen(open: Boolean) {
        devScroll.visibility = if (open) View.VISIBLE else View.GONE
        val arrow = if (open) "▾" else "▸"
        val selected = macEt.text.toString().trim()
        devHeader.text = if (selected.isNotEmpty() && !open) {
            "$arrow Selected: $selected ($deviceCount found — tap to change)"
        } else {
            "$arrow Discovered Devices ($deviceCount) — tap a row to select"
        }
    }

    private fun actionBtn(label: String, hexColor: String, onClick: () -> Unit): MaterialButton {
        return MaterialButton(this).apply {
            text = label
            textSize = 11.5f
            minimumWidth = 0
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 6), GuiUi.dp(this@BluetoothGuiActivity, 6), GuiUi.dp(this@BluetoothGuiActivity, 6), GuiUi.dp(this@BluetoothGuiActivity, 6))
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
        deviceCount = 0
        output.lineSequence().forEach { line ->
            val m = macRegex.find(line.trim())
            if (m != null) {
                val mac = m.groupValues[1]
                val info = m.groupValues[2].trim()
                deviceCount++
                val row = TextView(this).apply {
                    text = "$mac  $info"
                    textSize = 11.5f
                    typeface = Typeface.MONOSPACE
                    setTextColor(Color.parseColor("#E6EDF3"))
                    setPadding(GuiUi.dp(this@BluetoothGuiActivity, 4), GuiUi.dp(this@BluetoothGuiActivity, 6), GuiUi.dp(this@BluetoothGuiActivity, 4), GuiUi.dp(this@BluetoothGuiActivity, 6))
                    setOnClickListener {
                        macEt.setText(mac)
                        setDeviceListOpen(false)
                        log("[+] Selected target MAC: $mac ($info)\n")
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
        if (deviceCount == 0) {
            showPlaceholderDevice("No devices found in last scan.")
            setDeviceListOpen(false)
        } else {
            setDeviceListOpen(true)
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
