package com.kihra.browser

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class Dl(
    val id: Long, val url: String, val name: String, val mime: String,
    val total: Long, val done: Long, val status: String,
    val referer: String, val ua: String, val etag: String, val lastmod: String,
    val finalUri: String, val error: String
)

class Db(ctx: Context) : SQLiteOpenHelper(ctx, "kihra.db", null, 3) {
    private val createDownloads = "CREATE TABLE IF NOT EXISTS downloads(" +
        "id INTEGER PRIMARY KEY AUTOINCREMENT, url TEXT, name TEXT, mime TEXT, total INTEGER, done INTEGER, " +
        "status TEXT, referer TEXT, ua TEXT, etag TEXT, lastmod TEXT, final_uri TEXT, error TEXT, created INTEGER)"

    private val createPerms = "CREATE TABLE IF NOT EXISTS perms(host TEXT, perm TEXT, val INTEGER, PRIMARY KEY(host, perm))"

    override fun onCreate(d: SQLiteDatabase) {
        d.execSQL("CREATE TABLE bookmarks(url TEXT PRIMARY KEY, title TEXT, ts INTEGER)")
        d.execSQL("CREATE TABLE history(url TEXT PRIMARY KEY, title TEXT, ts INTEGER)")
        d.execSQL(createDownloads)
        d.execSQL(createPerms)
    }

    override fun onUpgrade(d: SQLiteDatabase, o: Int, n: Int) {
        if (o < 2) d.execSQL(createDownloads)
        if (o < 3) d.execSQL(createPerms)
    }

    // ---------- bookmarks / history ----------

    fun addBookmark(url: String, title: String) {
        writableDatabase.execSQL(
            "INSERT OR REPLACE INTO bookmarks VALUES(?,?,?)",
            arrayOf<Any?>(url, title, System.currentTimeMillis())
        )
    }

    fun isBookmarked(url: String): Boolean =
        readableDatabase.rawQuery("SELECT 1 FROM bookmarks WHERE url=?", arrayOf(url)).use { it.moveToFirst() }

    fun touchHistory(url: String) {
        val d = writableDatabase
        val cv = ContentValues().apply { put("ts", System.currentTimeMillis()) }
        if (d.update("history", cv, "url=?", arrayOf(url)) == 0) {
            cv.put("url", url); cv.put("title", "")
            d.insert("history", null, cv)
        }
    }

    fun setHistoryTitle(url: String, title: String) {
        val cv = ContentValues().apply { put("title", title) }
        writableDatabase.update("history", cv, "url=?", arrayOf(url))
    }

    /** table must be "bookmarks" or "history". Returns (url, title) newest first. */
    fun list(table: String): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        readableDatabase.rawQuery("SELECT url, title FROM $table ORDER BY ts DESC LIMIT 500", null).use { c ->
            while (c.moveToNext()) out.add(Pair(c.getString(0), c.getString(1) ?: ""))
        }
        return out
    }

    fun remove(table: String, url: String) { writableDatabase.delete(table, "url=?", arrayOf(url)) }
    fun clear(table: String) { writableDatabase.delete(table, null, null) }

    // ---------- site permissions ----------

    fun getPerm(host: String, perm: String): Int? =
        readableDatabase.rawQuery("SELECT val FROM perms WHERE host=? AND perm=?", arrayOf(host, perm)).use {
            if (it.moveToFirst()) it.getInt(0) else null
        }

    fun setPerm(host: String, perm: String, v: Int) {
        writableDatabase.execSQL("INSERT OR REPLACE INTO perms VALUES(?,?,?)", arrayOf<Any?>(host, perm, v))
    }

    fun removePerm(host: String, perm: String) { writableDatabase.delete("perms", "host=? AND perm=?", arrayOf(host, perm)) }
    fun clearPerms() { writableDatabase.delete("perms", null, null) }

    fun listPerms(): List<Triple<String, String, Int>> {
        val out = mutableListOf<Triple<String, String, Int>>()
        readableDatabase.rawQuery("SELECT host, perm, val FROM perms ORDER BY host", null).use { c ->
            while (c.moveToNext()) out.add(Triple(c.getString(0), c.getString(1), c.getInt(2)))
        }
        return out
    }

    // ---------- address bar suggestions ----------

    /** Bookmarks first, then history. Returns (url, title). */
    fun suggest(q: String): List<Pair<String, String>> {
        val like = "%" + q.replace("%", "").replace("_", "") + "%"
        val out = LinkedHashMap<String, String>()
        for (t in listOf("bookmarks", "history")) {
            readableDatabase.rawQuery(
                "SELECT url, title FROM $t WHERE url LIKE ? OR title LIKE ? ORDER BY ts DESC LIMIT 4", arrayOf(like, like)
            ).use { c ->
                while (c.moveToNext() && out.size < 6) out.putIfAbsent(c.getString(0), c.getString(1) ?: "")
            }
        }
        return out.map { Pair(it.key, it.value) }
    }

    // ---------- downloads ----------

    fun addDownload(url: String, name: String, mime: String, total: Long, referer: String, ua: String): Long {
        val cv = ContentValues().apply {
            put("url", url); put("name", name); put("mime", mime); put("total", total); put("done", 0L)
            put("status", "QUEUED"); put("referer", referer); put("ua", ua)
            put("etag", ""); put("lastmod", ""); put("final_uri", ""); put("error", "")
            put("created", System.currentTimeMillis())
        }
        return writableDatabase.insert("downloads", null, cv)
    }

    private fun read(c: android.database.Cursor) = Dl(
        c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "download", c.getString(3) ?: "",
        c.getLong(4), c.getLong(5), c.getString(6) ?: "QUEUED", c.getString(7) ?: "", c.getString(8) ?: "",
        c.getString(9) ?: "", c.getString(10) ?: "", c.getString(11) ?: "", c.getString(12) ?: ""
    )

    private val dlCols = "id, url, name, mime, total, done, status, referer, ua, etag, lastmod, final_uri, error"

    fun getDownload(id: Long): Dl? =
        readableDatabase.rawQuery("SELECT $dlCols FROM downloads WHERE id=?", arrayOf(id.toString())).use {
            if (it.moveToFirst()) read(it) else null
        }

    fun listDownloads(): List<Dl> {
        val out = mutableListOf<Dl>()
        readableDatabase.rawQuery("SELECT $dlCols FROM downloads ORDER BY id DESC LIMIT 200", null).use { c ->
            while (c.moveToNext()) out.add(read(c))
        }
        return out
    }

    fun updateProgress(id: Long, done: Long, total: Long) {
        val cv = ContentValues().apply { put("done", done); if (total > 0) put("total", total) }
        writableDatabase.update("downloads", cv, "id=?", arrayOf(id.toString()))
    }

    fun setStatus(id: Long, status: String, error: String = "") {
        val cv = ContentValues().apply { put("status", status); put("error", error) }
        writableDatabase.update("downloads", cv, "id=?", arrayOf(id.toString()))
    }

    fun setMeta(id: Long, etag: String, lastmod: String, total: Long) {
        val cv = ContentValues().apply { put("etag", etag); put("lastmod", lastmod); if (total > 0) put("total", total) }
        writableDatabase.update("downloads", cv, "id=?", arrayOf(id.toString()))
    }

    fun setName(id: Long, name: String) {
        val cv = ContentValues().apply { put("name", name) }
        writableDatabase.update("downloads", cv, "id=?", arrayOf(id.toString()))
    }

    fun finishDownload(id: Long, finalUri: String, size: Long) {
        val cv = ContentValues().apply {
            put("status", "DONE"); put("final_uri", finalUri); put("done", size); put("total", size); put("error", "")
        }
        writableDatabase.update("downloads", cv, "id=?", arrayOf(id.toString()))
    }

    fun removeDownload(id: Long) { writableDatabase.delete("downloads", "id=?", arrayOf(id.toString())) }
    fun clearFinishedDownloads() { writableDatabase.delete("downloads", "status='DONE'", null) }
}
