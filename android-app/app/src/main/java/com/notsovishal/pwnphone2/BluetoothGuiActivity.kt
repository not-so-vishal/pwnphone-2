package com.notsovishal.pwnphone2

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

class BluetoothGuiActivity : AppCompatActivity() {

    private lateinit var statusTv: TextView
    private lateinit var devHeader: TextView
    private lateinit var devScroll: ScrollView
    private lateinit var devicesBox: LinearLayout
    private lateinit var macEt: EditText
    private lateinit var logSv: ScrollView
    private lateinit var logTv: TextView
    private lateinit var reconBox: LinearLayout
    private lateinit var attackBox: LinearLayout
    private lateinit var topBtBtn: MaterialButton
    private lateinit var scanBtn: MaterialButton
    private lateinit var showBleCb: CheckBox
    private var activeProc: GuiShell.ProcessHandle? = null
    private var deviceCount = 0
    private var lastScanOutput = ""
    private var kaliBtActive = false
    private var isScanning = false
    private var scanSeconds = 10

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
            "Bluetooth (WCN3990)",
            "BT: Normal",
            onClear = { logTv.text = "" },
            onActionBtnCreated = { btn ->
                topBtBtn = btn
                topBtBtn.setBackgroundColor(Color.parseColor("#1976D2"))
            },
            onAction = {
                activeProc?.stop()
                if (kaliBtActive) {
                    runAction("bt-off", "Stopping Kali BT & restoring Android Bluetooth...")
                } else {
                    runAction("bt-on", "Starting Kali WCN3990 hci0...")
                }
            }
        ))

        // Compact status card
        statusTv = TextView(this).apply {
            text = "Checking hci0 & Android BT..."
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#00B0FF"))
            background = GuiUi.cardBg(this@BluetoothGuiActivity)
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 8), GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = GuiUi.dp(this@BluetoothGuiActivity, 8) }
        }
        root.addView(statusTv)

        // Main log output in the middle
        val (sv, tv) = GuiUi.logBox(this)
        logSv = sv
        logTv = tv
        logSv.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ).apply { bottomMargin = GuiUi.dp(this@BluetoothGuiActivity, 6) }
        root.addView(logSv)

        // Collapsible discovered devices list + Show BLE filter
        val devHeaderRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        devHeader = TextView(this).apply {
            text = "▸ Discovered Devices (0) — tap to expand"
            textSize = 11.5f
            setTextColor(Color.parseColor("#8B949E"))
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 2), GuiUi.dp(this@BluetoothGuiActivity, 2), 0, GuiUi.dp(this@BluetoothGuiActivity, 4))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { toggleDeviceList() }
        }
        devHeaderRow.addView(devHeader)
        showBleCb = CheckBox(this).apply {
            text = "Show BLE"
            textSize = 11f
            setTextColor(Color.parseColor("#8B949E"))
            isChecked = false
            setOnCheckedChangeListener { _, _ ->
                if (lastScanOutput.isNotEmpty()) {
                    parseAndPopulateDevices(lastScanOutput)
                }
            }
        }
        devHeaderRow.addView(showBleCb)
        root.addView(devHeaderRow)

        devicesBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GuiUi.cardBg(this@BluetoothGuiActivity)
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 6), GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 6))
        }
        devScroll = ScrollView(this).apply {
            visibility = View.GONE
            addView(devicesBox)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                GuiUi.dp(this@BluetoothGuiActivity, 115)
            ).apply { bottomMargin = GuiUi.dp(this@BluetoothGuiActivity, 6) }
        }
        root.addView(devScroll)
        showPlaceholderDevice("Run 'Scan 8s' to discover nearby devices.")

        // Target MAC input + List + Stop Cmd
        val macRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        macEt = EditText(this).apply {
            hint = "Target BD_ADDR (XX:XX:XX:XX:XX:XX)"
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        macRow.addView(macEt)
        macRow.addView(MaterialButton(this).apply {
            text = "List"
            textSize = 11f
            minimumWidth = 0
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 4), GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 4))
            setOnClickListener { toggleDeviceList() }
        })
        macRow.addView(MaterialButton(this).apply {
            text = "Stop"
            textSize = 11f
            minimumWidth = 0
            setBackgroundColor(Color.parseColor("#D84315"))
            setTextColor(Color.WHITE)
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 4), GuiUi.dp(this@BluetoothGuiActivity, 10), GuiUi.dp(this@BluetoothGuiActivity, 4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { leftMargin = GuiUi.dp(this@BluetoothGuiActivity, 4) }
            setOnClickListener { stopActiveTool() }
        })
        root.addView(macRow)

        // Mode tabs: Recon & Info | Sniff & Attack
        val tabGroup = ChipGroup(this).apply {
            isSingleSelection = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@BluetoothGuiActivity, 2) }
        }
        val reconChip = Chip(this).apply {
            text = "Recon & Info"
            isCheckable = true
            isChecked = true
            setOnClickListener { showTab(recon = true) }
        }
        val attackChip = Chip(this).apply {
            text = "Sniff & Attack"
            isCheckable = true
            setOnClickListener { showTab(recon = false) }
        }
        tabGroup.addView(reconChip)
        tabGroup.addView(attackChip)
        root.addView(tabGroup)

        // Tab 1: Recon & Info
        reconBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val reconRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@BluetoothGuiActivity, 5) }
        }
        reconRow1.addView(actionBtn("BT On", "#00897B") { runAction("bt-on", "Starting WCN3990 hci0...") })
        scanBtn = actionBtn("Scan (10s)", "#1976D2") {
            if (isScanning) stopScan() else runScan(scanSeconds)
        }.apply {
            setOnLongClickListener {
                AlertDialog.Builder(this@BluetoothGuiActivity)
                    .setTitle("Bluetooth Scan")
                    .setMessage("Scans for nearby Classic BT + BLE devices and populates the Discovered Devices list.\n\nUsage: Tap to start/stop scan (currently ${if (scanSeconds == 0) "continuous" else "${scanSeconds}s"}). Tap 'Set Timer' to customize scan duration.")
                    .setPositiveButton("OK", null)
                    .setNeutralButton("Set Timer...") { _, _ -> showScanTimerDialog() }
                    .show()
                true
            }
        }
        reconRow1.addView(scanBtn)
        reconRow1.addView(actionBtn("Auto-Start", "#455A64") { runAction("bt-auto", "Toggling lazy auto-start...") })
        reconBox.addView(reconRow1)
        reconBox.addView(btnRow(
            "L2Ping" to "#00897B" to { withTargetMac { mac -> runAction("l2ping -c 5 ${GuiShell.shellQuote(mac)}", "Pinging $mac...") } },
            "SDP Browse" to "#1565C0" to { withTargetMac { mac -> runAction("sdptool browse ${GuiShell.shellQuote(mac)}", "Browsing SDP on $mac...") } },
            "BT Info" to "#283593" to { withTargetMac { mac -> runAction("hcitool info ${GuiShell.shellQuote(mac)} && hcitool name ${GuiShell.shellQuote(mac)}", "Querying $mac...") } }
        ))
        reconBox.addView(btnRow(
            "Adapter Info" to "#37474F" to { runAction("hciconfig -a; btmgmt info 2>/dev/null || true", "Reading hci0 info...") },
            "RFCOMM Scan" to "#00695C" to { withTargetMac { mac -> runAction("python3 /opt/pwnphone2/scripts/bt-rfcomm-scan.py ${GuiShell.shellQuote(mac)}", "Probing RFCOMM channels 1-30 on $mac...") } },
            "BLE Recon" to "#0277BD" to { runAction("timeout 12 bettercap -no-colors -eval 'ble.recon on; sleep 10; ble.show; quit'", "Running 10s Bettercap BLE recon...") }
        ))
        root.addView(reconBox)

        // Tab 2: Sniff & Attack
        attackBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        attackBox.addView(btnRow(
            "btmon Sniff" to "#00838F" to { runAction("command -v bt-on >/dev/null && [ ! -e /sys/class/bluetooth/hci0 ] && bt-on >/dev/null 2>&1 || true; stdbuf -oL -eL btmon", "Sniffing live HCI frames on hci0 (tap Stop to end)...") },
            "Bluelog" to "#EF6C00" to { runAction("bluelog -k 2>/dev/null || true; rm -f /tmp/bluelog.pid; mkdir -p /opt/pwnphone2/captures && bluelog -i hci0 -o /opt/pwnphone2/captures/bluelog-\$(date +%s).log", "Running Bluelog passive survey...") },
            "Hidden Scan" to "#4E342E" to { runAction("timeout 20 fang -r 00:00:00:00:00:00-FF:FF:FF:FF:FF:FF 2>&1 || fang -h", "Scanning hidden Classic BT (fang)...") }
        ))
        attackBox.addView(btnRow(
            "Spoof MAC" to "#6A1B9A" to { withTargetMac { mac -> runAction("spooftooph -i hci0 -a ${GuiShell.shellQuote(mac)}", "Spoofing hci0 to $mac...") } },
            "Random MAC" to "#7B1FA2" to { runAction("spooftooph -i hci0 -r", "Randomizing hci0 BD_ADDR...") },
            "L2CAP DoS" to "#C62828" to { withTargetMac { mac -> runAction("timeout 15 sh /usr/local/lib/nh-internal-bt/bt-dos.sh ${GuiShell.shellQuote(mac)}", "Running 15s L2CAP flood on $mac...") } }
        ))
        attackBox.addView(btnRow(
            "L2Test" to "#2E7D32" to { withTargetMac { mac -> runAction("timeout 8 l2test -n -P 1 ${GuiShell.shellQuote(mac)}", "Testing L2CAP SDP (PSM 1) link to $mac...") } },
            "HFP Control" to "#AD1457" to { withTargetMac { mac -> showHfpControlDialog(mac) } },
            "bluetoothctl" to "#455A64" to {
                startActivity(Intent(this, BluetoothctlGuiActivity::class.java).apply {
                    putExtra(BluetoothctlGuiActivity.EXTRA_MAC, macEt.text.toString().trim())
                })
            }
        ))
        root.addView(attackBox)

        setContentView(root)
        refreshStatus()
    }

    private fun showTab(recon: Boolean) {
        reconBox.visibility = if (recon) View.VISIBLE else View.GONE
        attackBox.visibility = if (recon) View.GONE else View.VISIBLE
    }

    private fun btnRow(vararg items: Pair<Pair<String, String>, () -> Unit>): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@BluetoothGuiActivity, 5) }
        }
        items.forEach { (meta, action) ->
            row.addView(actionBtn(meta.first, meta.second, action))
        }
        return row
    }

    private fun withTargetMac(block: (String) -> Unit) {
        val mac = macEt.text.toString().trim()
        if (mac.isEmpty()) {
            log("[!] Enter a target MAC or scan & pick a device first.\n")
            if (deviceCount > 0 && devScroll.visibility != View.VISIBLE) setDeviceListOpen(true)
            return
        }
        block(mac)
    }

    private fun toggleDeviceList() = setDeviceListOpen(devScroll.visibility != View.VISIBLE)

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
            textSize = 11f
            minimumWidth = 0
            setPadding(GuiUi.dp(this@BluetoothGuiActivity, 4), GuiUi.dp(this@BluetoothGuiActivity, 6), GuiUi.dp(this@BluetoothGuiActivity, 4), GuiUi.dp(this@BluetoothGuiActivity, 6))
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
            kaliBtActive = clean.contains("hci0: UP") || clean.contains("hci0: UP RUNNING")
            if (kaliBtActive) {
                topBtBtn.text = "BT Off (hci0)"
                topBtBtn.setBackgroundColor(Color.parseColor("#C62828"))
            } else {
                topBtBtn.text = "BT: Normal"
                topBtBtn.setBackgroundColor(Color.parseColor("#1976D2"))
            }
        }
    }

    private fun showHfpControlDialog(mac: String) {
        val options = arrayOf(
            "Check Device Capabilities (Plain English)",
            "Test Ring / Call Alert (3 sec)",
            "Set Speaker Volume: Max (15/15)",
            "Set Speaker Volume: Medium (8/15)",
            "Set Speaker Volume: Mute (0/15)"
        )
        AlertDialog.Builder(this)
            .setTitle("HFP Control ($mac)")
            .setItems(options) { _, which ->
                val qmac = GuiShell.shellQuote(mac)
                when (which) {
                    0 -> runAction("python3 /opt/pwnphone2/scripts/bt-hfp-probe.py $qmac", "Checking HFP capabilities on $mac...")
                    1 -> runAction("python3 /opt/pwnphone2/scripts/bt-hfp-probe.py $qmac --ring 3", "Sending 3s Ring Alert to $mac...")
                    2 -> runAction("python3 /opt/pwnphone2/scripts/bt-hfp-probe.py $qmac --vol 15", "Setting volume 15/15 on $mac...")
                    3 -> runAction("python3 /opt/pwnphone2/scripts/bt-hfp-probe.py $qmac --vol 8", "Setting volume 8/15 on $mac...")
                    4 -> runAction("python3 /opt/pwnphone2/scripts/bt-hfp-probe.py $qmac --vol 0", "Setting volume 0/15 on $mac...")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun stopActiveTool() {
        activeProc?.stop()
        if (isScanning) {
            stopScan()
            return
        }
        GuiShell.runRootCapture("chroot /data/local/nhsystem/kali-arm64 /usr/local/sbin/bluelog -k >/dev/null 2>&1 || true; pkill -x btmon 2>/dev/null; pkill -x bluelog 2>/dev/null; pkill -x bettercap 2>/dev/null; pkill -x l2ping 2>/dev/null; pkill -x fang 2>/dev/null; rm -f /data/local/nhsystem/kali-arm64/tmp/bluelog.pid || true") { _, _ ->
            log("\n[*] Active BT command stopped.\n")
            refreshStatus()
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

    private fun showScanTimerDialog() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(scanSeconds.toString())
            hint = "Seconds (0 = until Stop Scan)"
        }
        AlertDialog.Builder(this)
            .setTitle("Scan Timer (seconds)")
            .setMessage("Enter scan duration in seconds (default 10s, or 0 for continuous until Stop):")
            .setView(input)
            .setPositiveButton("Save & Scan") { _, _ ->
                val v = input.text.toString().trim().toIntOrNull()
                if (v != null && v >= 0) {
                    scanSeconds = v
                    updateScanBtnLabel()
                    if (!isScanning) runScan(scanSeconds)
                }
            }
            .setNeutralButton("Save Only") { _, _ ->
                val v = input.text.toString().trim().toIntOrNull()
                if (v != null && v >= 0) {
                    scanSeconds = v
                    updateScanBtnLabel()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateScanBtnLabel() {
        if (isScanning) {
            scanBtn.text = "Stop Scan"
            scanBtn.setBackgroundColor(Color.parseColor("#D84315"))
        } else {
            scanBtn.text = if (scanSeconds == 0) "Scan (∞)" else "Scan (${scanSeconds}s)"
            scanBtn.setBackgroundColor(Color.parseColor("#1976D2"))
        }
    }

    private fun stopScan() {
        log("\n[!] Stopping Bluetooth scan...\n")
        activeProc?.stop()
        GuiShell.runRootCapture("pkill -f nh-bt-scan 2>/dev/null; pkill -f 'hcitool' 2>/dev/null; pkill -f 'bluetoothctl' 2>/dev/null || true") { _, _ ->
            isScanning = false
            updateScanBtnLabel()
            refreshStatus()
        }
    }

    private fun runScan(secs: Int) {
        activeProc?.stop()
        val effectiveSecs = if (secs <= 0) 300 else secs
        val label = if (secs <= 0) "continuous (tap Stop Scan anytime)" else "${secs}s (tap again to stop)"
        log("\n[*] Scanning BLE + Classic ($label)...\n")
        isScanning = true
        updateScanBtnLabel()
        val collected = StringBuilder()
        activeProc = GuiShell.startRootStream(
            GuiShell.chrootCmd("bt-scan $effectiveSecs"),
            onChunk = { chunk ->
                collected.append(chunk)
                log(chunk)
            },
            onExit = { rc ->
                isScanning = false
                updateScanBtnLabel()
                log("[*] Scan finished (rc=$rc).\n")
                lastScanOutput = collected.toString()
                parseAndPopulateDevices(lastScanOutput)
                refreshStatus()
            }
        )
    }

    private fun parseAndPopulateDevices(output: String) {
        devicesBox.removeAllViews()
        val macRegex = Regex("([0-9A-Fa-f]{2}(?::[0-9A-Fa-f]{2}){5})\\s+(.*)")
        val showBle = showBleCb.isChecked
        val seen = LinkedHashMap<String, String>()
        var inBleSection = false
        output.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("--- BLE devices", ignoreCase = true)) {
                inBleSection = true
                return@forEach
            }
            if (line.startsWith("--- Classic devices", ignoreCase = true)) {
                inBleSection = false
                return@forEach
            }
            val m = macRegex.find(line)
            if (m != null) {
                val mac = m.groupValues[1].uppercase()
                val info = m.groupValues[2].trim()
                val isBleClutter = inBleSection ||
                    info.contains("(Random)", true) ||
                    info.contains("(Public)", true) ||
                    info.contains("[LE]", true) ||
                    info.contains("BLE", true) ||
                    info.contains("(unknown)", true) ||
                    info.isBlank()
                if (showBle || !isBleClutter) {
                    val prev = seen[mac]
                    if (prev == null || (prev.contains("unknown", true) && !info.contains("unknown", true))) {
                        seen[mac] = info
                    }
                }
            }
        }
        deviceCount = seen.size
        seen.forEach { (mac, info) ->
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
        if (deviceCount == 0) {
            showPlaceholderDevice(if (showBle) "No devices found in last scan." else "No Classic named devices found (check 'Show BLE' for LE/unnamed).")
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
