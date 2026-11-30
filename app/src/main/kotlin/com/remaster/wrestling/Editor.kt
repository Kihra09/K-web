package com.remaster.wrestling

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** Tiny immediate-mode UI (no skins/assets needed). */
class Ui(val batch: SpriteBatch, private val px: TextureRegion, val font: BitmapFont) {
    private val lay = GlyphLayout()
    var tx = 0f; var ty = 0f; var down = false; var held = false; var rep = false
    private var holdT = 0f; private var tick = 0

    fun poll(h: Int, dt: Float) {
        down = Gdx.input.justTouched(); held = Gdx.input.isTouched
        tx = Gdx.input.x.toFloat(); ty = h - Gdx.input.y.toFloat()
        if (down) holdT = 0f
        if (held) holdT += dt else holdT = 0f
        rep = held && holdT > 0.4f && (++tick % 4 == 0)
    }

    fun hit(x: Float, y: Float, w: Float, h: Float) = tx >= x && tx <= x + w && ty >= y && ty <= y + h
    private fun bits(c: Int) = Color.toFloatBits((c shr 16) and 255, (c shr 8) and 255, c and 255, 255)
    fun rect(c: Int, x: Float, y: Float, w: Float, h: Float) { batch.packedColor = bits(c); batch.draw(px, x, y, w, h) }
    private fun fc(c: Int) = font.setColor(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f, 1f)

    fun textL(s: String, x: Float, y: Float, h: Float, c: Int = 0xdddddd) {
        fc(c); lay.setText(font, s); font.draw(batch, lay, x, y + (h + lay.height) / 2)
    }
    fun textC(s: String, x: Float, y: Float, w: Float, h: Float, c: Int = 0xffffff) {
        fc(c); lay.setText(font, s); font.draw(batch, lay, x + (w - lay.width) / 2, y + (h + lay.height) / 2)
    }
    fun button(label: String, x: Float, y: Float, w: Float, h: Float, c: Int = 0x39404d,
               repeat: Boolean = false, enabled: Boolean = true): Boolean {
        val inside = enabled && hit(x, y, w, h)
        rect(if (inside && held) 0x6b7488 else c, x, y, w, h)
        textC(label, x, y, w, h)
        return inside && (down || (repeat && rep))
    }
}

/** In-game editor: wrestlers (stats, body, colors, move set, live 3D preview) and moves (frame data, damage, range, knockback). */
class Editor(private val db: Db, private val ui: Ui, private val r3: Renderer3D) {
    private var tab = 0; private var sel = 0
    private var scrollL = 0f; private var scrollF = 0f; private var drag = 0; private var t = 0f
    private var S = 1f
    private var fx = 0f; private var fw = 0f; private var ftop = 0f; private var fbot = 0f; private var rowH = 0f
    private val pal = intArrayOf(0xf1c9a0, 0xe0ac69, 0xc68642, 0x8d5524, 0x5c3a21, 0xffdbac, 0x111111, 0xffffff,
        0xd9534f, 0xf0ad4e, 0xf1c40f, 0x5cb85c, 0x1abc9c, 0x3b8bd9, 0x2c3e50, 0x5b3f8c,
        0xe83e8c, 0x7f8c8d, 0xe67e22, 0x8e44ad, 0xc0392b, 0x16a085, 0x333333, 0x6b4423)

    private fun size() = if (tab == 0) db.wrestlers.size else db.moves.size
    private fun nameOf(i: Int) = if (tab == 0) db.wrestlers[i].name else db.moves[i].id
    private fun f0(v: Float) = String.format(Locale.US, "%.0f", v)
    private fun f2(v: Float) = String.format(Locale.US, "%.2f", v)

    /** Returns true when the editor should close (after SAVE or CANCEL). */
    fun draw(w: Int, h: Int): Boolean {
        S = h / 540f; rowH = 42 * S; t += Gdx.graphics.deltaTime
        val b = ui.batch
        val topH = 52 * S; val listW = 200 * S; val prevW = 250 * S
        var done = false
        sel = sel.coerceIn(0, size() - 1)
        b.begin()
        ui.rect(0x14161b, 0f, 0f, w.toFloat(), h.toFloat())
        ui.rect(0x1d2027, 0f, h - topH, w.toFloat(), topH)
        val by = h - topH + 6 * S; val bh = topH - 12 * S
        var x = 6 * S
        if (ui.button("WRESTLERS", x, by, 150 * S, bh, if (tab == 0) 0x2f6fb3 else 0x39404d)) { tab = 0; sel = 0; scrollF = 0f; scrollL = 0f }
        x += 156 * S
        if (ui.button("MOVES", x, by, 100 * S, bh, if (tab == 1) 0x2f6fb3 else 0x39404d)) { tab = 1; sel = 0; scrollF = 0f; scrollL = 0f }
        x += 112 * S
        if (ui.button("NEW", x, by, 64 * S, bh)) add()
        x += 70 * S
        if (ui.button("DUP", x, by, 64 * S, bh)) dup()
        x += 70 * S
        if (ui.button("DEL", x, by, 64 * S, bh, 0x6b3a3a)) del()
        if (ui.button("SAVE", w - 98 * S, by, 92 * S, bh, 0x2e8b57)) { db.save(); db.rebuild(); done = true }
        if (ui.button("CANCEL", w - 200 * S, by, 96 * S, bh, 0x8b3a3a)) { db.load(); done = true }

        // list
        val top = h - topH - 6 * S; val bot = 6 * S; val vh = top - bot
        ui.rect(0x1d2027, 6 * S, bot, listW, vh)
        clip(6 * S, bot, listW - 32 * S, vh)
        for (i in 0 until size()) {
            val y = top - (i + 1) * rowH + scrollL
            if (y + rowH < bot || y > top) continue
            if (ui.button(nameOf(i), 10 * S, y + 2 * S, listW - 44 * S, rowH - 4 * S, if (i == sel) 0x2f6fb3 else 0x2a2f38,
                    enabled = ui.hit(6 * S, bot, listW - 32 * S, vh))) { sel = i; scrollF = 0f }
        }
        unclip()
        stripDraw(6 * S + listW - 30 * S, bot, 28 * S, vh, scrollL, max(0f, size() * rowH - vh))
        scrollL = stripDrag(1, 6 * S + listW - 30 * S, bot, 28 * S, vh, scrollL, max(0f, size() * rowH - vh))

        // fields
        fx = listW + 14 * S; fw = w - prevW - 14 * S - fx - 36 * S; ftop = top; fbot = bot
        ui.rect(0x1d2027, fx, fbot, fw, vh)
        clip(fx, fbot, fw, vh)
        val rows = if (tab == 0) wrestlerFields() else moveFields()
        unclip()
        val maxF = max(0f, rows * rowH - vh)
        stripDraw(fx + fw + 4 * S, bot, 28 * S, vh, scrollF, maxF)
        scrollF = stripDrag(2, fx + fw + 4 * S, bot, 28 * S, vh, scrollF, maxF)

        // right panel
        val rx = w - prevW - 6 * S; val ph = min(prevW * 1.3f, vh)
        val py = top - ph
        ui.rect(0x1d2027, rx, py, prevW, ph)
        if (tab == 0) {
            b.end()
            r3.drawPreview(db.wrestlers[sel], rx.toInt(), py.toInt(), prevW.toInt(), ph.toInt(), t, w, h)
            b.begin()
        } else {
            val m = db.moves[sel]; val tot = (m.startup + m.active + m.recovery).toFloat()
            val bw = prevW - 16 * S; var bx = rx + 8 * S; val yy = py + ph * 0.55f
            ui.rect(0xf0ad4e, bx, yy, bw * m.startup / tot, 34 * S); bx += bw * m.startup / tot
            ui.rect(0xd9534f, bx, yy, bw * m.active / tot, 34 * S); bx += bw * m.active / tot
            ui.rect(0x3b8bd9, bx, yy, bw * m.recovery / tot, 34 * S)
            ui.textL("startup ${m.startup}f", rx + 8 * S, yy - 40 * S, 30 * S, 0xf0ad4e)
            ui.textL("active ${m.active}f", rx + 8 * S, yy - 76 * S, 30 * S, 0xd9534f)
            ui.textL("recovery ${m.recovery}f", rx + 8 * S, yy - 112 * S, 30 * S, 0x3b8bd9)
            ui.textL("total ${tot.toInt()}f = ${(tot * 1000 / 60).toInt()} ms", rx + 8 * S, yy + 50 * S, 30 * S)
        }
        b.end()
        return done
    }

    // ---- fields
    private fun wrestlerFields(): Int {
        val d = db.wrestlers[sel]; var i = 0
        if (textRow("Name", d.name, i++)) ask(d.name) { s -> d.name = s }
        d.hp = (d.hp + 10 * stepper("HP", f0(d.hp), i++)).coerceIn(20f, 2000f)
        d.speed = (d.speed + 5 * stepper("Speed", f0(d.speed), i++)).coerceIn(10f, 300f)
        d.power = (d.power + 0.1f * stepper("Power", f2(d.power), i++)).coerceIn(0.1f, 5f)
        d.height = (d.height + 0.05f * stepper("Height", f2(d.height), i++)).coerceIn(0.6f, 2.5f)
        d.build = (d.build + 0.05f * stepper("Build", f2(d.build), i++)).coerceIn(0.6f, 2.5f)
        d.reversal = (d.reversal + 0.05f * stepper("Reversal", f2(d.reversal), i++)).coerceIn(0f, 0.9f)
        d.stamina = (d.stamina + 10 * stepper("Stamina", f0(d.stamina), i++)).coerceIn(40f, 400f)
        d.skin = cyc("Skin", d.skin, i++)
        d.hair = cyc("Hair", d.hair, i++)
        d.top = cyc("Top", d.top, i++)
        d.bottom = cyc("Trunks/Pants", d.bottom, i++)
        for (m in db.moves) {
            val on = d.moves.contains(m.id)
            if (toggle("Move: " + m.id, on, i++)) { if (on) { if (d.moves.size > 1) d.moves.remove(m.id) } else d.moves.add(m.id) }
        }
        return i
    }

    private fun moveFields(): Int {
        val m = db.moves[sel]; var i = 0
        if (textRow("ID", m.id, i++)) ask(m.id) { s -> rename(m, s) }
        m.startup = (m.startup + stepper("Startup (frames)", "${m.startup}", i++)).coerceIn(1, 120)
        m.active = (m.active + stepper("Active (frames)", "${m.active}", i++)).coerceIn(1, 60)
        m.recovery = (m.recovery + stepper("Recovery (frames)", "${m.recovery}", i++)).coerceIn(1, 120)
        m.damage = (m.damage + stepper("Damage", f0(m.damage), i++)).coerceIn(0f, 300f)
        m.range = (m.range + 2 * stepper("Range", f0(m.range), i++)).coerceIn(8f, 150f)
        m.knock = (m.knock + 10 * stepper("Knockback", f0(m.knock), i++)).coerceIn(0f, 900f)
        m.type = (m.type + stepper("Type", MOVE_TYPES[m.type], i++)).coerceIn(0, 3)
        if (toggle("Finisher", m.finisher, i++)) m.finisher = !m.finisher
        m.cost = (m.cost + stepper("Stamina cost", f0(m.cost), i++)).coerceIn(0f, 100f)
        return i
    }

    private fun rowY(i: Int) = ftop - (i + 1) * rowH + scrollF
    private fun vis(y: Float) = y + rowH > fbot && y < ftop
    private fun inView() = ui.hit(fx, fbot, fw, ftop - fbot)
    private fun rowBg(i: Int, y: Float, lbl: String) {
        ui.rect(if (i % 2 == 0) 0x232831 else 0x1d2027, fx, y, fw, rowH)
        ui.textL(lbl, fx + 8 * S, y, rowH)
    }

    private fun stepper(lbl: String, value: String, i: Int): Int {
        val y = rowY(i); if (!vis(y)) return 0
        rowBg(i, y, lbl)
        val bw = 46 * S; val bh = rowH - 6 * S; val yy = y + 3 * S; val en = inView()
        val plusX = fx + fw - bw - 6 * S; val valX = plusX - 100 * S; val minX = valX - bw - 2 * S
        var r = 0
        if (ui.button("-", minX, yy, bw, bh, repeat = true, enabled = en)) r = -1
        ui.textC(value, valX, y, 100 * S, rowH)
        if (ui.button("+", plusX, yy, bw, bh, repeat = true, enabled = en)) r = 1
        return r
    }

    private fun cyc(lbl: String, c: Int, i: Int): Int {
        val y = rowY(i); if (!vis(y)) return c
        rowBg(i, y, lbl)
        val bw = 46 * S; val bh = rowH - 6 * S; val yy = y + 3 * S; val en = inView()
        val plusX = fx + fw - bw - 6 * S; val valX = plusX - 100 * S; val minX = valX - bw - 2 * S
        var r = 0
        if (ui.button("<", minX, yy, bw, bh, enabled = en)) r = -1
        ui.rect(c, valX + 12 * S, y + 6 * S, 76 * S, rowH - 12 * S)
        if (ui.button(">", plusX, yy, bw, bh, enabled = en)) r = 1
        if (r == 0) return c
        val k = max(0, pal.indexOf(c))
        return pal[(k + r + pal.size) % pal.size]
    }

    private fun toggle(lbl: String, on: Boolean, i: Int): Boolean {
        val y = rowY(i); if (!vis(y)) return false
        rowBg(i, y, lbl)
        return ui.button(if (on) "ON" else "OFF", fx + fw - 96 * S, y + 3 * S, 90 * S, rowH - 6 * S, if (on) 0x2e8b57 else 0x5a5f69, enabled = inView())
    }

    private fun textRow(lbl: String, value: String, i: Int): Boolean {
        val y = rowY(i); if (!vis(y)) return false
        rowBg(i, y, lbl)
        ui.textL(value, fx + 200 * S, y, rowH, 0xffffff)
        return ui.button("EDIT", fx + fw - 96 * S, y + 3 * S, 90 * S, rowH - 6 * S, enabled = inView())
    }

    // ---- scroll strips (drag the strip)
    private fun stripDraw(x: Float, y: Float, w: Float, h: Float, cur: Float, mx: Float) {
        ui.rect(0x2a2f38, x, y, w, h)
        if (mx > 0f) { val th = max(40 * S, h * h / (h + mx)); ui.rect(0x6b7488, x, y + h - th - (h - th) * (cur / mx), w, th) }
    }
    private fun stripDrag(id: Int, x: Float, y: Float, w: Float, h: Float, cur: Float, mx: Float): Float {
        if (ui.down && ui.hit(x - 10 * S, y, w + 20 * S, h)) drag = id
        if (!ui.held) drag = 0
        var s = cur
        if (drag == id && ui.held) s += Gdx.input.deltaY * (mx / max(1f, h)) * 2.2f
        return s.coerceIn(0f, mx)
    }

    private fun clip(x: Float, y: Float, w: Float, h: Float) {
        ui.batch.flush(); Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST); Gdx.gl.glScissor(x.toInt(), y.toInt(), w.toInt(), h.toInt())
    }
    private fun unclip() { ui.batch.flush(); Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST) }

    // ---- list ops
    private fun add() {
        if (tab == 0) { db.wrestlers.add(WDef("Wrestler ${db.wrestlers.size + 1}", 100f, 70f, 1f, 0xf1c9a0, 0x222222, 0x3b8bd9, 0x333333, 1f, 1f, mutableListOf(db.moves[0].id))); sel = db.wrestlers.size - 1 }
        else { db.moves.add(MoveDef(uniq("move"), 8, 3, 14, 6f, 30f, 100f)); sel = db.moves.size - 1 }
        scrollF = 0f
    }
    private fun dup() {
        if (tab == 0) { val c = db.wrestlers[sel].copy(); c.name += " 2"; db.wrestlers.add(c); sel = db.wrestlers.size - 1 }
        else { val c = db.moves[sel].copy(); c.id = uniq(c.id); db.moves.add(c); sel = db.moves.size - 1 }
        scrollF = 0f
    }
    private fun del() {
        if (size() <= 1) return
        if (tab == 0) db.wrestlers.removeAt(sel)
        else { val id = db.moves.removeAt(sel).id; for (w in db.wrestlers) { w.moves.remove(id); if (w.moves.isEmpty()) w.moves.add(db.moves[0].id) } }
        sel = min(sel, size() - 1); scrollF = 0f
    }
    private fun uniq(base: String): String { var s = base; var k = 2; while (db.moves.any { it.id == s }) { s = base + k; k++ }; return s }
    private fun rename(m: MoveDef, s: String) {
        if (db.moves.any { it !== m && it.id == s }) return
        for (w in db.wrestlers) for (k in w.moves.indices) if (w.moves[k] == m.id) w.moves[k] = s
        m.id = s
    }
    private fun ask(cur: String, cb: (String) -> Unit) {
        Gdx.input.getTextInput(object : Input.TextInputListener {
            override fun input(text: String) { Gdx.app.postRunnable { if (text.isNotBlank()) cb(text.trim()) } }
            override fun canceled() {}
        }, "Edit", cur, "")
    }
}
