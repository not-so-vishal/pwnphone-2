package com.notsovishal.pwnphone2

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private val bgExecutor = Executors.newSingleThreadExecutor()
    private lateinit var statusLine1: TextView
    private lateinit var statusLine2: TextView
    private lateinit var adapter: ToolAdapter
    private var selectedCategory = ToolCategory.ALL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0F14"))
            setPadding(dp(16), dp(14), dp(16), dp(12))
        }

        // Top header row
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleTv = TextView(this).apply {
            text = "PWN PHONE 2"
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E676"))
        }
        val subtitleTv = TextView(this).apply {
            text = "raphael • RockzzZ v1 • Kali Suite"
            textSize = 12f
            setTextColor(Color.parseColor("#8B949E"))
        }
        titleCol.addView(titleTv)
        titleCol.addView(subtitleTv)

        val refreshBtn = MaterialButton(this).apply {
            text = "Sync"
            textSize = 12f
            setOnClickListener { refreshStatus() }
        }
        val stopAllBtn = MaterialButton(this).apply {
            text = "Restore All"
            textSize = 12f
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

        // Status card
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#141B24"))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.parseColor("#243040"))
            }
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
                bottomMargin = dp(10)
            }
        }
        statusLine1 = TextView(this).apply {
            text = "Kernel: checking..."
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
            ).apply { bottomMargin = dp(10) }
        }
        val chipGroup = ChipGroup(this).apply { isSingleSelection = true }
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
            text = "Tap to launch • Long-press any tool to pin to home screen"
            textSize = 11f
            setTextColor(Color.parseColor("#8B949E"))
            setPadding(dp(2), 0, 0, dp(8))
        }
        root.addView(tipTv)

        // Tool grid
        val recycler = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, 2)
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
                statusLine1.text = "Kernel: ${st.kernel}"
                statusLine2.text =
                    "Wi-Fi:${st.wifiMode} | Ext:${st.extWifi} | BT:${st.btHci} | HID:${st.usbHid} | CAN:${st.can}"
            }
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

    private fun launchTool(tool: PwnTool) {
        val intent = Intent(this, ConsoleActivity::class.java).apply {
            putExtra(ConsoleActivity.EXTRA_TOOL_ID, tool.id)
        }
        startActivity(intent)
    }

    private fun pinShortcut(tool: PwnTool) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            Toast.makeText(this, "Home-screen pinning not supported by launcher.", Toast.LENGTH_SHORT).show()
            return
        }
        val launchIntent = Intent(this, ConsoleActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(ConsoleActivity.EXTRA_TOOL_ID, tool.id)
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
                setPadding(dp(12), dp(12), dp(12), dp(12))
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
                minLines = 2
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
