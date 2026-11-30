package com.remaster.wrestling

import com.badlogic.gdx.math.MathUtils
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object St { const val IDLE = 0; const val WINDUP = 1; const val ACTIVE = 2; const val RECOVER = 3; const val STUN = 4; const val KO = 5 }

/** Struct-of-arrays simulation on the XZ ground plane (x, y here = world x, z). No allocation in step(); O(n) via uniform grid. */
class World(private val db: Db) {
    var n = 0; private set
    private var cap = 0
    var x = FloatArray(0); var y = FloatArray(0); var vx = FloatArray(0); var vy = FloatArray(0)
    var hp = FloatArray(0); var yaw = FloatArray(0); var ang = FloatArray(0); var phase = FloatArray(0)
    var tmr = IntArray(0); var def = IntArray(0); var team = IntArray(0); var st = IntArray(0); var mv = IntArray(0)
    var ringW = 0f; var ringH = 0f; var kos = 0
    var cols = 1; var rows = 1
    var head = IntArray(1); var nxt = IntArray(0)
    private val cell = 48f
    private var bestD2 = 0f
    private val teams = 8

    private fun ensure(c: Int) {
        if (c <= cap) return
        val nc = max(max(c, cap * 2), 64)
        x = x.copyOf(nc); y = y.copyOf(nc); vx = vx.copyOf(nc); vy = vy.copyOf(nc)
        hp = hp.copyOf(nc); yaw = yaw.copyOf(nc); ang = ang.copyOf(nc); phase = phase.copyOf(nc)
        tmr = tmr.copyOf(nc); def = def.copyOf(nc); team = team.copyOf(nc); st = st.copyOf(nc); mv = mv.copyOf(nc); nxt = nxt.copyOf(nc)
        cap = nc
    }

    fun reset(t: Int) { n = 0; kos = 0; setCount(t) }

    fun setCount(target: Int) {
        val t = max(2, target)
        ensure(t)
        val side = max(400f, sqrt(t.toFloat()) * 32f)
        ringW = side * 1.6f; ringH = side
        while (n < t) spawn()
        n = t
        for (i in 0 until n) { x[i] = x[i].coerceIn(10f, ringW - 10f); y[i] = y[i].coerceIn(10f, ringH - 10f) }
        buildGrid()
    }

    private fun spawn() {
        val i = n++
        def[i] = MathUtils.random(db.wrestlers.size - 1)
        hp[i] = db.wrestlers[def[i]].hp; team[i] = i % teams; st[i] = St.IDLE; tmr[i] = 0
        x[i] = MathUtils.random(10f, ringW - 10f); y[i] = MathUtils.random(10f, ringH - 10f)
        vx[i] = 0f; vy[i] = 0f; yaw[i] = MathUtils.random(MathUtils.PI2); ang[i] = yaw[i]; phase[i] = MathUtils.random(6f)
    }

    private fun cx(v: Float) = (v / cell).toInt().coerceIn(0, cols - 1)
    private fun cy(v: Float) = (v / cell).toInt().coerceIn(0, rows - 1)

    fun buildGrid() {
        cols = (ringW / cell).toInt() + 1; rows = (ringH / cell).toInt() + 1
        if (head.size < cols * rows) head = IntArray(cols * rows)
        java.util.Arrays.fill(head, 0, cols * rows, -1)
        for (i in n - 1 downTo 0) { val c = cy(y[i]) * cols + cx(x[i]); nxt[i] = head[c]; head[c] = i }
    }

    private fun nearestEnemy(i: Int): Int {
        val gx = cx(x[i]); val gy = cy(y[i]); var best = -1; var bd = Float.MAX_VALUE
        for (r in max(0, gy - 1)..min(rows - 1, gy + 1)) for (c in max(0, gx - 1)..min(cols - 1, gx + 1)) {
            var j = head[r * cols + c]
            while (j >= 0) {
                if (team[j] != team[i] && st[j] != St.KO) {
                    val dx = x[j] - x[i]; val dy = y[j] - y[i]; val d = dx * dx + dy * dy
                    if (d < bd) { bd = d; best = j }
                }
                j = nxt[j]
            }
        }
        bestD2 = bd; return best
    }

    fun step() {
        buildGrid()
        for (i in 0 until n) think(i)
        for (i in 0 until n) move(i)
    }

    private fun think(i: Int) {
        val w = db.wrestlers[def[i]]
        when (st[i]) {
            St.IDLE -> {
                val t = nearestEnemy(i)
                var dx: Float; var dy: Float; var sp = w.speed * 0.4f
                if (t < 0) {
                    if (--tmr[i] <= 0) { ang[i] = MathUtils.random(MathUtils.PI2); tmr[i] = MathUtils.random(30, 90) }
                    dx = MathUtils.cos(ang[i]); dy = MathUtils.sin(ang[i])
                } else {
                    val d = sqrt(bestD2) + 0.001f
                    dx = (x[t] - x[i]) / d; dy = (y[t] - y[i]) / d; sp = w.speed
                    val ms = db.resolved[def[i]]
                    val m = ms[MathUtils.random(ms.size - 1)]
                    if (d <= db.moves[m].range * 0.9f) { st[i] = St.WINDUP; mv[i] = m; tmr[i] = db.moves[m].startup; sp = 0f }
                }
                yaw[i] = MathUtils.atan2(dx, dy)
                vx[i] += (dx * sp - vx[i]) * 0.2f; vy[i] += (dy * sp - vy[i]) * 0.2f
            }
            St.WINDUP -> if (--tmr[i] <= 0) { st[i] = St.ACTIVE; tmr[i] = db.moves[mv[i]].active; strike(i, w) }
            St.ACTIVE -> if (--tmr[i] <= 0) { st[i] = St.RECOVER; tmr[i] = db.moves[mv[i]].recovery }
            St.RECOVER, St.STUN -> if (--tmr[i] <= 0) st[i] = St.IDLE
            St.KO -> if (--tmr[i] <= 0) { hp[i] = w.hp; st[i] = St.IDLE }
        }
        if (st[i] != St.IDLE) { vx[i] *= 0.9f; vy[i] *= 0.9f }
    }

    private fun strike(i: Int, w: WDef) {
        val m = db.moves[mv[i]]
        val t = nearestEnemy(i)
        if (t < 0 || bestD2 > m.range * m.range) return
        val d = sqrt(bestD2) + 0.001f
        hp[t] -= m.damage * w.power
        vx[t] += (x[t] - x[i]) / d * m.knock; vy[t] += (y[t] - y[i]) / d * m.knock
        if (hp[t] <= 0f) { st[t] = St.KO; tmr[t] = 240; kos++ } else { st[t] = St.STUN; tmr[t] = 14 }
    }

    private fun move(i: Int) {
        if (st[i] != St.KO) {
            phase[i] += (abs(vx[i]) + abs(vy[i])) * 0.012f
            val gx = cx(x[i]); val gy = cy(y[i])
            for (r in max(0, gy - 1)..min(rows - 1, gy + 1)) for (c in max(0, gx - 1)..min(cols - 1, gx + 1)) {
                var j = head[r * cols + c]
                while (j >= 0) {
                    if (j != i && st[j] != St.KO) {
                        val dx = x[i] - x[j]; val dy = y[i] - y[j]; val d2 = dx * dx + dy * dy
                        if (d2 < 196f && d2 > 0.0001f) { val d = sqrt(d2); val p = (14f - d) * 0.25f / d; x[i] += dx * p; y[i] += dy * p }
                    }
                    j = nxt[j]
                }
            }
        }
        x[i] = (x[i] + vx[i] * (1f / 60f)).coerceIn(10f, ringW - 10f)
        y[i] = (y[i] + vy[i] * (1f / 60f)).coerceIn(10f, ringH - 10f)
    }
}
