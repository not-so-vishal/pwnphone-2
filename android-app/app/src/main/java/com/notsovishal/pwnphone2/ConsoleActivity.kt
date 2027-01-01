package com.notsovishal.pwnphone2

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import java.io.BufferedWriter
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

class ConsoleActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TOOL_ID = "extra_tool_id"
        private val ANSI_REGEX = Regex("\u001B\\[[;?0-9]*[a-zA-Z]|\u001B\\][^\u0007\u001B]*(?:\u0007|\u001B\\\\)|\u001B\\([AB012]")
    }

    private val ioPool = Executors.newCachedThreadPool()
    private lateinit var outputTv: TextView
    private lateinit var scrollView: ScrollView
    private lateinit var inputEt: EditText
    private var proc: Process? = null
    private var stdinWriter: BufferedWriter? = null
    private var activeTool: PwnTool? = null
    @Volatile private var userStopped = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        activeTool = ToolCatalog.findById(intent.getStringExtra(EXTRA_TOOL_ID))

        val baseH = dp(14)
        val baseV = dp(10)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0F14"))
            setPadding(baseH, baseV, baseH, baseV)
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, windowInsets ->
            val bars = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars()
                    or WindowInsetsCompat.Type.displayCutout()
                    or WindowInsetsCompat.Type.ime()
            )
            v.setPadding(
                baseH + bars.left,
                baseV + bars.top,
                baseH + bars.right,
                baseV + bars.bottom
            )
            windowInsets
        }

        // Top bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        val titleTv = TextView(this).apply {
            text = activeTool?.let { "${it.title} (${it.script})" } ?: "Unknown Tool"
            textSize = 14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E676"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { rightMargin = dp(8) }
        }
        val clearBtn = MaterialButton(this).apply {
            text = "Clear"
            textSize = 11.5f
            minimumWidth = 0
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setBackgroundColor(Color.parseColor("#37474F"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = dp(6) }
            setOnClickListener { outputTv.text = "" }
        }
        val stopBtn = MaterialButton(this).apply {
            text = "STOP + Restore"
            textSize = 11.5f
            minimumWidth = 0
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setBackgroundColor(Color.parseColor("#D32F2F"))
            setTextColor(Color.WHITE)
            setOnClickListener { stopAndRestore() }
        }
        topBar.addView(titleTv)
        topBar.addView(clearBtn)
        topBar.addView(stopBtn)
        root.addView(topBar)

        // Live console output
        scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#06080B"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        outputTv = TextView(this).apply {
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#D1F7C4"))
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setTextIsSelectable(true)
        }
        scrollView.addView(outputTv)
        root.addView(scrollView)

        // Quick action chips (solves phone keyboard Ctrl+C / prompt entry)
        val quickScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val quickRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Ctrl+C", "1", "2", "3", "4", "y", "n", "q", "Enter").forEach { token ->
            val btn = MaterialButton(this).apply {
                text = token
                textSize = 11f
                minimumWidth = 0
                minWidth = dp(44)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(6) }
                setOnClickListener {
                    when (token) {
                        "Ctrl+C" -> sendRaw("\u0003")
                        "Enter" -> sendLine("")
                        else -> sendLine(token)
                    }
                }
            }
            quickRow.addView(btn)
        }
        quickScroll.addView(quickRow)
        root.addView(quickScroll)

        // Input row
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
        inputEt = EditText(this).apply {
            hint = "Type input or command + Send..."
            setHintTextColor(Color.parseColor("#6E7681"))
            setTextColor(Color.WHITE)
            typeface = Typeface.MONOSPACE
            textSize = 13f
            imeOptions = EditorInfo.IME_ACTION_SEND
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    sendFromInput()
                    true
                } else false
            }
        }
        val sendBtn = MaterialButton(this).apply {
            text = "Send"
            setOnClickListener { sendFromInput() }
        }
        inputRow.addView(inputEt)
        inputRow.addView(sendBtn)
        root.addView(inputRow)

        setContentView(root)
        root.post { GuiUi.installGlobalButtonInfo(root) }

        val tool = activeTool
        if (tool == null) {
            appendLog("[!] Invalid tool ID.\n")
        } else {
            startToolProcess(tool)
        }
    }

    private fun startToolProcess(tool: PwnTool) {
        appendLog("[*] Launching ${tool.title} (${tool.script})...\n")
        ioPool.execute {
            try {
                val cmd = ToolCatalog.buildRunCommand(tool.script)
                val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
                proc = p
                stdinWriter = BufferedWriter(OutputStreamWriter(p.outputStream))
                val reader = p.inputStream.bufferedReader()
                val buf = CharArray(512)
                var n: Int
                while (reader.read(buf).also { n = it } != -1) {
                    val chunk = String(buf, 0, n)
                        .replace("\r\n", "\n")
                        .replace("\r", "\n")
                        .replace(ANSI_REGEX, "")
                    runOnUiThread { appendLog(chunk) }
                }
                val rc = p.waitFor()
                runOnUiThread {
                    if (rc != 0) {
                        appendLog("\n[!] Process exited (rc=$rc). If Magisk root hasn't been granted yet, enable Pwn Phone 2 in Magisk -> Superuser.\n")
                    } else {
                        appendLog("\n[*] Process exited (rc=0).\n")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (userStopped) {
                        appendLog("\n[*] Stopped.\n")
                    } else {
                        appendLog("\n[!] Error: ${e.message}\n")
                    }
                }
            }
        }
    }

    private fun sendFromInput() {
        val text = inputEt.text.toString()
        inputEt.text.clear()
        sendLine(text)
    }

    private fun sendLine(line: String) {
        appendLog("> $line\n")
        sendRaw("$line\n")
    }

    private fun sendRaw(raw: String) {
        ioPool.execute {
            try {
                stdinWriter?.apply {
                    write(raw)
                    flush()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun stopAndRestore() {
        userStopped = true
        appendLog("\n[!] Stopping & running hardware restore...\n")
        ioPool.execute {
            try {
                stdinWriter?.apply {
                    write("q\n")
                    write("\u0003")
                    flush()
                }
            } catch (_: Exception) {
            }
            Thread.sleep(350)
            proc?.destroy()
            try {
                val rp = ProcessBuilder("su", "-c", ToolCatalog.buildEmergencyStopCommand())
                    .redirectErrorStream(true).start()
                val out = rp.inputStream.bufferedReader().readText()
                rp.waitFor()
                runOnUiThread { appendLog(out + "\n") }
            } catch (_: Exception) {
            }
        }
    }

    private fun appendLog(chunk: String) {
        outputTv.append(chunk)
        val total = outputTv.length()
        if (total > 25000) {
            outputTv.editableText?.delete(0, total - 20000)
        }
        scrollView.post { scrollView.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    override fun onDestroy() {
        super.onDestroy()
        proc?.destroy()
        ioPool.shutdownNow()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
