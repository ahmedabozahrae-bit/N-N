package com.example.game

import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class CrescentDrawOpts(
    val halfW: Float,
    val depth: Float,
    val squash: Float,
    val fillFrac: Float,
    val wavePhase: Float,
    val ready: Boolean,
    val faydActive: Boolean,
    val flash: Float,
    val hurtFlash: Float,
    val time: Float,
    val def: CrescentDef
)

private data class StarSeed(
    val x: Float,
    val y: Float,
    val r: Float,
    val phase: Float,
    val hue: Float
)

object CosmeticsRenderer {
    private val STAR_FIELD: List<StarSeed> = buildList {
        var s = 918273L
        fun rand(): Float {
            s = (s * 16807L) % 2147483647L
            return (s - 1L).toFloat() / 2147483646f
        }
        for (i in 0 until 68) {
            add(
                StarSeed(
                    x = rand(),
                    y = rand(),
                    r = 0.7f + rand() * 1.9f,
                    phase = rand() * (PI * 2.0).toFloat(),
                    hue = rand()
                )
            )
        }
    }

    private val AURORA_DOTS = arrayOf(
        floatArrayOf(-0.58f, 0.42f),
        floatArrayOf(-0.26f, 0.86f),
        floatArrayOf(0.08f, 0.96f),
        floatArrayOf(0.42f, 0.74f),
        floatArrayOf(0.68f, 0.32f)
    )

    private val SQRT2 = sqrt(2.0).toFloat()

    // Reusable scratch objects (called only on main render thread)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()
    private val clipPath = Path()
    private val rectF = RectF()
    private val arcRectF = RectF()

    fun traceRoundRectPath(out: Path, x: Float, y: Float, w: Float, h: Float, r: Float) {
        val rad = min(r, min(w * 0.5f, h * 0.5f)).coerceAtLeast(0f)
        out.reset()
        rectF.set(x, y, x + w, y + h)
        out.addRoundRect(rectF, rad, rad, Path.Direction.CW)
    }

    fun drawOctagram(
        canvas: Canvas,
        x: Float,
        y: Float,
        radius: Float,
        rotationRad: Float,
        strokeColor: Int,
        strokeWidth: Float
    ) {
        val side = radius * SQRT2
        val half = side * 0.5f
        strokePaint.shader = null
        strokePaint.pathEffect = null
        strokePaint.color = strokeColor
        strokePaint.strokeWidth = strokeWidth
        strokePaint.strokeCap = Paint.Cap.BUTT
        strokePaint.strokeJoin = Paint.Join.MITER

        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(Math.toDegrees(rotationRad.toDouble()).toFloat())
        canvas.drawRect(-half, -half, half, half, strokePaint)
        canvas.rotate(45f)
        canvas.drawRect(-half, -half, half, half, strokePaint)
        canvas.restore()
    }

    fun traceCrescentSilhouette(
        out: Path,
        halfW: Float,
        depth: Float,
        squash: Float
    ) {
        val w = halfW * (1f + squash * 0.085f)
        val d = depth * (1f + squash * 0.26f)
        val snapLift = if (squash < 0f) -squash * 12f else 0f

        out.reset()
        out.moveTo(-w * 1.01f, -d * 0.96f - snapLift * 0.45f)
        out.cubicTo(
            -w * 1.12f,
            d * 0.42f,
            -w * 0.56f,
            d * 1.24f,
            -w * 0.02f,
            d * 1.24f - snapLift * 0.65f
        )
        out.cubicTo(
            w * 0.58f,
            d * 1.24f,
            w * 1.09f,
            d * 0.46f,
            w * 0.99f,
            -d * 0.84f - snapLift * 0.4f
        )
        out.lineTo(w * 0.86f, -d * 0.56f - snapLift * 0.4f)
        out.cubicTo(
            w * 0.84f,
            d * 0.24f,
            w * 0.42f,
            d * 0.68f,
            -w * 0.01f,
            d * 0.68f - snapLift * 0.82f
        )
        out.cubicTo(
            -w * 0.46f,
            d * 0.68f,
            -w * 0.88f,
            d * 0.18f,
            -w * 0.88f,
            -d * 0.68f - snapLift * 0.45f
        )
        out.quadTo(
            -w * 0.9f,
            -d * 0.84f - snapLift * 0.45f,
            -w * 1.01f,
            -d * 0.96f - snapLift * 0.45f
        )
        out.close()
    }

    fun drawThemedBackgroundSurface(
        canvas: Canvas,
        w: Float,
        h: Float,
        bg: BackgroundDef,
        time: Float,
        heat: Float,
        fayd: Float,
        paperShader: BitmapShader?
    ) {
        val centerCol = if (fayd > 0f) bg.folioFaydCenter else bg.folioCenter
        val outerR = max(1f, max(w, h) * 0.78f)
        shaderPaint.alpha = 255
        shaderPaint.shader = RadialGradient(
            w * 0.5f,
            h * 0.36f,
            outerR,
            intArrayOf(centerCol, bg.folioMid, bg.folioEdge),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, shaderPaint)

        // Special atmospheric washes for sunset, galaxy, frost
        when (bg.motif) {
            BackgroundMotif.SUNSET -> {
                shaderPaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.argb(148, 18, 10, 42),
                        Color.argb(71, 130, 36, 78),
                        Color.argb(97, 234, 114, 42),
                        Color.argb(107, 251, 191, 36)
                    ),
                    floatArrayOf(0f, 0.52f, 0.84f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, shaderPaint)
            }
            BackgroundMotif.GALAXY -> {
                shaderPaint.shader = RadialGradient(
                    w * 0.26f, h * 0.28f, max(8f, w * 0.62f),
                    intArrayOf(Color.argb(87, 168, 85, 247), Color.argb(36, 91, 33, 182), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, shaderPaint)

                shaderPaint.shader = RadialGradient(
                    w * 0.78f, h * 0.64f, max(8f, w * 0.58f),
                    intArrayOf(Color.argb(66, 34, 211, 238), Color.argb(28, 37, 99, 235), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, shaderPaint)

                shaderPaint.shader = RadialGradient(
                    w * 0.5f, h * 0.46f, max(8f, w * 0.45f),
                    intArrayOf(Color.argb(41, 250, 204, 21), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, shaderPaint)
            }
            BackgroundMotif.FROST -> {
                for (b in 0 until 2) {
                    val yBase = h * (0.2f + b * 0.12f)
                    val topY = yBase - h * 0.08f
                    val botY = yBase + h * 0.14f
                    val midCol = if (b == 0) Color.argb(48, 52, 211, 153) else Color.argb(51, 125, 211, 252)
                    shaderPaint.shader = LinearGradient(
                        0f, topY, 0f, botY,
                        intArrayOf(Color.argb(0, 56, 189, 248), midCol, Color.argb(0, 56, 189, 248)),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    path.reset()
                    path.moveTo(0f, yBase)
                    for (i in 0..8) {
                        val u = i / 8f
                        val py = yBase + sin(u * PI.toFloat() * 2.5f + time * 0.6f + b * 2f) * (h * 0.04f)
                        path.lineTo(u * w, py)
                    }
                    path.lineTo(w, yBase + h * 0.16f)
                    path.lineTo(0f, yBase + h * 0.16f)
                    path.close()
                    canvas.drawPath(path, shaderPaint)
                }
            }
            BackgroundMotif.PHOENIX_SOLAR -> {
                shaderPaint.shader = RadialGradient(
                    w * 0.5f, h * 0.56f, max(8f, max(w, h) * 0.62f),
                    intArrayOf(
                        Color.argb(122, 251, 146, 60),
                        Color.argb(66, 220, 38, 38),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, shaderPaint)
            }
            BackgroundMotif.NILE_PYRAMID -> {
                shaderPaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.argb(128, 12, 26, 72),
                        Color.argb(72, 29, 78, 216),
                        Color.argb(96, 234, 179, 8)
                    ),
                    floatArrayOf(0f, 0.62f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, shaderPaint)
            }
            BackgroundMotif.VOID_RIFT -> {
                shaderPaint.shader = RadialGradient(
                    w * 0.5f, h * 0.48f, max(8f, w * 0.64f),
                    intArrayOf(
                        Color.argb(118, 168, 85, 247),
                        Color.argb(64, 34, 211, 238),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.54f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, shaderPaint)
            }
            BackgroundMotif.STORM_CITADEL -> {
                val pulse = 0.65f + 0.35f * sin(time * 3.4f)
                shaderPaint.shader = RadialGradient(
                    w * 0.5f, h * 0.3f, max(8f, max(w, h) * 0.68f),
                    intArrayOf(
                        Color.argb((98f * pulse).toInt().coerceIn(0, 255), 56, 189, 248),
                        Color.argb(56, 79, 70, 229),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, shaderPaint)
            }
            BackgroundMotif.CELESTIAL_PALACE -> {
                for (b in 0 until 2) {
                    val yBase = h * (0.18f + b * 0.14f)
                    val topY = yBase - h * 0.1f
                    val botY = yBase + h * 0.16f
                    val midCol = if (b == 0) Color.argb(64, 103, 232, 249) else Color.argb(58, 253, 224, 71)
                    shaderPaint.shader = LinearGradient(
                        0f, topY, 0f, botY,
                        intArrayOf(Color.TRANSPARENT, midCol, Color.TRANSPARENT),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    path.reset()
                    path.moveTo(0f, yBase)
                    for (i in 0..8) {
                        val u = i / 8f
                        val py = yBase + sin(u * PI.toFloat() * 2.2f + time * 0.85f + b * 1.8f) * (h * 0.045f)
                        path.lineTo(u * w, py)
                    }
                    path.lineTo(w, yBase + h * 0.18f)
                    path.lineTo(0f, yBase + h * 0.18f)
                    path.close()
                    canvas.drawPath(path, shaderPaint)
                }
            }
            else -> Unit
        }

        // Diagonal lighting beam
        shaderPaint.shader = LinearGradient(
            0f, 0f, w * 0.9f, h * 0.85f,
            intArrayOf(bg.beamTop, bg.beamMid, bg.beamBottom),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, shaderPaint)

        // Rising warm aura during combo streaks or FAYD overflow
        if (heat > 0.01f || fayd > 0f) {
            val auraAlpha = (heat * 0.13f + fayd * 0.2f).coerceIn(0f, 1f)
            shaderPaint.shader = LinearGradient(
                0f, h, 0f, h * 0.3f,
                intArrayOf(rgbAlpha(bg.aimOuterRgb, auraAlpha), rgbAlpha(bg.aimOuterRgb, 0f)),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, shaderPaint)
        }

        // Soft cached organic paper tooth grain scaled per theme
        if (paperShader != null && bg.paperGrainAlpha > 0.02f) {
            paperPaint.shader = paperShader
            paperPaint.alpha = (bg.paperGrainAlpha * 255f).toInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, w, h, paperPaint)
        }

        drawThemeMotif(canvas, w, h, bg, time, fayd > 0f)
    }

    private fun drawThemeMotif(
        canvas: Canvas,
        w: Float,
        h: Float,
        bg: BackgroundDef,
        time: Float,
        faydActive: Boolean
    ) {
        val cx = w * 0.5f
        val cy = h * 0.48f
        val minD = min(w, h)
        val alpha = bg.watermarkAlpha * (if (faydActive) 1.48f else 1f)
        val spin = if (faydActive) 0.17f else 0.032f

        fillPaint.shader = null
        strokePaint.shader = null
        strokePaint.pathEffect = null

        if (bg.motif == BackgroundMotif.STARS ||
            bg.motif == BackgroundMotif.GALAXY ||
            bg.motif == BackgroundMotif.SUNSET ||
            bg.motif == BackgroundMotif.NILE_PYRAMID ||
            bg.motif == BackgroundMotif.VOID_RIFT ||
            bg.motif == BackgroundMotif.CELESTIAL_PALACE
        ) {
            val count = if (bg.motif == BackgroundMotif.SUNSET || bg.motif == BackgroundMotif.NILE_PYRAMID) 36 else STAR_FIELD.size
            val maxY = when (bg.motif) {
                BackgroundMotif.SUNSET -> 0.56f
                BackgroundMotif.NILE_PYRAMID -> 0.7f
                else -> 0.98f
            }
            for (i in 0 until count) {
                val st = STAR_FIELD[i]
                if (st.y > maxY) continue
                val tw = 0.35f + 0.65f * sin(time * (1.8f + st.hue * 2.2f) + st.phase)
                val px = st.x * w
                val py = st.y * h
                val rad = max(0.45f, st.r * (minD / 540f) * (if (bg.motif == BackgroundMotif.GALAXY || bg.motif == BackgroundMotif.CELESTIAL_PALACE) 1.18f else 0.98f))
                val a = (tw * (if (bg.motif == BackgroundMotif.GALAXY || bg.motif == BackgroundMotif.CELESTIAL_PALACE) 0.88f else 0.72f) * 255f).toInt().coerceIn(0, 255)
                fillPaint.color = when {
                    bg.motif == BackgroundMotif.VOID_RIFT && st.hue > 0.6f -> Color.argb(a, 232, 121, 249)
                    (bg.motif == BackgroundMotif.GALAXY || bg.motif == BackgroundMotif.CELESTIAL_PALACE) && st.hue > 0.74f -> Color.argb(a, 103, 232, 249)
                    st.hue > 0.45f -> Color.argb(a, 255, 246, 216)
                    else -> Color.argb(a, 253, 230, 138)
                }
                canvas.drawCircle(px, py, rad, fillPaint)
            }
        }

        when (bg.motif) {
            BackgroundMotif.DUNES -> {
                val layers = arrayOf(
                    floatArrayOf(0.72f, 0.045f, 1.5f, 0f, 180f, 96f, 32f, 0.14f),
                    floatArrayOf(0.81f, 0.038f, 2.1f, 1.8f, 154f, 72f, 20f, 0.18f),
                    floatArrayOf(0.90f, 0.030f, 1.8f, 3.4f, 120f, 48f, 14f, 0.22f)
                )
                for (l in layers) {
                    fillPaint.color = Color.argb((l[7] * 255f).toInt(), l[4].toInt(), l[5].toInt(), l[6].toInt())
                    path.reset()
                    path.moveTo(0f, h)
                    for (i in 0..16) {
                        val u = i / 16f
                        val py = h * l[0] + sin(u * PI.toFloat() * l[2] + l[3]) * (h * l[1])
                        path.lineTo(u * w, py)
                    }
                    path.lineTo(w, h)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                }
                val sunR = max(6f, minD * 0.28f)
                shaderPaint.shader = RadialGradient(
                    cx, h * 0.27f, sunR,
                    intArrayOf(Color.argb(143, 255, 250, 224), Color.argb(46, 251, 191, 36), Color.argb(0, 251, 191, 36)),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, h * 0.27f, sunR, shaderPaint)
            }
            BackgroundMotif.SUNSET -> {
                val sunY = h * 0.74f
                val sunR = max(6f, minD * 0.34f)
                shaderPaint.shader = RadialGradient(
                    cx, sunY, sunR,
                    intArrayOf(Color.argb(158, 255, 244, 196), Color.argb(77, 251, 146, 60), Color.argb(0, 251, 146, 60)),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, sunY, sunR, shaderPaint)

                strokePaint.color = rgbAlpha(bg.watermarkRgb, alpha * 1.4f)
                strokePaint.strokeWidth = max(0.8f, minD / 420f)
                path.reset()
                path.moveTo(w * 0.2f, h * 0.95f)
                path.lineTo(w * 0.2f, h * 0.52f)
                path.quadTo(w * 0.2f, h * 0.22f, cx, h * 0.14f)
                path.quadTo(w * 0.8f, h * 0.22f, w * 0.8f, h * 0.52f)
                path.lineTo(w * 0.8f, h * 0.95f)
                canvas.drawPath(path, strokePaint)
            }
            BackgroundMotif.FORGE -> {
                shaderPaint.shader = LinearGradient(
                    0f, h, 0f, h * 0.45f,
                    intArrayOf(Color.argb(97, 239, 68, 68), Color.argb(36, 249, 115, 22), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, shaderPaint)

                strokePaint.color = Color.argb((alpha * 1.15f * 255f).toInt().coerceIn(0, 255), 251, 146, 60)
                strokePaint.strokeWidth = max(0.8f, minD / 440f)
                for (i in 0 until 6) {
                    val rx = w * (0.14f + i * 0.145f)
                    path.reset()
                    path.moveTo(rx, h)
                    path.lineTo(rx + (if (i % 2 == 0) -18f else 18f) * (minD / 540f), h * 0.82f)
                    path.lineTo(rx + (if (i % 2 == 0) 10f else -14f) * (minD / 540f), h * 0.68f)
                    canvas.drawPath(path, strokePaint)
                }
            }
            BackgroundMotif.CYBER -> {
                strokePaint.color = Color.argb((alpha * 0.72f * 255f).toInt().coerceIn(0, 255), 34, 211, 238)
                strokePaint.strokeWidth = max(0.5f, minD / 620f)
                val step = max(14f, minD * 0.11f)
                var x = cx % step
                while (x < w) {
                    canvas.drawLine(x, 0f, x, h, strokePaint)
                    x += step
                }
                val scrollY = (time * 18f * (minD / 540f)) % step
                var y = scrollY
                while (y < h) {
                    canvas.drawLine(0f, y, w, y, strokePaint)
                    y += step
                }
                strokePaint.color = Color.argb((alpha * 0.85f * 255f).toInt().coerceIn(0, 255), 232, 121, 249)
                canvas.drawCircle(cx, cy, minD * 0.37f, strokePaint)
            }
            BackgroundMotif.OASIS -> {
                strokePaint.strokeWidth = max(0.8f, minD / 440f)
                val maxR = minD * 0.55f
                for (i in 0 until 5) {
                    val r = ((i * 0.11f + time * 0.018f) % 0.55f) * minD
                    val a = ((1f - r / maxR) * 0.9f * alpha * 255f).toInt().coerceIn(0, 255)
                    strokePaint.color = Color.argb(a, 94, 234, 212)
                    rectF.set(cx - r * 1.15f, cy - r * 0.86f, cx + r * 1.15f, cy + r * 0.86f)
                    canvas.drawOval(rectF, strokePaint)
                }
            }
            BackgroundMotif.GARDEN -> {
                strokePaint.color = rgbAlpha(bg.watermarkRgb, alpha * 1.3f)
                strokePaint.strokeWidth = max(0.8f, minD / 440f)
                val archW = w * 0.74f
                val left = cx - archW * 0.5f
                path.reset()
                path.moveTo(left, h * 0.94f)
                path.lineTo(left, h * 0.36f)
                path.cubicTo(left, h * 0.18f, cx - archW * 0.16f, h * 0.16f, cx, h * 0.1f)
                path.cubicTo(cx + archW * 0.16f, h * 0.16f, left + archW, h * 0.18f, left + archW, h * 0.36f)
                path.lineTo(left + archW, h * 0.94f)
                canvas.drawPath(path, strokePaint)
            }
            BackgroundMotif.PHOENIX_SOLAR -> {
                // Rising solar flame particles & sunburst core
                val sunR = max(6f, minD * 0.36f)
                shaderPaint.shader = RadialGradient(
                    cx, h * 0.66f, sunR,
                    intArrayOf(Color.argb(132, 254, 240, 138), Color.argb(56, 249, 115, 22), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, h * 0.66f, sunR, shaderPaint)
                for (i in 0 until 14) {
                    val u = ((i * 0.137f + time * 0.16f) % 1f)
                    val ex = w * (0.08f + ((i * 0.19f) % 0.84f)) + sin(time * 2.2f + i) * 10f
                    val ey = h * (1f - u)
                    val ea = ((1f - u) * 0.65f * 255f).toInt().coerceIn(0, 255)
                    fillPaint.color = Color.argb(ea, 253, 224, 71)
                    canvas.drawCircle(ex, ey, max(0.8f, (1.2f + (i % 3) * 0.6f) * (minD / 540f)), fillPaint)
                }
            }
            BackgroundMotif.NILE_PYRAMID -> {
                // Silhouetted gilded desert pyramids at lower horizon
                fillPaint.color = Color.argb(68, 12, 20, 48)
                path.reset()
                path.moveTo(w * 0.04f, h * 0.94f)
                path.lineTo(w * 0.32f, h * 0.66f)
                path.lineTo(w * 0.62f, h * 0.94f)
                path.close()
                canvas.drawPath(path, fillPaint)

                path.reset()
                path.moveTo(w * 0.44f, h * 0.94f)
                path.lineTo(w * 0.72f, h * 0.69f)
                path.lineTo(w * 0.97f, h * 0.94f)
                path.close()
                canvas.drawPath(path, fillPaint)

                strokePaint.color = Color.argb((alpha * 1.45f * 255f).toInt().coerceIn(0, 255), 250, 204, 21)
                strokePaint.strokeWidth = max(0.75f, minD / 460f)
                canvas.drawLine(w * 0.04f, h * 0.94f, w * 0.32f, h * 0.66f, strokePaint)
                canvas.drawLine(w * 0.32f, h * 0.66f, w * 0.62f, h * 0.94f, strokePaint)
                canvas.drawLine(w * 0.44f, h * 0.94f, w * 0.72f, h * 0.69f, strokePaint)
                canvas.drawLine(w * 0.72f, h * 0.69f, w * 0.97f, h * 0.94f, strokePaint)
            }
            BackgroundMotif.VOID_RIFT -> {
                val coreR = max(6f, minD * 0.2f)
                fillPaint.color = Color.argb(148, 4, 1, 12)
                canvas.drawCircle(cx, cy, coreR * 0.62f, fillPaint)
                strokePaint.color = Color.argb(166, 232, 121, 249)
                strokePaint.strokeWidth = max(1f, minD / 360f)
                canvas.drawCircle(cx, cy, coreR * 0.64f, strokePaint)
            }
            BackgroundMotif.STORM_CITADEL -> {
                val flashA = (0.35f + 0.65f * max(0f, sin(time * 4.5f))) * alpha * 1.6f
                strokePaint.color = Color.argb((flashA * 255f).toInt().coerceIn(0, 255), 186, 230, 253)
                strokePaint.strokeWidth = max(0.8f, minD / 420f)
                for (b in 0 until 2) {
                    val sx = w * (if (b == 0) 0.22f else 0.78f)
                    val dir = if (b == 0) 1f else -1f
                    path.reset()
                    path.moveTo(sx, h * 0.06f)
                    path.lineTo(sx + dir * w * 0.08f, h * 0.24f)
                    path.lineTo(sx - dir * w * 0.04f, h * 0.38f)
                    path.lineTo(sx + dir * w * 0.06f, h * 0.56f)
                    canvas.drawPath(path, strokePaint)
                }
            }
            BackgroundMotif.CELESTIAL_PALACE -> {
                strokePaint.color = rgbAlpha(bg.watermarkRgb, alpha * 1.15f)
                strokePaint.strokeWidth = max(0.8f, minD / 430f)
                val archW = w * 0.8f
                val left = cx - archW * 0.5f
                path.reset()
                path.moveTo(left, h * 0.94f)
                path.lineTo(left, h * 0.34f)
                path.cubicTo(left, h * 0.16f, cx - archW * 0.18f, h * 0.13f, cx, h * 0.08f)
                path.cubicTo(cx + archW * 0.18f, h * 0.13f, left + archW, h * 0.16f, left + archW, h * 0.34f)
                path.lineTo(left + archW, h * 0.94f)
                canvas.drawPath(path, strokePaint)
            }
            else -> Unit
        }

        // Central rotating geometric rosette
        canvas.save()
        canvas.translate(cx, cy)
        val strokeCol = rgbAlpha(bg.watermarkRgb, alpha)
        val lw = max(0.7f, (minD / 540f) * 1.15f)
        strokePaint.color = strokeCol
        strokePaint.strokeWidth = lw

        val r1 = minD * 0.22f
        val r2 = minD * 0.345f
        val r3 = minD * 0.435f

        when (bg.motif) {
            BackgroundMotif.ROSE, BackgroundMotif.MANDALA -> {
                canvas.rotate(Math.toDegrees((time * spin).toDouble()).toFloat())
                val petals = if (bg.motif == BackgroundMotif.ROSE) 12 else 16
                val stepDeg = 360f / petals
                for (i in 0 until petals) {
                    canvas.rotate(stepDeg)
                    path.reset()
                    path.moveTo(0f, r1 * 0.38f)
                    path.quadTo(r1 * 0.48f, r2 * 0.62f, 0f, r2)
                    path.quadTo(-r1 * 0.48f, r2 * 0.62f, 0f, r1 * 0.38f)
                    canvas.drawPath(path, strokePaint)
                }
                canvas.drawCircle(0f, 0f, r3 * 0.92f, strokePaint)
            }
            BackgroundMotif.FROST -> {
                canvas.rotate(Math.toDegrees((time * spin * 0.8f).toDouble()).toFloat())
                for (i in 0 until 6) {
                    canvas.rotate(60f)
                    canvas.drawLine(0f, 0f, 0f, r2 * 1.08f, strokePaint)
                    canvas.drawLine(0f, r1 * 0.72f, r1 * 0.28f, r1 * 0.96f, strokePaint)
                    canvas.drawLine(0f, r1 * 0.72f, -r1 * 0.28f, r1 * 0.96f, strokePaint)
                    canvas.drawLine(0f, r2 * 0.76f, r1 * 0.24f, r2 * 0.96f, strokePaint)
                    canvas.drawLine(0f, r2 * 0.76f, -r1 * 0.24f, r2 * 0.96f, strokePaint)
                }
                canvas.drawCircle(0f, 0f, r2, strokePaint)
            }
            BackgroundMotif.GALAXY, BackgroundMotif.VOID_RIFT -> {
                for (i in 0 until 3) {
                    canvas.save()
                    val rot = time * spin * (if (i % 2 == 0) 1f else -1.2f) + i * 0.95f
                    canvas.rotate(Math.toDegrees(rot.toDouble()).toFloat())
                    val rx = r3 * (0.72f + i * 0.14f)
                    val ry = r1 * (0.62f + i * 0.1f)
                    rectF.set(-rx, -ry, rx, ry)
                    canvas.drawOval(rectF, strokePaint)
                    canvas.restore()
                }
            }
            BackgroundMotif.PHOENIX_SOLAR -> {
                canvas.rotate(Math.toDegrees((time * spin * 1.2f).toDouble()).toFloat())
                for (i in 0 until 16) {
                    canvas.rotate(22.5f)
                    val len = if (i % 2 == 0) r3 else r2
                    canvas.drawLine(0f, r1 * 0.45f, 0f, len, strokePaint)
                }
                canvas.drawCircle(0f, 0f, r1 * 0.82f, strokePaint)
                drawOctagram(canvas, 0f, 0f, r2 * 0.9f, -time * spin, strokeCol, lw)
            }
            BackgroundMotif.CELESTIAL_PALACE -> {
                canvas.drawCircle(0f, 0f, r1, strokePaint)
                canvas.drawCircle(0f, 0f, r2, strokePaint)
                canvas.drawCircle(0f, 0f, r3, strokePaint)
                drawOctagram(canvas, 0f, 0f, r3 * 0.92f, time * spin * 0.8f, strokeCol, lw)
                drawOctagram(canvas, 0f, 0f, r2 * 0.92f, -time * spin * 1.2f, strokeCol, lw)
                drawOctagram(canvas, 0f, 0f, r1 * 0.92f, time * spin * 1.6f, strokeCol, lw)
            }
            else -> {
                canvas.drawCircle(0f, 0f, r1, strokePaint)
                canvas.drawCircle(0f, 0f, r2, strokePaint)
                canvas.drawCircle(0f, 0f, r3, strokePaint)
                drawOctagram(canvas, 0f, 0f, r2, time * spin, strokeCol, lw)
                drawOctagram(canvas, 0f, 0f, r1, -time * spin * 1.45f, strokeCol, lw)
                canvas.rotate(Math.toDegrees((time * spin * 0.45f).toDouble()).toFloat())
                strokePaint.color = rgbAlpha(bg.watermarkRgb, alpha * 0.56f)
                for (i in 0 until 12) {
                    val a = (i / 12f) * (PI * 2.0).toFloat()
                    canvas.drawLine(cos(a) * r1, sin(a) * r1, cos(a) * r3, sin(a) * r3, strokePaint)
                }
            }
        }
        canvas.restore()
    }

    fun drawCrescentCosmetic(canvas: Canvas, opts: CrescentDrawOpts) {
        val halfW = opts.halfW
        val depth = opts.depth
        val squash = opts.squash
        val fillFrac = opts.fillFrac
        val wavePhase = opts.wavePhase
        val ready = opts.ready
        val faydActive = opts.faydActive
        val flash = opts.flash
        val hurtFlash = opts.hurtFlash
        val time = opts.time
        val def = opts.def

        fillPaint.shader = null
        strokePaint.shader = null
        strokePaint.pathEffect = null

        val mythicGlow = def.style == CrescentStyle.NEON_CYBER ||
            def.style == CrescentStyle.BLOOD_MOON ||
            def.style == CrescentStyle.AURORA_COSMIC ||
            def.style == CrescentStyle.ABYSSAL_TIDE ||
            def.style == CrescentStyle.PHOENIX_WINGS ||
            def.style == CrescentStyle.PHARAOH_GOLD ||
            def.style == CrescentStyle.VOID_ECLIPSE ||
            def.style == CrescentStyle.STORM_ARC ||
            def.style == CrescentStyle.SOVEREIGN_PRISM ||
            def.style == CrescentStyle.CELESTIAL_HALO ||
            def.style == CrescentStyle.CHRONO_ASTROLABE
        if (ready || faydActive || mythicGlow) {
            val pulse = 0.72f + sin(time * (if (mythicGlow && !ready) 4.2f else 7.5f)) * 0.28f
            val strength = if (ready || faydActive) 0.44f * pulse else 0.34f * pulse
            val auraR = halfW * 1.46f
            canvas.save()
            canvas.translate(0f, 6f)
            canvas.scale(1f, (depth * 1.82f) / auraR)
            shaderPaint.shader = RadialGradient(
                0f, 0f, max(4f, auraR),
                intArrayOf(rgbAlpha(def.auraRgb, strength), rgbAlpha(def.auraRgb, 0f)),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(0f, 0f, auraR, shaderPaint)
            canvas.restore()
        }

        val w = halfW * (1f + squash * 0.085f)
        val d = depth * (1f + squash * 0.26f)
        val snapLift = if (squash < 0f) -squash * 12f else 0f

        when (def.style) {
            CrescentStyle.OBSIDIAN_FLAME -> {
                fillPaint.color = Color.parseColor("#F97316")
                for (side in intArrayOf(-1, 1)) {
                    path.reset()
                    path.moveTo(side * w * 0.98f, -d * 0.62f - snapLift * 0.4f)
                    path.lineTo(side * w * 1.18f, -d * 1.16f - snapLift * 0.5f)
                    path.lineTo(side * w * 0.9f, -d * 0.88f - snapLift * 0.45f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                }
            }
            CrescentStyle.PHOENIX_WINGS -> {
                // Swept multi-plume solar phoenix wingtips on both horns
                val flicker = sin(time * 9f) * 2.5f
                for (side in intArrayOf(-1, 1)) {
                    fillPaint.color = Color.parseColor("#FB923C")
                    path.reset()
                    path.moveTo(side * w * 0.94f, -d * 0.45f - snapLift * 0.4f)
                    path.lineTo(side * w * 1.3f, -d * 1.38f - snapLift * 0.5f - flicker)
                    path.lineTo(side * w * 1.08f, -d * 0.96f - snapLift * 0.45f)
                    path.lineTo(side * w * 1.22f, -d * 0.62f - snapLift * 0.4f + flicker * 0.5f)
                    path.lineTo(side * w * 0.9f, -d * 0.82f - snapLift * 0.42f)
                    path.close()
                    canvas.drawPath(path, fillPaint)

                    fillPaint.color = Color.parseColor("#FEF08A")
                    path.reset()
                    path.moveTo(side * w * 0.96f, -d * 0.64f - snapLift * 0.4f)
                    path.lineTo(side * w * 1.18f, -d * 1.18f - snapLift * 0.5f - flicker * 0.6f)
                    path.lineTo(side * w * 0.92f, -d * 0.86f - snapLift * 0.44f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                }
            }
            CrescentStyle.PHARAOH_GOLD -> {
                // Winged golden Horus horn crests
                for (side in intArrayOf(-1, 1)) {
                    fillPaint.color = Color.parseColor("#FACC15")
                    strokePaint.color = Color.parseColor("#0D9488")
                    strokePaint.strokeWidth = 1.1f
                    path.reset()
                    path.moveTo(side * w * 0.92f, -d * 0.36f - snapLift * 0.35f)
                    path.lineTo(side * w * 1.26f, -d * 0.92f - snapLift * 0.45f)
                    path.lineTo(side * w * 1.16f, -d * 1.14f - snapLift * 0.48f)
                    path.lineTo(side * w * 0.94f, -d * 0.86f - snapLift * 0.42f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                }
            }
            CrescentStyle.VOID_ECLIPSE -> {
                // Twin orbiting plasma eclipse nodes at horn tips
                val orbShift = sin(time * 5f) * 3f
                for (side in intArrayOf(-1, 1)) {
                    val ox = side * w * 1.12f
                    val oy = -d * 0.92f - snapLift * 0.45f + side * orbShift
                    fillPaint.color = Color.parseColor("#0B0418")
                    canvas.drawCircle(ox, oy, 5.2f, fillPaint)
                    strokePaint.color = Color.parseColor(if (side < 0) "#E879F9" else "#22D3EE")
                    strokePaint.strokeWidth = 1.6f
                    canvas.drawCircle(ox, oy, 5.2f, strokePaint)
                }
            }
            CrescentStyle.STORM_ARC -> {
                // Sharp lightning spires extending from tips
                for (side in intArrayOf(-1, 1)) {
                    fillPaint.color = Color.parseColor("#E0F2FE")
                    path.reset()
                    path.moveTo(side * w * 0.94f, -d * 0.44f - snapLift * 0.38f)
                    path.lineTo(side * w * 1.24f, -d * 1.28f - snapLift * 0.48f)
                    path.lineTo(side * w * 1.02f, -d * 0.98f - snapLift * 0.42f)
                    path.lineTo(side * w * 1.14f, -d * 0.7f - snapLift * 0.4f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                }
            }
            CrescentStyle.SOVEREIGN_PRISM -> {
                // Crowned diamond finials
                for (side in intArrayOf(-1, 1)) {
                    val tx = side * w * 1.1f
                    val ty = -d * 1.04f - snapLift * 0.45f
                    fillPaint.color = Color.parseColor("#FFF8D6")
                    strokePaint.color = Color.parseColor("#67E8F9")
                    strokePaint.strokeWidth = 1.15f
                    canvas.save()
                    canvas.translate(tx, ty)
                    canvas.rotate(45f)
                    canvas.drawRect(-4.5f, -4.5f, 4.5f, 4.5f, fillPaint)
                    canvas.drawRect(-4.5f, -4.5f, 4.5f, 4.5f, strokePaint)
                    canvas.restore()
                }
            }
            CrescentStyle.FROST_CRYSTAL -> {
                fillPaint.color = Color.argb(209, 224, 242, 254)
                strokePaint.color = Color.parseColor("#0284C7")
                strokePaint.strokeWidth = 0.9f
                for (side in intArrayOf(-1, 1)) {
                    path.reset()
                    path.moveTo(side * w * 0.92f, 0f)
                    path.lineTo(side * w * 1.15f, -d * 0.35f)
                    path.lineTo(side * w * 0.96f, -d * 0.56f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                }
            }
            CrescentStyle.JADE_DRAGON -> {
                strokePaint.color = Color.parseColor("#FFE082")
                strokePaint.strokeWidth = 2.2f
                strokePaint.strokeCap = Paint.Cap.ROUND
                for (side in intArrayOf(-1, 1)) {
                    val ax = side * w * 1.04f
                    val ay = -d * 0.88f - snapLift * 0.42f
                    arcRectF.set(ax - 5.2f, ay - 5.2f, ax + 5.2f, ay + 5.2f)
                    canvas.drawArc(arcRectF, 0f, 279f, false, strokePaint)
                }
            }
            CrescentStyle.SILVER_SCIMITAR -> {
                // Curved forged silver blade tips
                for (side in intArrayOf(-1, 1)) {
                    fillPaint.color = Color.parseColor("#E2E8F0")
                    strokePaint.color = Color.parseColor("#38BDF8")
                    strokePaint.strokeWidth = 1.0f
                    path.reset()
                    path.moveTo(side * w * 0.90f, -d * 0.40f - snapLift * 0.35f)
                    path.quadTo(side * w * 1.24f, -d * 0.95f - snapLift * 0.45f, side * w * 1.04f, -d * 1.32f - snapLift * 0.5f)
                    path.quadTo(side * w * 1.02f, -d * 0.92f - snapLift * 0.42f, side * w * 0.88f, -d * 0.72f - snapLift * 0.4f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                }
            }
            CrescentStyle.DESERT_SANDSTORM -> {
                // Swirling amber dune wisps at horn tips
                val swirl = sin(time * 7f) * 3f
                strokePaint.color = Color.parseColor("#FDE68A")
                strokePaint.strokeWidth = 1.8f
                strokePaint.strokeCap = Paint.Cap.ROUND
                for (side in intArrayOf(-1, 1)) {
                    path.reset()
                    path.moveTo(side * w * 0.92f, -d * 0.58f - snapLift * 0.38f)
                    path.quadTo(side * w * 1.26f, -d * 0.88f + swirl, side * w * 1.12f, -d * 1.22f - snapLift * 0.45f)
                    canvas.drawPath(path, strokePaint)
                }
            }
            CrescentStyle.BLOOD_MOON -> {
                // Twin razor crimson crescent thorns
                for (side in intArrayOf(-1, 1)) {
                    fillPaint.color = Color.parseColor("#EF4444")
                    path.reset()
                    path.moveTo(side * w * 0.94f, -d * 0.48f - snapLift * 0.4f)
                    path.lineTo(side * w * 1.28f, -d * 1.34f - snapLift * 0.5f)
                    path.lineTo(side * w * 0.98f, -d * 0.98f - snapLift * 0.42f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                }
            }
            CrescentStyle.ABYSSAL_TIDE -> {
                // Swept leviathan sea fins
                for (side in intArrayOf(-1, 1)) {
                    fillPaint.color = Color.parseColor("#2DD4BF")
                    path.reset()
                    path.moveTo(side * w * 0.92f, -d * 0.12f - snapLift * 0.3f)
                    path.quadTo(side * w * 1.34f, -d * 0.62f - snapLift * 0.4f, side * w * 1.16f, -d * 1.22f - snapLift * 0.48f)
                    path.quadTo(side * w * 0.98f, -d * 0.86f - snapLift * 0.42f, side * w * 0.90f, -d * 0.56f - snapLift * 0.38f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                }
            }
            CrescentStyle.CELESTIAL_HALO -> {
                // Floating golden angelic halo rings above tips and crown arc
                val bob = sin(time * 4.5f) * 2.5f
                strokePaint.color = Color.parseColor("#FEF08A")
                strokePaint.strokeWidth = 2.0f
                arcRectF.set(-w * 0.58f, -d * 1.56f + bob, w * 0.58f, -d * 1.18f + bob)
                canvas.drawOval(arcRectF, strokePaint)
                for (side in intArrayOf(-1, 1)) {
                    fillPaint.color = Color.parseColor("#FFFFFF")
                    canvas.drawCircle(side * w * 1.08f, -d * 1.05f - snapLift * 0.45f, 4.6f, fillPaint)
                    strokePaint.color = Color.parseColor("#38BDF8")
                    strokePaint.strokeWidth = 1.3f
                    canvas.drawCircle(side * w * 1.08f, -d * 1.05f - snapLift * 0.45f, 6.8f, strokePaint)
                }
            }
            CrescentStyle.CHRONO_ASTROLABE -> {
                // Rotating miniature astrolabe clock gears at both horn tips
                val deg = (time * 65f) % 360f
                for (side in intArrayOf(-1, 1)) {
                    val gx = side * w * 1.08f
                    val gy = -d * 0.96f - snapLift * 0.45f
                    canvas.save()
                    canvas.translate(gx, gy)
                    canvas.rotate(if (side < 0) deg else -deg)
                    strokePaint.color = Color.parseColor("#FDE047")
                    strokePaint.strokeWidth = 1.6f
                    canvas.drawCircle(0f, 0f, 7.2f, strokePaint)
                    canvas.drawLine(-9.5f, 0f, 9.5f, 0f, strokePaint)
                    canvas.drawLine(0f, -9.5f, 0f, 9.5f, strokePaint)
                    fillPaint.color = Color.parseColor("#2DD4BF")
                    canvas.drawCircle(0f, 0f, 2.8f, fillPaint)
                    canvas.restore()
                }
            }
            else -> Unit
        }

        // Primary sculpted body gradient
        traceCrescentSilhouette(path, halfW, depth, squash)
        shaderPaint.shader = LinearGradient(
            0f, -depth, 0f, depth * 1.25f,
            intArrayOf(def.bodyTop, def.bodyMid, def.bodyBottom),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, shaderPaint)

        // Clipped interior artistry + rising liquid charge
        canvas.save()
        traceCrescentSilhouette(clipPath, halfW, depth, squash)
        canvas.clipPath(clipPath)

        when (def.style) {
            CrescentStyle.MARBLE -> {
                strokePaint.color = Color.argb(71, 138, 114, 78)
                strokePaint.strokeWidth = 1.4f
                path.reset()
                path.moveTo(-w * 0.85f, -d * 0.1f)
                path.cubicTo(-w * 0.35f, d * 0.65f, -w * 0.1f, d * 0.18f, w * 0.35f, d * 0.95f)
                path.moveTo(-w * 0.25f, d * 1.15f)
                path.quadTo(w * 0.22f, d * 0.62f, w * 0.82f, d * 0.12f)
                canvas.drawPath(path, strokePaint)
            }
            CrescentStyle.OBSIDIAN_FLAME -> {
                strokePaint.color = Color.parseColor("#FB923C")
                strokePaint.strokeWidth = 1.9f
                path.reset()
                path.moveTo(-w * 0.68f, d * 0.42f)
                path.lineTo(-w * 0.28f, d * 0.88f)
                path.lineTo(w * 0.04f, d * 0.72f)
                path.lineTo(w * 0.36f, d * 1.05f)
                path.lineTo(w * 0.68f, d * 0.46f)
                canvas.drawPath(path, strokePaint)
            }
            CrescentStyle.FROST_CRYSTAL -> {
                fillPaint.color = Color.argb(56, 255, 255, 255)
                path.reset()
                path.moveTo(-w * 0.65f, d * 0.1f)
                path.lineTo(-w * 0.1f, d * 1.28f)
                path.lineTo(w * 0.22f, d * 0.4f)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            CrescentStyle.AURORA_COSMIC -> {
                val shift = 0.5f + 0.5f * sin(time * 2.2f)
                shaderPaint.shader = LinearGradient(
                    -w, 0f, w, d,
                    intArrayOf(
                        Color.argb(133, 34, 211, 238),
                        Color.argb(140, 232, 121, 249),
                        Color.argb(115, 250, 204, 21)
                    ),
                    floatArrayOf(0f, 0.25f + shift * 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 1.2f, -d * 1.2f, w * 1.2f, d * 1.6f, shaderPaint)
                fillPaint.color = Color.WHITE
                for (pt in AURORA_DOTS) {
                    canvas.drawCircle(pt[0] * w, pt[1] * d, 1.45f, fillPaint)
                }
            }
            CrescentStyle.EMBOSSED_GOLD -> {
                val sheenX = ((time * 72f) % (w * 3.2f)) - w * 1.6f
                shaderPaint.shader = LinearGradient(
                    sheenX - 24f, -d, sheenX + 24f, d,
                    intArrayOf(
                        Color.argb(0, 255, 255, 240),
                        Color.argb(148, 255, 252, 224),
                        Color.argb(0, 255, 255, 240)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 1.2f, -d * 1.2f, w * 1.2f, d * 1.6f, shaderPaint)
            }
            CrescentStyle.NEON_CYBER -> {
                strokePaint.color = Color.argb(140, 232, 121, 249)
                strokePaint.strokeWidth = 1.6f
                path.reset()
                path.moveTo(-w * 0.78f, d * 0.35f)
                path.quadTo(0f, d * 1.12f, w * 0.78f, d * 0.35f)
                canvas.drawPath(path, strokePaint)
            }
            CrescentStyle.PHOENIX_WINGS -> {
                strokePaint.color = Color.parseColor("#FDE047")
                strokePaint.strokeWidth = 1.9f
                path.reset()
                path.moveTo(-w * 0.8f, d * 0.25f)
                path.quadTo(-w * 0.32f, d * 1.08f, 0f, d * 0.82f)
                path.quadTo(w * 0.32f, d * 1.08f, w * 0.8f, d * 0.25f)
                canvas.drawPath(path, strokePaint)
            }
            CrescentStyle.PHARAOH_GOLD -> {
                strokePaint.color = Color.parseColor("#FACC15")
                strokePaint.strokeWidth = 2.0f
                for (i in -3..3) {
                    val gx = i * w * 0.22f
                    canvas.drawLine(gx, d * 0.35f, gx * 0.86f, d * 1.25f, strokePaint)
                }
            }
            CrescentStyle.VOID_ECLIPSE -> {
                val shift = 0.5f + 0.5f * sin(time * 3f)
                shaderPaint.shader = LinearGradient(
                    -w, 0f, w, d,
                    intArrayOf(
                        Color.argb(150, 147, 51, 234),
                        Color.argb(170, 232, 121, 249),
                        Color.argb(140, 34, 211, 238)
                    ),
                    floatArrayOf(0f, 0.25f + shift * 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 1.2f, -d * 1.2f, w * 1.2f, d * 1.6f, shaderPaint)
            }
            CrescentStyle.STORM_ARC -> {
                val j = sin(time * 18f) * 2.5f
                strokePaint.color = Color.parseColor("#E0F2FE")
                strokePaint.strokeWidth = 1.85f
                path.reset()
                path.moveTo(-w * 0.78f, d * 0.2f)
                path.lineTo(-w * 0.42f, d * 0.78f + j)
                path.lineTo(-w * 0.14f, d * 0.62f - j)
                path.lineTo(w * 0.16f, d * 0.98f + j)
                path.lineTo(w * 0.48f, d * 0.66f - j)
                path.lineTo(w * 0.78f, d * 0.22f)
                canvas.drawPath(path, strokePaint)
            }
            CrescentStyle.SOVEREIGN_PRISM -> {
                val shift = ((time * 88f) % (w * 3.4f)) - w * 1.7f
                shaderPaint.shader = LinearGradient(
                    shift - 34f, -d, shift + 34f, d * 1.3f,
                    intArrayOf(
                        Color.argb(40, 255, 255, 255),
                        Color.argb(156, 103, 232, 249),
                        Color.argb(165, 244, 114, 182),
                        Color.argb(156, 253, 224, 71),
                        Color.argb(40, 255, 255, 255)
                    ),
                    floatArrayOf(0f, 0.28f, 0.5f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 1.2f, -d * 1.2f, w * 1.2f, d * 1.6f, shaderPaint)
            }
            CrescentStyle.SILVER_SCIMITAR -> {
                strokePaint.color = Color.argb(190, 224, 242, 254)
                strokePaint.strokeWidth = 2.0f
                path.reset()
                path.moveTo(-w * 0.80f, d * 0.25f)
                path.quadTo(0f, d * 1.08f, w * 0.80f, d * 0.25f)
                canvas.drawPath(path, strokePaint)
            }
            CrescentStyle.DESERT_SANDSTORM -> {
                val shift = ((time * 95f) % (w * 2.8f)) - w * 1.4f
                shaderPaint.shader = LinearGradient(
                    shift - 26f, -d, shift + 26f, d,
                    intArrayOf(Color.TRANSPARENT, Color.argb(140, 254, 243, 199), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 1.2f, -d * 1.2f, w * 1.2f, d * 1.6f, shaderPaint)
            }
            CrescentStyle.BLOOD_MOON -> {
                val pulse = 0.5f + 0.5f * sin(time * 4.8f)
                shaderPaint.shader = RadialGradient(
                    0f, d * 0.65f, max(6f, w * 0.85f),
                    intArrayOf(
                        Color.argb((110 + pulse * 90).toInt().coerceIn(0, 255), 252, 165, 165),
                        Color.argb(140, 185, 28, 28),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 1.2f, -d * 1.2f, w * 1.2f, d * 1.6f, shaderPaint)
            }
            CrescentStyle.ABYSSAL_TIDE -> {
                strokePaint.color = Color.argb(175, 45, 212, 191)
                strokePaint.strokeWidth = 1.7f
                for (row in 0..1) {
                    val wy = d * (0.48f + row * 0.34f)
                    path.reset()
                    path.moveTo(-w * 0.86f, wy)
                    path.quadTo(-w * 0.3f, wy + sin(time * 4f + row) * 6f, 0f, wy)
                    path.quadTo(w * 0.3f, wy - sin(time * 4f + row) * 6f, w * 0.86f, wy)
                    canvas.drawPath(path, strokePaint)
                }
            }
            CrescentStyle.CELESTIAL_HALO -> {
                val shift = ((time * 80f) % (w * 3.0f)) - w * 1.5f
                shaderPaint.shader = LinearGradient(
                    shift - 30f, -d, shift + 30f, d * 1.2f,
                    intArrayOf(Color.TRANSPARENT, Color.argb(190, 255, 255, 255), Color.argb(140, 253, 224, 71), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.42f, 0.64f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 1.2f, -d * 1.2f, w * 1.2f, d * 1.6f, shaderPaint)
            }
            CrescentStyle.CHRONO_ASTROLABE -> {
                strokePaint.color = Color.argb(180, 253, 224, 71)
                strokePaint.strokeWidth = 1.3f
                for (i in -4..4) {
                    val u = i * 0.19f
                    canvas.drawLine(u * w, d * 0.25f, u * w * 0.85f, d * 1.18f, strokePaint)
                }
                strokePaint.color = Color.argb(150, 45, 212, 191)
                strokePaint.strokeWidth = 1.6f
                canvas.drawCircle(0f, d * 0.82f, 8.5f, strokePaint)
            }
            else -> Unit
        }

        // Rising liquid vessel fill
        val effectiveFill = if (faydActive) 1f else fillFrac
        if (effectiveFill > 0.015f) {
            val bottomY = depth * 1.32f
            val topY = -depth * 1.02f
            val surfaceY = bottomY - (bottomY - topY) * min(1f, effectiveFill)
            val waveAmp = if (ready || faydActive) 3.1f else 2.0f

            path.reset()
            path.moveTo(-halfW * 1.3f, bottomY + 12f)
            path.lineTo(-halfW * 1.3f, surfaceY)
            val segs = 14
            for (i in 0..segs) {
                val u = i / segs.toFloat()
                val wx = -halfW * 1.25f + u * halfW * 2.5f
                val wy = surfaceY +
                    sin(u * PI.toFloat() * 3f + wavePhase) * waveAmp +
                    cos(u * PI.toFloat() * 5f - wavePhase * 1.4f) * (waveAmp * 0.4f)
                path.lineTo(wx, wy)
            }
            path.lineTo(halfW * 1.3f, bottomY + 12f)
            path.close()

            val liqAlpha = if (def.style == CrescentStyle.EMBOSSED_GOLD) 158 else 235
            shaderPaint.alpha = liqAlpha
            shaderPaint.shader = LinearGradient(
                0f, surfaceY - 4f, 0f, bottomY,
                intArrayOf(def.liquidTop, def.liquidMid, def.liquidBottom),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, shaderPaint)
            shaderPaint.alpha = 255

            strokePaint.color = Color.argb(184, 255, 250, 224)
            strokePaint.strokeWidth = 1.35f
            canvas.drawPath(path, strokePaint)
        }

        canvas.restore() // end clip

        // Outer sculpted rim stroke
        traceCrescentSilhouette(path, halfW, depth, squash)
        strokePaint.color = when {
            hurtFlash > 0.1f -> GameConstants.Palette.crimsonBright
            ready || faydActive -> GameConstants.Palette.goldBright
            else -> def.rimColor
        }
        strokePaint.strokeWidth = if (ready || faydActive || mythicGlow) 2.25f else 1.45f
        canvas.drawPath(path, strokePaint)

        // Exterior jeweled studs / astrolabe tick engravings
        val bellyLift = if (squash < 0f) -squash * 9f else 0f
        if (def.style == CrescentStyle.VELVET_RIVETS ||
            def.style == CrescentStyle.AMETHYST_JEWELS ||
            def.style == CrescentStyle.EMERALD_SCALLOP ||
            def.style == CrescentStyle.PHARAOH_GOLD ||
            def.style == CrescentStyle.SOVEREIGN_PRISM ||
            def.style == CrescentStyle.CELESTIAL_HALO ||
            def.style == CrescentStyle.CHRONO_ASTROLABE
        ) {
            val gemCount = 5
            for (i in 0 until gemCount) {
                val u = -0.64f + (i / (gemCount - 1f)) * 1.28f
                val gx = u * w
                val gy = (1f - u * u) * d * 0.92f + d * 0.04f - bellyLift * (1f - u * u)
                val isCenter = i == 2
                val sz = if (isCenter) 5.8f else 3.8f
                fillPaint.color = when (def.style) {
                    CrescentStyle.AMETHYST_JEWELS -> Color.parseColor(if (isCenter) "#F5D0FE" else "#C084FC")
                    CrescentStyle.EMERALD_SCALLOP -> Color.parseColor(if (isCenter) "#FFE99A" else "#6EE7B7")
                    CrescentStyle.PHARAOH_GOLD -> Color.parseColor(if (isCenter) "#5EEAD4" else "#FACC15")
                    CrescentStyle.SOVEREIGN_PRISM -> Color.parseColor(if (isCenter) "#FFFFFF" else "#67E8F9")
                    CrescentStyle.CELESTIAL_HALO -> Color.parseColor(if (isCenter) "#FFFFFF" else "#FDE047")
                    CrescentStyle.CHRONO_ASTROLABE -> Color.parseColor(if (isCenter) "#FDE047" else "#2DD4BF")
                    else -> Color.parseColor(if (isCenter) "#FFE89E" else "#F3C45D")
                }
                strokePaint.color = Color.argb(166, 13, 18, 30)
                strokePaint.strokeWidth = 0.8f
                canvas.save()
                canvas.translate(gx, gy)
                canvas.rotate(45f)
                canvas.drawRect(-sz * 0.5f, -sz * 0.5f, sz * 0.5f, sz * 0.5f, fillPaint)
                canvas.drawRect(-sz * 0.5f, -sz * 0.5f, sz * 0.5f, sz * 0.5f, strokePaint)
                canvas.restore()
            }
        } else if (def.style == CrescentStyle.COPPER_ASTROLABE) {
            strokePaint.color = Color.argb(184, 255, 232, 214)
            strokePaint.strokeWidth = 1.1f
            for (i in -4..4) {
                val u = i * 0.17f
                val gx = u * w
                val gy = (1f - u * u) * d * 0.94f - bellyLift * (1f - u * u)
                val len = if (i % 2 == 0) 5.2f else 3f
                canvas.drawLine(gx, gy - len * 0.5f, gx, gy + len * 0.5f, strokePaint)
            }
        }

        // Smooth silk catchlight curve along inner cradle lip
        strokePaint.color = def.catchlight
        strokePaint.strokeWidth = 1.6f
        strokePaint.strokeCap = Paint.Cap.ROUND
        path.reset()
        path.moveTo(-halfW * 0.62f, depth * 0.25f)
        path.quadTo(0f, depth * 0.84f - bellyLift, halfW * 0.62f, depth * 0.25f)
        canvas.drawPath(path, strokePaint)

        // Impact & hurt flashes
        if (flash > 0.02f) {
            traceCrescentSilhouette(path, halfW, depth, squash)
            fillPaint.color = Color.argb((flash * 0.84f * 255f).toInt().coerceIn(0, 255), 255, 246, 212)
            canvas.drawPath(path, fillPaint)
        }
        if (hurtFlash > 0.02f) {
            traceCrescentSilhouette(path, halfW, depth, squash)
            fillPaint.color = Color.argb((hurtFlash * 0.56f * 255f).toInt().coerceIn(0, 255), 214, 48, 44)
            canvas.drawPath(path, fillPaint)
        }

        // Tip glints when overflow ready or legendary crescent
        if (ready || def.style == CrescentStyle.AURORA_COSMIC || mythicGlow) {
            val glint = (if (ready) 4.4f else 3.5f) + sin(time * 10f) * 1.3f
            fillPaint.color = Color.parseColor("#FFF7D6")
            val tips = arrayOf(
                floatArrayOf(-halfW * 0.96f, -depth * 1.18f),
                floatArrayOf(halfW * 0.95f, -depth * 1.06f)
            )
            for (tp in tips) {
                canvas.save()
                canvas.translate(tp[0], tp[1])
                canvas.rotate(45f + Math.toDegrees((time * 1.6f).toDouble()).toFloat())
                canvas.drawRect(-glint * 0.5f, -glint * 0.5f, glint * 0.5f, glint * 0.5f, fillPaint)
                canvas.restore()
            }
        }
    }

    fun drawStoneCosmetic(
        canvas: Canvas,
        r: Float,
        rotRad: Float,
        time: Float,
        def: StoneDef,
        isBlaze: Boolean,
        isPhantom: Boolean
    ) {
        fillPaint.shader = null
        strokePaint.shader = null
        strokePaint.pathEffect = null

        if (isPhantom) {
            canvas.save()
            canvas.rotate(Math.toDegrees(rotRad.toDouble()).toFloat())
            val side = r * 1.46f
            val half = side * 0.5f
            traceRoundRectPath(path, -half, -half, side, side, 2.8f)
            shaderPaint.shader = LinearGradient(
                -half, -half, half, half,
                intArrayOf(Color.parseColor("#D4FFF4"), GameConstants.Palette.emeraldGhost, Color.parseColor("#0F6256")),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, shaderPaint)
            strokePaint.color = Color.parseColor("#0A463E")
            strokePaint.strokeWidth = 1.9f
            canvas.drawPath(path, strokePaint)
            val core = half * 0.48f
            fillPaint.color = Color.parseColor("#F2FFFB")
            canvas.drawRect(-core, -core, core, core, fillPaint)
            canvas.restore()
            return
        }

        canvas.save()
        val rotDeg = Math.toDegrees(rotRad.toDouble()).toFloat()

        when (def.id) {
            StoneId.NUQTA_GOLD -> {
                canvas.rotate(rotDeg)
                val side = r * 1.46f
                val half = side * 0.5f
                traceRoundRectPath(path, -half, -half, side, side, 2.8f)
                shaderPaint.shader = LinearGradient(
                    -half, -half, half, half,
                    intArrayOf(Color.parseColor("#FFF2BF"), GameConstants.Palette.goldLight, Color.parseColor("#B37212")),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawPath(path, shaderPaint)
                strokePaint.color = GameConstants.Palette.lapisInk
                strokePaint.strokeWidth = 2f
                canvas.drawPath(path, strokePaint)
                val core = half * 0.48f
                fillPaint.color = Color.parseColor("#FFFBEF")
                canvas.drawRect(-core, -core, core, core, fillPaint)
            }
            StoneId.RUBY_HEART -> {
                canvas.rotate(rotDeg)
                traceRegularPoly(path, 8, r * 1.05f)
                shaderPaint.shader = RadialGradient(
                    -r * 0.25f, -r * 0.28f, max(2f, r * 1.08f),
                    intArrayOf(Color.parseColor("#FFC2CE"), Color.parseColor("#F43F5E"), Color.parseColor("#9F1239"), Color.parseColor("#4C0519")),
                    floatArrayOf(0f, 0.38f, 0.82f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawPath(path, shaderPaint)
                strokePaint.color = Color.parseColor("#FFE494")
                strokePaint.strokeWidth = 1.65f
                canvas.drawPath(path, strokePaint)
                traceRegularPoly(path, 4, r * 0.54f)
                fillPaint.color = Color.argb(184, 255, 228, 234)
                canvas.drawPath(path, fillPaint)
            }
            StoneId.EMERALD_STAR -> {
                canvas.rotate(rotDeg)
                traceStarPoly(path, 4, r * 1.24f, r * 0.56f)
                shaderPaint.shader = RadialGradient(
                    -r * 0.18f, -r * 0.2f, max(2f, r * 1.24f),
                    intArrayOf(Color.parseColor("#D1FAE5"), Color.parseColor("#10B981"), Color.parseColor("#064E3B")),
                    floatArrayOf(0f, 0.42f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawPath(path, shaderPaint)
                strokePaint.color = Color.parseColor("#022C22")
                strokePaint.strokeWidth = 1.75f
                canvas.drawPath(path, strokePaint)
                traceStarPoly(path, 4, r * 0.56f, r * 0.24f)
                fillPaint.color = Color.parseColor("#ECFDF5")
                canvas.drawPath(path, fillPaint)
            }
            StoneId.SAPPHIRE_MOON -> {
                canvas.rotate(rotDeg - 45f)
                path.reset()
                val rOuter = r * 1.06f
                arcRectF.set(-rOuter, -rOuter, rOuter, rOuter)
                val s1 = Math.toDegrees(0.35).toFloat()
                val e1 = Math.toDegrees(PI * 2.0 - 0.35).toFloat()
                path.arcTo(arcRectF, s1, e1 - s1, true)

                val cx2 = r * 0.44f
                val rInner = r * 0.78f
                arcRectF.set(cx2 - rInner, -rInner, cx2 + rInner, rInner)
                val s2 = Math.toDegrees(PI * 2.0 - 0.52).toFloat()
                val e2 = Math.toDegrees(0.52).toFloat()
                path.arcTo(arcRectF, s2, e2 - s2, false) // negative sweep = anticlockwise
                path.close()

                shaderPaint.shader = LinearGradient(
                    -r, -r, r, r,
                    intArrayOf(Color.parseColor("#E0F2FE"), Color.parseColor("#3B82F6"), Color.parseColor("#1E3A8A")),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawPath(path, shaderPaint)
                strokePaint.color = Color.parseColor("#0F172A")
                strokePaint.strokeWidth = 1.7f
                canvas.drawPath(path, strokePaint)

                canvas.translate(r * 0.48f, 0f)
                traceStarPoly(path, 4, r * 0.34f, r * 0.14f)
                fillPaint.color = Color.parseColor("#FDE68A")
                canvas.drawPath(path, fillPaint)
            }
            StoneId.OBSIDIAN_EYE -> {
                canvas.rotate(rotDeg * 0.35f)
                shaderPaint.shader = RadialGradient(
                    -r * 0.25f, -r * 0.25f, max(2f, r * 1.05f),
                    intArrayOf(Color.parseColor("#4B5563"), Color.parseColor("#111827"), Color.parseColor("#030712")),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(0f, 0f, r * 1.02f, shaderPaint)
                strokePaint.color = Color.parseColor("#F59E0B")
                strokePaint.strokeWidth = 1.85f
                canvas.drawCircle(0f, 0f, r * 1.02f, strokePaint)

                fillPaint.color = Color.parseColor("#FBBF24")
                rectF.set(-r * 0.68f, -r * 0.38f, r * 0.68f, r * 0.38f)
                canvas.drawOval(rectF, fillPaint)

                fillPaint.color = Color.parseColor("#111827")
                rectF.set(-r * 0.19f, -r * 0.34f, r * 0.19f, r * 0.34f)
                canvas.drawOval(rectF, fillPaint)

                fillPaint.color = Color.parseColor("#FFFBEB")
                canvas.drawCircle(-r * 0.14f, -r * 0.1f, r * 0.11f, fillPaint)
            }
            StoneId.PEARL_LOTUS -> {
                canvas.rotate(rotDeg)
                val petals = 8
                for (i in 0 until petals) {
                    canvas.save()
                    canvas.rotate(i * (360f / petals))
                    rectF.set(-r * 0.32f, -r * 1.12f, r * 0.32f, 0f)
                    fillPaint.color = Color.parseColor(if (i % 2 == 0) "#FFF5F8" else "#FBCFE8")
                    canvas.drawOval(rectF, fillPaint)
                    strokePaint.color = Color.parseColor("#9D174D")
                    strokePaint.strokeWidth = 1.05f
                    canvas.drawOval(rectF, strokePaint)
                    canvas.restore()
                }
                fillPaint.color = Color.parseColor("#F3C45D")
                canvas.drawCircle(0f, 0f, r * 0.4f, fillPaint)
                strokePaint.color = Color.parseColor("#78350F")
                strokePaint.strokeWidth = 1.1f
                canvas.drawCircle(0f, 0f, r * 0.4f, strokePaint)
            }
            StoneId.AMBER_SUN -> {
                canvas.rotate(rotDeg)
                traceStarPoly(path, 12, r * 1.18f, r * 0.72f)
                shaderPaint.shader = RadialGradient(
                    0f, 0f, max(2f, r * 1.18f),
                    intArrayOf(Color.parseColor("#FFFBEB"), Color.parseColor("#FBBF24"), Color.parseColor("#C2410C")),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawPath(path, shaderPaint)
                strokePaint.color = Color.parseColor("#7C2D12")
                strokePaint.strokeWidth = 1.3f
                canvas.drawPath(path, strokePaint)
                fillPaint.color = Color.parseColor("#FFF7D6")
                canvas.drawCircle(0f, 0f, r * 0.42f, fillPaint)
            }
            StoneId.AMETHYST_HEX -> {
                canvas.rotate(rotDeg)
                traceRegularPoly(path, 6, r * 1.1f)
                shaderPaint.shader = LinearGradient(
                    -r, -r, r, r,
                    intArrayOf(Color.parseColor("#F5E8FF"), Color.parseColor("#A855F7"), Color.parseColor("#4C1D95")),
                    floatArrayOf(0f, 0.42f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawPath(path, shaderPaint)
                strokePaint.color = Color.parseColor("#2E1065")
                strokePaint.strokeWidth = 1.8f
                canvas.drawPath(path, strokePaint)

                strokePaint.color = Color.argb(179, 245, 232, 255)
                strokePaint.strokeWidth = 1f
                for (i in 0 until 6) {
                    val a = (i / 6f) * (PI * 2.0).toFloat()
                    canvas.drawLine(0f, 0f, cos(a) * r * 1.02f, sin(a) * r * 1.02f, strokePaint)
                }
                traceRegularPoly(path, 6, r * 0.42f)
                fillPaint.color = Color.parseColor("#FAF5FF")
                canvas.drawPath(path, fillPaint)
            }
            StoneId.FROST_FLAKE -> {
                canvas.rotate(rotDeg)
                shaderPaint.shader = RadialGradient(
                    0f, 0f, max(2f, r),
                    intArrayOf(Color.WHITE, Color.parseColor("#7DD3FC"), Color.parseColor("#0284C7")),
                    floatArrayOf(0f, 0.6f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(0f, 0f, r * 0.94f, shaderPaint)
                strokePaint.color = Color.parseColor("#075985")
                strokePaint.strokeWidth = 1.4f
                canvas.drawCircle(0f, 0f, r * 0.94f, strokePaint)

                strokePaint.color = Color.WHITE
                strokePaint.strokeWidth = 2f
                strokePaint.strokeCap = Paint.Cap.ROUND
                for (i in 0 until 6) {
                    canvas.rotate(60f)
                    canvas.drawLine(0f, 0f, 0f, r * 1.12f, strokePaint)
                    canvas.drawLine(0f, r * 0.62f, r * 0.25f, r * 0.84f, strokePaint)
                    canvas.drawLine(0f, r * 0.62f, -r * 0.25f, r * 0.84f, strokePaint)
                }
            }
            StoneId.MAGMA_CORE -> {
                canvas.rotate(rotDeg)
                shaderPaint.shader = RadialGradient(
                    -r * 0.2f, -r * 0.2f, max(2f, r * 1.05f),
                    intArrayOf(
                        Color.parseColor("#FEF08A"),
                        Color.parseColor("#F97316"),
                        Color.parseColor("#7F1D1D"),
                        Color.parseColor("#1C1917")
                    ),
                    floatArrayOf(0f, 0.32f, 0.68f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(0f, 0f, r * 1.03f, shaderPaint)
                strokePaint.color = Color.parseColor("#450A0A")
                strokePaint.strokeWidth = 1.8f
                canvas.drawCircle(0f, 0f, r * 1.03f, strokePaint)

                strokePaint.color = Color.parseColor("#FEF08A")
                strokePaint.strokeWidth = 1.7f
                path.reset()
                path.moveTo(-r * 0.72f, -r * 0.32f)
                path.lineTo(-r * 0.08f, r * 0.06f)
                path.lineTo(r * 0.68f, -r * 0.28f)
                path.moveTo(-r * 0.08f, r * 0.06f)
                path.lineTo(r * 0.16f, r * 0.78f)
                canvas.drawPath(path, strokePaint)
            }
            StoneId.JADE_SEAL -> {
                canvas.rotate(rotDeg)
                shaderPaint.shader = RadialGradient(
                    -r * 0.25f, -r * 0.25f, max(2f, r * 1.06f),
                    intArrayOf(Color.parseColor("#99F6E4"), Color.parseColor("#14B8A6"), Color.parseColor("#0F4F4A")),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(0f, 0f, r * 1.06f, shaderPaint)
                strokePaint.color = Color.parseColor("#F3C45D")
                strokePaint.strokeWidth = 2.2f
                canvas.drawCircle(0f, 0f, r * 1.06f, strokePaint)

                val hole = r * 0.36f
                fillPaint.color = Color.parseColor("#0B1B2E")
                canvas.drawRect(-hole, -hole, hole, hole, fillPaint)
                strokePaint.color = Color.parseColor("#FFE494")
                strokePaint.strokeWidth = 1.4f
                canvas.drawRect(-hole, -hole, hole, hole, strokePaint)
            }
            StoneId.TURKISH_EYE -> {
                fillPaint.color = Color.parseColor("#1D4ED8")
                canvas.drawCircle(0f, 0f, r * 1.06f, fillPaint)
                strokePaint.color = Color.parseColor("#F3C45D")
                strokePaint.strokeWidth = 1.9f
                canvas.drawCircle(0f, 0f, r * 1.06f, strokePaint)

                fillPaint.color = Color.parseColor("#F8FAFC")
                canvas.drawCircle(0f, 0f, r * 0.74f, fillPaint)

                fillPaint.color = Color.parseColor("#38BDF8")
                canvas.drawCircle(0f, 0f, r * 0.5f, fillPaint)

                fillPaint.color = Color.parseColor("#0F172A")
                canvas.drawCircle(0f, 0f, r * 0.28f, fillPaint)

                fillPaint.color = Color.WHITE
                canvas.drawCircle(-r * 0.14f, -r * 0.14f, r * 0.11f, fillPaint)
            }
            StoneId.NEON_CYBER -> {
                canvas.rotate(rotDeg * 1.6f)
                traceStarPoly(path, 4, r * 1.28f, r * 0.42f)
                shaderPaint.shader = RadialGradient(
                    0f, 0f, max(2f, r * 1.28f),
                    intArrayOf(Color.WHITE, Color.parseColor("#22D3EE"), Color.parseColor("#0891B2"), Color.parseColor("#A21CAF")),
                    floatArrayOf(0f, 0.35f, 0.75f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawPath(path, shaderPaint)
                strokePaint.color = Color.parseColor("#F0ABFC")
                strokePaint.strokeWidth = 1.4f
                canvas.drawPath(path, strokePaint)

                fillPaint.color = Color.parseColor("#0B1120")
                canvas.drawCircle(0f, 0f, r * 0.28f, fillPaint)
                strokePaint.color = Color.parseColor("#67E8F9")
                strokePaint.strokeWidth = 1.3f
                canvas.drawCircle(0f, 0f, r * 0.28f, strokePaint)
            }
            StoneId.CELESTIAL_CROWN -> {
                val tiltDeg = Math.toDegrees((-0.42f + sin(time * 2f) * 0.14f).toDouble()).toFloat()
                canvas.save()
                canvas.rotate(tiltDeg)
                strokePaint.color = Color.parseColor("#FDE68A")
                strokePaint.strokeWidth = 2.2f
                arcRectF.set(-r * 1.42f, -r * 0.44f, r * 1.42f, r * 0.44f)
                canvas.drawArc(arcRectF, 180f, 180f, false, strokePaint)
                canvas.restore()

                val shift = (sin(time * 3f) + 1f) * 0.5f
                shaderPaint.shader = LinearGradient(
                    -r, -r, r, r,
                    intArrayOf(
                        Color.parseColor("#FFFBEB"),
                        Color.parseColor("#67E8F9"),
                        Color.parseColor("#E879F9"),
                        Color.parseColor("#F59E0B")
                    ),
                    floatArrayOf(0f, 0.28f + shift * 0.18f, 0.62f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(0f, 0f, r * 0.88f, shaderPaint)
                strokePaint.color = Color.parseColor("#3B0764")
                strokePaint.strokeWidth = 1.5f
                canvas.drawCircle(0f, 0f, r * 0.88f, strokePaint)

                canvas.save()
                canvas.rotate(tiltDeg)
                strokePaint.color = Color.parseColor("#FEF08A")
                strokePaint.strokeWidth = 2.4f
                arcRectF.set(-r * 1.42f, -r * 0.44f, r * 1.42f, r * 0.44f)
                canvas.drawArc(arcRectF, 0f, 180f, false, strokePaint)
                canvas.restore()

                traceStarPoly(path, 4, r * 0.42f, r * 0.16f)
                fillPaint.color = Color.WHITE
                canvas.drawPath(path, fillPaint)
            }
            StoneId.PHOENIX_SOLAR -> {
                canvas.rotate(rotDeg * 1.25f)
                traceStarPoly(path, 8, r * 1.32f, r * 0.68f)
                shaderPaint.shader = RadialGradient(
                    0f, 0f, max(2f, r * 1.32f),
                    intArrayOf(
                        Color.parseColor("#FFFBEB"),
                        Color.parseColor("#FDE047"),
                        Color.parseColor("#FB923C"),
                        Color.parseColor("#DC2626")
                    ),
                    floatArrayOf(0f, 0.34f, 0.7f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawPath(path, shaderPaint)
                strokePaint.color = Color.parseColor("#FEF08A")
                strokePaint.strokeWidth = 1.6f
                canvas.drawPath(path, strokePaint)

                traceStarPoly(path, 4, r * 0.72f, r * 0.3f)
                fillPaint.color = Color.parseColor("#FFF8D6")
                canvas.drawPath(path, fillPaint)
            }
            StoneId.PHARAOH_ANKH -> {
                canvas.rotate(rotDeg * 0.7f)
                // Twin royal gold wings + lapis bezel sun disc
                fillPaint.color = Color.parseColor("#FACC15")
                strokePaint.color = Color.parseColor("#0F766E")
                strokePaint.strokeWidth = 1.2f
                for (side in intArrayOf(-1, 1)) {
                    path.reset()
                    path.moveTo(0f, -r * 0.25f)
                    path.lineTo(side * r * 1.38f, -r * 0.48f)
                    path.lineTo(side * r * 1.12f, r * 0.28f)
                    path.lineTo(0f, r * 0.2f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                }

                shaderPaint.shader = RadialGradient(
                    -r * 0.15f, -r * 0.15f, max(2f, r * 0.85f),
                    intArrayOf(Color.parseColor("#99F6E4"), Color.parseColor("#0D9488"), Color.parseColor("#1E3A8A")),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(0f, 0f, r * 0.82f, shaderPaint)
                strokePaint.color = Color.parseColor("#FFE066")
                strokePaint.strokeWidth = 2.1f
                canvas.drawCircle(0f, 0f, r * 0.82f, strokePaint)
                fillPaint.color = Color.parseColor("#FFFBEB")
                canvas.drawCircle(0f, 0f, r * 0.26f, fillPaint)
            }
            StoneId.VOID_SINGULARITY -> {
                val tiltDeg = Math.toDegrees((-0.5f + sin(time * 2.5f) * 0.2f).toDouble()).toFloat()
                canvas.save()
                canvas.rotate(tiltDeg)
                strokePaint.color = Color.parseColor("#E879F9")
                strokePaint.strokeWidth = 2.6f
                arcRectF.set(-r * 1.46f, -r * 0.42f, r * 1.46f, r * 0.42f)
                canvas.drawArc(arcRectF, 180f, 180f, false, strokePaint)
                canvas.restore()

                shaderPaint.shader = RadialGradient(
                    0f, 0f, max(2f, r * 0.96f),
                    intArrayOf(
                        Color.parseColor("#030008"),
                        Color.parseColor("#1E0938"),
                        Color.parseColor("#9333EA"),
                        Color.parseColor("#22D3EE")
                    ),
                    floatArrayOf(0f, 0.56f, 0.85f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(0f, 0f, r * 0.94f, shaderPaint)
                strokePaint.color = Color.parseColor("#F5D0FE")
                strokePaint.strokeWidth = 1.6f
                canvas.drawCircle(0f, 0f, r * 0.94f, strokePaint)

                canvas.save()
                canvas.rotate(tiltDeg)
                strokePaint.color = Color.parseColor("#22D3EE")
                strokePaint.strokeWidth = 2.6f
                arcRectF.set(-r * 1.46f, -r * 0.42f, r * 1.46f, r * 0.42f)
                canvas.drawArc(arcRectF, 0f, 180f, false, strokePaint)
                canvas.restore()
            }
            StoneId.LIGHTNING_STORM -> {
                canvas.rotate(rotDeg * 1.5f)
                shaderPaint.shader = RadialGradient(
                    0f, 0f, max(2f, r * 1.06f),
                    intArrayOf(Color.WHITE, Color.parseColor("#38BDF8"), Color.parseColor("#1D4ED8"), Color.parseColor("#0F172A")),
                    floatArrayOf(0f, 0.36f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(0f, 0f, r * 1.04f, shaderPaint)
                strokePaint.color = Color.parseColor("#BAE6FD")
                strokePaint.strokeWidth = 1.8f
                canvas.drawCircle(0f, 0f, r * 1.04f, strokePaint)

                strokePaint.color = Color.WHITE
                strokePaint.strokeWidth = 2.1f
                strokePaint.strokeCap = Paint.Cap.ROUND
                for (i in 0 until 4) {
                    canvas.rotate(90f)
                    path.reset()
                    path.moveTo(0f, 0f)
                    path.lineTo(r * 0.36f, r * 0.18f)
                    path.lineTo(r * 0.22f, r * 0.54f)
                    path.lineTo(r * 0.88f, r * 0.76f)
                    canvas.drawPath(path, strokePaint)
                }
            }
            StoneId.QALAM_DIVINE -> {
                val shift = (sin(time * 3.5f) + 1f) * 0.5f
                canvas.save()
                canvas.rotate(rotDeg)
                traceRegularPoly(path, 4, r * 1.16f)
                shaderPaint.shader = LinearGradient(
                    -r, -r, r, r,
                    intArrayOf(
                        Color.WHITE,
                        Color.parseColor("#67E8F9"),
                        Color.parseColor("#F472B6"),
                        Color.parseColor("#FDE047")
                    ),
                    floatArrayOf(0f, 0.25f + shift * 0.2f, 0.68f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawPath(path, shaderPaint)
                strokePaint.color = Color.parseColor("#FFF8D6")
                strokePaint.strokeWidth = 1.7f
                canvas.drawPath(path, strokePaint)

                canvas.rotate(45f)
                canvas.drawPath(path, shaderPaint)
                canvas.drawPath(path, strokePaint)
                canvas.restore()

                traceStarPoly(path, 4, r * 0.56f, r * 0.22f)
                fillPaint.color = Color.WHITE
                canvas.drawPath(path, fillPaint)
            }
        }

        if (isBlaze) {
            fillPaint.color = Color.argb(71, 255, 224, 120)
            canvas.drawCircle(0f, 0f, r * 1.14f, fillPaint)
            strokePaint.color = Color.parseColor("#FFF8D6")
            strokePaint.strokeWidth = 2.3f
            canvas.drawCircle(0f, 0f, r * 1.14f, strokePaint)
        }

        canvas.restore()
    }

    private fun traceRegularPoly(out: Path, sides: Int, r: Float) {
        out.reset()
        for (i in 0 until sides) {
            val a = (i.toFloat() / sides) * (PI * 2.0).toFloat() - (PI * 0.5).toFloat()
            val x = cos(a) * r
            val y = sin(a) * r
            if (i == 0) out.moveTo(x, y) else out.lineTo(x, y)
        }
        out.close()
    }

    private fun traceStarPoly(out: Path, points: Int, outerR: Float, innerR: Float) {
        out.reset()
        val total = points * 2
        for (i in 0 until total) {
            val rad = if (i % 2 == 0) outerR else innerR
            val a = (i.toFloat() / total) * (PI * 2.0).toFloat() - (PI * 0.5).toFloat()
            val x = cos(a) * rad
            val y = sin(a) * rad
            if (i == 0) out.moveTo(x, y) else out.lineTo(x, y)
        }
        out.close()
    }
}
