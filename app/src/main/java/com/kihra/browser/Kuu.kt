package com.kihra.browser

import android.content.SharedPreferences
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Calendar
import kotlin.random.Random

class KuuStats(val tabs: Int, val blocked: Int, val page: String = "")

/** Kuu.exe: a permanent, draggable mascot window. Tap her to pet, press the pencil to chat. */
class Kuu(
    private val act: AppCompatActivity,
    private val host: FrameLayout,
    private val p: SharedPreferences,
    private val sfx: Sfx,
    private val stats: () -> KuuStats,
    private val doAction: (String) -> Unit
) {
    companion object {
        const val ANGRY_AT = 8
        const val CALM_AT = 5
        const val NERVOUS_AT = 6
    }

    private val handler = Handler(Looper.getMainLooper())
    private val win: LinearLayout = host.findViewById(R.id.kuuWin)
    private val title: LinearLayout = host.findViewById(R.id.kuuTitle)
    private val titleText: TextView = host.findViewById(R.id.kuuTitleText)
    private val chatBtn: TextView = host.findViewById(R.id.kuuChatBtn)
    private val warnBtn: TextView = host.findViewById(R.id.kuuWarnBtn)
    private val minBtn: TextView = host.findViewById(R.id.kuuMinBtn)
    private val body: LinearLayout = host.findViewById(R.id.kuuBody)
    private val say: TextView = host.findViewById(R.id.kuuSay)
    private val sayBox: ScrollView = host.findViewById(R.id.kuuSayBox)
    private val img: ImageView = host.findViewById(R.id.kuuImg)
    private val lvl: TextView = host.findViewById(R.id.kuuLvl)
    private val chat: LinearLayout = host.findViewById(R.id.kuuChat)
    private val chips: LinearLayout = host.findViewById(R.id.kuuChips)
    private val input: EditText = host.findViewById(R.id.kuuInput)
    private val send: TextView = host.findViewById(R.id.kuuSend)

    private var mini = p.getBoolean("kuu_mini", false)
    private var angry = false
    private var lastScold = 0L
    private var mood = Mood.HAPPY
    private var anim: ObjectAnimator? = null
    private var ink = Cfg.D_TEXT
    private val revert = Runnable { setMood(baseMood()) }

    private fun px(n: Int) = (n * act.resources.displayMetrics.density).toInt()

    private fun box(fill: Int, stroke: Int, w: Int = 2): GradientDrawable =
        GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; setColor(fill); setStroke(px(w), stroke) }

    fun start() {
        title.setOnTouchListener(dragger(null))
        img.setOnTouchListener(dragger { pet() })
        chatBtn.setOnClickListener { toggleChat() }
        warnBtn.setOnClickListener { showWarn() }
        minBtn.setOnClickListener {
            mini = !mini
            p.edit().putBoolean("kuu_mini", mini).apply()
            if (mini) closeChat()
            applyMini()
        }
        send.setOnClickListener { submit() }
        input.setOnEditorActionListener { _, _, _ -> submit(); true }
        buildChips()
        handler.postDelayed({ napTick.run() }, 30000)
        host.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, orr, ob ->
            if (r - l != orr - ol || b - t != ob - ot) place()
        }
        win.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, orr, ob ->
            if (r - l != orr - ol || b - t != ob - ot) place()
        }
        applyMini()
        updateLevel()
        say.text = "hi hi \u2661 tap me!"
        setMood(baseMood())
        win.visibility = if (p.getBoolean("mascot", true)) View.VISIBLE else View.GONE
        place()
    }

    // ---------- looks ----------

    fun applyTheme(inkColor: Int, bar: Int, bg: Int) {
        ink = inkColor
        val shadow = (inkColor and 0x00FFFFFF) or 0x66000000
        val d = px(4)
        val l = LayerDrawable(arrayOf(GradientDrawable().apply { setColor(shadow) }, box(bg, inkColor, 3)))
        l.setLayerInset(0, d, d, 0, 0)
        l.setLayerInset(1, 0, 0, d, d)
        win.background = l
        win.setPadding(0, 0, d, d)
        title.setBackgroundColor(bar)
        titleText.setTextColor(inkColor); chatBtn.setTextColor(inkColor); minBtn.setTextColor(inkColor)
        say.setTextColor(0xFF4B2BC4.toInt())
        say.background = null
        sayBox.background = box(0xF2FFFFFF.toInt(), 0xFF4B2BC4.toInt(), 2)
        lvl.setTextColor(inkColor)
        input.setTextColor(0xFF4B2BC4.toInt())
        input.setHintTextColor(0xFF9A86D8.toInt())
        input.background = box(0xF2FFFFFF.toInt(), 0xFF4B2BC4.toInt(), 2)
        send.setTextColor(0xFF4B2BC4.toInt())
        send.background = box(0xFFFFD1F0.toInt(), 0xFF4B2BC4.toInt(), 2)
        for (i in 0 until chips.childCount) styleChip(chips.getChildAt(i) as TextView)
    }

    private fun styleChip(c: TextView) {
        c.setTextColor(0xFF4B2BC4.toInt())
        c.background = box(0xFFFFD1F0.toInt(), 0xFF4B2BC4.toInt(), 2)
    }

    private fun buildChips() {
        for (s in listOf("how are you?", "tell me a joke", "play a game", "ask about my clipboard", "shh on this site", "help")) {
            val c = TextView(act).apply {
                text = s; textSize = 12f
                setPadding(px(8), px(5), px(8), px(5))
            }
            styleChip(c)
            c.setOnClickListener { if (s == "ask about my clipboard") clipAsk() else { input.setText(s); submit() } }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.marginEnd = px(5)
            chips.addView(c, lp)
        }
    }

    /** The AI error lives here (a small warning sign in the title bar) so it never clutters the chat. */
    private fun refreshWarn() {
        warnBtn.visibility = if (KuuAi.lastError.isNotEmpty() && !mini) View.VISIBLE else View.GONE
    }

    private fun showWarn() {
        android.app.AlertDialog.Builder(act).setTitle("Kuu's AI had a problem")
            .setMessage(KuuAi.lastError + "\n\nUntil this works she uses her simple built-in brain.")
            .setPositiveButton("Open AI.exe") { _, _ -> act.startActivity(android.content.Intent(act, AiActivity::class.java)) }
            .setNegativeButton("Hide") { _, _ -> KuuAi.lastError = ""; refreshWarn() }
            .show()
    }

    private fun applyMini() {
        titleText.text = if (mini) "\u2661" else "\u2661 Kuu.exe"
        chatBtn.visibility = if (mini) View.GONE else View.VISIBLE
        refreshWarn()
        minBtn.text = if (mini) "\u25A2" else "_"
        sayBox.visibility = if (mini) View.GONE else View.VISIBLE
        lvl.visibility = if (mini) View.GONE else View.VISIBLE
        val size = px(if (mini) 56 else 84)
        img.layoutParams = img.layoutParams.apply { width = size; height = size }
        // the window keeps the SAME size no matter what she says (only minimise/restore change it)
        win.layoutParams = win.layoutParams.apply { width = px(if (mini) 96 else 220) }
        win.post { place() }
    }

    private fun setMood(m: Mood) {
        mood = m
        val d = ContextCompat.getDrawable(act, m.res)
        (d as? BitmapDrawable)?.isFilterBitmap = false
        img.setImageDrawable(d)
        anim?.cancel()
        img.translationY = 0f
        img.rotation = 0f
        anim = if (m == Mood.ANGRY) {
            ObjectAnimator.ofFloat(img, "rotation", -5f, 5f).apply {
                duration = 90; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE; start()
            }
        } else {
            ObjectAnimator.ofFloat(img, "translationY", 0f, -px(3).toFloat()).apply {
                duration = 750; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE; start()
            }
        }
    }

    private fun baseMood(): Mood {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return if (angry) Mood.ANGRY else if (hour in 0..4 || napping) Mood.SLEEPY else Mood.HAPPY
    }

    // ---------- speaking ----------

    /** Kuu naps when nobody touches the screen for 3 minutes and wakes up when you come back. */
    var activity: () -> Long = { SystemClock.uptimeMillis() }
    private var napping = false
    private val napTick = object : Runnable {
        override fun run() {
            val idle = SystemClock.uptimeMillis() - activity()
            if (!napping && idle > 180_000 && !angry && win.visibility == View.VISIBLE) {
                napping = true
                setMood(Mood.SLEEPY)
            } else if (napping && idle < 5_000) {
                napping = false
                say(Mood.HAPPY, "oh! you're back \u2661", true)
            }
            handler.postDelayed(this, 30000)
        }
    }

    private var typer: Runnable? = null
    private var partialShown = false

    /** Her words appear one by one (typed = true), or all at once. */
    fun say(m: Mood, text: String, quiet: Boolean = false, typed: Boolean = true) {
        if (!p.getBoolean("mascot", true)) return
        typer?.let { handler.removeCallbacks(it) }
        typer = null
        sayBox.scrollTo(0, 0)
        setMood(m)
        if (!quiet) sfx.chime()
        if (mini) pop(text)
        handler.removeCallbacks(revert)
        if (typed && !mini && text.length > 14) {
            val words = text.split(" ")
            val step = Math.max(1, words.size / 40)
            var i = 0
            say.text = ""
            val r = object : Runnable {
                override fun run() {
                    i = Math.min(words.size, i + step)
                    say.text = words.subList(0, i).joinToString(" ")
                    if (i < words.size) handler.postDelayed(this, 60) else typer = null
                }
            }
            typer = r
            handler.post(r)
        } else say.text = text
        handler.postDelayed(revert, 5200)
    }

    /** Live text while an AI answer is still arriving. */
    private fun showPartial(part: String) {
        val clean = part.replace(Regex("\\[\\[[^\\]]*\\]\\]"), "").replace(Regex("\\[\\[[^\\]]*$"), "").trim()
        if (clean.isEmpty()) return
        partialShown = true
        typer?.let { handler.removeCallbacks(it) }
        typer = null
        say.text = clean
        handler.removeCallbacks(revert)
    }

    /** Speech for the minimised window: a floating bubble, so the window itself never changes size. */
    private var popView: TextView? = null
    private fun pop(text: String) {
        popView?.let { host.removeView(it) }
        val v = TextView(act).apply {
            this.text = text; textSize = 13f; maxWidth = px(230)
            setTextColor(0xFF4B2BC4.toInt()); setPadding(px(8), px(6), px(8), px(6))
            background = box(0xF2FFFFFF.toInt(), 0xFF4B2BC4.toInt(), 2)
        }
        host.addView(v, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        v.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val x = (win.translationX + win.width - v.measuredWidth).coerceIn(0f, (host.width - v.measuredWidth).coerceAtLeast(0).toFloat())
        val y = if (win.translationY > v.measuredHeight + px(6)) win.translationY - v.measuredHeight - px(6)
        else win.translationY + win.height + px(6)
        v.translationX = x
        v.translationY = y
        popView = v
        v.animate().alpha(0f).setStartDelay(3800).setDuration(500).withEndAction { host.removeView(v); if (popView === v) popView = null }.start()
    }

    fun setVisible(v: Boolean) {
        win.visibility = if (v) View.VISIBLE else View.GONE
        if (v) place()
    }

    fun resetPosition() {
        p.edit().remove("kuu_fx").remove("kuu_fy").apply()
        place()
    }

    // ---------- tabs ----------

    fun onTabs(n: Int) {
        if (n >= ANGRY_AT) {
            val now = SystemClock.uptimeMillis()
            if (!angry || now - lastScold > 9000) {
                val pool = if (n >= ANGRY_AT + 4) KuuBrain.SCOLD_HARD else KuuBrain.SCOLD
                angry = true
                lastScold = now
                say(Mood.ANGRY, pool[Random.nextInt(pool.size)])
            }
        } else if (angry && n <= CALM_AT) {
            angry = false
            say(Mood.HAPPY, KuuBrain.CALM[Random.nextInt(KuuBrain.CALM.size)])
        } else if (!angry && n == NERVOUS_AT) {
            say(Mood.SAD, KuuBrain.NERVOUS[Random.nextInt(KuuBrain.NERVOUS.size)])
        }
    }

    // ---------- petting ----------

    private fun pet() {
        val st = stats()
        if (st.tabs >= ANGRY_AT + 4) {
            say(Mood.ANGRY, KuuBrain.NO_PET[Random.nextInt(KuuBrain.NO_PET.size)])
            return
        }
        val before = p.getInt("kuu_pets", 0)
        val n = before + 1
        p.edit().putInt("kuu_pets", n).apply()
        sfx.blip()
        heart()
        img.animate().scaleX(1.15f).scaleY(1.15f).setDuration(90).withEndAction {
            img.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
        }.start()
        val lb = KuuBrain.level(before)
        val ln = KuuBrain.level(n)
        updateLevel()
        when {
            ln > lb -> say(Mood.SPARKLE, "we're ${KuuBrain.LEVELS[ln]}s now!! \u2661")
            st.tabs >= ANGRY_AT -> say(Mood.BLUSH, "...fine, but close some tabs. \u2661")
            else -> say(Mood.BLUSH, KuuBrain.PET_LINES[Random.nextInt(KuuBrain.PET_LINES.size)])
        }
    }

    private fun updateLevel() {
        val pets = p.getInt("kuu_pets", 0)
        lvl.text = "\u2661 " + KuuBrain.LEVELS[KuuBrain.level(pets)] + "  \u00B7  " + pets + " pets"
    }

    private fun heart() {
        val h = TextView(act).apply {
            text = "\u2665"; textSize = 22f; setTextColor(0xFFFF5FBF.toInt())
        }
        host.addView(h, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        h.translationX = win.translationX + win.width / 2f + Random.nextInt(-px(24), px(24))
        h.translationY = win.translationY + body.top + img.top
        h.animate().translationYBy(-px(70).toFloat()).alpha(0f).setDuration(750)
            .withEndAction { host.removeView(h) }.start()
    }

    // ---------- chat ----------

    private fun toggleChat() {
        if (chat.visibility == View.VISIBLE) closeChat() else openChat()
    }

    private fun openChat() {
        if (mini) { mini = false; p.edit().putBoolean("kuu_mini", false).apply(); applyMini() }
        chat.visibility = View.VISIBLE
        input.requestFocus()
        (act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(input, 0)
        win.post { place() }
    }

    private fun closeChat() {
        chat.visibility = View.GONE
        (act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(input.windowToken, 0)
        win.post { place() }
    }

    private var thinking = false

    private fun clipAsk() {
        val cm = act.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val clip = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(act)?.toString()?.trim() ?: ""
        if (!KuuAi.enabled(act)) { say(Mood.SAD, "turn on my AI in Settings > Kuu and i can read what you copied \u2661"); return }
        if (clip.isEmpty()) { say(Mood.SAD, "your clipboard is empty... copy some text first \u2661"); return }
        android.app.AlertDialog.Builder(act).setTitle("About what you copied")
            .setItems(arrayOf("Explain it", "Translate to English", "Summarize it")) { _, i ->
                val verb = arrayOf("Explain this simply", "Translate this to English", "Summarize this in one or two sentences")[i]
                submitText("$verb: " + clip.take(1500))
            }.setNegativeButton("Cancel", null).show()
    }

    private fun submit() {
        val text = input.text.toString().trim()
        if (text.isEmpty() || thinking) return
        input.setText("")
        submitText(text)
    }

    private fun submitText(text: String) {
        if (thinking) return
        KuuTools.parseReminder(text)?.let { (ms, what) ->
            KuuTools.schedule(act, ms, what)
            say(Mood.HAPPY, "okie! i'll remind you in " + KuuTools.human(ms) + ": " + what + " \u2661")
            return
        }
        KuuTools.gameReply(text)?.let { say(it.mood, it.text); return }
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val level = KuuBrain.level(p.getInt("kuu_pets", 0))
        if (KuuAi.enabled(act)) {
            thinking = true
            partialShown = false
            say(Mood.HAPPY, "...", true)
            KuuAi.ask(act, text, stats(), level, { part -> act.runOnUiThread { showPartial(part) } }) { r ->
                act.runOnUiThread {
                    thinking = false
                    if (r != null) {
                        say(r.mood, r.text, typed = !partialShown)
                        if (r.mood == Mood.BLUSH) heart()
                        r.action?.let { doAction(it) }
                        refreshWarn()
                    } else {
                        val f = KuuBrain.reply(text, stats(), level, hour)
                        say(f.mood, f.text)
                        f.action?.let { doAction(it) }
                        refreshWarn()
                    }
                }
            }
        } else {
            val r = KuuBrain.reply(text, stats(), level, hour)
            say(r.mood, r.text)
            if (r.mood == Mood.BLUSH) heart()
            r.action?.let { doAction(it) }
        }
    }

    // ---------- dragging ----------

    private fun maxX() = (host.width - win.width).coerceAtLeast(0).toFloat()
    private fun maxY() = (host.height - win.height).coerceAtLeast(0).toFloat()

    private fun place() {
        if (host.width == 0 || win.width == 0) return
        win.translationX = p.getFloat("kuu_fx", 0.97f).coerceIn(0f, 1f) * maxX()
        win.translationY = p.getFloat("kuu_fy", 0.88f).coerceIn(0f, 1f) * maxY()
    }

    private fun savePos() {
        val mx = maxX()
        val my = maxY()
        p.edit().putFloat("kuu_fx", if (mx > 0) win.translationX / mx else 1f)
            .putFloat("kuu_fy", if (my > 0) win.translationY / my else 1f).apply()
    }

    private fun dragger(onTap: (() -> Unit)?): View.OnTouchListener {
        var sx = 0f
        var sy = 0f
        var wx = 0f
        var wy = 0f
        var moved = false
        val slop = ViewConfiguration.get(act).scaledTouchSlop
        return View.OnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = ev.rawX; sy = ev.rawY; wx = win.translationX; wy = win.translationY; moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - sx
                    val dy = ev.rawY - sy
                    if (!moved && (Math.abs(dx) > slop || Math.abs(dy) > slop)) moved = true
                    if (moved) {
                        win.translationX = (wx + dx).coerceIn(0f, maxX())
                        win.translationY = (wy + dy).coerceIn(0f, maxY())
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) savePos() else onTap?.invoke()
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (moved) savePos()
                    true
                }
                else -> false
            }
        }
    }
}
