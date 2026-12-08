package com.kihra.browser

import android.net.Uri

/** Small pure web helpers (no screen needed). */
object WebTools {
    private val TRACKING = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id", "fbclid", "gclid", "dclid",
        "msclkid", "mc_eid", "igshid", "yclid", "_hsenc", "_hsmi", "mkt_tok", "vero_id", "twclid", "ttclid"
    )

    fun stripTracking(u: String): String {
        if (!u.startsWith("http") || !u.contains('?')) return u
        return try {
            val uri = Uri.parse(u)
            val names = uri.queryParameterNames
            if (names.none { it.lowercase() in TRACKING }) return u
            val b = uri.buildUpon().clearQuery()
            for (n in names) if (n.lowercase() !in TRACKING) for (v in uri.getQueryParameters(n)) b.appendQueryParameter(n, v)
            b.build().toString()
        } catch (e: Exception) { u }
    }

    fun isLocalHost(h: String) = h == "localhost" || h.endsWith(".local") || h.startsWith("127.") ||
        h.startsWith("192.168.") || h.startsWith("10.") || Regex("^172\\.(1[6-9]|2\\d|3[01])\\.").containsMatchIn(h)

    fun hostOf(url: String): String = try { Uri.parse(url).host ?: "" } catch (e: Exception) { "" }
}
