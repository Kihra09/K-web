package com.kihra.browser

import android.content.SharedPreferences
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class SettingsActivity : AppCompatActivity() {
    private lateinit var p: SharedPreferences

    private val bgPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) saveBg(uri)
    }

    private val importPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) importBookmarks(uri)
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        p = Cfg.prefs(this)
        title = "Settings"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 24, 40, 60) }
        setContentView(ScrollView(this).apply { addView(col) })

        fun header(t: String) = col.addView(TextView(this).apply {
            text = t; textSize = 13f; setTextColor(0xFF9E9EFF.toInt()); setPadding(0, 40, 0, 8)
        })
        fun sw(label: String, key: String, def: Boolean, note: String? = null) = col.addView(SwitchCompat(this).apply {
            text = label; isChecked = p.getBoolean(key, def); setPadding(0, 16, 0, 16)
            setOnCheckedChangeListener { _, c ->
                p.edit().putBoolean(key, c).apply()
                if (note != null) Toast.makeText(this@SettingsActivity, note, Toast.LENGTH_SHORT).show()
            }
        })
        fun btn(label: String, onClick: () -> Unit) = col.addView(Button(this).apply {
            text = label; isAllCaps = false; setOnClickListener { onClick() }
        })

        header("GENERAL")
        sw("Address bar at bottom", "bar_bottom", false)
        sw("Ad & tracker blocking", "adblock", true, "Restart the app to apply")
        sw("Keep screen on", "keep_on", false)
        sw("Clear history when app closes", "clear_exit", false)
        sw("Show only the site name in the address bar", "host_only", false)
        col.addView(TextView(this).apply { text = "Search engine"; setPadding(0, 24, 0, 0) })
        val names = Cfg.engines.keys.toList()
        col.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@SettingsActivity, android.R.layout.simple_spinner_dropdown_item, names)
            setSelection(names.indexOf(p.getString("engine", "DuckDuckGo")).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(a: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    p.edit().putString("engine", names[pos]).apply()
                }
                override fun onNothingSelected(a: AdapterView<*>?) {}
            }
        })

        btn("Homepage (new tabs)") {
            val input = android.widget.EditText(this).apply {
                setText(p.getString("home", ""))
                hint = "https://...  (blank = start page)"
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            }
            AlertDialog.Builder(this).setTitle("Homepage").setView(input)
                .setPositiveButton("Save") { _, _ ->
                    p.edit().putString("home", input.text.toString().trim()).apply(); toast("Saved")
                }
                .setNegativeButton("Cancel", null).show()
        }

        btn("Set K-web as default browser") {
            startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        }
        btn("Export bookmarks to Downloads") { exportBookmarks() }
        btn("Import bookmarks (text file)") { importPicker.launch("text/plain") }

        header("THEME")
        btn("Toolbar color") { pickColor("c_bar", Cfg.D_BAR, "Toolbar color") }
        btn("Text & icon color") { pickColor("c_text", Cfg.D_TEXT, "Text & icon color") }
        btn("Accent color") { pickColor("c_accent", Cfg.D_ACC, "Accent color") }
        btn("Start page color") { pickColor("c_bg", Cfg.D_BG, "Start page color") }
        btn("Set background image / GIF") { bgPicker.launch("image/*") }
        btn("Remove background") { File(filesDir, "theme_bg").delete(); toast("Background removed") }
        btn("Reset theme") {
            p.edit().remove("c_bar").remove("c_text").remove("c_accent").remove("c_bg").apply()
            File(filesDir, "theme_bg").delete(); toast("Theme reset")
        }

        header("PRIVACY")
        btn("Clear history") { Db(this).clear("history"); toast("History cleared") }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun importBookmarks(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            val db = Db(this)
            var n = 0
            for (block in text.split(Regex("\\n\\s*\\n"))) {
                val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
                val url = lines.lastOrNull { it.startsWith("http") } ?: continue
                db.addBookmark(url, lines.first())
                n++
            }
            toast("Imported $n bookmarks")
        } catch (e: Exception) { toast("Import failed") }
    }

    private fun exportBookmarks() {
        val rows = Db(this).list("bookmarks")
        if (rows.isEmpty()) { toast("No bookmarks to export"); return }
        try {
            val cv = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, "K-web-bookmarks.txt")
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)!!
            contentResolver.openOutputStream(uri)!!.use { o ->
                o.write(rows.joinToString("\n\n") { (u, t) -> t.ifEmpty { u } + "\n" + u }.toByteArray())
            }
            toast("Saved K-web-bookmarks.txt to Downloads")
        } catch (e: Exception) { toast("Export failed") }
    }

    private fun saveBg(uri: Uri) {
        try {
            val tmp = File(filesDir, "theme_bg.tmp")
            contentResolver.openInputStream(uri)?.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            Files.move(tmp.toPath(), File(filesDir, "theme_bg").toPath(), StandardCopyOption.REPLACE_EXISTING)
            toast("Background set")
        } catch (e: Exception) { toast("Could not use that file") }
    }

    private fun pickColor(key: String, def: Int, label: String) {
        val cur = p.getInt(key, def)
        val rgb = intArrayOf(Color.red(cur), Color.green(cur), Color.blue(cur))
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 0) }
        val prev = View(this).apply {
            setBackgroundColor(cur)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 120)
        }
        box.addView(prev)
        for ((i, n) in listOf("Red", "Green", "Blue").withIndex()) {
            box.addView(TextView(this).apply { text = n; setPadding(0, 16, 0, 0) })
            box.addView(SeekBar(this).apply {
                max = 255; progress = rgb[i]
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, v: Int, u: Boolean) {
                        rgb[i] = v; prev.setBackgroundColor(Color.rgb(rgb[0], rgb[1], rgb[2]))
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            })
        }
        AlertDialog.Builder(this).setTitle(label).setView(box)
            .setPositiveButton("Save") { _, _ -> p.edit().putInt(key, Color.rgb(rgb[0], rgb[1], rgb[2])).apply() }
            .setNegativeButton("Cancel", null).show()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
