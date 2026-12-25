package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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

@Composable
fun StartOverlay(
    bestScore: Int,
    walletPoints: Int,
    unlimitedPoints: Boolean,
    bgIsDark: Boolean,
    muted: Boolean,
    onPlay: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenScores: () -> Unit,
    onToggleMute: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .padding(top = 12.dp, bottom = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top margin strip: Wallet pill, Best Score, Mute toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("start_wallet_button")
                        .clip(CircleShape)
                        .background(if (bgIsDark) Color(0xB8081326) else Color(0xDBFAF4E6))
                        .border(
                            1.dp,
                            if (bgIsDark) Color(0x8CF3C45D) else Color(0x73B47D22),
                            CircleShape
                        )
                        .clickable(role = Role.Button, onClick = onOpenShop)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "◆",
                        fontSize = 11.sp,
                        color = Color(0xFFE09B1F),
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (unlimitedPoints) {
                        Icon(
                            imageVector = Icons.Filled.AllInclusive,
                            contentDescription = stringResource(R.string.cd_wallet_open_shop),
                            tint = Color(0xFFE8A92C),
                            modifier = Modifier.size(15.dp)
                        )
                    } else {
                        Text(
                            text = formatNumber(walletPoints),
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                fontFeatureSettings = "tnum",
                                color = if (bgIsDark) Color(0xFFFFE596) else NunColors.LapisInk
                            )
                        )
                    }
                }

                if (bestScore > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = NunColors.GoldMid,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = formatNumber(bestScore),
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 1.2.sp,
                                fontFeatureSettings = "tnum",
                                color = if (bgIsDark) Color(0xC7F5E4BE) else Color(0xD16D5432)
                            )
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("start_mute_button")
                    .clickable(role = Role.Button, onClick = onToggleMute),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (bgIsDark) Color(0xB80A172D) else Color(0xBFFAF4E6))
                        .border(
                            1.dp,
                            if (bgIsDark) Color(0x73F3C45D) else Color(0x618E6A34),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = stringResource(R.string.cd_toggle_mute),
                        tint = if (bgIsDark) Color(0xFFFCEBC0) else NunColors.LapisInk,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Upper crest rubric leaving center wide open for live ن medallion on canvas
        Column(
            modifier = Modifier.padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 32.dp, height = 1.dp)
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xCCD49B35))))
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .rotate(45f)
                        .background(Color(0xFFE5A938))
                )
                Box(
                    modifier = Modifier
                        .size(width = 32.dp, height = 1.dp)
                        .background(Brush.horizontalGradient(listOf(Color(0xCCD49B35), Color.Transparent)))
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val titleStyle = TextStyle(
                fontFamily = AmiriFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                letterSpacing = 10.sp
            )
            if (bgIsDark) {
                GoldFoilText(text = stringResource(R.string.title_nun), style = titleStyle)
            } else {
                Text(
                    text = stringResource(R.string.title_nun),
                    style = titleStyle.copy(color = NunColors.LapisInk)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.title_subtitle).uppercase(),
                style = TextStyle(
                    fontFamily = JakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 2.6.sp,
                    color = if (bgIsDark) Color(0xC2F5E4BE) else Color(0xC7765931)
                )
            )
        }

        // Center clear for animated ن hero glyph
        Spacer(modifier = Modifier.weight(1f))

        // Lower balanced focal CTA cluster
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 274.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GoldButton(
                onClick = onPlay,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("start_play_button"),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 13.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.action_play).uppercase(),
                    style = TextStyle(
                        fontFamily = JakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        letterSpacing = 3.sp
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InkButton(
                    onClick = onOpenShop,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("start_shop_button"),
                    cornerRadius = 12.dp
                ) {
                    Icon(
                        imageVector = Icons.Filled.ShoppingBag,
                        contentDescription = null,
                        tint = NunColors.GoldLight,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.action_shop_ar),
                        style = TextStyle(
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    )
                }

                InkButton(
                    onClick = onOpenScores,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("start_scores_button"),
                    cornerRadius = 12.dp
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = NunColors.GoldLight,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.action_scores_ar),
                        style = TextStyle(
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    )
                }
            }

            Text(
                text = stringResource(R.string.hint_touch_controls).uppercase(),
                textAlign = TextAlign.Center,
                style = TextStyle(
                    fontFamily = JakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 1.1.sp,
                    color = if (bgIsDark) Color(0xB8F5E4BE) else Color(0xCC5C4527)
                ),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
