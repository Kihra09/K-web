package com.kihra.browser

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Offline Kuu: a small open language model that runs ON the phone (Google's LiteRT-LM engine).
 * Free, private, needs a one-time download. Models come from the public "litert-community" page on Hugging Face.
 */
object KuuLocal {
    class Model(val id: String, val label: String, val file: String, val url: String, val approxMb: Int, val note: String, val noThink: Boolean)

    val MODELS = listOf(
        Model("qwen3-0.6b", "Qwen3 0.6B (small and fast)", "Qwen3-0.6B.litertlm",
            "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm", 600,
            "about 0.6 GB, runs on most phones, short simple answers", true),
        Model("gemma4-e2b", "Gemma 4 E2B (smarter)", "gemma-4-E2B-it.litertlm",
            "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm", 2600,
            "about 2.6 GB, needs a recent phone with 6 GB of memory or more", false)
    )

    fun byId(id: String?): Model? = MODELS.firstOrNull { it.id == id }
    private fun dir(ctx: Context): File = File(ctx.filesDir, "kuu_models").apply { mkdirs() }
    fun file(ctx: Context, m: Model): File = File(dir(ctx), m.file)
    fun isDownloaded(ctx: Context, m: Model): Boolean {
        val f = file(ctx, m)
        return f.exists() && f.length() > m.approxMb * 1_000_000L * 8 / 10
    }

    // ---------- download (resumes where it stopped) ----------
    @Volatile var downloading: String? = null
    @Volatile var done = 0L
    @Volatile var total = 0L
    @Volatile var cancel = false

    fun download(ctx: Context, m: Model, onEnd: (Boolean, String) -> Unit) {
        if (downloading != null) return
        val app = ctx.applicationContext
        downloading = m.label
        cancel = false
        done = 0
        total = 0
        Thread {
            var ok = false
            var msg = ""
            try {
                val part = File(dir(app), m.file + ".part")
                val have = if (part.exists()) part.length() else 0L
                val c = URL(m.url).openConnection() as HttpURLConnection
                c.connectTimeout = 20000
                c.readTimeout = 60000
                val tok = SecureStore.get(app, "hf_token")
                if (!tok.isNullOrBlank()) c.setRequestProperty("Authorization", "Bearer $tok")
                if (have > 0) c.setRequestProperty("Range", "bytes=$have-")
                val code = c.responseCode
                if (code == 401 || code == 403) throw IOException("NEEDS_TOKEN")
                if (code == 416) { part.renameTo(file(app, m)); ok = true }
                else if (code !in 200..299) throw IOException("HTTP $code")
                else {
                    val resume = code == 206
                    val len = c.contentLengthLong
                    done = if (resume) have else 0L
                    total = if (len > 0) len + (if (resume) have else 0L) else 0L
                    FileOutputStream(part, resume).use { out ->
                        c.inputStream.use { inp ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                if (cancel) throw IOException("cancelled")
                                val n = inp.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                done += n
                            }
                        }
                    }
                    if (part.length() < m.approxMb * 1_000_000L * 8 / 10) throw IOException("the file looks incomplete, try again")
                    file(app, m).delete()
                    ok = part.renameTo(file(app, m))
                    if (!ok) throw IOException("could not save the file")
                }
            } catch (e: Exception) {
                msg = e.message ?: e.javaClass.simpleName
            }
            downloading = null
            Handler(Looper.getMainLooper()).post { onEnd(ok, msg) }
        }.start()
    }

    fun delete(ctx: Context, m: Model) {
        if (loadedId == m.id) unload()
        file(ctx, m).delete()
        File(dir(ctx), m.file + ".part").delete()
    }

    // ---------- chatting ----------
    private var engine: Engine? = null
    private var loadedId: String? = null
    private var lastUse = 0L
    private val idle = Handler(Looper.getMainLooper())

    @Synchronized
    fun unload() {
        try { engine?.close() } catch (e: Exception) { }
        engine = null
        loadedId = null
    }

    @Synchronized
    fun chat(ctx: Context, modelId: String?, system: String, msgs: List<Pair<String, String>>): String {
        val m = byId(modelId) ?: MODELS[0]
        if (!isDownloaded(ctx, m)) throw IOException("download an offline model first (Settings > AI.exe > Offline)")
        if (engine == null || loadedId != m.id) {
            unload()
            val e = Engine(EngineConfig(modelPath = file(ctx, m).path, backend = Backend.CPU(), cacheDir = ctx.cacheDir.path))
            e.initialize()
            engine = e
            loadedId = m.id
        }
        val e = engine ?: throw IOException("the offline model did not start")
        val initial = msgs.dropLast(1).dropWhile { it.first != "user" }
            .map { if (it.first == "user") Message.user(it.second) else Message.model(it.second) }
        val cfg = ConversationConfig(
            systemInstruction = Contents.of(system),
            initialMessages = initial,
            samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.8)
        )
        val ask = msgs.last().second + if (m.noThink) " /no_think" else ""
        val out = e.createConversation(cfg).use { c -> c.sendMessage(ask).toString() }
        lastUse = System.currentTimeMillis()
        // free the memory when Kuu has been quiet for 5 minutes
        idle.removeCallbacksAndMessages(null)
        idle.postDelayed({ if (System.currentTimeMillis() - lastUse > 290_000) unload() }, 300_000)
        return out.replace(Regex("(?s)<think>.*?</think>"), "").trim()
    }
}
