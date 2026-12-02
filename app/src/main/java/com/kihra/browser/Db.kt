package com.kihra.browser

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class Db(ctx: Context) : SQLiteOpenHelper(ctx, "kihra.db", null, 1) {
    override fun onCreate(d: SQLiteDatabase) {
        d.execSQL("CREATE TABLE bookmarks(url TEXT PRIMARY KEY, title TEXT, ts INTEGER)")
        d.execSQL("CREATE TABLE history(url TEXT PRIMARY KEY, title TEXT, ts INTEGER)")
    }

    override fun onUpgrade(d: SQLiteDatabase, o: Int, n: Int) {}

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
}
