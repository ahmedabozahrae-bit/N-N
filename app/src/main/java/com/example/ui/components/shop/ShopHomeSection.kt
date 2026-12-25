package com.example.ui.components.shop

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CatalogEntryMeta
import com.example.game.ShopConfigData
import com.example.game.ShopEngine
import com.example.game.ShopState
import com.example.ui.components.GoldButton
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.NunColors
import kotlinx.coroutines.delay

@Composable
fun ShopHomeSection(
    shop: ShopState,
    config: ShopConfigData,
    isArabic: Boolean,
    onNavigateTab: (ShopTab) -> Unit,
    onClaimDailyGift: () -> Unit,
    onPreviewItem: (CatalogEntryMeta) -> Unit,
    onPrimaryItemClick: (CatalogEntryMeta, Int) -> Unit,
    onToggleWishlist: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var slideIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        var tick = 0
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
            tick++
            if (tick % 5 == 0 && config.heroSlides.isNotEmpty()) {
                slideIndex = (slideIndex + 1) % config.heroSlides.size
            }
        }
    }

    val dailyOffers = remember(config, nowMs / 60_000L) { ShopEngine.computeDailyOffers(config, nowMs) }
    val weeklyOffers = remember(config, nowMs / 60_000L) { ShopEngine.computeWeeklyOffers(config, nowMs) }
    val recommended = remember(shop, config, nowMs / 60_000L) { ShopEngine.recommendedItems(shop, config, nowMs) }
    val newItems = remember(config) { ShopEngine.buildAllEntries(config).filter { it.isNew } }
    val giftClaimedToday = shop.lastDailyGiftDayKey == ShopEngine.currentDayKey(nowMs)
    val dailyCountdown = ShopEngine.formatCountdown(ShopEngine.millisUntilNextDailyReset(nowMs))
    val weeklyCountdown = ShopEngine.formatCountdown(ShopEngine.millisUntilNextWeeklyReset(nowMs))

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        // Animated Hero Banner
        if (config.heroSlides.isNotEmpty()) {
            item(key = "hero_banner") {
                val slide = config.heroSlides[slideIndex % config.heroSlides.size]
                val accent = parseAccentHex(slide.accentHex)
                val targetTab = runCatching { ShopTab.valueOf(slide.targetTab) }.getOrDefault(ShopTab.BROWSE)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accent.copy(alpha = 0.24f),
                                    Color(0xF00A162B),
                                    Color(0xF5070E1D)
                                )
                            )
                        )
                        .border(1.2.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .animateContentSize()
                        .clickable(role = Role.Button) { onNavigateTab(targetTab) }
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(accent.copy(alpha = 0.24f))
                                    .border(0.8.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (isArabic) slide.badgeAr else slide.badgeEn,
                                    style = TextStyle(
                                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.sp,
                                        color = accent
                                    )
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                config.heroSlides.forEachIndexed { idx, _ ->
                                    Box(
                                        modifier = Modifier
                                            .size(width = if (idx == slideIndex) 16.dp else 6.dp, height = 6.dp)
                                            .clip(CircleShape)
                                            .background(if (idx == slideIndex) accent else Color(0x55FFFFFF))
                                            .clickable { slideIndex = idx }
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (isArabic) slide.titleAr else slide.titleEn,
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                color = Color(0xFFFFF5D9)
                            )
                        )
                        Text(
                            text = if (isArabic) slide.subtitleAr else slide.subtitleEn,
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp,
                                color = Color(0xCCE5D4B3)
                            )
                        )
                    }
                }
            }
        }

        // Daily Free Gift Card
        item(key = "daily_gift") {
            val nextStreak = if (giftClaimedToday) shop.dailyStreak else (shop.dailyStreak % 7) + 1
            val previewReward = ShopEngine.computeDailyGift(nextStreak)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            if (giftClaimedToday) listOf(Color(0xB30A182D), Color(0xB3081224))
                            else listOf(Color(0x3610B981), Color(0xEB0A182D))
                        )
                    )
                    .border(1.dp, if (giftClaimedToday) Color(0x40F3C45D) else Color(0xB334D399), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (giftClaimedToday) Color(0x22FFFFFF) else Color(0x3334D399)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (giftClaimedToday) Icons.Filled.CheckCircle else Icons.Filled.CardGiftcard,
                        contentDescription = null,
                        tint = if (giftClaimedToday) Color(0xAAFFE28A) else Color(0xFF6EE7B7),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "الهدية اليومية المجانية • يوم ${previewReward.streak}/7"
                        else "Daily Free Gift • Day ${previewReward.streak}/7",
                        style = TextStyle(
                            fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = Color(0xFFFFF5D9)
                        )
                    )
                    Text(
                        text = if (giftClaimedToday) {
                            if (isArabic) "تم الاستلام • تتجدد بعد $dailyCountdown" else "Claimed • Resets in $dailyCountdown"
                        } else {
                            if (isArabic) "+${previewReward.gold} ذهب  •  +${previewReward.eventTokens} ختم موسم  •  +${previewReward.seasonXp} XP"
                            else "+${previewReward.gold} Gold  •  +${previewReward.eventTokens} Tokens  •  +${previewReward.seasonXp} XP"
                        },
                        style = TextStyle(
                            fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.5.sp,
                            color = Color(0xCCE5D4B3)
                        )
                    )
                }
                if (!giftClaimedToday) {
                    GoldButton(
                        onClick = onClaimDailyGift,
                        modifier = Modifier.testTag("shop_daily_gift_btn"),
                        cornerRadius = 10.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (isArabic) "استلام" else "Claim",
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

        // Daily Rotating Offers with real countdown
        item(key = "daily_offers") {
            SectionHeader(
                title = if (isArabic) "عروض اليوم" else "Daily Offers",
                countdown = dailyCountdown,
                icon = Icons.Filled.LocalOffer,
                accent = Color(0xFFFB7185)
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dailyOffers, key = { it.entry.key }) { offer ->
                    val owned = ShopEngine.isOwned(shop, offer.entry.category, offer.entry.id)
                    val equipped = ShopEngine.isEquipped(shop, offer.entry.category, offer.entry.id)
                    RichCosmeticCard(
                        entry = offer.entry,
                        effectivePrice = offer.discountedPrice,
                        discountPercent = offer.discountPercent,
                        owned = owned,
                        equipped = equipped,
                        wishlisted = shop.wishlistIds.contains(offer.entry.key),
                        canAfford = shop.unlimitedPoints || shop.points >= offer.discountedPrice,
                        unlimitedPoints = shop.unlimitedPoints,
                        isArabic = isArabic,
                        onPreview = { onPreviewItem(offer.entry) },
                        onPrimaryClick = { onPrimaryItemClick(offer.entry, offer.discountedPrice) },
                        onToggleWishlist = { onToggleWishlist(offer.entry.key) },
                        modifier = Modifier.width(154.dp)
                    )
                }
            }
        }

        // Weekly Showcase with real countdown
        item(key = "weekly_offers") {
            SectionHeader(
                title = if (isArabic) "المتجر الأسبوعي" else "Weekly Showcase",
                countdown = weeklyCountdown,
                icon = Icons.Filled.Schedule,
                accent = Color(0xFFC084FC)
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(weeklyOffers, key = { it.entry.key }) { offer ->
                    val owned = ShopEngine.isOwned(shop, offer.entry.category, offer.entry.id)
                    val equipped = ShopEngine.isEquipped(shop, offer.entry.category, offer.entry.id)
                    RichCosmeticCard(
                        entry = offer.entry,
                        effectivePrice = offer.discountedPrice,
                        discountPercent = offer.discountPercent,
                        owned = owned,
                        equipped = equipped,
                        wishlisted = shop.wishlistIds.contains(offer.entry.key),
                        canAfford = shop.unlimitedPoints || shop.points >= offer.discountedPrice,
                        unlimitedPoints = shop.unlimitedPoints,
                        isArabic = isArabic,
                        onPreview = { onPreviewItem(offer.entry) },
                        onPrimaryClick = { onPrimaryItemClick(offer.entry, offer.discountedPrice) },
                        onToggleWishlist = { onToggleWishlist(offer.entry.key) },
                        modifier = Modifier.width(154.dp)
                    )
                }
            }
        }

        // Recommended For You
        if (recommended.isNotEmpty()) {
            item(key = "recommended") {
                SectionHeader(
                    title = if (isArabic) "مقترح لك" else "Recommended for You",
                    countdown = if (isArabic) "حسب أسلوبك" else "For your style",
                    icon = Icons.Filled.Star,
                    accent = Color(0xFF34D399)
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(recommended, key = { it.key }) { entry ->
                        val (effPrice, disc) = ShopEngine.effectivePriceFor(entry, config, nowMs)
                        val owned = ShopEngine.isOwned(shop, entry.category, entry.id)
                        val equipped = ShopEngine.isEquipped(shop, entry.category, entry.id)
                        RichCosmeticCard(
                            entry = entry,
                            effectivePrice = effPrice,
                            discountPercent = disc,
                            owned = owned,
                            equipped = equipped,
                            wishlisted = shop.wishlistIds.contains(entry.key),
                            canAfford = shop.unlimitedPoints || shop.points >= effPrice,
                            unlimitedPoints = shop.unlimitedPoints,
                            isArabic = isArabic,
                            onPreview = { onPreviewItem(entry) },
                            onPrimaryClick = { onPrimaryItemClick(entry, effPrice) },
                            onToggleWishlist = { onToggleWishlist(entry.key) },
                            modifier = Modifier.width(154.dp)
                        )
                    }
                }
            }
        }

        // New Releases
        if (newItems.isNotEmpty()) {
            item(key = "new_items") {
                SectionHeader(
                    title = if (isArabic) "جديد في الخزانة" else "New Arrivals",
                    countdown = null,
                    icon = Icons.Filled.AutoAwesome,
                    accent = NunColors.GoldLight
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(newItems, key = { it.key }) { entry ->
                        val (effPrice, disc) = ShopEngine.effectivePriceFor(entry, config, nowMs)
                        val owned = ShopEngine.isOwned(shop, entry.category, entry.id)
                        val equipped = ShopEngine.isEquipped(shop, entry.category, entry.id)
                        RichCosmeticCard(
                            entry = entry,
                            effectivePrice = effPrice,
                            discountPercent = disc,
                            owned = owned,
                            equipped = equipped,
                            wishlisted = shop.wishlistIds.contains(entry.key),
                            canAfford = shop.unlimitedPoints || shop.points >= effPrice,
                            unlimitedPoints = shop.unlimitedPoints,
                            isArabic = isArabic,
                            onPreview = { onPreviewItem(entry) },
                            onPrimaryClick = { onPrimaryItemClick(entry, effPrice) },
                            onToggleWishlist = { onToggleWishlist(entry.key) },
                            modifier = Modifier.width(154.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    countdown: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    color = Color(0xFFFFF2CF)
                )
            )
        }
        if (countdown != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xB3091426))
                    .border(0.8.dp, accent.copy(alpha = 0.55f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = countdown,
                    style = TextStyle(
                        fontFamily = JakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        fontFeatureSettings = "tnum",
                        color = accent
                    )
                )
            }
        }
    }
}
