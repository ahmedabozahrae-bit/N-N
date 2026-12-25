package com.example.game

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ShopItemRef(
    val category: String,
    val id: String
) {
    fun shopCategory(): ShopCategory? = runCatching { ShopCategory.valueOf(category) }.getOrNull()
    fun key(): String = "$category:$id"
}

@Serializable
data class HeroSlideConfig(
    val id: String,
    val badgeAr: String,
    val badgeEn: String,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val targetTab: String,
    val targetId: String,
    val accentHex: String
)

@Serializable
data class BundleConfig(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descriptionAr: String,
    val descriptionEn: String,
    val discountPercent: Int,
    val items: List<ShopItemRef>
)

@Serializable
data class ChestOddsRow(
    val rarity: String,
    val percent: Int
) {
    fun rarityEnum(): CosmeticRarity = runCatching { CosmeticRarity.valueOf(rarity) }.getOrDefault(CosmeticRarity.CLASSIC)
}

@Serializable
data class ChestConfig(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descriptionAr: String,
    val descriptionEn: String,
    val priceGold: Int,
    val rarity: String,
    val countsTowardPity: Boolean = true,
    val odds: List<ChestOddsRow>
) {
    fun rarityEnum(): CosmeticRarity = runCatching { CosmeticRarity.valueOf(rarity) }.getOrDefault(CosmeticRarity.CLASSIC)
}

@Serializable
data class QuestConfig(
    val id: String,
    val scope: String,
    val metric: String,
    val titleAr: String,
    val titleEn: String,
    val target: Int,
    val rewardGold: Int,
    val rewardSeasonXp: Int,
    val rewardLoyaltyXp: Int,
    val rewardEventTokens: Int
)

@Serializable
data class SeasonPassTierConfig(
    val tier: Int,
    val xpRequired: Int,
    val freeLabelAr: String,
    val freeLabelEn: String,
    val freeGold: Int = 0,
    val freeEventTokens: Int = 0,
    val premiumLabelAr: String,
    val premiumLabelEn: String,
    val premiumGold: Int = 0,
    val premiumEventTokens: Int = 0,
    val premiumItemCategory: String? = null,
    val premiumItemId: String? = null
)

@Serializable
data class LoyaltyLevelConfig(
    val level: Int,
    val xpRequired: Int,
    val titleAr: String,
    val titleEn: String,
    val rewardGold: Int
)

@Serializable
data class EventItemConfig(
    val category: String,
    val id: String,
    val tokenPrice: Int
) {
    fun shopCategory(): ShopCategory? = runCatching { ShopCategory.valueOf(category) }.getOrNull()
    fun key(): String = "$category:$id"
}

@Serializable
data class SeasonalEventConfig(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val accentHex: String,
    val items: List<EventItemConfig>
)

@Serializable
data class ShopConfigData(
    val version: Int = 1,
    val seasonTitleAr: String = "موسم المخطوطة الذهبية",
    val seasonTitleEn: String = "Golden Folio Season",
    val premiumPassPriceGold: Int = 1200,
    val duplicateRefundRatio: Float = 0.5f,
    val giftMinLoyaltyLevel: Int = 2,
    val giftMaxPerDay: Int = 3,
    val dailyOfferCount: Int = 4,
    val weeklyOfferCount: Int = 3,
    val newItemIds: List<String> = emptyList(),
    val heroSlides: List<HeroSlideConfig> = emptyList(),
    val bundles: List<BundleConfig> = emptyList(),
    val chests: List<ChestConfig> = emptyList(),
    val quests: List<QuestConfig> = emptyList(),
    val seasonPassTiers: List<SeasonPassTierConfig> = emptyList(),
    val loyaltyLevels: List<LoyaltyLevelConfig> = emptyList(),
    val events: List<SeasonalEventConfig> = emptyList()
)

class ShopConfigRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun loadConfig(): Pair<ShopConfigData, Boolean> {
        return try {
            val raw = context.assets.open("shop_config.json").bufferedReader().use { it.readText() }
            val parsed = json.decodeFromString<ShopConfigData>(raw)
            parsed to false
        } catch (_: Exception) {
            defaultFallbackConfig() to true
        }
    }

    companion object {
        fun defaultFallbackConfig(): ShopConfigData = ShopConfigData(
            version = 1,
            heroSlides = listOf(
                HeroSlideConfig(
                    id = "fallback_hero",
                    badgeAr = "المتجر",
                    badgeEn = "Atelier",
                    titleAr = "خزانة نون الذهبية",
                    titleEn = "Nun Golden Atelier",
                    subtitleAr = "تشكيلة تجميلية خيالية بدون أي أفضلية غير عادلة",
                    subtitleEn = "Cosmetic-only illuminated treasures with fair pricing",
                    targetTab = "BROWSE",
                    targetId = "all",
                    accentHex = "#F3C45D"
                )
            ),
            chests = listOf(
                ChestConfig(
                    id = "chest_scroll",
                    nameAr = "صندوق المخطوطة",
                    nameEn = "Scroll Chest",
                    descriptionAr = "كنز يومي متوازن بنسب معلنة",
                    descriptionEn = "Balanced everyday chest with disclosed odds",
                    priceGold = 200,
                    rarity = "CLASSIC",
                    odds = listOf(
                        ChestOddsRow("CLASSIC", 55),
                        ChestOddsRow("RARE", 30),
                        ChestOddsRow("EPIC", 12),
                        ChestOddsRow("MYTHIC", 2),
                        ChestOddsRow("LEGENDARY", 1)
                    )
                )
            ),
            loyaltyLevels = listOf(
                LoyaltyLevelConfig(1, 0, "ناسخ ناشئ", "Novice Scribe", 0),
                LoyaltyLevelConfig(2, 120, "حافظ الحبر", "Ink Keeper", 150)
            )
        )
    }
}
