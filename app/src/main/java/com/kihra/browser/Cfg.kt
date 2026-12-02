package com.kihra.browser

import android.content.Context
import android.content.SharedPreferences
import java.net.URLEncoder

object Cfg {
    val D_BAR = 0xFF1E1E2E.toInt()
    val D_TEXT = 0xFFFFFFFF.toInt()
    val D_ACC = 0xFF7C4DFF.toInt()
    val D_BG = 0xFF11111B.toInt()

    val engines = linkedMapOf(
        "DuckDuckGo" to "https://duckduckgo.com/?q=%s",
        "Google" to "https://www.google.com/search?q=%s",
        "Brave" to "https://search.brave.com/search?q=%s",
        "Bing" to "https://www.bing.com/search?q=%s",
        "Startpage" to "https://www.startpage.com/do/search?q=%s",
        "Ecosia" to "https://www.ecosia.org/search?q=%s"
    )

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
