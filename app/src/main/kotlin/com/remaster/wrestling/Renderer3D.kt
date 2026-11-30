package com.remaster.wrestling

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.MathUtils
import kotlin.math.abs
import kotlin.math.min

/**
 * PS1-style low-poly renderer. Characters are 6 flat-shaded boxes, CPU-batched into big dynamic meshes
 * (plain GLES2, no instancing needed -> runs everywhere). Optional low-res FBO + vertex snapping for the PS1 look.
 */
class Renderer3D {
    val cam = OrthographicCamera()
    private val pcam = OrthographicCamera()
    val sinP = MathUtils.sin(0.9f)
    val cosP = MathUtils.cos(0.9f)
    var lowRes = true
    var lowH = 360

    private val CH = 150
    private val attrs = VertexAttributes(VertexAttribute.Position(), VertexAttribute.ColorPacked())
    private val verts = FloatArray(CH * 144 * 4)
    private var vi = 0
    private var cnt = 0
    private val mesh = Mesh(false, CH * 144, CH * 216, attrs)
    private var ring: Mesh? = null
    private var ringW = -1f
    private var ringH = -1f
    private var fbo: FrameBuffer? = null
    private var fboRegion: TextureRegion? = null
    private val shader = ShaderProgram(VS, FS).also { require(it.isCompiled) { it.log } }
    private val X = FloatArray(8); private val Y = FloatArray(8); private val Z = FloatArray(8)
    private val refDef = WDef("Ref", 1f, 1f, 1f, 0xf1c9a0, 0x111111, 0xffffff, 0x111111, 1f, 1f, mutableListOf())

    init {
        val idx = ShortArray(CH * 216); var k = 0
        for (q in 0 until CH * 36) {
            val b = q * 4
            idx[k++] = b.toShort(); idx[k++] = (b + 1).toShort(); idx[k++] = (b + 2).toShort()
            idx[k++] = (b + 2).toShort(); idx[k++] = (b + 3).toShort(); idx[k++] = b.toShort()
        }
        mesh.setIndices(idx)
    }

    fun frame(world: World, aspect: Float, zoom: Float, panX: Float, panZ: Float) {
        val w = maxOf(world.ringW + 80f, (world.ringH * sinP + 70f) * aspect) / zoom
        cam.viewportWidth = w; cam.viewportHeight = w / aspect
        val tx = world.ringW / 2 + panX; val tz = world.ringH / 2 + panZ
        cam.direction.set(0f, -sinP, -cosP); cam.up.set(0f, cosP, -sinP)
        cam.position.set(tx, sinP * 300f, tz + cosP * 300f)
        cam.near = 1f; cam.far = 800f; cam.update()
    }

    fun render(world: World, db: Db, sw: Int, sh: Int, batch: SpriteBatch) {
        if (ring == null || ringW != world.ringW || ringH != world.ringH) buildRing(world.ringW, world.ringH)
        val tw: Int; val th: Int
        if (lowRes) {
            th = lowH; tw = maxOf(1, (th * sw.toFloat() / sh).toInt()); ensureFbo(tw, th); fbo!!.begin()
        } else { tw = sw; th = sh; Gdx.gl.glViewport(0, 0, sw, sh) }
        Gdx.gl.glClearColor(0.07f, 0.08f, 0.1f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        shader.bind()
        shader.setUniformMatrix("u_projTrans", cam.combined)
        shader.setUniformf("u_snap", if (lowRes) tw / 2f else 0f, if (lowRes) th / 2f else 0f)
        ring!!.render(shader, GL20.GL_TRIANGLES)
        vi = 0; cnt = 0
        for (i in 0 until world.n) {
            val s = world.st[i]
            if (s == St.OUT && world.royal) continue
            val amp = min(1f, (abs(world.vx[i]) + abs(world.vy[i])) / 60f)
            val mt = if (s == St.WINDUP || s == St.ACTIVE || s == St.RECOVER || s == St.SUB) db.moves[world.mv[i]].type else -1
            emitChar(db.wrestlers[world.def[i]], world.x[i], world.y[i], world.yaw[i], world.phase[i], amp, s, mt)
        }
        if (world.refActive) emitChar(refDef, world.refX, world.refZ, world.refYaw, world.refPhase, 0.5f, St.IDLE, -1)
        flush()
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        if (lowRes) {
            fbo!!.end()
            batch.projectionMatrix.setToOrtho2D(0f, 0f, sw.toFloat(), sh.toFloat())
            batch.begin(); batch.packedColor = Color.WHITE_FLOAT_BITS
            batch.draw(fboRegion, 0f, 0f, sw.toFloat(), sh.toFloat()); batch.end()
        }
    }

    /** Editor preview: one rotating wrestler drawn into a screen rectangle (pixels, origin bottom-left). */
    fun drawPreview(d: WDef, x: Int, y: Int, w: Int, h: Int, t: Float, sw: Int, sh: Int) {
        pcam.viewportHeight = 52f; pcam.viewportWidth = 52f * w / h
        pcam.direction.set(0f, -0.3f, -0.954f); pcam.up.set(0f, 0.954f, -0.3f)
        pcam.position.set(0f, 13f + 60f, 190.8f); pcam.near = 1f; pcam.far = 500f; pcam.update()
        Gdx.gl.glViewport(x, y, w, h)
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST); Gdx.gl.glScissor(x, y, w, h)
        Gdx.gl.glClearColor(0.12f, 0.13f, 0.16f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        shader.bind(); shader.setUniformMatrix("u_projTrans", pcam.combined); shader.setUniformf("u_snap", 0f, 0f)
        vi = 0; cnt = 0
        emitChar(d, 0f, 0f, t, t * 6f, 0.7f, St.IDLE, -1)
        flush()
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glViewport(0, 0, sw, sh)
    }

    private fun ensureFbo(w: Int, h: Int) {
        val f = fbo
        if (f != null && f.width == w && f.height == h) return
        f?.dispose()
        val nf = FrameBuffer(Pixmap.Format.RGBA8888, w, h, true)
        nf.colorTexture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        fbo = nf; fboRegion = TextureRegion(nf.colorTexture).also { it.flip(false, true) }
    }

    private fun flush() {
        if (cnt == 0) return
        mesh.setVertices(verts, 0, vi)
        mesh.render(shader, GL20.GL_TRIANGLES, 0, cnt * 216)
        vi = 0; cnt = 0
    }

    private fun emitChar(d: WDef, px: Float, pz: Float, yaw: Float, phase: Float, amp: Float, st: Int, mt: Int) {
        if (cnt == CH) flush()
        val hs = d.height; val ws = d.build
        val sy = MathUtils.sin(yaw); val cyw = MathUtils.cos(yaw)
        val walk = MathUtils.sin(phase) * amp
        var lean = 0f; var lift = 0f
        if (st == St.KO || st == St.OUT || st == St.DOWN || st == St.SUBV) { lean = 1.45f; lift = 2.8f * ws } else if (st == St.STUN || st == St.GRABBED) lean = 0.3f else if (st == St.PIN || st == St.SUB) lean = 0.5f
        val sl = MathUtils.sin(lean); val cl = MathUtils.cos(lean)
        for (p in 0 until 6) {
            var a = 0f
            when (p) { 4 -> a = walk * 0.9f; 5 -> a = -walk * 0.9f; 2 -> a = -walk * 0.7f; 3 -> a = walk * 0.7f }
            if (p == 3) when (st) { St.WINDUP -> a = -1.0f; St.ACTIVE -> a = 1.5f; St.RECOVER -> a = 0.6f }
            if ((p == 2 || p == 3) && (st == St.PIN || st == St.SUB || mt == 1 || mt == 2)) a = 1.4f
            val ca = MathUtils.cos(a); val sa = MathUtils.sin(a)
            val q = P[p]
            for (c in 0..7) {
                val lx = q[0] + (if ((c and 1) != 0) q[3] else -q[3])
                val ly = q[1] + (if ((c and 2) != 0) q[4] else -q[4])
                val lz = q[2] + (if ((c and 4) != 0) q[5] else -q[5])
                val ry = ly - q[7]; val rz = lz - q[8]
                val y1 = (q[7] + ry * ca + rz * sa) * hs
                val z1 = (q[8] - ry * sa + rz * ca) * ws
                val x1 = lx * ws
                val y2 = y1 * cl + z1 * sl + lift
                val z2 = -y1 * sl + z1 * cl
                X[c] = px + x1 * cyw + z2 * sy
                Y[c] = y2
                Z[c] = pz - x1 * sy + z2 * cyw
            }
            val col = when (p) { 1 -> d.top; 4, 5 -> d.bottom; else -> d.skin }
            for (f in 0..5) {
                val rgb = if (p == 0 && f == 3) d.hair else col
                val s = SHADE[f]
                val cf = Color.toFloatBits((((rgb shr 16) and 255) * s).toInt(), (((rgb shr 8) and 255) * s).toInt(), ((rgb and 255) * s).toInt(), 255)
                val fi = FACE[f]
                for (k in 0..3) { val v = fi[k]; verts[vi++] = X[v]; verts[vi++] = Y[v]; verts[vi++] = Z[v]; verts[vi++] = cf }
            }
        }
        cnt++
    }

    private fun buildRing(w: Float, h: Float) {
        ring?.dispose(); ringW = w; ringH = h
        val vs = FloatArray(20 * 24 * 4); var k = 0; var boxes = 0
        fun box(cx: Float, cy: Float, cz: Float, hx: Float, hy: Float, hz: Float, col: Int) {
            for (f in 0..5) {
                val s = SHADE[f]
                val cf = Color.toFloatBits((((col shr 16) and 255) * s).toInt(), (((col shr 8) and 255) * s).toInt(), ((col and 255) * s).toInt(), 255)
                for (j in 0..3) {
                    val c = FACE[f][j]
                    vs[k++] = cx + (if ((c and 1) != 0) hx else -hx)
                    vs[k++] = cy + (if ((c and 2) != 0) hy else -hy)
                    vs[k++] = cz + (if ((c and 4) != 0) hz else -hz)
                    vs[k++] = cf
                }
            }
            boxes++
        }
        box(w / 2, -4f, h / 2, w / 2 + 16f, 3f, h / 2 + 16f, 0x6b1d1d)
        box(w / 2, -1f, h / 2, w / 2, 1f, h / 2, 0x4a505c)
        for (px in floatArrayOf(0f, w)) for (pz in floatArrayOf(0f, h)) box(px, 14f, pz, 2f, 14f, 2f, 0xcccccc)
        val rc = intArrayOf(0xd9534f, 0xffffff, 0x3b8bd9); val rh = floatArrayOf(8f, 15f, 22f)
        for (r in 0..2) {
            box(w / 2, rh[r], 0f, w / 2, 0.7f, 0.7f, rc[r])
            box(0f, rh[r], h / 2, 0.7f, 0.7f, h / 2, rc[r])
            box(w, rh[r], h / 2, 0.7f, 0.7f, h / 2, rc[r])
        }
        val idx = ShortArray(boxes * 36); var i = 0
        for (q in 0 until boxes * 6) {
            val b = q * 4
            idx[i++] = b.toShort(); idx[i++] = (b + 1).toShort(); idx[i++] = (b + 2).toShort()
            idx[i++] = (b + 2).toShort(); idx[i++] = (b + 3).toShort(); idx[i++] = b.toShort()
        }
        val m = Mesh(true, boxes * 24, boxes * 36, attrs)
        m.setVertices(vs, 0, boxes * 24 * 4); m.setIndices(idx); ring = m
    }

    fun dispose() { mesh.dispose(); ring?.dispose(); fbo?.dispose(); shader.dispose() }

    companion object {
        private val FACE = arrayOf(intArrayOf(0, 2, 6, 4), intArrayOf(1, 3, 7, 5), intArrayOf(0, 1, 5, 4),
            intArrayOf(2, 3, 7, 6), intArrayOf(0, 1, 3, 2), intArrayOf(4, 5, 7, 6))
        private val SHADE = floatArrayOf(0.7f, 0.7f, 0.45f, 1f, 0.8f, 0.9f)
        // cx,cy,cz, hx,hy,hz, pivot x,y,z   (0 head, 1 torso, 2 armL, 3 armR, 4 legL, 5 legR)
        private val P = arrayOf(
            floatArrayOf(0f, 22f, 0f, 3.5f, 3.5f, 3.5f, 0f, 19f, 0f),
            floatArrayOf(0f, 14f, 0f, 4.5f, 5f, 2.6f, 0f, 9f, 0f),
            floatArrayOf(-6.2f, 14.5f, 0f, 1.7f, 4.5f, 1.7f, -6.2f, 19f, 0f),
            floatArrayOf(6.2f, 14.5f, 0f, 1.7f, 4.5f, 1.7f, 6.2f, 19f, 0f),
            floatArrayOf(-2.2f, 4.5f, 0f, 1.6f, 4.5f, 1.8f, -2.2f, 9f, 0f),
            floatArrayOf(2.2f, 4.5f, 0f, 1.6f, 4.5f, 1.8f, 2.2f, 9f, 0f))
        private const val VS = """
attribute vec3 a_position;
attribute vec4 a_color;
uniform mat4 u_projTrans;
uniform vec2 u_snap;
varying vec4 v_color;
void main() {
  v_color = a_color;
  vec4 p = u_projTrans * vec4(a_position, 1.0);
  if (u_snap.x > 0.0) { p.xy = floor(p.xy / p.w * u_snap + 0.5) / u_snap * p.w; }
  gl_Position = p;
}"""
        private const val FS = """
#ifdef GL_ES
precision mediump float;
#endif
varying vec4 v_color;
void main() { gl_FragColor = v_color; }"""
    }
}
