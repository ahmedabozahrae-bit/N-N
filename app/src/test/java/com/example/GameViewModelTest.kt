package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.game.BackgroundId
import com.example.game.CosmeticsCatalog
import com.example.game.CosmeticsRenderer
import com.example.game.CrescentDrawOpts
import com.example.game.CrescentId
import com.example.game.GameConstants
import com.example.game.GamePhase
import com.example.game.GameViewModel
import com.example.game.PromoResult
import com.example.game.ShopCategory
import com.example.game.StoneId
import com.example.game.WaveBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GameViewModelTest {
    @Test
    fun `instantiate GameViewModel and run core gameplay flows`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = ViewModelProvider.AndroidViewModelFactory.getInstance(app).create(GameViewModel::class.java)
        try {
            assertNotNull(vm.engine)
            assertEquals(GamePhase.START, vm.hud.value.phase)

            val bmp = Bitmap.createBitmap(540, 820, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            vm.engine.updateViewport(540f, 820f)
            vm.engine.tickFrame(1_000_000_000L)
            vm.engine.tickFrame(1_016_000_000L)
            vm.engine.draw(canvas, 540f, 820f)

            vm.finishSplash()
            vm.play()
            assertEquals(GamePhase.PLAYING, vm.hud.value.phase)
            vm.engine.tickFrame(1_032_000_000L)
            vm.engine.draw(canvas, 540f, 820f)
            vm.pause()
            assertEquals(GamePhase.PAUSED, vm.hud.value.phase)
            vm.resume()
            assertEquals(GamePhase.PLAYING, vm.hud.value.phase)

            vm.openShop()
            assertTrue(vm.shopOpen.value)
            assertEquals(PromoResult.ACTIVATED, vm.redeemPromoCode("Asdf24680"))
            vm.unlockAllCosmetics()
            vm.selectOrBuyCosmetic(ShopCategory.STONE, StoneId.QALAM_DIVINE.name)
            vm.selectOrBuyCosmetic(ShopCategory.CRESCENT, CrescentId.SOVEREIGN_PRISM.name)
            vm.selectOrBuyCosmetic(ShopCategory.BACKGROUND, BackgroundId.PARADISE_ROYAL_PALACE.name)
            assertEquals(StoneId.QALAM_DIVINE, vm.shop.value.equipped.stone)
            assertEquals(CrescentId.SOVEREIGN_PRISM, vm.shop.value.equipped.crescent)
            assertEquals(BackgroundId.PARADISE_ROYAL_PALACE, vm.shop.value.equipped.background)
            vm.engine.draw(canvas, 540f, 820f)
            vm.closeShop()
            bmp.recycle()
        } finally {
            vm.onHostPaused()
            vm.engine.dispose()
        }
    }

    @Test
    fun `waves 1 through 20 and all cosmetics render cleanly within arena bounds`() {
        var seq = 1
        for (wave in 1..20) {
            val tiles = WaveBuilder.spawnWaveTiles(wave) { seq++ }
            assertTrue("Wave $wave should spawn tiles", tiles.isNotEmpty())
            for (tile in tiles) {
                assertTrue("Tile x=${tile.x} out of arena on wave $wave", tile.x >= GameConstants.ARENA_LEFT && tile.x <= GameConstants.ARENA_RIGHT)
                assertTrue("Tile y=${tile.y} below danger line on wave $wave", tile.y < GameConstants.DANGER_LINE_Y - 100f)
            }
        }
        assertEquals("XL", GameConstants.toRoman(40))
        assertEquals("L", GameConstants.toRoman(50))

        val bmp = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        for (stone in StoneId.entries) {
            canvas.save()
            canvas.translate(120f, 120f)
            CosmeticsRenderer.drawStoneCosmetic(canvas, 14f, 0.5f, 1.8f, CosmeticsCatalog.getStoneDef(stone), isBlaze = true, isPhantom = false)
            canvas.restore()
        }
        for (crescent in CrescentId.entries) {
            canvas.save()
            canvas.translate(120f, 120f)
            CosmeticsRenderer.drawCrescentCosmetic(
                canvas,
                CrescentDrawOpts(60f, 27f, 0f, 0.75f, 1.2f, true, false, 0.1f, 0f, 2.2f, CosmeticsCatalog.getCrescentDef(crescent))
            )
            canvas.restore()
        }
        for (bg in BackgroundId.entries) {
            CosmeticsRenderer.drawThemedBackgroundSurface(canvas, 240f, 240f, CosmeticsCatalog.getBackgroundDef(bg), 2.2f, 0.4f, 0.3f, null)
        }
        bmp.recycle()
    }

    @Test
    fun `launch MainActivity creates viewModel cleanly`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start()
        val activity = controller.get()
        assertNotNull(activity)
        controller.pause().stop().destroy()
    }

    @Test
    fun `shop config odds sum to 100 and legacy purchases remain intact`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = com.example.game.ShopConfigRepository(app)
        val (cfg, usedFallback) = repo.loadConfig()
        org.junit.Assert.assertFalse("Expected real shop_config.json asset to load", usedFallback)
        assertTrue(cfg.chests.isNotEmpty())
        for (chest in cfg.chests) {
            val sum = chest.odds.sumOf { it.percent }
            assertEquals("Chest ${chest.id} odds must sum to 100%", 100, sum)
        }

        // Simulate legacy saved ShopState JSON before upgrade
        val legacyJson = """{"points":450,"unlimitedPoints":false,"ownedStones":["NUQTA_GOLD","RUBY_HEART"],"ownedCrescents":["LAPIS_CLASSIC"],"ownedBackgrounds":["VELLUM_CLASSIC"],"equipped":{"stone":"RUBY_HEART","crescent":"LAPIS_CLASSIC","background":"VELLUM_CLASSIC"}}"""
        val prefs = app.getSharedPreferences(GameConstants.PREFS_NAME, android.content.Context.MODE_PRIVATE)
        prefs.edit().putString(GameConstants.KEY_SHOP, legacyJson).commit()

        val storage = com.example.game.GameStorage(app)
        val loaded = storage.loadShopState()
        assertEquals(450, loaded.points)
        assertTrue(loaded.ownedStones.contains(StoneId.RUBY_HEART))
        assertEquals(StoneId.RUBY_HEART, loaded.equipped.stone)

        // Dynamic bundle pricing must deduct owned RUBY_HEART (120 Gold)
        val starter = cfg.bundles.first { it.id == "bundle_starter" }
        val quote = com.example.game.ShopEngine.quoteBundle(starter, loaded, cfg)
        assertEquals(120, quote.ownedValue)
        assertEquals(1, quote.ownedCount)
        assertTrue(quote.finalPrice < quote.totalBaseValue)

        // Duplicate txId protection must prevent double deduction
        val (afterBuy, buyStatus) = storage.selectOrBuyCosmetic(ShopCategory.STONE, StoneId.EMERALD_STAR.name, priceOverride = 100, txId = "tx_once_1")
        assertEquals(com.example.game.BuyStatus.PURCHASED, buyStatus)
        assertEquals(350, afterBuy.points)
        val (afterDup, dupStatus) = storage.selectOrBuyCosmetic(ShopCategory.STONE, StoneId.EMERALD_STAR.name, priceOverride = 100, txId = "tx_once_1")
        assertEquals(com.example.game.BuyStatus.EQUIPPED, dupStatus)
        assertEquals(350, afterDup.points)

        // Daily gift claimed only once per day
        val (_, gift1) = storage.claimDailyGift(1_700_000_000_000L)
        assertNotNull(gift1)
        val (_, gift2) = storage.claimDailyGift(1_700_000_000_000L + 5000L)
        org.junit.Assert.assertNull(gift2)

        // Chest pity guarantee triggers Mythic/Legendary at 10th open
        val highPityState = storage.loadShopState().copy(chestPityCounter = 9, points = 2000)
        storage.saveShopState(highPityState)
        val (reward, _) = com.example.game.ShopEngine.rollChestReward(cfg.chests.first(), highPityState, cfg)
        assertTrue(reward.triggeredPity)
        assertTrue(reward.entry.rarity == com.example.game.CosmeticRarity.MYTHIC || reward.entry.rarity == com.example.game.CosmeticRarity.LEGENDARY)

        // Anti-fraud gifting blocked below Loyalty Lv.2
        val target = com.example.game.ShopEngine.findEntry(ShopCategory.STONE, StoneId.SAPPHIRE_MOON.name, cfg)!!
        val lowLoyalty = storage.loadShopState().copy(loyaltyXp = 0, points = 1000)
        storage.saveShopState(lowLoyalty)
        val (giftResLow, _) = storage.createGift("Omar", target, cfg)
        org.junit.Assert.assertFalse(giftResLow.success)
        assertEquals(com.example.game.ShopErrorCode.LOCKED_REQUIREMENT, giftResLow.error)

        // Anti-fraud gifting succeeds at Lv.2+ and stops at max 3/day
        val eligible = lowLoyalty.copy(loyaltyXp = 200, points = 2000, giftsSentToday = 3, giftDayKey = com.example.game.ShopEngine.currentDayKey())
        storage.saveShopState(eligible)
        val (giftCapRes, _) = storage.createGift("Omar", target, cfg)
        org.junit.Assert.assertFalse(giftCapRes.success)
        assertEquals(com.example.game.ShopErrorCode.GIFT_LIMIT_REACHED, giftCapRes.error)

        prefs.edit().clear().commit()
    }

    @Test
    fun `all 23 bows have unique skills, ascending power ratings, and activate cleanly`() {
        val bows = CosmeticsCatalog.CRESCENT_CATALOG
        assertEquals(23, bows.size)
        val skillSet = bows.map { it.stats.skillType }.toSet()
        assertEquals("Each bow must have a unique BowSkillType", 23, skillSet.size)
        for (i in 1 until bows.size) {
            assertTrue(
                "Expected ${bows[i].id} power (${bows[i].stats.powerRating}) > ${bows[i - 1].id} (${bows[i - 1].stats.powerRating})",
                bows[i].stats.powerRating > bows[i - 1].stats.powerRating
            )
        }
        assertTrue(bows.first().stats.powerRating == 20)
        assertTrue(bows.last().stats.powerRating == 100)

        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = ViewModelProvider.AndroidViewModelFactory.getInstance(app).create(GameViewModel::class.java)
        try {
            vm.finishSplash()
            vm.play()
            assertTrue(vm.hud.value.bowSkillReady)
            vm.activateBowSkill()
            org.junit.Assert.assertFalse("Bow skill should enter cooldown after activation", vm.hud.value.bowSkillReady)
            assertTrue(vm.hud.value.bowSkillCooldownRatio > 0f)
        } finally {
            vm.onHostPaused()
            vm.engine.dispose()
        }
    }
}
