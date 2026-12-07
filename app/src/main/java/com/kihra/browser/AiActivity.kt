package com.kihra.browser

import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** AI.exe: the list of AIs Kuu can use. Tap one to paste its key, pick its model, test it or remove the key. */
class AiActivity : AppCompatActivity() {
    private val INK = 0xFF4B2BC4.toInt()
    private val SOFT = 0xFF7A5CC8.toInt()
    private val BORDER = 0xFF5A32C8.toInt()
    private val CARD = 0xFFFBEFFF.toInt()
    private val PINK = 0xFFFFD1F0.toInt()
    private val CYAN = 0xFFBFF6F0.toInt()
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var p: SharedPreferences
    private lateinit var adapter: BaseAdapter

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun box(fill: Int, stroke: Int, w: Int = 3) =
        GradientDrawable().apply { setColor(fill); setStroke(dp(w), stroke) }

    private fun hasKey(pr: KuuAi.Prov): Boolean = !SecureStore.get(this, "ai_key_" + pr.id).isNullOrBlank()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        p = Cfg.prefs(this)
        title = "AI.exe \u2661"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = Cfg.patternBg(this)
        root.addView(TextView(this).apply {
            text = "Pick the AI Kuu talks with. Tap one to paste its API key (saved encrypted on this phone). " +
                "The one marked \u2605 is in use."
            textSize = 14f
            setTextColor(SOFT)
            setPadding(dp(16), dp(14), dp(16), dp(4))
        })
        val lv = ListView(this)
        lv.divider = null
        lv.setPadding(dp(12), dp(8), dp(12), dp(12))
        lv.clipToPadding = false
        adapter = object : BaseAdapter() {
            override fun getCount() = KuuAi.PROVIDERS.size
            override fun getItem(i: Int) = KuuAi.PROVIDERS[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, cv: View?, parent: ViewGroup): View = card(KuuAi.PROVIDERS[i])
        }
        lv.adapter = adapter
        root.addView(lv, LinearLayout.LayoutParams(MATCH, MATCH))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        adapter.notifyDataSetChanged()
    }

    private fun card(pr: KuuAi.Prov): View {
        val inUse = KuuAi.prov(p).id == pr.id
        val wrap = LinearLayout(this)
        wrap.setPadding(0, 0, 0, dp(10))
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = box(if (inUse) PINK else CARD, BORDER)
        c.setPadding(dp(12), dp(10), dp(12), dp(10))
        c.addView(TextView(this).apply {
            text = (if (inUse) "\u2605 " else "") + pr.label
            textSize = 16f
            setTextColor(INK)
            setTypeface(null, Typeface.BOLD)
        })
        val model = KuuAi.modelFor(p, pr)
        val status = when {
            pr.id == "offline" -> offlineStatus()
            !pr.needsKey -> "no key needed  \u00B7  model: $model"
            hasKey(pr) -> "key saved \u2661  \u00B7  model: $model"
            else -> "no key yet  \u00B7  tap to add one"
        }
        c.addView(TextView(this).apply {
            text = status
            textSize = 13f
            setTextColor(SOFT)
            setPadding(0, dp(4), 0, 0)
        })
        if (pr.note.isNotEmpty()) c.addView(TextView(this).apply { text = pr.note; textSize = 12f; setTextColor(SOFT); setPadding(0, dp(4), 0, 0) })
        c.setOnClickListener { openProvider(pr) }
        wrap.addView(c, LinearLayout.LayoutParams(MATCH, WRAP))
        return wrap
    }

    private fun field(hint: String, value: String, secret: Boolean): EditText {
        val e = EditText(this)
        e.hint = hint
        e.setText(value)
        e.setSingleLine()
        e.inputType = if (secret) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        e.setTextColor(INK)
        e.setHintTextColor(SOFT)
        return e
    }

    private fun label(text: String): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = 13f
        t.setTextColor(SOFT)
        t.setPadding(0, dp(10), 0, 0)
        return t
    }

    private fun link(text: String, fill: Int, onClick: () -> Unit): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = 14f
        t.setTextColor(INK)
        t.gravity = android.view.Gravity.CENTER
        t.background = box(fill, BORDER, 2)
        t.setPadding(dp(10), dp(10), dp(10), dp(10))
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(8)
        t.layoutParams = lp
        t.setOnClickListener { onClick() }
        return t
    }

    private fun openProvider(pr: KuuAi.Prov) {
        if (pr.id == "offline") { openOffline(); return }
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(20), dp(8), dp(20), 0)

        val status = TextView(this)
        status.textSize = 13f
        status.setTextColor(INK)
        status.text = if (pr.needsKey) {
            if (hasKey(pr)) "A key is saved. Paste a new one below to replace it." else "Paste your API key below."
        } else "This one runs on your own computer, no key needed."

        val showBase = pr.id == "local" || pr.id == "custom"
        val key = field("API key", "", true)
        val base = field("API address", KuuAi.baseFor(p, pr), false)
        var chosen = KuuAi.modelFor(p, pr)
        fun modelLabel(m: String) = "Model: " + m.ifEmpty { "tap to choose" } + "  \u25BE"
        val modelBtn = link(modelLabel(chosen), CYAN) { }
        fun baseNow(): String = if (showBase) base.text.toString().trim() else KuuAi.baseFor(p, pr)
        fun keyNow(): String = KuuAi.cleanKey(key.text.toString()).ifEmpty { SecureStore.get(this, "ai_key_" + pr.id) ?: "" }
        modelBtn.setOnClickListener {
            pickModel(pr, chosen, status, { baseNow() }, { keyNow() }) { m ->
                chosen = m
                modelBtn.text = modelLabel(m)
            }
        }

        col.addView(status)
        if (pr.note.isNotEmpty()) col.addView(label(pr.note))
        if (pr.needsKey) { col.addView(label("API key")); col.addView(key) }
        col.addView(modelBtn)
        if (showBase) { col.addView(label("Address (ends with /v1 for OpenAI-style)")); col.addView(base) }
        if (pr.keyUrl.isNotEmpty()) {
            col.addView(link("Get a key (opens in K-web)", CYAN) {
                startActivity(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_VIEW).setData(Uri.parse(pr.keyUrl)))
            })
        }
        if (pr.needsKey) {
            col.addView(link("Remove saved key", PINK) {
                SecureStore.put(this, "ai_key_" + pr.id, "")
                status.text = "Key removed."
                adapter.notifyDataSetChanged()
            })
        }

        val dlg = AlertDialog.Builder(this).setTitle(pr.label)
            .setView(ScrollView(this).apply { addView(col) })
            .setPositiveButton("Save & use", null)
            .setNeutralButton("Test", null)
            .setNegativeButton("Close", null)
            .create()
        dlg.show()

        fun save(): Boolean {
            val k = KuuAi.cleanKey(key.text.toString())
            if (k.isNotEmpty()) SecureStore.put(this, "ai_key_" + pr.id, k)
            val b = baseNow()
            if (b.isEmpty()) { status.text = "Fill in the API address first."; return false }
            if (pr.needsKey && k.isEmpty() && !hasKey(pr)) { status.text = "Paste an API key first."; return false }
            if (chosen.isBlank()) { status.text = "Choose a model first."; return false }
            p.edit().putString("ai_model_" + pr.id, chosen)
                .putString("ai_base_" + pr.id, b).putString("ai_provider", pr.id).apply()
            key.setText("")
            if (k.isNotEmpty()) status.text = "Saved. Key ends in ..." + k.takeLast(4) + " (" + k.length + " characters)."
            adapter.notifyDataSetChanged()
            return true
        }

        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (save()) {
                dlg.dismiss()
                Pop.show(this, pr.label.substringBefore(" (") + " is in use \u2661")
            }
        }
        dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            if (save()) {
                status.text = "Asking " + pr.label.substringBefore(" (") + "..."
                KuuAi.test(this) { ok, msg ->
                    runOnUiThread {
                        chosen = KuuAi.modelFor(p, pr)
                        modelBtn.text = modelLabel(chosen)
                        status.text = if (ok) "Works! Kuu says: $msg" else "Failed: $msg"
                        adapter.notifyDataSetChanged()
                    }
                }
            }
        }
    }

    /** A list to choose from (saved list + known models), a button that loads the provider's full list, and a "type it" escape hatch. */
    private fun pickModel(
        pr: KuuAi.Prov, current: String, status: TextView,
        baseNow: () -> String, keyNow: () -> String, onPick: (String) -> Unit
    ) {
        val names = (listOf(current) + KuuAi.cachedModels(p, pr) + KuuAi.defaultModels(pr)).filter { it.isNotBlank() }.distinct()
        if (KuuAi.defaultModels(pr).isEmpty() && KuuAi.cachedModels(p, pr).isEmpty()) {
            // nothing known yet (OpenRouter, Custom): ask the provider for its free models first
            status.text = "Loading the model list..."
            KuuAi.fetchModels(p, pr, baseNow(), keyNow()) { list, err ->
                runOnUiThread {
                    if (list != null) { status.text = "Loaded " + list.size + " models."; pickModel(pr, current, status, baseNow, keyNow, onPick) }
                    else status.text = "Could not load the list: $err"
                }
            }
            return
        }
        val items = names + listOf("\u21BB Load the full list from the provider", "\u270E Type a name...")
        AlertDialog.Builder(this).setTitle("Choose a model")
            .setSingleChoiceItems(items.toTypedArray(), names.indexOf(current)) { d, which ->
                d.dismiss()
                when {
                    which < names.size -> onPick(names[which])
                    which == names.size -> {
                        status.text = "Loading the model list..."
                        KuuAi.fetchModels(p, pr, baseNow(), keyNow()) { list, err ->
                            runOnUiThread {
                                if (list != null) {
                                    status.text = "Loaded " + list.size + " models."
                                    pickModel(pr, current, status, baseNow, keyNow, onPick)
                                } else status.text = "Could not load the list: $err"
                            }
                        }
                    }
                    else -> typeModel(current, onPick)
                }
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun offlineStatus(): String {
        val cur = KuuLocal.byId(p.getString("ai_model_offline", null))
        val got = KuuLocal.MODELS.filter { KuuLocal.isDownloaded(this, it) }
        return when {
            KuuLocal.downloading != null -> "downloading..."
            got.isEmpty() -> "not downloaded yet  \u00B7  tap to download (free)"
            else -> "ready \u2661  \u00B7  " + (cur?.takeIf { it in got } ?: got[0]).label
        }
    }

    private fun openOffline() {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(20), dp(8), dp(20), 0)
        col.addView(label("Runs on this phone. Nothing you type leaves it, no key, no limits. It needs a one-time download, so use Wi-Fi."))
        val using = p.getString("ai_model_offline", null) ?: KuuLocal.MODELS[0].id
        for (m in KuuLocal.MODELS) {
            val have = KuuLocal.isDownloaded(this, m)
            val inUse = KuuAi.prov(p).id == "offline" && using == m.id
            col.addView(link((if (inUse) "\u2605 " else "") + m.label + "\n" + m.note + "\n" + (if (have) "downloaded \u2661" else "not downloaded"),
                if (have) CYAN else PINK) { modelActions(m) })
        }
        AlertDialog.Builder(this).setTitle("Offline Kuu")
            .setView(ScrollView(this).apply { addView(col) })
            .setNegativeButton("Close", null).show()
    }

    private fun modelActions(m: KuuLocal.Model) {
        if (KuuLocal.downloading != null) { showProgress(); return }
        if (KuuLocal.isDownloaded(this, m)) {
            AlertDialog.Builder(this).setTitle(m.label)
                .setItems(arrayOf("Use this one", "Delete it (free up space)")) { _, i ->
                    if (i == 0) {
                        p.edit().putString("ai_provider", "offline").putString("ai_model_offline", m.id).putBoolean("kuu_ai", true).apply()
                        Pop.show(this, "Kuu runs offline now \u2661")
                    } else {
                        KuuLocal.delete(this, m)
                        Pop.show(this, "Deleted")
                    }
                    adapter.notifyDataSetChanged()
                }.setNegativeButton("Close", null).show()
        } else {
            AlertDialog.Builder(this).setTitle("Download " + m.label + "?")
                .setMessage("It is " + m.note + ". Free, but big, so use Wi-Fi. You can leave this screen while it downloads.")
                .setPositiveButton("Download") { _, _ -> startDownload(m) }
                .setNegativeButton("Cancel", null).show()
        }
    }

    private fun startDownload(m: KuuLocal.Model) {
        KuuLocal.download(this, m) { ok, msg ->
            adapter.notifyDataSetChanged()
            when {
                ok -> Pop.show(this, m.label + " is ready \u2661 open Offline and tap it to use it")
                msg == "NEEDS_TOKEN" -> askToken(m)
                msg == "cancelled" -> Pop.show(this, "Download stopped (it will continue from here next time)")
                else -> Pop.show(this, "Download failed: $msg")
            }
        }
        showProgress()
    }

    private fun showProgress() {
        val dlg = AlertDialog.Builder(this).setTitle("Downloading").setMessage("starting...")
            .setPositiveButton("Hide", null)
            .setNegativeButton("Stop") { _, _ -> KuuLocal.cancel = true }
            .create()
        dlg.show()
        val h = Handler(Looper.getMainLooper())
        h.post(object : Runnable {
            override fun run() {
                if (!dlg.isShowing) return
                if (KuuLocal.downloading == null) { dlg.dismiss(); return }
                val d = KuuLocal.done / 1_000_000
                val t = KuuLocal.total / 1_000_000
                dlg.setMessage(KuuLocal.downloading + "\n" + d + " MB" + (if (t > 0) " of $t MB (" + (100 * d / t) + "%)" else ""))
                h.postDelayed(this, 500)
            }
        })
    }

    private fun askToken(m: KuuLocal.Model) {
        val e = field("Hugging Face access token", "", true)
        val box = LinearLayout(this)
        box.setPadding(dp(20), dp(8), dp(20), 0)
        box.addView(e, LinearLayout.LayoutParams(MATCH, WRAP))
        AlertDialog.Builder(this).setTitle("This model asks for a free login")
            .setMessage("Make a free account at huggingface.co, accept the model's license on its page, then create a read-only access token (huggingface.co/settings/tokens) and paste it here.")
            .setView(box)
            .setPositiveButton("Save and download") { _, _ ->
                val t = KuuAi.cleanKey(e.text.toString())
                if (t.isNotEmpty()) { SecureStore.put(this, "hf_token", t); startDownload(m) }
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun typeModel(current: String, onPick: (String) -> Unit) {
        val e = field("model name", current, false)
        val box = LinearLayout(this)
        box.setPadding(dp(20), dp(8), dp(20), 0)
        box.addView(e, LinearLayout.LayoutParams(MATCH, WRAP))
        AlertDialog.Builder(this).setTitle("Model name").setView(box)
            .setPositiveButton("OK") { _, _ ->
                val v = e.text.toString().trim()
                if (v.isNotEmpty()) onPick(v)
            }
            .setNegativeButton("Cancel", null).show()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
