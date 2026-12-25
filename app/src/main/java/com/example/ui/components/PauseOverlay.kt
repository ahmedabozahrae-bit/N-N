package com.example.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GameConstants
import com.example.game.HudSnapshot
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.NunColors

@Composable
fun PauseOverlay(
    hud: HudSnapshot,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenScores: () -> Unit,
    onTitle: () -> Unit,
    onToggleMute: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9E091426))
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
                .widthIn(max = 322.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "ن",
                    style = TextStyle(
                        fontFamily = AmiriFontFamily,
                        fontSize = 30.sp,
                        color = NunColors.GoldLight
                    )
                )
                Text(
                    text = stringResource(R.string.paused_title).uppercase(),
                    style = TextStyle(
                        fontFamily = AmiriFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        letterSpacing = 4.sp,
                        color = Color(0xFFFAF1DC)
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x08FFFFFF))
                        .border(1.dp, Color(0x3DD49B35), RoundedCornerShape(12.dp))
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PauseStatCell(
                        label = stringResource(R.string.label_score).uppercase(),
                        value = formatNumber(hud.score),
                        valueColor = Color(0xFFFFF1C9),
                        isSerifValue = false,
                        modifier = Modifier.weight(1f)
                    )
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color(0x3DD49B35)))
                    PauseStatCell(
                        label = stringResource(R.string.label_folio).uppercase(),
                        value = GameConstants.toRoman(hud.wave),
                        valueColor = NunColors.ParchmentText,
                        isSerifValue = true,
                        modifier = Modifier.weight(1f)
                    )
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color(0x3DD49B35)))
                    PauseStatCell(
                        label = stringResource(R.string.label_points).uppercase(),
                        value = if (hud.unlimitedPoints) "∞" else "◆ ${formatNumber(hud.walletPoints)}",
                        valueColor = NunColors.GoldLight,
                        isSerifValue = false,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                GoldButton(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pause_resume_button"),
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.action_resume).uppercase(),
                        style = TextStyle(
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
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
                            .testTag("pause_shop_button"),
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingBag,
                            contentDescription = null,
                            tint = NunColors.GoldLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = stringResource(R.string.action_shop_ar),
                            maxLines = 1,
                            style = TextStyle(
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        )
                    }

                    InkButton(
                        onClick = onRestart,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pause_restart_button"),
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = NunColors.GoldLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = stringResource(R.string.action_restart).uppercase(),
                            maxLines = 1,
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 1.2.sp
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InkButton(
                        onClick = onOpenScores,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pause_scores_button"),
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = NunColors.GoldLight,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.action_scores).uppercase(),
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.7.sp
                            )
                        )
                    }

                    InkButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pause_mute_button"),
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            imageVector = if (hud.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = if (hud.muted) Color(0xFFCBB78C) else NunColors.GoldLight,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(if (hud.muted) R.string.action_muted else R.string.action_sound).uppercase(),
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.7.sp
                            )
                        )
                    }

                    InkButton(
                        onClick = onTitle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pause_title_button"),
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = null,
                            tint = Color(0xFFCBB78C),
                            modifier = Modifier.size(13.dp)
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
                                letterSpacing = 0.7.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PauseStatCell(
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
            style = TextStyle(
                fontFamily = JakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 1.3.sp,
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
                fontSize = if (isSerifValue) 16.sp else 14.sp,
                fontFeatureSettings = "tnum",
                color = valueColor
            )
        )
    }
}
