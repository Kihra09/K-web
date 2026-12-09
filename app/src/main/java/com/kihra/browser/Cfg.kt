package com.kihra.browser

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import java.net.URLEncoder

object Cfg {
    val D_BAR = 0xFFE8D2F8.toInt()
    val D_TEXT = 0xFF4B2BC4.toInt()
    val D_ACC = 0xFFFF7FD6.toInt()
    val D_BG = 0xFFF4E6FC.toInt()

    val engines = linkedMapOf(
        "DuckDuckGo" to "https://duckduckgo.com/?q=%s",
        "Google" to "https://www.google.com/search?q=%s",
        "Brave" to "https://search.brave.com/search?q=%s",
        "Bing" to "https://www.bing.com/search?q=%s",
        "Startpage" to "https://www.startpage.com/do/search?q=%s",
        "Ecosia" to "https://www.ecosia.org/search?q=%s"
    )

    /** Pastel diamond tile, scaled up crisp, repeated. */
    fun patternBg(ctx: Context): BitmapDrawable {
        val src = BitmapFactory.decodeResource(ctx.resources, R.drawable.pattern_tile)
        val big = Bitmap.createScaledBitmap(src, src.width * 6, src.height * 6, false)
        return BitmapDrawable(ctx.resources, big).apply {
            setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            isFilterBitmap = false
        }
    }

    val ZOOMS = floatArrayOf(0.8f, 1.0f, 1.2f, 1.5f, 2.0f)
    fun zoomFactor(p: SharedPreferences): Float = ZOOMS[p.getInt("zoom", 1).coerceIn(0, ZOOMS.size - 1)]

    /** Latest section of CHANGELOG.md (copied into assets at build time). */
    fun whatsNew(ctx: Context): String = try {
        val t = ctx.assets.open("CHANGELOG.md").bufferedReader().use { it.readText() }
        val parts = t.split(Regex("(?m)^## "))
        if (parts.size > 1) parts[1].trim().lines().take(5).joinToString("\n") else t.trim()
    } catch (e: Exception) { "" }

    fun prefs(c: Context): SharedPreferences = c.getSharedPreferences("kihra", Context.MODE_PRIVATE)

    fun searchUrl(p: SharedPreferences, q: String): String {
        val tpl = engines[p.getString("engine", "DuckDuckGo")] ?: engines.getValue("DuckDuckGo")
        return tpl.replace("%s", URLEncoder.encode(q, "UTF-8"))
    }

    fun resolve(p: SharedPreferences, text: String): String {
        val t = text.trim()
        if (t.isEmpty()) return ""
        if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://\\S+$").matches(t) || t.startsWith("about:")) return t
        if (Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+(:\\d+)?(/.*)?$").matches(t)) return "http://$t"
        if (!t.contains(' ') && (t.contains('.') || t.startsWith("localhost"))) return "https://$t"
        return searchUrl(p, t)
    }
}
