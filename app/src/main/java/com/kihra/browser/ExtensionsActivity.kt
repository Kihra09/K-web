package com.kihra.browser

import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

/** Extensions.exe: add Firefox extensions (from a link or a .xpi file), turn them on/off, allow in private tabs, remove. */
class ExtensionsActivity : AppCompatActivity() {
    private val INK = 0xFF4B2BC4.toInt()
    private val SOFT = 0xFF7A5CC8.toInt()
    private val BORDER = 0xFF5A32C8.toInt()
    private val CARD = 0xFFFBEFFF.toInt()
    private val PINK = 0xFFFFD1F0.toInt()
    private val CYAN = 0xFFBFF6F0.toInt()
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private class Act(val label: String, val run: () -> Unit)

    private lateinit var p: SharedPreferences
    private lateinit var rt: GeckoRuntime
    private var exts: List<WebExtension> = emptyList()
    private lateinit var adapter: BaseAdapter
    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) installFromUri(uri)
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun box(fill: Int, stroke: Int, w: Int = 3) = GradientDrawable().apply { setColor(fill); setStroke(dp(w), stroke) }
    private val ctl: WebExtensionController get() = rt.webExtensionController

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        p = Cfg.prefs(this)
        rt = GeckoHolder.get(this, p.getBoolean("adblock", true))
        title = "Extensions.exe \u2661"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = Cfg.patternBg(this)
        root.addView(TextView(this).apply {
            text = "Add Firefox extensions. Paste a link from addons.mozilla.org (or a .xpi link), or pick a .xpi file. " +
                "Extensions that change pages (dark mode, ad block, video tools) work; toolbar popups are not supported yet."
            textSize = 14f; setTextColor(SOFT); setPadding(dp(16), dp(14), dp(16), dp(8))
        })
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(dp(12), 0, dp(12), dp(4))
        row.addView(btn("Add from link", CYAN) { askLink() })
        row.addView(btn("Add from file", PINK) { pick.launch(arrayOf("*/*")) })
        root.addView(row)

        val lv = ListView(this)
        lv.divider = null
        lv.setPadding(dp(12), dp(8), dp(12), dp(12))
        lv.clipToPadding = false
        adapter = object : BaseAdapter() {
            override fun getCount() = exts.size
            override fun getItem(i: Int) = exts[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, cv: View?, parent: ViewGroup): View = card(exts[i])
        }
        lv.adapter = adapter
        root.addView(lv, LinearLayout.LayoutParams(MATCH, MATCH))
        setContentView(root)
        refresh()
        if (b == null) intent.getStringExtra("xpi")?.let { installFromUri(Uri.parse(it)) }
    }

    private fun btn(label: String, fill: Int, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label; textSize = 14f; setTextColor(INK); gravity = Gravity.CENTER
        background = box(fill, BORDER, 2)
        setPadding(dp(8), dp(10), dp(8), dp(10))
        layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(8) }
        setOnClickListener { onClick() }
    }

    private fun refresh() {
        ctl.list().accept({ l ->
            exts = l ?: emptyList()
            runOnUiThread { adapter.notifyDataSetChanged() }
            null
        }, { _ -> null })
    }

    private fun card(e: WebExtension): View {
        val md = e.metaData
        val wrap = LinearLayout(this)
        wrap.setPadding(0, 0, 0, dp(10))
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = box(if (md.enabled) CARD else 0xFFEDE6F5.toInt(), BORDER)
        c.setPadding(dp(12), dp(10), dp(12), dp(10))
        c.addView(TextView(this).apply {
            text = (md.name ?: e.id); textSize = 16f; setTextColor(INK); setTypeface(null, Typeface.BOLD)
        })
        c.addView(TextView(this).apply {
            text = (if (md.enabled) "on" else "off") + "  \u00B7  v" + (md.version ?: "?") + (if (e.isBuiltIn) "  \u00B7  built in" else "")
            textSize = 13f; setTextColor(SOFT); setPadding(0, dp(4), 0, 0)
        })
        c.setOnClickListener { actions(e) }
        wrap.addView(c, LinearLayout.LayoutParams(MATCH, WRAP))
        return wrap
    }

    private fun actions(e: WebExtension) {
        val md = e.metaData
        val list = mutableListOf<Act>()
        list.add(Act(if (md.enabled) "Turn off" else "Turn on") {
            val r = if (md.enabled) ctl.disable(e, WebExtensionController.EnableSource.USER)
            else ctl.enable(e, WebExtensionController.EnableSource.USER)
            r.accept({ _ -> refresh(); null }, { x -> toastErr(x); null })
        })
        list.add(Act(if (md.allowedInPrivateBrowsing) "Block in private tabs" else "Allow in private tabs") {
            ctl.setAllowedInPrivateBrowsing(e, !md.allowedInPrivateBrowsing).accept({ _ -> refresh(); null }, { x -> toastErr(x); null })
        })
        val opt = md.optionsPageUrl
        if (!opt.isNullOrEmpty()) list.add(Act("Open its settings page") {
            startActivity(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_VIEW).setData(Uri.parse(opt)))
        })
        if (!e.isBuiltIn) list.add(Act("Remove") {
            ctl.uninstall(e).accept({ _ -> runOnUiThread { Pop.show(this, "Removed \u2661") }; refresh(); null }, { x -> toastErr(x); null })
        })
        AlertDialog.Builder(this).setTitle(md.name ?: e.id)
            .setItems(list.map { it.label }.toTypedArray()) { _, i -> list[i].run() }
            .setNegativeButton("Close", null).show()
    }

    private fun toastErr(x: Throwable?) { runOnUiThread { Pop.show(this, "Failed: " + (x?.message ?: "unknown")) } }

    private fun toXpi(s: String): String? {
        val t = s.trim()
        if (!t.startsWith("http")) return null
        if (t.substringBefore('?').endsWith(".xpi")) return t
        val m = Regex("addons\\.mozilla\\.org/(?:[A-Za-z_-]+/)?(?:firefox/)?addon/([^/?#]+)").find(t) ?: return null
        return "https://addons.mozilla.org/firefox/downloads/latest/" + m.groupValues[1] + "/latest.xpi"
    }

    private fun askLink() {
        val e = EditText(this)
        e.hint = "https://addons.mozilla.org/.../addon/..."
        e.setSingleLine()
        e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        val box = LinearLayout(this)
        box.setPadding(dp(20), dp(8), dp(20), 0)
        box.addView(e, LinearLayout.LayoutParams(MATCH, WRAP))
        AlertDialog.Builder(this).setTitle("Paste an extension link").setView(box)
            .setPositiveButton("Next") { _, _ ->
                val x = toXpi(e.text.toString())
                if (x == null) Pop.show(this, "That is not an addons.mozilla.org or .xpi link")
                else confirmInstall(x, x)
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun installFromUri(uri: Uri) {
        Thread {
            try {
                val f = File(cacheDir, "ext-" + System.currentTimeMillis() + ".xpi")
                contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                runOnUiThread { confirmInstall(uri.lastPathSegment ?: "extension file", Uri.fromFile(f).toString()) }
            } catch (x: Exception) { toastErr(x) }
        }.start()
    }

    private fun confirmInstall(label: String, target: String) {
        AlertDialog.Builder(this).setTitle("Add this extension? \u2661")
            .setMessage("Extensions can read and change the pages you visit. Only add ones you trust.\n\n$label")
            .setPositiveButton("Add") { _, _ -> doInstall(target) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun doInstall(target: String) {
        Pop.show(this, "Adding the extension...")
        ExtHost.allow = true
        ctl.install(target).accept({ ext ->
            ExtHost.allow = false
            runOnUiThread { Pop.show(this, "Added " + (ext?.metaData?.name ?: "extension") + " \u2661") }
            refresh()
            null
        }, { x ->
            ExtHost.allow = false
            toastErr(x)
            null
        })
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
