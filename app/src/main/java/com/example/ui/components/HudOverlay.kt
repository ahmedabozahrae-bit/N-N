package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GameConstants
import com.example.game.GamePhase
import com.example.game.HudSnapshot
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.NunColors
import kotlin.math.max

@Composable
private fun LifeSeal(active: Boolean, isDark: Boolean) {
    Canvas(
        modifier = Modifier
            .size(16.dp)
            .graphicsLayer {
                val scale = if (active) 1f else 0.78f
                scaleX = scale
                scaleY = scale
                alpha = if (active) 1f else 0.34f
            }
    ) {
        val side = size.minDimension * 0.54f
        val left = (size.width - side) * 0.5f
        val top = (size.height - side) * 0.5f
        val r = CornerRadius(1.4.dp.toPx(), 1.4.dp.toPx())
        rotate(45f) {
            if (active) {
                drawRoundRect(
                    color = Color(0xFFF1BD48),
                    topLeft = Offset(left, top),
                    size = Size(side, side),
                    cornerRadius = r
                )
            }
            drawRoundRect(
                color = when {
                    active && isDark -> Color(0xFFFFF4CE)
                    active -> Color(0xFF0D1B30)
                    isDark -> Color(0xFFD8C291)
                    else -> Color(0xFF6A5130)
                },
                topLeft = Offset(left, top),
                size = Size(side, side),
                cornerRadius = r,
                style = Stroke(width = 1.5.dp.toPx())
            )
            if (active) {
                val innerSide = size.minDimension * 0.24f
                val iLeft = (size.width - innerSide) * 0.5f
                val iTop = (size.height - innerSide) * 0.5f
                drawRect(
                    color = Color(0xFFFFF8DF),
                    topLeft = Offset(iLeft, iTop),
                    size = Size(innerSide, innerSide)
                )
            }
        }
    }
}

@Composable
fun HudOverlay(
    hud: HudSnapshot,
    onPause: () -> Unit,
    onToggleMute: () -> Unit,
    onActivateBowSkill: () -> Unit = {}
) {
    var prevScore by remember { mutableIntStateOf(hud.score) }
    val scoreScale = remember { Animatable(1f) }

    LaunchedEffect(hud.score) {
        if (hud.score > prevScore) {
            scoreScale.snapTo(1.18f)
            scoreScale.animateTo(1f, animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing))
        }
        prevScore = hud.score
    }

    val dark = hud.bgIsDark
    val showLaunchHint = hud.phase == GamePhase.PLAYING && hud.isDocked && hud.wave == 1 && hud.score == 0
    val showOverflowHint = hud.phase == GamePhase.PLAYING && hud.vesselReady && !hud.isDocked

    val pulseTransition = rememberInfiniteTransition(label = "hud_hint_pulse")
    val hintAlpha by pulseTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hud_hint_alpha"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Slim top margin strip nestled above the double-ruled gilt border
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp, max = 60.dp)
                    .padding(horizontal = 18.dp)
            ) {
                // Left: live tabular score & spendable stage-points counter
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatNumber(hud.score),
                        style = TextStyle(
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            fontFeatureSettings = "tnum",
                            color = if (dark) Color(0xFFFFF6DC) else NunColors.LapisInk
                        ),
                        modifier = Modifier.graphicsLayer {
                            scaleX = scoreScale.value
                            scaleY = scoreScale.value
                        }
                    )

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (dark) Color(0xA6081326) else Color(0xBFFAF4E6))
                            .border(
                                1.dp,
                                if (dark) Color(0x66F3C45D) else Color(0x52B88022),
                                CircleShape
                            )
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "◆",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFE09B1F)
                        )
                        if (hud.unlimitedPoints) {
                            Icon(
                                imageVector = Icons.Filled.AllInclusive,
                                contentDescription = stringResource(R.string.label_points),
                                tint = if (dark) Color(0xFFFFE38E) else Color(0xFF8A5A0B),
                                modifier = Modifier.size(12.dp)
                            )
                        } else {
                            Text(
                                text = formatNumber(hud.walletPoints),
                                style = TextStyle(
                                    fontFamily = JakartaFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp,
                                    fontFeatureSettings = "tnum",
                                    color = if (dark) Color(0xFFFFE38E) else Color(0xFF8A5A0B)
                                )
                            )
                        }
                    }
                }

                // Center: Folio Roman numeral + popping combo pill
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = GameConstants.toRoman(hud.wave),
                        style = TextStyle(
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            letterSpacing = 2.sp,
                            color = if (dark) Color(0xFFFCE7B2) else Color(0xFF5F4727)
                        )
                    )
                    if (hud.combo >= 2) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    when {
                                        hud.combo >= 6 -> Color(0xFFD94F18)
                                        dark -> NunColors.GoldLight
                                        else -> NunColors.LapisInk
                                    }
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "×${hud.combo}",
                                style = TextStyle(
                                    fontFamily = JakartaFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp,
                                    fontFeatureSettings = "tnum",
                                    color = when {
                                        hud.combo >= 6 -> Color(0xFFFFF8E4)
                                        dark -> NunColors.LapisInk
                                        else -> Color(0xFFFFE086)
                                    }
                                )
                            )
                        }
                    }
                }

                // Right: 3 diamond life seals + crisp corner sound/pause icon buttons
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sealsDesc = "${hud.lives} of ${hud.maxLives} seals remaining"
                    Row(
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .semantics { contentDescription = sealsDesc },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        for (i in 0 until hud.maxLives) {
                            LifeSeal(active = i < hud.lives, isDark = dark)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hud_mute_button")
                            .clickable(role = Role.Button, onClick = onToggleMute),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(31.dp)
                                .clip(CircleShape)
                                .background(if (dark) Color(0xB3081326) else Color(0xBFFAF4E6))
                                .border(
                                    1.dp,
                                    if (dark) Color(0x6BF3C45D) else Color(0x618E6A34),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hud.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = stringResource(R.string.cd_toggle_mute),
                                tint = if (dark) Color(0xFFFCEBC0) else NunColors.LapisInk,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hud_pause_button")
                            .clickable(role = Role.Button, onClick = onPause),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(31.dp)
                                .clip(CircleShape)
                                .background(if (dark) Color(0xB3081326) else Color(0xBFFAF4E6))
                                .border(
                                    1.dp,
                                    if (dark) Color(0x6BF3C45D) else Color(0x618E6A34),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = stringResource(R.string.cd_pause_game),
                                tint = if (dark) Color(0xFFFCEBC0) else NunColors.LapisInk,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // Slender golden FAYḌ overflow gauge anchored directly inside top inner margin
            if (hud.faydRatio > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.46f)
                            .widthIn(max = 210.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (dark) Color(0x2EFFFFFF) else Color(0x2E0D1B30))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(max(0.02f, hud.faydRatio.coerceIn(0f, 1f)))
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF2EA993),
                                            Color(0xFFF3C45D),
                                            Color(0xFFFFE79E)
                                        )
                                    )
                                )
                        )
                    }
                }
            }
        }

        // Quiet contextual baseline cue + interactive Bow Skill button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .heightIn(min = 48.dp)
        ) {
            if (showLaunchHint) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .alpha(hintAlpha)
                        .clip(CircleShape)
                        .background(if (dark) NunColors.GoldLight else Color(0xD10D1B30))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = stringResource(R.string.hint_tap_launch).uppercase(),
                        style = TextStyle(
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp,
                            color = if (dark) NunColors.LapisInk else Color(0xFFFCE9B6)
                        )
                    )
                }
            } else if (showOverflowHint) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .alpha(hintAlpha)
                        .clip(CircleShape)
                        .background(NunColors.GoldLight)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = stringResource(R.string.hint_overflow_ready).uppercase(),
                        style = TextStyle(
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp,
                            color = NunColors.LapisInk
                        )
                    )
                }
            }

            if (hud.phase == GamePhase.PLAYING) {
                BowSkillHudButton(
                    hud = hud,
                    isDark = dark,
                    pulseAlpha = hintAlpha,
                    onClick = onActivateBowSkill,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@Composable
private fun BowSkillHudButton(
    hud: HudSnapshot,
    isDark: Boolean,
    pulseAlpha: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ready = hud.bowSkillReady
    val active = hud.bowSkillActiveRatio > 0f
    val pillShape = RoundedCornerShape(16.dp)
    val bgColor = when {
        active -> Color(0xE62E6B5E)
        ready -> if (isDark) Color(0xE6F3C45D) else Color(0xE60D1B30)
        else -> if (isDark) Color(0xBF0A1426) else Color(0xD91A2740)
    }
    val fgColor = when {
        active -> Color(0xFFE6FFF9)
        ready -> if (isDark) Color(0xFF0D1B30) else Color(0xFFFFE59E)
        else -> Color(0xB8E6D7B6)
    }
    val borderColor = when {
        active -> Color(0xFF5CF2D6)
        ready -> Color(0xFFFFE494)
        else -> Color(0x55F3C45D)
    }

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("hud_bow_skill_button")
            .semantics {
                contentDescription = "${hud.bowSkillNameAr} قوة ${hud.bowPower}"
            }
            .clip(pillShape)
            .background(bgColor)
            .border(if (ready || active) 1.5.dp else 1.dp, borderColor, pillShape)
            .alpha(if (ready || active) max(0.88f, pulseAlpha) else 0.86f)
            .clickable(enabled = ready, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (hud.bowShieldCharges > 0) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFF0E6F5E))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = Color(0xFF7CF8DF),
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "${hud.bowShieldCharges}",
                    style = TextStyle(
                        fontFamily = JakartaFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        color = Color.White
                    )
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = hud.bowSkillNameAr,
                style = TextStyle(
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.5.sp,
                    color = fgColor
                )
            )
            Text(
                text = if (ready) {
                    "قوة ${hud.bowPower} · ضرر ${hud.bowDamage}"
                } else {
                    val pct = ((1f - hud.bowSkillCooldownRatio) * 100f).toInt().coerceIn(0, 99)
                    "جاري الشحن $pct%"
                },
                style = TextStyle(
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = fgColor.copy(alpha = 0.82f)
                )
            )
        }

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(borderColor.copy(alpha = if (ready || active) 0.28f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
