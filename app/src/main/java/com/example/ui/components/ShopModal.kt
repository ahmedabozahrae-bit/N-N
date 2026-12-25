package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BundleConfig
import com.example.game.CatalogEntryMeta
import com.example.game.ChestConfig
import com.example.game.ChestRewardResult
import com.example.game.CosmeticRarity
import com.example.game.CosmeticsCatalog
import com.example.game.EventItemConfig
import com.example.game.GiftReceipt
import com.example.game.LoyaltyLevelConfig
import com.example.game.PromoResult
import com.example.game.QuestConfig
import com.example.game.SeasonPassTierConfig
import com.example.game.SelectOrBuyStatus
import com.example.game.ShopCategory
import com.example.game.ShopConfigData
import com.example.game.ShopConfigRepository
import com.example.game.ShopEngine
import com.example.game.ShopOpResult
import com.example.game.ShopState
import com.example.ui.components.shop.ChestOddsDialog
import com.example.ui.components.shop.ChestRevealDialog
import com.example.ui.components.shop.GiftDialog
import com.example.ui.components.shop.InteractivePreviewDialog
import com.example.ui.components.shop.PurchaseConfirmDialog
import com.example.ui.components.shop.ShopBrowseSection
import com.example.ui.components.shop.ShopBundlesSection
import com.example.ui.components.shop.ShopChestsSection
import com.example.ui.components.shop.ShopEventsSection
import com.example.ui.components.shop.ShopHomeSection
import com.example.ui.components.shop.ShopSeasonSection
import com.example.ui.components.shop.ShopTab
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.JakartaFontFamily
import com.example.ui.theme.NunColors
import kotlinx.coroutines.delay

@Composable
fun ShopModal(
    shop: ShopState,
    config: ShopConfigData = remember { ShopConfigRepository.defaultFallbackConfig() },
    configOfflineFallback: Boolean = false,
    toastMessage: Pair<String, Boolean>? = null,
    onClearToast: () -> Unit = {},
    onSelectOrBuy: (ShopCategory, String, Int?, String?) -> SelectOrBuyStatus,
    onToggleWishlist: (String) -> Unit = {},
    onClaimDailyGift: () -> Unit = {},
    onBuyBundle: (BundleConfig) -> ShopOpResult = { ShopOpResult(false, state = shop) },
    onOpenChest: (ChestConfig) -> Pair<ShopOpResult, ChestRewardResult?> = { ShopOpResult(false, state = shop) to null },
    onClaimQuest: (QuestConfig) -> ShopOpResult = { ShopOpResult(false, state = shop) },
    onUnlockPremiumPass: () -> ShopOpResult = { ShopOpResult(false, state = shop) },
    onClaimPassTier: (SeasonPassTierConfig, Boolean) -> ShopOpResult = { _, _ -> ShopOpResult(false, state = shop) },
    onClaimLoyalty: (LoyaltyLevelConfig) -> ShopOpResult = { ShopOpResult(false, state = shop) },
    onBuyEventItem: (EventItemConfig) -> ShopOpResult = { ShopOpResult(false, state = shop) },
    onCreateGift: (String, CatalogEntryMeta) -> Pair<ShopOpResult, GiftReceipt?> = { _, _ -> ShopOpResult(false, state = shop) to null },
    onPlayRaritySound: (CosmeticRarity) -> Unit = {},
    onChestTickSound: () -> Unit = {},
    onRedeemCode: (String) -> PromoResult,
    onUnlockAll: () -> Unit,
    onClose: () -> Unit
) {
    var isArabic by remember { mutableStateOf(true) }
    var activeTab by remember { mutableStateOf(ShopTab.HOME) }
    var codeInput by remember { mutableStateOf("") }
    var feedbackType by remember { mutableStateOf<PromoResult?>(null) }
    var feedbackNonce by remember { mutableIntStateOf(0) }

    var previewEntry by remember { mutableStateOf<CatalogEntryMeta?>(null) }
    var confirmPurchase by remember { mutableStateOf<Pair<CatalogEntryMeta, Int>?>(null) }
    var giftTarget by remember { mutableStateOf<CatalogEntryMeta?>(null) }
    var giftReceipt by remember { mutableStateOf<GiftReceipt?>(null) }
    var oddsChest by remember { mutableStateOf<ChestConfig?>(null) }
    var revealChestReward by remember { mutableStateOf<ChestRewardResult?>(null) }

    val focusManager = LocalFocusManager.current
    val loyaltyLevel = remember(shop.loyaltyXp, config) { ShopEngine.currentLoyaltyLevel(shop.loyaltyXp, config) }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2800L)
            onClearToast()
        }
    }

    val allUnlocked = shop.ownedStones.size == CosmeticsCatalog.STONE_CATALOG.size &&
        shop.ownedCrescents.size == CosmeticsCatalog.CRESCENT_CATALOG.size &&
        shop.ownedBackgrounds.size == CosmeticsCatalog.BACKGROUND_CATALOG.size

    fun handleItemPrimary(entry: CatalogEntryMeta, effectivePrice: Int) {
        val owned = ShopEngine.isOwned(shop, entry.category, entry.id)
        if (owned) {
            onSelectOrBuy(entry.category, entry.id, null, null)
        } else {
            confirmPurchase = entry to effectivePrice
        }
    }

    fun submitCode() {
        if (codeInput.isBlank()) return
        val res = onRedeemCode(codeInput)
        feedbackType = res
        feedbackNonce++
        if (res != PromoResult.INVALID) {
            codeInput = ""
            focusManager.clearFocus()
        }
    }

    val layoutDir = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC060D1B))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            )
            .padding(horizontal = 10.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val maxModalHeight = maxHeight * 0.93f
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                FolioCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 580.dp)
                        .heightIn(max = maxModalHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        // Header Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(Icons.Filled.ShoppingBag, contentDescription = null, tint = NunColors.GoldLight, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(
                                        text = if (isArabic) stringResource(R.string.action_shop_ar) else "Nun Atelier",
                                        style = TextStyle(
                                            fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 17.sp,
                                            color = Color(0xFFFBE9BD)
                                        )
                                    )
                                    Text(
                                        text = if (isArabic) "ولاء Lv.${loyaltyLevel.level} • ${loyaltyLevel.titleAr}"
                                        else "Loyalty Lv.${loyaltyLevel.level}",
                                        style = TextStyle(
                                            fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                            fontSize = 9.5.sp,
                                            color = Color(0xCCF3C45D)
                                        )
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                // Language Toggle AR/EN
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x14FFFFFF))
                                        .border(1.dp, Color(0x55F3C45D), CircleShape)
                                        .clickable(role = Role.Button) { isArabic = !isArabic },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Translate, contentDescription = "Language", tint = Color(0xFFEBDAB2), modifier = Modifier.size(15.dp))
                                }

                                // Gold Wallet Pill
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row(
                                        modifier = Modifier
                                            .testTag("shop_wallet_pill")
                                            .clip(CircleShape)
                                            .background(Color(0xE6091426))
                                            .border(1.dp, Color(0x99F1BD53), CircleShape)
                                            .padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text("◆", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = NunColors.GoldLight)
                                        if (shop.unlimitedPoints) {
                                            Icon(Icons.Filled.AllInclusive, contentDescription = null, tint = Color(0xFFFFE38E), modifier = Modifier.size(14.dp))
                                        } else {
                                            Text(
                                                text = formatNumber(shop.points),
                                                style = TextStyle(
                                                    fontFamily = JakartaFontFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 11.5.sp,
                                                    fontFeatureSettings = "tnum",
                                                    color = Color(0xFFFFE596)
                                                )
                                            )
                                        }
                                    }
                                }

                                // Event Tokens Pill
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xE6091426))
                                            .border(1.dp, Color(0x8838BDF8), CircleShape)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "☾ ${formatNumber(shop.eventTokens)}",
                                            style = TextStyle(
                                                fontFamily = JakartaFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 11.sp,
                                                fontFeatureSettings = "tnum",
                                                color = Color(0xFFBAE6FD)
                                            )
                                        )
                                    }
                                }

                                // Close Button (48.dp touch target via minimumInteractiveComponentSize)
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                        .testTag("shop_close_button")
                                        .clickable(role = Role.Button, onClick = onClose),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .border(1.dp, Color(0x59D49B35), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close_dialog), tint = Color(0xD1EBDAB2), modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }

                        if (configOfflineFallback) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x33F59E0B))
                                    .border(0.8.dp, Color(0xAAFBBF24), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.WifiOff, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (isArabic) "تم تحميل إعدادات المتجر الاحتياطية محلياً" else "Loaded offline fallback shop config",
                                    style = TextStyle(fontFamily = CairoFontFamily, fontSize = 10.sp, color = Color(0xFFFEF3C7))
                                )
                            }
                        }

                        if (toastMessage != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (toastMessage.second) Color(0x36F43F5E) else Color(0x3610B981))
                                    .border(1.dp, if (toastMessage.second) Color(0xCCFB7185) else Color(0xCC34D399), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = toastMessage.first,
                                    style = TextStyle(
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (toastMessage.second) Color(0xFFFFE4E6) else Color(0xFFD1FAE5)
                                    )
                                )
                            }
                        }

                        if (shop.unlimitedPoints && !allUnlocked) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .defaultMinSize(minHeight = 32.dp)
                                    .testTag("shop_unlock_all_button")
                                    .clip(CircleShape)
                                    .background(Color(0x29F3C45D))
                                    .border(1.dp, Color(0xA6F5CA6A), CircleShape)
                                    .clickable(role = Role.Button, onClick = onUnlockAll)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.LockOpen, contentDescription = null, tint = Color(0xFFFFE69A), modifier = Modifier.size(12.dp))
                                Text(
                                    text = stringResource(R.string.shop_unlock_all),
                                    style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 10.5.sp, color = Color(0xFFFFE69A))
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = Color(0x47D49B35), thickness = 1.dp)
                        Spacer(modifier = Modifier.height(8.dp))

                        // Scrollable Multi-Section Tab Bar
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(ShopTab.entries) { tabItem ->
                                val active = activeTab == tabItem
                                val tabShape = RoundedCornerShape(11.dp)
                                val label = if (tabItem == ShopTab.WISHLIST && shop.wishlistIds.isNotEmpty()) {
                                    "${if (isArabic) tabItem.labelAr else tabItem.labelEn} (${shop.wishlistIds.size})"
                                } else {
                                    if (isArabic) tabItem.labelAr else tabItem.labelEn
                                }
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 36.dp)
                                        .testTag(tabItem.tag)
                                        .clip(tabShape)
                                        .then(
                                            if (active) {
                                                Modifier.background(Brush.verticalGradient(listOf(Color(0xFFF3C45D), Color(0xFFD49627))))
                                            } else {
                                                Modifier
                                                    .background(Color(0x0EFFFFFF))
                                                    .border(1.dp, Color(0x47D49B35), tabShape)
                                            }
                                        )
                                        .clickable(role = Role.Tab) { activeTab = tabItem }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = TextStyle(
                                            fontFamily = if (isArabic) CairoFontFamily else JakartaFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.5.sp,
                                            color = if (active) NunColors.LapisInk else Color(0xD1EAD9B3)
                                        )
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Animated Tab Content
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = true),
                            label = "shop_tab_content"
                        ) { tab ->
                            when (tab) {
                                ShopTab.HOME -> ShopHomeSection(
                                    shop = shop,
                                    config = config,
                                    isArabic = isArabic,
                                    onNavigateTab = { activeTab = it },
                                    onClaimDailyGift = onClaimDailyGift,
                                    onPreviewItem = { previewEntry = it },
                                    onPrimaryItemClick = ::handleItemPrimary,
                                    onToggleWishlist = onToggleWishlist
                                )
                                ShopTab.BROWSE -> ShopBrowseSection(
                                    shop = shop,
                                    config = config,
                                    isArabic = isArabic,
                                    wishlistOnly = false,
                                    onPreviewItem = { previewEntry = it },
                                    onPrimaryItemClick = ::handleItemPrimary,
                                    onToggleWishlist = onToggleWishlist
                                )
                                ShopTab.BUNDLES -> ShopBundlesSection(
                                    shop = shop,
                                    config = config,
                                    isArabic = isArabic,
                                    onBuyBundle = { onBuyBundle(it) }
                                )
                                ShopTab.CHESTS -> ShopChestsSection(
                                    shop = shop,
                                    config = config,
                                    isArabic = isArabic,
                                    onOpenChest = { chest ->
                                        val (res, reward) = onOpenChest(chest)
                                        if (res.success && reward != null) {
                                            revealChestReward = reward
                                        }
                                    },
                                    onShowOdds = { oddsChest = it }
                                )
                                ShopTab.SEASON -> ShopSeasonSection(
                                    shop = shop,
                                    config = config,
                                    isArabic = isArabic,
                                    onUnlockPremiumPass = { onUnlockPremiumPass() },
                                    onClaimPassTier = { tier, isPrem -> onClaimPassTier(tier, isPrem) },
                                    onClaimQuest = { onClaimQuest(it) },
                                    onClaimLoyalty = { onClaimLoyalty(it) }
                                )
                                ShopTab.EVENTS -> ShopEventsSection(
                                    shop = shop,
                                    config = config,
                                    isArabic = isArabic,
                                    onBuyEventItem = { onBuyEventItem(it) }
                                )
                                ShopTab.WISHLIST -> ShopBrowseSection(
                                    shop = shop,
                                    config = config,
                                    isArabic = isArabic,
                                    wishlistOnly = true,
                                    onPreviewItem = { previewEntry = it },
                                    onPrimaryItemClick = ::handleItemPrimary,
                                    onToggleWishlist = onToggleWishlist
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = Color(0x47D49B35), thickness = 1.dp)
                        Spacer(modifier = Modifier.height(8.dp))

                        // Promo Code Redemption Bar (preserved!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val fieldShape = RoundedCornerShape(11.dp)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 42.dp)
                                    .clip(fieldShape)
                                    .background(Color(0xE0081224))
                                    .border(1.dp, Color(0x6BD49B35), fieldShape)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(Icons.Filled.VpnKey, contentDescription = null, tint = Color(0xC7F1BD53), modifier = Modifier.size(14.dp))
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    BasicTextField(
                                        value = codeInput,
                                        onValueChange = { codeInput = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontFamily = JakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            letterSpacing = 0.8.sp,
                                            color = Color(0xFFFFF5D6)
                                        ),
                                        cursorBrush = SolidColor(NunColors.GoldLight),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { submitCode() }),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("shop_promo_input"),
                                        decorationBox = { inner ->
                                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                                if (codeInput.isEmpty()) {
                                                    Text(
                                                        text = stringResource(R.string.shop_code_placeholder),
                                                        textAlign = TextAlign.End,
                                                        modifier = Modifier.fillMaxWidth(),
                                                        style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = Color(0x7ACBB78C))
                                                    )
                                                }
                                                inner()
                                            }
                                        }
                                    )
                                }
                            }
                            GoldButton(
                                onClick = ::submitCode,
                                modifier = Modifier.testTag("shop_promo_submit"),
                                cornerRadius = 11.dp,
                                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = if (isArabic) stringResource(R.string.shop_redeem_btn) else "Redeem",
                                    style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                )
                            }
                        }

                        if (feedbackType != null) {
                            val (fbText, fbColor) = when (feedbackType!!) {
                                PromoResult.ACTIVATED -> stringResource(R.string.shop_code_activated) to Color(0xFFFFE28A)
                                PromoResult.ALREADY -> stringResource(R.string.shop_code_already) to Color(0xFF7DD3FC)
                                PromoResult.INVALID -> stringResource(R.string.shop_code_invalid) to Color(0xFFFDA4AF)
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (feedbackType == PromoResult.ACTIVATED) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = fbColor, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                }
                                Text(
                                    text = fbText,
                                    style = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = fbColor)
                                )
                            }
                        }
                    }
                }

                // Interactive Preview Sheet
                previewEntry?.let { entry ->
                    val (effPrice, disc) = ShopEngine.effectivePriceFor(entry, config)
                    InteractivePreviewDialog(
                        entry = entry,
                        effectivePrice = effPrice,
                        discountPercent = disc,
                        owned = ShopEngine.isOwned(shop, entry.category, entry.id),
                        equipped = ShopEngine.isEquipped(shop, entry.category, entry.id),
                        wishlisted = shop.wishlistIds.contains(entry.key),
                        shop = shop,
                        config = config,
                        isArabic = isArabic,
                        onPlayRaritySound = { onPlayRaritySound(entry.rarity) },
                        onToggleWishlist = { onToggleWishlist(entry.key) },
                        onRequestBuyConfirm = { confirmPurchase = entry to effPrice },
                        onOpenGift = {
                            giftReceipt = null
                            giftTarget = entry
                        },
                        onEquip = {
                            onSelectOrBuy(entry.category, entry.id, null, null)
                            previewEntry = null
                        },
                        onDismiss = { previewEntry = null }
                    )
                }

                // Purchase Confirmation Dialog
                confirmPurchase?.let { (entry, effPrice) ->
                    val (_, disc) = ShopEngine.effectivePriceFor(entry, config)
                    PurchaseConfirmDialog(
                        entry = entry,
                        effectivePrice = effPrice,
                        discountPercent = disc,
                        currentBalance = shop.points,
                        unlimitedPoints = shop.unlimitedPoints,
                        isArabic = isArabic,
                        onConfirm = {
                            val txId = "buy_${entry.key}_${System.currentTimeMillis()}"
                            onSelectOrBuy(entry.category, entry.id, effPrice, txId)
                            confirmPurchase = null
                            previewEntry = null
                        },
                        onDismiss = { confirmPurchase = null }
                    )
                }

                // Gift Dialog
                giftTarget?.let { entry ->
                    GiftDialog(
                        entry = entry,
                        shop = shop,
                        config = config,
                        isArabic = isArabic,
                        lastReceipt = giftReceipt,
                        onSendGift = { name ->
                            val (res, receipt) = onCreateGift(name, entry)
                            if (res.success && receipt != null) {
                                giftReceipt = receipt
                            }
                        },
                        onDismiss = {
                            giftTarget = null
                            giftReceipt = null
                        }
                    )
                }

                // Disclosed Odds Dialog
                oddsChest?.let { chest ->
                    ChestOddsDialog(chest = chest, isArabic = isArabic, onDismiss = { oddsChest = null })
                }

                // Animated Chest Opening Reveal Celebration
                revealChestReward?.let { reward ->
                    ChestRevealDialog(
                        reward = reward,
                        isArabic = isArabic,
                        onTickSound = onChestTickSound,
                        onEquip = {
                            onSelectOrBuy(reward.entry.category, reward.entry.id, null, null)
                            revealChestReward = null
                        },
                        onDismiss = { revealChestReward = null }
                    )
                }
            }
        }
    }
}
