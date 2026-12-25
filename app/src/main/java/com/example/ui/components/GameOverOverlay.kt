package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GameConstants
import com.example.game.RunSummary
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.NunColors
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun GameOverOverlay(
    summary: RunSummary,
    walletPoints: Int,
    unlimitedPoints: Boolean,
    initialScribeName: String,
    onRestart: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenScores: () -> Unit,
    onTitle: () -> Unit,
    onRenameEntry: (entryId: String, name: String) -> Unit
) {
    val progress = remember(summary.score) { Animatable(0f) }
    var scribeName by remember(summary.entryId) { mutableStateOf(initialScribeName) }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(summary.score) {
        if (summary.score <= 0) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(1f, animationSpec = tween(durationMillis = 640, easing = LinearEasing))
        }
    }

    val easedProgress = 1f - (1f - progress.value).toDouble().pow(3.0).toFloat()
    val displayScore = (summary.score * easedProgress).roundToInt()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAD081222))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        FolioCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 340.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when {
                    summary.isNewBest -> {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x2EF3C45D))
                                .border(1.dp, Color(0xA6F5CA6A), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFFFE394),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = stringResource(R.string.badge_new_record).uppercase(),
                                style = TextStyle(
                                    fontFamily = JakartaFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp,
                                    letterSpacing = 2.sp,
                                    color = Color(0xFFFFE394)
                                )
                            )
                        }
                    }

                    summary.entryId != null -> {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x24D49B35))
                                .border(1.dp, Color(0x66D49B35), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.badge_top_inscribed).uppercase(),
                                style = TextStyle(
                                    fontFamily = JakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 1.8.sp,
                                    color = NunColors.GoldLight
                                )
                            )
                        }
                    }

                    else -> {
                        Text(
                            text = stringResource(R.string.badge_ink_spent).uppercase(),
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 2.4.sp,
                                color = Color(0xB8CBB78C)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = formatNumber(displayScore),
                    style = TextStyle(
                        fontFamily = JakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 40.sp,
                        letterSpacing = (-1).sp,
                        fontFeatureSettings = "tnum",
                        color = Color(0xFFFFF6DC)
                    )
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = summary.rankTitle,
                    style = TextStyle(
                        fontFamily = AmiriFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 18.sp,
                        color = NunColors.GoldLight
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Earned Stage Points pill (RTL)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x17F3C45D))
                            .border(1.dp, Color(0x61F1BD53), RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.label_earned_points_ar),
                            style = TextStyle(
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFFF8E7BF)
                            )
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "◆",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFFFE38E)
                                )
                                if (unlimitedPoints) {
                                    Icon(
                                        imageVector = Icons.Filled.AllInclusive,
                                        contentDescription = stringResource(R.string.label_points),
                                        tint = Color(0xFFFFE38E),
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text(
                                        text = "+${formatNumber(summary.pointsEarned)}",
                                        style = TextStyle(
                                            fontFamily = JakartaFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            fontFeatureSettings = "tnum",
                                            color = Color(0xFFFFE38E)
                                        )
                                    )
                                    Text(
                                        text = "(${formatNumber(walletPoints)})",
                                        style = TextStyle(
                                            fontFamily = JakartaFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 10.sp,
                                            fontFeatureSettings = "tnum",
                                            color = Color(0xBFDEC899)
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x08FFFFFF))
                        .border(1.dp, Color(0x3DD49B35), RoundedCornerShape(12.dp))
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GameOverStatCell(
                        label = stringResource(R.string.label_folio).uppercase(),
                        value = GameConstants.toRoman(summary.wave),
                        valueColor = Color(0xFFFAF3E3),
                        isSerifValue = true,
                        modifier = Modifier.weight(1f)
                    )
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color(0x3DD49B35)))
                    GameOverStatCell(
                        label = stringResource(R.string.label_max_chain).uppercase(),
                        value = "×${summary.maxCombo}",
                        valueColor = Color(0xFFFFE28A),
                        isSerifValue = false,
                        modifier = Modifier.weight(1f)
                    )
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color(0x3DD49B35)))
                    GameOverStatCell(
                        label = stringResource(R.string.label_perfects).uppercase(),
                        value = summary.perfects.toString(),
                        valueColor = Color(0xFFFAF3E3),
                        isSerifValue = false,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (summary.entryId != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xB3091324))
                            .border(1.dp, Color(0x57D49B35), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.label_scribe).uppercase(),
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 1.5.sp,
                                color = Color(0xB8D8C293)
                            )
                        )
                        BasicTextField(
                            value = scribeName,
                            onValueChange = { raw ->
                                val trimmed = raw.take(12)
                                scribeName = trimmed
                                onRenameEntry(summary.entryId, trimmed)
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                letterSpacing = 1.sp,
                                color = Color(0xFFFFF3D1),
                                textAlign = TextAlign.End
                            ),
                            cursorBrush = SolidColor(NunColors.GoldLight),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gameover_scribe_input"),
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    if (scribeName.isEmpty()) {
                                        Text(
                                            text = "SCRIBE",
                                            style = TextStyle(
                                                fontFamily = JakartaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                letterSpacing = 1.sp,
                                                color = Color(0x61CBB78C)
                                            )
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                GoldButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gameover_restart_button"),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.action_play_again).uppercase(),
                        style = TextStyle(
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp,
                            letterSpacing = 2.2.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InkButton(
                        onClick = onOpenShop,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gameover_shop_button"),
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingBag,
                            contentDescription = null,
                            tint = NunColors.GoldLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.action_shop_ar),
                            maxLines = 1,
                            style = TextStyle(
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp
                            )
                        )
                    }

                    InkButton(
                        onClick = onOpenScores,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gameover_scores_button"),
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = NunColors.GoldLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.action_ledger).uppercase(),
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp
                            )
                        )
                    }

                    InkButton(
                        onClick = onTitle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gameover_title_button"),
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = null,
                            tint = Color(0xFFCBB78C),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.action_title).uppercase(),
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameOverStatCell(
    label: String,
    value: String,
    valueColor: Color,
    isSerifValue: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = TextStyle(
                fontFamily = JakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 1.2.sp,
                color = Color(0xADCBB78C)
            )
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            maxLines = 1,
            style = TextStyle(
                fontFamily = if (isSerifValue) AmiriFontFamily else JakartaFontFamily,
                fontWeight = if (isSerifValue) FontWeight.Bold else FontWeight.ExtraBold,
                fontSize = if (isSerifValue) 17.sp else 15.sp,
                fontFeatureSettings = "tnum",
                color = valueColor
            )
        )
    }
}
