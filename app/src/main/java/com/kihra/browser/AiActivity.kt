package com.kihra.browser

import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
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
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(20), dp(8), dp(20), 0)

        val status = TextView(this)
        status.textSize = 13f
        status.setTextColor(INK)
        status.text = if (pr.needsKey) {
            if (hasKey(pr)) "A key is saved. Paste a new one below to replace it." else "Paste your API key below."
        } else "This one runs on your own computer, no key needed."

        val key = field("API key", "", true)
        val model = field("model name", p.getString("ai_model_" + pr.id, null)?.takeIf { it.isNotBlank() } ?: pr.model, false)
        val base = field("API address", p.getString("ai_base_" + pr.id, null)?.takeIf { it.isNotBlank() } ?: pr.base, false)

        col.addView(status)
        if (pr.needsKey) { col.addView(label("API key")); col.addView(key) }
        col.addView(label("Model"))
        col.addView(model)
        col.addView(label("Address (ends with /v1 for OpenAI-style)"))
        col.addView(base)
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
            val b = base.text.toString().trim()
            if (b.isEmpty()) { status.text = "Fill in the API address first."; return false }
            if (pr.needsKey && k.isEmpty() && !hasKey(pr)) { status.text = "Paste an API key first."; return false }
            p.edit().putString("ai_model_" + pr.id, model.text.toString().trim())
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
                    runOnUiThread { status.text = if (ok) "Works! Kuu says: $msg" else "Failed: $msg" }
                }
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
