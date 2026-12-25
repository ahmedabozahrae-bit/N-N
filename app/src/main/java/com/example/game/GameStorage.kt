package com.example.game

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.max
import kotlin.random.Random

enum class BuyStatus {
    EQUIPPED,
    PURCHASED,
    INSUFFICIENT
}

enum class PromoResult {
    ACTIVATED,
    ALREADY,
    INVALID
}

class GameStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(GameConstants.PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadHighScores(): List<HighScoreEntry> {
        val raw = prefs.getString(GameConstants.KEY_SCORES, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<HighScoreEntry>>(raw)
                .filter { it.score > 0 }
                .sortedWith(compareByDescending<HighScoreEntry> { it.score }.thenByDescending { it.wave })
                .take(GameConstants.HIGH_SCORE_LIMIT)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getBestScore(): Int = loadHighScores().firstOrNull()?.score ?: 0

    fun loadSavedName(): String {
        val raw = prefs.getString(GameConstants.KEY_NAME, "SCRIBE") ?: "SCRIBE"
        return sanitizeName(raw).ifEmpty { "SCRIBE" }
    }

    fun savePreferredName(raw: String): String {
        val cleaned = sanitizeName(raw).ifEmpty { "SCRIBE" }
        prefs.edit().putString(GameConstants.KEY_NAME, cleaned).apply()
        return cleaned
    }

    fun sanitizeName(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF\\s._-]"), "")
            .trim()
            .take(12)
    }

    fun recordRunScore(
        score: Int,
        wave: Int,
        stagesCleared: Int,
        pointsEarned: Int,
        maxCombo: Int,
        perfects: Int
    ): Pair<List<HighScoreEntry>, RunSummary> {
        val existing = loadHighScores()
        val prevBest = existing.firstOrNull()?.score ?: 0
        val finalScore = max(0, score)
        val rankTitle = GameConstants.getRankTitle(finalScore)

        val qualifies = finalScore > 0 &&
            (existing.size < GameConstants.HIGH_SCORE_LIMIT || finalScore > existing.last().score)

        if (!qualifies) {
            return existing to RunSummary(
                score = finalScore,
                wave = wave,
                stagesCleared = stagesCleared,
                pointsEarned = pointsEarned,
                maxCombo = maxCombo,
                perfects = perfects,
                rankTitle = rankTitle,
                isNewBest = false,
                entryId = null
            )
        }

        val entry = HighScoreEntry(
            id = "${System.currentTimeMillis().toString(36)}-${Random.nextInt(1000, 9999)}",
            name = loadSavedName(),
            score = finalScore,
            wave = wave,
            maxCombo = maxCombo,
            perfects = perfects,
            rankTitle = rankTitle,
            createdAt = System.currentTimeMillis()
        )

        val merged = (existing + entry)
            .sortedWith(compareByDescending<HighScoreEntry> { it.score }.thenByDescending { it.wave })
            .take(GameConstants.HIGH_SCORE_LIMIT)

        prefs.edit().putString(GameConstants.KEY_SCORES, json.encodeToString(merged)).apply()

        return merged to RunSummary(
            score = finalScore,
            wave = wave,
            stagesCleared = stagesCleared,
            pointsEarned = pointsEarned,
            maxCombo = maxCombo,
            perfects = perfects,
            rankTitle = rankTitle,
            isNewBest = finalScore > prevBest,
            entryId = entry.id
        )
    }

    fun updateScoreEntryName(entryId: String, rawName: String): List<HighScoreEntry> {
        val cleaned = savePreferredName(rawName)
        val updated = loadHighScores().map { entry ->
            if (entry.id == entryId) entry.copy(name = cleaned) else entry
        }
        prefs.edit().putString(GameConstants.KEY_SCORES, json.encodeToString(updated)).apply()
        return updated
    }

    fun clearHighScores(): List<HighScoreEntry> {
        prefs.edit().putString(GameConstants.KEY_SCORES, "[]").apply()
        return emptyList()
    }

    fun loadMuted(): Boolean = prefs.getBoolean(GameConstants.KEY_MUTED, false)

    fun saveMuted(muted: Boolean) {
        prefs.edit().putBoolean(GameConstants.KEY_MUTED, muted).apply()
    }

    fun createDefaultShopState(): ShopState = ShopState()

    fun loadShopState(): ShopState {
        val raw = prefs.getString(GameConstants.KEY_SHOP, null) ?: return createDefaultShopState()
        return try {
            val loaded = json.decodeFromString<ShopState>(raw)
            val stones = (listOf(CosmeticsCatalog.DEFAULT_EQUIPPED.stone) + loaded.ownedStones).distinct()
            val crescents = (listOf(CosmeticsCatalog.DEFAULT_EQUIPPED.crescent) + loaded.ownedCrescents).distinct()
            val backgrounds = (listOf(CosmeticsCatalog.DEFAULT_EQUIPPED.background) + loaded.ownedBackgrounds).distinct()
            val eqStone = if (stones.contains(loaded.equipped.stone)) loaded.equipped.stone else CosmeticsCatalog.DEFAULT_EQUIPPED.stone
            val eqCrescent = if (crescents.contains(loaded.equipped.crescent)) loaded.equipped.crescent else CosmeticsCatalog.DEFAULT_EQUIPPED.crescent
            val eqBg = if (backgrounds.contains(loaded.equipped.background)) loaded.equipped.background else CosmeticsCatalog.DEFAULT_EQUIPPED.background
            ShopState(
                points = max(0, loaded.points),
                unlimitedPoints = loaded.unlimitedPoints,
                ownedStones = stones,
                ownedCrescents = crescents,
                ownedBackgrounds = backgrounds,
                equipped = EquippedCosmetics(eqStone, eqCrescent, eqBg),
                eventTokens = max(0, loaded.eventTokens),
                wishlistIds = loaded.wishlistIds.distinct(),
                ownedBundles = loaded.ownedBundles.distinct(),
                lastDailyGiftDayKey = loaded.lastDailyGiftDayKey,
                dailyStreak = max(0, loaded.dailyStreak),
                loyaltyXp = max(0, loaded.loyaltyXp),
                claimedLoyaltyLevels = loaded.claimedLoyaltyLevels.distinct(),
                seasonXp = max(0, loaded.seasonXp),
                seasonPassPremium = loaded.seasonPassPremium,
                claimedFreePassTiers = loaded.claimedFreePassTiers.distinct(),
                claimedPremiumPassTiers = loaded.claimedPremiumPassTiers.distinct(),
                dailyQuestDayKey = loaded.dailyQuestDayKey,
                weeklyQuestWeekKey = loaded.weeklyQuestWeekKey,
                dailyQuestProgress = loaded.dailyQuestProgress,
                weeklyQuestProgress = loaded.weeklyQuestProgress,
                claimedDailyQuests = loaded.claimedDailyQuests.distinct(),
                claimedWeeklyQuests = loaded.claimedWeeklyQuests.distinct(),
                chestPityCounter = max(0, loaded.chestPityCounter),
                chestsOpened = max(0, loaded.chestsOpened),
                giftDayKey = loaded.giftDayKey,
                giftsSentToday = max(0, loaded.giftsSentToday),
                purchaseHistoryKeys = loaded.purchaseHistoryKeys.takeLast(80),
                stats = loaded.stats
            )
        } catch (_: Exception) {
            createDefaultShopState()
        }
    }

    fun saveShopState(state: ShopState): ShopState {
        prefs.edit().putString(GameConstants.KEY_SHOP, json.encodeToString(state)).apply()
        return state
    }

    fun addWalletPoints(amount: Int): ShopState {
        val state = loadShopState()
        val gain = max(0, amount)
        if (gain == 0 || state.unlimitedPoints) return state
        return saveShopState(state.copy(points = state.points + gain))
    }

    private fun refreshQuestPeriods(state: ShopState, nowMs: Long = System.currentTimeMillis()): ShopState {
        val today = ShopEngine.currentDayKey(nowMs)
        val week = ShopEngine.currentWeekKey(nowMs)
        var next = state
        if (next.dailyQuestDayKey != today) {
            next = next.copy(
                dailyQuestDayKey = today,
                dailyQuestProgress = emptyMap(),
                claimedDailyQuests = emptyList()
            )
        }
        if (next.weeklyQuestWeekKey != week) {
            next = next.copy(
                weeklyQuestWeekKey = week,
                weeklyQuestProgress = emptyMap(),
                claimedWeeklyQuests = emptyList()
            )
        }
        if (next.giftDayKey != today) {
            next = next.copy(
                giftDayKey = today,
                giftsSentToday = 0
            )
        }
        return next
    }

    private fun grantCosmetic(state: ShopState, category: ShopCategory, idName: String, autoEquip: Boolean): ShopState {
        return when (category) {
            ShopCategory.STONE -> {
                val id = runCatching { StoneId.valueOf(idName) }.getOrNull() ?: return state
                val owned = if (state.ownedStones.contains(id)) state.ownedStones else state.ownedStones + id
                state.copy(
                    ownedStones = owned,
                    equipped = if (autoEquip) state.equipped.copy(stone = id) else state.equipped
                )
            }
            ShopCategory.CRESCENT -> {
                val id = runCatching { CrescentId.valueOf(idName) }.getOrNull() ?: return state
                val owned = if (state.ownedCrescents.contains(id)) state.ownedCrescents else state.ownedCrescents + id
                state.copy(
                    ownedCrescents = owned,
                    equipped = if (autoEquip) state.equipped.copy(crescent = id) else state.equipped
                )
            }
            ShopCategory.BACKGROUND -> {
                val id = runCatching { BackgroundId.valueOf(idName) }.getOrNull() ?: return state
                val isDark = CosmeticsCatalog.getBackgroundDef(id).isDark
                val owned = if (state.ownedBackgrounds.contains(id)) state.ownedBackgrounds else state.ownedBackgrounds + id
                state.copy(
                    ownedBackgrounds = owned,
                    equipped = if (autoEquip) state.equipped.copy(background = id) else state.equipped,
                    stats = if (autoEquip) state.stats.copy(prefersDarkBackground = isDark) else state.stats
                )
            }
        }
    }

    fun selectOrBuyCosmetic(
        category: ShopCategory,
        idName: String,
        priceOverride: Int? = null,
        txId: String? = null
    ): Pair<ShopState, BuyStatus> {
        val state = loadShopState()
        if (txId != null && state.purchaseHistoryKeys.contains(txId)) {
            return state to BuyStatus.EQUIPPED
        }

        when (category) {
            ShopCategory.STONE -> {
                val id = StoneId.valueOf(idName)
                val def = CosmeticsCatalog.getStoneDef(id)
                if (state.ownedStones.contains(def.id)) {
                    return saveShopState(state.copy(equipped = state.equipped.copy(stone = def.id))) to BuyStatus.EQUIPPED
                }
                val price = priceOverride?.coerceAtLeast(0) ?: def.price
                if (!state.unlimitedPoints && state.points < price) {
                    return state to BuyStatus.INSUFFICIENT
                }
                val next = state.copy(
                    points = if (state.unlimitedPoints) state.points else state.points - price,
                    ownedStones = state.ownedStones + def.id,
                    equipped = state.equipped.copy(stone = def.id),
                    loyaltyXp = state.loyaltyXp + 15,
                    purchaseHistoryKeys = if (txId != null) (state.purchaseHistoryKeys + txId).takeLast(80) else state.purchaseHistoryKeys
                )
                return saveShopState(next) to BuyStatus.PURCHASED
            }

            ShopCategory.CRESCENT -> {
                val id = CrescentId.valueOf(idName)
                val def = CosmeticsCatalog.getCrescentDef(id)
                if (state.ownedCrescents.contains(def.id)) {
                    return saveShopState(state.copy(equipped = state.equipped.copy(crescent = def.id))) to BuyStatus.EQUIPPED
                }
                val price = priceOverride?.coerceAtLeast(0) ?: def.price
                if (!state.unlimitedPoints && state.points < price) {
                    return state to BuyStatus.INSUFFICIENT
                }
                val next = state.copy(
                    points = if (state.unlimitedPoints) state.points else state.points - price,
                    ownedCrescents = state.ownedCrescents + def.id,
                    equipped = state.equipped.copy(crescent = def.id),
                    loyaltyXp = state.loyaltyXp + 15,
                    purchaseHistoryKeys = if (txId != null) (state.purchaseHistoryKeys + txId).takeLast(80) else state.purchaseHistoryKeys
                )
                return saveShopState(next) to BuyStatus.PURCHASED
            }

            ShopCategory.BACKGROUND -> {
                val id = BackgroundId.valueOf(idName)
                val def = CosmeticsCatalog.getBackgroundDef(id)
                if (state.ownedBackgrounds.contains(def.id)) {
                    return saveShopState(
                        state.copy(
                            equipped = state.equipped.copy(background = def.id),
                            stats = state.stats.copy(prefersDarkBackground = def.isDark)
                        )
                    ) to BuyStatus.EQUIPPED
                }
                val price = priceOverride?.coerceAtLeast(0) ?: def.price
                if (!state.unlimitedPoints && state.points < price) {
                    return state to BuyStatus.INSUFFICIENT
                }
                val next = state.copy(
                    points = if (state.unlimitedPoints) state.points else state.points - price,
                    ownedBackgrounds = state.ownedBackgrounds + def.id,
                    equipped = state.equipped.copy(background = def.id),
                    loyaltyXp = state.loyaltyXp + 15,
                    stats = state.stats.copy(prefersDarkBackground = def.isDark),
                    purchaseHistoryKeys = if (txId != null) (state.purchaseHistoryKeys + txId).takeLast(80) else state.purchaseHistoryKeys
                )
                return saveShopState(next) to BuyStatus.PURCHASED
            }
        }
    }

    fun toggleWishlist(itemKey: String): ShopState {
        val state = loadShopState()
        val updated = if (state.wishlistIds.contains(itemKey)) {
            state.wishlistIds - itemKey
        } else {
            (state.wishlistIds + itemKey).distinct()
        }
        return saveShopState(state.copy(wishlistIds = updated))
    }

    fun claimDailyGift(nowMs: Long = System.currentTimeMillis()): Pair<ShopState, DailyGiftResult?> {
        val state = refreshQuestPeriods(loadShopState(), nowMs)
        val today = ShopEngine.currentDayKey(nowMs)
        if (state.lastDailyGiftDayKey == today) {
            return state to null
        }
        val yesterday = ShopEngine.currentDayKey(nowMs - 86_400_000L)
        val nextStreak = if (state.lastDailyGiftDayKey == yesterday) {
            (state.dailyStreak % 7) + 1
        } else {
            1
        }
        val reward = ShopEngine.computeDailyGift(nextStreak)
        val next = state.copy(
            points = if (state.unlimitedPoints) state.points else state.points + reward.gold,
            seasonXp = state.seasonXp + reward.seasonXp,
            loyaltyXp = state.loyaltyXp + reward.loyaltyXp,
            eventTokens = state.eventTokens + reward.eventTokens,
            lastDailyGiftDayKey = today,
            dailyStreak = nextStreak
        )
        return saveShopState(next) to reward
    }

    fun buyBundle(bundle: BundleConfig, config: ShopConfigData): ShopOpResult {
        val state = loadShopState()
        val quote = ShopEngine.quoteBundle(bundle, state, config)
        if (quote.isFullyOwned) {
            return ShopOpResult(
                success = false,
                error = ShopErrorCode.ALREADY_OWNED,
                state = state,
                messageAr = "أنت تملك جميع عناصر هذه الباقة بالفعل",
                messageEn = "You already own every item in this bundle"
            )
        }
        if (!state.unlimitedPoints && state.points < quote.finalPrice) {
            return ShopOpResult(
                success = false,
                error = ShopErrorCode.INSUFFICIENT_FUNDS,
                state = state,
                messageAr = "رصيد الذهب غير كافٍ لشراء الباقة",
                messageEn = "Insufficient Gold for this bundle"
            )
        }
        var next = state.copy(
            points = if (state.unlimitedPoints) state.points else state.points - quote.finalPrice,
            ownedBundles = (state.ownedBundles + bundle.id).distinct(),
            loyaltyXp = state.loyaltyXp + 40
        )
        for (itemRef in bundle.items) {
            val cat = itemRef.shopCategory() ?: continue
            next = grantCosmetic(next, cat, itemRef.id, autoEquip = false)
        }
        return ShopOpResult(
            success = true,
            state = saveShopState(next),
            messageAr = "تم فتح ${bundle.nameAr} بنجاح!",
            messageEn = "Unlocked ${bundle.nameEn}!"
        )
    }

    fun openChest(chest: ChestConfig, config: ShopConfigData): Pair<ShopOpResult, ChestRewardResult?> {
        val state = loadShopState()
        if (!state.unlimitedPoints && state.points < chest.priceGold) {
            return ShopOpResult(
                success = false,
                error = ShopErrorCode.INSUFFICIENT_FUNDS,
                state = state,
                messageAr = "رصيد الذهب غير كافٍ لفتح الصندوق",
                messageEn = "Not enough Gold to open this chest"
            ) to null
        }
        val (reward, nextPity) = ShopEngine.rollChestReward(chest, state, config)
        var next = state.copy(
            points = if (state.unlimitedPoints) state.points else (state.points - chest.priceGold + reward.refundGold).coerceAtLeast(0),
            chestPityCounter = nextPity,
            chestsOpened = state.chestsOpened + 1,
            loyaltyXp = state.loyaltyXp + 20,
            seasonXp = state.seasonXp + 25
        )
        if (!reward.isDuplicate) {
            next = grantCosmetic(next, reward.entry.category, reward.entry.id, autoEquip = false)
        }
        val saved = saveShopState(next)
        return ShopOpResult(
            success = true,
            state = saved,
            purchasedEntry = reward.entry,
            messageAr = if (reward.isDuplicate) {
                "عنصر مكرر — تم تعويضك بـ ${reward.refundGold} ذهب"
            } else {
                "مبروك! حصلت على ${reward.entry.nameAr}"
            },
            messageEn = if (reward.isDuplicate) {
                "Duplicate — refunded ${reward.refundGold} Gold"
            } else {
                "Unlocked ${reward.entry.nameEn}!"
            }
        ) to reward
    }

    fun claimQuest(quest: QuestConfig, nowMs: Long = System.currentTimeMillis()): ShopOpResult {
        val state = refreshQuestPeriods(loadShopState(), nowMs)
        val isDaily = quest.scope == "DAILY"
        val progressMap = if (isDaily) state.dailyQuestProgress else state.weeklyQuestProgress
        val claimedList = if (isDaily) state.claimedDailyQuests else state.claimedWeeklyQuests
        if (claimedList.contains(quest.id)) {
            return ShopOpResult(false, ShopErrorCode.ALREADY_OWNED, state, "تم استلام المكافأة بالفعل", "Already claimed")
        }
        val progress = progressMap[quest.id] ?: 0
        if (progress < quest.target) {
            return ShopOpResult(false, ShopErrorCode.LOCKED_REQUIREMENT, state, "لم تكتمل المهمة بعد", "Quest not complete yet")
        }
        val next = state.copy(
            points = if (state.unlimitedPoints) state.points else state.points + quest.rewardGold,
            seasonXp = state.seasonXp + quest.rewardSeasonXp,
            loyaltyXp = state.loyaltyXp + quest.rewardLoyaltyXp,
            eventTokens = state.eventTokens + quest.rewardEventTokens,
            claimedDailyQuests = if (isDaily) (state.claimedDailyQuests + quest.id).distinct() else state.claimedDailyQuests,
            claimedWeeklyQuests = if (!isDaily) (state.claimedWeeklyQuests + quest.id).distinct() else state.claimedWeeklyQuests
        )
        return ShopOpResult(
            true,
            state = saveShopState(next),
            messageAr = "تم استلام مكافأة المهمة (+${quest.rewardGold} ذهب)",
            messageEn = "Quest reward claimed (+${quest.rewardGold} Gold)"
        )
    }

    fun unlockPremiumPass(config: ShopConfigData): ShopOpResult {
        val state = loadShopState()
        if (state.seasonPassPremium) {
            return ShopOpResult(false, ShopErrorCode.ALREADY_OWNED, state, "المسار المميز مفعل بالفعل", "Premium track already unlocked")
        }
        if (!state.unlimitedPoints && state.points < config.premiumPassPriceGold) {
            return ShopOpResult(false, ShopErrorCode.INSUFFICIENT_FUNDS, state, "رصيد الذهب غير كافٍ لتفعيل المسار المميز", "Insufficient Gold for Premium track")
        }
        val next = state.copy(
            points = if (state.unlimitedPoints) state.points else state.points - config.premiumPassPriceGold,
            seasonPassPremium = true,
            loyaltyXp = state.loyaltyXp + 60
        )
        return ShopOpResult(
            true,
            state = saveShopState(next),
            messageAr = "تم تفعيل مسار التذكرة المميزة!",
            messageEn = "Premium cosmetic track unlocked!"
        )
    }

    fun claimPassTier(tier: SeasonPassTierConfig, isPremium: Boolean): ShopOpResult {
        val state = loadShopState()
        if (state.seasonXp < tier.xpRequired) {
            return ShopOpResult(false, ShopErrorCode.LOCKED_REQUIREMENT, state, "اجمع خبرة موسم أكثر لفتح المستوى", "Earn more Season XP to unlock")
        }
        if (isPremium && !state.seasonPassPremium) {
            return ShopOpResult(false, ShopErrorCode.LOCKED_REQUIREMENT, state, "يتطلب تفعيل المسار المميز", "Requires Premium track")
        }
        val claimed = if (isPremium) state.claimedPremiumPassTiers else state.claimedFreePassTiers
        if (claimed.contains(tier.tier)) {
            return ShopOpResult(false, ShopErrorCode.ALREADY_OWNED, state, "تم الاستلام بالفعل", "Already claimed")
        }
        val goldGain = if (isPremium) tier.premiumGold else tier.freeGold
        val tokenGain = if (isPremium) tier.premiumEventTokens else tier.freeEventTokens
        var next = state.copy(
            points = if (state.unlimitedPoints) state.points else state.points + goldGain,
            eventTokens = state.eventTokens + tokenGain,
            claimedFreePassTiers = if (!isPremium) (state.claimedFreePassTiers + tier.tier).distinct() else state.claimedFreePassTiers,
            claimedPremiumPassTiers = if (isPremium) (state.claimedPremiumPassTiers + tier.tier).distinct() else state.claimedPremiumPassTiers
        )
        if (isPremium && tier.premiumItemCategory != null && tier.premiumItemId != null) {
            val cat = runCatching { ShopCategory.valueOf(tier.premiumItemCategory) }.getOrNull()
            if (cat != null) {
                next = grantCosmetic(next, cat, tier.premiumItemId, autoEquip = false)
            }
        }
        return ShopOpResult(
            true,
            state = saveShopState(next),
            messageAr = "تم استلام مكافأة المستوى ${tier.tier}!",
            messageEn = "Claimed Tier ${tier.tier} reward!"
        )
    }

    fun claimLoyaltyReward(level: LoyaltyLevelConfig, config: ShopConfigData): ShopOpResult {
        val state = loadShopState()
        val current = ShopEngine.currentLoyaltyLevel(state.loyaltyXp, config)
        if (current.level < level.level) {
            return ShopOpResult(false, ShopErrorCode.LOCKED_REQUIREMENT, state, "تحتاج خبرة ولاء أعلى", "Earn more Loyalty XP")
        }
        if (state.claimedLoyaltyLevels.contains(level.level) || level.rewardGold <= 0) {
            return ShopOpResult(false, ShopErrorCode.ALREADY_OWNED, state, "تم استلام هذه المكافأة بالفعل", "Already claimed")
        }
        val next = state.copy(
            points = if (state.unlimitedPoints) state.points else state.points + level.rewardGold,
            claimedLoyaltyLevels = (state.claimedLoyaltyLevels + level.level).distinct()
        )
        return ShopOpResult(
            true,
            state = saveShopState(next),
            messageAr = "مكافأة ولاء المستوى ${level.level}: +${level.rewardGold} ذهب",
            messageEn = "Loyalty Lv.${level.level} reward: +${level.rewardGold} Gold"
        )
    }

    fun buyEventItem(item: EventItemConfig, config: ShopConfigData): ShopOpResult {
        val state = loadShopState()
        val cat = item.shopCategory() ?: return ShopOpResult(false, ShopErrorCode.INVALID_ITEM, state, "عنصر غير صالح", "Invalid item")
        if (ShopEngine.isOwned(state, cat, item.id)) {
            return ShopOpResult(false, ShopErrorCode.ALREADY_OWNED, state, "تملك هذا العنصر بالفعل", "Already owned")
        }
        if (!state.unlimitedPoints && state.eventTokens < item.tokenPrice) {
            return ShopOpResult(false, ShopErrorCode.INSUFFICIENT_FUNDS, state, "أختام الموسم غير كافية", "Insufficient Event Tokens")
        }
        var next = state.copy(
            eventTokens = if (state.unlimitedPoints) state.eventTokens else state.eventTokens - item.tokenPrice,
            loyaltyXp = state.loyaltyXp + 20
        )
        next = grantCosmetic(next, cat, item.id, autoEquip = false)
        val entry = ShopEngine.findEntry(cat, item.id, config)
        return ShopOpResult(
            true,
            state = saveShopState(next),
            purchasedEntry = entry,
            messageAr = "تم فتح عنصر المناسبة!",
            messageEn = "Event item unlocked!"
        )
    }

    fun createGift(
        recipientName: String,
        entry: CatalogEntryMeta,
        config: ShopConfigData,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<ShopOpResult, GiftReceipt?> {
        val state = refreshQuestPeriods(loadShopState(), nowMs)
        val cleaned = sanitizeName(recipientName).ifEmpty { "" }
        if (cleaned.length < 2) {
            return ShopOpResult(false, ShopErrorCode.INVALID_ITEM, state, "أدخل اسم صديق صحيح (حرفين على الأقل)", "Enter a valid friend name (2+ chars)") to null
        }
        if (entry.basePrice <= 0) {
            return ShopOpResult(false, ShopErrorCode.LOCKED_REQUIREMENT, state, "لا يمكن إهداء العناصر المجانية الأساسية", "Starter free items cannot be gifted") to null
        }
        val loyalty = ShopEngine.currentLoyaltyLevel(state.loyaltyXp, config)
        if (loyalty.level < config.giftMinLoyaltyLevel) {
            return ShopOpResult(
                false,
                ShopErrorCode.LOCKED_REQUIREMENT,
                state,
                "الإهداء يُفتح عند مستوى الولاء ${config.giftMinLoyaltyLevel} لحماية الحساب",
                "Gifting unlocks at Loyalty Lv.${config.giftMinLoyaltyLevel} for fraud safety"
            ) to null
        }
        if (state.giftsSentToday >= config.giftMaxPerDay) {
            return ShopOpResult(
                false,
                ShopErrorCode.GIFT_LIMIT_REACHED,
                state,
                "وصلت للحد اليومي للإهداء (${config.giftMaxPerDay}/${config.giftMaxPerDay})",
                "Daily gift limit reached (${config.giftMaxPerDay}/${config.giftMaxPerDay})"
            ) to null
        }
        val (price, _) = ShopEngine.effectivePriceFor(entry, config, nowMs)
        if (!state.unlimitedPoints && state.points < price) {
            return ShopOpResult(false, ShopErrorCode.INSUFFICIENT_FUNDS, state, "رصيد الذهب غير كافٍ للإهداء", "Insufficient Gold to gift") to null
        }
        val next = state.copy(
            points = if (state.unlimitedPoints) state.points else state.points - price,
            giftsSentToday = state.giftsSentToday + 1,
            giftDayKey = ShopEngine.currentDayKey(nowMs),
            loyaltyXp = state.loyaltyXp + 25
        )
        val code = ShopEngine.generateGiftCode(entry, cleaned, nowMs)
        val receipt = GiftReceipt(
            recipientName = cleaned,
            entry = entry,
            pricePaid = price,
            giftCode = code,
            remainingToday = max(0, config.giftMaxPerDay - next.giftsSentToday)
        )
        return ShopOpResult(
            true,
            state = saveShopState(next),
            purchasedEntry = entry,
            messageAr = "تم تجهيز هدية ${entry.nameAr} إلى $cleaned",
            messageEn = "Gift ready for $cleaned"
        ) to receipt
    }

    fun recordRunProgression(
        score: Int,
        stagesCleared: Int,
        perfects: Int,
        config: ShopConfigData,
        nowMs: Long = System.currentTimeMillis()
    ): ShopState {
        val state = refreshQuestPeriods(loadShopState(), nowMs)
        val safeStages = max(0, stagesCleared)
        val safePerfects = max(0, perfects)
        val safeScore = max(0, score)
        val seasonGain = 25 + safeStages * 18 + safePerfects * 4
        val loyaltyGain = 15 + safeStages * 12 + safePerfects * 2
        val tokenGain = safeStages * 8 + (if (safeScore >= 3000) 6 else 0)

        val dMap = state.dailyQuestProgress.toMutableMap()
        val wMap = state.weeklyQuestProgress.toMutableMap()
        for (q in config.quests) {
            val map = if (q.scope == "DAILY") dMap else wMap
            val prev = map[q.id] ?: 0
            val nextVal = when (q.metric) {
                "RUNS" -> prev + 1
                "WAVES" -> prev + safeStages
                "PERFECTS" -> prev + safePerfects
                "BEST_SCORE" -> max(prev, safeScore)
                else -> prev
            }
            map[q.id] = nextVal
        }
        val next = state.copy(
            seasonXp = state.seasonXp + seasonGain,
            loyaltyXp = state.loyaltyXp + loyaltyGain,
            eventTokens = state.eventTokens + tokenGain,
            dailyQuestProgress = dMap,
            weeklyQuestProgress = wMap,
            stats = state.stats.copy(
                runsPlayed = state.stats.runsPlayed + 1,
                wavesClearedTotal = state.stats.wavesClearedTotal + safeStages,
                perfectsTotal = state.stats.perfectsTotal + safePerfects,
                bestRunScore = max(state.stats.bestRunScore, safeScore)
            )
        )
        return saveShopState(next)
    }

    fun redeemPromoCode(rawCode: String): Pair<ShopState, PromoResult> {
        val cleaned = rawCode.trim()
        val state = loadShopState()
        if (cleaned == GameConstants.SECRET_UNLIMITED_CODE) {
            if (state.unlimitedPoints) return state to PromoResult.ALREADY
            return saveShopState(state.copy(unlimitedPoints = true)) to PromoResult.ACTIVATED
        }
        return state to PromoResult.INVALID
    }

    fun unlockAllCosmetics(): ShopState {
        val state = loadShopState()
        if (!state.unlimitedPoints) return state
        return saveShopState(
            state.copy(
                ownedStones = CosmeticsCatalog.STONE_CATALOG.map { it.id },
                ownedCrescents = CosmeticsCatalog.CRESCENT_CATALOG.map { it.id },
                ownedBackgrounds = CosmeticsCatalog.BACKGROUND_CATALOG.map { it.id }
            )
        )
    }
}
