package com.remaster.wrestling

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonValue
import java.util.Locale

val MOVE_TYPES = arrayOf("STRIKE", "GRAPPLE", "SUB", "RUN")

class MoveDef(var id: String, var startup: Int, var active: Int, var recovery: Int,
              var damage: Float, var range: Float, var knock: Float,
              var type: Int = 0, var finisher: Boolean = false, var cost: Float = damage * 0.6f) {
    fun copy() = MoveDef(id, startup, active, recovery, damage, range, knock, type, finisher, cost)
}

class WDef(var name: String, var hp: Float, var speed: Float, var power: Float,
           var skin: Int, var hair: Int, var top: Int, var bottom: Int,
           var height: Float, var build: Float, val moves: MutableList<String>,
           var reversal: Float = 0.25f, var stamina: Float = 100f) {
    fun copy() = WDef(name, hp, speed, power, skin, hair, top, bottom, height, build, moves.toMutableList(), reversal, stamina)
}

/** Editable content. Stored at <externalFiles>/WrestlingRemaster/data (defaults copied from assets on first run, new defaults merged once per DATA_VER). */
class Db {
    val moves = ArrayList<MoveDef>()
    val wrestlers = ArrayList<WDef>()
    var resolved: Array<IntArray> = emptyArray()
    private val dir = "WrestlingRemaster/data/"
    private val DATA_VER = 2

    fun load() {
        try { parse(true); mergeDefaults() } catch (e: Exception) { Gdx.app.error("Db", "external data failed ($e); using defaults"); parse(false) }
        rebuild()
    }

    private fun mergeDefaults() {
        val vf = Gdx.files.external(dir + "ver.txt")
        val cur = if (vf.exists()) (vf.readString().trim().toIntOrNull() ?: 0) else 0
        if (cur >= DATA_VER) return
        val dm = ArrayList<MoveDef>(); val dw = ArrayList<WDef>()
        readLists(false, dm, dw)
        for (m in dm) {
            val ex = moves.firstOrNull { it.id == m.id }
            if (ex == null) moves.add(m) else { ex.type = m.type; ex.finisher = m.finisher; ex.cost = m.cost }
        }
        for (w in dw) if (wrestlers.none { it.name == w.name }) wrestlers.add(w)
        vf.writeString(DATA_VER.toString(), false)
        save()
    }

    fun rebuild() {
        resolved = Array(wrestlers.size) { k ->
            val l = wrestlers[k].moves.map { id -> moves.indexOfFirst { it.id == id } }.filter { it >= 0 }
            (if (l.isEmpty()) listOf(0) else l).toIntArray()
        }
    }

    private fun parse(external: Boolean) {
        val mv = ArrayList<MoveDef>(); val ws = ArrayList<WDef>()
        readLists(external, mv, ws)
        require(mv.isNotEmpty() && ws.isNotEmpty())
        moves.clear(); moves.addAll(mv); wrestlers.clear(); wrestlers.addAll(ws)
    }

    private fun readLists(external: Boolean, mv: ArrayList<MoveDef>, ws: ArrayList<WDef>) {
        for (v in read("moves.json", external)) {
            val dmg = v.getFloat("damage")
            mv.add(MoveDef(v.getString("id"), v.getInt("startup"), v.getInt("active"), v.getInt("recovery"),
                dmg, v.getFloat("range"), v.getFloat("knock"),
                v.getInt("type", 0), v.getBoolean("finisher", false), v.getFloat("cost", dmg * 0.6f)))
        }
        for (v in read("wrestlers.json", external))
            ws.add(WDef(v.getString("name"), v.getFloat("hp"), v.getFloat("speed"), v.getFloat("power"),
                hex(v, "skin", "f1c9a0"), hex(v, "hair", "222222"), hex(v, "top", v.getString("color", "3b8bd9")),
                hex(v, "bottom", "333333"), v.getFloat("height", 1f), v.getFloat("build", 1f),
                v.get("moves").asStringArray().toMutableList(), v.getFloat("reversal", 0.25f), v.getFloat("stamina", 100f)))
    }

    private fun hex(v: JsonValue, k: String, d: String) = Integer.parseInt(v.getString(k, d), 16)

    private fun read(name: String, external: Boolean): JsonValue {
        val asset = Gdx.files.internal("data/$name")
        if (!external) return JsonReader().parse(asset)
        val f = Gdx.files.external(dir + name)
        if (!f.exists()) f.writeString(asset.readString(), false)
        return JsonReader().parse(f)
    }

    fun save() {
        val m = moves.joinToString(",\n", "[\n", "\n]") {
            String.format(Locale.US, "{\"id\":\"%s\",\"type\":%d,\"finisher\":%b,\"startup\":%d,\"active\":%d,\"recovery\":%d,\"damage\":%.2f,\"range\":%.2f,\"knock\":%.2f,\"cost\":%.1f}",
                esc(it.id), it.type, it.finisher, it.startup, it.active, it.recovery, it.damage, it.range, it.knock, it.cost)
        }
        val w = wrestlers.joinToString(",\n", "[\n", "\n]") {
            String.format(Locale.US, "{\"name\":\"%s\",\"hp\":%.1f,\"speed\":%.1f,\"power\":%.2f,\"skin\":\"%06x\",\"hair\":\"%06x\",\"top\":\"%06x\",\"bottom\":\"%06x\",\"height\":%.2f,\"build\":%.2f,\"reversal\":%.2f,\"stamina\":%.0f,\"moves\":[%s]}",
                esc(it.name), it.hp, it.speed, it.power, it.skin, it.hair, it.top, it.bottom, it.height, it.build, it.reversal, it.stamina,
                it.moves.joinToString(",") { id -> "\"" + esc(id) + "\"" })
        }
        try {
            Gdx.files.external(dir + "moves.json").writeString(m, false)
            Gdx.files.external(dir + "wrestlers.json").writeString(w, false)
        } catch (e: Exception) { Gdx.app.error("Db", "save failed: $e") }
    }

    private fun esc(s: String) = s.replace("\\", "").replace("\"", "'")
}
