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

class NetReconGuiActivity : AppCompatActivity() {

    private lateinit var infoTv: TextView
    private lateinit var targetEt: EditText
    private lateinit var ifaceEt: EditText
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
            "Network Recon",
            "Stop Scan",
            onClear = { logTv.text = "" },
            onAction = {
                activeProc?.stop()
                GuiShell.runRootCapture("pkill -f nmap 2>/dev/null; pkill -f tcpdump 2>/dev/null || true") { _, _ ->
                    GuiUi.appendLog(logSv, logTv, "\n[!] Stopped active scan/capture.\n")
                }
            }
        ))

        infoTv = TextView(this).apply {
            text = "Loading interfaces..."
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#CE93D8"))
            background = GuiUi.cardBg(this@NetReconGuiActivity)
            setPadding(GuiUi.dp(this@NetReconGuiActivity, 10), GuiUi.dp(this@NetReconGuiActivity, 8), GuiUi.dp(this@NetReconGuiActivity, 10), GuiUi.dp(this@NetReconGuiActivity, 8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = GuiUi.dp(this@NetReconGuiActivity, 8) }
        }
        root.addView(infoTv)

        val (sv, tv) = GuiUi.logBox(this)
        logSv = sv
        logTv = tv
        logSv.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ).apply { bottomMargin = GuiUi.dp(this@NetReconGuiActivity, 8) }
        root.addView(logSv)

        // Bottom controls
        targetEt = EditText(this).apply {
            hint = "Target IP or CIDR (e.g. 192.168.10.0/24)"
            setText("192.168.10.0/24")
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            typeface = Typeface.MONOSPACE
            textSize = 13f
            setSingleLine(true)
        }
        root.addView(targetEt)

        val capRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@NetReconGuiActivity, 6) }
        }
        ifaceEt = EditText(this).apply {
            hint = "Interface (wlan0)"
            setText("wlan0")
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        capRow.addView(ifaceEt)
        capRow.addView(MaterialButton(this).apply {
            text = "Tcpdump Capture"
            setOnClickListener {
                val iface = ifaceEt.text.toString().trim().ifEmpty { "wlan0" }
                val cmd = "mkdir -p /opt/pwnphone2/captures/net && OUT=/opt/pwnphone2/captures/net/cap-\$(date +%s).pcap && echo \"Saving to \$OUT\" && tcpdump -i ${GuiShell.shellQuote(iface)} -l -w \"\$OUT\""
                runStream(cmd, "Starting tcpdump on $iface...")
            }
        })
        root.addView(capRow)

        val nmapRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@NetReconGuiActivity, 6) }
        }
        nmapRow.addView(MaterialButton(this).apply {
            text = "Nmap Ping (-sn)"
            setBackgroundColor(Color.parseColor("#00897B"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { rightMargin = GuiUi.dp(this@NetReconGuiActivity, 4) }
            setOnClickListener {
                val tgt = targetEt.text.toString().trim()
                if (tgt.isNotEmpty()) runStream("nmap -sn ${GuiShell.shellQuote(tgt)}", "Nmap ping sweep on $tgt...")
            }
        })
        nmapRow.addView(MaterialButton(this).apply {
            text = "Service Scan (-sV)"
            setBackgroundColor(Color.parseColor("#1976D2"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { leftMargin = GuiUi.dp(this@NetReconGuiActivity, 4) }
            setOnClickListener {
                val tgt = targetEt.text.toString().trim()
                if (tgt.isNotEmpty()) runStream("nmap -sV -T4 ${GuiShell.shellQuote(tgt)}", "Nmap service scan on $tgt...")
            }
        })
        root.addView(nmapRow)

        setContentView(root)
        refreshInfo()
    }

    private fun refreshInfo() {
        GuiShell.runRootCapture(GuiShell.chrootCmd("ip -4 -br addr show 2>&1 || ip -4 addr show | grep -E 'inet |^[0-9]+:'")) { _, out ->
            infoTv.text = out.trim().ifEmpty { "No IPv4 interfaces" }
        }
    }

    private fun runStream(cmd: String, banner: String) {
        activeProc?.stop()
        GuiUi.appendLog(logSv, logTv, "\n[*] $banner\n")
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
