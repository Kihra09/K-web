package com.kihra.browser

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import kotlin.random.Random

/** Small things Kuu can do from chat: reminders and two little games. Works with or without AI. */
object KuuTools {
    private val REMIND = Regex("remind me in (\\d+)\\s*(seconds?|secs?|minutes?|mins?|hours?|hrs?)\\s*(?:to|about|that)?\\s*(.*)", RegexOption.IGNORE_CASE)

    fun parseReminder(t: String): Pair<Long, String>? {
        val m = REMIND.find(t) ?: return null
        val n = m.groupValues[1].toLongOrNull() ?: return null
        val u = m.groupValues[2].lowercase()
        val ms = n * (if (u.startsWith("s")) 1000L else if (u.startsWith("m")) 60_000L else 3_600_000L)
        if (ms < 5000L || ms > 24 * 3_600_000L) return null
        return Pair(ms, m.groupValues[3].trim().ifEmpty { "your reminder" })
    }

    fun human(ms: Long): String {
        val s = ms / 1000
        return if (s < 90) "$s seconds" else if (s < 5400) "${(s + 30) / 60} minutes" else "${(s + 1800) / 3600} hours"
    }

    /** Uses an inexact alarm (no special permission), so it may come a little late. */
    fun schedule(ctx: Context, ms: Long, text: String) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            ctx, (System.currentTimeMillis() % 100000).toInt(),
            Intent(ctx, ReminderReceiver::class.java).putExtra("text", text),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + ms, pi)
    }

    // ---------- games ----------
    private var game = ""
    private var secret = 0
    private var tries = 0

    fun gameReply(raw: String): Reply? {
        val t = raw.lowercase().trim()
        if (game.isNotEmpty() && (t == "stop" || t == "quit" || t == "enough" || t == "no more"))
            { game = ""; return Reply(Mood.HAPPY, "okay, that was fun \u2661") }
        if (t.contains("play a game") || t == "game" || t == "games")
            return Reply(Mood.PARTY, "rock paper scissors, or guess the number? just say which \u2661")
        if (t.contains("rock paper") || t == "rps") { game = "rps"; return Reply(Mood.PARTY, "rock, paper or scissors? type one!") }
        if (t.contains("guess") && t.contains("number") || t == "number game") {
            game = "guess"; secret = Random.nextInt(1, 11); tries = 0
            return Reply(Mood.SPARKLE, "i'm thinking of a number from 1 to 10... guess! \u2661")
        }
        if (game == "rps") {
            val mine = listOf("rock", "paper", "scissors")
            val you = mine.firstOrNull { t.contains(it) } ?: return null
            val me = mine[Random.nextInt(3)]
            val beats = mapOf("rock" to "scissors", "paper" to "rock", "scissors" to "paper")
            val msg = when {
                you == me -> Reply(Mood.HAPPY, "i picked $me too! tie~ again?")
                beats[you] == me -> Reply(Mood.SAD, "i picked $me... you win! \u2661 again?")
                else -> Reply(Mood.PARTY, "i picked $me! i win!! hehe \u2661 again?")
            }
            return msg
        }
        if (game == "guess") {
            val g = Regex("\\d+").find(t)?.value?.toIntOrNull() ?: return null
            tries++
            return when {
                g == secret -> { game = ""; Reply(Mood.PARTY, "YES!! it was $secret, you got it in $tries ${if (tries == 1) "try" else "tries"} \u2661") }
                g < secret -> Reply(Mood.HAPPY, "higher~")
                else -> Reply(Mood.HAPPY, "lower~")
            }
        }
        return null
    }
}
