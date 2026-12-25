package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.NunColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

private data class SparkleSpec(
    val xFrac: Float,
    val yFrac: Float,
    val sizeDp: Float,
    val delayMs: Int,
    val durationMs: Int
)

private val SPLASH_SPARKLES = listOf(
    SparkleSpec(0.19f, 0.24f, 12f, 0, 2100),
    SparkleSpec(0.79f, 0.31f, 15f, 450, 2400),
    SparkleSpec(0.12f, 0.44f, 9f, 900, 1900),
    SparkleSpec(0.87f, 0.42f, 11f, 250, 2500),
    SparkleSpec(0.22f, 0.61f, 14f, 700, 2200),
    SparkleSpec(0.76f, 0.64f, 10f, 1150, 2000),
    SparkleSpec(0.54f, 0.20f, 8f, 350, 2600),
    SparkleSpec(0.48f, 0.71f, 11f, 800, 2300)
)

@Composable
fun SplashScreen(
    onFinish: () -> Unit
) {
    var exiting by remember { mutableStateOf(false) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }
    val progressBar = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(18f) }
    val scope = rememberCoroutineScope()

    fun dismiss() {
        if (exiting) return
        exiting = true
        scope.launch {
            launch { exitAlpha.animateTo(0f, tween(440)) }
            launch { exitScale.animateTo(1.03f, tween(440)) }
            delay(440)
            onFinish()
        }
    }

    LaunchedEffect(Unit) {
        launch {
            titleAlpha.animateTo(1f, tween(820, easing = FastOutSlowInEasing))
        }
        launch {
            titleOffsetY.animateTo(0f, tween(820, easing = FastOutSlowInEasing))
        }
        launch {
            progressBar.animateTo(1f, tween(3400, easing = LinearEasing))
        }
        delay(3400)
        dismiss()
    }

    val infinite = rememberInfiniteTransition(label = "splash")
    val spinSlow by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(48000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin_slow"
    )
    val spinReverse by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(34000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin_reverse"
    )
    val hintPulse by infinite.animateFloat(
        initialValue = 0.48f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "hint_pulse"
    )
    val sparkleClock by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 100f,
        animationSpec = infiniteRepeatable(tween(100000, easing = LinearEasing), RepeatMode.Restart),
        label = "sparkle_clock"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("splash_screen")
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1A2F54), Color(0xFF0E1C35), Color(0xFF050B16)),
                    center = Offset.Unspecified,
                    radius = 1200f
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = ::dismiss
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        // Warm central golden spotlight bloom
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.44f
            val bloomR = minOf(size.width, size.height) * 0.55f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x3DF5C24C),
                        Color(0x17D4921E),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = bloomR
                ),
                radius = bloomR,
                center = Offset(cx, cy)
            )

            // Astrolabe emblem behind text
            val astrolabeSize = minOf(size.width * 0.85f, 440.dp.toPx())
            val scale = astrolabeSize / 360f
            val ac = Offset(size.width * 0.5f, size.height * 0.5f)
            val dash = PathEffect.dashPathEffect(floatArrayOf(5f * scale, 8f * scale), 0f)

            rotate(degrees = spinSlow, pivot = ac) {
                drawCircle(
                    color = Color(0x40F3C45D),
                    radius = 158f * scale,
                    center = ac,
                    style = Stroke(width = 1f * scale, pathEffect = dash)
                )
                drawCircle(
                    color = Color(0x40D49627),
                    radius = 136f * scale,
                    center = ac,
                    style = Stroke(width = 1.2f * scale)
                )
                val side1 = 192f * scale
                drawRect(
                    color = Color(0x40F3C45D),
                    topLeft = Offset(ac.x - side1 * 0.5f, ac.y - side1 * 0.5f),
                    size = Size(side1, side1),
                    style = Stroke(width = 0.9f * scale)
                )
                rotate(degrees = 45f, pivot = ac) {
                    drawRect(
                        color = Color(0x40F3C45D),
                        topLeft = Offset(ac.x - side1 * 0.5f, ac.y - side1 * 0.5f),
                        size = Size(side1, side1),
                        style = Stroke(width = 0.9f * scale)
                    )
                }
            }
            rotate(degrees = spinReverse, pivot = ac) {
                val side2 = 128f * scale
                drawRect(
                    color = Color(0x38FFE28A),
                    topLeft = Offset(ac.x - side2 * 0.5f, ac.y - side2 * 0.5f),
                    size = Size(side2, side2),
                    style = Stroke(width = 0.8f * scale)
                )
                rotate(degrees = 45f, pivot = ac) {
                    drawRect(
                        color = Color(0x38FFE28A),
                        topLeft = Offset(ac.x - side2 * 0.5f, ac.y - side2 * 0.5f),
                        size = Size(side2, side2),
                        style = Stroke(width = 0.8f * scale)
                    )
                }
            }

            // 8 Twinkling 4-point sparkles
            val starPath = Path()
            for (sp in SPLASH_SPARKLES) {
                val periodSec = sp.durationMs / 1000f
                val tSec = sparkleClock + sp.delayMs / 1000f
                val wave = 0.5f + 0.5f * sin(tSec * (2f * Math.PI.toFloat() / periodSec))
                val spAlpha = 0.2f + wave * 0.8f
                val spScale = 0.55f + wave * 0.67f
                val half = sp.sizeDp.dp.toPx() * 0.5f * spScale
                val inner = half * 0.22f
                val px = sp.xFrac * size.width
                val py = sp.yFrac * size.height

                starPath.reset()
                starPath.moveTo(px, py - half)
                starPath.lineTo(px + inner, py - inner)
                starPath.lineTo(px + half, py)
                starPath.lineTo(px + inner, py + inner)
                starPath.lineTo(px, py + half)
                starPath.lineTo(px - inner, py + inner)
                starPath.lineTo(px - half, py)
                starPath.lineTo(px - inner, py - inner)
                starPath.close()

                rotate(degrees = wave * 45f, pivot = Offset(px, py)) {
                    drawPath(
                        path = starPath,
                        color = Color(0xFFFFE8A3).copy(alpha = spAlpha)
                    )
                }
            }
        }

        // Double gilt ornamental border
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(1.dp, Color(0x59D49B35), RoundedCornerShape(16.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .border(1.dp, Color(0x26F3C45D), RoundedCornerShape(12.dp))
            )
            val cornerMod = Modifier
                .size(10.dp)
                .rotate(45f)
                .background(NunColors.GoldLight)
            Box(modifier = Modifier.align(Alignment.TopStart).then(cornerMod))
            Box(modifier = Modifier.align(Alignment.TopEnd).then(cornerMod))
            Box(modifier = Modifier.align(Alignment.BottomStart).then(cornerMod))
            Box(modifier = Modifier.align(Alignment.BottomEnd).then(cornerMod))
        }

        // Main shiny gold presentation crest
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            GoldFoilText(
                text = "ن",
                style = TextStyle(
                    fontFamily = AmiriFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 56.sp,
                    lineHeight = 60.sp
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(1.5.dp)
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFEAB94C), Color(0xFFFFE8A3))))
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .rotate(45f)
                        .background(Color(0xFFFFE8A3))
                )
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(1.5.dp)
                        .background(Brush.horizontalGradient(listOf(Color(0xFFFFE8A3), Color(0xFFEAB94C), Color.Transparent)))
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            GoldFoilText(
                text = stringResource(R.string.splash_presenter),
                style = TextStyle(
                    fontFamily = AmiriFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 38.sp,
                    lineHeight = 46.sp,
                    letterSpacing = 2.sp
                ),
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleOffsetY.value
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .height(1.dp)
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xCCF3C45D))))
                )
                Text(
                    text = stringResource(R.string.splash_presents),
                    style = TextStyle(
                        fontFamily = JakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 3.5.sp,
                        color = Color(0xD9FCE6B0)
                    )
                )
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .height(1.dp)
                        .background(Brush.horizontalGradient(listOf(Color(0xCCF3C45D), Color.Transparent)))
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Box(
                modifier = Modifier
                    .width(200.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x2EF3C45D))
                    .border(1.dp, Color(0x40F3C45D), RoundedCornerShape(999.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressBar.value)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFB87714), Color(0xFFFFF0B5), Color(0xFFF3C45D))
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.splash_tap_hint),
                style = TextStyle(
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 1.sp,
                    color = Color(0xFFF4DDA8)
                ),
                modifier = Modifier.alpha(hintPulse)
            )
        }
    }
}
