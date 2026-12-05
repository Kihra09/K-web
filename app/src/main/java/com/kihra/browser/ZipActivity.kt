package com.kihra.browser

import android.content.ContentValues
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.util.zip.ZipFile

/** Zip.exe: a little file manager for downloaded zip files. Browse, open single files, or extract everything. */
class ZipActivity : AppCompatActivity() {
    private class Ent(val path: String, val size: Long)

    private val INK = 0xFF4B2BC4.toInt()
    private val SOFT = 0xFF7A5CC8.toInt()
    private val BORDER = 0xFF5A32C8.toInt()
    private val CARD = 0xFFFBEFFF.toInt()
    private val PINK = 0xFFFFD1F0.toInt()

    private lateinit var cache: File
    private var zip: ZipFile? = null
    private val all = mutableListOf<Ent>()
    private val shown = mutableListOf<String>()
    private lateinit var adapter: ArrayAdapter<String>
    private lateinit var pathView: TextView
    private var cwd = ""
    private var zipName = "archive.zip"
    private var base = "archive"
    private val ui = Handler(Looper.getMainLooper())

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun box(fill: Int, stroke: Int, w: Int = 2) = GradientDrawable().apply { setColor(fill); setStroke(dp(w), stroke) }
    private fun size(b: Long): String =
        if (b < 0) "" else if (b < 1024) "$b B" else if (b < 1048576) "%.0f KB".format(b / 1024.0) else "%.1f MB".format(b / 1048576.0)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val uri = intent.data
        if (uri == null) { finish(); return }
        zipName = intent.getStringExtra("name") ?: "archive.zip"
        base = zipName.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9 _.-]"), "_").ifEmpty { "archive" }
        title = "Zip.exe \u2661"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = Cfg.patternBg(this@ZipActivity) }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(10), dp(12), dp(6))
        }
        pathView = TextView(this).apply {
            textSize = 14f; setTextColor(SOFT)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val extractBtn = TextView(this).apply {
            text = "Extract all"; textSize = 14f; setTextColor(INK)
            background = box(PINK, BORDER)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnClickListener { extractAll() }
        }
        bar.addView(pathView); bar.addView(extractBtn)
        val lv = ListView(this)
        lv.divider = null
        lv.setPadding(dp(12), dp(4), dp(12), dp(12))
        lv.clipToPadding = false
        adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, shown) {
            override fun getView(pos: Int, cv: View?, parent: ViewGroup): View {
                val v = super.getView(pos, cv, parent) as TextView
                val item = getItem(pos) ?: ""
                val isDir = item.endsWith("/")
                v.text = (if (isDir) "\uD83D\uDCC1 " else "") + item.removeSuffix("/") + sizeOf(item)
                v.setTextColor(INK); v.textSize = 15f
                v.background = box(CARD, BORDER)
                v.setPadding(dp(12), dp(12), dp(12), dp(12))
                return v
            }
        }
        lv.adapter = adapter
        lv.setOnItemClickListener { _, _, i, _ -> onPick(shown[i]) }
        lv.setOnItemLongClickListener { _, _, i, _ ->
            val s = shown[i]
            if (!s.endsWith("/")) extractOne(cwd + s, false)
            true
        }
        root.addView(bar)
        root.addView(lv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (cwd.isNotEmpty()) up() else finish() }
        })

        Thread {
            try {
                cache = File(cacheDir, "open.zip")
                contentResolver.openInputStream(uri)?.use { i -> cache.outputStream().use { o -> i.copyTo(o) } }
                val z = ZipFile(cache)
                zip = z
                val en = z.entries()
                while (en.hasMoreElements()) {
                    val e = en.nextElement()
                    if (!e.name.contains("..") && !e.name.startsWith("/")) all.add(Ent(e.name, e.size))
                }
                ui.post { refresh() }
            } catch (e: Exception) {
                ui.post { Toast.makeText(this, "Could not open this zip", Toast.LENGTH_SHORT).show(); finish() }
            }
        }.start()
    }

    private fun sizeOf(item: String): String {
        if (item.endsWith("/")) return ""
        val e = all.firstOrNull { it.path == cwd + item } ?: return ""
        val s = size(e.size)
        return if (s.isEmpty()) "" else "  ($s)"
    }

    private fun refresh() {
        val dirs = LinkedHashSet<String>()
        val files = mutableListOf<String>()
        for (e in all) {
            if (!e.path.startsWith(cwd)) continue
            val rest = e.path.removePrefix(cwd)
            if (rest.isEmpty()) continue
            if (rest.contains('/')) dirs.add(rest.substringBefore('/') + "/")
            else files.add(rest)
        }
        shown.clear()
        shown.addAll(dirs.sorted())
        shown.addAll(files.sorted())
        adapter.notifyDataSetChanged()
        pathView.text = "/" + cwd + "   \u2022  " + all.size + " items in " + zipName
    }

    private fun up() {
        cwd = cwd.removeSuffix("/").substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
        refresh()
    }

    private fun onPick(item: String) {
        if (item.endsWith("/")) { cwd += item; refresh() } else extractOne(cwd + item, true)
    }

    /** Copies one entry into Downloads/<zip name>/... and (optionally) opens it. */
    private fun extractOne(path: String, thenOpen: Boolean) {
        val z = zip ?: return
        Toast.makeText(this, "Extracting...", Toast.LENGTH_SHORT).show()
        Thread {
            val uri = writeEntry(z, path)
            ui.post {
                if (uri == null) Toast.makeText(this, "Could not extract that file", Toast.LENGTH_SHORT).show()
                else if (thenOpen) FileOpener.open(this, uri, path.substringAfterLast('/'), "")
                else Toast.makeText(this, "Saved to Downloads/$base \u2661", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun writeEntry(z: ZipFile, path: String): Uri? {
        return try {
            val entry = z.getEntry(path) ?: return null
            val dir = path.substringBeforeLast('/', "")
            val name = path.substringAfterLast('/')
            val cv = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, FileNames.mimeFor(name, null))
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + base + (if (dir.isEmpty()) "" else "/$dir"))
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: return null
            val out = contentResolver.openOutputStream(uri) ?: return null
            out.use { o -> z.getInputStream(entry).use { it.copyTo(o) } }
            cv.clear()
            cv.put(MediaStore.Downloads.IS_PENDING, 0)
            contentResolver.update(uri, cv, null, null)
            uri
        } catch (e: Exception) { null }
    }

    private fun extractAll() {
        val z = zip ?: return
        val files = all.filter { !it.path.endsWith("/") }
        if (files.isEmpty()) { Toast.makeText(this, "Nothing to extract", Toast.LENGTH_SHORT).show(); return }
        val dlg = AlertDialog.Builder(this).setTitle("Extracting \u2661").setMessage("0 / " + files.size).setCancelable(false).create()
        dlg.show()
        Thread {
            var ok = 0
            files.forEachIndexed { i, e ->
                if (writeEntry(z, e.path) != null) ok++
                ui.post { dlg.setMessage((i + 1).toString() + " / " + files.size) }
            }
            ui.post {
                dlg.dismiss()
                Toast.makeText(this, "Extracted $ok files to Downloads/$base \u2661", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean { menu.add(0, 1, 0, "Up one folder"); return true }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == 1) { if (cwd.isNotEmpty()) up(); return true }
        return super.onOptionsItemSelected(item)
    }

    override fun onDestroy() {
        try { zip?.close() } catch (e: Exception) { }
        if (::cache.isInitialized) cache.delete()
        super.onDestroy()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
