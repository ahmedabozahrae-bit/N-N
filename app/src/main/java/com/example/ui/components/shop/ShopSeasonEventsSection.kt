package com.example.ui.components.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.EventItemConfig
import com.example.game.LoyaltyLevelConfig
import com.example.game.QuestConfig
import com.example.game.SeasonPassTierConfig
import com.example.game.ShopConfigData
import com.example.game.ShopEngine
import com.example.game.ShopState
import com.example.ui.components.CosmeticThumb
import com.example.ui.components.GoldButton
import com.example.ui.components.formatNumber
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.NunColors

@Composable
fun ShopSeasonSection(
    shop: ShopState,
    config: ShopConfigData,
    isArabic: Boolean,
    onUnlockPremiumPass: () -> Unit,
    onClaimPassTier: (SeasonPassTierConfig, Boolean) -> Unit,
    onClaimQuest: (QuestConfig) -> Unit,
    onClaimLoyalty: (LoyaltyLevelConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentLoyalty = ShopEngine.currentLoyaltyLevel(shop.loyaltyXp, config)
    val nextLoyalty = ShopEngine.nextLoyaltyLevel(shop.loyaltyXp, config)
    val loyaltyProgress = if (nextLoyalty != null) {
        ((shop.loyaltyXp - currentLoyalty.xpRequired).toFloat() / (nextLoyalty.xpRequired - currentLoyalty.xpRequired).coerceAtLeast(1)).coerceIn(0f, 1f)
    } else 1f
    val maxPassXp = config.seasonPassTiers.maxOfOrNull { it.xpRequired } ?: 1000
    val passProgress = (shop.seasonXp.toFloat() / maxPassXp.toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        // Loyalty Mastery Card
        item(key = "loyalty_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0x36F3C45D), Color(0xEB091426))))
                    .border(1.dp, Color(0x99F3C45D), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = NunColors.GoldLight, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = if (isArabic) "مستوى الولاء ${currentLoyalty.level}: ${currentLoyalty.titleAr}"
                                else "Loyalty Lv.${currentLoyalty.level}: ${currentLoyalty.titleEn}",
                                style = TextStyle(
                                    fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    color = Color(0xFFFFF5D9)
                                )
                            )
                            Text(
                                text = if (isArabic) "تُكسب الخبرة من اللعب والاستمرار وليس من الصرف فقط"
                                else "Earned through playing & consistency, not spending",
                                style = TextStyle(
                                    fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                    fontSize = 9.5.sp,
                                    color = Color(0xCCE5D4B3)
                                )
                            )
                        }
                    }
                    Text(
                        text = "${shop.loyaltyXp} XP",
                        style = TextStyle(
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = NunColors.GoldLight
                        )
                    )
                }
                LinearProgressIndicator(
                    progress = { loyaltyProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = NunColors.GoldLight,
                    trackColor = Color(0x33FFFFFF)
                )
                val claimableLoyalty = config.loyaltyLevels.filter {
                    currentLoyalty.level >= it.level && it.rewardGold > 0 && !shop.claimedLoyaltyLevels.contains(it.level)
                }
                if (claimableLoyalty.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(claimableLoyalty, key = { it.level }) { lvl ->
                            GoldButton(
                                onClick = { onClaimLoyalty(lvl) },
                                cornerRadius = 8.dp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "استلام Lv.${lvl.level}: +${lvl.rewardGold} ◆" else "Claim Lv.${lvl.level}: +${lvl.rewardGold} ◆",
                                    style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 10.sp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Season Pass Header
        item(key = "season_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0x3334D399), Color(0xEB0A182D))))
                    .border(1.dp, Color(0x9934D399), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) config.seasonTitleAr else config.seasonTitleEn,
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                                color = Color(0xFFD1FAE5)
                            )
                        )
                        Text(
                            text = if (isArabic) "الخبرة: ${shop.seasonXp} / $maxPassXp XP • مسار تجميلي بالكامل"
                            else "XP: ${shop.seasonXp} / $maxPassXp • 100% cosmetic track",
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontSize = 10.sp,
                                color = Color(0xCCE5D4B3)
                            )
                        )
                    }
                    if (!shop.seasonPassPremium) {
                        GoldButton(
                            onClick = onUnlockPremiumPass,
                            enabled = shop.unlimitedPoints || shop.points >= config.premiumPassPriceGold,
                            cornerRadius = 10.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (shop.unlimitedPoints) {
                                    if (isArabic) "تفعيل المميز" else "Unlock"
                                } else {
                                    if (isArabic) "المميز ◆ ${formatNumber(config.premiumPassPriceGold)}"
                                    else "Pass ◆ ${formatNumber(config.premiumPassPriceGold)}"
                                },
                                style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 10.5.sp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x3334D399))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color(0xFF6EE7B7), modifier = Modifier.size(14.dp))
                            Text(
                                text = if (isArabic) "مفعّل" else "Active",
                                style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 10.sp, color = Color(0xFFD1FAE5))
                            )
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { passProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = Color(0xFF34D399),
                    trackColor = Color(0x33FFFFFF)
                )
            }
        }

        // Quests Section
        item(key = "quests_title") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.TaskAlt, contentDescription = null, tint = Color(0xFF67E8F9), modifier = Modifier.size(16.dp))
                Text(
                    text = if (isArabic) "المهام اليومية والأسبوعية" else "Daily & Weekly Quests",
                    style = TextStyle(
                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.5.sp,
                        color = Color(0xFFFFF2CF)
                    )
                )
            }
        }

        items(config.quests, key = { it.id }) { quest ->
            val isDaily = quest.scope == "DAILY"
            val progress = (if (isDaily) shop.dailyQuestProgress[quest.id] else shop.weeklyQuestProgress[quest.id]) ?: 0
            val claimed = if (isDaily) shop.claimedDailyQuests.contains(quest.id) else shop.claimedWeeklyQuests.contains(quest.id)
            val done = progress >= quest.target
            val ratio = (progress.toFloat() / quest.target.coerceAtLeast(1)).coerceIn(0f, 1f)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xD90A1528))
                    .border(1.dp, if (done && !claimed) Color(0xCC34D399) else Color(0x33F3C45D), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) {
                                "${if (isDaily) "يومية" else "أسبوعية"} • ${quest.titleAr}"
                            } else {
                                "${if (isDaily) "Daily" else "Weekly"} • ${quest.titleEn}"
                            },
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = Color(0xFFFFF5D9)
                            )
                        )
                        Text(
                            text = if (isArabic) "المكافأة: +${quest.rewardGold} ذهب • +${quest.rewardEventTokens} ختم • +${quest.rewardSeasonXp} XP"
                            else "Reward: +${quest.rewardGold} Gold • +${quest.rewardEventTokens} Tokens • +${quest.rewardSeasonXp} XP",
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontSize = 9.5.sp,
                                color = Color(0xB8D8C291)
                            )
                        )
                    }
                    when {
                        claimed -> Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(20.dp))
                        done -> GoldButton(
                            onClick = { onClaimQuest(quest) },
                            cornerRadius = 8.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isArabic) "استلام" else "Claim",
                                style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 10.sp)
                            )
                        }
                        else -> Text(
                            text = "$progress/${quest.target}",
                            style = TextStyle(fontFamily = JakartaFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFFE5D4B3))
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = if (done) Color(0xFF34D399) else Color(0xFF38BDF8),
                    trackColor = Color(0x28FFFFFF)
                )
            }
        }

        // 10-Tier Pass Track
        item(key = "tiers_title") {
            Text(
                text = if (isArabic) "مكافآت التذكرة (المجاني والمميز)" else "Pass Tiers (Free & Premium)",
                style = TextStyle(
                    fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.5.sp,
                    color = Color(0xFFFFF2CF)
                )
            )
        }

        items(config.seasonPassTiers, key = { it.tier }) { tier ->
            val unlocked = shop.seasonXp >= tier.xpRequired
            val freeClaimed = shop.claimedFreePassTiers.contains(tier.tier)
            val premClaimed = shop.claimedPremiumPassTiers.contains(tier.tier)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xD9091426))
                    .border(1.dp, if (unlocked) Color(0x88F3C45D) else Color(0x28FFFFFF), RoundedCornerShape(12.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (unlocked) NunColors.GoldLight else Color(0x24FFFFFF)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${tier.tier}",
                        style = TextStyle(
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = if (unlocked) NunColors.LapisInk else Color(0xB8E5D4B3)
                        )
                    )
                }
                TierPill(
                    label = if (isArabic) "مجاني: ${tier.freeLabelAr}" else "Free: ${tier.freeLabelEn}",
                    unlocked = unlocked,
                    claimed = freeClaimed,
                    isPremium = false,
                    onClick = { onClaimPassTier(tier, false) },
                    modifier = Modifier.weight(1f)
                )
                TierPill(
                    label = if (isArabic) "مميز: ${tier.premiumLabelAr}" else "Pro: ${tier.premiumLabelEn}",
                    unlocked = unlocked && shop.seasonPassPremium,
                    claimed = premClaimed,
                    isPremium = true,
                    onClick = { onClaimPassTier(tier, true) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TierPill(
    label: String,
    unlocked: Boolean,
    claimed: Boolean,
    isPremium: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        claimed -> Color(0x2810B981)
        unlocked && isPremium -> Color(0x36FBBF24)
        unlocked -> Color(0x2838BDF8)
        else -> Color(0x14FFFFFF)
    }
    val border = when {
        claimed -> Color(0x8834D399)
        unlocked && isPremium -> Color(0xCCFBBF24)
        unlocked -> Color(0xAA38BDF8)
        else -> Color(0x24FFFFFF)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(0.8.dp, border, RoundedCornerShape(9.dp))
            .clickable(enabled = unlocked && !claimed, role = Role.Button, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = when {
                claimed -> Icons.Filled.CheckCircle
                unlocked -> if (isPremium) Icons.Filled.WorkspacePremium else Icons.Filled.TaskAlt
                else -> Icons.Filled.Lock
            },
            contentDescription = null,
            tint = border,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            maxLines = 2,
            style = TextStyle(
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                color = if (unlocked || claimed) Color(0xFFFFF5D9) else Color(0x88E5D4B3)
            )
        )
    }
}

@Composable
fun ShopEventsSection(
    shop: ShopState,
    config: ShopConfigData,
    isArabic: Boolean,
    onBuyEventItem: (EventItemConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedEventId by remember(config.events) {
        mutableStateOf(config.events.firstOrNull()?.id ?: "")
    }
    val activeEvent = config.events.firstOrNull { it.id == selectedEventId } ?: config.events.firstOrNull()

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        item(key = "event_tabs") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(config.events, key = { it.id }) { ev ->
                    val accent = parseAccentHex(ev.accentHex)
                    val active = ev.id == activeEvent?.id
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) accent else Color(0x14FFFFFF))
                            .border(1.dp, if (active) accent else accent.copy(alpha = 0.45f), CircleShape)
                            .clickable(role = Role.Tab) { selectedEventId = ev.id }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = if (isArabic) ev.nameAr else ev.nameEn,
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                color = if (active) NunColors.LapisInk else Color(0xFFEBDAB2)
                            )
                        )
                    }
                }
            }
        }

        if (activeEvent != null) {
            val accent = parseAccentHex(activeEvent.accentHex)
            item(key = "event_banner_${activeEvent.id}") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.28f), Color(0xEB091426))))
                        .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.NightsStay, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) activeEvent.nameAr else activeEvent.nameEn,
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                color = Color(0xFFFFF5D9)
                            )
                        )
                        Text(
                            text = if (isArabic) activeEvent.subtitleAr else activeEvent.subtitleEn,
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontSize = 10.5.sp,
                                color = Color(0xCCE5D4B3)
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xD9081224))
                            .border(1.dp, accent, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "☾ ${formatNumber(shop.eventTokens)}",
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp,
                                color = accent
                            )
                        )
                    }
                }
            }

            items(activeEvent.items, key = { it.key() }) { evItem ->
                val cat = evItem.shopCategory()
                val entry = if (cat != null) ShopEngine.findEntry(cat, evItem.id, config) else null
                if (cat != null && entry != null) {
                    val owned = ShopEngine.isOwned(shop, cat, evItem.id)
                    val canAfford = shop.unlimitedPoints || shop.eventTokens >= evItem.tokenPrice
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xD90A1528))
                            .border(1.dp, if (owned) Color(0x8834D399) else accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CosmeticThumb(
                            category = cat,
                            itemId = evItem.id,
                            modifier = Modifier.size(width = 84.dp, height = 58.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) entry.nameAr else entry.nameEn,
                                style = TextStyle(
                                    fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    color = Color(0xFFFFF5D9)
                                )
                            )
                            Text(
                                text = if (isArabic) rarityLabel(entry.rarity, true) else rarityLabel(entry.rarity, false),
                                style = TextStyle(
                                    fontFamily = CairoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = rarityColor(entry.rarity)
                                )
                            )
                        }
                        if (owned) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color(0x2810B981))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "مملوك" else "Owned",
                                    style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, color = Color(0xFFA7F3D0))
                                )
                            }
                        } else {
                            GoldButton(
                                onClick = { onBuyEventItem(evItem) },
                                enabled = canAfford,
                                cornerRadius = 9.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "☾ ${formatNumber(evItem.tokenPrice)}",
                                    style = TextStyle(fontFamily = JakartaFontFamily, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
