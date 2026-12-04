package com.kihra.browser

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Sites.exe: every location / notification / camera decision K-web remembers, with a reset button. */
class SitesActivity : AppCompatActivity() {
    private val INK = 0xFF4B2BC4.toInt()
    private val SOFT = 0xFF7A5CC8.toInt()
    private val BORDER = 0xFF5A32C8.toInt()
    private val CARD = 0xFFFBEFFF.toInt()
    private val PINK = 0xFFFFD1F0.toInt()
    private lateinit var db: Db
    private val rows = mutableListOf<Triple<String, String, Int>>()
    private lateinit var adapter: BaseAdapter
    private lateinit var empty: TextView

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun box(fill: Int, stroke: Int, w: Int = 3) = GradientDrawable().apply { setColor(fill); setStroke(dp(w), stroke) }

    private fun label(perm: String) = when (perm) {
        "geo" -> "Location"
        "notif" -> "Notifications"
        "media" -> "Camera / microphone"
        else -> perm
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        title = "Sites.exe \u2661"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        db = Db(this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = Cfg.patternBg(this@SitesActivity) }
        empty = TextView(this).apply {
            text = "No saved decisions yet \u2661\nWhen a site asks for your location, camera or notifications, your answer is remembered here."
            textSize = 15f; setTextColor(SOFT); setPadding(dp(24), dp(40), dp(24), 0)
        }
        val lv = ListView(this)
        lv.divider = null
        lv.setPadding(dp(12), dp(12), dp(12), dp(12))
        lv.clipToPadding = false
        adapter = object : BaseAdapter() {
            override fun getCount() = rows.size
            override fun getItem(i: Int) = rows[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, cv: View?, parent: ViewGroup): View {
                val r = rows[i]
                val wrap = LinearLayout(this@SitesActivity).apply { setPadding(0, 0, 0, dp(10)) }
                val card = LinearLayout(this@SitesActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    background = box(CARD, BORDER)
                    setPadding(dp(12), dp(10), dp(8), dp(10))
                }
                val txt = TextView(this@SitesActivity).apply {
                    text = r.first + "\n" + label(r.second) + ": " + (if (r.third == 1) "allowed \u2661" else "blocked")
                    textSize = 15f; setTextColor(INK)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val btn = TextView(this@SitesActivity).apply {
                    text = "Reset"; textSize = 14f; setTextColor(INK); gravity = android.view.Gravity.CENTER
                    background = box(PINK, BORDER, 2)
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    setOnClickListener { db.removePerm(r.first, r.second); reload() }
                }
                card.addView(txt); card.addView(btn)
                wrap.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                return wrap
            }
        }
        lv.adapter = adapter
        root.addView(empty)
        root.addView(lv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
        reload()
    }

    private fun reload() {
        rows.clear()
        rows.addAll(db.listPerms())
        adapter.notifyDataSetChanged()
        empty.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean { menu.add(0, 1, 0, "Reset all"); return true }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == 1) { db.clearPerms(); reload(); return true }
        return super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
