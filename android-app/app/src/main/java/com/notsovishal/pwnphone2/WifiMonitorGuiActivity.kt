package com.notsovishal.pwnphone2

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.google.android.material.button.MaterialButton

class WifiMonitorGuiActivity : AppCompatActivity() {

    private lateinit var infoTv: TextView
    private lateinit var chEt: EditText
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

        root.addView(GuiUi.topBar(
            this,
            "Wi-Fi Monitor (wlan0)",
            "Restore Wi-Fi",
            onClear = { logTv.text = "" },
            onAction = { runCmd("airmon-ng stop wlan0", "Disabling monitor mode & restoring Wi-Fi...") }
        ))

        infoTv = TextView(this).apply {
            text = "Reading wlan0 state..."
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#00B0FF"))
            background = GuiUi.cardBg(this@WifiMonitorGuiActivity)
            setPadding(GuiUi.dp(this@WifiMonitorGuiActivity, 10), GuiUi.dp(this@WifiMonitorGuiActivity, 8), GuiUi.dp(this@WifiMonitorGuiActivity, 10), GuiUi.dp(this@WifiMonitorGuiActivity, 8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = GuiUi.dp(this@WifiMonitorGuiActivity, 8) }
        }
        root.addView(infoTv)

        val (sv, tv) = GuiUi.logBox(this)
        logSv = sv
        logTv = tv
        logSv.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ).apply { bottomMargin = GuiUi.dp(this@WifiMonitorGuiActivity, 8) }
        root.addView(logSv)

        // Bottom thumb-zone controls
        val chRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        chEt = EditText(this).apply {
            hint = "Channel (1-14 / 36-165)"
            setText("1")
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        chRow.addView(chEt)
        chRow.addView(MaterialButton(this).apply {
            text = "Set Ch"
            setOnClickListener {
                val c = chEt.text.toString().trim().ifEmpty { "1" }
                runCmd("iw dev wlan0 set channel $c && iw dev wlan0 info", "Setting wlan0 to channel $c...")
            }
        })
        chRow.addView(MaterialButton(this).apply {
            text = "Inj Test"
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = GuiUi.dp(this@WifiMonitorGuiActivity, 6) }
            setOnClickListener {
                val c = chEt.text.toString().trim().ifEmpty { "1" }
                val cmd = "trap 'airmon-ng stop wlan0 >/dev/null 2>&1 || true' EXIT INT TERM; airmon-ng start wlan0 && iw dev wlan0 set channel $c && aireplay-ng --test wlan0"
                runCmd(cmd, "Running frame injection test on ch $c...")
            }
        })
        root.addView(chRow)

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@WifiMonitorGuiActivity, 6) }
        }
        row1.addView(btn("Monitor ON", "#00897B") {
            runCmd("airmon-ng start wlan0", "Enabling monitor mode (con_mode=4)...")
        })
        row1.addView(btn("Monitor OFF", "#C62828") {
            runCmd("airmon-ng stop wlan0", "Restoring Android Wi-Fi...")
        })
        root.addView(row1)

        setContentView(root)
        refreshInfo()
    }

    private fun btn(label: String, hex: String, onClick: () -> Unit): MaterialButton {
        return MaterialButton(this).apply {
            text = label
            textSize = 12f
            setBackgroundColor(Color.parseColor(hex))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(GuiUi.dp(this@WifiMonitorGuiActivity, 3), 0, GuiUi.dp(this@WifiMonitorGuiActivity, 3), 0)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun refreshInfo() {
        GuiShell.runRootCapture(GuiShell.chrootCmd("iw dev wlan0 info 2>&1; echo con_mode=$(cat /sys/module/wlan/parameters/con_mode 2>/dev/null)")) { _, out ->
            infoTv.text = out.trim().ifEmpty { "wlan0 info unavailable" }
        }
    }

    private fun runCmd(cmd: String, banner: String) {
        activeProc?.stop()
        GuiUi.appendLog(logSv, logTv, "\n[*] $banner\n")
        activeProc = GuiShell.startRootStream(
            GuiShell.chrootCmd(cmd),
            onChunk = { GuiUi.appendLog(logSv, logTv, it) },
            onExit = { rc ->
                GuiUi.appendLog(logSv, logTv, "\n[*] Done (rc=$rc).\n")
                refreshInfo()
            }
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        activeProc?.stop()
    }
}
