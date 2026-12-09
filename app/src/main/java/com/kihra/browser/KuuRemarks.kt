package com.kihra.browser

import kotlin.random.Random

/** What Kuu says about the site you open or the video / song you play. Hand-written, private, original. */
object KuuRemarks {
    private var last = ""

    private class Set(val mood: Mood, val lines: List<String>)

    private val SETS = mapOf(
        "video" to Set(Mood.HAPPY, listOf("ooh, watch time~ i'll be quiet \u2661", "just one more video, right? ...right?", "popcorn! i mean, pixels \u2661")),
        "music" to Set(Mood.PARTY, listOf("good taste \u2661 turn it up a little~", "i'm bobbing my ears to this", "headset on, vibes on \u2661")),
        "social" to Set(Mood.HAPPY, listOf("say hi to everyone for me~", "scroll gently... drink some water \u2661", "no doomscrolling past midnight, okay?")),
        "shopping" to Set(Mood.HAPPY, listOf("shopping again? i believe in your wallet \u2661", "add to cart... but do we NEED it?", "i'll guard your card. mostly.")),
        "code" to Set(Mood.SPARKLE, listOf("coding time!! go go hero~", "bug hunting? i'll cheer \u2661", "rubber duck? i volunteer.")),
        "game" to Set(Mood.PARTY, listOf("game time!! \u2661 i'll cheer from the corner", "don't forget to blink~", "ooh, can i watch?")),
        "learn" to Set(Mood.SPARKLE, listOf("learning something new! smart bun \u2661", "brain snacks~ yum", "take notes, i'll remember too \u2661")),
        "news" to Set(Mood.SHIELD, listOf("staying informed \u2661 but breathe, okay?", "big world... small bunny. i'm here \u2661")),
        "search" to Set(Mood.HAPPY, listOf("hmm, what are we hunting for?", "ooh, a mystery~", "i hope the first result is the good one \u2661")),
        "ai" to Set(Mood.BLUSH, listOf("another AI?! i'm a little jealous \u2661", "say hi to my cousin... i guess \u2661")),
        "other" to Set(Mood.HAPPY, listOf("new place! sniff sniff~", "interesting... \u2661", "ooh, where are we?"))
    )

    private val WATCHING = listOf(
        "ooh, \"{t}\"... good pick \u2661", "now playing \"{t}\"~ i'll be quiet \u2661",
        "\"{t}\"! one of my favorites (i say that about everything) \u2661"
    )

    fun category(host: String, title: String): String {
        val h = host.lowercase()
        val t = title.lowercase()
        fun inHost(vararg k: String) = k.any { h.contains(it) }
        fun inTitle(vararg k: String) = k.any { t.contains(it) }
        return when {
            inHost("claude.ai", "chatgpt", "openai.com", "gemini.google", "copilot.microsoft", "perplexity") -> "ai"
            inHost("youtube", "youtu.be", "twitch", "netflix", "vimeo", "dailymotion", "hulu", "disneyplus", "crunchyroll") -> "video"
            inHost("spotify", "soundcloud", "bandcamp", "music.apple", "deezer") -> "music"
            inHost("reddit", "twitter", "instagram", "facebook", "tiktok", "discord", "bsky", "tumblr", "pinterest") || h == "x.com" -> "social"
            inHost("amazon", "ebay", "aliexpress", "etsy", "walmart", "temu", "shein") || inTitle("add to cart", "checkout") -> "shopping"
            inHost("github", "stackoverflow", "gitlab", "developer.") || inTitle("api reference") -> "code"
            inHost("itch.io", "steampowered", "roblox", "miniclip", "poki", "crazygames", "newgrounds") || inTitle("play online") -> "game"
            inHost("wikipedia", "khanacademy", ".edu", "coursera", "duolingo") -> "learn"
            inHost("news", "bbc", "cnn", "reuters", "nytimes", "theguardian") -> "news"
            inHost("google", "bing", "duckduckgo") && inTitle("search") -> "search"
            else -> "other"
        }
    }

    private fun pick(l: List<String>): String {
        var s = l[Random.nextInt(l.size)]
        if (l.size > 1 && s == last) s = l[(l.indexOf(s) + 1) % l.size]
        last = s
        return s
    }

    /** A tiny hand-written hello, once a day. */
    fun dailyNote(): String {
        val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val l = when {
            h in 5..11 -> listOf("good morning! \u2661 new day, new tabs~", "morning!! did you drink water yet?", "rise and shine, bun style \u2661")
            h in 12..16 -> listOf("afternoon check-in: stretch your shoulders~", "halfway through the day! you're doing great \u2661")
            h in 17..21 -> listOf("good evening \u2661 cozy browsing time?", "you made it through the day! proud of you \u2661")
            else -> listOf("it's late... don't stay up too long, okay? \u2661", "sleepy bun says: one more video and then bed \u2661")
        }
        return pick(l)
    }

    fun mood(cat: String): Mood = (SETS[cat] ?: SETS.getValue("other")).mood
    fun line(cat: String): String = pick((SETS[cat] ?: SETS.getValue("other")).lines)
    fun watching(title: String): String = pick(WATCHING).replace("{t}", title.take(40))
}
