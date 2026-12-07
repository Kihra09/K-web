package com.kihra.browser

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Tabs.exe: a grid of tab cards with thumbnails. Pinned tabs come first. */
class TabsPanel(
    private val act: AppCompatActivity,
    private val host: FrameLayout,
    private val tabs: () -> List<Tab>,
    private val current: () -> Tab?,
    private val colors: () -> IntArray,
    private val capture: (Tab, () -> Unit) -> Unit,
    private val onPick: (Tab) -> Unit,
    private val onClose: (Tab) -> Unit,
    private val onNew: (Boolean) -> Unit,
    private val extra: () -> String?,
    private val onExtra: () -> Unit,
    private val onExtraClose: () -> Unit,
    private val hide: () -> Boolean
) {
    private val panel: FrameLayout = host.findViewById(R.id.tabsPanel)
    private val card: LinearLayout = host.findViewById(R.id.tabsCard)
    private val head: LinearLayout = host.findViewById(R.id.tabsHead)
    private val titleV: TextView = host.findViewById(R.id.tabsTitle)
    private val newBtn: TextView = host.findViewById(R.id.tabsNewBtn)
    private val privBtn: TextView = host.findViewById(R.id.tabsPrivBtn)
    private val closeBtn: TextView = host.findViewById(R.id.tabsCloseBtn)
    private val grid: GridView = host.findViewById(R.id.tabsGrid)
    private lateinit var adapter: BaseAdapter

    private fun dp(n: Int) = (n * act.resources.displayMetrics.density).toInt()
    private fun pixel(fill: Int, stroke: Int, w: Int = 2) =
        GradientDrawable().apply { setColor(fill); setStroke(dp(w), stroke) }

    fun isOpen() = panel.visibility == View.VISIBLE

    private fun off(): Int = if (extra() != null) 1 else 0

    /** Player.exe shows up here like a tab. */
    private fun extraCard(): View {
        val c = colors()
        val ink = c[0]
        val bar = c[1]
        val bg = c[2]
        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = pixel(bg, 0xFFFF5FBF.toInt(), 3)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setOnClickListener { onExtra(); close() }
        }
        val thumb = FrameLayout(act).apply {
            setBackgroundColor(bar)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(104))
        }
        thumb.addView(TextView(act).apply {
            text = "\u266A"; textSize = 40f; setTextColor(ink); gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val name = TextView(act).apply {
            text = extra() ?: ""
            textSize = 13f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setTextColor(ink); setPadding(0, dp(6), 0, dp(6))
        }
        val stop = TextView(act).apply {
            text = "\u25A0 stop"; textSize = 13f; setTextColor(ink); gravity = Gravity.CENTER
            background = pixel(0xFFFFD1F0.toInt(), ink, 2)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40))
            setOnClickListener { onExtraClose(); refresh() }
        }
        box.addView(thumb); box.addView(name); box.addView(stop)
        return box
    }

    private fun ordered(): List<Tab> {
        val l = tabs()
        return l.filter { it.pinned } + l.filter { !it.pinned }
    }

    fun start() {
        adapter = object : BaseAdapter() {
            override fun getCount() = ordered().size + off()
            override fun getItem(i: Int): Any? = if (i < off()) null else ordered()[i - off()]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, cv: View?, parent: ViewGroup): View =
                if (i < off()) extraCard() else cardFor(ordered()[i - off()])
        }
        grid.adapter = adapter
        newBtn.setOnClickListener { onNew(false); close() }
        privBtn.setOnClickListener { onNew(true); close() }
        closeBtn.setOnClickListener { close() }
        panel.setOnClickListener { }
        applyTheme()
    }

    fun applyTheme() {
        val c = colors()
        val ink = c[0]
        val bar = c[1]
        val bg = c[2]
        val d = dp(5)
        val l = LayerDrawable(arrayOf(GradientDrawable().apply { setColor((ink and 0x00FFFFFF) or 0x66000000) }, pixel(bg, ink, 3)))
        l.setLayerInset(0, d, d, 0, 0)
        l.setLayerInset(1, 0, 0, d, d)
        card.background = l
        card.setPadding(dp(3), dp(3), dp(3) + d, dp(3) + d)
        head.setBackgroundColor(bar)
        titleV.setTextColor(ink)
        for (b in listOf(newBtn, privBtn, closeBtn)) {
            b.setTextColor(ink)
            b.background = pixel(0xFFFFD1F0.toInt(), ink, 2)
        }
        panel.setBackgroundColor(0xB3120A2A.toInt())
    }

    fun open() {
        applyTheme()
        val cur = current()
        if (cur != null && cur.url.isNotEmpty()) capture(cur) { refresh() }
        panel.visibility = View.VISIBLE
        refresh()
    }

    fun close() { panel.visibility = View.GONE }

    fun refresh() {
        if (!isOpen()) return
        titleV.text = "\u2605 Tabs.exe  (" + tabs().size + ")"
        adapter.notifyDataSetChanged()
    }

    private fun cardFor(t: Tab): View {
        val c = colors()
        val ink = c[0]
        val bar = c[1]
        val bg = c[2]
        val isCur = t === current()
        val fill = if (t.private) 0xFF2A0A3D.toInt() else bg
        val textColor = if (t.private) 0xFFFFD6F5.toInt() else ink
        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = pixel(fill, if (isCur) 0xFFFF5FBF.toInt() else ink, if (isCur) 4 else 2)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setOnClickListener { onPick(t); close() }
        }
        val thumbFrame = FrameLayout(act).apply {
            setBackgroundColor(bar)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(104))
        }
        val bmp = if (hide()) null else t.thumb
        if (bmp != null) {
            thumbFrame.addView(ImageView(act).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageBitmap(bmp)
            }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        } else {
            thumbFrame.addView(TextView(act).apply {
                text = if (hide()) "\u2605" else (t.label().firstOrNull()?.uppercase() ?: "?")
                textSize = 40f; setTextColor(ink); gravity = Gravity.CENTER
            }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        val name = TextView(act).apply {
            text = (if (t.pinned) "\u2605 " else "") + (if (t.private) "\u263E " else "") + (if (hide()) "tab" else t.label())
            textSize = 13f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setTextColor(textColor); setPadding(0, dp(6), 0, dp(6))
            if (isCur) setTypeface(null, Typeface.BOLD)
        }
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL }
        fun mk(label: String, onClick: () -> Unit): TextView = TextView(act).apply {
            text = label; textSize = 13f; setTextColor(ink); gravity = Gravity.CENTER
            background = pixel(0xFFFFD1F0.toInt(), ink, 2)
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(4) }
            setOnClickListener { onClick() }
        }
        row.addView(mk(if (t.pinned) "unpin" else "pin") { t.pinned = !t.pinned; refresh() })
        row.addView(mk("\u2715 close") { onClose(t) })
        box.addView(thumbFrame)
        box.addView(name)
        box.addView(row)
        return box
    }
}
