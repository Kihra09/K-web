package com.remaster.wrestling

import com.badlogic.gdx.math.MathUtils
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object St {
    const val IDLE = 0; const val WINDUP = 1; const val ACTIVE = 2; const val RECOVER = 3; const val STUN = 4; const val KO = 5
    const val DOWN = 6; const val GRABBED = 7; const val SUBV = 8; const val SUB = 9; const val PIN = 10; const val OUT = 11
}

/**
 * Struct-of-arrays simulation on the XZ ground plane (x, y here = world x, z). No allocation in step(); O(n) via uniform grid.
 * Wrestling layer: strikes, grapples (with reversals), submissions, pinfalls with a referee count, stamina, momentum/finishers,
 * team falls, 10-count KO, battle-royal over-the-top-rope eliminations, and a player-controlled wrestler.
 */
class World(private val db: Db) {
    var n = 0; private set
    private var cap = 0
    var x = FloatArray(0); var y = FloatArray(0); var vx = FloatArray(0); var vy = FloatArray(0)
    var hp = FloatArray(0); var yaw = FloatArray(0); var ang = FloatArray(0); var phase = FloatArray(0)
    var stam = FloatArray(0); var mom = FloatArray(0)
    var tmr = IntArray(0); var def = IntArray(0); var team = IntArray(0); var st = IntArray(0); var mv = IntArray(0)
    var tgt = IntArray(0); var pinBy = IntArray(0)
    var ringW = 0f; var ringH = 0f; var kos = 0
    var cols = 1; var rows = 1
    var head = IntArray(1); var nxt = IntArray(0)
    private val cell = 48f
    private var bestD2 = 0f
    private val teams = 8

    // match state
    var matchMode = false; var royal = false; var teamFall = false; var pinsOn = false; var subsOn = false
    var over = false; var winTeam = -1; var playerIdx = -1; var aliveCnt = 0
    var msg = ""; var msgT = 0
    var mash = 0f
    private var revT = 0
    private var inA = false; private var inB = false; private var inC = false
    private var inX = 0f; private var inY = 0f; private var inRun = false
    var refActive = false; var refX = 0f; var refZ = 0f; var refYaw = 0f; var refPhase = 0f
    private var seen = IntArray(16); private var stamp = 0

    private fun ensure(c: Int) {
        if (c <= cap) return
        val nc = max(max(c, cap * 2), 64)
        x = x.copyOf(nc); y = y.copyOf(nc); vx = vx.copyOf(nc); vy = vy.copyOf(nc)
        hp = hp.copyOf(nc); yaw = yaw.copyOf(nc); ang = ang.copyOf(nc); phase = phase.copyOf(nc)
        stam = stam.copyOf(nc); mom = mom.copyOf(nc)
        tmr = tmr.copyOf(nc); def = def.copyOf(nc); team = team.copyOf(nc); st = st.copyOf(nc); mv = mv.copyOf(nc)
        tgt = tgt.copyOf(nc); pinBy = pinBy.copyOf(nc); nxt = nxt.copyOf(nc)
        cap = nc
    }

    // ---------- setup
    /** Free-for-all mayhem / stress test (no rules, auto revive). */
    fun sandbox(t: Int) {
        matchMode = false; royal = false; teamFall = false; pinsOn = false; subsOn = false
        playerIdx = -1; over = false; refActive = false; msgT = 0; n = 0; kos = 0
        setCount(t)
    }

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
        initOne(i, i % teams)
        x[i] = MathUtils.random(10f, ringW - 10f); y[i] = MathUtils.random(10f, ringH - 10f)
    }

    private fun initOne(i: Int, tm: Int) {
        val d = db.wrestlers[def[i]]
        hp[i] = d.hp; stam[i] = d.stamina; mom[i] = 0f; team[i] = tm; st[i] = St.IDLE; tmr[i] = 0
        tgt[i] = -1; pinBy[i] = -1; vx[i] = 0f; vy[i] = 0f; mv[i] = 0
        yaw[i] = MathUtils.random(MathUtils.PI2); ang[i] = yaw[i]; phase[i] = MathUtils.random(6f)
    }

    fun startMatch(defs: IntArray, teamIds: IntArray, player: Int, royalMode: Boolean, tFall: Boolean, pins: Boolean, subs: Boolean) {
        val c = defs.size
        ensure(c + 1)
        matchMode = true; royal = royalMode; teamFall = tFall; pinsOn = pins; subsOn = subs
        over = false; winTeam = -1; kos = 0; playerIdx = player; mash = 0f; msg = ""; msgT = 0; revT = 0
        n = c
        val side = max(260f, sqrt(c.toFloat()) * 32f)
        ringW = side * 1.6f; ringH = side
        if (seen.size < c + 8) seen = IntArray(c + 8)
        for (i in 0 until c) {
            def[i] = defs[i]; initOne(i, teamIds[i])
            if (c <= 8 && !royalMode) {
                val a = i * MathUtils.PI2 / c
                x[i] = ringW / 2 + MathUtils.cos(a) * ringH * 0.22f; y[i] = ringH / 2 + MathUtils.sin(a) * ringH * 0.22f
            } else { x[i] = MathUtils.random(20f, ringW - 20f); y[i] = MathUtils.random(20f, ringH - 20f) }
            yaw[i] = MathUtils.atan2(ringW / 2 - x[i], ringH / 2 - y[i])
        }
        refActive = !royalMode; refX = ringW / 2; refZ = ringH * 0.75f; refYaw = 0f
        buildGrid(); aliveCnt = c
        say("FIGHT!")
    }

    fun stick(sx: Float, sy: Float, run: Boolean) { inX = sx; inY = sy; inRun = run }
    fun press(a: Boolean, b: Boolean, c: Boolean) { if (a) inA = true; if (b) { inB = true; revT = 18 }; if (c) inC = true }
    private fun say(s: String) { msg = s; msgT = 110 }

    // ---------- grid
    private fun cx(v: Float) = (v / cell).toInt().coerceIn(0, cols - 1)
    private fun cy(v: Float) = (v / cell).toInt().coerceIn(0, rows - 1)

    fun buildGrid() {
        cols = (ringW / cell).toInt() + 1; rows = (ringH / cell).toInt() + 1
        if (head.size < cols * rows) head = IntArray(cols * rows)
        java.util.Arrays.fill(head, 0, cols * rows, -1)
        for (i in n - 1 downTo 0) { val c = cy(y[i]) * cols + cx(x[i]); nxt[i] = head[c]; head[c] = i }
    }

    private fun ok(i: Int, j: Int): Boolean {
        val s = st[j]
        return team[j] != team[i] && s != St.OUT && s != St.GRABBED && s != St.SUBV && (s != St.KO || matchMode) && pinBy[j] < 0
    }

    private fun nearestEnemy(i: Int): Int {
        val gx = cx(x[i]); val gy = cy(y[i]); var best = -1; var bd = Float.MAX_VALUE
        for (r in max(0, gy - 1)..min(rows - 1, gy + 1)) for (c in max(0, gx - 1)..min(cols - 1, gx + 1)) {
            var j = head[r * cols + c]
            while (j >= 0) {
                if (ok(i, j)) { val dx = x[j] - x[i]; val dy = y[j] - y[i]; val d = dx * dx + dy * dy; if (d < bd) { bd = d; best = j } }
                j = nxt[j]
            }
        }
        if (best < 0 && n <= 64) {
            for (j in 0 until n) if (ok(i, j)) { val dx = x[j] - x[i]; val dy = y[j] - y[i]; val d = dx * dx + dy * dy; if (d < bd) { bd = d; best = j } }
        }
        bestD2 = bd; return best
    }

    // ---------- step
    fun step() {
        buildGrid()
        if (playerIdx >= 0 && (inA || inB || inC)) mash += 1f
        if (!over) for (i in 0 until n) think(i)
        inA = false; inB = false; inC = false
        for (i in 0 until n) move(i)
        if (revT > 0) revT--
        mash *= 0.985f
        if (matchMode) { checkOver(); updateRef() }
        if (msgT > 0) msgT--
    }

    private fun think(i: Int) {
        val w = db.wrestlers[def[i]]
        when (st[i]) {
            St.IDLE -> idle(i, w, i == playerIdx)
            St.WINDUP -> {
                val m = db.moves[mv[i]]
                if (m.type == 3) { vx[i] = MathUtils.sin(yaw[i]) * 230f; vy[i] = MathUtils.cos(yaw[i]) * 230f }
                if (--tmr[i] <= 0) { st[i] = St.ACTIVE; tmr[i] = m.active; strike(i, w, m) }
            }
            St.ACTIVE -> if (--tmr[i] <= 0) { st[i] = St.RECOVER; tmr[i] = db.moves[mv[i]].recovery }
            St.RECOVER, St.STUN -> if (--tmr[i] <= 0) st[i] = St.IDLE
            St.DOWN -> down(i)
            St.GRABBED -> { val a = tgt[i]; if (a < 0 || (st[a] != St.WINDUP && st[a] != St.ACTIVE)) { st[i] = St.IDLE; tgt[i] = -1 } }
            St.SUBV -> { val a = tgt[i]; if (a < 0 || st[a] != St.SUB || tgt[a] != i) { st[i] = St.DOWN; tmr[i] = 30; tgt[i] = -1 } }
            St.SUB -> sub(i, w)
            St.PIN -> pin(i)
            St.KO -> if (--tmr[i] <= 0) { if (matchMode) eliminate(i, "10 count!") else { hp[i] = w.hp; st[i] = St.IDLE } }
        }
        if (st[i] != St.IDLE) { vx[i] *= 0.9f; vy[i] *= 0.9f }
    }

    private fun idle(i: Int, w: WDef, isP: Boolean) {
        val slow = if (stam[i] < 15f) 0.55f else 1f
        val t = nearestEnemy(i)
        val d = if (t >= 0) sqrt(bestD2) else 1e9f
        var dx = 0f; var dy = 0f; var sp = 0f
        if (isP) {
            val mag = sqrt(inX * inX + inY * inY)
            if (mag > 0.15f) {
                dx = inX / mag; dy = inY / mag
                val run = inRun && stam[i] > 5f
                sp = w.speed * slow * (if (run) 1.6f else 1f) * min(1f, mag)
                if (run) stam[i] -= 0.35f
                yaw[i] = MathUtils.atan2(dx, dy)
            } else if (t >= 0 && d < 70f) yaw[i] = MathUtils.atan2(x[t] - x[i], y[t] - y[i])
            if (inA) { if (t >= 0) { val s = if (d > 55f) pick(i, 3) else pick(i, 0); if (s >= 0) begin(i, s, t) } }
            else if (inB) { if (t >= 0) playerGrab(i, t, d) }
            else if (inC) playerSpecial(i, t)
        } else {
            if (t < 0) {
                if (--tmr[i] <= 0) { ang[i] = MathUtils.random(MathUtils.PI2); tmr[i] = MathUtils.random(30, 90) }
                dx = MathUtils.cos(ang[i]); dy = MathUtils.sin(ang[i]); sp = w.speed * 0.4f * slow
            } else {
                dx = (x[t] - x[i]) / (d + 0.001f); dy = (y[t] - y[i]) / (d + 0.001f)
                sp = if (d < 18f) 0f else w.speed * slow
                if (d < 44f && MathUtils.random() < 0.14f) aiAct(i, t, d)
            }
            if (royal) {
                if (x[i] < 30f) dx += 1.5f else if (x[i] > ringW - 30f) dx -= 1.5f
                if (y[i] < 30f) dy += 1.5f else if (y[i] > ringH - 30f) dy -= 1.5f
            }
            if (dx != 0f || dy != 0f) yaw[i] = MathUtils.atan2(dx, dy)
        }
        if (st[i] == St.IDLE) { vx[i] += (dx * sp - vx[i]) * 0.2f; vy[i] += (dy * sp - vy[i]) * 0.2f }
    }

    private fun playerGrab(i: Int, t: Int, d: Float) {
        val down = st[t] == St.DOWN || st[t] == St.KO
        if (down) {
            if (pinsOn && !inRun && d < 34f) startPin(i, t)
            else { val s = pick(i, 2); if (s >= 0) begin(i, s, t) }
        } else { val s = pick(i, 1); if (s >= 0) begin(i, s, t) }
    }

    private fun playerSpecial(i: Int, t: Int) {
        if (mom[i] >= 100f && t >= 0) { val f = pickFinisher(i); if (f >= 0 && begin(i, f, t)) return }
        st[i] = St.RECOVER; tmr[i] = 40; mom[i] = min(100f, mom[i] + 10f)
    }

    private fun aiAct(i: Int, t: Int, d: Float) {
        val down = st[t] == St.DOWN || st[t] == St.KO
        if (down) {
            val low = hp[t] / db.wrestlers[def[t]].hp
            if (pinsOn && d < 34f && (low < 0.7f || st[t] == St.KO) && MathUtils.random() < 0.5f) { startPin(i, t); return }
            if (subsOn && d < 34f && MathUtils.random() < 0.25f) { val s = pick(i, 2); if (s >= 0 && begin(i, s, t)) return }
            val s = pick(i, 0); if (s >= 0) begin(i, s, t)
            return
        }
        if (mom[i] >= 100f) { val f = pickFinisher(i); if (f >= 0 && begin(i, f, t)) return }
        val kind = if (MathUtils.random() < 0.4f) 1 else if (MathUtils.random() < 0.15f) 3 else 0
        var s = pick(i, kind); if (s < 0) s = pick(i, 0)
        if (s >= 0) begin(i, s, t)
    }

    private fun pick(i: Int, type: Int): Int {
        val ms = db.resolved[def[i]]; var best = -1; var c = 0
        for (m in ms) {
            val d = db.moves[m]
            if (d.type == type && !d.finisher && stam[i] >= d.cost) { c++; if (MathUtils.random(c - 1) == 0) best = m }
        }
        return best
    }

    private fun pickFinisher(i: Int): Int {
        for (m in db.resolved[def[i]]) if (db.moves[m].finisher) return m
        return -1
    }

    private fun begin(i: Int, m: Int, t: Int): Boolean {
        val d = db.moves[m]
        if (stam[i] < d.cost) return false
        val dx = x[t] - x[i]; val dy = y[t] - y[i]
        val dist = sqrt(dx * dx + dy * dy)
        if (dist > d.range * 1.1f + (if (d.type == 3) 70f else 0f)) return false
        val down = st[t] == St.DOWN || st[t] == St.KO
        if (d.type == 1 && down) return false
        if (d.type == 2 && (!down || !subsOn || pinBy[t] >= 0)) return false
        stam[i] -= d.cost
        if (d.finisher) mom[i] = 0f
        yaw[i] = MathUtils.atan2(dx, dy)
        st[i] = St.WINDUP; mv[i] = m; tmr[i] = d.startup; tgt[i] = t
        if (d.type == 1) { st[t] = St.GRABBED; tgt[t] = i }
        return true
    }

    // ---------- combat
    private fun hurt(t: Int, dmg: Float) {
        hp[t] -= dmg
        if (hp[t] <= 0f && st[t] != St.KO && st[t] != St.OUT) {
            st[t] = St.KO; tmr[t] = if (matchMode) 600 else 240; kos++
            if (t == playerIdx) say("You're down!")
        }
    }

    private fun gain(a: Int, v: Int, dmg: Float) {
        mom[a] = min(100f, mom[a] + dmg * 0.9f); mom[v] = min(100f, mom[v] + dmg * 0.35f)
    }

    private fun knockDown(t: Int, dur: Int) { st[t] = St.DOWN; tmr[t] = dur }

    private fun strike(i: Int, w: WDef, m: MoveDef) {
        when (m.type) {
            1 -> grapple(i, w, m)
            2 -> startSub(i, m)
            else -> hitStrike(i, w, m)
        }
    }

    private fun hitStrike(i: Int, w: WDef, m: MoveDef) {
        val t = nearestEnemy(i)
        if (t < 0 || bestD2 > m.range * m.range * 1.4f) return
        val d = sqrt(bestD2) + 0.001f
        val dmg = m.damage * w.power
        val down = st[t] == St.DOWN || st[t] == St.KO
        gain(i, t, dmg)
        hurt(t, dmg)
        vx[t] += (x[t] - x[i]) / d * m.knock; vy[t] += (y[t] - y[i]) / d * m.knock
        if (!down && st[t] != St.KO && st[t] != St.OUT) {
            if (dmg >= 9f || m.finisher || MathUtils.random() < 0.12f) knockDown(t, 55 + (dmg * 2f).toInt())
            else { st[t] = St.STUN; tmr[t] = 14 }
        }
    }

    private fun grapple(i: Int, w: WDef, m: MoveDef) {
        val v = tgt[i]
        if (v < 0 || st[v] != St.GRABBED || tgt[v] != i) return
        val vd = db.wrestlers[def[v]]
        var rev = vd.reversal * (if (m.finisher) 0.4f else 1f)
        if (v == playerIdx) rev = if (revT > 0) 0.9f else rev * 0.5f
        if (MathUtils.random() < rev) {
            st[v] = St.RECOVER; tmr[v] = 20; tgt[v] = -1
            hurt(i, m.damage * vd.power * 0.7f)
            if (st[i] != St.KO) knockDown(i, 60)
            mom[v] = min(100f, mom[v] + 12f); say("Reversal!")
            return
        }
        val dmg = m.damage * w.power
        gain(i, v, dmg)
        st[v] = St.DOWN; tmr[v] = 55 + (dmg * 2.5f).toInt(); tgt[v] = -1
        vx[v] += MathUtils.sin(yaw[i]) * m.knock; vy[v] += MathUtils.cos(yaw[i]) * m.knock
        hurt(v, dmg)
    }

    private fun startSub(i: Int, m: MoveDef) {
        val v = tgt[i]
        if (v < 0 || (st[v] != St.DOWN && st[v] != St.KO) || pinBy[v] >= 0) { st[i] = St.RECOVER; tmr[i] = m.recovery; return }
        if (st[v] == St.KO) { st[i] = St.RECOVER; tmr[i] = 20; eliminate(v, "Submission!"); return }
        st[i] = St.SUB; tmr[i] = 180
        st[v] = St.SUBV; tgt[v] = i; vx[v] = 0f; vy[v] = 0f
    }

    private fun sub(i: Int, w: WDef) {
        val v = tgt[i]
        if (v < 0 || st[v] != St.SUBV || tgt[v] != i) { st[i] = St.RECOVER; tmr[i] = 15; tgt[i] = -1; return }
        val m = db.moves[mv[i]]
        val vd = db.wrestlers[def[v]]
        hp[v] = max(0.5f, hp[v] - m.damage * w.power * 0.012f)
        val frac = hp[v] / vd.hp
        if (tmr[i] % 10 == 0) {
            val tap = 0.01f + (1f - frac) * 0.12f - (if (v == playerIdx) min(0.15f, mash * 0.02f) else vd.reversal * 0.03f)
            if (frac < 0.6f && MathUtils.random() < tap) {
                st[i] = St.RECOVER; tmr[i] = 20; tgt[i] = -1
                eliminate(v, "Tap out!"); return
            }
            val esc = 0.03f + vd.reversal * 0.06f + (if (v == playerIdx) min(0.4f, mash * 0.05f) else 0f)
            if (MathUtils.random() < esc) {
                st[v] = St.DOWN; tmr[v] = 40; tgt[v] = -1; st[i] = St.RECOVER; tmr[i] = 25; tgt[i] = -1
                say("Escape!"); if (v == playerIdx) mash = 0f
                return
            }
        }
        if (--tmr[i] <= 0) { st[v] = St.DOWN; tmr[v] = 40; tgt[v] = -1; st[i] = St.RECOVER; tmr[i] = 25; tgt[i] = -1 }
    }

    private fun startPin(i: Int, t: Int) {
        if (!pinsOn || pinBy[t] >= 0 || (st[t] != St.DOWN && st[t] != St.KO)) return
        st[i] = St.PIN; tgt[i] = t; tmr[i] = 0; pinBy[t] = i
        vx[i] = 0f; vy[i] = 0f
        yaw[i] = MathUtils.atan2(x[t] - x[i], y[t] - y[i])
        x[i] = x[t] - MathUtils.sin(yaw[i]) * 14f; y[i] = y[t] - MathUtils.cos(yaw[i]) * 14f
    }

    private fun down(i: Int) {
        val p = pinBy[i]
        if (p >= 0 && st[p] != St.PIN) pinBy[i] = -1
        if (pinBy[i] >= 0) return
        if (i == playerIdx && mash > 0.5f && (inA || inB || inC)) tmr[i] -= 6
        if (--tmr[i] <= 0) st[i] = St.IDLE
    }

    private fun pin(i: Int) {
        val v = tgt[i]
        if (v < 0 || pinBy[v] != i || (st[v] != St.DOWN && st[v] != St.KO)) {
            st[i] = St.IDLE; if (v >= 0 && pinBy[v] == i) pinBy[v] = -1
            tgt[i] = -1; return
        }
        tmr[i]++
        val c = tmr[i]
        if (c % 45 != 0) return
        val count = c / 45
        if (count >= 3) { pinBy[v] = -1; st[i] = St.IDLE; tgt[i] = -1; eliminate(v, "Pinfall!"); return }
        say("$count")
        if (st[v] != St.KO) {
            val vd = db.wrestlers[def[v]]
            val p = 0.12f + hp[v] / vd.hp * 0.7f + vd.reversal * 0.25f + (if (v == playerIdx) min(0.5f, mash * 0.06f) else 0f)
            if (MathUtils.random() < p) {
                pinBy[v] = -1; st[v] = St.DOWN; tmr[v] = 25
                st[i] = St.RECOVER; tmr[i] = 25; tgt[i] = -1
                say("Kick out!"); if (v == playerIdx) mash = 0f
            }
        }
    }

    private fun eliminate(v: Int, why: String) {
        st[v] = St.OUT
        if (teamFall) for (j in 0 until n) if (team[j] == team[v] && st[j] != St.OUT) st[j] = St.OUT
        say(why)
    }

    // ---------- movement
    private fun move(i: Int) {
        val s = st[i]
        if (s == St.OUT && !royal) { vx[i] = 0f; vy[i] = 0f; return }
        if (s != St.KO && s != St.OUT) {
            phase[i] += (kotlin.math.abs(vx[i]) + kotlin.math.abs(vy[i])) * 0.012f
            val gx = cx(x[i]); val gy = cy(y[i])
            for (r in max(0, gy - 1)..min(rows - 1, gy + 1)) for (c in max(0, gx - 1)..min(cols - 1, gx + 1)) {
                var j = head[r * cols + c]
                while (j >= 0) {
                    val sj = st[j]
                    if (j != i && sj != St.KO && sj != St.OUT && sj != St.DOWN && s != St.DOWN) {
                        val dx = x[i] - x[j]; val dy = y[i] - y[j]; val d2 = dx * dx + dy * dy
                        if (d2 < 196f && d2 > 0.0001f) { val d = sqrt(d2); val p = (14f - d) * 0.25f / d; x[i] += dx * p; y[i] += dy * p }
                    }
                    j = nxt[j]
                }
            }
            if (s == St.IDLE || s == St.RECOVER) stam[i] = min(db.wrestlers[def[i]].stamina, stam[i] + 0.14f)
        }
        var nx = x[i] + vx[i] * (1f / 60f); var ny = y[i] + vy[i] * (1f / 60f)
        if (royal) {
            if (s != St.OUT && (nx < 0f || nx > ringW || ny < 0f || ny > ringH)) {
                st[i] = St.OUT; kos++; vx[i] = 0f; vy[i] = 0f
                if (i == playerIdx) say("You were eliminated!")
            }
        } else {
            if (nx < 10f) { nx = 10f; vx[i] = kotlin.math.abs(vx[i]) * 0.5f } else if (nx > ringW - 10f) { nx = ringW - 10f; vx[i] = -kotlin.math.abs(vx[i]) * 0.5f }
            if (ny < 10f) { ny = 10f; vy[i] = kotlin.math.abs(vy[i]) * 0.5f } else if (ny > ringH - 10f) { ny = ringH - 10f; vy[i] = -kotlin.math.abs(vy[i]) * 0.5f }
        }
        x[i] = nx; y[i] = ny
    }

    // ---------- match flow
    private fun checkOver() {
        if (over) return
        stamp++; var alive = 0; var cnt = 0; var last = -1
        for (i in 0 until n) if (st[i] != St.OUT) {
            cnt++
            val t = team[i]
            if (seen[t] != stamp) { seen[t] = stamp; alive++; last = t }
        }
        aliveCnt = cnt
        if (alive <= 1) { over = true; winTeam = if (alive == 1) last else -1 }
    }

    private fun updateRef() {
        if (!refActive) return
        var tx = 0f; var tz = 0f; var c = 0; var pinning = false
        for (i in 0 until n) {
            if (st[i] == St.PIN || st[i] == St.SUB) { tx = x[i]; tz = y[i]; c = 1; pinning = true; break }
            if (st[i] != St.OUT) { tx += x[i]; tz += y[i]; c++ }
        }
        if (c == 0) return
        tx /= c; tz /= c
        tx += if (pinning) 16f else 30f; tz += if (pinning) 0f else 30f
        val dx = tx - refX; val dz = tz - refZ
        refX += dx * 0.04f; refZ += dz * 0.04f
        refPhase += (kotlin.math.abs(dx) + kotlin.math.abs(dz)) * 0.05f
        refYaw = MathUtils.atan2(tx - 30f - refX, tz - 30f - refZ)
    }

    /** out = minX, maxX, minZ, maxZ of wrestlers still in the match. */
    fun bounds(out: FloatArray) {
        var x0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var z0 = Float.MAX_VALUE; var z1 = -Float.MAX_VALUE
        for (i in 0 until n) if (st[i] != St.OUT) {
            if (x[i] < x0) x0 = x[i]; if (x[i] > x1) x1 = x[i]
            if (y[i] < z0) z0 = y[i]; if (y[i] > z1) z1 = y[i]
        }
        if (x0 > x1) { x0 = 0f; x1 = ringW; z0 = 0f; z1 = ringH }
        out[0] = x0; out[1] = x1; out[2] = z0; out[3] = z1
    }
}
