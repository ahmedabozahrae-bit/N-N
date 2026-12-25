package com.example.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

data class RenderState(
    val phase: GamePhase,
    val time: Float,
    val cosmetics: EquippedCosmetics,
    val wave: Int,
    val waveBannerAlpha: Float,
    val combo: Int,
    val dangerLevel: Float,
    val faydRatio: Float,
    val anyBlaze: Boolean,
    val shakeX: Float,
    val shakeY: Float,
    val snapFlash: Float,
    val hurtVignette: Float,
    val launchAngle: Float,
    val launchSpeed: Float,
    val vessel: CrescentVessel,
    val orbs: List<NuqtaOrb>,
    val tiles: List<Tile>,
    val inkDrops: List<InkDrop>,
    val cinderDrips: List<CinderDrip>,
    val counterSparks: List<CounterSpark>,
    val particles: List<Particle>,
    val stains: List<InkStain>,
    val rings: List<ShockwaveRing>,
    val slashes: List<BrushSlash>,
    val callouts: List<FloatingCallout>,
    val motes: List<AmbientMote>
)

class FolioRenderer(context: Context) {
    private val amiriBold: Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.amiri) }.getOrNull()
            ?.let { Typeface.create(it, Typeface.BOLD) }
            ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)

    private val jakartaExtraBold: Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull()
            ?.let { Typeface.create(it, Typeface.BOLD) }
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

    private var paperBitmap: Bitmap? = null
    private var paperShader: BitmapShader? = null

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val path = Path()
    private val clipPath = Path()
    private val rectF = RectF()
    private val dashEffect = DashPathEffect(floatArrayOf(4f, 6f), 0f)
    private val dangerDashEffect = DashPathEffect(floatArrayOf(7f, 8f), 0f)
    private val haloDashEffect = DashPathEffect(floatArrayOf(4f, 6f), 0f)
    private val blazeDashEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)

    private fun ensurePaperShader(): BitmapShader {
        paperShader?.let { return it }

        val size = 240
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        var seed = 48271L
        fun rand(): Float {
            seed = (seed * 16807L) % 2147483647L
            return (seed - 1L).toFloat() / 2147483646f
        }

        p.style = Paint.Style.FILL
        for (i in 0 until 2400) {
            val x = rand() * size
            val y = rand() * size
            val r = 0.45f + rand() * 1.25f
            val warm = rand() > 0.45f
            p.color = if (warm) {
                Color.argb(((0.014f + rand() * 0.024f) * 255f).toInt(), 148, 114, 62)
            } else {
                Color.argb(((0.02f + rand() * 0.032f) * 255f).toInt(), 255, 250, 238)
            }
            c.drawRect(x, y, x + r, y + r, p)
        }

        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.6f
        val fib = Path()
        for (i in 0 until 95) {
            val x = rand() * size
            val y = rand() * size
            val len = 5f + rand() * 14f
            val ang = rand() * (PI * 2.0).toFloat()
            p.color = Color.argb(((0.02f + rand() * 0.024f) * 255f).toInt(), 130, 98, 52)
            fib.reset()
            fib.moveTo(x, y)
            fib.quadTo(
                x + cos(ang + 0.4f) * len * 0.5f,
                y + sin(ang + 0.4f) * len * 0.5f,
                x + cos(ang) * len,
                y + sin(ang) * len
            )
            c.drawPath(fib, p)
        }

        val shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        paperBitmap = bmp
        paperShader = shader
        return shader
    }

    fun dispose() {
        paperShader = null
        paperBitmap?.recycle()
        paperBitmap = null
    }

    fun render(canvas: Canvas, m: ViewportMetrics, s: RenderState) {
        val bgDef = CosmeticsCatalog.getBackgroundDef(s.cosmetics.background)
        val crescentDef = CosmeticsCatalog.getCrescentDef(s.cosmetics.crescent)
        val stoneDef = CosmeticsCatalog.getStoneDef(s.cosmetics.stone)

        canvas.save()

        // 1. Outer manuscript binding spread
        drawOuterSpread(canvas, m, s, bgDef)

        // 2. Transform into logical 540x820 folio coordinates with damped camera shake
        canvas.save()
        canvas.translate(m.folioX + s.shakeX * m.scale, m.folioY + s.shakeY * m.scale)
        canvas.scale(m.scale, m.scale)

        val showCardShadow = m.folioX > 2f || m.folioY > 2f
        if (showCardShadow) {
            // Soft multi-pass folio shadow without software fallback
            for (layer in 0 until 3) {
                val expand = 8f + layer * 9f
                val alpha = 70 - layer * 22
                fillPaint.shader = null
                fillPaint.color = Color.argb(alpha, 2, 6, 15)
                CosmeticsRenderer.traceRoundRectPath(
                    path,
                    2f - expand * 0.45f,
                    14f - expand * 0.25f,
                    GameConstants.LOGICAL_W - 4f + expand * 0.9f,
                    GameConstants.LOGICAL_H - 4f + expand * 0.9f,
                    18f + expand * 0.4f
                )
                canvas.drawPath(path, fillPaint)
            }
            CosmeticsRenderer.traceRoundRectPath(
                path,
                2f,
                2f,
                GameConstants.LOGICAL_W - 4f,
                GameConstants.LOGICAL_H - 4f,
                18f
            )
            fillPaint.color = bgDef.folioMid
            canvas.drawPath(path, fillPaint)
        }

        // Clip interior of folio sheet
        canvas.save()
        CosmeticsRenderer.traceRoundRectPath(
            clipPath,
            0f,
            0f,
            GameConstants.LOGICAL_W,
            GameConstants.LOGICAL_H,
            if (showCardShadow) 18f else 0f
        )
        canvas.clipPath(clipPath)

        // 3. Themed background surface + motif artwork + cached cellulose grain
        val heat = ((s.combo - 2f) / 10f).coerceIn(0f, 1f)
        val fayd = if (s.faydRatio > 0f) 0.85f + sin(s.time * 5.2f) * 0.15f else 0f
        CosmeticsRenderer.drawThemedBackgroundSurface(
            canvas,
            GameConstants.LOGICAL_W,
            GameConstants.LOGICAL_H,
            bgDef,
            s.time,
            heat,
            fayd,
            ensurePaperShader()
        )

        // 4. Dried fading ink splatters
        drawInkStains(canvas, s.stains, bgDef.isDark)

        // 5. Etched wave roman watermark
        if (s.waveBannerAlpha > 0.01f && s.phase != GamePhase.START) {
            drawWaveWatermark(canvas, s.wave, s.waveBannerAlpha, bgDef)
        }

        // 6. Start screen orbiting halo behind monumental live ن
        if (s.vessel.startBlend > 0.01f) {
            drawStartHalo(canvas, s.time, s.vessel.startBlend, bgDef)
        }

        // 7. Illuminated double-ruled border & corner arabesques
        drawFolioFrame(canvas, s, bgDef)

        // 8. Danger margin line
        val playAlpha = 1f - s.vessel.startBlend
        if (playAlpha > 0.02f) {
            drawDangerMargin(canvas, s.time, s.dangerLevel, playAlpha, bgDef)
        }

        // 9. Expanding calligraphic shockwaves
        drawShockwaves(canvas, s.rings)

        // 10. Aim preview parabolic dotted curve
        if (playAlpha > 0.35f && s.phase == GamePhase.PLAYING) {
            val master = s.orbs.firstOrNull { it.isMaster && (it.docked || it.cradledTimer > 0f) }
            if (master != null) {
                drawAimPreview(canvas, master.x, master.y, s.launchAngle, s.launchSpeed, s.time, bgDef)
            }
        }

        // 11. Crimson drop telegraph guide lines
        for (i in s.tiles.indices) {
            val t = s.tiles[i]
            if (t.kind == TileKind.CRIMSON && t.telegraph > 0.02f) {
                drawTelegraphLine(canvas, t)
            }
        }

        // 12. Geometric illuminated target seals
        for (i in s.tiles.indices) {
            drawTile(canvas, s.tiles[i], s.time, s.anyBlaze)
        }

        // 13. Falling ink drops, cinder drips & parried counter sparks
        drawInkDrops(canvas, s.inkDrops, s.time)
        drawCinderDrips(canvas, s.cinderDrips, s.time)
        drawCounterSparks(canvas, s.counterSparks)

        // 14. Suspended calligraphic snap slashes
        drawBrushSlashes(canvas, s.slashes, crescentDef)

        // 15. Diegetic parry timing rim shimmer hugging ن
        if (playAlpha > 0.5f && s.vessel.parryProximity > 0.04f) {
            drawParryRimHint(canvas, s.vessel, crescentDef.stats.catchWidthScale)
        }

        // 16. Player crescent vessel
        drawHeroCrescent(canvas, s.vessel, s.time, s.faydRatio > 0f, crescentDef, bgDef.isDark)

        // 17. Nuqta diamond/relic orbs & silk trails
        for (i in s.orbs.indices) {
            if (!s.orbs[i].isMaster) {
                drawOrb(canvas, s.orbs[i], s.time, s.vessel.startBlend, stoneDef)
            }
        }
        val masterOrb = s.orbs.firstOrNull { it.isMaster }
        if (masterOrb != null) {
            drawOrb(canvas, masterOrb, s.time, s.vessel.startBlend, stoneDef)
        }

        // 18. Juice particles
        drawParticles(canvas, s.particles)

        // 19. Floating callouts
        drawCallouts(canvas, s.callouts, bgDef)

        // 21. Edge luminous pulses
        if (s.snapFlash > 0.01f) {
            val r = GameConstants.LOGICAL_H * 0.72f
            shaderPaint.shader = RadialGradient(
                GameConstants.LOGICAL_W * 0.5f,
                GameConstants.CRESCENT_Y,
                max(10f, r),
                intArrayOf(
                    Color.argb((s.snapFlash * 0.28f * 255f).toInt().coerceIn(0, 255), 255, 224, 130),
                    Color.argb((s.snapFlash * 0.06f * 255f).toInt().coerceIn(0, 255), 255, 206, 92)
                ),
                floatArrayOf(0.07f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, GameConstants.LOGICAL_W, GameConstants.LOGICAL_H, shaderPaint)
        }

        if (s.hurtVignette > 0.01f) {
            val r = GameConstants.LOGICAL_H * 0.66f
            shaderPaint.shader = RadialGradient(
                GameConstants.LOGICAL_W * 0.5f,
                GameConstants.LOGICAL_H * 0.5f,
                max(10f, r),
                intArrayOf(
                    Color.argb(0, 177, 38, 38),
                    Color.argb((s.hurtVignette * 0.42f * 255f).toInt().coerceIn(0, 255), 148, 22, 26)
                ),
                floatArrayOf(0.25f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, GameConstants.LOGICAL_W, GameConstants.LOGICAL_H, shaderPaint)
        }

        canvas.restore() // end folio clip

        if (showCardShadow) {
            CosmeticsRenderer.traceRoundRectPath(
                path,
                0.75f,
                0.75f,
                GameConstants.LOGICAL_W - 1.5f,
                GameConstants.LOGICAL_H - 1.5f,
                18f
            )
            strokePaint.shader = null
            strokePaint.pathEffect = null
            strokePaint.color = if (s.faydRatio > 0f) Color.argb(224, 255, 222, 128) else bgDef.frameOuter
            strokePaint.strokeWidth = 1.6f
            canvas.drawPath(path, strokePaint)
        }

        canvas.restore() // end logical folio transform

        // 20. Soft ambient floating motes across entire viewport
        drawAmbientMotes(canvas, m, s.motes, s.time, s.faydRatio > 0f, bgDef)

        canvas.restore()
    }

    private fun drawOuterSpread(
        canvas: Canvas,
        m: ViewportMetrics,
        s: RenderState,
        bgDef: BackgroundDef
    ) {
        val outerR = max(16f, max(m.viewW, m.viewH) * 0.82f)
        shaderPaint.shader = RadialGradient(
            m.viewW * 0.5f,
            m.viewH * 0.42f,
            outerR,
            intArrayOf(bgDef.outerCenter, bgDef.outerMid, bgDef.outerEdge),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, m.viewW, m.viewH, shaderPaint)

        val sideSpace = m.folioX
        if (sideSpace > 72f) {
            strokePaint.shader = null
            strokePaint.pathEffect = null
            strokePaint.color = rgbAlpha(bgDef.outerInlayRgb, 0.12f)
            strokePaint.strokeWidth = 1f
            val spacing = 84f
            val startY = (m.viewH % spacing) * 0.5f
            for (side in intArrayOf(-1, 1)) {
                val cx = if (side < 0) sideSpace * 0.5f else m.folioX + m.folioW + sideSpace * 0.5f
                canvas.drawLine(cx, 28f, cx, m.viewH - 28f, strokePaint)
                var y = startY + spacing * 0.5f
                while (y < m.viewH - 36f) {
                    CosmeticsRenderer.drawOctagram(
                        canvas,
                        cx,
                        y,
                        16f,
                        s.time * 0.08f * (if (side < 0) 1f else -1f),
                        rgbAlpha(bgDef.outerInlayRgb, 0.12f),
                        1f
                    )
                    y += spacing
                }
                CosmeticsRenderer.drawOctagram(
                    canvas,
                    cx,
                    m.viewH * 0.5f,
                    min(68f, sideSpace * 0.34f),
                    s.time * 0.04f * (if (side < 0) 1f else -1f),
                    rgbAlpha(bgDef.outerInlayRgb, 0.16f),
                    1f
                )
            }
        }
    }

    private fun drawStartHalo(
        canvas: Canvas,
        time: Float,
        blend: Float,
        bgDef: BackgroundDef
    ) {
        val cx = GameConstants.LOGICAL_W * 0.5f
        val cy = GameConstants.LOGICAL_H * 0.445f
        val alphaInt = (blend * 255f).toInt().coerceIn(0, 255)

        shaderPaint.shader = RadialGradient(
            cx, cy, 168f,
            intArrayOf(
                multiplyAlpha(bgDef.haloInner, blend),
                multiplyAlpha(bgDef.haloMid, blend),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.11f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, 168f, shaderPaint)

        canvas.save()
        canvas.translate(cx, cy)
        strokePaint.shader = null
        strokePaint.pathEffect = null
        strokePaint.color = multiplyAlpha(bgDef.frameOuter, blend)
        strokePaint.strokeWidth = 1.6f
        canvas.drawCircle(0f, 0f, 130f, strokePaint)

        strokePaint.color = multiplyAlpha(bgDef.frameInner, blend)
        strokePaint.strokeWidth = 1f
        strokePaint.pathEffect = haloDashEffect
        canvas.drawCircle(0f, 0f, 142f, strokePaint)
        strokePaint.pathEffect = null

        canvas.rotate(Math.toDegrees((time * 0.14f).toDouble()).toFloat())
        for (i in 0 until 16) {
            val a = (i / 16f) * (PI * 2.0).toFloat()
            val r = if (i % 2 == 0) 130f else 142f
            val px = cos(a) * r
            val py = sin(a) * r
            val sz = if (i % 2 == 0) 4.2f else 2.3f
            fillPaint.color = multiplyAlpha(if (i % 2 == 0) bgDef.cornerFill else bgDef.frameOuter, blend)
            canvas.save()
            canvas.translate(px, py)
            canvas.rotate(Math.toDegrees((a + PI * 0.25).toDouble()).toFloat())
            canvas.drawRect(-sz * 0.5f, -sz * 0.5f, sz * 0.5f, sz * 0.5f, fillPaint)
            canvas.restore()
        }
        canvas.restore()

        val orbitCount = 6
        for (i in 0 until orbitCount) {
            val a = (i.toFloat() / orbitCount) * (PI * 2.0).toFloat() + time * 0.26f
            val ox = cx + cos(a) * 194f
            val oy = cy + sin(a) * 172f
            val isSun = i % 2 == 0
            val pulse = 0.92f + sin(time * 2.2f + i) * 0.08f
            val orbAlpha = (blend * (if (bgDef.isDark) 0.56f else 0.42f) * 255f).toInt().coerceIn(0, 255)
            if (orbAlpha <= 0) continue

            canvas.save()
            canvas.translate(ox, oy)
            canvas.scale(pulse * 0.56f, pulse * 0.56f)
            canvas.saveLayerAlpha(-40f, -40f, 40f, 40f, orbAlpha)
            if (isSun) {
                drawShamsaBody(canvas, 22f, time * 0.5f + i, 0f)
            } else {
                drawInkSealBody(canvas, 18f, 0f)
            }
            canvas.restore()
            canvas.restore()
        }
        @Suppress("UNUSED_VARIABLE")
        val unused = alphaInt
    }

    private fun drawFolioFrame(
        canvas: Canvas,
        s: RenderState,
        bgDef: BackgroundDef
    ) {
        val fayd = s.faydRatio > 0f
        val outerStroke = if (fayd) Color.argb(230, 255, 214, 102) else bgDef.frameOuter
        val innerStroke = if (fayd) Color.argb(148, 243, 196, 93) else bgDef.frameInner

        strokePaint.shader = null
        strokePaint.pathEffect = null
        strokePaint.color = outerStroke
        strokePaint.strokeWidth = if (fayd) 2.1f else 1.5f
        CosmeticsRenderer.traceRoundRectPath(
            path,
            GameConstants.ARENA_LEFT - 7f,
            GameConstants.ARENA_TOP - 6f,
            GameConstants.ARENA_RIGHT - GameConstants.ARENA_LEFT + 14f,
            GameConstants.ARENA_BOTTOM - GameConstants.ARENA_TOP + 10f,
            10f
        )
        canvas.drawPath(path, strokePaint)

        strokePaint.color = innerStroke
        strokePaint.strokeWidth = 1f
        CosmeticsRenderer.traceRoundRectPath(
            path,
            GameConstants.ARENA_LEFT,
            GameConstants.ARENA_TOP,
            GameConstants.ARENA_RIGHT - GameConstants.ARENA_LEFT,
            GameConstants.ARENA_BOTTOM - GameConstants.ARENA_TOP + 2f,
            6f
        )
        canvas.drawPath(path, strokePaint)

        val corners = arrayOf(
            floatArrayOf(GameConstants.ARENA_LEFT - 7f, GameConstants.ARENA_TOP - 6f),
            floatArrayOf(GameConstants.ARENA_RIGHT + 7f, GameConstants.ARENA_TOP - 6f),
            floatArrayOf(GameConstants.ARENA_LEFT - 7f, GameConstants.ARENA_BOTTOM + 4f),
            floatArrayOf(GameConstants.ARENA_RIGHT + 7f, GameConstants.ARENA_BOTTOM + 4f)
        )
        val fillCol = if (fayd) GameConstants.Palette.goldLight else bgDef.cornerFill
        for (c in corners) {
            canvas.save()
            canvas.translate(c[0], c[1])
            canvas.rotate(45f)
            fillPaint.color = fillCol
            canvas.drawRect(-3.6f, -3.6f, 3.6f, 3.6f, fillPaint)
            fillPaint.color = bgDef.cornerCore
            canvas.drawRect(-1.4f, -1.4f, 1.4f, 1.4f, fillPaint)
            canvas.restore()
        }

        val midX = GameConstants.LOGICAL_W * 0.5f
        fillPaint.color = if (fayd) GameConstants.Palette.goldLight else bgDef.frameOuter
        path.reset()
        path.moveTo(midX - 18f, GameConstants.ARENA_TOP - 6f)
        path.quadTo(midX, GameConstants.ARENA_TOP - 15f, midX + 18f, GameConstants.ARENA_TOP - 6f)
        path.lineTo(midX + 10f, GameConstants.ARENA_TOP - 6f)
        path.quadTo(midX, GameConstants.ARENA_TOP - 11f, midX - 10f, GameConstants.ARENA_TOP - 6f)
        path.close()
        canvas.drawPath(path, fillPaint)
    }

    private fun drawDangerMargin(
        canvas: Canvas,
        time: Float,
        dangerLevel: Float,
        alphaScale: Float,
        bgDef: BackgroundDef
    ) {
        val pulse = if (dangerLevel > 0f) 0.5f + 0.5f * sin(time * (5f + dangerLevel * 9f)) else 0f
        val baseAlpha = (0.2f + dangerLevel * 0.42f + pulse * dangerLevel * 0.26f) * alphaScale
        val neutralRgb = if (bgDef.isDark) bgDef.watermarkRgb else "146, 102, 44"

        strokePaint.shader = null
        strokePaint.color = if (dangerLevel > 0.15f) {
            Color.argb((baseAlpha * 255f).toInt().coerceIn(0, 255), 232, 62, 62)
        } else {
            rgbAlpha(neutralRgb, baseAlpha)
        }
        strokePaint.strokeWidth = if (dangerLevel > 0.35f) 1.5f else 1f
        strokePaint.pathEffect = dangerDashEffect
        canvas.drawLine(
            GameConstants.ARENA_LEFT + 10f,
            GameConstants.DANGER_LINE_Y,
            GameConstants.ARENA_RIGHT - 10f,
            GameConstants.DANGER_LINE_Y,
            strokePaint
        )
        strokePaint.pathEffect = null

        fillPaint.color = if (dangerLevel > 0.15f) {
            Color.argb((min(0.92f, baseAlpha + 0.18f) * 255f).toInt().coerceIn(0, 255), 232, 62, 62)
        } else {
            rgbAlpha(neutralRgb, baseAlpha + 0.08f)
        }
        for (x in floatArrayOf(GameConstants.ARENA_LEFT + 6f, GameConstants.ARENA_RIGHT - 6f)) {
            canvas.save()
            canvas.translate(x, GameConstants.DANGER_LINE_Y)
            canvas.rotate(45f)
            canvas.drawRect(-2.6f, -2.6f, 2.6f, 2.6f, fillPaint)
            canvas.restore()
        }

        if (dangerLevel > 0.35f) {
            val gAlpha = ((dangerLevel - 0.35f) * (0.18f + pulse * 0.14f) * 255f).toInt().coerceIn(0, 255)
            shaderPaint.shader = LinearGradient(
                0f, GameConstants.DANGER_LINE_Y - 38f,
                0f, GameConstants.DANGER_LINE_Y + 6f,
                intArrayOf(Color.argb(0, 220, 48, 48), Color.argb(gAlpha, 220, 48, 48)),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(
                GameConstants.ARENA_LEFT + 1f,
                GameConstants.DANGER_LINE_Y - 38f,
                GameConstants.ARENA_RIGHT - 1f,
                GameConstants.DANGER_LINE_Y + 6f,
                shaderPaint
            )
        }
    }

    private fun drawWaveWatermark(
        canvas: Canvas,
        wave: Int,
        alpha: Float,
        bgDef: BackgroundDef
    ) {
        val a = (alpha * (if (bgDef.isDark) 0.34f else 0.24f)).coerceIn(0f, 1f)
        textPaint.color = rgbAlpha(bgDef.watermarkRgb, a)
        textPaint.style = Paint.Style.FILL
        textPaint.textAlign = Paint.Align.CENTER

        textPaint.typeface = jakartaExtraBold
        textPaint.textSize = 13f
        val y1 = GameConstants.LOGICAL_H * 0.515f - 32f
        val fm1 = textPaint.fontMetrics
        canvas.drawText("FOLIO", GameConstants.LOGICAL_W * 0.5f, y1 - (fm1.ascent + fm1.descent) * 0.5f, textPaint)

        textPaint.typeface = amiriBold
        textPaint.textSize = 62f
        val y2 = GameConstants.LOGICAL_H * 0.515f + 12f
        val fm2 = textPaint.fontMetrics
        canvas.drawText(
            GameConstants.toRoman(wave),
            GameConstants.LOGICAL_W * 0.5f,
            y2 - (fm2.ascent + fm2.descent) * 0.5f,
            textPaint
        )
    }

    private fun drawInkStains(canvas: Canvas, stains: List<InkStain>, isDark: Boolean) {
        if (stains.isEmpty()) return
        fillPaint.shader = null
        for (i in stains.indices) {
            val st = stains[i]
            val t = st.life / st.maxLife
            val fade = if (t > 0.85f) (1f - t) / 0.15f else min(1f, t * 1.45f)
            val a = (st.alpha * fade * (if (isDark) 1.55f else 1f) * 255f).toInt().coerceIn(0, 255)
            fillPaint.color = Color.argb(a, Color.red(st.colorInt), Color.green(st.colorInt), Color.blue(st.colorInt))
            for (l in st.lobes) {
                canvas.drawCircle(st.x + l.ox, st.y + l.oy, l.r, fillPaint)
            }
        }
    }

    private fun drawAimPreview(
        canvas: Canvas,
        startX: Float,
        startY: Float,
        angle: Float,
        speed: Float,
        time: Float,
        bgDef: BackgroundDef
    ) {
        var x = startX
        var y = startY
        var vx = sin(angle) * speed
        var vy = -cos(angle) * speed
        val stepDt = 0.024f
        val minX = GameConstants.ARENA_LEFT + GameConstants.NUQTA_RADIUS
        val maxX = GameConstants.ARENA_RIGHT - GameConstants.NUQTA_RADIUS

        val beadCount = 16
        val phaseShift = (time * 3.4f) % 1f

        x += vx * stepDt * phaseShift
        y += vy * stepDt * phaseShift
        vy += GameConstants.GRAVITY * stepDt * phaseShift

        for (i in 0 until beadCount) {
            x += vx * stepDt
            y += vy * stepDt
            vy += GameConstants.GRAVITY * stepDt

            if (x < minX) {
                x = minX + (minX - x)
                vx = -vx
            } else if (x > maxX) {
                x = maxX - (x - maxX)
                vx = -vx
            }
            if (y < GameConstants.ARENA_TOP + GameConstants.NUQTA_RADIUS) break

            val fade = (1f - i.toFloat() / beadCount) * 0.78f
            val sz = (1f - i.toFloat() / beadCount) * 3.8f + 1.5f

            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(45f)
            fillPaint.color = rgbAlpha(bgDef.aimOuterRgb, fade)
            canvas.drawRect(-sz, -sz, sz, sz, fillPaint)
            fillPaint.color = rgbAlpha(bgDef.aimInnerRgb, fade * 0.8f)
            canvas.drawRect(-sz * 0.45f, -sz * 0.45f, sz * 0.45f, sz * 0.45f, fillPaint)
            canvas.restore()
        }
    }

    private fun drawTelegraphLine(canvas: Canvas, t: Tile) {
        val p = t.telegraph
        val topA = ((0.18f + p * 0.56f) * 255f).toInt().coerceIn(0, 255)
        val botA = ((p * 0.14f) * 255f).toInt().coerceIn(0, 255)
        strokePaint.shader = LinearGradient(
            t.x, t.y + t.radius, t.x, GameConstants.CRESCENT_Y,
            intArrayOf(Color.argb(topA, 198, 42, 42), Color.argb(botA, 198, 42, 42)),
            null,
            Shader.TileMode.CLAMP
        )
        strokePaint.strokeWidth = 1f + p * 1.1f
        strokePaint.pathEffect = dashEffect
        canvas.drawLine(t.x, t.y + t.radius * 0.9f, t.x, GameConstants.CRESCENT_Y + 8f, strokePaint)
        strokePaint.shader = null
        strokePaint.pathEffect = null

        val dropR = 2.5f + p * 5f
        fillPaint.color = GameConstants.Palette.crimsonBright
        canvas.drawCircle(t.x, t.y + t.radius + 3f + p * 5f, dropR, fillPaint)
    }

    private fun drawTile(canvas: Canvas, t: Tile, time: Float, anyBlaze: Boolean) {
        if (t.scale <= 0.02f) return
        val jitter = if (t.kind == TileKind.CRIMSON && t.telegraph > 0.08f) {
            sin(time * 52f + t.id) * t.telegraph * 2.8f
        } else 0f
        val x = t.x + jitter
        val y = t.y + t.enteringOffset

        canvas.save()
        canvas.translate(x, y)
        canvas.scale(t.scale, t.scale)

        fillPaint.shader = null
        fillPaint.color = Color.argb(43, 20, 18, 12)
        canvas.drawCircle(2f, 5.5f, t.radius * 0.94f, fillPaint)

        when (t.kind) {
            TileKind.INK -> drawInkSealBody(canvas, t.radius, t.hitFlash)
            TileKind.SHAMSA -> {
                val breathe = 1f + sin(time * 3.8f + t.bobPhase) * 0.045f
                canvas.scale(breathe, breathe)
                drawShamsaBody(canvas, t.radius, t.angle, t.hitFlash)
            }
            TileKind.JADE -> drawJadeBody(canvas, t.radius, t.angle, t.hp < t.maxHp, t.crackSeed, t.hitFlash)
            TileKind.CRIMSON -> drawCrimsonThornBody(canvas, t.radius, t.angle, t.telegraph, anyBlaze, time, t.hitFlash)
        }
        canvas.restore()
    }

    private fun drawInkSealBody(canvas: Canvas, r: Float, hitFlash: Float) {
        shaderPaint.shader = RadialGradient(
            -r * 0.28f, -r * 0.32f, max(2f, r),
            intArrayOf(Color.parseColor("#2B548C"), GameConstants.Palette.lapisTile, GameConstants.Palette.lapisTileDark),
            floatArrayOf(0.1f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, r, shaderPaint)

        strokePaint.shader = null
        strokePaint.pathEffect = null
        strokePaint.color = Color.argb(184, 227, 174, 72)
        strokePaint.strokeWidth = 1.6f
        canvas.drawCircle(0f, 0f, r, strokePaint)

        strokePaint.color = Color.argb(92, 246, 224, 166)
        strokePaint.strokeWidth = 0.9f
        canvas.drawCircle(0f, 0f, r * 0.68f, strokePaint)

        canvas.save()
        canvas.rotate(45f)
        fillPaint.color = Color.argb(217, 243, 196, 93)
        val d = r * 0.27f
        canvas.drawRect(-d, -d, d, d, fillPaint)
        canvas.restore()

        strokePaint.color = Color.argb(66, 255, 250, 238)
        strokePaint.strokeWidth = 2f
        strokePaint.strokeCap = Paint.Cap.ROUND
        val rArc = r * 0.8f
        rectF.set(-rArc, -rArc, rArc, rArc)
        val startDeg = Math.toDegrees(-PI * 0.82).toFloat()
        val sweepDeg = Math.toDegrees(PI * 0.48).toFloat()
        canvas.drawArc(rectF, startDeg, sweepDeg, false, strokePaint)

        if (hitFlash > 0.02f) {
            fillPaint.color = Color.argb((hitFlash * 0.75f * 255f).toInt().coerceIn(0, 255), 255, 246, 220)
            canvas.drawCircle(0f, 0f, r, fillPaint)
        }
    }

    private fun drawShamsaBody(canvas: Canvas, r: Float, angleRad: Float, hitFlash: Float) {
        shaderPaint.shader = RadialGradient(
            0f, 0f, max(2f, r * 1.48f),
            intArrayOf(Color.argb(107, 243, 196, 93), Color.argb(0, 243, 196, 93)),
            floatArrayOf(0.25f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, r * 1.48f, shaderPaint)

        canvas.save()
        canvas.rotate(Math.toDegrees(angleRad.toDouble()).toFloat())
        val points = 12
        val outer = r * 1.08f
        val inner = r * 0.76f
        path.reset()
        for (i in 0 until points * 2) {
            val rad = if (i % 2 == 0) outer else inner
            val a = (i.toFloat() / (points * 2)) * (PI * 2.0).toFloat()
            val px = cos(a) * rad
            val py = sin(a) * rad
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()

        shaderPaint.shader = RadialGradient(
            -r * 0.22f, -r * 0.24f, max(2f, outer),
            intArrayOf(Color.parseColor("#FFF2BE"), GameConstants.Palette.goldLight, Color.parseColor("#BD7B14")),
            floatArrayOf(0.05f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, shaderPaint)

        strokePaint.color = Color.parseColor("#7D4F09")
        strokePaint.strokeWidth = 1.4f
        canvas.drawPath(path, strokePaint)

        fillPaint.color = GameConstants.Palette.lapisInk
        canvas.drawCircle(0f, 0f, r * 0.46f, fillPaint)
        strokePaint.color = GameConstants.Palette.goldBright
        strokePaint.strokeWidth = 1.3f
        canvas.drawCircle(0f, 0f, r * 0.46f, strokePaint)

        canvas.rotate(45f)
        fillPaint.color = Color.parseColor("#FFF6D4")
        val d = r * 0.25f
        canvas.drawRect(-d, -d, d, d, fillPaint)
        canvas.restore()

        if (hitFlash > 0.02f) {
            fillPaint.color = Color.argb((hitFlash * 0.8f * 255f).toInt().coerceIn(0, 255), 255, 255, 240)
            canvas.drawCircle(0f, 0f, r, fillPaint)
        }
    }

    private fun drawJadeBody(
        canvas: Canvas,
        r: Float,
        angleRad: Float,
        cracked: Boolean,
        crackSeed: Float,
        hitFlash: Float
    ) {
        canvas.save()
        canvas.rotate(Math.toDegrees((angleRad + if (cracked) 0.14f else 0f).toDouble()).toFloat())

        val sides = 8
        path.reset()
        for (i in 0 until sides) {
            val a = (i.toFloat() / sides) * (PI * 2.0).toFloat() + (PI / 8.0).toFloat()
            val rad = if (i % 2 == 0) r * 1.05f else r * 0.9f
            val px = cos(a) * rad
            val py = sin(a) * rad
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()

        shaderPaint.shader = LinearGradient(
            -r, -r, r, r,
            if (cracked) {
                intArrayOf(Color.parseColor("#44C8BB"), Color.parseColor("#1E8D83"), Color.parseColor("#125A54"))
            } else {
                intArrayOf(GameConstants.Palette.jadeBright, GameConstants.Palette.jadeMid, GameConstants.Palette.jadeDeep)
            },
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, shaderPaint)

        strokePaint.color = if (cracked) GameConstants.Palette.goldBright else Color.parseColor("#DFAA40")
        strokePaint.strokeWidth = if (cracked) 1.7f else 2.5f
        canvas.drawPath(path, strokePaint)

        val inner = r * 0.54f
        strokePaint.color = Color.argb(112, 218, 255, 248)
        strokePaint.strokeWidth = 1.2f
        val halfBox = inner * 0.72f
        canvas.drawRect(-halfBox, -halfBox, halfBox, halfBox, strokePaint)

        if (!cracked) {
            fillPaint.color = GameConstants.Palette.goldBright
            canvas.drawCircle(-4.5f, 0f, 2.3f, fillPaint)
            canvas.drawCircle(4.5f, 0f, 2.3f, fillPaint)
        } else {
            canvas.save()
            canvas.rotate(Math.toDegrees(crackSeed.toDouble()).toFloat())
            strokePaint.color = Color.parseColor("#FFE79A")
            strokePaint.strokeWidth = 1.8f
            strokePaint.strokeCap = Paint.Cap.ROUND
            val crack = Path()
            crack.moveTo(-r * 0.78f, -r * 0.22f)
            crack.lineTo(-r * 0.14f, r * 0.06f)
            crack.lineTo(r * 0.24f, -r * 0.18f)
            crack.lineTo(r * 0.76f, r * 0.26f)
            crack.moveTo(-r * 0.14f, r * 0.06f)
            crack.lineTo(-r * 0.34f, r * 0.68f)
            canvas.drawPath(crack, strokePaint)
            canvas.restore()
        }

        if (hitFlash > 0.02f) {
            fillPaint.color = Color.argb((hitFlash * 0.85f * 255f).toInt().coerceIn(0, 255), 255, 252, 232)
            canvas.drawPath(path, fillPaint)
        }
        canvas.restore()
    }

    private fun drawCrimsonThornBody(
        canvas: Canvas,
        r: Float,
        angleRad: Float,
        telegraph: Float,
        vulnerableToBlaze: Boolean,
        time: Float,
        hitFlash: Float
    ) {
        if (vulnerableToBlaze) {
            val pulse = 0.55f + 0.45f * sin(time * 16f)
            strokePaint.color = Color.argb(((0.48f + pulse * 0.42f) * 255f).toInt().coerceIn(0, 255), 255, 198, 72)
            strokePaint.strokeWidth = 2f
            strokePaint.pathEffect = blazeDashEffect
            canvas.save()
            canvas.rotate(Math.toDegrees((time * 2f).toDouble()).toFloat())
            canvas.drawCircle(0f, 0f, r * 1.24f, strokePaint)
            canvas.restore()
            strokePaint.pathEffect = null
        }

        canvas.save()
        canvas.rotate(Math.toDegrees(angleRad.toDouble()).toFloat())
        val spikes = 8
        val outer = r * (1.16f + telegraph * 0.09f)
        val inner = r * 0.58f
        path.reset()
        for (i in 0 until spikes * 2) {
            val rad = if (i % 2 == 0) outer else inner
            val a = (i.toFloat() / (spikes * 2)) * (PI * 2.0).toFloat()
            val px = cos(a) * rad
            val py = sin(a) * rad
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()

        shaderPaint.shader = RadialGradient(
            0f, 0f, max(2f, outer),
            intArrayOf(
                Color.parseColor(if (telegraph > 0.2f) "#FF8F6B" else "#E54E45"),
                GameConstants.Palette.crimsonMid,
                GameConstants.Palette.crimsonDeep
            ),
            floatArrayOf(0.05f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, shaderPaint)

        strokePaint.color = Color.parseColor("#3D0A0E")
        strokePaint.strokeWidth = 1.5f
        canvas.drawPath(path, strokePaint)

        canvas.rotate(45f)
        fillPaint.color = Color.parseColor(if (telegraph > 0.2f) "#FFF1C1" else "#FFAD8A")
        val d = r * (0.24f + telegraph * 0.08f)
        canvas.drawRect(-d, -d, d, d, fillPaint)

        if (hitFlash > 0.02f) {
            fillPaint.color = Color.argb((hitFlash * 0.85f * 255f).toInt().coerceIn(0, 255), 255, 224, 196)
            canvas.drawPath(path, fillPaint)
        }
        canvas.restore()
    }

    private fun drawInkDrops(canvas: Canvas, drops: List<InkDrop>, time: Float) {
        for (i in drops.indices) {
            val d = drops[i]
            val twinkle = 0.88f + 0.16f * sin(time * 9f + d.shimmerPhase)
            canvas.save()
            canvas.translate(d.x, d.y)
            canvas.scale(twinkle, twinkle)

            shaderPaint.shader = RadialGradient(
                0f, 0f, max(2f, d.radius * 2.3f),
                intArrayOf(Color.argb(140, 243, 196, 93), Color.argb(0, 243, 196, 93)),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(0f, 0f, d.radius * 2.3f, shaderPaint)

            path.reset()
            path.moveTo(0f, -d.radius * 1.45f)
            path.quadTo(d.radius * 1.1f, -d.radius * 0.1f, 0f, d.radius * 1.05f)
            path.quadTo(-d.radius * 1.1f, -d.radius * 0.1f, 0f, -d.radius * 1.45f)
            path.close()

            fillPaint.color = GameConstants.Palette.goldLight
            canvas.drawPath(path, fillPaint)
            strokePaint.color = GameConstants.Palette.goldDeep
            strokePaint.strokeWidth = 1f
            canvas.drawPath(path, strokePaint)

            fillPaint.color = Color.parseColor("#FFF9DF")
            canvas.drawCircle(-d.radius * 0.22f, d.radius * 0.08f, d.radius * 0.34f, fillPaint)
            canvas.restore()
        }
    }

    private fun drawCinderDrips(canvas: Canvas, drips: List<CinderDrip>, time: Float) {
        for (i in drips.indices) {
            val c = drips[i]
            val wobble = sin(time * 22f + c.phase) * 0.12f
            canvas.save()
            canvas.translate(c.x, c.y)
            canvas.rotate(Math.toDegrees(wobble.toDouble()).toFloat())

            shaderPaint.shader = LinearGradient(
                0f, 0f, 0f, -24f,
                intArrayOf(Color.argb(184, 224, 71, 64), Color.argb(0, 224, 71, 64)),
                null,
                Shader.TileMode.CLAMP
            )
            path.reset()
            path.moveTo(-c.radius * 0.85f, 0f)
            path.lineTo(0f, -24f)
            path.lineTo(c.radius * 0.85f, 0f)
            path.close()
            canvas.drawPath(path, shaderPaint)

            path.reset()
            path.moveTo(0f, c.radius * 1.55f)
            path.quadTo(c.radius * 1.18f, 0f, 0f, -c.radius * 1.15f)
            path.quadTo(-c.radius * 1.18f, 0f, 0f, c.radius * 1.55f)
            path.close()
            fillPaint.color = GameConstants.Palette.crimsonMid
            canvas.drawPath(path, fillPaint)
            strokePaint.color = Color.parseColor("#4A0C10")
            strokePaint.strokeWidth = 1.2f
            canvas.drawPath(path, strokePaint)

            fillPaint.color = Color.parseColor("#FFE0B5")
            canvas.drawCircle(0f, c.radius * 0.28f, c.radius * 0.36f, fillPaint)
            canvas.restore()
        }
    }

    private fun drawCounterSparks(canvas: Canvas, sparks: List<CounterSpark>) {
        strokePaint.shader = null
        strokePaint.pathEffect = null
        strokePaint.strokeCap = Paint.Cap.ROUND
        for (i in sparks.indices) {
            val sp = sparks[i]
            if (sp.trail.size > 1) {
                for (j in 1 until sp.trail.size) {
                    val p0 = sp.trail[j - 1]
                    val p1 = sp.trail[j]
                    val frac = j.toFloat() / sp.trail.size
                    strokePaint.color = Color.argb((frac * 0.82f * 255f).toInt().coerceIn(0, 255), 255, 198, 72)
                    strokePaint.strokeWidth = frac * 9f
                    canvas.drawLine(p0.first, p0.second, p1.first, p1.second, strokePaint)
                }
            }
            canvas.save()
            canvas.translate(sp.x, sp.y)
            canvas.rotate(45f)
            fillPaint.color = GameConstants.Palette.blazeWhite
            canvas.drawRect(-7f, -7f, 7f, 7f, fillPaint)
            strokePaint.color = GameConstants.Palette.blazeFlame
            strokePaint.strokeWidth = 2f
            canvas.drawRect(-7f, -7f, 7f, 7f, strokePaint)
            canvas.restore()
        }
    }

    private fun drawBrushSlashes(
        canvas: Canvas,
        slashes: List<BrushSlash>,
        crescentDef: CrescentDef
    ) {
        val (edgeCol, coreCol) = crescentDef.slashColors
        for (i in slashes.indices) {
            val sl = slashes[i]
            val frac = sl.life / sl.maxLife
            val lift = (1f - frac) * (if (sl.perfect) 38f else 22f)
            val spread = 1f + (1f - frac) * (if (sl.perfect) 0.36f else 0.18f)
            val alphaMult = (frac * (if (sl.perfect) 0.92f else 0.6f)).coerceIn(0f, 1f)

            canvas.save()
            canvas.translate(sl.x, sl.y - lift)
            canvas.rotate(Math.toDegrees(sl.tilt.toDouble()).toFloat())
            canvas.scale(spread, 1f)

            val hw = sl.width
            path.reset()
            path.moveTo(-hw, 8f)
            path.quadTo(0f, if (sl.perfect) -30f else -18f, hw, 8f)
            path.quadTo(0f, if (sl.perfect) -15f else -9f, -hw, 8f)
            path.close()

            val eCol = multiplyAlpha(if (sl.perfect) GameConstants.Palette.goldBright else edgeCol, alphaMult)
            val cCol = multiplyAlpha(if (sl.perfect) Color.WHITE else coreCol, alphaMult)
            shaderPaint.shader = LinearGradient(
                -hw, 0f, hw, 0f,
                intArrayOf(Color.TRANSPARENT, eCol, cCol, eCol, Color.TRANSPARENT),
                floatArrayOf(0f, 0.24f, 0.5f, 0.76f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, shaderPaint)
            canvas.restore()
        }
    }

    private fun drawParryRimHint(canvas: Canvas, v: CrescentVessel, widthScale: Float = 1f) {
        val p = v.parryProximity
        val locked = p > 0.64f
        canvas.save()
        canvas.translate(v.x, v.y + 4f)
        canvas.rotate(Math.toDegrees(v.tilt.toDouble()).toFloat())
        val radiusX = GameConstants.CRESCENT_HALF_W * widthScale * (1.28f - p * 0.22f)
        val radiusY = GameConstants.CRESCENT_DEPTH * (1.42f - p * 0.28f)
        strokePaint.shader = null
        strokePaint.pathEffect = null
        strokePaint.color = if (locked) {
            Color.argb(((0.46f + p * 0.48f) * 255f).toInt().coerceIn(0, 255), 243, 184, 52)
        } else {
            Color.argb((p * 0.42f * 255f).toInt().coerceIn(0, 255), 182, 128, 34)
        }
        strokePaint.strokeWidth = if (locked) 3.2f else 1.7f
        strokePaint.strokeCap = Paint.Cap.ROUND
        rectF.set(-radiusX, -2f - radiusY, radiusX, -2f + radiusY)
        val startDeg = Math.toDegrees(PI * 0.14).toFloat()
        val sweepDeg = Math.toDegrees(PI * 0.72).toFloat()
        canvas.drawArc(rectF, startDeg, sweepDeg, false, strokePaint)
        canvas.restore()
    }

    private fun drawHeroCrescent(
        canvas: Canvas,
        v: CrescentVessel,
        time: Float,
        faydActive: Boolean,
        crescentDef: CrescentDef,
        bgIsDark: Boolean
    ) {
        val scale = 1f + v.startBlend * 0.58f
        val heroBreatheY = v.startBlend * sin(time * 1.9f) * 4.5f
        val heroRock = v.startBlend * sin(time * 1.25f) * 0.042f
        val halfW = GameConstants.CRESCENT_HALF_W * crescentDef.stats.catchWidthScale
        val depth = GameConstants.CRESCENT_DEPTH

        canvas.save()
        canvas.translate(v.x, v.y + heroBreatheY)

        // Grounded elliptical shadow
        canvas.save()
        canvas.translate(0f, (depth * 1.48f - heroBreatheY * 0.35f) * scale)
        canvas.scale(1f, 0.24f)
        val shAlpha = if (bgIsDark) 0.44f else 0.26f - v.startBlend * 0.07f
        val shR = max(10f, halfW * 1.08f * scale)
        shaderPaint.shader = RadialGradient(
            0f, 0f, shR,
            intArrayOf(Color.argb((shAlpha * 255f).toInt().coerceIn(0, 255), 2, 6, 16), Color.argb(0, 2, 6, 16)),
            floatArrayOf(0.12f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, shR, shaderPaint)
        canvas.restore()

        canvas.scale(scale, scale)
        canvas.rotate(Math.toDegrees((v.tilt + heroRock).toDouble()).toFloat())

        val ready = v.vesselCharge >= 0.999f && v.startBlend < 0.2f
        val fillFrac = when {
            v.startBlend > 0.5f -> 0.34f
            faydActive -> 1f
            else -> v.vesselDisplay
        }

        CosmeticsRenderer.drawCrescentCosmetic(
            canvas,
            CrescentDrawOpts(
                halfW = halfW,
                depth = depth,
                squash = v.squash,
                fillFrac = fillFrac,
                wavePhase = v.vesselWavePhase,
                ready = ready,
                faydActive = faydActive,
                flash = v.flash,
                hurtFlash = v.hurtFlash,
                time = time,
                def = crescentDef
            )
        )
        canvas.restore()
    }

    private fun drawOrb(
        canvas: Canvas,
        orb: NuqtaOrb,
        time: Float,
        startBlend: Float,
        stoneDef: StoneDef
    ) {
        val isBlaze = orb.blazeCharges > 0 || orb.blazeGlow > 0.15f

        if (orb.trail.size > 2 && !orb.docked) {
            val n = orb.trail.size
            strokePaint.shader = null
            strokePaint.pathEffect = null
            strokePaint.strokeCap = Paint.Cap.ROUND
            for (i in 1 until n) {
                val p0 = orb.trail[i - 1]
                val p1 = orb.trail[i]
                val frac = i.toFloat() / (n - 1)
                val segBlaze = p1.blaze || isBlaze
                val width = orb.radius * (if (segBlaze) 1.54f else 1.08f) * frac.pow(1.35f)
                if (width < 0.6f) continue

                strokePaint.color = when {
                    !orb.isMaster -> Color.argb((frac * 0.44f * 255f).toInt().coerceIn(0, 255), 42, 168, 146)
                    segBlaze -> Color.argb((frac * 0.56f * 255f).toInt().coerceIn(0, 255), 238, 108, 28)
                    else -> rgbAlpha(stoneDef.trailOuter, frac * 0.46f)
                }
                strokePaint.strokeWidth = width
                canvas.drawLine(p0.x, p0.y, p1.x, p1.y, strokePaint)

                if (frac > 0.35f) {
                    strokePaint.color = when {
                        !orb.isMaster -> Color.argb((frac * 0.5f * 255f).toInt().coerceIn(0, 255), 178, 248, 232)
                        segBlaze -> Color.argb((frac * 0.74f * 255f).toInt().coerceIn(0, 255), 255, 240, 178)
                        else -> rgbAlpha(stoneDef.trailInner, frac * 0.58f)
                    }
                    strokePaint.strokeWidth = width * 0.36f
                    canvas.drawLine(p0.x, p0.y, p1.x, p1.y, strokePaint)
                }
            }
        }

        val scale = if (orb.isMaster) 1f + startBlend * 0.62f else 1f
        val hoverY = if (orb.isMaster) startBlend * sin(time * 2.4f + 0.8f) * 6.5f else 0f

        canvas.save()
        canvas.translate(orb.x, orb.y + hoverY)

        if (orb.cradledTimer > 0f) {
            val frac = min(1f, orb.cradledTimer / 0.68f)
            strokePaint.color = GameConstants.Palette.goldLight
            strokePaint.strokeWidth = 2.6f
            val rArc = orb.radius * 2.15f
            rectF.set(-rArc, -rArc, rArc, rArc)
            canvas.drawArc(rectF, -90f, (1f - frac) * 360f, false, strokePaint)
        }

        canvas.scale(scale, scale)

        val glowR = max(4f, orb.radius * (if (isBlaze) 3.2f else 2.5f))
        shaderPaint.shader = when {
            !orb.isMaster -> RadialGradient(
                0f, 0f, glowR,
                intArrayOf(Color.argb(133, 92, 224, 198), Color.argb(0, 42, 168, 146)),
                null,
                Shader.TileMode.CLAMP
            )
            isBlaze -> RadialGradient(
                0f, 0f, glowR,
                intArrayOf(Color.argb(219, 255, 232, 138), Color.argb(107, 234, 99, 29), Color.argb(0, 234, 99, 29)),
                floatArrayOf(0.05f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            else -> RadialGradient(
                0f, 0f, glowR,
                intArrayOf(rgbAlpha(stoneDef.glowRgb, 0.62f), rgbAlpha(stoneDef.glowRgb, 0f)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(0f, 0f, glowR, shaderPaint)

        if (startBlend > 0.1f) {
            fillPaint.color = Color.argb((0.18f * startBlend * 255f).toInt().coerceIn(0, 255), 8, 16, 32)
            rectF.set(-12f, 32f - 3.2f, 12f, 32f + 3.2f)
            canvas.drawOval(rectF, fillPaint)
        }

        val sqDeg = Math.toDegrees(orb.squashAngle.toDouble()).toFloat()
        canvas.rotate(sqDeg)
        canvas.scale(orb.squashX, orb.squashY)
        canvas.rotate(-sqDeg)

        val rot = if (orb.docked) {
            (PI * 0.25).toFloat() + sin(time * 2.1f) * 0.08f * startBlend
        } else {
            orb.angle
        }
        CosmeticsRenderer.drawStoneCosmetic(canvas, orb.radius, rot, time, stoneDef, isBlaze, !orb.isMaster)
        canvas.restore()

        // Orbiting sunfire sparks for Blaze piercing charges
        if (orb.isMaster && orb.blazeCharges > 0 && !orb.docked) {
            val orbitR = orb.radius + 8.5f
            fillPaint.color = Color.parseColor("#FFF6D6")
            strokePaint.color = GameConstants.Palette.blazeFlame
            strokePaint.strokeWidth = 1.2f
            for (i in 0 until orb.blazeCharges) {
                val a = time * 11f + (i.toFloat() / orb.blazeCharges) * (PI * 2.0).toFloat()
                val px = orb.x + cos(a) * orbitR
                val py = orb.y + sin(a) * orbitR
                canvas.save()
                canvas.translate(px, py)
                canvas.rotate(Math.toDegrees((a + PI * 0.25).toDouble()).toFloat())
                canvas.drawRect(-2.6f, -2.6f, 2.6f, 2.6f, fillPaint)
                canvas.drawRect(-2.6f, -2.6f, 2.6f, 2.6f, strokePaint)
                canvas.restore()
            }
        }
    }

    private fun drawShockwaves(canvas: Canvas, rings: List<ShockwaveRing>) {
        strokePaint.shader = null
        strokePaint.pathEffect = null
        for (i in rings.indices) {
            val r = rings[i]
            val frac = (r.life / r.maxLife).coerceIn(0f, 1f)
            val eased = 1f - (1f - (1f - frac)).pow(3)
            val rad = r.radius + (r.maxRadius - r.radius) * eased

            val col = multiplyAlpha(r.colorInt, frac * 0.78f)
            strokePaint.color = col
            strokePaint.strokeWidth = max(0.7f, r.lineWidth * frac)
            canvas.drawCircle(r.x, r.y, rad, strokePaint)

            if (r.ornate) {
                val ornCol = multiplyAlpha(r.colorInt, frac * 0.45f)
                val ornLw = max(0.6f, r.lineWidth * 0.55f * frac)
                CosmeticsRenderer.drawOctagram(
                    canvas, r.x, r.y, rad * 0.92f, (1f - frac) * 0.9f, ornCol, ornLw
                )
            }
        }
    }

    private fun drawParticles(canvas: Canvas, particles: List<Particle>) {
        fillPaint.shader = null
        strokePaint.shader = null
        strokePaint.pathEffect = null

        for (i in particles.indices) {
            val p = particles[i]
            val frac = max(0f, p.life / p.maxLife)
            val sz = p.endSize + (p.size - p.endSize) * frac
            if (sz <= 0.25f) continue

            val a = p.alpha * frac.pow(0.75f)
            val col = multiplyAlpha(p.colorInt, a)

            canvas.save()
            canvas.translate(p.x, p.y)
            canvas.rotate(Math.toDegrees(p.angle.toDouble()).toFloat())

            when (p.shape) {
                ParticleShape.CIRCLE -> {
                    fillPaint.color = col
                    canvas.drawCircle(0f, 0f, sz, fillPaint)
                }
                ParticleShape.DIAMOND -> {
                    fillPaint.color = col
                    canvas.drawRect(-sz * 0.72f, -sz * 0.72f, sz * 0.72f, sz * 0.72f, fillPaint)
                }
                ParticleShape.SHARD -> {
                    fillPaint.color = col
                    path.reset()
                    path.moveTo(0f, -sz * 1.45f)
                    path.lineTo(sz * 0.82f, sz * 0.95f)
                    path.lineTo(-sz * 0.68f, sz * 0.55f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                }
                ParticleShape.PETAL -> {
                    fillPaint.color = col
                    path.reset()
                    path.moveTo(0f, -sz * 1.4f)
                    path.quadTo(sz, 0f, 0f, sz * 1.4f)
                    path.quadTo(-sz, 0f, 0f, -sz * 1.4f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                }
                ParticleShape.SPARK -> {
                    fillPaint.color = col
                    canvas.drawRect(-sz * 1.9f, -sz * 0.34f, sz * 1.9f, sz * 0.34f, fillPaint)
                }
                ParticleShape.RINGDOT -> {
                    strokePaint.color = col
                    strokePaint.strokeWidth = 1.4f
                    canvas.drawCircle(0f, 0f, sz, strokePaint)
                }
            }
            canvas.restore()
        }
    }

    private fun drawCallouts(
        canvas: Canvas,
        callouts: List<FloatingCallout>,
        bgDef: BackgroundDef
    ) {
        textPaint.typeface = jakartaExtraBold
        textPaint.textAlign = Paint.Align.CENTER

        for (i in callouts.indices) {
            val c = callouts[i]
            val frac = (c.life / c.maxLife).coerceIn(0f, 1f)
            val enter = if (frac > 0.8f) 0.78f + ((1f - frac) / 0.2f) * 0.32f else 1f
            val fade = if (frac < 0.32f) frac / 0.32f else 1f

            canvas.save()
            canvas.translate(c.x, c.y)
            canvas.scale(enter, enter)

            val fillCol = if (bgDef.isDark && isDarkInkColor(c.colorInt)) {
                Color.parseColor("#FFF4D2")
            } else {
                c.colorInt
            }

            textPaint.textSize = c.size
            val fm = textPaint.fontMetrics
            val yBase = -(fm.ascent + fm.descent) * 0.5f

            textPaint.style = Paint.Style.STROKE
            textPaint.strokeWidth = 4f
            textPaint.strokeJoin = Paint.Join.ROUND
            textPaint.color = multiplyAlpha(bgDef.calloutStroke, fade)
            canvas.drawText(c.text, 0f, yBase, textPaint)

            textPaint.style = Paint.Style.FILL
            textPaint.color = multiplyAlpha(fillCol, fade)
            canvas.drawText(c.text, 0f, yBase, textPaint)

            if (c.subtext != null) {
                textPaint.textSize = 11f
                val fmSub = textPaint.fontMetrics
                val subY = c.size * 0.78f - (fmSub.ascent + fmSub.descent) * 0.5f

                textPaint.style = Paint.Style.STROKE
                textPaint.strokeWidth = 3f
                textPaint.color = multiplyAlpha(bgDef.calloutStroke, fade)
                canvas.drawText(c.subtext, 0f, subY, textPaint)

                textPaint.style = Paint.Style.FILL
                val subCol = if (bgDef.isDark) Color.parseColor("#FFE28A") else GameConstants.Palette.goldDeep
                textPaint.color = multiplyAlpha(subCol, fade)
                canvas.drawText(c.subtext, 0f, subY, textPaint)
            }

            canvas.restore()
        }
    }

    private fun drawAmbientMotes(
        canvas: Canvas,
        m: ViewportMetrics,
        motes: List<AmbientMote>,
        time: Float,
        faydActive: Boolean,
        bgDef: BackgroundDef
    ) {
        fillPaint.shader = null
        for (i in motes.indices) {
            val mt = motes[i]
            val twinkle = 0.45f + 0.55f * sin(time * 1.9f + mt.phase)
            val px = mt.x * m.viewW
            val py = mt.y * m.viewH
            val insideFolio = px > m.folioX && px < m.folioX + m.folioW &&
                py > m.folioY && py < m.folioY + m.folioH
            val baseCol = if (insideFolio) bgDef.moteInside else bgDef.moteOutside
            val alphaMult = mt.alpha * twinkle * (if (faydActive) 1.55f else 1f)
            fillPaint.color = multiplyAlpha(baseCol, alphaMult)
            canvas.drawCircle(px, py, mt.size, fillPaint)
        }
    }

    private fun multiplyAlpha(color: Int, factor: Float): Int {
        val a = (Color.alpha(color) * factor.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun isDarkInkColor(color: Int): Boolean {
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        return lum < 0.45f
    }
}
