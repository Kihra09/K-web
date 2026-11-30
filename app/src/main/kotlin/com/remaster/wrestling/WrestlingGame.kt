package com.remaster.wrestling

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import kotlin.math.hypot
import kotlin.math.max

class WrestlingGame : ApplicationListener {
    private lateinit var batch: SpriteBatch
    private lateinit var tex: Texture
    private lateinit var font: BitmapFont
    private lateinit var hud: OrthographicCamera
    private lateinit var world: World
    private lateinit var r3: Renderer3D
    private lateinit var ui: Ui
    private lateinit var editor: Editor
    private val db = Db()
    private var count = 500
    private var acc = 0f
    private var stepMs = 0f
    private var zoom = 1f; private var panX = 0f; private var panZ = 0f; private var pinch = 0f
    private var dragOk = false
    private var editing = false
    private var lookIdx = 1
    private val looks = intArrayOf(240, 360, 480, 0)

    override fun create() {
        batch = SpriteBatch(1000)
        val pm = Pixmap(2, 2, Pixmap.Format.RGBA8888).apply { setColor(1f, 1f, 1f, 1f); fill() }
        tex = Texture(pm); pm.dispose()
        font = BitmapFont(); hud = OrthographicCamera()
        db.load()
        world = World(db); world.setCount(count)
        r3 = Renderer3D()
        ui = Ui(batch, TextureRegion(tex), font)
        editor = Editor(db, ui, r3)
    }

    override fun resize(w: Int, h: Int) {
        hud.setToOrtho(false, w.toFloat(), h.toFloat()); hud.update()
        font.data.setScale(h / 540f)
    }

    override fun render() {
        val w = Gdx.graphics.width; val h = Gdx.graphics.height; val S = h / 540f
        ui.poll(h, Gdx.graphics.deltaTime)
        batch.projectionMatrix = hud.combined
        if (editing) {
            if (editor.draw(w, h)) { editing = false; world.reset(count) }
            return
        }
        // camera: 1 finger pan, 2 finger pinch zoom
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

        acc += minOf(Gdx.graphics.deltaTime, 0.1f)
        val t0 = System.nanoTime()
        while (acc >= 1f / 60f) { world.step(); acc -= 1f / 60f }
        stepMs = stepMs * 0.9f + (System.nanoTime() - t0) / 1e6f * 0.1f

        r3.lowRes = looks[lookIdx] > 0; if (r3.lowRes) r3.lowH = looks[lookIdx]
        r3.frame(world, w.toFloat() / h, zoom, panX, panZ)
        r3.render(world, db, w, h, batch)

        batch.projectionMatrix = hud.combined
        batch.begin()
        var x = 6 * S; val by = h - 52 * S; val bh = 46 * S
        if (ui.button("EDIT", x, by, 90 * S, bh)) editing = true
        x += 96 * S
        if (ui.button("-100", x, by, 80 * S, bh)) { count = max(2, count - 100); world.setCount(count) }
        x += 86 * S
        if (ui.button("+100", x, by, 80 * S, bh)) { count += 100; world.setCount(count) }
        x += 86 * S
        if (ui.button(if (looks[lookIdx] == 0) "LOOK: HD" else "LOOK: ${looks[lookIdx]}p", x, by, 190 * S, bh)) lookIdx = (lookIdx + 1) % looks.size
        ui.textL("FPS ${Gdx.graphics.framesPerSecond}  N ${world.n}  KO ${world.kos}  sim ${"%.2f".format(stepMs)}ms", 8 * S, by - 40 * S, 30 * S, 0xffffff)
        batch.end()
    }

    override fun pause() {}
    override fun resume() {}
    override fun dispose() { r3.dispose(); batch.dispose(); tex.dispose(); font.dispose() }
}
