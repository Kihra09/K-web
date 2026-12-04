package com.kihra.browser

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class DownloadsActivity : AppCompatActivity() {
    private val INK = 0xFF4B2BC4.toInt()
    private val SOFT = 0xFF7A5CC8.toInt()
    private val BORDER = 0xFF5A32C8.toInt()
    private val CARD = 0xFFFBEFFF.toInt()
    private val PINK = 0xFFFFD1F0.toInt()
    private val CYAN = 0xFFBFF6F0.toInt()
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var db: Db
    private val rows = mutableListOf<Dl>()
    private lateinit var adapter: BaseAdapter
    private lateinit var empty: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { reload(); handler.postDelayed(this, 700) }
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun box(fill: Int, stroke: Int, w: Int = 3) =
        GradientDrawable().apply { setColor(fill); setStroke(dp(w), stroke) }

    private fun size(b: Long): String =
        if (b < 1024) "$b B" else if (b < 1048576) "%.0f KB".format(b / 1024.0) else if (b < 1073741824) "%.1f MB".format(b / 1048576.0) else "%.2f GB".format(b / 1073741824.0)

    private class Holder(val name: TextView, val info: TextView, val bar: ProgressBar, val b1: Button, val b2: Button, val b3: Button)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        title = "Downloads.exe \u2661"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        db = Db(this)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = Cfg.patternBg(this@DownloadsActivity) }
        empty = TextView(this).apply {
            text = "Nothing here yet \u2661\nDownloads you start will show up here.\nIf your signal drops, they pause and pick up where they stopped."
            textSize = 15f; setTextColor(SOFT); setPadding(dp(24), dp(40), dp(24), 0)
        }
        val lv = ListView(this)
        lv.divider = null
        lv.setPadding(dp(12), dp(12), dp(12), dp(12))
        lv.clipToPadding = false
        adapter = object : BaseAdapter() {
            override fun getCount() = rows.size
            override fun getItem(i: Int) = rows[i]
            override fun getItemId(i: Int) = rows[i].id
            override fun getView(i: Int, cv: View?, parent: ViewGroup): View {
                val v = cv ?: build()
                bind(v.tag as Holder, rows[i])
                return v
            }
        }
        lv.adapter = adapter
        root.addView(empty)
        root.addView(lv, LinearLayout.LayoutParams(MATCH, MATCH))
        setContentView(root)
    }

    private fun build(): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(CARD, BORDER)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = ViewGroup.MarginLayoutParams(MATCH, WRAP)
        }
        val name = TextView(this).apply { textSize = 16f; setTextColor(INK); setTypeface(null, Typeface.BOLD); maxLines = 2 }
        val info = TextView(this).apply { textSize = 13f; setTextColor(SOFT); setPadding(0, dp(4), 0, dp(6)) }
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progressTintList = ColorStateList.valueOf(0xFFFF7ED8.toInt())
            progressBackgroundTintList = ColorStateList.valueOf(0xFFE3D6F2.toInt())
        }
        val btns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, 0) }
        fun mk(): Button = Button(this).apply {
            isAllCaps = false; textSize = 13f; setTextColor(INK); stateListAnimator = null
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_pressed), box(CYAN, BORDER, 2))
                addState(intArrayOf(), box(PINK, BORDER, 2))
            }
            minHeight = 0; minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(6) }
        }
        val b1 = mk(); val b2 = mk(); val b3 = mk()
        btns.addView(b1); btns.addView(b2); btns.addView(b3)
        card.addView(name); card.addView(info); card.addView(bar); card.addView(btns)
        card.tag = Holder(name, info, bar, b1, b2, b3)
        // spacing between cards
        val wrap = LinearLayout(this).apply { setPadding(0, 0, 0, dp(12)) }
        wrap.addView(card, LinearLayout.LayoutParams(MATCH, WRAP))
        wrap.tag = card.tag
        return wrap
    }

    private fun bind(h: Holder, d: Dl) {
        h.name.text = d.name
        val pct = if (d.total > 0) (d.done * 100 / d.total).toInt() else 0
        h.bar.isIndeterminate = d.status == "DOWNLOADING" && d.total <= 0
        h.bar.progress = if (d.total > 0) (d.done * 1000 / d.total).toInt() else 0
        h.bar.visibility = if (d.status == "DONE") View.GONE else View.VISIBLE
        h.b3.visibility = View.VISIBLE
        val bps = DownloadHub.speed[d.id] ?: 0L
        when (d.status) {
            "DOWNLOADING", "QUEUED" -> {
                val eta = if (bps > 0 && d.total > d.done) {
                    val s = (d.total - d.done) / bps
                    if (s >= 60) "${s / 60}m ${s % 60}s left" else "${s}s left"
                } else ""
                h.info.text = (if (d.total > 0) "$pct%  \u00B7  ${size(d.done)} of ${size(d.total)}" else size(d.done)) +
                    (if (bps > 0) "  \u00B7  ${size(bps)}/s" else "") + (if (eta.isNotEmpty()) "  \u00B7  $eta" else "")
                set(h.b1, "\u275A\u275A Pause") { DownloadHub.send(this, DownloadService.ACT_PAUSE, d.id) }
                set(h.b2, "\u2715 Cancel") { confirmCancel(d) }
                h.b3.visibility = View.GONE
            }
            "WAITING" -> {
                h.info.text = (d.error.ifEmpty { "Waiting for connection" }) + "  \u00B7  ${size(d.done)} saved safely"
                set(h.b1, "\u275A\u275A Pause") { DownloadHub.send(this, DownloadService.ACT_PAUSE, d.id) }
                set(h.b2, "\u2715 Cancel") { confirmCancel(d) }
                h.b3.visibility = View.GONE
            }
            "PAUSED" -> {
                h.info.text = "Paused at $pct%  \u00B7  ${size(d.done)} saved"
                set(h.b1, "\u25B6 Resume") { DownloadHub.send(this, DownloadService.ACT_RESUME, d.id) }
                set(h.b2, "\u2715 Cancel") { confirmCancel(d) }
                h.b3.visibility = View.GONE
            }
            "FAILED" -> {
                h.info.text = "Failed: " + d.error + "  \u00B7  ${size(d.done)} saved"
                set(h.b1, "\u21BB Retry") { DownloadHub.send(this, DownloadService.ACT_RESUME, d.id) }
                set(h.b2, "\u2715 Remove") { DownloadHub.send(this, DownloadService.ACT_CANCEL, d.id) }
                set(h.b3, "Open page") { setResult(RESULT_OK, Intent().putExtra("url", d.url)); finish() }
            }
            else -> { // DONE
                h.info.text = size(d.total) + "  \u00B7  saved to Downloads \u2661"
                set(h.b1, "Open") { openFile(d) }
                set(h.b2, "Share") { shareFile(d) }
                set(h.b3, "Delete") { confirmDelete(d) }
            }
        }
    }

    private fun set(b: Button, label: String, onClick: () -> Unit) {
        b.text = label
        b.setOnClickListener { onClick() }
    }

    private fun confirmCancel(d: Dl) {
        AlertDialog.Builder(this).setTitle("Cancel this download?")
            .setMessage("The part that's already saved will be thrown away.")
            .setPositiveButton("Cancel it") { _, _ -> DownloadHub.send(this, DownloadService.ACT_CANCEL, d.id) }
            .setNegativeButton("Keep going", null).show()
    }

    private fun confirmDelete(d: Dl) {
        AlertDialog.Builder(this).setTitle("Delete " + d.name + "?")
            .setMessage("This removes the file from your Downloads folder too.")
            .setPositiveButton("Delete") { _, _ ->
                try { contentResolver.delete(Uri.parse(d.finalUri), null, null) } catch (e: Exception) { }
                db.removeDownload(d.id)
                reload()
            }
            .setNegativeButton("Keep", null).show()
    }

    private fun openFile(d: Dl) {
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(d.finalUri), d.mime.ifEmpty { "*/*" })
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        } catch (e: Exception) { Toast.makeText(this, "No app can open this file", Toast.LENGTH_SHORT).show() }
    }

    private fun shareFile(d: Dl) {
        try {
            val i = Intent(Intent.ACTION_SEND).setType(d.mime.ifEmpty { "*/*" })
                .putExtra(Intent.EXTRA_STREAM, Uri.parse(d.finalUri))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(i, null))
        } catch (e: Exception) { Toast.makeText(this, "Could not share this file", Toast.LENGTH_SHORT).show() }
    }

    private fun reload() {
        val fresh = db.listDownloads()
        rows.clear()
        rows.addAll(fresh)
        adapter.notifyDataSetChanged()
        empty.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onResume() { super.onResume(); handler.post(tick) }
    override fun onPause() { handler.removeCallbacks(tick); super.onPause() }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, 1, 0, "Clear finished")
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == 1) { db.clearFinishedDownloads(); reload(); return true }
        return super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
