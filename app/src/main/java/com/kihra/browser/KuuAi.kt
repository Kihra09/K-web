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
    class Prov(val id: String, val label: String, val type: String, val base: String, val model: String, val keyUrl: String, val needsKey: Boolean = true)

    /** Any chat AI works. "openai" type = the common OpenAI-style API that Gemini, Grok, Groq, OpenRouter, Mistral, DeepSeek and local servers all speak. */
    val PROVIDERS = listOf(
        Prov("gemini", "Google Gemini (has a free tier)", "openai", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.5-flash", "https://aistudio.google.com/apikey"),
        Prov("groq", "Groq (free tier, very fast)", "openai", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile", "https://console.groq.com/keys"),
        Prov("openrouter", "OpenRouter (many models, some free)", "openai", "https://openrouter.ai/api/v1", "meta-llama/llama-3.3-70b-instruct:free", "https://openrouter.ai/keys"),
        Prov("xai", "xAI (Grok)", "openai", "https://api.x.ai/v1", "grok-3-mini", "https://console.x.ai"),
        Prov("openai", "OpenAI (ChatGPT)", "openai", "https://api.openai.com/v1", "gpt-4o-mini", "https://platform.openai.com/api-keys"),
        Prov("anthropic", "Anthropic (Claude)", "anthropic", "https://api.anthropic.com", "claude-haiku-5-5", "https://console.anthropic.com/settings/keys"),
        Prov("mistral", "Mistral", "openai", "https://api.mistral.ai/v1", "mistral-small-latest", "https://console.mistral.ai/api-keys"),
        Prov("deepseek", "DeepSeek", "openai", "https://api.deepseek.com/v1", "deepseek-chat", "https://platform.deepseek.com/api_keys"),
        Prov("local", "My own computer (Ollama / LM Studio)", "openai", "http://192.168.1.2:11434/v1", "llama3.2", "", false),
        Prov("custom", "Custom (any OpenAI-style address)", "openai", "", "", "", true)
    )

    @Volatile var lastError = ""

    /** Cleans a pasted key: removes spaces, new lines, quotes and a leading "Bearer". */
    fun cleanKey(s: String): String {
        var k = s.trim().trim('"', '\'', '`')
        if (k.startsWith("Bearer ", true)) k = k.substring(7)
        return k.replace(Regex("\\s+"), "")
    }

    fun modelFor(p: SharedPreferences, pr: Prov): String =
        p.getString("ai_model_" + pr.id, null)?.takeIf { it.isNotBlank() } ?: pr.model

    private fun hint(code: Int): String = when (code) {
        401, 403 -> "HTTP $code: the key was rejected (wrong, expired or for another AI)"
        404 -> "HTTP 404: wrong model name or API address"
        429 -> "HTTP 429: out of free quota or too many requests"
        else -> "HTTP $code"
    }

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

    fun prov(p: SharedPreferences): Prov {
        val id = p.getString("ai_provider", "gemini")
        return PROVIDERS.firstOrNull { it.id == id } ?: PROVIDERS[0]
    }

    fun base(p: SharedPreferences): String = baseFor(p, prov(p))

    fun model(p: SharedPreferences): String = modelFor(p, prov(p))

    /** The saved key for the chosen provider (each provider keeps its own). */
    fun getKey(ctx: Context): String? {
        val p = Cfg.prefs(ctx)
        val pr = prov(p)
        val k = SecureStore.get(ctx, "ai_key_" + pr.id)
        if (!k.isNullOrBlank()) return k
        return if (pr.needsKey) null else "none"
    }

    fun enabled(ctx: Context): Boolean = Cfg.prefs(ctx).getBoolean("kuu_ai", false) && getKey(ctx) != null

    private fun callModel(p: SharedPreferences, key: String, system: String, msgs: List<Pair<String, String>>): String =
        if (prov(p).type == "anthropic") anthropic(p, key, system, msgs) else openai(p, key, system, msgs)

    fun ask(ctx: Context, text: String, st: KuuStats, level: Int, done: (Reply?) -> Unit) {
        Thread {
            val r = try { chatOnce(ctx, text, st, level) } catch (e: Exception) { lastError = e.message ?: e.javaClass.simpleName; null }
            done(r)
        }.start()
    }

    fun test(ctx: Context, done: (Boolean, String) -> Unit) {
        Thread {
            try {
                val key = getKey(ctx)
                if (key.isNullOrBlank()) { done(false, "No API key saved for " + prov(Cfg.prefs(ctx)).label); return@Thread }
                val p = Cfg.prefs(ctx)
                val raw = callModel(p, key, "You are Kuu, a cute bunny.", listOf(Pair("user", "say hi in five words")))
                done(true, raw.replace(Regex("\\[\\[[^\\]]*\\]\\]"), "").trim().take(90))
            } catch (e: Exception) { done(false, e.message ?: "failed") }
        }.start()
    }

    private fun chatOnce(ctx: Context, text: String, st: KuuStats, level: Int): Reply? {
        val p = Cfg.prefs(ctx)
        val key = getKey(ctx) ?: run { lastError = "no API key saved"; return null }
        val system = systemPrompt(ctx, st, level)
        val hist = KuuMemory.history(ctx).takeLast(24).toMutableList()
        hist.add(Pair("user", text))
        val msgs = normalize(hist)
        val raw = callModel(p, key, system, msgs)
        val reply = parse(ctx, raw)
        if (reply.text.isBlank()) { lastError = "empty answer"; return null }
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
            base(p).trimEnd('/') + "/v1/messages",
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
        val root = base(p).trimEnd('/')
        if (root.isEmpty()) throw IOException("Set the API address first")
        val arr = JSONArray()
        arr.put(JSONObject().put("role", "system").put("content", system))
        for ((r, c) in msgs) arr.put(JSONObject().put("role", r).put("content", c))
        val pr = prov(p)
        val m = model(p)
        val body = JSONObject().put("model", m).put("messages", arr)
        // Gemini "thinking" models spend the token budget thinking and send an empty answer, so give room and turn thinking off on Flash.
        body.put(if (pr.id == "openai") "max_completion_tokens" else "max_tokens", if (pr.id == "gemini") 2048 else 600)
        if (pr.id == "gemini" && m.contains("2.5") && m.contains("flash")) body.put("reasoning_effort", "none")
        val res = post("$root/chat/completions", mapOf("Authorization" to "Bearer $key", "content-type" to "application/json"), body.toString())
        val choice = JSONObject(res).getJSONArray("choices").getJSONObject(0)
        val msg = choice.optJSONObject("message")
        val text = if (msg == null || msg.isNull("content")) "" else msg.optString("content")
        if (text.isBlank()) throw IOException("the AI sent no text (finish: " + choice.optString("finish_reason", "?") + ")")
        return text
    }

    private fun get(url: String, headers: Map<String, String>): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        for ((k, v) in headers) c.setRequestProperty(k, v)
        val code = c.responseCode
        val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw IOException(hint(code) + " | " + txt.take(100))
        return txt
    }

    private val SKIP = Regex("embed|whisper|tts|dall-e|moderation|image|audio|realtime|transcribe|rerank|guard|aqa|imagen|veo|robotics|computer-use|live")

    private val MODELS = mapOf(
        "gemini" to listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.5-pro", "gemini-2.0-flash"),
        "groq" to listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant", "openai/gpt-oss-20b", "openai/gpt-oss-120b"),
        "openrouter" to listOf("meta-llama/llama-3.3-70b-instruct:free", "openrouter/auto"),
        "xai" to listOf("grok-3-mini", "grok-3", "grok-4"),
        "openai" to listOf("gpt-4o-mini", "gpt-4.1-mini", "gpt-4.1", "gpt-4o"),
        "anthropic" to listOf("claude-haiku-5-5", "claude-sonnet-5-5", "claude-opus-5-5"),
        "mistral" to listOf("mistral-small-latest", "mistral-medium-latest", "mistral-large-latest"),
        "deepseek" to listOf("deepseek-chat", "deepseek-reasoner"),
        "local" to listOf("llama3.2", "qwen2.5", "mistral")
    )

    fun defaultModels(pr: Prov): List<String> = MODELS[pr.id] ?: listOf(pr.model).filter { it.isNotBlank() }

    fun cachedModels(p: SharedPreferences, pr: Prov): List<String> =
        (p.getString("ai_models_" + pr.id, "") ?: "").split('\n').filter { it.isNotBlank() }

    fun baseFor(p: SharedPreferences, pr: Prov): String =
        p.getString("ai_base_" + pr.id, null)?.takeIf { it.isNotBlank() } ?: pr.base

    /** Asks the provider which models it offers (GET /models) so nobody has to type a model name. */
    fun fetchModels(p: SharedPreferences, pr: Prov, base: String, key: String, done: (List<String>?, String) -> Unit) {
        Thread {
            try {
                val root = base.trimEnd('/')
                if (root.isEmpty()) throw IOException("Set the API address first")
                val txt = if (pr.type == "anthropic")
                    get("$root/v1/models?limit=100", mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01"))
                else get("$root/models", if (key.isBlank() || key == "none") emptyMap() else mapOf("Authorization" to "Bearer $key"))
                val j = JSONObject(txt)
                val arr = j.optJSONArray("data") ?: j.optJSONArray("models") ?: throw IOException("no model list in the answer")
                val out = sortedSetOf<String>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i)
                    val raw = if (o != null) o.optString("id", o.optString("name", "")) else arr.optString(i)
                    val id = raw.removePrefix("models/")
                    if (id.isNotBlank() && !SKIP.containsMatchIn(id.lowercase())) out.add(id)
                }
                if (out.isEmpty()) throw IOException("the list was empty")
                val list = out.toList().take(80)
                p.edit().putString("ai_models_" + pr.id, list.joinToString("\n")).apply()
                done(list, "")
            } catch (e: Exception) { done(null, e.message ?: "failed") }
        }.start()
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
        if (code !in 200..299) throw IOException(hint(code) + " | " + txt.take(100))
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
