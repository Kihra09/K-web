package com.kihra.browser

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class Reply(val mood: Mood, val text: String, val action: String? = null)

/**
 * Everything Kuu says is written here, by hand. No servers, no AI calls, nothing leaves the phone.
 * To teach her something new, add a rule to reply().
 */
object KuuBrain {
    val LEVELS = listOf("stranger", "friend", "bestie", "soulmate")

    fun level(pets: Int): Int = if (pets >= 120) 3 else if (pets >= 40) 2 else if (pets >= 10) 1 else 0

    private fun pick(vararg s: String): String = s[Random.nextInt(s.size)]

    val PET_LINES = listOf(
        "hehe \u2661", "*happy bunny noises*", "again again!", "my ears!! \u2661", "you're so gentle...",
        "more headpats pls", "i'm melting~", "best human ever \u2661", "nyoom!! (that's me being happy)"
    )
    val NO_PET = listOf(
        "NO PETTING until you close some tabs!!", "hmph. tabs first. pets later.",
        "i'm too mad to be cute right now >:("
    )
    val CALM = listOf(
        "ahh... much better. thank you \u2661", "see? so tidy now \u2661", "okay okay i forgive you ~"
    )
    val NERVOUS = listOf(
        "um... that's a lot of tabs...", "my ears are twitching. 6 tabs?", "careful... i can feel it coming..."
    )
    val SCOLD = listOf(
        "TOO MANY TABS!! >:(", "CLOSE SOME TABS RIGHT NOW!!", "i can't see the page for all the tabs!!",
        "do you even READ these?!", "my headset is overheating!!", "ONE. MORE. TAB. i dare you."
    )
    val SCOLD_HARD = listOf(
        "THAT'S IT. I'M GOING ON STRIKE.", "this is a browser, not a collection!!", "i hate this. i hate this so much."
    )
    val JOKES = listOf(
        "why did the tab go to therapy? too many windows open inside.",
        "what do you call a bunny on the internet? a hop-link!",
        "i told my cache a secret. now everyone knows it.",
        "why was the cookie sad? it was being tracked... but i blocked it \u2661",
        "404: joke not found. just kidding, this is it.",
        "what's a browser's favorite snack? cookies, but only the ones it picked itself."
    )
    private val IDLE_TIPS = listOf(
        "tip: long-press a link to open it in a private tab.",
        "tip: swipe the address bar left or right to change tabs.",
        "tip: pull down at the top of a page to refresh.",
        "tip: the night tint is in the menu. be kind to your eyes \u2661"
    )

    fun reply(raw: String, st: KuuStats, level: Int, hour: Int): Reply {
        val t = raw.lowercase().trim()
        fun w(vararg words: String): Boolean = words.any { Regex("\\b" + Regex.escape(it) + "\\b").containsMatchIn(t) }
        fun has(vararg parts: String): Boolean = parts.any { t.contains(it) }

        if (t.isEmpty()) return Reply(Mood.HAPPY, "...? i'm listening \u2661")

        if (has("kill myself", "suicide", "want to die", "hurt myself", "end my life"))
            return Reply(Mood.SAD,
                "i'm really worried about you. please talk to someone you trust, or a local crisis line, right now. " +
                    "you matter way more than any tab. i'm here, but they can really help \u2661")

        if (has("headpat", "pet you", "pat you", "*pat*")) return Reply(Mood.BLUSH, pick(*PET_LINES.toTypedArray()))

        if (w("hi", "hello", "hey", "hiya", "yo", "heyy", "hii"))
            return Reply(Mood.HAPPY, when {
                st.tabs >= 8 -> "oh. hi. ...you have ${st.tabs} tabs open. we'll talk about it."
                level >= 2 -> pick("bestie!! \u2661 i missed you", "hiii!! what are we browsing?")
                else -> pick("hi hi!! \u2661", "hello \u2661 what are we looking at today?")
            })

        if (has("how are you", "how r u", "how're you", "you ok", "you okay", "how do you feel"))
            return when {
                st.tabs >= 8 -> Reply(Mood.ANGRY, "i'd be better with fewer tabs... >:(")
                hour in 0..4 -> Reply(Mood.SLEEPY, "sleepy... but i'm here for you \u2661")
                else -> Reply(Mood.HAPPY, pick("doing great! my ears are fluffy \u2661", "good! i like it when you're here \u2661"))
            }

        if (has("your name", "who are you", "what are you"))
            return Reply(Mood.HAPPY, "i'm Kuu! a marshmallow bunny who lives in this little window and watches over your browsing \u2661")

        if (w("joke", "funny", "laugh")) return Reply(Mood.PARTY, pick(*JOKES.toTypedArray()))

        if (has("what time", "the time", "what's the time"))
            return Reply(Mood.HAPPY, "it's " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date()) + " \u2661")

        if (has("tracker", "blocked", "block stats", "how many blocked")) {
            return if (st.blocked == 0) Reply(Mood.HAPPY, "i haven't blocked anything yet. the web is being nice today \u2661")
            else Reply(Mood.SHIELD, "i've blocked ${st.blocked} trackers for you so far! nobody follows you on my watch \u2661")
        }

        if (has("how many tabs", "tab count", "my tabs"))
            return when {
                st.tabs >= 8 -> Reply(Mood.ANGRY, "${st.tabs} tabs. ${st.tabs}. please.")
                st.tabs >= 6 -> Reply(Mood.SAD, "${st.tabs} tabs... that's a lot, but i believe in you")
                else -> Reply(Mood.HAPPY, "${st.tabs} tab" + (if (st.tabs == 1) "" else "s") + " open. perfectly reasonable \u2661")
            }

        if (has("shh", "be quiet", "stop commenting", "mute this", "quiet on this"))
            return Reply(Mood.HAPPY, "okay, i'll stay quiet on this site \u2661", "mute_site")
        if (has("this page", "this site", "what am i", "where am i"))
            return if (st.page.isNotBlank()) Reply(Mood.HAPPY, "you're on \"" + st.page.take(50) + "\" \u2661 " + KuuRemarks.line(KuuRemarks.category("", st.page)))
            else Reply(Mood.SAD, "i can't see the page... turn on \"Let Kuu see the title\" in Settings > Kuu (advanced) \u2661")
        if (has("new tab", "open tab", "open a tab")) return Reply(Mood.HAPPY, "okie, new tab \u2661", "newtab")
        if (has("private", "incognito", "secret")) return Reply(Mood.HAPPY, "shh... private tab, nobody will know \u2661", "private")
        if (has("night", "tint", "dark mode", "my eyes", "too bright"))
            return Reply(Mood.SLEEPY, "toggling the night tint. be kind to your eyes \u2661", "tint")
        if (has("download")) return Reply(Mood.HAPPY, "opening your downloads \u2661", "downloads")
        if (has("setting", "option", "theme", "customize")) return Reply(Mood.SPARKLE, "let's make it yours \u2661", "settings")
        if (has("bookmark", "pin this", "save this", "save page")) return Reply(Mood.HAPPY, "pinning it to your speed dial \u2661", "bookmark")

        if (has("random", "surprise", "bored", "nothing to do")) {
            return Reply(Mood.PARTY, "bored? let's wander somewhere random on wikipedia \u2661", "random")
        }

        if (has("i love you", "love you", "like you", "you're cute", "you are cute", "cutie", "so cute")) {
            return when {
                level >= 3 -> Reply(Mood.BLUSH, "i love you too!! you're my favorite human in the whole internet \u2661\u2661")
                level >= 1 -> Reply(Mood.BLUSH, "e-eh?! ...i like you too \u2661")
                else -> Reply(Mood.BLUSH, "w-we just met!! ...but thank you \u2661")
            }
        }

        if (has("thank", "thx", "ty ")) return Reply(Mood.HAPPY, pick("you're welcome \u2661", "anytime~", "that's what i'm here for \u2661"))

        if (has("good night", "goodnight", "gn", "going to sleep", "sleep now", "bye", "goodbye", "see you"))
            return Reply(Mood.SLEEPY, if (has("bye", "see you", "goodbye")) "bye bye~ come back soon \u2661" else "good night \u2661 i'll guard your tabs")

        if (has("sad", "lonely", "tired", "stressed", "anxious", "cry", "bad day", "depressed"))
            return Reply(Mood.SAD, "hey... come here \u2661 drink some water, stretch your shoulders, and take a slow breath. i'm right here with you.")

        if (has("stupid", "hate you", "ugly", "shut up", "useless", "dumb"))
            return Reply(Mood.SAD, "ouch... okay. but i still like you \u2661")

        if (has("sorry", "my bad", "apologize"))
            return Reply(if (st.tabs >= 8) Mood.ANGRY else Mood.HAPPY,
                if (st.tabs >= 8) "...fine. but close some tabs and we're even." else "it's okay \u2661 no big deal")

        if (has("close tabs", "too many tabs", "close some"))
            return Reply(if (st.tabs >= 8) Mood.ANGRY else Mood.HAPPY,
                if (st.tabs >= 8) "YES. PLEASE. long-press the tab counter or tap the [${st.tabs}] to close some!"
                else "you're doing fine! only ${st.tabs} open \u2661")

        if (w("help") || has("what can you do", "commands", "what do you do"))
            return Reply(Mood.SPARKLE,
                "i can chat, tell jokes, play games, set reminders (say 'remind me in 10 minutes to stretch'), say the time, count your blocked trackers and tabs, and do things: " +
                    "try 'new tab', 'private tab', 'night tint', 'downloads', 'settings', 'bookmark', or 'i'm bored'. " +
                    "and you can pet me!")

        if (has("tip", "advice", "hint")) return Reply(Mood.HAPPY, pick(*IDLE_TIPS.toTypedArray()))

        return Reply(Mood.HAPPY, pick(
            "hmm, i'm not sure what that means, but i like hearing you talk \u2661",
            "nyaa? try 'help' and i'll tell you what i know~",
            "i'm a simple bunny... can you say it another way?",
            "*tilts head* ...tell me more? \u2661"
        ))
    }
}
