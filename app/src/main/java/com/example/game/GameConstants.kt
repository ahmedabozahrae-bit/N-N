package com.example.game

import android.graphics.Color
import kotlin.math.max
import kotlin.math.min

object GameConstants {
    const val LOGICAL_W = 540f
    const val LOGICAL_H = 820f

    fun computeFolioMetrics(viewW: Float, viewH: Float): ViewportMetrics {
        val safeW = max(240f, viewW)
        val safeH = max(360f, viewH)
        val isNarrow = safeW / safeH < 0.72f
        val padX = if (isNarrow) 0f else min(44f, safeW * 0.04f)
        val padY = if (isNarrow) 0f else min(24f, safeH * 0.028f)

        val scale = if (isNarrow) {
            min(safeW / LOGICAL_W, safeH / LOGICAL_H)
        } else {
            min((safeW - padX * 2f) / LOGICAL_W, (safeH - padY * 2f) / LOGICAL_H)
        }

        val folioW = LOGICAL_W * scale
        val folioH = LOGICAL_H * scale
        val folioX = (safeW - folioW) * 0.5f
        val folioY = (safeH - folioH) * 0.5f

        return ViewportMetrics(safeW, safeH, folioX, folioY, folioW, folioH, scale)
    }

    const val ARENA_PAD_X = 24f
    const val ARENA_LEFT = ARENA_PAD_X
    const val ARENA_RIGHT = LOGICAL_W - ARENA_PAD_X
    const val ARENA_INNER_W = ARENA_RIGHT - ARENA_LEFT
    const val ARENA_TOP = 64f
    const val ARENA_BOTTOM = LOGICAL_H - 12f

    const val DANGER_LINE_Y = 644f

    const val CRESCENT_Y = 724f
    const val CRESCENT_HALF_W = 60f
    const val CRESCENT_DEPTH = 27f
    const val CRESCENT_MIN_X = ARENA_LEFT + CRESCENT_HALF_W + 4f
    const val CRESCENT_MAX_X = ARENA_RIGHT - CRESCENT_HALF_W - 4f
    const val CRESCENT_MAX_SPEED = 690f
    const val CRESCENT_ACCEL = 5400f
    const val CRESCENT_FRICTION = 4800f

    const val SNAP_BUFFER_WINDOW = 0.145f
    const val SNAP_ACTIVE_WINDOW = 0.135f
    const val SNAP_ANIM_DURATION = 0.24f
    const val SNAP_COOLDOWN = 0.19f
    const val CRADLE_MAX_DURATION = 0.68f

    const val NUQTA_RADIUS = 11.5f
    const val PHANTOM_RADIUS = 9.5f
    const val GRAVITY = 770f
    const val LAUNCH_SPEED = 1015f
    const val CUP_MIN_SPEED = 900f
    const val CUP_MAX_SPEED = 975f
    const val PERFECT_SPEED = 1110f
    const val MAX_ORB_SPEED = 1230f
    const val BLAZE_CHARGES = 3
    const val TRAIL_LENGTH = 22

    const val FAYD_DURATION = 8.0f
    const val FAYD_DROP_GAIN = 0.085f
    const val FAYD_TILE_GAIN = 0.022f
    const val FAYD_PERFECT_GAIN = 0.22f
    const val FAYD_PARRY_DRIP_GAIN = 0.18f

    const val MAX_LIVES = 3
    const val MAX_PARTICLES = 260
    const val MAX_INK_STAINS = 38
    const val HIGH_SCORE_LIMIT = 7

    const val PREFS_NAME = "nun_game_prefs_v1"
    const val KEY_SCORES = "nun_game_highscores_v1"
    const val KEY_MUTED = "nun_game_muted_v1"
    const val KEY_NAME = "nun_game_scribe_name_v1"
    const val KEY_SHOP = "nun_game_shop_v1"

    const val SECRET_UNLIMITED_CODE = "Asdf24680"

    fun getStagePointsReward(clearedWave: Int): Int = 90 + max(1, clearedWave) * 35

    object Palette {
        val lapisDeep = Color.parseColor("#0B1629")
        val lapisMid = Color.parseColor("#0F1F3A")
        val lapisRich = Color.parseColor("#162D52")
        val lapisInk = Color.parseColor("#0D1B30")
        val lapisTile = Color.parseColor("#1A3863")
        val lapisTileDark = Color.parseColor("#0E213E")

        val vellumBright = Color.parseColor("#F8F2E4")
        val vellumCenter = Color.parseColor("#F4EBD6")
        val vellumEdge = Color.parseColor("#E4D4B4")
        val vellumWarm = Color.parseColor("#F9EBD0")
        val sepiaLine = Color.parseColor("#7C5D32")
        val sepiaMuted = Color.parseColor("#6A5130")

        val goldBright = Color.parseColor("#FFE494")
        val goldLight = Color.parseColor("#F3C45D")
        val goldMid = Color.parseColor("#D49627")
        val goldDeep = Color.parseColor("#946110")

        val blazeWhite = Color.parseColor("#FFF8E0")
        val blazeCore = Color.parseColor("#FFD05B")
        val blazeFlame = Color.parseColor("#EA631D")

        val jadeBright = Color.parseColor("#2CA59A")
        val jadeMid = Color.parseColor("#177B72")
        val jadeDeep = Color.parseColor("#0D4B46")

        val crimsonBright = Color.parseColor("#E04740")
        val crimsonMid = Color.parseColor("#B12626")
        val crimsonDeep = Color.parseColor("#5C1116")

        val emeraldGhost = Color.parseColor("#34B59E")
        val emeraldGlow = Color.parseColor("#A5F2DF")
    }

    val HIJAZ_FREQS = floatArrayOf(
        293.66f, // D4
        311.13f, // Eb4
        369.99f, // F#4
        392.0f,  // G4
        440.0f,  // A4
        466.16f, // Bb4
        554.37f, // C#5
        587.33f, // D5
        622.25f, // Eb5
        739.99f, // F#5
        783.99f, // G5
        880.0f,  // A5
        932.33f, // Bb5
        1108.73f,// C#6
        1174.66f // D6
    )

    fun getRankTitle(score: Int): String = when {
        score >= 28000 -> "Grand Qalam"
        score >= 18000 -> "Master Illuminator"
        score >= 11000 -> "Royal Calligrapher"
        score >= 6000 -> "Gilded Scribe"
        score >= 2800 -> "Ink Artisan"
        score >= 1000 -> "Parchment Keeper"
        else -> "Initiate"
    }

    fun toRoman(num: Int): String {
        if (num <= 0 || num > 99) return num.toString()
        val pairs = listOf(
            50 to "L",
            40 to "XL",
            10 to "X",
            9 to "IX",
            5 to "V",
            4 to "IV",
            1 to "I"
        )
        var n = num
        val out = StringBuilder()
        for ((valNum, sym) in pairs) {
            while (n >= valNum) {
                out.append(sym)
                n -= valNum
            }
        }
        return out.toString()
    }
}
