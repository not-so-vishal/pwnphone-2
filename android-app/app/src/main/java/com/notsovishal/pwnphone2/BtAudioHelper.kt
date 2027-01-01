package com.notsovishal.pwnphone2

import android.graphics.Color
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors

/**
 * Shared Bluetooth PipeWire audio controller for playing any audio file,
 * speaking custom TTS text, running a test demo, adjusting volume, or stopping playback.
 */
class BtAudioHelper(
    private val activity: AppCompatActivity,
    private val onLog: (String) -> Unit,
    private val onRunChroot: (cmd: String, banner: String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pool = Executors.newSingleThreadExecutor()

    private val pickAudioLauncher = activity.registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            handlePickedAudio(uri)
        }
    }

    fun showDialog() {
        val pad = GuiUi.dp(activity, 14)
        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, GuiUi.dp(activity, 8), pad, GuiUi.dp(activity, 4))
        }

        val statusTv = TextView(activity).apply {
            text = "Ready"
            textSize = 11.5f
            setTextColor(Color.parseColor("#80CBC4"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = GuiUi.dp(activity, 6) }
        }
        container.addView(statusTv)

        val ttsInput = EditText(activity).apply {
            setText("Hello from Pwn Phone 2")
            hint = "Enter text to speak on BT speaker"
            setSingleLine(false)
            maxLines = 3
        }
        container.addView(ttsInput)

        fun actionButton(label: String, hexColor: String, onClick: () -> Unit): MaterialButton {
            return MaterialButton(activity).apply {
                text = label
                textSize = 12f
                setBackgroundColor(Color.parseColor(hexColor))
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = GuiUi.dp(activity, 6) }
                setOnClickListener { onClick() }
            }
        }

        container.addView(actionButton("Speak Custom Text (TTS)", "#8E24AA") {
            val txt = ttsInput.text.toString().trim()
            if (txt.isEmpty()) {
                statusTv.text = "Enter some text to speak first."
                onLog("\n[!] Enter some text to speak first.\n")
            } else {
                statusTv.text = "Speaking: $txt"
                onRunChroot(
                    "/opt/pwnphone2/scripts/bt-audio-up.sh --speak ${GuiShell.shellQuote(txt)}",
                    "Speaking on Bluetooth speaker: $txt"
                )
            }
        })

        container.addView(actionButton("Choose Any Audio File (MP3/WAV/M4A/OGG...)", "#1565C0") {
            statusTv.text = "Select an audio file..."
            pickAudioLauncher.launch(arrayOf("audio/*"))
        })

        container.addView(actionButton("Play Test Demo (Chime + TTS)", "#2E7D32") {
            statusTv.text = "Playing test demo..."
            onRunChroot(
                "/opt/pwnphone2/scripts/bt-audio-up.sh --demo",
                "Running Bluetooth audio demo..."
            )
        })

        val volTv = TextView(activity).apply {
            text = "Volume: --%"
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(activity, 10) }
        }
        container.addView(volTv)

        val volBar = SeekBar(activity).apply {
            max = 100
            progress = 50
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(activity, 2) }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    volTv.text = "Volume: $progress%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val pct = sb?.progress ?: return
                    GuiShell.runRootCapture(
                        GuiShell.chrootCmd("/opt/pwnphone2/scripts/bt-audio-up.sh --vol $pct")
                    ) { _, out ->
                        statusTv.text = "Volume set to $pct%"
                        onLog("\n[*] Set BT volume to $pct%: ${out.trim()}\n")
                    }
                }
            })
        }
        container.addView(volBar)

        // Load current PipeWire sink volume into the slider
        GuiShell.runRootCapture(
            GuiShell.chrootCmd("XDG_RUNTIME_DIR=/tmp/pw-runtime DBUS_SESSION_BUS_ADDRESS=unix:path=/run/dbus/system_bus_socket wpctl get-volume @DEFAULT_AUDIO_SINK@ 2>/dev/null")
        ) { rc, out ->
            if (rc == 0) {
                val m = Regex("""Volume:\s*([0-9.]+)""").find(out)
                val pct = ((m?.groupValues?.get(1)?.toFloatOrNull() ?: 0.5f) * 100f).toInt().coerceIn(0, 100)
                volBar.progress = pct
                volTv.text = "Volume: $pct%"
            }
        }

        val ctrlRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GuiUi.dp(activity, 8) }
        }
        val ctrls = listOf(
            Triple("Sink Status", "#00695C") {
                statusTv.text = "Checking audio sink (see log)..."
                onRunChroot("/opt/pwnphone2/scripts/bt-audio-up.sh --status", "Checking PipeWire Bluetooth audio sinks...")
            },
            Triple("Stop Audio", "#C62828") {
                statusTv.text = "Stopped playback."
                onRunChroot("/opt/pwnphone2/scripts/bt-audio-up.sh --stop", "Stopping Bluetooth audio playback...")
            }
        )
        ctrls.forEach { (label, color, fn) ->
            ctrlRow.addView(MaterialButton(activity).apply {
                text = label
                textSize = 11f
                minimumWidth = 0
                setPadding(GuiUi.dp(activity, 4), GuiUi.dp(activity, 6), GuiUi.dp(activity, 4), GuiUi.dp(activity, 6))
                setBackgroundColor(Color.parseColor(color))
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(GuiUi.dp(activity, 2), 0, GuiUi.dp(activity, 2), 0)
                }
                setOnClickListener { fn() }
            })
        }
        container.addView(ctrlRow)
        GuiUi.installGlobalButtonInfo(container)

        AlertDialog.Builder(activity)
            .setTitle("Bluetooth Audio (PipeWire)")
            .setMessage("Controls stay open until you tap Close:")
            .setView(container)
            .setNegativeButton("Close", null)
            .show()
    }

    private fun handlePickedAudio(uri: Uri) {
        val displayName = queryDisplayName(uri) ?: "selected_audio"
        onLog("\n[*] Preparing audio file: $displayName...\n")
        pool.execute {
            try {
                val outWav = File(activity.cacheDir, "bt_audio_play.wav")
                if (displayName.lowercase().endsWith(".wav")) {
                    activity.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(outWav).use { output -> input.copyTo(output) }
                    } ?: throw IllegalStateException("Could not open file stream")
                } else {
                    decodeUriToWav(uri, outWav)
                }

                val kaliTmp = "/data/local/nhsystem/kali-arm64/tmp/pwnphone2_audio.wav"
                val copyCmd = "cp ${GuiShell.shellQuote(outWav.absolutePath)} ${GuiShell.shellQuote(kaliTmp)} && chmod 644 ${GuiShell.shellQuote(kaliTmp)}"
                val p = ProcessBuilder("su", "-c", copyCmd).redirectErrorStream(true).start()
                val copyOut = p.inputStream.bufferedReader().readText()
                val rc = p.waitFor()
                if (rc != 0) {
                    mainHandler.post { onLog("[!] Failed to stage audio into Kali (rc=$rc): $copyOut\n") }
                    return@execute
                }
                mainHandler.post {
                    onRunChroot(
                        "/opt/pwnphone2/scripts/bt-audio-up.sh --play /tmp/pwnphone2_audio.wav",
                        "Playing $displayName on Bluetooth speaker..."
                    )
                }
            } catch (e: Exception) {
                mainHandler.post { onLog("[!] Audio decode/prepare failed: ${e.message}\n") }
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        activity.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return c.getString(idx)
            }
        }
        return uri.lastPathSegment
    }

    private fun decodeUriToWav(uri: Uri, outWav: File) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(activity, uri, null)
            var trackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (trackIndex < 0 || trackFormat == null) {
                throw IllegalArgumentException("No audio track found in selected file")
            }
            extractor.selectTrack(trackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)!!
            var sampleRate = trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(trackFormat, null, null, 0)
            codec.start()

            // Write 44-byte placeholder WAV header, then stream decoded PCM, then patch header sizes
            RandomAccessFile(outWav, "rw").use { raf ->
                raf.setLength(0)
                raf.write(ByteArray(44))

                val info = MediaCodec.BufferInfo()
                var sawInputEos = false
                var sawOutputEos = false
                var totalPcmBytes = 0L

                while (!sawOutputEos) {
                    if (!sawInputEos) {
                        val inIdx = codec.dequeueInputBuffer(10_000)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                    when {
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                    val floats = outBuf.order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                                    val pcm16 = ByteArray(floats.remaining() * 2)
                                    var pos = 0
                                    while (floats.hasRemaining()) {
                                        val v = (floats.get().coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                                        pcm16[pos++] = (v.toInt() and 0xff).toByte()
                                        pcm16[pos++] = ((v.toInt() shr 8) and 0xff).toByte()
                                    }
                                    raf.write(pcm16)
                                    totalPcmBytes += pcm16.size
                                } else {
                                    val chunk = ByteArray(info.size)
                                    outBuf.get(chunk)
                                    raf.write(chunk)
                                    totalPcmBytes += chunk.size
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEos = true
                            }
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val fmt = codec.outputFormat
                            if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                            if (fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                pcmEncoding = fmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            }
                        }
                    }
                }

                writeWavHeader(raf, totalPcmBytes, sampleRate, channels, 16)
            }
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
        }
    }

    private fun writeWavHeader(raf: RandomAccessFile, pcmBytes: Long, sampleRate: Int, channels: Int, bitsPerSample: Int) {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val hdr = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt((36 + pcmBytes).toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmBytes.toInt())
        }
        raf.seek(0)
        raf.write(hdr.array())
    }
}
