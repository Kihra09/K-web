package com.kihra.browser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Kuu's saved chat and the little notes she keeps about you. Both live only on this phone. */
object KuuMemory {
    private fun chatFile(ctx: Context) = File(ctx.filesDir, "kuu_chat.json")
    private fun notesFile(ctx: Context) = File(ctx.filesDir, "kuu_notes.json")

    fun history(ctx: Context): List<Pair<String, String>> = try {
        val a = JSONArray(chatFile(ctx).readText())
        (0 until a.length()).map { val o = a.getJSONObject(it); Pair(o.getString("r"), o.getString("c")) }
    } catch (e: Exception) { emptyList() }

    fun addTurn(ctx: Context, user: String, reply: String) {
        val h = history(ctx).toMutableList()
        h.add(Pair("user", user))
        h.add(Pair("assistant", reply))
        val a = JSONArray()
        for ((r, c) in h.takeLast(40)) a.put(JSONObject().put("r", r).put("c", c))
        try { chatFile(ctx).writeText(a.toString()) } catch (e: Exception) { }
    }

    fun clearChat(ctx: Context) { chatFile(ctx).delete() }

    fun notes(ctx: Context): List<String> = try {
        val a = JSONArray(notesFile(ctx).readText())
        (0 until a.length()).map { a.getString(it) }
    } catch (e: Exception) { emptyList() }

    fun addNote(ctx: Context, note: String) {
        val n = note.trim().take(160)
        if (n.isEmpty()) return
        val list = (notes(ctx) + n).distinct().takeLast(25)
        val a = JSONArray()
        list.forEach { a.put(it) }
        try { notesFile(ctx).writeText(a.toString()) } catch (e: Exception) { }
    }

    fun clearNotes(ctx: Context) { notesFile(ctx).delete() }
}
