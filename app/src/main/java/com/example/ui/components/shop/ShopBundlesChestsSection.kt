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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.BundleConfig
import com.example.game.ChestConfig
import com.example.game.ShopConfigData
import com.example.game.ShopEngine
import com.example.game.ShopState
import com.example.ui.components.CosmeticThumb
import com.example.ui.components.GoldButton
import com.example.ui.components.formatNumber
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.NunColors
import kotlin.math.max

@Composable
fun ShopBundlesSection(
    shop: ShopState,
    config: ShopConfigData,
    isArabic: Boolean,
    onBuyBundle: (BundleConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        items(config.bundles, key = { it.id }) { bundle ->
            val quote = ShopEngine.quoteBundle(bundle, shop, config)
            val canAfford = shop.unlimitedPoints || shop.points >= quote.finalPrice

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shop_bundle_${bundle.id}")
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x2EF3C45D), Color(0xEB091426))
                        )
                    )
                    .border(1.2.dp, Color(0x88F3C45D), RoundedCornerShape(18.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) bundle.nameAr else bundle.nameEn,
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                color = Color(0xFFFFF5D9)
                            )
                        )
                        Text(
                            text = if (isArabic) bundle.descriptionAr else bundle.descriptionEn,
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontSize = 11.sp,
                                color = Color(0xCCE5D4B3)
                            )
                        )
                    }
                    if (!quote.isFullyOwned && quote.savingsPercent > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF10B981))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isArabic) "وفّر ${quote.savingsPercent}%" else "SAVE ${quote.savingsPercent}%",
                                style = TextStyle(
                                    fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    color = Color(0xFF032117)
                                )
                            )
                        }
                    }
                }

                // Bundle item thumbnails
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bundle.items.forEach { ref ->
                        val cat = ref.shopCategory()
                        if (cat != null) {
                            val isOwned = ShopEngine.isOwned(shop, cat, ref.id)
                            Box(modifier = Modifier.weight(1f)) {
                                CosmeticThumb(category = cat, itemId = ref.id)
                                if (isOwned) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF10B981)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        if (quote.ownedCount > 0 && !quote.isFullyOwned) {
                            Text(
                                text = if (isArabic) "تم خصم ${formatNumber(quote.ownedValue)} ذهب للعناصر المملوكة (${quote.ownedCount}/${quote.totalCount})"
                                else "Deducted ${formatNumber(quote.ownedValue)} Gold for owned (${quote.ownedCount}/${quote.totalCount})",
                                style = TextStyle(
                                    fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                    fontSize = 9.5.sp,
                                    color = Color(0xFF6EE7B7)
                                )
                            )
                        }
                        if (!quote.isFullyOwned) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "◆ ${formatNumber(quote.totalBaseValue - quote.ownedValue)}",
                                    style = TextStyle(
                                        fontFamily = JakartaFontFamily,
                                        fontSize = 11.sp,
                                        textDecoration = TextDecoration.LineThrough,
                                        color = Color(0x99CBB78C)
                                    )
                                )
                                Text(
                                    text = if (isArabic) "توفير حقيقي: ${formatNumber(quote.savingsGold)} ذهب"
                                    else "True saving: ${formatNumber(quote.savingsGold)} Gold",
                                    style = TextStyle(
                                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = Color(0xFFFDE68A)
                                    )
                                )
                            }
                        }
                    }

                    if (quote.isFullyOwned) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x2810B981))
                                .border(1.dp, Color(0x8834D399), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (isArabic) "مملوكة بالكامل" else "Owned",
                                style = TextStyle(
                                    fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp,
                                    color = Color(0xFFA7F3D0)
                                )
                            )
                        }
                    } else {
                        GoldButton(
                            onClick = { onBuyBundle(bundle) },
                            enabled = canAfford,
                            cornerRadius = 10.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (shop.unlimitedPoints) {
                                    if (isArabic) "فتح مجاناً" else "Claim Free"
                                } else {
                                    "◆ ${formatNumber(quote.finalPrice)}"
                                },
                                style = TextStyle(
                                    fontFamily = JakartaFontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.5.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShopChestsSection(
    shop: ShopState,
    config: ShopConfigData,
    isArabic: Boolean,
    onOpenChest: (ChestConfig) -> Unit,
    onShowOdds: (ChestConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val toEpic = max(0, ShopEngine.PITY_EPIC_THRESHOLD - shop.chestPityCounter)
    val toMythic = max(0, ShopEngine.PITY_MYTHIC_THRESHOLD - shop.chestPityCounter)
    val pityRatio = (shop.chestPityCounter.toFloat() / ShopEngine.PITY_MYTHIC_THRESHOLD.toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        // Pity protection & honesty banner
        item(key = "pity_banner") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xEB0A182D))
                    .border(1.dp, Color(0x88C084FC), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = Color(0xFFD8B4FE), modifier = Modifier.size(18.dp))
                    Text(
                        text = if (isArabic) "حماية من الحظ السيئ + تعويض المكرر 50%"
                        else "Pity Protection + 50% Duplicate Refund",
                        style = TextStyle(
                            fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.5.sp,
                            color = Color(0xFFF3E8FF)
                        )
                    )
                }
                LinearProgressIndicator(
                    progress = { pityRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape),
                    color = Color(0xFFE879F9),
                    trackColor = Color(0x33FFFFFF)
                )
                Text(
                    text = if (isArabic) {
                        "فتحت ${shop.chestsOpened} صندوق • ضمان ملحمي+ خلال $toEpic • ضمان أسطوري+ خلال $toMythic"
                    } else {
                        "Opened ${shop.chestsOpened} • Epic+ guarantee in $toEpic • Mythic+ in $toMythic"
                    },
                    style = TextStyle(
                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                        fontSize = 10.5.sp,
                        color = Color(0xCCE5D4B3)
                    )
                )
            }
        }

        items(config.chests, key = { it.id }) { chest ->
            val rarity = chest.rarityEnum()
            val accent = rarityColor(rarity)
            val canAfford = shop.unlimitedPoints || shop.points >= chest.priceGold

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shop_chest_${chest.id}")
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(accent.copy(alpha = 0.22f), Color(0xEC091426))
                        )
                    )
                    .border(1.2.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (rarity >= com.example.game.CosmeticRarity.EPIC) Icons.Filled.CardGiftcard else Icons.Filled.Inventory,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) chest.nameAr else chest.nameEn,
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                color = Color(0xFFFFF5D9)
                            )
                        )
                        Text(
                            text = if (isArabic) chest.descriptionAr else chest.descriptionEn,
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontSize = 10.5.sp,
                                color = Color(0xCCE5D4B3)
                            )
                        )
                    }
                }

                // Inline disclosed odds strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    chest.odds.filter { it.percent > 0 }.forEach { row ->
                        val r = row.rarityEnum()
                        Box(
                            modifier = Modifier
                                .weight(row.percent.toFloat())
                                .clip(RoundedCornerShape(6.dp))
                                .background(rarityColor(r).copy(alpha = 0.28f))
                                .border(0.6.dp, rarityColor(r).copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .padding(vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${row.percent}%",
                                style = TextStyle(
                                    fontFamily = JakartaFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 8.5.sp,
                                    color = rarityBadgeText(r)
                                )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x14FFFFFF))
                            .clickable(role = Role.Button) { onShowOdds(chest) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = Color(0xFFF3C45D), modifier = Modifier.size(14.dp))
                        Text(
                            text = if (isArabic) "عرض النسب الكاملة" else "Full Odds",
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = Color(0xFFF3C45D)
                            )
                        )
                    }

                    GoldButton(
                        onClick = { onOpenChest(chest) },
                        enabled = canAfford,
                        cornerRadius = 10.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (shop.unlimitedPoints) {
                                if (isArabic) "افتح الآن" else "Open Now"
                            } else {
                                if (isArabic) "افتح ◆ ${formatNumber(chest.priceGold)}" else "Open ◆ ${formatNumber(chest.priceGold)}"
                            },
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }
        }
    }
}
