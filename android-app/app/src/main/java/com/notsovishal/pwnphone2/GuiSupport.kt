package com.notsovishal.pwnphone2

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import java.io.BufferedWriter
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

object GuiShell {
    val ANSI_REGEX = Regex("\u001B\\[[;?0-9]*[a-zA-Z]|\u001B\\][^\u0007\u001B]*(?:\u0007|\u001B\\\\)|\u001B\\([AB012]")
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pool = Executors.newCachedThreadPool()

    fun runRootCapture(cmd: String, onDone: (Int, String) -> Unit) {
        pool.execute {
            try {
                val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
                val out = p.inputStream.bufferedReader().readText().replace(ANSI_REGEX, "")
                val rc = p.waitFor()
                mainHandler.post { onDone(rc, out) }
            } catch (e: Exception) {
                mainHandler.post { onDone(-1, "su error: ${e.message}") }
            }
        }
    }

    fun startRootStream(
        cmd: String,
        onChunk: (String) -> Unit,
        onExit: (Int) -> Unit
    ): ProcessHandle {
        val handle = ProcessHandle()
        pool.execute {
            try {
                val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
                handle.proc = p
                handle.writer = BufferedWriter(OutputStreamWriter(p.outputStream))
                val reader = p.inputStream.bufferedReader()
                val buf = CharArray(512)
                var n: Int
                while (reader.read(buf).also { n = it } != -1) {
                    val s = String(buf, 0, n)
                        .replace("\r\n", "\n")
                        .replace("\r", "\n")
                        .replace(ANSI_REGEX, "")
                    mainHandler.post { onChunk(s) }
                }
                val rc = p.waitFor()
                mainHandler.post { onExit(rc) }
            } catch (e: Exception) {
                mainHandler.post {
                    onChunk("\n[!] Error: ${e.message}\n")
                    onExit(-1)
                }
            }
        }
        return handle
    }

    fun chrootCmd(innerCmd: String): String {
        return """
            CH=/data/local/nhsystem/kali-arm64
            if [ -x /data/data/com.offsec.nethunter/scripts/bootkali_init ] && ! grep -q " ${'$'}CH/dev/pts " /proc/mounts 2>/dev/null; then
              sh /data/data/com.offsec.nethunter/scripts/bootkali_init >/dev/null 2>&1
            fi
            grep -q " ${'$'}CH/dev " /proc/mounts 2>/dev/null || mount -o bind /dev "${'$'}CH/dev" 2>/dev/null
            grep -q " ${'$'}CH/dev/pts " /proc/mounts 2>/dev/null || mount -t devpts -o rw,nosuid,noexec,relatime,mode=620,ptmxmode=666 devpts "${'$'}CH/dev/pts" 2>/dev/null
            grep -q " ${'$'}CH/proc " /proc/mounts 2>/dev/null || mount -t proc proc "${'$'}CH/proc" 2>/dev/null
            grep -q " ${'$'}CH/sys " /proc/mounts 2>/dev/null || mount -t sysfs sysfs "${'$'}CH/sys" 2>/dev/null
            unset LD_PRELOAD
            exec chroot "${'$'}CH" /usr/bin/env HOME=/root TERM=xterm-256color PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin /bin/bash -c ${shellQuote(innerCmd)}
        """.trimIndent()
    }

    fun shellQuote(s: String): String = "'" + s.replace("'", "'\"'\"'") + "'"

    class ProcessHandle {
        @Volatile var proc: Process? = null
        @Volatile var writer: BufferedWriter? = null

        fun sendLine(s: String) {
            pool.execute {
                try {
                    writer?.apply {
                        write(s)
                        newLine()
                        flush()
                    }
                } catch (_: Exception) {
                }
            }
        }

        fun stop() {
            try {
                writer?.apply {
                    write("q\n\u0003")
                    flush()
                }
            } catch (_: Exception) {
            }
            proc?.destroy()
        }
    }
}

object GuiUi {
    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun applyEdgeToEdgeInsets(root: LinearLayout, ctx: Context) {
        val h = dp(ctx, 14)
        val v = dp(ctx, 10)
        root.setPadding(h, v, h, v)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
                    or WindowInsetsCompat.Type.displayCutout()
                    or WindowInsetsCompat.Type.ime()
            )
            view.setPadding(h + bars.left, v + bars.top, h + bars.right, v + bars.bottom)
            insets
        }
    }

    fun cardBg(ctx: Context, fillHex: String = "#141B24", strokeHex: String = "#243040"): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            cornerRadius = dp(ctx, 12).toFloat()
            setStroke(dp(ctx, 1), Color.parseColor(strokeHex))
        }
    }

    fun topBar(
        ctx: Context,
        title: String,
        actionLabel: String,
        onClear: (() -> Unit)? = null,
        onActionBtnCreated: ((MaterialButton) -> Unit)? = null,
        onAction: () -> Unit
    ): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(ctx, 8))
        }
        val tv = TextView(ctx).apply {
            text = title
            textSize = 17f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E676"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { rightMargin = dp(ctx, 6) }
        }
        row.addView(tv)
        if (onClear != null) {
            val clearBtn = MaterialButton(ctx).apply {
                text = "Clear"
                textSize = 11.5f
                minimumWidth = 0
                setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
                setBackgroundColor(Color.parseColor("#37474F"))
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(ctx, 6) }
                setOnClickListener { onClear() }
            }
            row.addView(clearBtn)
        }
        val btn = MaterialButton(ctx).apply {
            text = actionLabel
            textSize = 11.5f
            minimumWidth = 0
            setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
            setBackgroundColor(Color.parseColor("#C62828"))
            setTextColor(Color.WHITE)
            setOnClickListener { onAction() }
        }
        onActionBtnCreated?.invoke(btn)
        row.addView(btn)
        return row
    }

    fun logBox(ctx: Context): Pair<ScrollView, TextView> {
        val tv = TextView(ctx).apply {
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#D1F7C4"))
            setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10))
            setTextIsSelectable(true)
        }
        val sv = ScrollView(ctx).apply {
            background = cardBg(ctx, "#06080B", "#1F2A38")
            addView(tv)
        }
        return sv to tv
    }

    fun appendLog(sv: ScrollView, tv: TextView, chunk: String) {
        tv.append(chunk)
        val len = tv.length()
        if (len > 22000) {
            tv.editableText?.delete(0, len - 18000)
        }
        sv.post { sv.fullScroll(ScrollView.FOCUS_DOWN) }
    }
}
