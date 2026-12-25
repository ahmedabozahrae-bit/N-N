package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GameConstants
import com.example.game.GamePhase
import com.example.game.GameViewModel
import com.example.ui.components.GameOverOverlay
import com.example.ui.components.HighScoreLedger
import com.example.ui.components.HudOverlay
import com.example.ui.components.PauseOverlay
import com.example.ui.components.ShopModal
import com.example.ui.components.SplashScreen
import com.example.ui.components.StartOverlay
import com.example.ui.theme.NunColors
import com.example.ui.theme.NunTheme
import kotlinx.coroutines.isActive
import kotlin.math.max
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            NunTheme {
                NunAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onHostPaused()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode != KeyEvent.KEYCODE_BACK &&
            viewModel.handleHardwareKeyDown(keyCode, event?.repeatCount ?: 0)
        ) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode != KeyEvent.KEYCODE_BACK && viewModel.handleHardwareKeyUp(keyCode)) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }
}

@Composable
private fun NunAppRoot(viewModel: GameViewModel) {
    val splashVisible by viewModel.splashVisible.collectAsStateWithLifecycle()
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val shop by viewModel.shop.collectAsStateWithLifecycle()
    val shopConfig by viewModel.shopConfig.collectAsStateWithLifecycle()
    val shopConfigFallback by viewModel.shopConfigFallback.collectAsStateWithLifecycle()
    val shopToast by viewModel.shopToast.collectAsStateWithLifecycle()
    val scores by viewModel.scores.collectAsStateWithLifecycle()
    val shopOpen by viewModel.shopOpen.collectAsStateWithLifecycle()
    val scoresOpen by viewModel.scoresOpen.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        while (isActive) {
            withFrameNanos { nanos ->
                viewModel.engine.tickFrame(nanos)
            }
        }
    }

    BackHandler(
        enabled = splashVisible || shopOpen || scoresOpen || hud.phase == GamePhase.PLAYING
    ) {
        when {
            splashVisible -> viewModel.finishSplash()
            shopOpen -> viewModel.closeShop()
            scoresOpen -> viewModel.closeScores()
            hud.phase == GamePhase.PLAYING -> viewModel.pause()
        }
    }

    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val safeInsets = WindowInsets.safeDrawing

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NunColors.LapisInk)
            .onSizeChanged { newSize ->
                viewSize = newSize
                if (newSize.width > 0 && newSize.height > 0) {
                    viewModel.engine.updateViewport(newSize.width.toFloat(), newSize.height.toFloat())
                }
            }
    ) {
        // Primary full-viewport procedural bookbinding + illuminated folio Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val isMouse = event.changes.any { it.type == PointerType.Mouse }
                            for (change in event.changes) {
                                when {
                                    change.changedToDown() -> {
                                        viewModel.engine.onPointerDown(
                                            pointerId = change.id.value,
                                            xPx = change.position.x,
                                            yPx = change.position.y,
                                            isMouse = isMouse
                                        )
                                    }

                                    change.changedToUp() || (!change.pressed && change.previousPressed) -> {
                                        viewModel.engine.onPointerUp(
                                            pointerId = change.id.value,
                                            isMouse = isMouse
                                        )
                                    }

                                    change.pressed && change.position != change.previousPosition -> {
                                        viewModel.engine.onPointerMove(
                                            pointerId = change.id.value,
                                            xPx = change.position.x,
                                            yPx = change.position.y,
                                            isMouse = isMouse
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            val tick = viewModel.engine.frameTick
            if (tick >= 0L) {
                viewModel.engine.draw(drawContext.canvas.nativeCanvas, size.width, size.height)
            }
        }

        // Exact folio-aligned Compose overlay layer
        if (viewSize.width > 0 && viewSize.height > 0) {
            val metrics = GameConstants.computeFolioMetrics(
                viewSize.width.toFloat(),
                viewSize.height.toFloat()
            )
            val folioShape = if (metrics.folioX > 2f || metrics.folioY > 2f) {
                RoundedCornerShape(18.dp)
            } else {
                RectangleShape
            }

            // Pad overlays only where the folio overlaps system bars / display cutouts
            val insetTopPx = safeInsets.getTop(density)
            val insetBottomPx = safeInsets.getBottom(density)
            val insetLeftPx = safeInsets.getLeft(density, layoutDirection)
            val insetRightPx = safeInsets.getRight(density, layoutDirection)

            val padTopDp = with(density) { max(0f, insetTopPx - metrics.folioY).toDp() }
            val padBottomDp = with(density) {
                max(0f, (metrics.folioY + metrics.folioH) - (viewSize.height - insetBottomPx)).toDp()
            }
            val padLeftDp = with(density) { max(0f, insetLeftPx - metrics.folioX).toDp() }
            val padRightDp = with(density) {
                max(0f, (metrics.folioX + metrics.folioW) - (viewSize.width - insetRightPx)).toDp()
            }

            val folioWdp = with(density) { metrics.folioW.toDp() }
            val folioHdp = with(density) { metrics.folioH.toDp() }

            Box(
                modifier = Modifier
                    .offset { IntOffset(metrics.folioX.roundToInt(), metrics.folioY.roundToInt()) }
                    .size(width = folioWdp, height = folioHdp)
                    .clip(folioShape)
                    .padding(start = padLeftDp, top = padTopDp, end = padRightDp, bottom = padBottomDp)
            ) {
                when (hud.phase) {
                    GamePhase.START -> {
                        StartOverlay(
                            bestScore = hud.bestScore,
                            walletPoints = hud.walletPoints,
                            unlimitedPoints = hud.unlimitedPoints,
                            bgIsDark = hud.bgIsDark,
                            muted = hud.muted,
                            onPlay = viewModel::play,
                            onOpenShop = viewModel::openShop,
                            onOpenScores = viewModel::openScores,
                            onToggleMute = viewModel::toggleMute
                        )
                    }

                    GamePhase.PLAYING, GamePhase.PAUSED -> {
                        HudOverlay(
                            hud = hud,
                            onPause = viewModel::pause,
                            onToggleMute = viewModel::toggleMute,
                            onActivateBowSkill = viewModel::activateBowSkill
                        )
                        if (hud.phase == GamePhase.PAUSED && !scoresOpen && !shopOpen) {
                            PauseOverlay(
                                hud = hud,
                                onResume = viewModel::resume,
                                onRestart = viewModel::play,
                                onOpenShop = viewModel::openShop,
                                onOpenScores = viewModel::openScores,
                                onTitle = viewModel::returnToTitle,
                                onToggleMute = viewModel::toggleMute
                            )
                        }
                    }

                    GamePhase.GAMEOVER -> {
                        val summary = hud.lastSummary
                        if (summary != null) {
                            GameOverOverlay(
                                summary = summary,
                                walletPoints = hud.walletPoints,
                                unlimitedPoints = hud.unlimitedPoints,
                                initialScribeName = viewModel.loadSavedScribeName(),
                                onRestart = viewModel::play,
                                onOpenShop = viewModel::openShop,
                                onOpenScores = viewModel::openScores,
                                onTitle = viewModel::returnToTitle,
                                onRenameEntry = viewModel::renameEntry
                            )
                        }
                    }
                }
            }
        }

        if (shopOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = with(density) { safeInsets.getLeft(density, layoutDirection).toDp() },
                        top = with(density) { safeInsets.getTop(density).toDp() },
                        end = with(density) { safeInsets.getRight(density, layoutDirection).toDp() },
                        bottom = with(density) { safeInsets.getBottom(density).toDp() }
                    )
            ) {
                ShopModal(
                    shop = shop,
                    config = shopConfig,
                    configOfflineFallback = shopConfigFallback,
                    toastMessage = shopToast,
                    onClearToast = viewModel::clearShopToast,
                    onSelectOrBuy = viewModel::selectOrBuyCosmetic,
                    onToggleWishlist = viewModel::toggleWishlist,
                    onClaimDailyGift = { viewModel.claimDailyGift() },
                    onBuyBundle = viewModel::buyBundle,
                    onOpenChest = viewModel::openChest,
                    onClaimQuest = viewModel::claimQuest,
                    onUnlockPremiumPass = viewModel::unlockPremiumPass,
                    onClaimPassTier = viewModel::claimPassTier,
                    onClaimLoyalty = viewModel::claimLoyaltyReward,
                    onBuyEventItem = viewModel::buyEventItem,
                    onCreateGift = viewModel::createGift,
                    onPlayRaritySound = viewModel::playRaritySound,
                    onChestTickSound = viewModel::playChestTickSound,
                    onRedeemCode = viewModel::redeemPromoCode,
                    onUnlockAll = viewModel::unlockAllCosmetics,
                    onClose = viewModel::closeShop
                )
            }
        }

        if (scoresOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = with(density) { safeInsets.getLeft(density, layoutDirection).toDp() },
                        top = with(density) { safeInsets.getTop(density).toDp() },
                        end = with(density) { safeInsets.getRight(density, layoutDirection).toDp() },
                        bottom = with(density) { safeInsets.getBottom(density).toDp() }
                    )
            ) {
                HighScoreLedger(
                    scores = scores,
                    highlightId = hud.lastSummary?.entryId,
                    onClose = viewModel::closeScores,
                    onClear = viewModel::clearScores
                )
            }
        }

        if (splashVisible) {
            SplashScreen(onFinish = viewModel::finishSplash)
        }
    }
}
