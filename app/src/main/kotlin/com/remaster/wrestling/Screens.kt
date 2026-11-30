package com.remaster.wrestling

import com.badlogic.gdx.Gdx
import kotlin.math.max
import kotlin.math.min

class MatchType(val name: String, val sizes: IntArray, val royal: Boolean, val pins: Boolean, val subs: Boolean,
                val teamFall: Boolean, val desc: String)

val MATCH_TYPES = listOf(
    MatchType("Singles", intArrayOf(1, 1), false, true, true, true, "1v1. Pinfall, submission or 10-count KO."),
    MatchType("Tag Team", intArrayOf(2, 2), false, true, true, true, "2v2. Any fall eliminates that team."),
    MatchType("Triple Threat", intArrayOf(1, 1, 1), false, true, true, false, "3-way. Pinned or tapped = eliminated."),
    MatchType("Fatal 4-Way", intArrayOf(1, 1, 1, 1), false, true, true, false, "4-way elimination."),
    MatchType("Handicap 2v1", intArrayOf(1, 2), false, true, true, true, "You against two."),
    MatchType("6-Man Tag", intArrayOf(3, 3), false, true, true, true, "3v3. Any fall eliminates that team."),
    MatchType("Last Man Standing", intArrayOf(1, 1), false, false, false, true, "No pins. Stay down for 10 seconds and you lose."),
    MatchType("Battle Royal", intArrayOf(), true, false, false, false, "Knock everyone over the ropes. Last one in wins.")
)

/** Simple ladder career: climb to the top, win the title, defend it. Saved as plain text. */
class Career {
    var you = ""; val ladder = ArrayList<String>()   // index 0 = champion
    var wins = 0; var losses = 0; var defenses = 0
    private val file = "WrestlingRemaster/career.txt"

    fun active() = you.isNotEmpty() && ladder.contains(you)
    fun pos() = ladder.indexOf(you)

    fun start(db: Db, youName: String) {
        you = youName; ladder.clear()
        ladder.addAll(db.wrestlers.map { it.name }.filter { it != youName }.shuffled())
        ladder.add(youName); wins = 0; losses = 0; defenses = 0; save()
    }

    fun opponent(): String {
        val p = pos()
        if (ladder.size < 2) return ""
        return if (p > 0) ladder[p - 1] else ladder[1 + (Math.random() * (ladder.size - 1)).toInt()]
    }

    fun result(win: Boolean) {
        val p = pos()
        if (win) { wins++; if (p > 0) { ladder[p] = ladder[p - 1]; ladder[p - 1] = you } else defenses++ } else losses++
        save()
    }

    fun save() {
        try {
            val sb = StringBuilder(); sb.append(you).append('\n').append("$wins $losses $defenses").append('\n')
            for (n in ladder) sb.append(n).append('\n')
            Gdx.files.external(file).writeString(sb.toString(), false)
        } catch (e: Exception) { Gdx.app.error("Career", "save failed: $e") }
    }

    fun load() {
        try {
            val f = Gdx.files.external(file); if (!f.exists()) return
            val lines = f.readString().split("\n").filter { it.isNotBlank() }
            if (lines.size < 3) return
            you = lines[0]; val p = lines[1].split(" ")
            wins = p[0].toInt(); losses = p[1].toInt(); defenses = p[2].toInt()
            ladder.clear(); ladder.addAll(lines.drop(2))
        } catch (e: Exception) { you = ""; ladder.clear() }
    }
}

/** Menu, match setup and career screens. */
class Menus(private val db: Db, private val ui: Ui, val career: Career) {
    var typeIdx = 0; var you = 0; var opp = -1; var royalN = 100
    private fun wrap(i: Int, n: Int) = ((i % n) + n) % n
    private fun bg(w: Int, h: Int) = ui.rect(0x14161b, 0f, 0f, w.toFloat(), h.toFloat())

    private fun row(lbl: String, value: String, y: Float, w: Int, S: Float): Int {
        val cx = w / 2f
        ui.textL(lbl, cx - 330 * S, y, 50 * S, 0xaaaaaa)
        var r = 0
        if (ui.button("<", cx - 40 * S, y, 50 * S, 50 * S, repeat = true)) r = -1
        ui.textC(value, cx + 14 * S, y, 230 * S, 50 * S)
        if (ui.button(">", cx + 250 * S, y, 50 * S, 50 * S, repeat = true)) r = 1
        return r
    }

    /** 1 exhibition, 2 career, 3 mayhem, 4 editor */
    fun drawMenu(w: Int, h: Int): Int {
        val S = h / 540f; var r = 0
        ui.batch.begin(); bg(w, h)
        ui.textC("WRESTLING REMASTER", 0f, h - 130 * S, w.toFloat(), 60 * S, 0xf0ad4e)
        val bw = 340 * S; val x = (w - bw) / 2; var y = h - 220 * S
        if (ui.button("EXHIBITION", x, y, bw, 56 * S)) r = 1
        y -= 68 * S; if (ui.button("CAREER", x, y, bw, 56 * S)) r = 2
        y -= 68 * S; if (ui.button("MAYHEM (500+)", x, y, bw, 56 * S)) r = 3
        y -= 68 * S; if (ui.button("EDITOR", x, y, bw, 56 * S)) r = 4
        ui.batch.end(); return r
    }

    /** 1 start, 2 back */
    fun drawSetup(w: Int, h: Int): Int {
        val S = h / 540f; var r = 0
        you = you.coerceIn(0, db.wrestlers.size - 1); opp = min(opp, db.wrestlers.size - 1)
        val t = MATCH_TYPES[typeIdx]
        ui.batch.begin(); bg(w, h)
        ui.textC("EXHIBITION", 0f, h - 90 * S, w.toFloat(), 50 * S, 0xf0ad4e)
        var y = h - 170 * S
        typeIdx = wrap(typeIdx + row("Match", t.name, y, w, S), MATCH_TYPES.size); y -= 62 * S
        you = wrap(you + row("You", db.wrestlers[you].name, y, w, S), db.wrestlers.size); y -= 62 * S
        if (!t.royal && t.sizes.size > 1) {
            val o = row("Opponent", if (opp < 0) "Random" else db.wrestlers[opp].name, y, w, S)
            if (o != 0) opp = wrap(opp + 1 + o, db.wrestlers.size + 1) - 1
        } else if (t.royal) royalN = (royalN + 10 * row("Wrestlers", "$royalN", y, w, S)).coerceIn(4, 5000)
        y -= 62 * S
        ui.textC(t.desc, 0f, y, w.toFloat(), 40 * S, 0x9aa3b2)
        val bw = 220 * S
        if (ui.button("START", w / 2f - bw - 10 * S, 40 * S, bw, 56 * S, 0x2e8b57)) r = 1
        if (ui.button("BACK", w / 2f + 10 * S, 40 * S, bw, 56 * S, 0x8b3a3a)) r = 2
        ui.batch.end(); return r
    }

    /** 1 fight, 2 back */
    fun drawCareer(w: Int, h: Int): Int {
        val S = h / 540f; var r = 0
        you = you.coerceIn(0, db.wrestlers.size - 1)
        ui.batch.begin(); bg(w, h)
        ui.textC("CAREER", 0f, h - 90 * S, w.toFloat(), 50 * S, 0xf0ad4e)
        if (!career.active()) {
            val y = h - 200 * S
            you = wrap(you + row("Your wrestler", db.wrestlers[you].name, y, w, S), db.wrestlers.size)
            ui.textC("Climb the ladder, win the title, defend it.", 0f, y - 70 * S, w.toFloat(), 40 * S, 0x9aa3b2)
            val bw = 260 * S
            if (ui.button("START CAREER", w / 2f - bw - 10 * S, 40 * S, bw, 56 * S, 0x2e8b57)) career.start(db, db.wrestlers[you].name)
            if (ui.button("BACK", w / 2f + 10 * S, 40 * S, 160 * S, 56 * S, 0x8b3a3a)) r = 2
        } else {
            val p = career.pos(); val rh = 34 * S; val vis = 11
            val start = (p - 5).coerceIn(0, max(0, career.ladder.size - vis))
            for (k in 0 until min(vis, career.ladder.size - start)) {
                val idx = start + k; val nm = career.ladder[idx]
                val label = (if (idx == 0) "CHAMP  " else "#$idx  ") + nm
                ui.textL(label, 40 * S, h - 140 * S - k * rh, rh, if (nm == career.you) 0x5cb85c else if (idx == 0) 0xf0ad4e else 0xdddddd)
            }
            val rx = w / 2f + 40 * S
            ui.textL("You: ${career.you}", rx, h - 150 * S, 40 * S, 0xffffff)
            ui.textL("Record: ${career.wins}-${career.losses}   Defenses: ${career.defenses}", rx, h - 195 * S, 40 * S, 0xdddddd)
            val opp = career.opponent()
            if (opp.isNotEmpty()) {
                val lbl = if (p == 0) "DEFEND TITLE vs $opp" else "FIGHT $opp (#$p)"
                if (ui.button(lbl, rx, h - 290 * S, 380 * S, 56 * S, 0x2e8b57)) r = 1
            }
            if (ui.button("NEW CAREER", rx, h - 360 * S, 200 * S, 50 * S, 0x39404d)) { career.you = ""; career.ladder.clear() }
            if (ui.button("BACK", rx, 40 * S, 160 * S, 50 * S, 0x8b3a3a)) r = 2
        }
        ui.batch.end(); return r
    }
}
