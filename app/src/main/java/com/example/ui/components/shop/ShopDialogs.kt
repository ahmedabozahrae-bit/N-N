package com.example.ui.components.shop

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.BackgroundId
import com.example.game.CatalogEntryMeta
import com.example.game.ChestConfig
import com.example.game.ChestRewardResult
import com.example.game.CosmeticsCatalog
import com.example.game.CosmeticsRenderer
import com.example.game.CrescentDrawOpts
import com.example.game.CrescentId
import com.example.game.GiftReceipt
import com.example.game.ShopCategory
import com.example.game.ShopConfigData
import com.example.game.ShopEngine
import com.example.game.ShopState
import com.example.game.StoneId
import com.example.ui.components.CosmeticThumb
import com.example.ui.components.FolioCard
import com.example.ui.components.GoldButton
import com.example.ui.components.formatNumber
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.NunColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun InteractivePreviewDialog(
    entry: CatalogEntryMeta,
    effectivePrice: Int,
    discountPercent: Int,
    owned: Boolean,
    equipped: Boolean,
    wishlisted: Boolean,
    shop: ShopState,
    config: ShopConfigData,
    isArabic: Boolean,
    onPlayRaritySound: () -> Unit,
    onToggleWishlist: () -> Unit,
    onRequestBuyConfirm: () -> Unit,
    onOpenGift: () -> Unit,
    onEquip: () -> Unit,
    onDismiss: () -> Unit
) {
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var blazeMode by remember { mutableStateOf(true) }
    val inf = rememberInfiniteTransition(label = "preview_anim")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "preview_phase"
    )
    val accent = rarityColor(entry.rarity)
    val canAfford = shop.unlimitedPoints || shop.points >= effectivePrice

    LaunchedEffect(entry.key) {
        onPlayRaritySound()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9050B16))
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        FolioCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clickable {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) entry.nameAr else entry.nameEn,
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp,
                                color = Color(0xFFFFF5D9)
                            )
                        )
                        Text(
                            text = "${rarityLabel(entry.rarity, isArabic)} • ${categoryLabel(entry.category, isArabic)}",
                            style = TextStyle(
                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = accent
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(1.dp, Color(0x66F3C45D), CircleShape)
                            .clickable(role = Role.Button, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, tint = Color(0xFFEBDAB2), modifier = Modifier.size(16.dp))
                    }
                }

                // Live drag-to-rotate & zoom Canvas stage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.radialGradient(
                                listOf(accent.copy(alpha = 0.25f), Color(0xF5071020))
                            )
                        )
                        .border(1.2.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            detectDragGestures { _, dragAmount ->
                                rotationDeg += dragAmount.x * 0.7f
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val native = drawContext.canvas.nativeCanvas
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        native.save()
                        when (entry.category) {
                            ShopCategory.STONE -> {
                                val def = CosmeticsCatalog.getStoneDef(runCatching { StoneId.valueOf(entry.id) }.getOrDefault(StoneId.NUQTA_GOLD))
                                native.translate(cx, cy)
                                native.scale(zoom * 2.2f, zoom * 2.2f)
                                native.rotate(rotationDeg + phase * 18f)
                                CosmeticsRenderer.drawStoneCosmetic(
                                    native, 22f, phase, phase, def, isBlaze = blazeMode, isPhantom = false
                                )
                            }
                            ShopCategory.CRESCENT -> {
                                val def = CosmeticsCatalog.getCrescentDef(runCatching { CrescentId.valueOf(entry.id) }.getOrDefault(CrescentId.LAPIS_CLASSIC))
                                native.translate(cx, cy + 8f)
                                native.scale(zoom * 1.6f, zoom * 1.6f)
                                native.rotate(rotationDeg * 0.35f)
                                CosmeticsRenderer.drawCrescentCosmetic(
                                    native,
                                    CrescentDrawOpts(
                                        halfW = 60f,
                                        depth = 27f,
                                        squash = if (blazeMode) sin(phase * 2f) * 0.1f else 0f,
                                        fillFrac = if (blazeMode) 0.9f else 0.45f,
                                        wavePhase = phase * 2f,
                                        ready = blazeMode,
                                        faydActive = blazeMode,
                                        flash = if (blazeMode) 0.35f else 0f,
                                        hurtFlash = 0f,
                                        time = phase,
                                        def = def
                                    )
                                )
                            }
                            ShopCategory.BACKGROUND -> {
                                val def = CosmeticsCatalog.getBackgroundDef(runCatching { BackgroundId.valueOf(entry.id) }.getOrDefault(BackgroundId.VELLUM_CLASSIC))
                                native.translate(cx, cy)
                                native.scale(zoom, zoom)
                                native.translate(-size.width * 0.5f, -size.height * 0.5f)
                                CosmeticsRenderer.drawThemedBackgroundSurface(
                                    native, size.width, size.height, def, phase, if (blazeMode) 0.9f else 0f, 0f, null
                                )
                            }
                        }
                        native.restore()
                    }

                    // Drag hint badge
                    Text(
                        text = if (isArabic) "اسحب للتدوير" else "Drag to rotate",
                        style = TextStyle(
                            fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                            fontSize = 9.5.sp,
                            color = Color(0xCCFFF5D9)
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xA6060D1B))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }

                // Controls row: zoom, motion toggle, rarity sound, wishlist
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallControlBtn(onClick = { zoom = max(0.7f, zoom - 0.15f) }) {
                            Icon(Icons.Filled.ZoomOut, contentDescription = null, tint = Color(0xFFFFE69A), modifier = Modifier.size(16.dp))
                        }
                        SmallControlBtn(onClick = { zoom = (zoom + 0.15f).coerceAtMost(1.7f) }) {
                            Icon(Icons.Filled.ZoomIn, contentDescription = null, tint = Color(0xFFFFE69A), modifier = Modifier.size(16.dp))
                        }
                        SmallControlBtn(onClick = { blazeMode = !blazeMode }, active = blazeMode) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = if (blazeMode) NunColors.LapisInk else Color(0xFFFFE69A), modifier = Modifier.size(15.dp))
                        }
                        SmallControlBtn(onClick = onPlayRaritySound) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallControlBtn(onClick = onToggleWishlist) {
                            Icon(
                                if (wishlisted) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = null,
                                tint = if (wishlisted) Color(0xFFFB7185) else Color(0xFFEBDAB2),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (entry.basePrice > 0) {
                            SmallControlBtn(onClick = onOpenGift) {
                                Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = Color(0xFF6EE7B7), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Text(
                    text = if (isArabic) entry.descAr else entry.descEn,
                    style = TextStyle(
                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                        fontSize = 12.sp,
                        color = Color(0xDCEAD9B3)
                    )
                )

                if (entry.category == ShopCategory.CRESCENT) {
                    val bowDef = runCatching { CosmeticsCatalog.getCrescentDef(CrescentId.valueOf(entry.id)) }.getOrNull()
                    if (bowDef != null) {
                        val st = bowDef.stats
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x880B182E))
                                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) "⚡ ${st.skillNameAr}" else "⚡ ${st.skillNameEn}",
                                    style = TextStyle(
                                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp,
                                        color = Color(0xFFFFE594)
                                    )
                                )
                                Text(
                                    text = if (isArabic) "قوة ${st.powerRating}/100 · ${st.skillCooldownSec.toInt()}ث"
                                    else "PWR ${st.powerRating}/100 · ${st.skillCooldownSec.toInt()}s",
                                    style = TextStyle(
                                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = accent
                                    )
                                )
                            }
                            Text(
                                text = if (isArabic) st.skillDescAr else st.skillDescEn,
                                style = TextStyle(
                                    fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                    fontSize = 10.5.sp,
                                    color = Color(0xDCE8F4FF)
                                )
                            )
                            val chips = listOf(
                                (if (isArabic) "ضرر" else "DMG") to "${st.damage}",
                                (if (isArabic) "عرض" else "ARC") to "+${((st.catchWidthScale - 1f) * 100).toInt()}%",
                                (if (isArabic) "صدّ" else "PARRY") to "+${((st.parryWindowScale - 1f) * 100).toInt()}%",
                                (if (isArabic) "سرعة" else "SPD") to "+${((st.orbSpeedScale - 1f) * 100).toInt()}%",
                                (if (isArabic) "ذهب" else "GOLD") to "+${st.goldBonusPct}%"
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                chips.forEach { (label, value) ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0x55122642))
                                            .padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = value,
                                            style = TextStyle(
                                                fontFamily = JakartaFontFamily,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 10.sp,
                                                color = Color(0xFFFFF3CC)
                                            )
                                        )
                                        Text(
                                            text = label,
                                            style = TextStyle(
                                                fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                                fontSize = 8.5.sp,
                                                color = Color(0xB8C7D6EE)
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = if (isArabic) "زمن الكسب المجاني التقريبي لهذه الندرة: ${ShopEngine.estimateHoursForRarity(entry.rarity)} ساعة لعب"
                    else "Est. free earn time for tier: ${ShopEngine.estimateHoursForRarity(entry.rarity)} hrs",
                    style = TextStyle(
                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                        fontSize = 10.sp,
                        color = Color(0xA6CBB78C)
                    )
                )

                when {
                    equipped -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x2EFFE188))
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) "مجهّز حالياً" else "Currently Equipped",
                                style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 13.sp, color = Color(0xFFFFE188))
                            )
                        }
                    }
                    owned -> {
                        GoldButton(onClick = onEquip, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (isArabic) "تجهيز الآن" else "Equip Now",
                                style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 13.sp)
                            )
                        }
                    }
                    else -> {
                        GoldButton(
                            onClick = onRequestBuyConfirm,
                            enabled = canAfford,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_buy_btn")
                        ) {
                            val label = if (shop.unlimitedPoints) {
                                if (isArabic) "فتح مجاناً" else "Unlock Free"
                            } else {
                                val disc = if (discountPercent > 0) " (-$discountPercent%)" else ""
                                if (isArabic) "شراء بـ ◆ ${formatNumber(effectivePrice)}$disc"
                                else "Buy ◆ ${formatNumber(effectivePrice)}$disc"
                            }
                            Text(
                                text = if (canAfford) label else {
                                    if (isArabic) "الرصيد غير كافٍ (◆ ${formatNumber(effectivePrice)})"
                                    else "Insufficient Gold (◆ ${formatNumber(effectivePrice)})"
                                },
                                style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 13.sp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PurchaseConfirmDialog(
    entry: CatalogEntryMeta,
    effectivePrice: Int,
    discountPercent: Int,
    currentBalance: Int,
    unlimitedPoints: Boolean,
    isArabic: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val afterBalance = if (unlimitedPoints) currentBalance else (currentBalance - effectivePrice).coerceAtLeast(0)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9050B16))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        FolioCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .clickable {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isArabic) "تأكيد الشراء" else "Confirm Purchase",
                    style = TextStyle(
                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                        color = Color(0xFFFFF5D9)
                    )
                )
                CosmeticThumb(
                    category = entry.category,
                    itemId = entry.id,
                    modifier = Modifier.size(width = 160.dp, height = 92.dp)
                )
                Text(
                    text = if (isArabic) entry.nameAr else entry.nameEn,
                    style = TextStyle(
                        fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = rarityColor(entry.rarity)
                    )
                )
                HorizontalDivider(color = Color(0x44F3C45D))
                ConfirmRow(
                    label = if (isArabic) "السعر" else "Price",
                    value = if (unlimitedPoints) (if (isArabic) "مجاني" else "FREE") else "◆ ${formatNumber(effectivePrice)}" +
                        if (discountPercent > 0) " (-$discountPercent%)" else ""
                )
                if (!unlimitedPoints) {
                    ConfirmRow(
                        label = if (isArabic) "الرصيد الحالي" else "Current Balance",
                        value = "◆ ${formatNumber(currentBalance)}"
                    )
                    ConfirmRow(
                        label = if (isArabic) "الرصيد بعد الشراء" else "Balance After",
                        value = "◆ ${formatNumber(afterBalance)}",
                        accent = Color(0xFF6EE7B7)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, Color(0x66F3C45D), RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button, onClick = onDismiss)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "إلغاء" else "Cancel",
                            style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = Color(0xFFEBDAB2))
                        )
                    }
                    GoldButton(
                        onClick = onConfirm,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shop_confirm_buy_btn"),
                        cornerRadius = 10.dp,
                        contentPadding = PaddingValues(vertical = 10.dp)
                    ) {
                        Text(
                            text = if (isArabic) "تأكيد" else "Confirm",
                            style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChestOddsDialog(
    chest: ChestConfig,
    isArabic: Boolean,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9050B16))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        FolioCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .clickable {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "نسب ${chest.nameAr}" else "${chest.nameEn} Odds",
                        style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 16.sp, color = Color(0xFFFFF5D9))
                    )
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = null,
                        tint = Color(0xFFEBDAB2),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(20.dp)
                            .clickable(onClick = onDismiss)
                    )
                }
                HorizontalDivider(color = Color(0x44F3C45D))
                chest.odds.forEach { row ->
                    val r = row.rarityEnum()
                    ConfirmRow(
                        label = rarityLabel(r, isArabic),
                        value = "${row.percent}%",
                        accent = rarityColor(r)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = Color(0xFFD8B4FE), modifier = Modifier.size(16.dp))
                    Text(
                        text = if (isArabic) "حماية الحظ السيئ: مضمون ملحمي+ عند الفتحة 5، ومضمون أسطوري+ عند الفتحة 10. المكرر يعوّض 50% من قيمته ذهباً."
                        else "Pity guarantee: Epic+ at 5th open, Mythic+ at 10th open. Duplicates automatically refund 50% Gold.",
                        style = TextStyle(fontFamily = CairoFontFamily, fontSize = 10.5.sp, color = Color(0xCCE5D4B3))
                    )
                }
            }
        }
    }
}

@Composable
fun ChestRevealDialog(
    reward: ChestRewardResult,
    isArabic: Boolean,
    onTickSound: () -> Unit,
    onEquip: () -> Unit,
    onDismiss: () -> Unit
) {
    var revealed by remember(reward.entry.key) { mutableStateOf(false) }
    val scaleAnim = remember { Animatable(0.35f) }
    val inf = rememberInfiniteTransition(label = "reveal_rays")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "spin")
    val accent = rarityColor(reward.entry.rarity)

    LaunchedEffect(reward.entry.key) {
        repeat(3) {
            onTickSound()
            delay(180L)
        }
        revealed = true
        scaleAnim.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 280f))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE8040914))
            .clickable { if (revealed) onDismiss() }
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        if (revealed) {
            Canvas(modifier = Modifier.size(280.dp)) {
                val c = Offset(size.width * 0.5f, size.height * 0.5f)
                for (i in 0 until 12) {
                    val angle = (i * 30f + spin) * (PI / 180.0).toFloat()
                    val end = Offset(c.x + cos(angle) * 130f, c.y + sin(angle) * 130f)
                    drawLine(accent.copy(alpha = 0.35f), c, end, strokeWidth = 4f)
                }
            }
        }
        FolioCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 350.dp)
                .graphicsLayer {
                    scaleX = if (revealed) scaleAnim.value else 0.92f
                    scaleY = if (revealed) scaleAnim.value else 0.92f
                }
                .clickable {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!revealed) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = NunColors.GoldLight, modifier = Modifier.size(54.dp))
                    Text(
                        text = if (isArabic) "جاري فتح الصندوق..." else "Opening Chest...",
                        style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 15.sp, color = Color(0xFFFFF5D9))
                    )
                } else {
                    if (reward.triggeredPity) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x40C084FC))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (isArabic) "تفعّلت حماية الحظ السيئ!" else "Pity Guarantee Triggered!",
                                style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 10.sp, color = Color(0xFFF3E8FF))
                            )
                        }
                    }
                    Text(
                        text = rarityLabel(reward.entry.rarity, isArabic),
                        style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 13.sp, color = accent)
                    )
                    CosmeticThumb(
                        category = reward.entry.category,
                        itemId = reward.entry.id,
                        modifier = Modifier.size(width = 180.dp, height = 108.dp)
                    )
                    Text(
                        text = if (isArabic) reward.entry.nameAr else reward.entry.nameEn,
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color(0xFFFFF5D9))
                    )
                    if (reward.isDuplicate) {
                        Text(
                            text = if (isArabic) "عنصر مكرر — تم تعويضك بـ +${formatNumber(reward.refundGold)} ذهب"
                            else "Duplicate — refunded +${formatNumber(reward.refundGold)} Gold",
                            textAlign = TextAlign.Center,
                            style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF6EE7B7))
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!reward.isDuplicate) {
                            GoldButton(onClick = onEquip, modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isArabic) "تجهيز" else "Equip",
                                    style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, Color(0x88F3C45D), RoundedCornerShape(10.dp))
                                .clickable(onClick = onDismiss)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) "رائع" else "Awesome",
                                style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 12.5.sp, color = Color(0xFFFFE69A))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GiftDialog(
    entry: CatalogEntryMeta,
    shop: ShopState,
    config: ShopConfigData,
    isArabic: Boolean,
    lastReceipt: GiftReceipt?,
    onSendGift: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var friendName by remember { mutableStateOf("") }
    val (price, _) = ShopEngine.effectivePriceFor(entry, config)
    val loyalty = ShopEngine.currentLoyaltyLevel(shop.loyaltyXp, config)
    val meetsLoyalty = loyalty.level >= config.giftMinLoyaltyLevel
    val remaining = (config.giftMaxPerDay - shop.giftsSentToday).coerceAtLeast(0)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9050B16))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        FolioCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 370.dp)
                .clickable {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "إهداء لصديق" else "Gift to Friend",
                        style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 16.sp, color = Color(0xFFFFF5D9))
                    )
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = null,
                        tint = Color(0xFFEBDAB2),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(18.dp)
                            .clickable(onClick = onDismiss)
                    )
                }

                if (lastReceipt != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x2810B981))
                            .border(1.dp, Color(0xAA34D399), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (isArabic) "تم تجهيز الهدية إلى ${lastReceipt.recipientName}" else "Gift ready for ${lastReceipt.recipientName}",
                                style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFD1FAE5))
                            )
                            Text(
                                text = lastReceipt.giftCode,
                                style = TextStyle(fontFamily = JakartaFontFamily, fontWeight = FontWeight.Black, fontSize = 18.sp, letterSpacing = 1.5.sp, color = NunColors.GoldLight)
                            )
                        }
                    }
                    GoldButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isArabic) "إغلاق" else "Done", style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black))
                    }
                } else {
                    Text(
                        text = if (isArabic) "العنصر: ${entry.nameAr} (◆ ${formatNumber(price)})"
                        else "Item: ${entry.nameEn} (◆ ${formatNumber(price)})",
                        style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = rarityColor(entry.rarity))
                    )
                    Text(
                        text = if (isArabic) "حماية ضد الاحتيال: يتطلب مستوى ولاء ${config.giftMinLoyaltyLevel}+ • المتبقي اليوم: $remaining/${config.giftMaxPerDay}"
                        else "Fraud guard: Loyalty Lv.${config.giftMinLoyaltyLevel}+ required • Left today: $remaining/${config.giftMaxPerDay}",
                        style = TextStyle(fontFamily = CairoFontFamily, fontSize = 10.sp, color = if (meetsLoyalty) Color(0xCCE5D4B3) else Color(0xFFFDA4AF))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xDE081224))
                            .border(1.dp, Color(0x66F3C45D), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = friendName,
                            onValueChange = { friendName = it },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFFFFF5D9)),
                            cursorBrush = SolidColor(NunColors.GoldLight),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (friendName.isEmpty()) {
                                    Text(
                                        text = if (isArabic) "اسم الصديق..." else "Friend's name...",
                                        style = TextStyle(fontFamily = CairoFontFamily, fontSize = 12.sp, color = Color(0x7ACBB78C))
                                    )
                                }
                                inner()
                            }
                        )
                    }
                    GoldButton(
                        onClick = { onSendGift(friendName) },
                        enabled = meetsLoyalty && remaining > 0 && (shop.unlimitedPoints || shop.points >= price) && friendName.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isArabic) "إرسال الهدية ◆ ${formatNumber(price)}" else "Send Gift ◆ ${formatNumber(price)}",
                            style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallControlBtn(
    active: Boolean = false,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .clip(CircleShape)
            .background(if (active) NunColors.GoldLight else Color(0x18FFFFFF))
            .border(1.dp, Color(0x66F3C45D), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun ConfirmRow(
    label: String,
    value: String,
    accent: Color = Color(0xFFFFF5D9)
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = TextStyle(fontFamily = CairoFontFamily, fontSize = 12.sp, color = Color(0xCCE5D4B3))
        )
        Text(
            text = value,
            style = TextStyle(fontFamily = JakartaFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, fontFeatureSettings = "tnum", color = accent)
        )
    }
}
