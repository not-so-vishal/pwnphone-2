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

class UsbHidGuiActivity : AppCompatActivity() {

    private lateinit var statusTv: TextView
    private lateinit var payloadEt: EditText
    private lateinit var logSv: ScrollView
    private lateinit var logTv: TextView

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
            "USB Gadget (g2 HID)",
            "Restore ADB",
            onClear = { logTv.text = "" },
            onAction = { runAndroid("sh /data/data/com.offsec.nethunter/scripts/usbarsenal reset", "Restoring stock USB ADB/MTP...") }
        ))

        statusTv = TextView(this).apply {
            text = "Checking /dev/hidg*..."
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#FFAB40"))
            background = GuiUi.cardBg(this@UsbHidGuiActivity)
            setPadding(GuiUi.dp(this@UsbHidGuiActivity, 10), GuiUi.dp(this@UsbHidGuiActivity, 8), GuiUi.dp(this@UsbHidGuiActivity, 10), GuiUi.dp(this@UsbHidGuiActivity, 8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = GuiUi.dp(this@UsbHidGuiActivity, 8) }
        }
        root.addView(statusTv)

        val (sv, tv) = GuiUi.logBox(this)
        logSv = sv
        logTv = tv
        logSv.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ).apply { bottomMargin = GuiUi.dp(this@UsbHidGuiActivity, 8) }
        root.addView(logSv)

        // Bottom controls
        val sendRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        payloadEt = EditText(this).apply {
            hint = "Text to type on target (/dev/hidg0)"
            setText("hello")
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        sendRow.addView(payloadEt)
        sendRow.addView(MaterialButton(this).apply {
            text = "Send Keys"
            setOnClickListener {
                val txt = payloadEt.text.toString()
                if (txt.isEmpty()) return@setOnClickListener
                val cmd = "[ -c /dev/hidg0 ] && printf '%s\\n' ${GuiShell.shellQuote(txt)} | hid-keyboard /dev/hidg0 || echo '[!] Enable HID (g2) first.'"
                runAndroid(cmd, "Sending keystrokes to /dev/hidg0...")
            }
        })
        root.addView(sendRow)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(this@UsbHidGuiActivity, 6) }
        }
        row.addView(MaterialButton(this).apply {
            text = "Enable HID (g2)"
            setBackgroundColor(Color.parseColor("#00897B"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { rightMargin = GuiUi.dp(this@UsbHidGuiActivity, 4) }
            setOnClickListener {
                runAndroid("sh /data/data/com.offsec.nethunter/scripts/usbarsenal hid", "Enabling USB HID gadget g2...")
            }
        })
        row.addView(MaterialButton(this).apply {
            text = "Stock USB (g1)"
            setBackgroundColor(Color.parseColor("#455A64"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { leftMargin = GuiUi.dp(this@UsbHidGuiActivity, 4) }
            setOnClickListener {
                runAndroid("sh /data/data/com.offsec.nethunter/scripts/usbarsenal reset", "Restoring stock USB...")
            }
        })
        root.addView(row)

        setContentView(root)
        refreshStatus()
    }

    private fun refreshStatus() {
        GuiShell.runRootCapture("ls -l /dev/hidg* 2>&1 || echo 'HID: OFF (stock USB ADB/MTP)'") { _, out ->
            statusTv.text = out.trim()
        }
    }

    private fun runAndroid(cmd: String, banner: String) {
        GuiUi.appendLog(logSv, logTv, "\n[*] $banner\n")
        GuiShell.runRootCapture(cmd) { rc, out ->
            if (out.isNotBlank()) GuiUi.appendLog(logSv, logTv, out.trim() + "\n")
            GuiUi.appendLog(logSv, logTv, "[*] Done (rc=$rc).\n")
            refreshStatus()
        }
    }
}
