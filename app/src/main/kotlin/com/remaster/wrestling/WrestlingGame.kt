package com.remaster.wrestling

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class WrestlingGame : ApplicationListener {
    private val M_MENU = 0; private val M_SETUP = 1; private val M_PLAY = 2; private val M_SANDBOX = 3; private val M_CAREER = 4; private val M_EDIT = 5

    private lateinit var batch: SpriteBatch
    private lateinit var tex: Texture
    private lateinit var font: BitmapFont
    private lateinit var hud: OrthographicCamera
    private lateinit var world: World
    private lateinit var r3: Renderer3D
    private lateinit var ui: Ui
    private lateinit var editor: Editor
    private lateinit var menus: Menus
    private val db = Db()
    private val career = Career()
    private var mode = M_MENU
    private var count = 500
    private var acc = 0f
    private var stepMs = 0f
    private var zoom = 1f; private var panX = 0f; private var panZ = 0f; private var pinch = 0f
    private var dragOk = false
    private var lookIdx = 1
    private val looks = intArrayOf(240, 360, 480, 0)
    private val bb = FloatArray(4)
    // match
    private var fromCareer = false
    private var lastType = 0; private var lastYou = 0; private var lastOpp = -1; private var lastN = 100
    private var resultT = 0; private var resultDone = false
    // touch controls
    private var joyActive = false; private var joyOx = 0f; private var joyOy = 0f; private var knobX = 0f; private var knobY = 0f
    private var pA = false; private var pB = false; private var pC = false; private var runHeld = false

    override fun create() {
        batch = SpriteBatch(1000)
        val pm = Pixmap(2, 2, Pixmap.Format.RGBA8888).apply { setColor(1f, 1f, 1f, 1f); fill() }
        tex = Texture(pm); pm.dispose()
        font = BitmapFont(); hud = OrthographicCamera()
        db.load(); career.load()
        world = World(db); world.sandbox(count)
        r3 = Renderer3D()
        ui = Ui(batch, TextureRegion(tex), font)
        editor = Editor(db, ui, r3)
        menus = Menus(db, ui, career)
    }

    override fun resize(w: Int, h: Int) {
        hud.setToOrtho(false, w.toFloat(), h.toFloat()); hud.update()
        font.data.setScale(h / 540f)
    }

    private fun rosterRand(exclude: Int): Int {
        if (db.wrestlers.size < 2) return 0
        var k = MathUtilsRand(db.wrestlers.size); var guard = 0
        while (k == exclude && guard++ < 20) k = MathUtilsRand(db.wrestlers.size)
        return k
    }
    private fun MathUtilsRand(n: Int) = (Math.random() * n).toInt().coerceIn(0, n - 1)

    private fun launch(typeIdx: Int, you: Int, opp: Int, royalN: Int) {
        val t = MATCH_TYPES[typeIdx]
        lastType = typeIdx; lastYou = you; lastOpp = opp; lastN = royalN
        val defs = ArrayList<Int>(); val teams = ArrayList<Int>()
        defs.add(you); teams.add(0)
        if (t.royal) { for (k in 1 until royalN) { defs.add(rosterRand(you)); teams.add(k) } }
        else for (ti in t.sizes.indices) for (k in 0 until t.sizes[ti]) {
            if (ti == 0 && k == 0) continue
            defs.add(if (ti == 1 && k == 0 && opp >= 0) opp else rosterRand(you)); teams.add(ti)
        }
        world.startMatch(defs.toIntArray(), teams.toIntArray(), 0, t.royal, t.teamFall, t.pins, t.subs)
        zoom = 1f; panX = 0f; panZ = 0f; resultT = 0; resultDone = false
        mode = M_PLAY
    }

    override fun render() {
        val w = Gdx.graphics.width; val h = Gdx.graphics.height; val S = h / 540f
        ui.poll(h, Gdx.graphics.deltaTime)
        batch.projectionMatrix = hud.combined
        if (mode != M_PLAY && mode != M_SANDBOX) { Gdx.gl.glClearColor(0.08f, 0.09f, 0.11f, 1f); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT) }
        when (mode) {
            M_MENU -> when (menus.drawMenu(w, h)) {
                1 -> mode = M_SETUP
                2 -> mode = M_CAREER
                3 -> { world.sandbox(count); zoom = 1f; panX = 0f; panZ = 0f; mode = M_SANDBOX }
                4 -> mode = M_EDIT
            }
            M_SETUP -> when (menus.drawSetup(w, h)) {
                1 -> { fromCareer = false; launch(menus.typeIdx, menus.you, menus.opp, menus.royalN) }
                2 -> mode = M_MENU
            }
            M_CAREER -> when (menus.drawCareer(w, h)) {
                1 -> {
                    fromCareer = true
                    val you = db.wrestlers.indexOfFirst { it.name == career.you }.let { if (it < 0) 0 else it }
                    val opp = db.wrestlers.indexOfFirst { it.name == career.opponent() }
                    launch(0, you, opp, 0)
                }
                2 -> mode = M_MENU
            }
            M_EDIT -> if (editor.draw(w, h)) mode = M_MENU
            else -> play(w, h, S)
        }
    }

    private fun hit(px: Float, py: Float, x: Float, y: Float, s: Float) = px >= x && px <= x + s && py >= y && py <= y + s

    private fun controls(w: Int, h: Int, S: Float) {
        val bs = 100 * S
        val ax = w - 130 * S; val ay = 50 * S
        val bx = w - 240 * S; val by = 50 * S
        val cx = w - 185 * S; val cy = 160 * S
        val rx = w - 350 * S; val ry = 50 * S
        var a = false; var b = false; var c = false; var run = false; var joyP = -1
        for (p in 0..4) {
            if (!Gdx.input.isTouched(p)) continue
            val px = Gdx.input.getX(p).toFloat(); val py = h - Gdx.input.getY(p).toFloat()
            if (hit(px, py, ax, ay, bs)) a = true
            else if (hit(px, py, bx, by, bs)) b = true
            else if (hit(px, py, cx, cy, bs)) c = true
            else if (hit(px, py, rx, ry, bs)) run = true
            else if (px < w * 0.45f && py < h - 70 * S && joyP < 0) {
                joyP = p
                if (!joyActive) { joyActive = true; joyOx = px; joyOy = py }
                knobX = px; knobY = py
            }
        }
        if (joyP < 0) joyActive = false
        var sx = 0f; var sy = 0f
        if (joyActive) {
            sx = (knobX - joyOx) / (70 * S); sy = (knobY - joyOy) / (70 * S)
            val m = sqrt(sx * sx + sy * sy); if (m > 1f) { sx /= m; sy /= m }
            val m2 = hypot(knobX - joyOx, knobY - joyOy); if (m2 > 70 * S) { knobX = joyOx + (knobX - joyOx) * 70 * S / m2; knobY = joyOy + (knobY - joyOy) * 70 * S / m2 }
        }
        world.stick(sx, -sy, run)
        world.press(a && !pA, b && !pB, c && !pC)
        pA = a; pB = b; pC = c; runHeld = run
    }

    private fun autoCam(w: Int, h: Int) {
        world.bounds(bb)
        val aspect = w.toFloat() / h
        val w0 = max(world.ringW + 80f, (world.ringH * r3.sinP + 70f) * aspect)
        val need = max(bb[1] - bb[0] + 90f, ((bb[3] - bb[2]) * r3.sinP + 90f) * aspect)
        val tz = (w0 / need).coerceIn(1f, 6f)
        zoom += (tz - zoom) * 0.06f
        panX += ((bb[0] + bb[1]) / 2 - world.ringW / 2 - panX) * 0.06f
        panZ += ((bb[2] + bb[3]) / 2 - world.ringH / 2 - panZ) * 0.06f
    }

    private fun play(w: Int, h: Int, S: Float) {
        val sandbox = mode == M_SANDBOX
        if (sandbox) {
            if (ui.down) dragOk = ui.ty < h - 64 * S
            if (Gdx.input.isTouched(1)) {
                val d = hypot((Gdx.input.getX(0) - Gdx.input.getX(1)).toFloat(), (Gdx.input.getY(0) - Gdx.input.getY(1)).toFloat())
                if (pinch > 0f) zoom = (zoom * d / pinch).coerceIn(0.4f, 12f)
                pinch = d
            } else {
                pinch = 0f
                if (Gdx.input.isTouched(0) && dragOk) {
                    val upp = r3.cam.viewportWidth / w
                    panX -= Gdx.input.deltaX * upp; panZ -= Gdx.input.deltaY * upp / r3.sinP
                }
            }
            panX = panX.coerceIn(-world.ringW / 2, world.ringW / 2); panZ = panZ.coerceIn(-world.ringH / 2, world.ringH / 2)
        } else {
            if (!world.over) controls(w, h, S) else world.stick(0f, 0f, false)
            autoCam(w, h)
        }

        acc += min(Gdx.graphics.deltaTime, 0.1f)
        val t0 = System.nanoTime()
        while (acc >= 1f / 60f) { world.step(); acc -= 1f / 60f }
        stepMs = stepMs * 0.9f + (System.nanoTime() - t0) / 1e6f * 0.1f

        r3.lowRes = looks[lookIdx] > 0; if (r3.lowRes) r3.lowH = looks[lookIdx]
        r3.frame(world, w.toFloat() / h, zoom, panX, panZ)
        r3.render(world, db, w, h, batch)

        batch.projectionMatrix = hud.combined
        batch.begin()
        var x = 6 * S; val by = h - 52 * S; val bh = 46 * S
        if (ui.button("MENU", x, by, 90 * S, bh)) { batch.end(); mode = if (fromCareer) M_CAREER else M_MENU; return }
        x += 96 * S
        if (sandbox) {
            if (ui.button("-100", x, by, 80 * S, bh)) { count = max(2, count - 100); world.setCount(count) }
            x += 86 * S
            if (ui.button("+100", x, by, 80 * S, bh)) { count += 100; world.setCount(count) }
            x += 86 * S
        }
        if (ui.button(if (looks[lookIdx] == 0) "LOOK: HD" else "LOOK: ${looks[lookIdx]}p", x, by, 190 * S, bh)) lookIdx = (lookIdx + 1) % looks.size
        if (sandbox) {
            ui.textL("FPS ${Gdx.graphics.framesPerSecond}  N ${world.n}  KO ${world.kos}  sim ${"%.2f".format(stepMs)}ms", 8 * S, by - 40 * S, 30 * S, 0xffffff)
        } else {
            hudMatch(w, h, S, by)
        }
        batch.end()
    }

    private fun bar(x: Float, y: Float, wd: Float, hh: Float, frac: Float, col: Int) {
        ui.rect(0x000000, x, y, wd, hh); ui.rect(col, x + 2, y + 2, max(0f, (wd - 4) * frac.coerceIn(0f, 1f)), hh - 4)
    }

    private fun hudMatch(w: Int, h: Int, S: Float, by: Float) {
        val p = world.playerIdx
        if (p >= 0) {
            val d = db.wrestlers[world.def[p]]
            ui.textL("${d.name}   FPS ${Gdx.graphics.framesPerSecond}", 8 * S, by - 36 * S, 28 * S, 0xffffff)
            bar(8 * S, by - 62 * S, 220 * S, 18 * S, world.hp[p] / d.hp, 0xd9534f)
            bar(8 * S, by - 84 * S, 220 * S, 14 * S, world.stam[p] / d.stamina, 0x5cb85c)
            bar(8 * S, by - 104 * S, 220 * S, 14 * S, world.mom[p] / 100f, if (world.mom[p] >= 100f) 0xf1c40f else 0x8e6b1f)
        }
        if (world.royal) ui.textL("Left: ${world.aliveCnt}", w - 200 * S, by, 40 * S, 0xffffff)
        if (world.msgT > 0 && !world.over) ui.textC(world.msg, 0f, h * 0.55f, w.toFloat(), 60 * S, 0xf0ad4e)
        if (!world.over) {
            val bs = 100 * S
            btn("HIT", w - 130 * S, 50 * S, bs, pA, 0xd9534f)
            btn("GRAB", w - 240 * S, 50 * S, bs, pB, 0x3b8bd9)
            btn(if (world.mom[max(p, 0)] >= 100f) "FINISH" else "TAUNT", w - 185 * S, 160 * S, bs, pC, 0xf1c40f)
            btn("RUN", w - 350 * S, 50 * S, bs, runHeld, 0x5cb85c)
            if (joyActive) { ui.rect(0x39404d, joyOx - 70 * S, joyOy - 6 * S, 140 * S, 12 * S); ui.rect(0x39404d, joyOx - 6 * S, joyOy - 70 * S, 12 * S, 140 * S); ui.rect(0xcccccc, knobX - 22 * S, knobY - 22 * S, 44 * S, 44 * S) }
            else ui.textL("Touch left side to move", 20 * S, 70 * S, 30 * S, 0x777777)
            return
        }
        resultT++
        if (resultT < 70) return
        val won = world.winTeam >= 0 && world.winTeam == world.team[max(p, 0)]
        if (!resultDone) { resultDone = true; if (fromCareer) { career.result(won) } }
        ui.rect(0x000000, w * 0.2f, h * 0.2f, w * 0.6f, h * 0.55f)
        ui.textC(if (won) "YOU WIN!" else if (world.winTeam < 0) "DRAW" else "YOU LOSE", w * 0.2f, h * 0.55f, w * 0.6f, 80 * S, if (won) 0x5cb85c else 0xd9534f)
        val bw = 220 * S
        if (ui.button("CONTINUE", w / 2f - bw - 10 * S, h * 0.28f, bw, 56 * S, 0x2e8b57)) { mode = if (fromCareer) M_CAREER else M_MENU }
        if (!fromCareer && ui.button("REMATCH", w / 2f + 10 * S, h * 0.28f, bw, 56 * S, 0x2f6fb3)) launch(lastType, lastYou, lastOpp, lastN)
    }

    private fun btn(label: String, x: Float, y: Float, s: Float, pressed: Boolean, col: Int) {
        ui.rect(if (pressed) 0xffffff else col, x, y, s, s)
        ui.textC(label, x, y, s, s, if (pressed) 0x000000 else 0xffffff)
    }

    override fun pause() {}
    override fun resume() {}
    override fun dispose() { r3.dispose(); batch.dispose(); tex.dispose(); font.dispose() }
}
