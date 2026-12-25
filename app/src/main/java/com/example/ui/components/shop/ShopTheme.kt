package com.example.ui.components.shop

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CatalogEntryMeta
import com.example.game.CosmeticRarity
import com.example.game.CosmeticsCatalog
import com.example.game.CrescentId
import com.example.game.ShopCategory
import com.example.ui.components.CosmeticThumb
import com.example.ui.components.formatNumber
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.NunColors

enum class ShopTab(val labelAr: String, val labelEn: String, val tag: String) {
    HOME("الرئيسية", "Home", "shop_tab_home"),
    BROWSE("المتجر", "Catalog", "shop_tab_browse"),
    BUNDLES("الباقات", "Bundles", "shop_tab_bundles"),
    CHESTS("الصناديق", "Chests", "shop_tab_chests"),
    SEASON("الموسم", "Season", "shop_tab_season"),
    EVENTS("المناسبات", "Events", "shop_tab_events"),
    WISHLIST("الأمنيات", "Wishlist", "shop_tab_wishlist")
}

internal fun parseAccentHex(hex: String, fallback: Color = NunColors.GoldLight): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

internal fun rarityColor(rarity: CosmeticRarity): Color = when (rarity) {
    CosmeticRarity.CLASSIC -> Color(0xFFD8C291)
    CosmeticRarity.RARE -> Color(0xFF38BDF8)
    CosmeticRarity.EPIC -> Color(0xFFE879F9)
    CosmeticRarity.MYTHIC -> Color(0xFFFBBF24)
    CosmeticRarity.LEGENDARY -> Color(0xFFFF6B8A)
}

internal fun rarityBadgeBg(rarity: CosmeticRarity): Color = when (rarity) {
    CosmeticRarity.CLASSIC -> Color(0x2EE5D4B3)
    CosmeticRarity.RARE -> Color(0x3638BDF8)
    CosmeticRarity.EPIC -> Color(0x3BE879F9)
    CosmeticRarity.MYTHIC -> Color(0x47FBBF24)
    CosmeticRarity.LEGENDARY -> Color(0x5CFF4D6D)
}

internal fun rarityBadgeText(rarity: CosmeticRarity): Color = when (rarity) {
    CosmeticRarity.CLASSIC -> Color(0xFFF2E5CA)
    CosmeticRarity.RARE -> Color(0xFFBAE6FD)
    CosmeticRarity.EPIC -> Color(0xFFF5D0FE)
    CosmeticRarity.MYTHIC -> Color(0xFFFDE68A)
    CosmeticRarity.LEGENDARY -> Color(0xFFFFF2B8)
}

internal fun rarityLabel(rarity: CosmeticRarity, isArabic: Boolean): String = if (isArabic) {
    when (rarity) {
        CosmeticRarity.CLASSIC -> "عادي"
        CosmeticRarity.RARE -> "نادر"
        CosmeticRarity.EPIC -> "ملحمي"
        CosmeticRarity.MYTHIC -> "أسطوري"
        CosmeticRarity.LEGENDARY -> "خرافي"
    }
} else {
    when (rarity) {
        CosmeticRarity.CLASSIC -> "Classic"
        CosmeticRarity.RARE -> "Rare"
        CosmeticRarity.EPIC -> "Epic"
        CosmeticRarity.MYTHIC -> "Mythic"
        CosmeticRarity.LEGENDARY -> "Legendary"
    }
}

internal fun categoryLabel(category: ShopCategory, isArabic: Boolean): String = if (isArabic) {
    when (category) {
        ShopCategory.STONE -> "حجر"
        ShopCategory.CRESCENT -> "قوس"
        ShopCategory.BACKGROUND -> "خلفية"
    }
} else {
    when (category) {
        ShopCategory.STONE -> "Orb"
        ShopCategory.CRESCENT -> "Arc"
        ShopCategory.BACKGROUND -> "Folio"
    }
}

@Composable
internal fun RichCosmeticCard(
    entry: CatalogEntryMeta,
    effectivePrice: Int,
    discountPercent: Int,
    owned: Boolean,
    equipped: Boolean,
    wishlisted: Boolean,
    canAfford: Boolean,
    unlimitedPoints: Boolean,
    isArabic: Boolean,
    onPreview: () -> Unit,
    onPrimaryClick: () -> Unit,
    onToggleWishlist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = rarityColor(entry.rarity)
    val glowPulse = if (entry.rarity >= CosmeticRarity.MYTHIC) {
        val transition = rememberInfiniteTransition(label = "rarity_glow")
        transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
            label = "rarity_alpha"
        ).value
    } else 0.72f

    val cardShape = RoundedCornerShape(16.dp)
    val borderColor = when {
        equipped -> Color(0xFFFFE188)
        owned -> Color(0x80D49B35)
        entry.rarity >= CosmeticRarity.RARE -> accent.copy(alpha = 0.55f * glowPulse)
        else -> Color(0x28F3C45D)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("shop_item_${entry.id}")
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        if (equipped) Color(0x36F3C45D) else accent.copy(alpha = if (owned) 0.10f else 0.08f),
                        if (canAfford || owned) Color(0xD90A1426) else Color(0xE6070D18)
                    )
                )
            )
            .border(if (equipped || entry.rarity >= CosmeticRarity.EPIC) 1.4.dp else 1.dp, borderColor, cardShape)
            .alpha(if (equipped || owned || canAfford) 1f else 0.88f)
            .clickable(role = Role.Button, onClick = onPreview)
            .padding(8.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            CosmeticThumb(category = entry.category, itemId = entry.id)

            // Rarity + New badges
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(rarityBadgeBg(entry.rarity))
                        .border(0.6.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = rarityLabel(entry.rarity, isArabic),
                        style = TextStyle(
                            fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 8.5.sp,
                            color = rarityBadgeText(entry.rarity)
                        )
                    )
                }
                if (entry.isNew && !owned) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xE610B981))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isArabic) "جديد" else "NEW",
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 8.sp,
                                color = Color(0xFF041A13)
                            )
                        )
                    }
                }
            }

            // Discount badge or Wishlist heart
            if (discountPercent > 0 && !owned) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFE11D48))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "-$discountPercent%",
                        style = TextStyle(
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp,
                            color = Color.White
                        )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0x99060E1D))
                    .clickable(role = Role.Button, onClick = onToggleWishlist),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (wishlisted) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (isArabic) "المفضلة" else "Wishlist",
                    tint = if (wishlisted) Color(0xFFFB7185) else Color(0xCCEBDAB2),
                    modifier = Modifier.size(14.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xA6060E1D))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Visibility,
                    contentDescription = if (isArabic) "معاينة" else "Preview",
                    tint = Color(0xCCFFE69A),
                    modifier = Modifier.size(11.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (isArabic) entry.nameAr else entry.nameEn,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                color = Color(0xFFFBF4E4)
            )
        )

        if (entry.category == ShopCategory.CRESCENT) {
            val bowDef = runCatching { CosmeticsCatalog.getCrescentDef(CrescentId.valueOf(entry.id)) }.getOrNull()
            if (bowDef != null) {
                val st = bowDef.stats
                val stars = "★".repeat(st.powerStars.coerceIn(1, 5))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 3.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0x33F3C45D))
                            .border(0.6.dp, Color(0x77F3C45D), RoundedCornerShape(5.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (isArabic) "قوة ${st.powerRating} $stars" else "PWR ${st.powerRating} $stars",
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 8.5.sp,
                                color = Color(0xFFFFE599)
                            )
                        )
                    }
                    Text(
                        text = if (isArabic) "ضرر ${st.damage}" else "DMG ${st.damage}",
                        style = TextStyle(
                            fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp,
                            color = Color(0xFFFF9B85)
                        )
                    )
                    if (st.goldBonusPct > 0) {
                        Text(
                            text = "+${st.goldBonusPct}% ◆",
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                color = Color(0xFF7CF5CF)
                            )
                        )
                    }
                }
            }
        }

        Text(
            text = if (isArabic) entry.descAr else entry.descEn,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 9.5.sp,
                lineHeight = 13.sp,
                color = Color(0xB8D8C6A0)
            )
        )

        Spacer(modifier = Modifier.height(6.dp))

        val pillShape = RoundedCornerShape(9.dp)
        when {
            equipped -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(pillShape)
                        .background(Color(0xFFFFE188))
                        .clickable(role = Role.Button, onClick = onPrimaryClick)
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = NunColors.LapisInk, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.size(3.dp))
                    Text(
                        text = if (isArabic) "مجهّز" else "Equipped",
                        style = TextStyle(
                            fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            color = NunColors.LapisInk
                        )
                    )
                }
            }
            owned -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(pillShape)
                        .background(Color(0xCC0D1B30))
                        .border(1.dp, Color(0x88F3C45D), pillShape)
                        .clickable(role = Role.Button, onClick = onPrimaryClick)
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isArabic) "مملوك • تجهيز" else "Owned • Equip",
                        style = TextStyle(
                            fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            color = Color(0xFFFCE9B6)
                        )
                    )
                }
            }
            else -> {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(pillShape)
                            .background(if (canAfford) Color(0xE6D49627) else Color(0x18FFFFFF))
                            .clickable(role = Role.Button, onClick = onPrimaryClick)
                            .padding(vertical = 5.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (!canAfford) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xCCCBB78C), modifier = Modifier.size(10.dp))
                            Spacer(modifier = Modifier.size(3.dp))
                        }
                        if (discountPercent > 0 && !unlimitedPoints) {
                            Text(
                                text = formatNumber(entry.basePrice),
                                style = TextStyle(
                                    fontFamily = JakartaFontFamily,
                                    fontSize = 8.5.sp,
                                    textDecoration = TextDecoration.LineThrough,
                                    color = if (canAfford) Color(0xAA0D1B30) else Color(0x88CBB78C)
                                )
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                        }
                        Text(
                            text = if (unlimitedPoints) {
                                if (isArabic) "مجاني" else "FREE"
                            } else {
                                "◆ ${formatNumber(effectivePrice)}"
                            },
                            style = TextStyle(
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.5.sp,
                                fontFeatureSettings = "tnum",
                                color = if (canAfford) NunColors.LapisInk else Color(0xCCCBB78C)
                            )
                        )
                    }
                }
                if (!canAfford && !unlimitedPoints) {
                    Text(
                        text = if (isArabic) "رصيد غير كافٍ • العب لتربح ذهباً" else "Need more Gold • Play to earn",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                            fontSize = 8.sp,
                            color = Color(0x99FDA4AF)
                        ),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}
