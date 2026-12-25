package com.example.game

import android.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private data class BlueprintNode(
    val x: Float,
    val y: Float,
    var kind: TileKind
)

object WaveBuilder {
    private const val CX = GameConstants.LOGICAL_W * 0.5f
    private const val SAFE_MIN_X = GameConstants.ARENA_LEFT + 38f
    private const val SAFE_MAX_X = GameConstants.ARENA_RIGHT - 38f

    private fun radiusForKind(kind: TileKind): Float = when (kind) {
        TileKind.SHAMSA -> 24f
        TileKind.JADE -> 22f
        TileKind.CRIMSON -> 19f
        TileKind.INK -> 20f
    }

    fun getWaveDescentSpeed(wave: Int): Float = min(29f, 6.2f + (wave - 1) * 1.95f)

    fun getWaveSwayParams(wave: Int): Pair<Float, Float> {
        if (wave == 1) return 6f to 0.65f
        val amp = min(25f, 9f + (wave - 2) * 2.0f)
        val speed = min(1.5f, 0.72f + (wave - 2) * 0.08f)
        return amp to speed
    }

    private fun buildBlueprint(wave: Int): List<BlueprintNode> {
        val nodes = mutableListOf<BlueprintNode>()
        fun push(x: Float, y: Float, kind: TileKind) {
            nodes.add(BlueprintNode(x, y, kind))
        }

        fun pushMirror(x: Float, y: Float, kind: TileKind) {
            push(-x, y, kind)
            if (kotlin.math.abs(x) > 1f) push(x, y, kind)
        }

        val pattern = if (wave <= 15) wave else ((wave - 2) % 14) + 2
        val tier = max(0, floor((wave - 1) / 4f).toInt())

        when (pattern) {
            1 -> {
                push(0f, 192f, TileKind.SHAMSA)
                pushMirror(64f, 174f, TileKind.INK)
                pushMirror(54f, 118f, TileKind.INK)
                push(0f, 114f, TileKind.INK)
                pushMirror(126f, 134f, TileKind.INK)
                pushMirror(168f, 78f, TileKind.INK)
                pushMirror(112f, 66f, TileKind.SHAMSA)
                pushMirror(56f, 48f, TileKind.INK)
                push(0f, 42f, TileKind.JADE)
            }
            2 -> {
                push(0f, 42f, TileKind.SHAMSA)
                push(0f, 152f, TileKind.SHAMSA)
                pushMirror(56f, 70f, TileKind.INK)
                pushMirror(112f, 102f, TileKind.JADE)
                pushMirror(168f, 134f, TileKind.INK)
                pushMirror(56f, 128f, TileKind.INK)
                pushMirror(112f, 162f, TileKind.INK)
                pushMirror(56f, 192f, TileKind.INK)
                push(0f, 224f, TileKind.JADE)
            }
            3 -> {
                push(0f, 48f, TileKind.SHAMSA)
                pushMirror(56f, 56f, TileKind.JADE)
                pushMirror(114f, 74f, TileKind.INK)
                pushMirror(164f, 108f, TileKind.SHAMSA)
                pushMirror(170f, 168f, TileKind.INK)
                pushMirror(118f, 138f, TileKind.INK)
                pushMirror(64f, 126f, TileKind.CRIMSON)
                push(0f, 168f, TileKind.INK)
                pushMirror(62f, 194f, TileKind.INK)
                pushMirror(122f, 206f, TileKind.JADE)
            }
            4 -> {
                push(0f, 138f, TileKind.SHAMSA)
                val innerR = 66f
                for (i in 0 until 6) {
                    val a = (i / 6.0) * PI * 2.0 + PI / 6.0
                    val kind = if (i % 2 == 0) TileKind.INK else TileKind.JADE
                    push((cos(a) * innerR).toFloat(), (138f + sin(a) * innerR).toFloat(), kind)
                }
                val outerR = 136f
                for (i in 0 until 8) {
                    val a = (i / 8.0) * PI * 2.0
                    val kind = when {
                        i == 0 || i == 4 -> TileKind.SHAMSA
                        i == 2 || i == 6 -> TileKind.CRIMSON
                        else -> TileKind.INK
                    }
                    push((cos(a) * outerR).toFloat(), (138f + sin(a) * outerR * 0.78).toFloat(), kind)
                }
            }
            5 -> {
                push(0f, 62f, TileKind.SHAMSA)
                push(0f, 132f, TileKind.JADE)
                push(0f, 202f, TileKind.INK)
                for (side in listOf(-1f, 1f)) {
                    val bx = side * 124f
                    push(bx, 48f, TileKind.JADE)
                    push(bx - 42f * side, 94f, TileKind.INK)
                    push(bx + 42f * side, 94f, TileKind.INK)
                    push(bx, 118f, TileKind.SHAMSA)
                    push(bx - 42f * side, 152f, TileKind.CRIMSON)
                    push(bx + 42f * side, 152f, TileKind.INK)
                    push(bx, 196f, TileKind.JADE)
                    push(bx + 42f * side, 212f, TileKind.INK)
                }
            }
            6 -> {
                push(0f, 136f, TileKind.SHAMSA)
                for (step in 1..3) {
                    val dx = step * 55f
                    val dy = step * 36f
                    val topKind = when (step) {
                        2 -> TileKind.JADE
                        3 -> TileKind.SHAMSA
                        else -> TileKind.INK
                    }
                    val botKind = when (step) {
                        1 -> TileKind.CRIMSON
                        2 -> TileKind.JADE
                        else -> TileKind.INK
                    }
                    pushMirror(dx, 136f - dy, topKind)
                    pushMirror(dx, 136f + dy, botKind)
                }
                push(0f, 44f, TileKind.JADE)
                pushMirror(110f, 46f, TileKind.INK)
                push(0f, 228f, TileKind.SHAMSA)
            }
            7 -> {
                push(0f, 40f, TileKind.SHAMSA)
                pushMirror(62f, 40f, TileKind.CRIMSON)
                pushMirror(126f, 54f, TileKind.JADE)
                pushMirror(180f, 92f, TileKind.SHAMSA)
                pushMirror(124f, 116f, TileKind.INK)
                pushMirror(62f, 102f, TileKind.JADE)
                push(0f, 110f, TileKind.INK)
                pushMirror(92f, 168f, TileKind.CRIMSON)
                pushMirror(154f, 174f, TileKind.INK)
                pushMirror(36f, 174f, TileKind.INK)
                push(0f, 226f, TileKind.SHAMSA)
                pushMirror(118f, 228f, TileKind.JADE)
            }
            8 -> {
                // Twin Crescents (الهلالان): opposing arcs cradling a Shamsa core
                push(0f, 134f, TileKind.SHAMSA)
                push(0f, 50f, TileKind.JADE)
                push(0f, 218f, TileKind.JADE)
                pushMirror(82f, 48f, TileKind.CRIMSON)
                pushMirror(136f, 76f, TileKind.INK)
                pushMirror(170f, 134f, TileKind.SHAMSA)
                pushMirror(136f, 192f, TileKind.INK)
                pushMirror(82f, 220f, TileKind.CRIMSON)
                pushMirror(66f, 104f, TileKind.INK)
                pushMirror(66f, 164f, TileKind.INK)
                pushMirror(118f, 134f, TileKind.JADE)
            }
            9 -> {
                // Royal Minbar Steps (المنبر الملكي): tiered pyramid with armored shields
                push(0f, 44f, TileKind.SHAMSA)
                pushMirror(58f, 74f, TileKind.SHAMSA)
                push(0f, 98f, TileKind.CRIMSON)
                pushMirror(114f, 104f, TileKind.JADE)
                pushMirror(56f, 140f, TileKind.JADE)
                pushMirror(168f, 140f, TileKind.INK)
                push(0f, 168f, TileKind.INK)
                pushMirror(112f, 184f, TileKind.CRIMSON)
                pushMirror(56f, 216f, TileKind.INK)
                pushMirror(166f, 218f, TileKind.JADE)
                push(0f, 232f, TileKind.SHAMSA)
            }
            10 -> {
                // Astral Astrolabe (أسطرلاب الفلك): concentric planetary rings
                push(0f, 134f, TileKind.SHAMSA)
                val innerR = 62f
                for (i in 0 until 6) {
                    val a = (i / 6.0) * PI * 2.0
                    val kind = if (i % 2 == 0) TileKind.JADE else TileKind.CRIMSON
                    push((cos(a) * innerR).toFloat(), (134f + sin(a) * innerR * 0.92f).toFloat(), kind)
                }
                val outerR = 148f
                for (i in 0 until 10) {
                    val a = (i / 10.0) * PI * 2.0 + PI / 10.0
                    val kind = when {
                        i == 1 || i == 6 -> TileKind.SHAMSA
                        i == 3 || i == 8 -> TileKind.JADE
                        else -> TileKind.INK
                    }
                    push((cos(a) * outerR).toFloat(), (134f + sin(a) * outerR * 0.64f).toFloat(), kind)
                }
            }
            11 -> {
                // Twin Pillars & Gate (البوابتان): rebound corridors into crown Shamsas
                push(0f, 44f, TileKind.SHAMSA)
                pushMirror(120f, 44f, TileKind.SHAMSA)
                pushMirror(58f, 66f, TileKind.INK)
                pushMirror(174f, 74f, TileKind.JADE)
                pushMirror(58f, 120f, TileKind.JADE)
                pushMirror(174f, 126f, TileKind.CRIMSON)
                push(0f, 128f, TileKind.CRIMSON)
                pushMirror(58f, 174f, TileKind.INK)
                pushMirror(174f, 178f, TileKind.INK)
                pushMirror(116f, 198f, TileKind.JADE)
                push(0f, 224f, TileKind.INK)
                pushMirror(58f, 228f, TileKind.CRIMSON)
            }
            12 -> {
                // Crimson Lotus (زهرة النار): radiating 8-petal fiery blossom
                push(0f, 128f, TileKind.SHAMSA)
                pushMirror(54f, 66f, TileKind.SHAMSA)
                for (i in 0 until 8) {
                    val a = (i / 8.0) * PI * 2.0 + PI / 8.0
                    val r1 = 76f
                    val kind1 = if (i % 2 == 0) TileKind.CRIMSON else TileKind.INK
                    push((cos(a) * r1).toFloat(), (128f + sin(a) * r1 * 0.85f).toFloat(), kind1)
                    val r2 = 148f
                    val kind2 = if (i % 2 == 0) TileKind.JADE else TileKind.INK
                    push((cos(a) * r2).toFloat(), (128f + sin(a) * r2 * 0.66f).toFloat(), kind2)
                }
                push(0f, 228f, TileKind.JADE)
            }
            13 -> {
                // Labyrinth of Qalam (متاهة القلم): offset interlocking chevron vaults
                push(0f, 42f, TileKind.SHAMSA)
                pushMirror(62f, 44f, TileKind.JADE)
                pushMirror(124f, 60f, TileKind.CRIMSON)
                pushMirror(176f, 84f, TileKind.INK)
                pushMirror(94f, 108f, TileKind.SHAMSA)
                push(0f, 104f, TileKind.INK)
                pushMirror(154f, 146f, TileKind.JADE)
                pushMirror(56f, 156f, TileKind.CRIMSON)
                push(0f, 196f, TileKind.SHAMSA)
                pushMirror(110f, 206f, TileKind.INK)
                pushMirror(172f, 224f, TileKind.JADE)
                pushMirror(54f, 232f, TileKind.INK)
            }
            14 -> {
                // Sultan's Crown (تاج السلطان): jeweled grand arch above Jade breastwork
                push(0f, 40f, TileKind.SHAMSA)
                pushMirror(92f, 46f, TileKind.SHAMSA)
                pushMirror(172f, 64f, TileKind.CRIMSON)
                pushMirror(46f, 82f, TileKind.CRIMSON)
                pushMirror(134f, 94f, TileKind.INK)
                push(0f, 120f, TileKind.JADE)
                pushMirror(82f, 134f, TileKind.JADE)
                pushMirror(166f, 144f, TileKind.JADE)
                pushMirror(44f, 178f, TileKind.INK)
                pushMirror(124f, 192f, TileKind.CRIMSON)
                push(0f, 228f, TileKind.SHAMSA)
                pushMirror(76f, 228f, TileKind.INK)
            }
            else -> {
                // Grand Citadel (القلعة العظمى): symmetrical boss mandala fortress
                push(0f, 42f, TileKind.SHAMSA)
                pushMirror(64f, 42f, TileKind.JADE)
                pushMirror(126f, 52f, TileKind.CRIMSON)
                pushMirror(178f, 84f, TileKind.SHAMSA)
                push(0f, 98f, TileKind.CRIMSON)
                pushMirror(60f, 106f, TileKind.INK)
                pushMirror(120f, 120f, TileKind.JADE)
                pushMirror(176f, 152f, TileKind.INK)
                push(0f, 156f, TileKind.SHAMSA)
                pushMirror(62f, 172f, TileKind.JADE)
                pushMirror(122f, 194f, TileKind.CRIMSON)
                pushMirror(38f, 224f, TileKind.INK)
                pushMirror(172f, 226f, TileKind.JADE)
                push(0f, 234f, TileKind.INK)
            }
        }

        if (tier >= 2) {
            var jadePromotes = min(4, tier)
            var i = 0
            while (i < nodes.size && jadePromotes > 0) {
                if (nodes[i].kind == TileKind.INK && (i + wave) % 3 == 0) {
                    nodes[i].kind = TileKind.JADE
                    jadePromotes--
                }
                i++
            }
        }
        if (tier >= 3) {
            var crimsonPromotes = min(2, tier - 2)
            var i = nodes.lastIndex
            while (i >= 0 && crimsonPromotes > 0) {
                if (nodes[i].kind == TileKind.INK && (i + wave) % 4 == 0) {
                    nodes[i].kind = TileKind.CRIMSON
                    crimsonPromotes--
                }
                i--
            }
        }

        return nodes
    }

    fun spawnWaveTiles(wave: Int, nextId: () -> Int): MutableList<Tile> {
        val blueprint = buildBlueprint(wave)
        val startY = GameConstants.ARENA_TOP + 34f
        val tiles = mutableListOf<Tile>()

        for (i in blueprint.indices) {
            val bp = blueprint[i]
            val baseX = max(SAFE_MIN_X, min(SAFE_MAX_X, CX + bp.x))
            val y = startY + bp.y
            val radius = radiusForKind(bp.kind)
            val maxHp = if (bp.kind == TileKind.JADE) 2 else 1

            val distFromCenter = kotlin.math.abs(baseX - CX) / 210f + bp.y / 380f
            val baseDripInterval = max(4.4f, 8.2f - wave * 0.42f)

            tiles.add(
                Tile(
                    id = nextId(),
                    kind = bp.kind,
                    baseX = baseX,
                    x = baseX,
                    y = y,
                    radius = radius,
                    hp = maxHp,
                    maxHp = maxHp,
                    angle = if (bp.kind == TileKind.JADE) (PI * 0.25).toFloat() else ((i * 0.35) % (PI * 2)).toFloat(),
                    spinSpeed = when (bp.kind) {
                        TileKind.SHAMSA -> 0.42f
                        TileKind.CRIMSON -> if (i % 2 == 0) 0.55f else -0.55f
                        else -> 0f
                    },
                    bobPhase = i * 0.55f,
                    bobAmp = if (bp.kind == TileKind.SHAMSA) 3.2f else 2.0f,
                    hitFlash = 0f,
                    scale = 0.01f,
                    spawnDelay = distFromCenter * 0.16f,
                    dripTimer = baseDripInterval * (0.65f + ((i * 0.37f) % 0.85f)),
                    telegraph = 0f,
                    crackSeed = ((i * 1.618 + wave * 0.73) % (PI * 2)).toFloat(),
                    enteringOffset = -58f
                )
            )
        }
        return tiles
    }
}

fun parseCssColor(str: String): Int {
    val s = str.trim()
    if (s.startsWith("#")) {
        return Color.parseColor(s)
    }
    if (s.startsWith("rgba(") || s.startsWith("rgb(")) {
        val inner = s.substringAfter("(").substringBeforeLast(")")
        val parts = inner.split(",").map { it.trim().toFloat() }
        val r = parts[0].toInt().coerceIn(0, 255)
        val g = parts[1].toInt().coerceIn(0, 255)
        val b = parts[2].toInt().coerceIn(0, 255)
        val a = if (parts.size >= 4) (parts[3] * 255f).toInt().coerceIn(0, 255) else 255
        return Color.argb(a, r, g, b)
    }
    return Color.WHITE
}

fun rgbAlpha(rgbTriplet: String, alpha: Float): Int {
    val parts = rgbTriplet.split(",").map { it.trim().toInt() }
    val a = (alpha.coerceIn(0f, 1f) * 255f).toInt()
    return Color.argb(a, parts[0], parts[1], parts[2])
}
