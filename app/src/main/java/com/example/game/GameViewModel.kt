package com.example.game

import android.app.Application
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SelectOrBuyStatus {
    EQUIPPED,
    PURCHASED,
    INSUFFICIENT
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = GameStorage(application.applicationContext)
    private val audio = SoundEngine(storage)
    private val configRepo = ShopConfigRepository(application.applicationContext)

    private val loadedConfigPair = configRepo.loadConfig()
    private val _shopConfig = MutableStateFlow(loadedConfigPair.first)
    val shopConfig: StateFlow<ShopConfigData> = _shopConfig.asStateFlow()

    private val _shopConfigFallback = MutableStateFlow(loadedConfigPair.second)
    val shopConfigFallback: StateFlow<Boolean> = _shopConfigFallback.asStateFlow()

    private val _splashVisible = MutableStateFlow(true)
    val splashVisible: StateFlow<Boolean> = _splashVisible.asStateFlow()

    private val _shop = MutableStateFlow(storage.loadShopState())
    val shop: StateFlow<ShopState> = _shop.asStateFlow()

    private val _scores = MutableStateFlow(storage.loadHighScores())
    val scores: StateFlow<List<HighScoreEntry>> = _scores.asStateFlow()

    private val _hud = MutableStateFlow(
        HudSnapshot(
            bestScore = storage.getBestScore(),
            muted = storage.loadMuted(),
            walletPoints = _shop.value.points,
            unlimitedPoints = _shop.value.unlimitedPoints,
            bgIsDark = CosmeticsCatalog.getBackgroundDef(_shop.value.equipped.background).isDark
        )
    )
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _shopOpen = MutableStateFlow(false)
    val shopOpen: StateFlow<Boolean> = _shopOpen.asStateFlow()

    private val _scoresOpen = MutableStateFlow(false)
    val scoresOpen: StateFlow<Boolean> = _scoresOpen.asStateFlow()

    private val _purchaseBusy = MutableStateFlow(false)
    val purchaseBusy: StateFlow<Boolean> = _purchaseBusy.asStateFlow()

    private val _shopToast = MutableStateFlow<Pair<String, Boolean>?>(null)
    val shopToast: StateFlow<Pair<String, Boolean>?> = _shopToast.asStateFlow()

    val engine: NunGameEngine = NunGameEngine(
        context = application.applicationContext,
        storage = storage,
        audio = audio,
        callbacks = object : EngineCallbacks {
            override fun onHudUpdate(snapshot: HudSnapshot) {
                _hud.value = snapshot
            }

            override fun onScoresChanged(scores: List<HighScoreEntry>) {
                _scores.value = scores
            }

            override fun onShopChanged(shop: ShopState) {
                _shop.value = shop
            }

            override fun onRunFinished(score: Int, stagesCleared: Int, perfects: Int) {
                val updated = storage.recordRunProgression(
                    score = score,
                    stagesCleared = stagesCleared,
                    perfects = perfects,
                    config = _shopConfig.value
                )
                _shop.value = updated
            }
        }
    )

    private fun syncModalFlag() {
        engine.setModalOpen(_splashVisible.value || _scoresOpen.value || _shopOpen.value)
    }

    private fun syncShopToEngine(next: ShopState) {
        _shop.value = next
        engine.syncShopState(next)
    }

    fun clearShopToast() {
        _shopToast.value = null
    }

    fun reloadShopConfig() {
        val (cfg, usedFallback) = configRepo.loadConfig()
        _shopConfig.value = cfg
        _shopConfigFallback.value = usedFallback
    }

    fun finishSplash() {
        _splashVisible.value = false
        syncModalFlag()
    }

    fun play() {
        _scoresOpen.value = false
        _shopOpen.value = false
        syncModalFlag()
        engine.startGame()
    }

    fun pause() {
        engine.pauseGame()
    }

    fun resume() {
        _scoresOpen.value = false
        _shopOpen.value = false
        syncModalFlag()
        engine.resumeGame()
    }

    fun returnToTitle() {
        _scoresOpen.value = false
        _shopOpen.value = false
        syncModalFlag()
        engine.returnToTitle()
    }

    fun toggleMute() {
        engine.toggleMute()
    }

    fun activateBowSkill() {
        engine.activateBowSkill()
    }

    fun openScores() {
        engine.playUiSound()
        _shopOpen.value = false
        _scores.value = storage.loadHighScores()
        _scoresOpen.value = true
        syncModalFlag()
    }

    fun closeScores() {
        engine.playUiSound()
        _scoresOpen.value = false
        syncModalFlag()
    }

    fun clearScores() {
        engine.playUiSound()
        _scores.value = storage.clearHighScores()
        engine.refreshBestScore()
    }

    fun loadSavedScribeName(): String = storage.loadSavedName()

    fun renameEntry(entryId: String, name: String) {
        _scores.value = storage.updateScoreEntryName(entryId, name)
    }

    fun openShop() {
        engine.playUiSound()
        _scoresOpen.value = false
        _shopToast.value = null
        val latest = storage.loadShopState()
        syncShopToEngine(latest)
        _shopOpen.value = true
        syncModalFlag()
    }

    fun closeShop() {
        engine.playUiSound()
        _shopOpen.value = false
        syncModalFlag()
    }

    fun playRaritySound(rarity: CosmeticRarity) {
        audio.playRarityPreview(rarity)
    }

    fun playChestTickSound() {
        audio.playChestTick()
    }

    fun selectOrBuyCosmetic(
        category: ShopCategory,
        id: String,
        priceOverride: Int? = null,
        txId: String? = null
    ): SelectOrBuyStatus {
        if (_purchaseBusy.value) return SelectOrBuyStatus.EQUIPPED
        _purchaseBusy.value = true
        return try {
            val (nextState, outcome) = storage.selectOrBuyCosmetic(category, id, priceOverride, txId)
            if (outcome == BuyStatus.INSUFFICIENT) {
                engine.playCodeErrorSound()
                _shopToast.value = "رصيد الذهب غير كافٍ" to true
                SelectOrBuyStatus.INSUFFICIENT
            } else {
                syncShopToEngine(nextState)
                if (outcome == BuyStatus.PURCHASED) {
                    val defRarity = ShopEngine.findEntry(category, id, _shopConfig.value)?.rarity ?: CosmeticRarity.CLASSIC
                    audio.playChestReveal(defRarity)
                    SelectOrBuyStatus.PURCHASED
                } else {
                    engine.playEquipSound()
                    SelectOrBuyStatus.EQUIPPED
                }
            }
        } finally {
            _purchaseBusy.value = false
        }
    }

    fun toggleWishlist(itemKey: String) {
        engine.playUiSound()
        syncShopToEngine(storage.toggleWishlist(itemKey))
    }

    fun claimDailyGift(): DailyGiftResult? {
        if (_purchaseBusy.value) return null
        _purchaseBusy.value = true
        return try {
            val (next, reward) = storage.claimDailyGift()
            if (reward != null) {
                syncShopToEngine(next)
                audio.playGiftClaim()
                _shopToast.value = "هدية اليوم ${reward.streak}: +${reward.gold} ذهب و+${reward.eventTokens} ختم" to false
            } else {
                engine.playUiSound()
            }
            reward
        } finally {
            _purchaseBusy.value = false
        }
    }

    fun buyBundle(bundle: BundleConfig): ShopOpResult {
        if (_purchaseBusy.value) return ShopOpResult(false, ShopErrorCode.BUSY, _shop.value)
        _purchaseBusy.value = true
        return try {
            val res = storage.buyBundle(bundle, _shopConfig.value)
            syncShopToEngine(res.state)
            if (res.success) {
                audio.playChestReveal(CosmeticRarity.LEGENDARY)
                _shopToast.value = res.messageAr to false
            } else {
                engine.playCodeErrorSound()
                _shopToast.value = res.messageAr to true
            }
            res
        } finally {
            _purchaseBusy.value = false
        }
    }

    fun openChest(chest: ChestConfig): Pair<ShopOpResult, ChestRewardResult?> {
        if (_purchaseBusy.value) return ShopOpResult(false, ShopErrorCode.BUSY, _shop.value) to null
        _purchaseBusy.value = true
        return try {
            val (res, reward) = storage.openChest(chest, _shopConfig.value)
            syncShopToEngine(res.state)
            if (res.success && reward != null) {
                audio.playChestReveal(reward.entry.rarity)
            } else {
                engine.playCodeErrorSound()
                _shopToast.value = res.messageAr to true
            }
            res to reward
        } finally {
            _purchaseBusy.value = false
        }
    }

    fun claimQuest(quest: QuestConfig): ShopOpResult {
        if (_purchaseBusy.value) return ShopOpResult(false, ShopErrorCode.BUSY, _shop.value)
        _purchaseBusy.value = true
        return try {
            val res = storage.claimQuest(quest)
            syncShopToEngine(res.state)
            if (res.success) {
                audio.playGiftClaim()
                _shopToast.value = res.messageAr to false
            } else {
                engine.playCodeErrorSound()
            }
            res
        } finally {
            _purchaseBusy.value = false
        }
    }

    fun unlockPremiumPass(): ShopOpResult {
        if (_purchaseBusy.value) return ShopOpResult(false, ShopErrorCode.BUSY, _shop.value)
        _purchaseBusy.value = true
        return try {
            val res = storage.unlockPremiumPass(_shopConfig.value)
            syncShopToEngine(res.state)
            if (res.success) {
                audio.playCodeSuccess()
                _shopToast.value = res.messageAr to false
            } else {
                engine.playCodeErrorSound()
                _shopToast.value = res.messageAr to true
            }
            res
        } finally {
            _purchaseBusy.value = false
        }
    }

    fun claimPassTier(tier: SeasonPassTierConfig, isPremium: Boolean): ShopOpResult {
        if (_purchaseBusy.value) return ShopOpResult(false, ShopErrorCode.BUSY, _shop.value)
        _purchaseBusy.value = true
        return try {
            val res = storage.claimPassTier(tier, isPremium)
            syncShopToEngine(res.state)
            if (res.success) {
                audio.playGiftClaim()
                _shopToast.value = res.messageAr to false
            } else {
                engine.playCodeErrorSound()
            }
            res
        } finally {
            _purchaseBusy.value = false
        }
    }

    fun claimLoyaltyReward(level: LoyaltyLevelConfig): ShopOpResult {
        val res = storage.claimLoyaltyReward(level, _shopConfig.value)
        syncShopToEngine(res.state)
        if (res.success) {
            audio.playGiftClaim()
            _shopToast.value = res.messageAr to false
        } else {
            engine.playCodeErrorSound()
        }
        return res
    }

    fun buyEventItem(item: EventItemConfig): ShopOpResult {
        if (_purchaseBusy.value) return ShopOpResult(false, ShopErrorCode.BUSY, _shop.value)
        _purchaseBusy.value = true
        return try {
            val res = storage.buyEventItem(item, _shopConfig.value)
            syncShopToEngine(res.state)
            if (res.success) {
                audio.playChestReveal(res.purchasedEntry?.rarity ?: CosmeticRarity.RARE)
                _shopToast.value = res.messageAr to false
            } else {
                engine.playCodeErrorSound()
                _shopToast.value = res.messageAr to true
            }
            res
        } finally {
            _purchaseBusy.value = false
        }
    }

    fun createGift(recipientName: String, entry: CatalogEntryMeta): Pair<ShopOpResult, GiftReceipt?> {
        if (_purchaseBusy.value) return ShopOpResult(false, ShopErrorCode.BUSY, _shop.value) to null
        _purchaseBusy.value = true
        return try {
            val (res, receipt) = storage.createGift(recipientName, entry, _shopConfig.value)
            syncShopToEngine(res.state)
            if (res.success) {
                audio.playGiftClaim()
                _shopToast.value = res.messageAr to false
            } else {
                engine.playCodeErrorSound()
                _shopToast.value = res.messageAr to true
            }
            res to receipt
        } finally {
            _purchaseBusy.value = false
        }
    }

    fun redeemPromoCode(code: String): PromoResult {
        val (nextState, result) = storage.redeemPromoCode(code)
        when (result) {
            PromoResult.ACTIVATED -> {
                syncShopToEngine(nextState)
                engine.playCodeSuccessSound()
            }
            PromoResult.ALREADY -> engine.playUiSound()
            PromoResult.INVALID -> engine.playCodeErrorSound()
        }
        return result
    }

    fun unlockAllCosmetics() {
        val next = storage.unlockAllCosmetics()
        syncShopToEngine(next)
        engine.playCodeSuccessSound()
    }

    fun handleHardwareKeyDown(keyCode: Int, repeatCount: Int): Boolean {
        if (repeatCount == 0 && !_splashVisible.value) {
            if (_shopOpen.value && keyCode == KeyEvent.KEYCODE_ESCAPE) {
                closeShop()
                return true
            }
            if (_scoresOpen.value && (keyCode == KeyEvent.KEYCODE_ESCAPE || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_SPACE)) {
                closeScores()
                return true
            }
            val currentPhase = _hud.value.phase
            if ((currentPhase == GamePhase.START || currentPhase == GamePhase.GAMEOVER) &&
                !_shopOpen.value && !_scoresOpen.value &&
                (keyCode == KeyEvent.KEYCODE_SPACE || keyCode == KeyEvent.KEYCODE_ENTER)
            ) {
                play()
                return true
            }
        }
        return engine.onKeyDown(keyCode, repeatCount)
    }

    fun handleHardwareKeyUp(keyCode: Int): Boolean = engine.onKeyUp(keyCode)

    fun onHostPaused() {
        engine.onHostPaused()
    }

    override fun onCleared() {
        super.onCleared()
        engine.dispose()
        audio.dispose()
    }
}
