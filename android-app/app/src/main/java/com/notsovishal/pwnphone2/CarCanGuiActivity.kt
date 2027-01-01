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

class CarCanGuiActivity : AppCompatActivity() {

    private lateinit var infoTv: TextView
    private lateinit var ifaceEt: EditText
    private lateinit var ttyEt: EditText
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
            "CARsenal CAN",
            "Stop Capture",
            onClear = { logTv.text = "" },
            onAction = {
                activeProc?.stop()
                GuiShell.runRootCapture("pkill -f candump 2>/dev/null || true") { _, _ -> refreshInfo() }
            }
        ))

        infoTv = TextView(this).apply {
            text = "Checking CAN interfaces..."
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#FFAB40"))
            background = GuiUi.cardBg(this@CarCanGuiActivity)
            setPadding(GuiUi.dp(this@CarCanGuiActivity, 10), GuiUi.dp(this@CarCanGuiActivity, 8), GuiUi.dp(this@CarCanGuiActivity, 10), GuiUi.dp(this@CarCanGuiActivity, 8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = GuiUi.dp(this@CarCanGuiActivity, 8) }
        }
        root.addView(infoTv)

        val (sv, tv) = GuiUi.logBox(this)
        logSv = sv
        logTv = tv
        logSv.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ).apply { bottomMargin = GuiUi.dp(this@CarCanGuiActivity, 8) }
        root.addView(logSv)

        // Bottom controls
        val slcanRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        ttyEt = EditText(this).apply {
            hint = "/dev/ttyACM0"
            setText("/dev/ttyACM0")
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        slcanRow.addView(ttyEt)
        slcanRow.addView(MaterialButton(this).apply {
            text = "Attach SLCAN"
            setOnClickListener {
                val dev = ttyEt.text.toString().trim().ifEmpty { "/dev/ttyACM0" }
                runStream("slcan_attach -f -o -s6 ${GuiShell.shellQuote(dev)} && ip link set up slcan0", "Attaching $dev...")
            }
        })
        root.addView(slcanRow)

        val dumpRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@CarCanGuiActivity, 6) }
        }
        ifaceEt = EditText(this).apply {
            hint = "CAN iface (vcan0 / can0)"
            setText("vcan0")
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        dumpRow.addView(ifaceEt)
        dumpRow.addView(MaterialButton(this).apply {
            text = "Start candump"
            setOnClickListener {
                val cif = ifaceEt.text.toString().trim().ifEmpty { "vcan0" }
                runStream("candump -L ${GuiShell.shellQuote(cif)}", "Listening on $cif...")
            }
        })
        root.addView(dumpRow)

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@CarCanGuiActivity, 6) }
        }
        row1.addView(MaterialButton(this).apply {
            text = "Setup vcan0"
            setBackgroundColor(Color.parseColor("#00897B"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { rightMargin = GuiUi.dp(this@CarCanGuiActivity, 4) }
            setOnClickListener {
                runStream("ip link add dev vcan0 type vcan 2>/dev/null || true; ip link set up vcan0 && ip link show vcan0", "Setting up vcan0...")
            }
        })
        row1.addView(MaterialButton(this).apply {
            text = "Remove vcan0"
            setBackgroundColor(Color.parseColor("#455A64"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { leftMargin = GuiUi.dp(this@CarCanGuiActivity, 4) }
            setOnClickListener {
                runStream("ip link del vcan0 2>&1 || true", "Removing vcan0...")
            }
        })
        root.addView(row1)

        setContentView(root)
        refreshInfo()
    }

    private fun refreshInfo() {
        GuiShell.runRootCapture(GuiShell.chrootCmd("ip -br link show type can 2>&1 || ip link show | grep -i can || echo 'No active CAN interfaces'")) { _, out ->
            infoTv.text = out.trim().ifEmpty { "No active CAN interfaces" }
        }
    }

    private fun runStream(cmd: String, banner: String) {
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
