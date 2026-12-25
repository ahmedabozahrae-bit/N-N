package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.game.BackgroundId
import com.example.game.CosmeticsCatalog
import com.example.game.CosmeticsRenderer
import com.example.game.CrescentDrawOpts
import com.example.game.CrescentId
import com.example.game.ShopCategory
import com.example.game.StoneId
import com.example.game.rgbAlpha
import com.example.ui.theme.NunColors
import kotlin.math.PI
import kotlin.math.max

@Composable
fun CosmeticThumb(
    category: ShopCategory,
    itemId: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val amiriTypeface = remember(context) {
        ResourcesCompat.getFont(context, R.font.amiri)
            ?.let { android.graphics.Typeface.create(it, android.graphics.Typeface.BOLD) }
            ?: android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
    }

    val shape = RoundedCornerShape(12.dp)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(shape)
            .border(1.dp, NunColors.GoldBorder.copy(alpha = 0.28f), shape)
    ) {
        val native = drawContext.canvas.nativeCanvas
        val logicalW = 112f
        val logicalH = 76f
        val sx = size.width / logicalW
        val sy = size.height / logicalH

        native.save()
        native.scale(sx, sy)

        when (category) {
            ShopCategory.BACKGROUND -> {
                val bgId = runCatching { BackgroundId.valueOf(itemId) }.getOrDefault(BackgroundId.VELLUM_CLASSIC)
                val bg = CosmeticsCatalog.getBackgroundDef(bgId)
                CosmeticsRenderer.drawThemedBackgroundSurface(native, logicalW, logicalH, bg, 1.4f, 0f, 0f, null)

                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
                p.color = bg.frameOuter
                p.strokeWidth = 1.6f
                native.drawRect(5f, 5f, logicalW - 5f, logicalH - 5f, p)

                p.color = bg.frameInner
                p.strokeWidth = 0.8f
                native.drawRect(8f, 8f, logicalW - 8f, logicalH - 8f, p)

                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    textAlign = Paint.Align.CENTER
                    typeface = amiriTypeface
                    textSize = 26f
                    color = if (bg.isDark) {
                        AndroidColor.argb(209, 255, 236, 179)
                    } else {
                        AndroidColor.argb(184, 13, 27, 48)
                    }
                }
                val fm = tp.fontMetrics
                native.drawText("ن", logicalW * 0.5f, logicalH * 0.49f - (fm.ascent + fm.descent) * 0.5f, tp)
            }
            ShopCategory.STONE -> {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        logicalW * 0.5f,
                        logicalH * 0.48f,
                        max(8f, logicalW * 0.68f),
                        intArrayOf(AndroidColor.argb(184, 34, 58, 98), AndroidColor.argb(235, 8, 17, 33)),
                        floatArrayOf(0.06f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                native.drawRect(0f, 0f, logicalW, logicalH, bgPaint)

                val stoneId = runCatching { StoneId.valueOf(itemId) }.getOrDefault(StoneId.NUQTA_GOLD)
                val stone = CosmeticsCatalog.getStoneDef(stoneId)
                val cx = logicalW * 0.5f
                val cy = logicalH * 0.5f

                val trailPath = Path().apply {
                    moveTo(18f, logicalH - 15f)
                    quadTo(cx - 22f, cy + 12f, cx, cy)
                }
                val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeWidth = 11f
                    shader = LinearGradient(
                        14f, logicalH - 14f, cx, cy,
                        intArrayOf(rgbAlpha(stone.trailOuter, 0f), rgbAlpha(stone.trailOuter, 0.72f)),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                native.drawPath(trailPath, trailPaint)

                val innerPath = Path().apply {
                    moveTo(22f, logicalH - 18f)
                    quadTo(cx - 22f, cy + 12f, cx, cy)
                }
                val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeWidth = 4f
                    shader = LinearGradient(
                        22f, logicalH - 18f, cx, cy,
                        intArrayOf(rgbAlpha(stone.trailInner, 0f), rgbAlpha(stone.trailInner, 0.8f)),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                native.drawPath(innerPath, innerPaint)

                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, cy, 32f,
                        intArrayOf(rgbAlpha(stone.glowRgb, 0.68f), rgbAlpha(stone.glowRgb, 0f)),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                native.drawCircle(cx, cy, 32f, glowPaint)

                native.save()
                native.translate(cx, cy)
                CosmeticsRenderer.drawStoneCosmetic(
                    native, 16.5f, (PI * 0.25).toFloat(), 1.2f, stone, isBlaze = false, isPhantom = false
                )
                native.restore()
            }
            ShopCategory.CRESCENT -> {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        logicalW * 0.5f,
                        logicalH * 0.48f,
                        max(8f, logicalW * 0.68f),
                        intArrayOf(AndroidColor.argb(184, 34, 58, 98), AndroidColor.argb(235, 8, 17, 33)),
                        floatArrayOf(0.06f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                native.drawRect(0f, 0f, logicalW, logicalH, bgPaint)

                val crescentId = runCatching { CrescentId.valueOf(itemId) }.getOrDefault(CrescentId.LAPIS_CLASSIC)
                val crescent = CosmeticsCatalog.getCrescentDef(crescentId)
                native.save()
                native.translate(logicalW * 0.5f, logicalH * 0.46f)
                native.scale(0.68f, 0.68f)
                CosmeticsRenderer.drawCrescentCosmetic(
                    native,
                    CrescentDrawOpts(
                        halfW = 60f,
                        depth = 27f,
                        squash = 0f,
                        fillFrac = 0.36f,
                        wavePhase = 0.9f,
                        ready = false,
                        faydActive = false,
                        flash = 0f,
                        hurtFlash = 0f,
                        time = 1.4f,
                        def = crescent
                    )
                )
                native.restore()
            }
        }
        native.restore()
    }
}
