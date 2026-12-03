package com.kihra.browser

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class ListScreenActivity : AppCompatActivity() {
    private lateinit var kind: String
    private lateinit var db: Db
    private lateinit var adapter: ArrayAdapter<Pair<String, String>>

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        kind = if (intent.getStringExtra("kind") == "bookmarks") "bookmarks" else "history"
        db = Db(this)
        title = if (kind == "bookmarks") "Bookmarks" else "History"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val rows = db.list(kind).toMutableList()
        adapter = object : ArrayAdapter<Pair<String, String>>(
            this, android.R.layout.simple_list_item_2, android.R.id.text1, rows
        ) {
            override fun getView(pos: Int, cv: View?, parent: ViewGroup): View {
                val v = super.getView(pos, cv, parent)
                val r = getItem(pos)!!
                v.findViewById<TextView>(android.R.id.text1).apply { text = r.second.ifEmpty { r.first }; maxLines = 1; setTextColor(0xFF4B2BC4.toInt()) }
                v.findViewById<TextView>(android.R.id.text2).apply { text = r.first; maxLines = 1; setTextColor(0xFF7A5CC8.toInt()) }
                return v
            }
        }
        val lv = ListView(this)
        lv.background = Cfg.patternBg(this)
        lv.divider = android.graphics.drawable.ColorDrawable(0xFFB79BEA.toInt())
        lv.dividerHeight = 4
        lv.adapter = adapter
        lv.setOnItemClickListener { _, _, i, _ ->
            val r = adapter.getItem(i) ?: return@setOnItemClickListener
            setResult(RESULT_OK, Intent().putExtra("url", r.first))
            finish()
        }
        lv.setOnItemLongClickListener { _, _, i, _ ->
            val r = adapter.getItem(i) ?: return@setOnItemLongClickListener true
            AlertDialog.Builder(this).setMessage("Delete this entry?")
                .setPositiveButton("Delete") { _, _ -> db.remove(kind, r.first); adapter.remove(r) }
                .setNegativeButton("Cancel", null).show()
            true
        }
        setContentView(lv)
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, 1, 0, "Clear all")
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == 1) { db.clear(kind); adapter.clear(); return true }
        return super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
