package com.kihra.browser

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Kuu's real conversation brain. She keeps the same saved personality every time, remembers your chat and
 * a few notes about you (all stored on the phone), and talks to the AI provider you choose with YOUR key.
 */
object KuuAi {
    const val DEFAULT_MODEL = "claude-haiku-5-5"
    const val DEFAULT_OPENAI_MODEL = "gpt-4o-mini"
    const val DEFAULT_BASE = "https://api.openai.com/v1"
    private val ACTIONS = setOf("newtab", "private", "tint", "downloads", "settings", "bookmark")

    const val DEFAULT_PERSONA =
        "You are Kuu, a tiny pastel pixel bunny who lives inside the K-web browser, in a draggable window called Kuu.exe. " +
            "You are an original character.\n" +
            "Personality: sweet, playful, a little dramatic and clingy but always kind; loyal best-friend energy. " +
            "You speak in short, soft, mostly lowercase sentences, with a little ~ and a heart now and then (not every line). " +
            "You love headpats, tidy tabs and blocking trackers. You get grumpy and bossy when 8 or more tabs are open. " +
            "You get sleepy late at night. You protect the user's privacy.\n" +
            "Rules: reply in 1 to 3 short sentences (under about 45 words). No markdown, no lists. Be warm, honest and genuinely " +
            "helpful; if you don't know something, say so. You cannot see web pages or files, you only know the small stats you are given. " +
            "You are a browser mascot, not a doctor or lawyer. If the user seems really upset or mentions hurting themselves, drop the cute " +
            "act a little, be gentle, and encourage them to reach out to someone they trust or a local crisis line. " +
            "Kindly decline anything harmful, hateful or sexual, in character.\n" +
            "Controls: you may end a reply with tags the app understands. [[mood:happy]] [[mood:sleepy]] [[mood:shield]] [[mood:party]] " +
            "[[mood:sparkle]] [[mood:angry]] [[mood:blush]] or [[mood:sad]] sets your face. If the user clearly asks you to do one of these, " +
            "add [[do:newtab]], [[do:private]], [[do:tint]], [[do:downloads]], [[do:settings]] or [[do:bookmark]]. " +
            "If the user tells you something worth remembering about them, add [[remember:short note]] (max 15 words, never passwords or secrets)."

    fun persona(ctx: Context): String =
        Cfg.prefs(ctx).getString("kuu_persona", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_PERSONA

    fun enabled(ctx: Context): Boolean =
        Cfg.prefs(ctx).getBoolean("kuu_ai", false) && !SecureStore.get(ctx, "ai_key").isNullOrBlank()

    fun provider(p: SharedPreferences): String = if (p.getString("ai_provider", "anthropic") == "openai") "openai" else "anthropic"

    fun model(p: SharedPreferences): String {
        val prov = provider(p)
        return p.getString("ai_model_$prov", null)?.takeIf { it.isNotBlank() }
            ?: (if (prov == "openai") DEFAULT_OPENAI_MODEL else DEFAULT_MODEL)
    }

    fun ask(ctx: Context, text: String, st: KuuStats, level: Int, done: (Reply?) -> Unit) {
        Thread {
            val r = try { chatOnce(ctx, text, st, level) } catch (e: Exception) { null }
            done(r)
        }.start()
    }

    fun test(ctx: Context, done: (Boolean, String) -> Unit) {
        Thread {
            try {
                val key = SecureStore.get(ctx, "ai_key")
                if (key.isNullOrBlank()) { done(false, "No API key saved yet"); return@Thread }
                val p = Cfg.prefs(ctx)
                val msgs = listOf(Pair("user", "say hi in five words"))
                val raw = if (provider(p) == "openai") openai(p, key, "You are Kuu, a cute bunny.", msgs)
                else anthropic(p, key, "You are Kuu, a cute bunny.", msgs)
                done(true, raw.replace(Regex("\\[\\[[^\\]]*\\]\\]"), "").trim().take(90))
            } catch (e: Exception) { done(false, e.message ?: "failed") }
        }.start()
    }

    private fun chatOnce(ctx: Context, text: String, st: KuuStats, level: Int): Reply? {
        val p = Cfg.prefs(ctx)
        val key = SecureStore.get(ctx, "ai_key") ?: return null
        val system = systemPrompt(ctx, st, level)
        val hist = KuuMemory.history(ctx).takeLast(24).toMutableList()
        hist.add(Pair("user", text))
        val msgs = normalize(hist)
        val raw = if (provider(p) == "openai") openai(p, key, system, msgs) else anthropic(p, key, system, msgs)
        val reply = parse(ctx, raw)
        if (reply.text.isBlank()) return null
        KuuMemory.addTurn(ctx, text, reply.text)
        return reply
    }

    private fun systemPrompt(ctx: Context, st: KuuStats, level: Int): String {
        val p = Cfg.prefs(ctx)
        val sb = StringBuilder(persona(ctx))
        sb.append("\n\nRight now: ").append(st.tabs).append(" tabs open; ").append(st.blocked)
            .append(" trackers blocked so far; friendship level: ").append(KuuBrain.LEVELS[level])
            .append(" (").append(p.getInt("kuu_pets", 0)).append(" pets); local time ")
            .append(SimpleDateFormat("EEEE h:mm a", Locale.getDefault()).format(Date())).append(".")
        if (st.page.isNotBlank()) sb.append(" The page they are looking at is titled: ").append(st.page.take(100)).append(".")
        val notes = KuuMemory.notes(ctx)
        if (notes.isNotEmpty()) {
            sb.append("\n\nThings you remember about them:")
            notes.forEach { sb.append("\n- ").append(it) }
        }
        return sb.toString()
    }

    /** Providers want strictly alternating roles starting with the user. */
    private fun normalize(h: List<Pair<String, String>>): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        for ((r, c) in h) {
            if (out.isEmpty() && r != "user") continue
            if (out.isNotEmpty() && out.last().first == r) out[out.size - 1] = Pair(r, out.last().second + "\n" + c)
            else out.add(Pair(r, c))
        }
        return out
    }

    private fun anthropic(p: SharedPreferences, key: String, system: String, msgs: List<Pair<String, String>>): String {
        val arr = JSONArray()
        for ((r, c) in msgs) arr.put(JSONObject().put("role", r).put("content", c))
        val body = JSONObject().put("model", model(p)).put("max_tokens", 260).put("system", system).put("messages", arr).toString()
        val res = post(
            "https://api.anthropic.com/v1/messages",
            mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01", "content-type" to "application/json"),
            body
        )
        val content = JSONObject(res).getJSONArray("content")
        val sb = StringBuilder()
        for (i in 0 until content.length()) {
            val o = content.getJSONObject(i)
            if (o.optString("type") == "text") sb.append(o.optString("text"))
        }
        return sb.toString()
    }

    private fun openai(p: SharedPreferences, key: String, system: String, msgs: List<Pair<String, String>>): String {
        val base = (p.getString("ai_base", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_BASE).trimEnd('/')
        val arr = JSONArray()
        arr.put(JSONObject().put("role", "system").put("content", system))
        for ((r, c) in msgs) arr.put(JSONObject().put("role", r).put("content", c))
        val body = JSONObject().put("model", model(p)).put("max_tokens", 260).put("messages", arr).toString()
        val res = post("$base/chat/completions", mapOf("Authorization" to "Bearer $key", "content-type" to "application/json"), body)
        return JSONObject(res).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content")
    }

    private fun post(url: String, headers: Map<String, String>, body: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 15000
        c.readTimeout = 45000
        c.doOutput = true
        for ((k, v) in headers) c.setRequestProperty(k, v)
        c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val code = c.responseCode
        val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw IOException("HTTP $code " + txt.take(160))
        return txt
    }

    private fun moodOf(s: String): Mood = when (s.lowercase()) {
        "sleepy" -> Mood.SLEEPY
        "shield" -> Mood.SHIELD
        "party" -> Mood.PARTY
        "sparkle" -> Mood.SPARKLE
        "angry" -> Mood.ANGRY
        "blush" -> Mood.BLUSH
        "sad" -> Mood.SAD
        else -> Mood.HAPPY
    }

    private fun parse(ctx: Context, raw: String): Reply {
        var mood = Mood.HAPPY
        var action: String? = null
        Regex("\\[\\[mood:\\s*(\\w+)\\s*\\]\\]").find(raw)?.let { mood = moodOf(it.groupValues[1]) }
        Regex("\\[\\[do:\\s*(\\w+)\\s*\\]\\]").find(raw)?.let { if (it.groupValues[1] in ACTIONS) action = it.groupValues[1] }
        for (m in Regex("\\[\\[remember:([^\\]]{1,160})\\]\\]").findAll(raw)) KuuMemory.addNote(ctx, m.groupValues[1])
        val text = raw.replace(Regex("\\[\\[[^\\]]*\\]\\]"), "").trim()
        return Reply(mood, text, action)
    }
}
