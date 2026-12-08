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
    class Prov(val id: String, val label: String, val type: String, val base: String, val model: String, val keyUrl: String, val needsKey: Boolean = true, val note: String = "")

    /** FREE options only. "openai" type = the common OpenAI-style API that Gemini, Groq, OpenRouter, Mistral and local servers speak. */
    val PROVIDERS = listOf(
        Prov("gemini", "Google Gemini", "openai", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.5-flash", "https://aistudio.google.com/apikey",
            note = "Free tier with limits. Free models: the Flash and Flash-Lite ones. Pro models are paid, so they are hidden."),
        Prov("groq", "Groq", "openai", "https://api.groq.com/openai/v1", "openai/gpt-oss-20b", "https://console.groq.com/keys",
            note = "Free plan with rate limits, very fast. Models: GPT-OSS, Llama and others."),
        Prov("openrouter", "OpenRouter", "openai", "https://openrouter.ai/api/v1", "", "https://openrouter.ai/keys",
            note = "Only models marked free are listed (the list loads from OpenRouter itself)."),
        Prov("mistral", "Mistral", "openai", "https://api.mistral.ai/v1", "mistral-small-latest", "https://console.mistral.ai/api-keys",
            note = "Free Experiment plan with limits (Mistral may use chats to improve its models)."),
        Prov("offline", "Offline on this phone", "offline", "", "qwen3-0.6b", "", false,
            note = "Runs on your phone, nothing leaves it, no key and no limits. One-time download."),
        Prov("local", "My own computer (Ollama / LM Studio)", "openai", "http://192.168.1.2:11434/v1", "llama3.2", "", false,
            note = "Free if you run Ollama or LM Studio on your PC."),
        Prov("custom", "Custom (any OpenAI-style address)", "openai", "", "", "", true,
            note = "Your own address. Check that provider's pricing yourself.")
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

    private val ACTIONS = setOf("newtab", "private", "tint", "downloads", "settings", "bookmark", "mute_site")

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
            "add [[do:newtab]], [[do:private]], [[do:tint]], [[do:downloads]], [[do:settings]], [[do:bookmark]] or [[do:mute_site]] (stay quiet about the current site). " +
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

    private fun callModel(ctx: Context, p: SharedPreferences, key: String, system: String, msgs: List<Pair<String, String>>, onPartial: ((String) -> Unit)?): String =
        if (prov(p).type == "offline") KuuLocal.chat(ctx, p.getString("ai_model_offline", null) ?: prov(p).model, system, msgs)
        else openai(p, key, system, msgs, onPartial)

    /** onPartial receives the answer as it arrives (word by word) when the AI supports streaming. */
    fun ask(ctx: Context, text: String, st: KuuStats, level: Int, onPartial: ((String) -> Unit)?, done: (Reply?) -> Unit) {
        Thread {
            val r = try { chatOnce(ctx, text, st, level, onPartial) } catch (e: Exception) { lastError = e.message ?: e.javaClass.simpleName; null }
            if (r != null) lastError = ""
            done(r)
        }.start()
    }

    fun test(ctx: Context, done: (Boolean, String) -> Unit) {
        Thread {
            try {
                val key = getKey(ctx)
                if (key.isNullOrBlank()) { done(false, "No API key saved for " + prov(Cfg.prefs(ctx)).label); return@Thread }
                val p = Cfg.prefs(ctx)
                val note = verifyModel(ctx, prov(p), key)
                val raw = callModel(ctx, p, key, "You are Kuu, a cute bunny.", listOf(Pair("user", "say hi in five words")), null)
                lastError = ""
                done(true, (if (note != null) "$note " else "") + raw.replace(Regex("\\[\\[[^\\]]*\\]\\]"), "").trim().take(90))
            } catch (e: Exception) { done(false, e.message ?: "failed") }
        }.start()
    }

    /** A one-off comment about what the user opened or plays (no chat memory is touched). */
    fun remark(ctx: Context, st: KuuStats, level: Int, what: String, done: (Reply?) -> Unit) {
        Thread {
            val r = try {
                val p = Cfg.prefs(ctx)
                val key = getKey(ctx) ?: throw IOException("no API key saved")
                val system = systemPrompt(ctx, st, level)
                val msg = "(Not a question. React in one short in-character remark, 12 words at most, no questions, to this: $what)"
                val rep = parse(ctx, callModel(ctx, p, key, system, listOf(Pair("user", msg)), null))
                if (rep.text.isBlank()) null else Reply(rep.mood, rep.text, null)
            } catch (e: Exception) { null }
            done(r)
        }.start()
    }

    private fun chatOnce(ctx: Context, text: String, st: KuuStats, level: Int, onPartial: ((String) -> Unit)?): Reply? {
        val p = Cfg.prefs(ctx)
        val key = getKey(ctx) ?: run { lastError = "no API key saved"; return null }
        val system = systemPrompt(ctx, st, level)
        val hist = KuuMemory.history(ctx).takeLast(24).toMutableList()
        hist.add(Pair("user", text))
        val msgs = normalize(hist)
        val raw = callModel(ctx, p, key, system, msgs, onPartial)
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

    private fun openai(p: SharedPreferences, key: String, system: String, msgs: List<Pair<String, String>>, onDelta: ((String) -> Unit)?): String {
        val root = base(p).trimEnd('/')
        if (root.isEmpty()) throw IOException("Set the API address first")
        val arr = JSONArray()
        arr.put(JSONObject().put("role", "system").put("content", system))
        for ((r, c) in msgs) arr.put(JSONObject().put("role", r).put("content", c))
        val pr = prov(p)
        val m = model(p)
        val body = JSONObject().put("model", m).put("messages", arr)
        // Gemini "thinking" models spend the token budget thinking and send an empty answer, so give room and turn thinking off on Flash.
        body.put("max_tokens", if (pr.id == "gemini") 2048 else 600)
        // less thinking = faster answers, fewer timeouts (Gemini only)
        if (pr.id == "gemini") {
            if (m.contains("2.5") && m.contains("flash")) body.put("reasoning_effort", "none")
            else if (m.contains("flash") || m.contains("lite")) body.put("reasoning_effort", "low")
        }
        val url = "$root/chat/completions"
        val hdr = mapOf("Authorization" to "Bearer $key", "content-type" to "application/json")
        return chatText(url, hdr, body, onDelta)
    }

    /** Streams the answer (words appear as they arrive); falls back to a normal request if streaming is not available. */
    private fun chatText(url: String, hdr: Map<String, String>, body: JSONObject, onDelta: ((String) -> Unit)?): String {
        var stream = onDelta != null
        var tries = 0
        while (true) {
            tries++
            try {
                if (stream && onDelta != null) {
                    body.put("stream", true)
                    val text = postStream(url, hdr, body.toString(), onDelta)
                    if (text.isBlank()) throw IOException("the AI sent no text")
                    return text
                }
                body.remove("stream")
                val res = post(url, hdr, body.toString())
                val choice = JSONObject(res).getJSONArray("choices").getJSONObject(0)
                val msg = choice.optJSONObject("message")
                val text = if (msg == null || msg.isNull("content")) "" else msg.optString("content")
                if (text.isBlank()) throw IOException("the AI sent no text (finish: " + choice.optString("finish_reason", "?") + ")")
                return text
            } catch (e: HttpFail) {
                if (e.code == 400 && body.has("reasoning_effort") && tries < 3) { body.remove("reasoning_effort"); continue }
                throw e
            } catch (e: IOException) {
                if (stream && tries < 3) { stream = false; continue }
                throw e
            }
        }
    }

    private fun postStream(url: String, headers: Map<String, String>, body: String, onDelta: (String) -> Unit): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 20000
        c.readTimeout = 120000
        c.doOutput = true
        c.setRequestProperty("Accept", "text/event-stream")
        for ((k, v) in headers) c.setRequestProperty(k, v)
        c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val code = c.responseCode
        if (code !in 200..299) {
            val txt = c.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            throw HttpFail(code, hint(code) + " | " + txt.take(100))
        }
        val sb = StringBuilder()
        c.inputStream.bufferedReader().useLines { lines ->
            for (line in lines) {
                if (!line.startsWith("data:")) continue
                val d = line.removePrefix("data:").trim()
                if (d == "[DONE]") break
                try {
                    val t = JSONObject(d).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta")?.optString("content", "") ?: ""
                    if (t.isNotEmpty() && t != "null") { sb.append(t); onDelta(sb.toString()) }
                } catch (e: Exception) { }
            }
        }
        return sb.toString()
    }

    private fun get(url: String, headers: Map<String, String>): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 60000
        for ((k, v) in headers) c.setRequestProperty(k, v)
        val code = c.responseCode
        val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw IOException(hint(code) + " | " + txt.take(100))
        return txt
    }

    private val SKIP = Regex("embed|whisper|tts|dall-e|moderation|image|audio|realtime|transcribe|rerank|guard|aqa|imagen|veo|robotics|computer|translate|lyria|live|ocr|orpheus|compound")

    /** Known free models, checked against the providers' pricing pages. The real list is always loaded from the provider itself. */
    private val MODELS = mapOf(
        "gemini" to listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-3.1-flash-lite", "gemini-3.5-flash"),
        "groq" to listOf("openai/gpt-oss-20b", "openai/gpt-oss-120b", "llama-3.3-70b-versatile", "llama-3.1-8b-instant"),
        "mistral" to listOf("mistral-small-latest", "mistral-medium-latest"),
        "local" to listOf("llama3.2", "qwen2.5", "mistral")
    )

    fun defaultModels(pr: Prov): List<String> = MODELS[pr.id] ?: listOf(pr.model).filter { it.isNotBlank() }

    fun cachedModels(p: SharedPreferences, pr: Prov): List<String> =
        (p.getString("ai_models_" + pr.id, "") ?: "").split('\n').filter { it.isNotBlank() }

    fun baseFor(p: SharedPreferences, pr: Prov): String =
        p.getString("ai_base_" + pr.id, null)?.takeIf { it.isNotBlank() } ?: pr.base

    /** Asks the provider which models it offers (GET /models) and keeps only the FREE ones. Throws IOException on failure. */
    fun listModels(pr: Prov, base: String, key: String): List<String> {
        val root = base.trimEnd('/')
        if (root.isEmpty()) throw IOException("Set the API address first")
        val txt = get("$root/models", if (key.isBlank() || key == "none") emptyMap() else mapOf("Authorization" to "Bearer $key"))
        val j = JSONObject(txt)
        val arr = j.optJSONArray("data") ?: j.optJSONArray("models") ?: throw IOException("no model list in the answer")
        val out = sortedSetOf<String>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)
            val raw = if (o != null) o.optString("id", o.optString("name", "")) else arr.optString(i)
            val id = raw.removePrefix("models/")
            if (id.isBlank() || SKIP.containsMatchIn(id.lowercase())) continue
            val free = when (pr.id) {
                "openrouter" -> {
                    val pz = o?.optJSONObject("pricing")
                    pz != null && pz.optString("prompt", "1").toDoubleOrNull() == 0.0 && pz.optString("completion", "1").toDoubleOrNull() == 0.0
                }
                "gemini" -> id.contains("flash") || id.contains("gemma") || id == "gemini-2.5-pro"
                else -> true
            }
            if (free) out.add(id)
        }
        if (out.isEmpty()) throw IOException("no free models in the list")
        return out.toList().take(80)
    }

    fun fetchModels(p: SharedPreferences, pr: Prov, base: String, key: String, done: (List<String>?, String) -> Unit) {
        Thread {
            try {
                val list = listModels(pr, base, key)
                p.edit().putString("ai_models_" + pr.id, list.joinToString("\n")).apply()
                done(list, "")
            } catch (e: Exception) { done(null, e.message ?: "failed") }
        }.start()
    }

    /** Checks the saved model against what the provider really offers; if it is gone, switches to a free one that works. */
    fun verifyModel(ctx: Context, pr: Prov, key: String): String? {
        if (pr.type == "offline" || pr.id == "local" || pr.id == "custom") return null
        val p = Cfg.prefs(ctx)
        val list = try { listModels(pr, baseFor(p, pr), key) } catch (e: Exception) { return null }
        p.edit().putString("ai_models_" + pr.id, list.joinToString("\n")).apply()
        val cur = modelFor(p, pr)
        if (cur in list) return null
        val pick = defaultModels(pr).firstOrNull { it in list } ?: list.first()
        p.edit().putString("ai_model_" + pr.id, pick).apply()
        return "\"$cur\" is not offered (for free) anymore, switched to \"$pick\"."
    }

    private class HttpFail(val code: Int, msg: String) : IOException(msg)

    /** One automatic retry when the network drops or the AI is slow; real errors (wrong key...) are not retried. */
    private fun post(url: String, headers: Map<String, String>, body: String): String {
        var last: IOException? = null
        for (i in 0..1) {
            try { return postOnce(url, headers, body) } catch (e: HttpFail) { throw e } catch (e: IOException) { last = e }
        }
        throw IOException("no answer in time (" + (last?.message ?: "timeout") + "). check your internet or pick a lighter model")
    }

    private fun postOnce(url: String, headers: Map<String, String>, body: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 20000
        c.readTimeout = 120000
        c.doOutput = true
        for ((k, v) in headers) c.setRequestProperty(k, v)
        c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val code = c.responseCode
        val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw HttpFail(code, hint(code) + " | " + txt.take(100))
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
