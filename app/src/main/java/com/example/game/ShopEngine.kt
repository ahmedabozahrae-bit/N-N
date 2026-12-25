package com.example.game

import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

enum class ShopErrorCode {
    NONE,
    INSUFFICIENT_FUNDS,
    ALREADY_OWNED,
    LOCKED_REQUIREMENT,
    DUPLICATE_TX,
    BUSY,
    GIFT_LIMIT_REACHED,
    INVALID_ITEM,
    NETWORK_OFFLINE,
    PAYMENT_FAILED
}

data class CatalogEntryMeta(
    val category: ShopCategory,
    val id: String,
    val key: String,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val basePrice: Int,
    val rarity: CosmeticRarity,
    val isNew: Boolean
)

data class RotatingOffer(
    val entry: CatalogEntryMeta,
    val discountPercent: Int,
    val discountedPrice: Int,
    val isWeekly: Boolean
)

data class BundleQuote(
    val bundle: BundleConfig,
    val totalBaseValue: Int,
    val ownedValue: Int,
    val finalPrice: Int,
    val savingsGold: Int,
    val savingsPercent: Int,
    val ownedCount: Int,
    val totalCount: Int,
    val isFullyOwned: Boolean
)

data class ChestRewardResult(
    val chestNameAr: String,
    val chestNameEn: String,
    val entry: CatalogEntryMeta,
    val isDuplicate: Boolean,
    val refundGold: Int,
    val triggeredPity: Boolean,
    val newPityCounter: Int
)

data class DailyGiftResult(
    val gold: Int,
    val seasonXp: Int,
    val loyaltyXp: Int,
    val eventTokens: Int,
    val streak: Int
)

data class GiftReceipt(
    val recipientName: String,
    val entry: CatalogEntryMeta,
    val pricePaid: Int,
    val giftCode: String,
    val remainingToday: Int
)

data class ShopOpResult(
    val success: Boolean,
    val error: ShopErrorCode = ShopErrorCode.NONE,
    val state: ShopState,
    val messageAr: String = "",
    val messageEn: String = "",
    val purchasedEntry: CatalogEntryMeta? = null,
    val equipped: Boolean = false
)

object ShopEngine {
    const val PITY_EPIC_THRESHOLD = 5
    const val PITY_MYTHIC_THRESHOLD = 10

    fun currentDayKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentWeekKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.SATURDAY
            timeInMillis = nowMs
        }
        return String.format(
            Locale.US,
            "%04d-W%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.WEEK_OF_YEAR)
        )
    }

    fun millisUntilNextDailyReset(nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return max(0L, cal.timeInMillis - nowMs)
    }

    fun millisUntilNextWeeklyReset(nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.SATURDAY
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val currentDow = cal.get(Calendar.DAY_OF_WEEK)
        var daysAhead = (Calendar.SATURDAY - currentDow + 7) % 7
        if (daysAhead == 0) daysAhead = 7
        cal.add(Calendar.DAY_OF_YEAR, daysAhead)
        return max(0L, cal.timeInMillis - nowMs)
    }

    fun buildAllEntries(config: ShopConfigData): List<CatalogEntryMeta> {
        val newSet = config.newItemIds.toSet()
        val stones = CosmeticsCatalog.STONE_CATALOG.map { def ->
            val key = "STONE:${def.id.name}"
            CatalogEntryMeta(
                category = ShopCategory.STONE,
                id = def.id.name,
                key = key,
                nameAr = def.nameAr,
                nameEn = def.nameEn,
                descAr = stoneDescriptionAr(def.rarity),
                descEn = stoneDescriptionEn(def.rarity),
                basePrice = def.price,
                rarity = def.rarity,
                isNew = newSet.contains(key)
            )
        }
        val crescents = CosmeticsCatalog.CRESCENT_CATALOG.map { def ->
            val key = "CRESCENT:${def.id.name}"
            val st = def.stats
            CatalogEntryMeta(
                category = ShopCategory.CRESCENT,
                id = def.id.name,
                key = key,
                nameAr = def.nameAr,
                nameEn = def.nameEn,
                descAr = "⚡ ${st.skillNameAr}: ${st.skillDescAr}",
                descEn = "⚡ ${st.skillNameEn}: ${st.skillDescEn}",
                basePrice = def.price,
                rarity = def.rarity,
                isNew = newSet.contains(key) ||
                    def.id in setOf(
                        CrescentId.SCIMITAR_SILVER,
                        CrescentId.DESERT_SANDSTORM,
                        CrescentId.BLOOD_MOON,
                        CrescentId.ABYSSAL_LEVIATHAN,
                        CrescentId.CELESTIAL_HALO,
                        CrescentId.CHRONO_ASTROLABE
                    )
            )
        }
        val backgrounds = CosmeticsCatalog.BACKGROUND_CATALOG.map { def ->
            val key = "BACKGROUND:${def.id.name}"
            CatalogEntryMeta(
                category = ShopCategory.BACKGROUND,
                id = def.id.name,
                key = key,
                nameAr = def.nameAr,
                nameEn = def.nameEn,
                descAr = bgDescriptionAr(def.rarity, def.isDark),
                descEn = bgDescriptionEn(def.rarity, def.isDark),
                basePrice = def.price,
                rarity = def.rarity,
                isNew = newSet.contains(key)
            )
        }
        return stones + crescents + backgrounds
    }

    fun findEntry(category: ShopCategory, id: String, config: ShopConfigData): CatalogEntryMeta? =
        buildAllEntries(config).firstOrNull { it.category == category && it.id == id }

    fun isOwned(state: ShopState, category: ShopCategory, id: String): Boolean = when (category) {
        ShopCategory.STONE -> state.ownedStones.any { it.name == id }
        ShopCategory.CRESCENT -> state.ownedCrescents.any { it.name == id }
        ShopCategory.BACKGROUND -> state.ownedBackgrounds.any { it.name == id }
    }

    fun isEquipped(state: ShopState, category: ShopCategory, id: String): Boolean = when (category) {
        ShopCategory.STONE -> state.equipped.stone.name == id
        ShopCategory.CRESCENT -> state.equipped.crescent.name == id
        ShopCategory.BACKGROUND -> state.equipped.background.name == id
    }

    fun computeDailyOffers(config: ShopConfigData, nowMs: Long = System.currentTimeMillis()): List<RotatingOffer> {
        val paid = buildAllEntries(config).filter { it.basePrice > 0 && it.rarity != CosmeticRarity.LEGENDARY }
        if (paid.isEmpty()) return emptyList()
        val seed = currentDayKey(nowMs).hashCode().toLong()
        val rng = Random(seed)
        val pool = paid.shuffled(rng)
        val discounts = listOf(15, 20, 15, 25)
        return pool.take(config.dailyOfferCount.coerceIn(1, pool.size)).mapIndexed { idx, entry ->
            val pct = discounts[idx % discounts.size]
            val finalPrice = max(50, ((entry.basePrice * (100 - pct)) / 100.0).roundToInt())
            RotatingOffer(entry, pct, finalPrice, isWeekly = false)
        }
    }

    fun computeWeeklyOffers(config: ShopConfigData, nowMs: Long = System.currentTimeMillis()): List<RotatingOffer> {
        val highTier = buildAllEntries(config).filter {
            it.basePrice > 0 && (it.rarity == CosmeticRarity.EPIC || it.rarity == CosmeticRarity.MYTHIC || it.rarity == CosmeticRarity.LEGENDARY)
        }
        if (highTier.isEmpty()) return emptyList()
        val seed = currentWeekKey(nowMs).hashCode().toLong() xor 0x51A7L
        val rng = Random(seed)
        return highTier.shuffled(rng).take(config.weeklyOfferCount.coerceIn(1, highTier.size)).map { entry ->
            val pct = if (entry.rarity == CosmeticRarity.LEGENDARY) 15 else 20
            val finalPrice = max(100, ((entry.basePrice * (100 - pct)) / 100.0).roundToInt())
            RotatingOffer(entry, pct, finalPrice, isWeekly = true)
        }
    }

    fun bestActiveOfferForKey(
        key: String,
        config: ShopConfigData,
        nowMs: Long = System.currentTimeMillis()
    ): RotatingOffer? {
        val all = computeDailyOffers(config, nowMs) + computeWeeklyOffers(config, nowMs)
        return all.filter { it.entry.key == key }.minByOrNull { it.discountedPrice }
    }

    fun effectivePriceFor(
        entry: CatalogEntryMeta,
        config: ShopConfigData,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<Int, Int> {
        val offer = bestActiveOfferForKey(entry.key, config, nowMs)
        return if (offer != null && offer.discountedPrice < entry.basePrice) {
            offer.discountedPrice to offer.discountPercent
        } else {
            entry.basePrice to 0
        }
    }

    fun recommendedItems(
        state: ShopState,
        config: ShopConfigData,
        nowMs: Long = System.currentTimeMillis()
    ): List<CatalogEntryMeta> {
        val unowned = buildAllEntries(config).filter { it.basePrice > 0 && !isOwned(state, it.category, it.id) }
        if (unowned.isEmpty()) return emptyList()
        val preferredDark = state.stats.prefersDarkBackground
        val budgetCap = max(450, state.points + 250)
        val dailyKeys = computeDailyOffers(config, nowMs).map { it.entry.key }.toSet()
        return unowned.sortedByDescending { entry ->
            var score = 0
            if (entry.basePrice <= budgetCap) score += 30
            if (dailyKeys.contains(entry.key)) score += 20
            if (entry.category == ShopCategory.BACKGROUND) {
                val bgDef = CosmeticsCatalog.getBackgroundDef(runCatching { BackgroundId.valueOf(entry.id) }.getOrDefault(BackgroundId.VELLUM_CLASSIC))
                if (bgDef.isDark == preferredDark) score += 25
            }
            if (state.stats.wavesClearedTotal >= 10 && entry.rarity >= CosmeticRarity.EPIC) score += 18
            if (state.wishlistIds.contains(entry.key)) score += 15
            score - (entry.basePrice / 400)
        }.take(6)
    }

    fun quoteBundle(bundle: BundleConfig, state: ShopState, config: ShopConfigData): BundleQuote {
        val catalog = buildAllEntries(config).associateBy { it.key }
        var totalBase = 0
        var ownedValue = 0
        var ownedCount = 0
        val resolved = bundle.items.mapNotNull { catalog[it.key()] }
        for (item in resolved) {
            totalBase += item.basePrice
            if (isOwned(state, item.category, item.id)) {
                ownedValue += item.basePrice
                ownedCount++
            }
        }
        val remainingBase = max(0, totalBase - ownedValue)
        val discount = bundle.discountPercent.coerceIn(0, 50)
        val finalPrice = if (remainingBase == 0) 0 else max(1, ((remainingBase * (100 - discount)) / 100.0).roundToInt())
        val savingsGold = max(0, remainingBase - finalPrice)
        return BundleQuote(
            bundle = bundle,
            totalBaseValue = totalBase,
            ownedValue = ownedValue,
            finalPrice = finalPrice,
            savingsGold = savingsGold,
            savingsPercent = if (remainingBase > 0) discount else 0,
            ownedCount = ownedCount,
            totalCount = resolved.size,
            isFullyOwned = resolved.isNotEmpty() && ownedCount == resolved.size
        )
    }

    fun rollChestReward(
        chest: ChestConfig,
        state: ShopState,
        config: ShopConfigData,
        random: Random = Random.Default
    ): Pair<ChestRewardResult, Int> {
        val allPaid = buildAllEntries(config).filter { it.basePrice > 0 }
        val currentPity = state.chestPityCounter + 1
        var triggeredPity = false

        val rolledRarity: CosmeticRarity = when {
            chest.countsTowardPity && currentPity >= PITY_MYTHIC_THRESHOLD -> {
                triggeredPity = true
                if (random.nextInt(100) < 35) CosmeticRarity.LEGENDARY else CosmeticRarity.MYTHIC
            }
            chest.countsTowardPity && currentPity >= PITY_EPIC_THRESHOLD -> {
                triggeredPity = true
                listOf(CosmeticRarity.EPIC, CosmeticRarity.MYTHIC, CosmeticRarity.LEGENDARY).let { pool ->
                    val r = random.nextInt(100)
                    when {
                        r < 72 -> pool[0]
                        r < 93 -> pool[1]
                        else -> pool[2]
                    }
                }
            }
            else -> {
                val totalWeight = chest.odds.sumOf { max(0, it.percent) }.coerceAtLeast(1)
                var pick = random.nextInt(totalWeight)
                var chosen = chest.odds.firstOrNull()?.rarityEnum() ?: CosmeticRarity.CLASSIC
                for (row in chest.odds) {
                    val w = max(0, row.percent)
                    if (w == 0) continue
                    if (pick < w) {
                        chosen = row.rarityEnum()
                        break
                    }
                    pick -= w
                }
                chosen
            }
        }

        val matching = allPaid.filter { it.rarity == rolledRarity }.ifEmpty { allPaid }
        val chosenEntry = matching[random.nextInt(matching.size)]
        val isDuplicate = isOwned(state, chosenEntry.category, chosenEntry.id)
        val refundGold = if (isDuplicate) {
            max(40, (chosenEntry.basePrice * config.duplicateRefundRatio).roundToInt())
        } else {
            0
        }
        val nextPity = if (chosenEntry.rarity == CosmeticRarity.MYTHIC || chosenEntry.rarity == CosmeticRarity.LEGENDARY) {
            0
        } else {
            currentPity
        }

        return ChestRewardResult(
            chestNameAr = chest.nameAr,
            chestNameEn = chest.nameEn,
            entry = chosenEntry,
            isDuplicate = isDuplicate,
            refundGold = refundGold,
            triggeredPity = triggeredPity,
            newPityCounter = nextPity
        ) to nextPity
    }

    fun currentLoyaltyLevel(xp: Int, config: ShopConfigData): LoyaltyLevelConfig {
        val levels = config.loyaltyLevels.sortedBy { it.level }
        return levels.lastOrNull { xp >= it.xpRequired } ?: levels.firstOrNull()
            ?: LoyaltyLevelConfig(1, 0, "ناسخ ناشئ", "Novice Scribe", 0)
    }

    fun nextLoyaltyLevel(xp: Int, config: ShopConfigData): LoyaltyLevelConfig? {
        return config.loyaltyLevels.sortedBy { it.level }.firstOrNull { it.xpRequired > xp }
    }

    fun computeDailyGift(streak: Int): DailyGiftResult {
        val clamped = streak.coerceIn(1, 7)
        return DailyGiftResult(
            gold = 60 + clamped * 20,
            seasonXp = 40 + clamped * 10,
            loyaltyXp = 25 + clamped * 5,
            eventTokens = 10 + clamped * 5,
            streak = clamped
        )
    }

    fun generateGiftCode(entry: CatalogEntryMeta, recipient: String, nowMs: Long = System.currentTimeMillis()): String {
        val tag = recipient.filter { it.isLetterOrDigit() }.uppercase(Locale.US).take(3).ifEmpty { "FRD" }
        val hash = ((entry.key + recipient + nowMs).hashCode() and 0xFFFF).toString(16).uppercase(Locale.US).padStart(4, '0')
        return "NUN-$tag-$hash"
    }

    fun formatCountdown(millis: Long): String {
        val totalSec = max(0L, millis / 1000L)
        val days = totalSec / 86400L
        val hours = (totalSec % 86400L) / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (days > 0) {
            String.format(Locale.US, "%dd %02d:%02d:%02d", days, hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
        }
    }

    fun estimateHoursForRarity(rarity: CosmeticRarity): String = when (rarity) {
        CosmeticRarity.CLASSIC -> "0.2 – 0.4"
        CosmeticRarity.RARE -> "0.5 – 1.0"
        CosmeticRarity.EPIC -> "1.2 – 2.2"
        CosmeticRarity.MYTHIC -> "2.5 – 4.5"
        CosmeticRarity.LEGENDARY -> "5.0 – 8.5"
    }

    private fun stoneDescriptionAr(r: CosmeticRarity) = when (r) {
        CosmeticRarity.CLASSIC -> "حجر متوازن بمسار ناعم يناسب جميع الصفحات"
        CosmeticRarity.RARE -> "توهج لطيف وذيل ضوئي يبرز مع كل ارتداد"
        CosmeticRarity.EPIC -> "حجر مزخرف بشرارات ملونة وأثر بصري فخم"
        CosmeticRarity.MYTHIC -> "طاقة متوهجة متعددة الطبقات تلفت الأنظار"
        CosmeticRarity.LEGENDARY -> "تحفة خرافيّة بهالة كاملة وانفجار جزيئات ملكي"
    }

    private fun stoneDescriptionEn(r: CosmeticRarity) = when (r) {
        CosmeticRarity.CLASSIC -> "Balanced ink orb with a crisp classic trail"
        CosmeticRarity.RARE -> "Soft radiant glow that shines on every bounce"
        CosmeticRarity.EPIC -> "Ornate relic with colorful sparks and rich trail"
        CosmeticRarity.MYTHIC -> "Multi-layered luminous energy across the folio"
        CosmeticRarity.LEGENDARY -> "Masterwork relic with full aura & royal bursts"
    }

    private fun crescentDescriptionAr(r: CosmeticRarity) = when (r) {
        CosmeticRarity.CLASSIC -> "قوس تقليدي مصقول لرميات دقيقة ومتزنة"
        CosmeticRarity.RARE -> "حواف لامعة وملمس معدني مميز أثناء اللعب"
        CosmeticRarity.EPIC -> "تصميم ملكي بنقوش مضيئة وتأثير قطع متجدد"
        CosmeticRarity.MYTHIC -> "قوس طاقي نابض بحركة سائل داخلية مذهلة"
        CosmeticRarity.LEGENDARY -> "أرقى أقواس نون بإطار مهيب وألوان حصرية"
    }

    private fun crescentDescriptionEn(r: CosmeticRarity) = when (r) {
        CosmeticRarity.CLASSIC -> "Polished traditional arc crafted for clean strikes"
        CosmeticRarity.RARE -> "Gleaming rim finish with crisp metallic sheen"
        CosmeticRarity.EPIC -> "Regal silhouette with glowing slash ribbons"
        CosmeticRarity.MYTHIC -> "Pulsing arc filled with vivid shimmering ink"
        CosmeticRarity.LEGENDARY -> "Supreme vessel with majestic aura & crest"
    }

    private fun bgDescriptionAr(r: CosmeticRarity, isDark: Boolean): String {
        val tone = if (isDark) "ليلية" else "دافئة"
        return when (r) {
            CosmeticRarity.CLASSIC -> "صفحة مخطوطة $tone بإطار ذهبي كلاسيكي"
            CosmeticRarity.RARE -> "خلفية $tone بزخارف هندسية وتباين مريح للعين"
            CosmeticRarity.EPIC -> "عالم $tone غني بالتفاصيل والإضاءة المحيطية"
            CosmeticRarity.MYTHIC -> "ساحة أسطورية $tone تمنح كل جولة هيبة خاصة"
            CosmeticRarity.LEGENDARY -> "تحفة معمارية $tone بأندر ألوان المخطوطات"
        }
    }

    private fun bgDescriptionEn(r: CosmeticRarity, isDark: Boolean): String {
        val tone = if (isDark) "Nocturnal" else "Warm"
        return when (r) {
            CosmeticRarity.CLASSIC -> "$tone vellum sheet with gilded double ruling"
            CosmeticRarity.RARE -> "$tone arena with ornate motifs & clean contrast"
            CosmeticRarity.EPIC -> "$tone world with rich ambient light & texture"
            CosmeticRarity.MYTHIC -> "$tone mythic sanctuary with dramatic depth"
            CosmeticRarity.LEGENDARY -> "$tone architectural masterpiece for collectors"
        }
    }
}
