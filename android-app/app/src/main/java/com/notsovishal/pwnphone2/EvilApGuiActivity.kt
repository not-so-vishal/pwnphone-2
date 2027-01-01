package com.notsovishal.pwnphone2

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.google.android.material.button.MaterialButton

class EvilApGuiActivity : AppCompatActivity() {

    private lateinit var ssidEt: EditText
    private lateinit var channelEt: EditText
    private lateinit var uplinkGroup: RadioGroup
    private lateinit var startBtn: MaterialButton
    private lateinit var statusTv: TextView
    private lateinit var logSv: ScrollView
    private lateinit var logTv: TextView
    private var activeProc: GuiShell.ProcessHandle? = null
    private var isRunning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0F14"))
        }
        GuiUi.applyEdgeToEdgeInsets(root, this)

        root.addView(GuiUi.topBar(this, "EvilAP (SoftAP + DHCP)", "Stop + Restore") {
            stopEvilAp()
        })

        // Config card
        val cfg = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GuiUi.cardBg(this@EvilApGuiActivity)
            setPadding(GuiUi.dp(this@EvilApGuiActivity, 12), GuiUi.dp(this@EvilApGuiActivity, 10), GuiUi.dp(this@EvilApGuiActivity, 12), GuiUi.dp(this@EvilApGuiActivity, 10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = GuiUi.dp(this@EvilApGuiActivity, 10) }
        }

        val inputRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        ssidEt = EditText(this).apply {
            hint = "SSID (Public_Wireless)"
            setText("Public_Wireless")
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f)
        }
        channelEt = EditText(this).apply {
            hint = "Ch (1-11)"
            setText("6")
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { leftMargin = GuiUi.dp(this@EvilApGuiActivity, 8) }
        }
        inputRow.addView(ssidEt)
        inputRow.addView(channelEt)
        cfg.addView(inputRow)

        cfg.addView(TextView(this).apply {
            text = "Upstream Internet Uplink:"
            textSize = 11.5f
            setTextColor(Color.parseColor("#8B949E"))
            setPadding(0, GuiUi.dp(this@EvilApGuiActivity, 6), 0, GuiUi.dp(this@EvilApGuiActivity, 2))
        })

        uplinkGroup = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            val rbNone = RadioButton(this@EvilApGuiActivity).apply {
                id = 3
                text = "Offline (No NAT)"
                setTextColor(Color.WHITE)
                isChecked = true
            }
            val rbCell = RadioButton(this@EvilApGuiActivity).apply {
                id = 1
                text = "Cellular"
                setTextColor(Color.WHITE)
            }
            val rbEth = RadioButton(this@EvilApGuiActivity).apply {
                id = 2
                text = "USB Eth"
                setTextColor(Color.WHITE)
            }
            addView(rbNone)
            addView(rbCell)
            addView(rbEth)
        }
        cfg.addView(uplinkGroup)
        root.addView(cfg)

        statusTv = TextView(this).apply {
            text = "Status: Idle (Gateway 192.168.7.1 • DHCP .100-.200)"
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#00B0FF"))
            setPadding(0, 0, 0, GuiUi.dp(this@EvilApGuiActivity, 8))
        }
        root.addView(statusTv)

        startBtn = MaterialButton(this).apply {
            text = "Start EvilAP"
            setBackgroundColor(Color.parseColor("#00897B"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = GuiUi.dp(this@EvilApGuiActivity, 8) }
            setOnClickListener {
                if (isRunning) stopEvilAp() else startEvilAp()
            }
        }
        root.addView(startBtn)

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
    }

    private fun startEvilAp() {
        val ssid = ssidEt.text.toString().trim().ifEmpty { "Public_Wireless" }
        val ch = channelEt.text.toString().trim().toIntOrNull()?.coerceIn(1, 11) ?: 6
        val uplink = when (uplinkGroup.checkedRadioButtonId) {
            1 -> "1"
            2 -> "2"
            else -> "3"
        }

        isRunning = true
        startBtn.text = "Stop EvilAP & Restore Wi-Fi"
        startBtn.setBackgroundColor(Color.parseColor("#D32F2F"))
        statusTv.text = "Status: Starting AP '$ssid' on ch $ch..."
        GuiUi.appendLog(logSv, logTv, "\n[*] Starting EvilAP (SSID=$ssid, ch=$ch)...\n")

        val handle = GuiShell.startRootStream(
            GuiShell.chrootCmd("/opt/pwnphone2/scripts/wifi-evilap.sh"),
            onChunk = { GuiUi.appendLog(logSv, logTv, it) },
            onExit = { rc ->
                isRunning = false
                startBtn.text = "Start EvilAP"
                startBtn.setBackgroundColor(Color.parseColor("#00897B"))
                statusTv.text = "Status: Stopped (rc=$rc) — Android Wi-Fi restored"
                GuiUi.appendLog(logSv, logTv, "\n[*] EvilAP stopped (rc=$rc).\n")
            }
        )
        activeProc = handle
        handle.sendLine(uplink)
        handle.sendLine(ssid)
        handle.sendLine(ch.toString())
    }

    private fun stopEvilAp() {
        GuiUi.appendLog(logSv, logTv, "\n[!] Stopping EvilAP and restoring Wi-Fi...\n")
        activeProc?.sendLine("q")
        GuiShell.runRootCapture(ToolCatalog.buildEmergencyStopCommand()) { _, out ->
            GuiUi.appendLog(logSv, logTv, out + "\n")
            isRunning = false
            startBtn.text = "Start EvilAP"
            startBtn.setBackgroundColor(Color.parseColor("#00897B"))
            statusTv.text = "Status: Idle — Wi-Fi restored"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isRunning) activeProc?.stop()
    }
}
