package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GameConstants
import com.example.game.HighScoreEntry
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.NunColors

@Composable
fun HighScoreLedger(
    scores: List<HighScoreEntry>,
    highlightId: String?,
    onClose: () -> Unit,
    onClear: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8070F1E))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            )
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        FolioCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 392.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = NunColors.GoldLight,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.ledger_title).uppercase(),
                            style = TextStyle(
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                letterSpacing = 2.sp,
                                color = Color(0xFFF9E7BC)
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ledger_close_button")
                            .clickable(role = Role.Button, onClick = onClose),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .border(1.dp, Color(0x52D49B35), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_close_dialog),
                                tint = Color(0xD1EBDAB2),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color(0x47D49B35), thickness = 1.dp)

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 212.dp, max = 380.dp)
                ) {
                    if (scores.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(212.dp)
                                .padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x14D49B35))
                                    .border(1.dp, Color(0x59D49B35), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "ن",
                                    style = TextStyle(
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 28.sp,
                                        color = NunColors.GoldLight
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.ledger_empty_title),
                                textAlign = TextAlign.Center,
                                style = TextStyle(
                                    fontFamily = JakartaFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    color = Color(0xCCEBDAB2)
                                )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.ledger_empty_subtitle),
                                textAlign = TextAlign.Center,
                                style = TextStyle(
                                    fontFamily = JakartaFontFamily,
                                    fontSize = 12.sp,
                                    color = Color(0x99C7B388)
                                )
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(scores, key = { _, item -> item.id }) { idx, entry ->
                                val isHighlight = highlightId != null && entry.id == highlightId
                                val isFirst = idx == 0
                                val shape = RoundedCornerShape(12.dp)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shape)
                                        .background(
                                            when {
                                                isHighlight -> Color(0x33D49627)
                                                isFirst -> Color(0x12F3C45D)
                                                else -> Color(0x06FFFFFF)
                                            }
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = when {
                                                isHighlight -> Color(0xD9F5CA6A)
                                                isFirst -> Color(0x59D49B35)
                                                else -> Color(0x10FFFFFF)
                                            },
                                            shape = shape
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    when (idx) {
                                                        0 -> NunColors.GoldLight
                                                        1 -> Color(0xD9D7DFE8)
                                                        2 -> Color(0xD9C98A54)
                                                        else -> Color(0x12FFFFFF)
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${idx + 1}",
                                                style = TextStyle(
                                                    fontFamily = JakartaFontFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 12.sp,
                                                    fontFeatureSettings = "tnum",
                                                    color = if (idx <= 2) NunColors.LapisInk else Color(0xCCDFCCA0)
                                                )
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = entry.name,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    style = TextStyle(
                                                        fontFamily = JakartaFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 13.sp,
                                                        letterSpacing = 0.4.sp,
                                                        color = Color(0xFFFAF3E3)
                                                    )
                                                )
                                                if (isHighlight) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(NunColors.GoldLight)
                                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                                    ) {
                                                        Text(
                                                            text = "NEW",
                                                            style = TextStyle(
                                                                fontFamily = JakartaFontFamily,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                fontSize = 9.sp,
                                                                letterSpacing = 1.2.sp,
                                                                color = NunColors.LapisInk
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                            val perfectSuffix = if (entry.perfects > 0) " · ${entry.perfects}✦" else ""
                                            Text(
                                                text = "Folio ${GameConstants.toRoman(entry.wave)} · ×${entry.maxCombo}$perfectSuffix",
                                                style = TextStyle(
                                                    fontFamily = JakartaFontFamily,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 10.5.sp,
                                                    letterSpacing = 0.4.sp,
                                                    color = Color(0xB8CBB78C)
                                                )
                                            )
                                        }
                                    }

                                    Text(
                                        text = formatNumber(entry.score),
                                        style = TextStyle(
                                            fontFamily = JakartaFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.sp,
                                            fontFeatureSettings = "tnum",
                                            color = if (isFirst || isHighlight) NunColors.GoldBright else NunColors.ParchmentText
                                        ),
                                        modifier = Modifier.padding(start = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Color(0x38D49B35), thickness = 1.dp)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (scores.isNotEmpty()) {
                        if (confirmClear) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("ledger_confirm_clear_button")
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFB82D2D))
                                        .clickable(role = Role.Button) {
                                            onClear()
                                            confirmClear = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_confirm_clear).uppercase(),
                                        style = TextStyle(
                                            fontFamily = JakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            letterSpacing = 0.8.sp,
                                            color = Color.White
                                        )
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("ledger_keep_button")
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(role = Role.Button) { confirmClear = false }
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        tint = Color(0xBFDFCCA0),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.action_keep).uppercase(),
                                        style = TextStyle(
                                            fontFamily = JakartaFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp,
                                            color = Color(0xBFDFCCA0)
                                        )
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("ledger_reset_button")
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Button) { confirmClear = true }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = Color(0x9ECBB78C),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.action_reset).uppercase(),
                                    style = TextStyle(
                                        fontFamily = JakartaFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        letterSpacing = 0.8.sp,
                                        color = Color(0x9ECBB78C)
                                    )
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.size(1.dp))
                    }

                    GoldButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("ledger_done_button"),
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_done).uppercase(),
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                letterSpacing = 1.6.sp
                            )
                        )
                    }
                }
            }
        }
    }
}
