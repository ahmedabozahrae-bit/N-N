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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CatalogEntryMeta
import com.example.game.CosmeticRarity
import com.example.game.ShopCategory
import com.example.game.ShopConfigData
import com.example.game.ShopEngine
import com.example.game.ShopState
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.NunColors

private enum class OwnershipFilter { ALL, OWNED, UNOWNED }
private enum class PriceFilter { ALL, UNDER_500, MID_500_2000, OVER_2000 }

@Composable
fun ShopBrowseSection(
    shop: ShopState,
    config: ShopConfigData,
    isArabic: Boolean,
    wishlistOnly: Boolean,
    onPreviewItem: (CatalogEntryMeta) -> Unit,
    onPrimaryItemClick: (CatalogEntryMeta, Int) -> Unit,
    onToggleWishlist: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf<ShopCategory?>(null) }
    var rarityFilter by remember { mutableStateOf<CosmeticRarity?>(null) }
    var ownershipFilter by remember { mutableStateOf(OwnershipFilter.ALL) }
    var priceFilter by remember { mutableStateOf(PriceFilter.ALL) }

    val allEntries = remember(config) { ShopEngine.buildAllEntries(config) }
    val wishlistDiscountAlerts = remember(shop.wishlistIds, config) {
        shop.wishlistIds.count { key ->
            val offer = ShopEngine.bestActiveOfferForKey(key, config)
            offer != null && offer.discountPercent > 0
        }
    }

    val filtered = remember(allEntries, query, categoryFilter, rarityFilter, ownershipFilter, priceFilter, wishlistOnly, shop) {
        val q = query.trim().lowercase()
        allEntries.filter { entry ->
            if (wishlistOnly && !shop.wishlistIds.contains(entry.key)) return@filter false
            if (categoryFilter != null && entry.category != categoryFilter) return@filter false
            if (rarityFilter != null && entry.rarity != rarityFilter) return@filter false
            val owned = ShopEngine.isOwned(shop, entry.category, entry.id)
            if (ownershipFilter == OwnershipFilter.OWNED && !owned) return@filter false
            if (ownershipFilter == OwnershipFilter.UNOWNED && owned) return@filter false
            val (effPrice, _) = ShopEngine.effectivePriceFor(entry, config)
            when (priceFilter) {
                PriceFilter.ALL -> Unit
                PriceFilter.UNDER_500 -> if (effPrice > 500) return@filter false
                PriceFilter.MID_500_2000 -> if (effPrice < 501 || effPrice > 2000) return@filter false
                PriceFilter.OVER_2000 -> if (effPrice <= 2000) return@filter false
            }
            if (q.isNotEmpty()) {
                val match = entry.nameAr.lowercase().contains(q) ||
                    entry.nameEn.lowercase().contains(q) ||
                    entry.descAr.lowercase().contains(q) ||
                    entry.descEn.lowercase().contains(q)
                if (!match) return@filter false
            }
            true
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (wishlistOnly && wishlistDiscountAlerts > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x36E11D48))
                    .border(1.dp, Color(0xCCFB7185), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color(0xFFFDA4AF), modifier = Modifier.size(16.dp))
                Text(
                    text = if (isArabic) "تنبيه خصم: يوجد $wishlistDiscountAlerts عنصر من أمنياتك بخصم اليوم أو الأسبوع!"
                    else "Discount Alert: $wishlistDiscountAlerts wishlisted item(s) are currently on sale!",
                    style = TextStyle(
                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color(0xFFFFE4E6)
                    )
                )
            }
        }

        // Search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xDE081224))
                .border(1.dp, Color(0x59D49B35), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = Color(0xC7F1BD53), modifier = Modifier.size(16.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = Color(0xFFFFF5D6)
                ),
                cursorBrush = SolidColor(NunColors.GoldLight),
                modifier = Modifier
                    .weight(1f)
                    .testTag("shop_search_input"),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) {
                            Text(
                                text = if (isArabic) "ابحث باسم العنصر أو وصفه..." else "Search by name or style...",
                                style = TextStyle(
                                    fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                    fontSize = 12.sp,
                                    color = Color(0x7ACBB78C)
                                )
                            )
                        }
                        inner()
                    }
                }
            )
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { query = "" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = Color(0xCCF3C45D), modifier = Modifier.size(14.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Filter Chips Row 1: Category & Ownership
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilterPill(
                    label = if (isArabic) "الكل (${allEntries.size})" else "All",
                    active = categoryFilter == null,
                    onClick = { categoryFilter = null }
                )
            }
            items(ShopCategory.entries) { cat ->
                FilterPill(
                    label = categoryLabel(cat, isArabic),
                    active = categoryFilter == cat,
                    onClick = { categoryFilter = if (categoryFilter == cat) null else cat }
                )
            }
            item {
                FilterPill(
                    label = if (isArabic) "أملكه" else "Owned",
                    active = ownershipFilter == OwnershipFilter.OWNED,
                    onClick = {
                        ownershipFilter = if (ownershipFilter == OwnershipFilter.OWNED) OwnershipFilter.ALL else OwnershipFilter.OWNED
                    }
                )
            }
            item {
                FilterPill(
                    label = if (isArabic) "لا أملكه" else "Unowned",
                    active = ownershipFilter == OwnershipFilter.UNOWNED,
                    onClick = {
                        ownershipFilter = if (ownershipFilter == OwnershipFilter.UNOWNED) OwnershipFilter.ALL else OwnershipFilter.UNOWNED
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Filter Chips Row 2: Rarity & Price
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(CosmeticRarity.entries) { rarity ->
                FilterPill(
                    label = rarityLabel(rarity, isArabic),
                    active = rarityFilter == rarity,
                    accent = rarityColor(rarity),
                    onClick = { rarityFilter = if (rarityFilter == rarity) null else rarity }
                )
            }
            item {
                FilterPill(
                    label = if (isArabic) "≤ 500" else "≤ 500",
                    active = priceFilter == PriceFilter.UNDER_500,
                    onClick = { priceFilter = if (priceFilter == PriceFilter.UNDER_500) PriceFilter.ALL else PriceFilter.UNDER_500 }
                )
            }
            item {
                FilterPill(
                    label = "500–2K",
                    active = priceFilter == PriceFilter.MID_500_2000,
                    onClick = { priceFilter = if (priceFilter == PriceFilter.MID_500_2000) PriceFilter.ALL else PriceFilter.MID_500_2000 }
                )
            }
            item {
                FilterPill(
                    label = "> 2K",
                    active = priceFilter == PriceFilter.OVER_2000,
                    onClick = { priceFilter = if (priceFilter == PriceFilter.OVER_2000) PriceFilter.ALL else PriceFilter.OVER_2000 }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = if (wishlistOnly) Icons.Filled.Favorite else Icons.Filled.Inventory2,
                    contentDescription = null,
                    tint = Color(0x66F3C45D),
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (wishlistOnly) {
                        if (isArabic) "قائمة أمنياتك فارغة حالياً" else "Your wishlist is currently empty"
                    } else {
                        if (isArabic) "لا توجد عناصر تطابق البحث والفلتر" else "No items match your search & filters"
                    },
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color(0xCCE5D4B3)
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (wishlistOnly) {
                        if (isArabic) "اضغط على القلب في أي عنصر لتصلك تنبيهات الخصم" else "Tap the heart on any item to track discounts"
                    } else {
                        if (isArabic) "جرّب مسح بعض الفلاتر أو البحث بكلمة أخرى" else "Try clearing a filter or searching differently"
                    },
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                        fontSize = 11.sp,
                        color = Color(0x88CBB78C)
                    )
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 134.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(filtered, key = { it.key }) { entry ->
                    val (effPrice, disc) = ShopEngine.effectivePriceFor(entry, config)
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
                        onToggleWishlist = { onToggleWishlist(entry.key) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    active: Boolean,
    accent: Color = NunColors.GoldLight,
    onClick: () -> Unit
) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .clip(shape)
            .background(if (active) accent else Color(0x12FFFFFF))
            .border(1.dp, if (active) accent else accent.copy(alpha = 0.35f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = TextStyle(
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 10.5.sp,
                color = if (active) NunColors.LapisInk else Color(0xDCEAD9B3)
            )
        )
    }
}
