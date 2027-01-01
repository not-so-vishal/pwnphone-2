package com.notsovishal.pwnphone2

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private val bgExecutor = Executors.newSingleThreadExecutor()
    private lateinit var rootWarningCard: LinearLayout
    private lateinit var rootWarningMsg: TextView
    private lateinit var statusLine1: TextView
    private lateinit var statusLine2: TextView
    private lateinit var adapter: ToolAdapter
    private var selectedCategory = ToolCategory.ALL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val baseH = dp(16)
        val baseTop = dp(12)
        val baseBottom = dp(10)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0F14"))
            setPadding(baseH, baseTop, baseH, baseBottom)
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, windowInsets ->
            val bars = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(
                baseH + bars.left,
                baseTop + bars.top,
                baseH + bars.right,
                baseBottom + bars.bottom
            )
            windowInsets
        }

        // Top header row
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { rightMargin = dp(8) }
        }
        val titleTv = TextView(this).apply {
            text = "PWN PHONE 2"
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E676"))
        }
        val subtitleTv = TextView(this).apply {
            text = "raphael • RockzzZ v1 • Kali Suite"
            textSize = 12f
            setTextColor(Color.parseColor("#8B949E"))
            setPadding(0, dp(2), 0, 0)
        }
        titleCol.addView(titleTv)
        titleCol.addView(subtitleTv)

        val refreshBtn = MaterialButton(this).apply {
            text = "Sync"
            textSize = 12f
            minimumWidth = 0
            minWidth = dp(56)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener { refreshStatus() }
        }
        val stopAllBtn = MaterialButton(this).apply {
            text = "Restore"
            textSize = 12f
            minimumWidth = 0
            minWidth = dp(64)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setBackgroundColor(Color.parseColor("#B71C1C"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(8) }
            setOnClickListener { runEmergencyRestore() }
        }
        headerRow.addView(titleCol)
        headerRow.addView(refreshBtn)
        headerRow.addView(stopAllBtn)
        root.addView(headerRow)

        // Magisk permission warning banner (visible when root hasn't been granted yet)
        rootWarningCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2B1215"))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.parseColor("#FF5252"))
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
        }
        val warnTitle = TextView(this).apply {
            text = "Magisk Root Permission Needed"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FF8A80"))
        }
        rootWarningMsg = TextView(this).apply {
            text = "It hasn't received Magisk superuser permission yet. Grant root in Magisk -> Superuser, or tap Request Root."
            textSize = 12f
            setTextColor(Color.parseColor("#FFDAD6"))
            setPadding(0, dp(4), 0, dp(8))
        }
        val warnBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val requestRootBtn = MaterialButton(this).apply {
            text = "Request Root"
            textSize = 12f
            setBackgroundColor(Color.parseColor("#D32F2F"))
            setTextColor(Color.WHITE)
            setOnClickListener { requestMagiskRoot() }
        }
        val openMagiskBtn = MaterialButton(this).apply {
            text = "Open Magisk"
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(8) }
            setOnClickListener { openMagiskApp() }
        }
        warnBtnRow.addView(requestRootBtn)
        warnBtnRow.addView(openMagiskBtn)
        rootWarningCard.addView(warnTitle)
        rootWarningCard.addView(rootWarningMsg)
        rootWarningCard.addView(warnBtnRow)
        root.addView(rootWarningCard)

        // Status card
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#141B24"))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.parseColor("#243040"))
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
                bottomMargin = dp(12)
            }
        }
        statusLine1 = TextView(this).apply {
            text = "Checking Magisk root & hardware status..."
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#E6EDF3"))
        }
        statusLine2 = TextView(this).apply {
            text = "Wi-Fi: ? | BT: ? | HID: ? | CAN: ?"
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#00B0FF"))
            setPadding(0, dp(4), 0, 0)
        }
        statusCard.addView(statusLine1)
        statusCard.addView(statusLine2)
        root.addView(statusCard)

        // Category chips
        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val chipGroup = ChipGroup(this).apply {
            isSingleSelection = true
            chipSpacingHorizontal = dp(8)
        }
        ToolCategory.values().forEachIndexed { idx, cat ->
            val chip = Chip(this).apply {
                text = cat.label
                isCheckable = true
                isChecked = idx == 0
                setOnClickListener {
                    selectedCategory = cat
                    filterTools()
                }
            }
            chipGroup.addView(chip)
        }
        chipScroll.addView(chipGroup)
        root.addView(chipScroll)

        // Tip line
        val tipTv = TextView(this).apply {
            text = "Tap a tool to launch • Long-press to pin to home screen"
            textSize = 11f
            setTextColor(Color.parseColor("#8B949E"))
            setPadding(dp(4), 0, 0, dp(8))
        }
        root.addView(tipTv)

        // Tool grid
        val recycler = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, 2)
            clipToPadding = false
            setPadding(0, 0, 0, dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        adapter = ToolAdapter(
            onClick = { launchTool(it) },
            onLongClick = { pinShortcut(it) }
        )
        recycler.adapter = adapter
        root.addView(recycler)

        setContentView(root)
        root.post { GuiUi.installGlobalButtonInfo(root) }
        filterTools()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun filterTools() {
        val list = if (selectedCategory == ToolCategory.ALL) {
            ToolCatalog.TOOLS
        } else {
            ToolCatalog.TOOLS.filter { it.category == selectedCategory }
        }
        adapter.submit(list)
    }

    private fun refreshStatus() {
        bgExecutor.execute {
            val st = ToolCatalog.queryHardwareStatus()
            runOnUiThread {
                if (st.rootOk) {
                    rootWarningCard.visibility = View.GONE
                    statusLine1.setTextColor(Color.parseColor("#E6EDF3"))
                    statusLine1.text = "Kernel: ${st.kernel}"
                    statusLine2.text =
                        "Wi-Fi:${st.wifiMode} | Ext:${st.extWifi} | BT:${st.btHci} | HID:${st.usbHid} | CAN:${st.can}"
                } else {
                    rootWarningCard.visibility = View.VISIBLE
                    rootWarningMsg.text = st.rootMessage
                    statusLine1.setTextColor(Color.parseColor("#FF8A80"))
                    statusLine1.text = "Root: Magisk permission NOT granted yet"
                    statusLine2.text = "Grant root access to unlock hardware controls"
                }
            }
        }
    }

    private fun requestMagiskRoot() {
        Toast.makeText(this, "Requesting Magisk superuser access...", Toast.LENGTH_SHORT).show()
        bgExecutor.execute {
            try {
                val p = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
                p.waitFor()
            } catch (_: Exception) {
            }
            refreshStatus()
        }
    }

    private fun openMagiskApp() {
        val pm = packageManager
        val intent = pm.getLaunchIntentForPackage("com.topjohnwu.magisk")
            ?: pm.getLaunchIntentForPackage("io.github.vvb2060.magisk")
        if (intent != null) {
            startActivity(intent)
        } else {
            Toast.makeText(this, "Open your Magisk app manually and check Superuser.", Toast.LENGTH_LONG).show()
        }
    }

    private fun runEmergencyRestore() {
        Toast.makeText(this, "Restoring Wi-Fi, Bluetooth & USB...", Toast.LENGTH_SHORT).show()
        bgExecutor.execute {
            try {
                val p = ProcessBuilder("su", "-c", ToolCatalog.buildEmergencyStopCommand())
                    .redirectErrorStream(true).start()
                p.waitFor()
            } catch (_: Exception) {
            }
            refreshStatus()
        }
    }

    private fun intentForTool(tool: PwnTool): Intent {
        val targetClass: Class<*> = when (tool.id) {
            "evilap" -> EvilApGuiActivity::class.java
            "wifi_mon" -> WifiMonitorGuiActivity::class.java
            "bt_suite" -> BluetoothGuiActivity::class.java
            "usb_hid" -> UsbHidGuiActivity::class.java
            "car_can" -> CarCanGuiActivity::class.java
            "net_recon" -> NetReconGuiActivity::class.java
            else -> ConsoleActivity::class.java
        }
        return Intent(this, targetClass).apply {
            putExtra(ConsoleActivity.EXTRA_TOOL_ID, tool.id)
        }
    }

    private fun launchTool(tool: PwnTool) {
        startActivity(intentForTool(tool))
    }

    private fun pinShortcut(tool: PwnTool) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            Toast.makeText(this, "Home-screen pinning not supported by launcher.", Toast.LENGTH_SHORT).show()
            return
        }
        val launchIntent = intentForTool(tool).apply {
            action = Intent.ACTION_VIEW
        }
        val shortcut = ShortcutInfoCompat.Builder(this, "pwn2_${tool.id}")
            .setShortLabel(tool.title)
            .setLongLabel("${tool.title} (Pwn Phone 2)")
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_pwn2_launcher))
            .setIntent(launchIntent)
            .build()
        ShortcutManagerCompat.requestPinShortcut(this, shortcut, null)
        Toast.makeText(this, "Pinned ${tool.title} shortcut.", Toast.LENGTH_SHORT).show()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private inner class ToolAdapter(
        private val onClick: (PwnTool) -> Unit,
        private val onLongClick: (PwnTool) -> Unit
    ) : RecyclerView.Adapter<ToolAdapter.VH>() {

        private var items: List<PwnTool> = emptyList()

        fun submit(newItems: List<PwnTool>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val card = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#141B24"))
                    cornerRadius = dp(12).toFloat()
                    setStroke(dp(1), Color.parseColor("#243040"))
                }
                setPadding(dp(14), dp(14), dp(14), dp(14))
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(dp(5), dp(5), dp(5), dp(5))
                }
            }
            val badge = TextView(parent.context).apply {
                textSize = 10f
                typeface = Typeface.MONOSPACE
            }
            val title = TextView(parent.context).apply {
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#E6EDF3"))
                setPadding(0, dp(4), 0, dp(4))
            }
            val sub = TextView(parent.context).apply {
                textSize = 11f
                setTextColor(Color.parseColor("#8B949E"))
                setLines(2)
            }
            card.addView(badge)
            card.addView(title)
            card.addView(sub)
            return VH(card, badge, title, sub)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.badge.text = item.category.label.uppercase()
            holder.badge.setTextColor(item.accentHex)
            holder.title.text = item.title
            holder.sub.text = item.subtitle
            holder.itemView.setOnClickListener { onClick(item) }
            holder.itemView.setOnLongClickListener {
                onLongClick(item)
                true
            }
        }

        inner class VH(
            root: LinearLayout,
            val badge: TextView,
            val title: TextView,
            val sub: TextView
        ) : RecyclerView.ViewHolder(root)
    }
}
