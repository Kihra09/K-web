package com.kihra.browser

import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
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
import org.mozilla.geckoview.StorageController
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class Preset(val name: String, val bar: Int, val ink: Int, val acc: Int, val bg: Int)

class SettingsActivity : AppCompatActivity() {
    private lateinit var p: SharedPreferences

    private val INK = 0xFF4B2BC4.toInt()
    private val SOFT = 0xFF7A5CC8.toInt()
    private val BORDER = 0xFF5A32C8.toInt()
    private val TITLE = 0xFFB79BEA.toInt()
    private val CARD = 0xFFFBEFFF.toInt()
    private val PINK = 0xFFFFD1F0.toInt()
    private val CYAN = 0xFFBFF6F0.toInt()
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private val presets = listOf(
        Preset("\u2661 Needy Pink", 0xFFE8D2F8.toInt(), 0xFF4B2BC4.toInt(), 0xFFFF7FD6.toInt(), 0xFFF4E6FC.toInt()),
        Preset("\u263E Midnight Stream", 0xFF1E1240.toInt(), 0xFFF3D9FF.toInt(), 0xFF7CF2E8.toInt(), 0xFF120A2A.toInt()),
        Preset("\u25A3 Classic 95", 0xFFC0C0C0.toInt(), 0xFF000080.toInt(), 0xFF008080.toInt(), 0xFFDFDFDF.toInt()),
        Preset("\u273F Mint Soda", 0xFFCFF7F0.toInt(), 0xFF1F5C7A.toInt(), 0xFF38C9E8.toInt(), 0xFFE9FFFB.toInt()),
        Preset("\u2605 Yami Kawaii", 0xFF2A1030.toInt(), 0xFFFFB3E6.toInt(), 0xFFFF4FA8.toInt(), 0xFF1A0A1E.toInt()),
        Preset("\u266A Strawberry Milk", 0xFFFFD6E8.toInt(), 0xFF8A2D5F.toInt(), 0xFFFF6FA8.toInt(), 0xFFFFF0F6.toInt())
    )

    private val bgPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) saveBg(uri)
    }

    private val importPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) importBookmarks(uri)
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun askText(title: String, initial: String, multiline: Boolean, secret: Boolean, onSave: (String) -> Unit) {
        val input = EditText(this).apply {
            setText(initial)
            inputType = when {
                secret -> android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                multiline -> android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                else -> android.text.InputType.TYPE_CLASS_TEXT
            }
            if (multiline) { minLines = 6; gravity = Gravity.TOP }
        }
        val wrap = FrameLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(input) }
        AlertDialog.Builder(this).setTitle(title).setView(wrap)
            .setPositiveButton("Save") { _, _ -> onSave(input.text.toString().trim()) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun toast(s: String) = Pop.show(this, s)

    private fun box(fill: Int, stroke: Int, w: Int = 3): GradientDrawable =
        BevelBox(fill, stroke, dp(w))

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        p = Cfg.prefs(this)
        title = "K-web \u2661 settings"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(40))
        }
        setContentView(ScrollView(this).apply { background = Cfg.patternBg(this@SettingsActivity); addView(col) })

        col.addView(TextView(this).apply {
            text = "K-web \u2661"; textSize = 36f; gravity = Gravity.CENTER; setTextColor(INK)
        })
        col.addView(TextView(this).apply {
            text = "~ make it yours, stay kawaii ~"; textSize = 14f; gravity = Gravity.CENTER
            setTextColor(SOFT); setPadding(0, 0, 0, dp(16))
        })

        // ---- General ----
        val adv = p.getBoolean("adv_settings", false)
        val general = card(col, "General.exe", true)
        sw(general, "Address bar at bottom", "bar_bottom", false)
        sw(general, "Keep screen on", "keep_on", false)
        if (adv) sw(general, "Show only the site name in the address bar", "host_only", false)
        sw(general, "8-bit tap sounds", "sfx", false)
        sw(general, "Download over Wi-Fi only", "dl_wifi", false)
        label(general, "Search engine")
        val names = Cfg.engines.keys.toList()
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@SettingsActivity, android.R.layout.simple_spinner_dropdown_item, names)
            setSelection(names.indexOf(p.getString("engine", "DuckDuckGo")).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(a: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    p.edit().putString("engine", names[pos]).apply()
                }
                override fun onNothingSelected(a: AdapterView<*>?) {}
            }
        }
        general.addView(FrameLayout(this).apply {
            background = box(0xFFFFFFFF.toInt(), BORDER, 2)
            setPadding(dp(4), dp(2), dp(4), dp(2))
            addView(spinner)
        })
        pxBtn(general, "Homepage (new tabs)") {
            val input = EditText(this).apply {
                setText(p.getString("home", ""))
                hint = "https://...  (blank = start page)"
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            }
            AlertDialog.Builder(this).setTitle("Homepage").setView(input)
                .setPositiveButton("Save") { _, _ ->
                    p.edit().putString("home", input.text.toString().trim()).apply(); toast("Saved \u2661")
                }
                .setNegativeButton("Cancel", null).show()
        }
        pxBtn(general, "Extensions (Extensions.exe)", CYAN) { startActivity(Intent(this, ExtensionsActivity::class.java)) }
        if (adv) {
        pxBtn(general, "Backup settings and bookmarks to a file") { backupSave.launch("kweb-backup.json") }
        pxBtn(general, "Restore from a backup file") { backupLoad.launch(arrayOf("application/json", "*/*")) }
        pxBtn(general, "Pull to refresh") {
            val opts = arrayOf("Off", "Top edge only (default)", "Anywhere on the page")
            AlertDialog.Builder(this).setTitle("Pull to refresh \u2661")
                .setSingleChoiceItems(opts, p.getInt("pull_mode", 1).coerceIn(0, 2)) { dlg, which ->
                    p.edit().putInt("pull_mode", which).apply(); toast(opts[which]); dlg.dismiss()
                }
                .setNegativeButton("Cancel", null).show()
        }
        pxBtn(general, "Text size (tap to change)") {
            val n = (p.getInt("zoom", 1) + 1) % Cfg.ZOOMS.size
            p.edit().putInt("zoom", n).apply()
            try { GeckoHolder.get(this, p.getBoolean("adblock", true)).settings.setFontSizeFactor(Cfg.ZOOMS[n]) } catch (e: Exception) { }
            toast("Text size: " + (Cfg.ZOOMS[n] * 100).toInt() + "%")
        }
        }
        // ---- Privacy ----
        pxBtn(general, if (adv) "Hide advanced options" else "Show advanced options", CYAN) {
            p.edit().putBoolean("adv_settings", !adv).apply()
            recreate()
        }

        val privacy = card(col, "Privacy.exe")
        sw(privacy, "Upgrade http sites to https automatically", "https_upgrade", true)
        if (adv) sw(privacy, "HTTPS-only mode (warn before opening http sites)", "https_only", true)
        sw(privacy, "Remove tracking bits from links (utm_, fbclid, gclid...)", "strip_params", true)
        sw(privacy, "Block pop-ups", "popups", true)
        sw(privacy, "Stream mode (hide tab names, addresses and history)", "stream_mode", false)
        sw(privacy, "Ad & tracker blocking", "adblock", true, "Restart the app to apply")
        if (adv) sw(privacy, "Clear history when app closes", "clear_exit", false)
        privacy.addView(TextView(this).apply {
            text = "Everything stays on this phone: no accounts, no analytics."
            textSize = 13f; setTextColor(SOFT); setPadding(0, dp(6), 0, dp(4))
        })
        pxBtn(privacy, "Clear history now") { Db(this).clear("history"); toast("History cleared") }
        if (adv) {
        pxBtn(privacy, "Clear cookies & site data") {
            try {
                GeckoHolder.get(this, p.getBoolean("adblock", true))
                    .storageController.clearData(StorageController.ClearFlags.ALL)
                toast("Cookies & site data cleared")
            } catch (e: Exception) { toast("Could not clear site data") }
        }
        pxBtn(privacy, "Site permissions (Sites.exe)") { startActivity(Intent(this, SitesActivity::class.java)) }
        pxBtn(privacy, "Passwords & autofill (your phone's service)") { openAutofillSettings() }
        pxBtn(privacy, "App permissions (Android settings)") {
            startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
        }

        // ---- Bookmarks ----
        if (adv) {
            pxBtn(general, "Export bookmarks to Downloads") { exportBookmarks() }
            pxBtn(general, "Import bookmarks (Chrome/Firefox HTML or text)") { importPicker.launch("*/*") }
        }

        // ---- Themes ----
        val themes = card(col, "Themes.exe")
        pxBtn(themes, "Screen shader (CRT, VHS, Game Boy...)") {
            AlertDialog.Builder(this).setTitle("Pick a screen \u2661")
                .setSingleChoiceItems(ScreenFx.NAMES.toTypedArray(), p.getInt("fx", 0).coerceIn(0, ScreenFx.NAMES.size - 1)) { dlg, which ->
                    p.edit().putInt("fx", which).apply(); toast((if (which != 0) "Uses more battery. " else "") + ScreenFx.NAMES[which] + " (shows when you go back)"); dlg.dismiss()
                }
                .setNegativeButton("Cancel", null).show()
        }
        if (adv) {
        pxBtn(themes, "Shader strength (tap to change)") {
            val bar = SeekBar(this).apply {
                max = 100; progress = p.getInt("fx_level", 60)
                progressTintList = ColorStateList.valueOf(0xFFFF7ED8.toInt()); thumbTintList = ColorStateList.valueOf(0xFFFF7ED8.toInt())
            }
            val wrap = FrameLayout(this).apply { setPadding(dp(24), dp(16), dp(24), 0); addView(bar) }
            AlertDialog.Builder(this).setTitle("Shader strength").setView(wrap)
                .setPositiveButton("Save") { _, _ -> p.edit().putInt("fx_level", bar.progress).apply(); toast("Saved \u2661") }
                .setNegativeButton("Cancel", null).show()
        }
        }
        label(themes, "One-tap looks")
        for (pr in presets) {
            pxBtn(themes, pr.name, pr.bar, pr.ink) {
                p.edit().putInt("c_bar", pr.bar).putInt("c_text", pr.ink)
                    .putInt("c_accent", pr.acc).putInt("c_bg", pr.bg).apply()
                toast("${pr.name} applied")
            }
        }
        if (adv) {
        label(themes, "Make your own")
        pxBtn(themes, "Toolbar color") { pickColor("c_bar", Cfg.D_BAR, "Toolbar color") }
        pxBtn(themes, "Text & icon color") { pickColor("c_text", Cfg.D_TEXT, "Text & icon color") }
        pxBtn(themes, "Accent color") { pickColor("c_accent", Cfg.D_ACC, "Accent color") }
        pxBtn(themes, "Start page color") { pickColor("c_bg", Cfg.D_BG, "Start page color") }
        }
        pxBtn(themes, "Set background image / GIF", CYAN) { bgPicker.launch("image/*") }
        if (adv) {
        pxBtn(themes, "Back to the vaporwave background") {
            File(filesDir, "theme_bg").delete(); toast("Background reset")
        }
        pxBtn(themes, "Reset all theme colors") {
            p.edit().remove("c_bar").remove("c_text").remove("c_accent").remove("c_bg").apply()
            File(filesDir, "theme_bg").delete(); toast("Theme reset")
        }
        }

        // ---- Kuu AI ----
        val ai = card(col, "Kuu.exe")
        sw(ai, "Show Kuu.exe (mascot window)", "mascot", true)
        val chatNames = arrayOf("quiet (only when I talk to her)", "normal", "chatty")
        var chatBtn: Button? = null
        chatBtn = pxBtn(ai, "Kuu comments: " + chatNames[p.getInt("kuu_chat_level", 1).coerceIn(0, 2)]) {
            AlertDialog.Builder(this).setTitle("How much should Kuu comment? \u2661")
                .setSingleChoiceItems(chatNames, p.getInt("kuu_chat_level", 1).coerceIn(0, 2)) { dlg, which ->
                    p.edit().putInt("kuu_chat_level", which).apply()
                    chatBtn?.text = "Kuu comments: " + chatNames[which]
                    dlg.dismiss()
                }
                .setNegativeButton("Cancel", null).show()
        }
        ai.addView(TextView(this).apply {
            text = "Let Kuu really talk with you, with her own saved personality and memory. You bring your own API key. " +
                "Works with Gemini, Grok, Groq, OpenRouter, OpenAI, Claude, DeepSeek, Mistral or your own computer. Free: Gemini, Groq and some OpenRouter models. Your messages go to the AI you pick (never to K-web). Her chat and memories stay on this phone."
            textSize = 13f; setTextColor(SOFT); setPadding(0, dp(4), 0, dp(6))
        })
        var aiBusy = false
        val aiStates = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        ai.addView(SwitchCompat(this).apply {
            text = "Talk with AI"; textSize = 15f; setTextColor(INK)
            isChecked = p.getBoolean("kuu_ai", false)
            setPadding(0, dp(10), 0, dp(10))
            thumbTintList = ColorStateList(aiStates, intArrayOf(0xFFFF7ED8.toInt(), 0xFFB9A6D9.toInt()))
            trackTintList = ColorStateList(aiStates, intArrayOf(0xFFFFC4EE.toInt(), 0xFFE3D6F2.toInt()))
            setOnCheckedChangeListener { btn, c ->
                if (!aiBusy) {
                    if (c && !p.getBoolean("kuu_ai_ok", false)) {
                        aiBusy = true; btn.isChecked = false; aiBusy = false
                        AlertDialog.Builder(this@SettingsActivity).setTitle("Before Kuu can talk \u2661")
                            .setMessage("When this is on, what you say to Kuu (plus a few stats like tab count and the time) is sent to the AI provider you choose, using your own key. K-web has no servers and never sees it.")
                            .setPositiveButton("I understand") { _, _ ->
                                p.edit().putBoolean("kuu_ai_ok", true).putBoolean("kuu_ai", true).apply()
                                aiBusy = true; btn.isChecked = true; aiBusy = false
                                if (KuuAi.getKey(this@SettingsActivity) == null) startActivity(Intent(this@SettingsActivity, AiActivity::class.java))
                            }
                            .setNegativeButton("Not now", null).show()
                    } else {
                        p.edit().putBoolean("kuu_ai", c).apply()
                    }
                }
            }
        })
        pxBtn(ai, "AI list & API keys (AI.exe)", CYAN) { startActivity(Intent(this, AiActivity::class.java)) }
        if (adv) {
        pxBtn(ai, "Kuu's personality (edit)") {
            askText("Kuu's personality", KuuAi.persona(this), true, false) { v -> p.edit().putString("kuu_persona", v).apply(); toast("Saved \u2661") }
        }
        pxBtn(ai, "Reset personality to default") { p.edit().remove("kuu_persona").apply(); toast("Kuu is back to her usual self \u2661") }
        pxBtn(ai, "Kuu's memories about me (view / clear)") {
            val n = KuuMemory.notes(this)
            AlertDialog.Builder(this).setTitle("What Kuu remembers \u2661")
                .setMessage(if (n.isEmpty()) "Nothing yet. Tell her something about you!" else n.joinToString("\n") { "\u2022 $it" })
                .setPositiveButton("Close", null)
                .setNegativeButton("Clear all") { _, _ -> KuuMemory.clearNotes(this); toast("Kuu forgot her notes") }.show()
        }
        pxBtn(ai, "Forget our chat") { KuuMemory.clearChat(this); toast("Chat forgotten") }
        sw(ai, "Let Kuu see the title of the page I'm on", "kuu_see_page", false)
        }

        // ---- Help ----
        val help = card(col, "About & Help")
        pxBtn(help, "Share last crash report") { if (!KwebApp.share(this)) toast("No crash report saved \u2661") }
        pxBtn(help, "How do I add the search widget?") {
            AlertDialog.Builder(this).setTitle("Home-screen widget")
                .setMessage("Long-press an empty spot on your home screen, open Widgets, find K-web, and drag the search bar where you want it.")
                .setPositiveButton("Got it", null).show()
        }

        // ---- Mascot ----
        val mascot = ai
        if (adv) {
        pxBtn(mascot, "Put Kuu back in her corner") {
            p.edit().remove("kuu_fx").remove("kuu_fy").apply(); toast("Kuu moved back \u2661")
        }
        }

        // ---- Legal ----
        val legal = help
        legal.addView(TextView(this).apply {
            text = "Open source used in K-web:\n" +
                "\u2022 GeckoView, Mozilla (MPL 2.0)\n" +
                "\u2022 uBlock Origin, Raymond Hill (GPLv3). K-web's source: github.com/Kihra09/K-web\n" +
                "\u2022 AndroidX and Kotlin (Apache 2.0)\n" +
                "\u2022 Font \"basiic\" and the POLLYGRID template (public domain, Unlicense)\n\n" +
                "Kuu, the sprites, the vaporwave background and the sounds are original to K-web.\n\n" +
                "K-web is an independent app with a Y2K webcore look. It is not affiliated with or endorsed by " +
                "any game, studio or publisher."
            textSize = 13f; setTextColor(INK); setPadding(0, dp(6), 0, 0)
        })

        // ---- About ----
        val about = help
        pxBtn(about, "Set K-web as default browser") {
            startActivity(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        }

        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (e: Exception) { "" }
        about.addView(TextView(this).apply {
            text = "K-web v$ver\nmade with \u2661 by Kihra\nVex \u00B7 Glitch \u00B7 Pixel \u00B7 Tempo"
            textSize = 15f; setTextColor(INK); setPadding(0, dp(6), 0, 0)
        })
        pxBtn(about, "Check-up: permissions and battery") { selfTest() }
        pxBtn(about, "Report a problem (shares details)") { reportProblem() }
        pxBtn(about, "What's new in this version") {
            AlertDialog.Builder(this).setTitle("What's new \u2661").setMessage(Cfg.whatsNew(this).ifEmpty { "Nothing yet \u2661" })
                .setPositiveButton("Yay", null).show()
        }
    }

    private val backupSave = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) doBackup(uri)
    }
    private val backupLoad = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) doRestore(uri)
    }

    /** Settings and bookmarks to a file you choose. Keys and passwords are never included. */
    private fun doBackup(uri: android.net.Uri) {
        try {
            val o = org.json.JSONObject()
            val pr = org.json.JSONObject()
            for ((k, v) in p.all) {
                if (k.startsWith("ai_key_") || k == "tabs") continue
                when (v) {
                    is Set<*> -> pr.put(k, org.json.JSONArray(v.map { it.toString() }))
                    is Boolean, is Int, is Long, is Float, is String -> pr.put(k, v)
                }
            }
            o.put("prefs", pr)
            val bm = org.json.JSONArray()
            for ((u, t) in Db(this).list("bookmarks")) bm.put(org.json.JSONObject().put("u", u).put("t", t))
            o.put("bookmarks", bm)
            contentResolver.openOutputStream(uri)?.use { it.write(o.toString(2).toByteArray()) }
            toast("Backup saved \u2661")
        } catch (e: Exception) { toast("Backup failed: " + (e.message ?: "unknown")) }
    }

    private fun doRestore(uri: android.net.Uri) {
        try {
            val txt = contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
            val o = org.json.JSONObject(txt)
            val ed = p.edit()
            val pr = o.optJSONObject("prefs")
            if (pr != null) for (k in pr.keys()) {
                if (k.startsWith("ai_key_") || k == "tabs") continue
                val v = pr.get(k)
                if (k == "kuu_fx" || k == "kuu_fy") { if (v is Number) ed.putFloat(k, v.toFloat()); continue }
                when (v) {
                    is Boolean -> ed.putBoolean(k, v)
                    is Int -> ed.putInt(k, v)
                    is Long -> ed.putLong(k, v)
                    is Double -> ed.putFloat(k, v.toFloat())
                    is String -> ed.putString(k, v)
                    is org.json.JSONArray -> ed.putStringSet(k, (0 until v.length()).map { v.getString(it) }.toSet())
                }
            }
            ed.apply()
            val bm = o.optJSONArray("bookmarks")
            if (bm != null) { val db = Db(this); for (i in 0 until bm.length()) { val b = bm.getJSONObject(i); db.addBookmark(b.getString("u"), b.optString("t", "")) } }
            toast("Restored \u2661")
            recreate()
        } catch (e: Exception) { toast("That file didn't work: " + (e.message ?: "unknown")) }
    }

    private fun selfTest() {
        val ok = "\u2713 "
        val no = "\u2717 "
        val notif = androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()
        val battery = getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        val install = packageManager.canRequestPackageInstalls()
        val net = getSystemService(android.net.ConnectivityManager::class.java).activeNetwork != null
        val msg = (if (net) ok else no) + "Internet\n" + (if (notif) ok else no) + "Notifications (downloads, media controls, reminders)\n" +
            (if (battery) ok else no) + "Battery saver will not stop background music\n" + (if (install) ok else no) + "Installing apps from downloads"
        AlertDialog.Builder(this).setTitle("Check-up \u2661").setMessage(msg)
            .setPositiveButton("Open app settings") { _, _ ->
                startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName")))
            }
            .setNegativeButton("Close", null).show()
    }

    private fun reportProblem() {
        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }
        val crash = try { java.io.File(filesDir, "crash.txt").readText().takeLast(2500) } catch (e: Exception) { "(no crash report)" }
        val text = "K-web v$ver (Android ${android.os.Build.VERSION.SDK_INT}, ${android.os.Build.MODEL})\nKuu AI: " + KuuAi.lastError.ifEmpty { "ok" } + "\n\n" + crash
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "K-web problem report").putExtra(Intent.EXTRA_TEXT, text), "Share details"))
    }

    // ---------- cute building blocks ----------

    private fun card(parent: LinearLayout, title: String, open: Boolean = false): LinearLayout {
        val d = dp(5)
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val l = LayerDrawable(arrayOf(GradientDrawable().apply { setColor(0x665A32C8) }, box(CARD, BORDER, 3)))
            l.setLayerInset(0, d, d, 0, 0)
            l.setLayerInset(1, 0, 0, d, d)
            background = l
            setPadding(0, 0, d, d)
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(18) }
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(TITLE); setPadding(dp(10), dp(7), dp(8), dp(7))
        }
        head.addView(TextView(this).apply {
            text = "\u2605 $title"; textSize = 16f; setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        })
        val arrow = TextView(this).apply { text = if (open) "\u25BE" else "\u25B8"; textSize = 18f; setTextColor(Color.WHITE) }
        head.addView(arrow)
        outer.addView(head)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(8), dp(14), dp(14))
        }
        body.visibility = if (open) View.VISIBLE else View.GONE
        head.setOnClickListener {
            val show = body.visibility != View.VISIBLE
            body.visibility = if (show) View.VISIBLE else View.GONE
            arrow.text = if (show) "\u25BE" else "\u25B8"
        }
        outer.addView(body)
        parent.addView(outer)
        return body
    }

    private fun label(parent: LinearLayout, t: String) {
        parent.addView(TextView(this).apply {
            text = t; textSize = 14f; setTextColor(SOFT); setPadding(0, dp(12), 0, dp(2))
        })
    }

    private fun sw(parent: LinearLayout, label: String, key: String, def: Boolean, note: String? = null) {
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        parent.addView(SwitchCompat(this).apply {
            text = label; textSize = 15f; setTextColor(INK)
            isChecked = p.getBoolean(key, def)
            setPadding(0, dp(10), 0, dp(10))
            thumbTintList = ColorStateList(states, intArrayOf(0xFFFF7ED8.toInt(), 0xFFB9A6D9.toInt()))
            trackTintList = ColorStateList(states, intArrayOf(0xFFFFC4EE.toInt(), 0xFFE3D6F2.toInt()))
            setOnCheckedChangeListener { _, c ->
                p.edit().putBoolean(key, c).apply()
                if (note != null) toast(note)
            }
        })
    }

    private fun pxBtn(parent: LinearLayout, label: String, fill: Int = PINK, ink: Int = INK, onClick: () -> Unit): Button {
        val btn = Button(this).apply {
            text = label; isAllCaps = false; textSize = 15f; setTextColor(ink)
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_pressed), box(CYAN, ink))
                addState(intArrayOf(), box(fill, ink))
            }
            stateListAnimator = null
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) }
        }
        parent.addView(btn)
        return btn
    }

    // ---------- data ----------

    private fun openAutofillSettings() {
        try {
            startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).setData(Uri.parse("package:")))
        } catch (e: Exception) {
            try { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
            catch (x: Exception) { toast("Open Android Settings > Passwords & autofill") }
        }
    }

    private fun unesc(t: String) = t.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
        .replace("&lt;", "<").replace("&gt;", ">")

    private fun importBookmarks(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            val db = Db(this)
            var n = 0
            if (text.contains("<a ", ignoreCase = true) && text.contains("href", ignoreCase = true)) {
                val re = Regex("<a\\s[^>]*?href=\"([^\"]+)\"[^>]*>(.*?)</a>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                for (m in re.findAll(text)) {
                    val url = unesc(m.groupValues[1])
                    if (!url.startsWith("http")) continue
                    val title = unesc(m.groupValues[2].replace(Regex("<[^>]+>"), "")).trim()
                    db.addBookmark(url, title.ifEmpty { url })
                    n++
                }
            } else {
                for (block in text.split(Regex("\\n\\s*\\n"))) {
                    val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    val url = lines.lastOrNull { it.startsWith("http") } ?: continue
                    db.addBookmark(url, lines.first())
                    n++
                }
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
            toast("Background set \u2661")
        } catch (e: Exception) { toast("Could not use that file") }
    }

    private fun pickColor(key: String, def: Int, label: String) {
        val cur = p.getInt(key, def)
        val rgb = intArrayOf(Color.red(cur), Color.green(cur), Color.blue(cur))
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 0) }
        val prev = View(this).apply {
            setBackgroundColor(cur)
            layoutParams = LinearLayout.LayoutParams(MATCH, 120)
        }
        box.addView(prev)
        val pink = ColorStateList.valueOf(0xFFFF7ED8.toInt())
        for ((i, n) in listOf("Red", "Green", "Blue").withIndex()) {
            box.addView(TextView(this).apply { text = n; setTextColor(INK); setPadding(0, 16, 0, 0) })
            box.addView(SeekBar(this).apply {
                max = 255; progress = rgb[i]
                progressTintList = pink; thumbTintList = pink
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
