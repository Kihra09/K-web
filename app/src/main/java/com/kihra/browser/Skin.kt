package com.kihra.browser

import android.content.Context

/** The design system's 23 colour tokens. UI code asks Skin.t(...) instead of using raw colours. */
object Skin {
    const val INK = 0; const val BAR0 = 1; const val PAPER = 2; const val FACE = 3; const val PINK = 4; const val SOFT = 5
    const val LILAC = 6; const val CYAN = 7; const val MINT = 8; const val NIGHT = 9; const val FIELD = 10; const val GREY = 11
    const val GOLD = 12; const val HI = 13; const val SHADE = 14; const val WALL = 15; const val WALLLINE = 16; const val LABEL = 17; const val DIM = 18

    val NAMES = listOf("Angel Pink", "Midnight Stream", "Heartline Chat", "Classic 95", "Neon Arcade", "High Contrast", "Sakura", "Mint Soda", "Sunset Arcade")

    private val ROWS: List<LongArray> = listOf(
        longArrayOf(0x4B26C8, 0x4B26C8, 0xFBEAFE, 0xEBD9F7, 0xF05CC8, 0xF7B8EE, 0xD9C2F0, 0x52E5FF, 0x93F2E2, 0x241748, 0xFFFFFF, 0x6B5A92, 0xA85F00, 0xFFFFFF, 0x9A84C8, 0xF9E0FD, 0xD8EEFC, 0x2FA7C9, 0x88241748, 0xF05CC8, 0x52E5FF, 0xF7B8EE, 0x93F2E2),
        longArrayOf(0xEEDDFF, 0x3A1F9E, 0x1E1538, 0x2C2250, 0xFF6EDB, 0x7A3FB0, 0x41346E, 0x1F7FA8, 0x1F6E66, 0x0A0618, 0x120C26, 0xA394D0, 0xFFC24A, 0x4B3E7E, 0x120C26, 0x150E2B, 0x211846, 0x5FE0FF, 0x99060312, 0xFF6EDB, 0x5FE8FF, 0xC9A0FF, 0x8CF5E0),
        longArrayOf(0x6B0F46, 0xC2186E, 0xFFF3F9, 0xFFE0EF, 0xFF2E93, 0xFFB3D9, 0xFFCCE5, 0x8DF5D3, 0xA6F7CF, 0x3A0B2A, 0xFFFFFF, 0x8A4370, 0xA06000, 0xFFFFFF, 0xD58FB2, 0xFFD3E7, 0xBFFCE6, 0x0E9C70, 0x883A0B2A, 0xFF5CAD, 0x8DF5D3, 0xFFB3D9, 0xC8FFE9),
        longArrayOf(0x000000, 0x000080, 0xFFFFFF, 0xC0C0C0, 0x000080, 0x1084D0, 0xA8A8C8, 0x1084D0, 0x20A0A0, 0x000000, 0xFFFFFF, 0x505050, 0x7A5A00, 0xFFFFFF, 0x808080, 0x008080, 0x007272, 0x000080, 0x88000000, 0xFF5AB8, 0x40E8FF, 0xFFFF60, 0x80FF80),
        longArrayOf(0xF4F0FF, 0x4B12FF, 0x0B0720, 0x140C33, 0xFF2BD6, 0x9B30FF, 0x2A1766, 0x00D9FF, 0x18FF9C, 0x04020F, 0x07041A, 0x9B8FE0, 0xFFE600, 0x4A2FA8, 0x080414, 0x05030F, 0x1A0F3D, 0x00F0FF, 0x99030108, 0xFF2BD6, 0x00F0FF, 0xB26BFF, 0x18FF9C),
        longArrayOf(0xFFFFFF, 0x0000A0, 0x000000, 0x101010, 0xFFFF00, 0x303030, 0x404040, 0x0040C0, 0x006000, 0x000000, 0x000000, 0xD0D0D0, 0xFFD000, 0x808080, 0x000000, 0x000000, 0x202020, 0xFFFFFF, 0x99000000, 0xFFFF00, 0x00FFFF, 0xFF80FF, 0x80FF80),
        longArrayOf(0x5A2A44, 0xD05A8C, 0xFFF6F8, 0xFBE3EA, 0xE8508A, 0xFFC9DA, 0xF3CFE0, 0x9FD8F0, 0xBDEBD6, 0x3A1E30, 0xFFFFFF, 0x8A5A74, 0xB06A00, 0xFFFFFF, 0xC99AB0, 0xFFE9F0, 0xF8D2E0, 0xB03868, 0x883A1E30, 0xE8508A, 0x7CC8E8, 0xF5A623, 0x9B7BD8),
        longArrayOf(0x12423A, 0x1FA58A, 0xF2FFFB, 0xD9F5EC, 0x14B88F, 0xA9EBD6, 0xBFEAF5, 0x6AD1E8, 0x8FF0C0, 0x0E2E2A, 0xFFFFFF, 0x4F7F74, 0x9A6A00, 0xFFFFFF, 0x7FB8A8, 0xE4FAF2, 0xC5EFE2, 0x0E8A6C, 0x880E2E2A, 0xF2709C, 0x2FB8D8, 0x7BD88F, 0xFFB454),
        longArrayOf(0xFFE8D6, 0x7A1E5C, 0x1C1020, 0x2E1A30, 0xFF7A45, 0x7A3A5C, 0x4A2A52, 0x2F7FA8, 0x2F8A6A, 0x0C0610, 0x140A18, 0xC9A4B8, 0xFFC24A, 0x5A3A60, 0x120A16, 0x140A18, 0x2A1530, 0xFF9E6B, 0x99080208, 0xFF7A45, 0xFFC24A, 0xFF4F8B, 0x7AE0FF)
    )

    private fun row(i: Int): IntArray = IntArray(23) { k ->
        val v = ROWS[i][k].toInt()
        if (k == DIM) v else v or 0xFF000000.toInt()
    }

    @Volatile private var cur: IntArray = row(0)

    fun t(i: Int): Int = cur[i]

    fun index(ctx: Context): Int = Cfg.prefs(ctx).getInt("skin", 0).coerceIn(0, ROWS.size - 1)

    /** Reads the saved theme. If the four classic colours were changed by hand, they override the matching tokens. */
    fun load(ctx: Context) {
        val p = Cfg.prefs(ctx)
        val r = row(index(ctx))
        fun pick(key: String, tok: Int) { if (p.contains(key)) r[tok] = p.getInt(key, r[tok]) or 0xFF000000.toInt() }
        pick("c_text", INK); pick("c_bar", FACE); pick("c_bg", PAPER); pick("c_accent", PINK)
        cur = r
    }

    /** Picks one of the nine themes (also sets the classic four colours the rest of the app uses). */
    fun apply(ctx: Context, idx: Int) {
        val r = row(idx.coerceIn(0, ROWS.size - 1))
        Cfg.prefs(ctx).edit().putInt("skin", idx).putInt("c_text", r[INK]).putInt("c_bar", r[FACE])
            .putInt("c_bg", r[PAPER]).putInt("c_accent", r[PINK]).apply()
        load(ctx)
    }
}
