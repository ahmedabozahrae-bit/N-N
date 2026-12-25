package com.example.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

interface EngineCallbacks {
    fun onHudUpdate(snapshot: HudSnapshot)
    fun onScoresChanged(scores: List<HighScoreEntry>)
    fun onShopChanged(shop: ShopState)
    fun onRunFinished(score: Int, stagesCleared: Int, perfects: Int) {}
}

class NunGameEngine(
    context: Context,
    private val storage: GameStorage,
    private val audio: SoundEngine,
    private val callbacks: EngineCallbacks
) {
    private val renderer = FolioRenderer(context)

    var frameTick by mutableLongStateOf(0L)
        private set

    private var metrics = GameConstants.computeFolioMetrics(540f, 820f)
    private var lastFrameNanos = 0L
    private var disposed = false

    // High-level state
    private var phase = GamePhase.START
    private var time = 0f
    private var waveTime = 0f
    private var hitstop = 0f
    private var score = 0
    private var bestScore = storage.getBestScore()
    private var wave = 1
    private var waveClearTimer = 0f
    private var waveBannerAlpha = 0f
    private var lives = GameConstants.MAX_LIVES
    private var combo = 1
    private var maxCombo = 1
    private var perfects = 0
    private var stagesCleared = 0
    private var runPointsEarned = 0
    private var walletPoints = 0
    private var unlimitedPoints = false
    private var cosmetics: EquippedCosmetics
    private var faydTimer = 0f
    private var vesselReadyChimed = false
    private var bowSkillCooldown = 0f
    private var bowSkillCooldownMax = 1f
    private var bowSkillActiveTimer = 0f
    private var bowSkillActiveDuration = 0f
    private var bowShieldCharges = 0
    private var frenzyDamageBonus = 0
    private var chronoFreezeTimer = 0f
    private var frostSlowTimer = 0f
    private var voidPierceTimer = 0f
    private var midasTimer = 0f
    private var astroLockTimer = 0f
    private var nebulaGravityTimer = 0f
    private var lastSummary: RunSummary? = null
    private var entitySeq = 1

    // Camera & atmosphere juice
    private var trauma = 0f
    private var shakeX = 0f
    private var shakeY = 0f
    private var snapFlash = 0f
    private var hurtVignette = 0f
    private var dangerLevel = 0f
    private var launchAngle = 0f

    // Entities
    private var vessel: CrescentVessel
    private val orbs = mutableListOf<NuqtaOrb>()
    private var tiles = mutableListOf<Tile>()
    private val inkDrops = mutableListOf<InkDrop>()
    private val cinderDrips = mutableListOf<CinderDrip>()
    private val counterSparks = mutableListOf<CounterSpark>()
    private val particles = mutableListOf<Particle>()
    private val stains = mutableListOf<InkStain>()
    private val rings = mutableListOf<ShockwaveRing>()
    private val slashes = mutableListOf<BrushSlash>()
    private val callouts = mutableListOf<FloatingCallout>()
    private val motes = mutableListOf<AmbientMote>()

    // Input state
    private var usePointerMode = true
    private var isTouch = true
    private var leftHeld = false
    private var rightHeld = false
    private var downHeld = false
    private var pointerTargetX = GameConstants.LOGICAL_W * 0.5f
    private var pointerHasTarget = false
    private var activeTouchId: Long? = null
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var touchDownMs = 0L
    private var touchLastY = 0f
    private var touchLastMs = 0L
    private var touchMovedDist = 0f
    private var touchFlickConsumed = false

    private var modalOpen = false
    private var hudDirty = true
    private var lastHudPushTime = 0f

    private val nextId: () -> Int = { entitySeq++ }

    init {
        val initialShop = storage.loadShopState()
        walletPoints = initialShop.points
        unlimitedPoints = initialShop.unlimitedPoints
        cosmetics = initialShop.equipped
        vessel = createInitialVessel(atHeroCenter = true)
        initAmbientMotes()
        spawnMasterOrb(docked = true)
        emitHud(force = true)
    }

    private fun clamp(v: Float, minVal: Float, maxVal: Float): Float =
        if (v < minVal) minVal else if (v > maxVal) maxVal else v

    private fun randRange(minVal: Float, maxVal: Float): Float =
        minVal + Random.nextFloat() * (maxVal - minVal)

    private fun activeBow(): CrescentDef = CosmeticsCatalog.getCrescentDef(cosmetics.crescent)
    private fun activeStats(): BowStats = activeBow().stats
    private fun effectiveHalfW(): Float = GameConstants.CRESCENT_HALF_W * activeStats().catchWidthScale

    private fun createInitialVessel(atHeroCenter: Boolean): CrescentVessel {
        return CrescentVessel(
            x = GameConstants.LOGICAL_W * 0.5f,
            vx = 0f,
            y = if (atHeroCenter) HERO_Y else GameConstants.CRESCENT_Y,
            tilt = 0f,
            squash = 0f,
            snapTimer = 0f,
            snapActiveWindow = 0f,
            snapBufferTimer = 0f,
            snapCooldown = 0f,
            flash = 0f,
            vesselCharge = 0f,
            vesselDisplay = 0f,
            vesselWavePhase = 0f,
            readyPulse = 0f,
            parryProximity = 0f,
            hurtFlash = 0f,
            lungeBoost = 0f,
            startBlend = if (atHeroCenter) 1f else 0f
        )
    }

    private fun initAmbientMotes() {
        motes.clear()
        for (i in 0 until 34) {
            motes.add(
                AmbientMote(
                    x = Random.nextFloat(),
                    y = Random.nextFloat(),
                    vx = randRange(-0.008f, 0.012f),
                    vy = randRange(-0.014f, -0.004f),
                    size = randRange(1.1f, 2.7f),
                    alpha = randRange(0.14f, 0.42f),
                    phase = Random.nextFloat() * (PI * 2.0).toFloat()
                )
            )
        }
    }

    private fun dockedOrbY(): Float {
        val scale = 1f + vessel.startBlend * 0.58f
        val offset = 20f + (32f * scale - 20f) * vessel.startBlend
        return vessel.y - offset + vessel.squash * 10f
    }

    private fun spawnMasterOrb(docked: Boolean): NuqtaOrb {
        val orb = NuqtaOrb(
            id = nextId(),
            isMaster = true,
            x = vessel.x,
            y = dockedOrbY(),
            vx = 0f,
            vy = 0f,
            radius = GameConstants.NUQTA_RADIUS,
            angle = (PI * 0.25).toFloat(),
            spin = 0f,
            docked = docked,
            cradledTimer = 0f,
            blazeCharges = 0,
            blazeGlow = 0f,
            squashX = 1f,
            squashY = 1f,
            squashAngle = 0f,
            airChain = 0,
            invulnTileId = -1,
            invulnTimer = 0f,
            lastCatchCooldown = 0f
        )
        orbs.clear()
        orbs.add(orb)
        return orb
    }

    private fun spawnPhantomOrb(originX: Float, originY: Float, angle: Float) {
        val speed = GameConstants.LAUNCH_SPEED * 0.96f
        orbs.add(
            NuqtaOrb(
                id = nextId(),
                isMaster = false,
                x = originX,
                y = originY,
                vx = sin(angle) * speed,
                vy = -cos(angle) * speed,
                radius = GameConstants.PHANTOM_RADIUS,
                angle = (PI * 0.25).toFloat(),
                spin = if (angle >= 0f) 7.5f else -7.5f,
                docked = false,
                cradledTimer = 0f,
                blazeCharges = 0,
                blazeGlow = 0f,
                squashX = 1.25f,
                squashY = 0.78f,
                squashAngle = atan2(-cos(angle), sin(angle)),
                airChain = 0,
                invulnTileId = -1,
                invulnTimer = 0f,
                lastCatchCooldown = 0.16f,
                trail = mutableListOf(TrailSample(originX, originY, false))
            )
        )
    }

    // ----- Public control API -----

    fun startGame() {
        audio.playUiTap()

        val keepBlend = if (phase == GamePhase.START) vessel.startBlend else 0f
        val prevY = if (phase == GamePhase.START) vessel.y else GameConstants.CRESCENT_Y

        phase = GamePhase.PLAYING
        waveTime = 0f
        hitstop = 0f
        score = 0
        wave = 1
        waveClearTimer = 0f
        waveBannerAlpha = 1.15f
        lives = GameConstants.MAX_LIVES
        combo = 1
        maxCombo = 1
        perfects = 0
        stagesCleared = 0
        runPointsEarned = 0
        faydTimer = 0f
        vesselReadyChimed = false
        bowSkillCooldown = 0f
        bowSkillCooldownMax = activeStats().skillCooldownSec.coerceAtLeast(1f)
        bowSkillActiveTimer = 0f
        bowSkillActiveDuration = 0f
        bowShieldCharges = when (activeStats().skillType) {
            BowSkillType.PHOENIX_REBIRTH, BowSkillType.HALO_AEGIS -> 1
            else -> 0
        }
        frenzyDamageBonus = 0
        chronoFreezeTimer = 0f
        frostSlowTimer = 0f
        voidPierceTimer = 0f
        midasTimer = 0f
        astroLockTimer = 0f
        nebulaGravityTimer = 0f
        lastSummary = null
        trauma = 0f
        snapFlash = 0f
        hurtVignette = 0f
        dangerLevel = 0f
        launchAngle = 0f

        vessel = createInitialVessel(atHeroCenter = false)
        vessel.startBlend = keepBlend
        vessel.y = prevY
        pointerTargetX = GameConstants.LOGICAL_W * 0.5f
        pointerHasTarget = false
        activeTouchId = null

        inkDrops.clear()
        cinderDrips.clear()
        counterSparks.clear()
        particles.clear()
        stains.clear()
        rings.clear()
        slashes.clear()
        callouts.clear()

        tiles = WaveBuilder.spawnWaveTiles(1, nextId)
        spawnMasterOrb(docked = true)

        spawnRing(vessel.x, vessel.y, 26f, 132f, GameConstants.Palette.goldMid, 2.2f, 0.42f, true)
        lastFrameNanos = 0L
        emitHud(force = true)
    }

    fun pauseGame() {
        if (phase != GamePhase.PLAYING) return
        phase = GamePhase.PAUSED
        leftHeld = false
        rightHeld = false
        downHeld = false
        activeTouchId = null
        audio.playUiTap()
        emitHud(force = true)
    }

    fun resumeGame() {
        if (phase != GamePhase.PAUSED) return
        audio.playUiTap()
        phase = GamePhase.PLAYING
        lastFrameNanos = 0L
        emitHud(force = true)
    }

    fun togglePause() {
        when (phase) {
            GamePhase.PLAYING -> pauseGame()
            GamePhase.PAUSED -> resumeGame()
            else -> Unit
        }
    }

    fun returnToTitle() {
        audio.playUiTap()
        phase = GamePhase.START
        hitstop = 0f
        waveClearTimer = 0f
        waveBannerAlpha = 0f
        faydTimer = 0f
        dangerLevel = 0f
        trauma = 0f
        snapFlash = 0f
        hurtVignette = 0f
        tiles.clear()
        inkDrops.clear()
        cinderDrips.clear()
        counterSparks.clear()
        slashes.clear()
        callouts.clear()
        leftHeld = false
        rightHeld = false
        downHeld = false
        activeTouchId = null
        vessel = createInitialVessel(atHeroCenter = true)
        spawnMasterOrb(docked = true)
        emitHud(force = true)
    }

    fun toggleMute() {
        audio.toggleMuted()
        emitHud(force = true)
    }

    fun refreshBestScore() {
        bestScore = storage.getBestScore()
        emitHud(force = true)
    }

    fun setModalOpen(open: Boolean) {
        modalOpen = open
    }

    fun syncShopState(shop: ShopState) {
        val bowChanged = shop.equipped.crescent != cosmetics.crescent
        val cosmeticChanged = shop.equipped != cosmetics
        walletPoints = shop.points
        unlimitedPoints = shop.unlimitedPoints
        cosmetics = shop.equipped
        if (bowChanged) {
            bowSkillCooldown = 0f
            bowSkillCooldownMax = activeStats().skillCooldownSec.coerceAtLeast(1f)
            bowSkillActiveTimer = 0f
            bowSkillActiveDuration = 0f
            frenzyDamageBonus = 0
            bowShieldCharges = if (phase == GamePhase.PLAYING &&
                (activeStats().skillType == BowSkillType.PHOENIX_REBIRTH || activeStats().skillType == BowSkillType.HALO_AEGIS)
            ) 1 else 0
        }
        if (cosmeticChanged) {
            val stoneDef = CosmeticsCatalog.getStoneDef(cosmetics.stone)
            spawnRing(vessel.x, vessel.y, 20f, 96f, GameConstants.Palette.goldLight, 2f, 0.36f, true)
            spawnBurst(vessel.x, dockedOrbY(), 10, stoneDef.sparkColors, ParticleShape.DIAMOND, 200f, 0.34f)
        }
        emitHud(force = true)
    }

    fun playUiSound() = audio.playUiTap()
    fun playEquipSound() = audio.playEquip()
    fun playPurchaseSound() = audio.playPurchase()

    fun playCodeSuccessSound() {
        audio.playCodeSuccess()
        spawnRing(
            GameConstants.LOGICAL_W * 0.5f,
            GameConstants.LOGICAL_H * 0.45f,
            24f,
            240f,
            GameConstants.Palette.goldBright,
            3.6f,
            0.65f,
            true
        )
        spawnBurst(
            GameConstants.LOGICAL_W * 0.5f,
            GameConstants.LOGICAL_H * 0.45f,
            36,
            listOf("#FFF9DE", "#FFE48C", "#F3C45D", "#D49627").map(::parseCssColor),
            ParticleShape.PETAL,
            420f,
            0.72f
        )
    }

    fun playCodeErrorSound() = audio.playCodeError()

    fun onHostPaused() {
        leftHeld = false
        rightHeld = false
        downHeld = false
        activeTouchId = null
        if (phase == GamePhase.PLAYING) {
            pauseGame()
        }
    }

    fun dispose() {
        disposed = true
        renderer.dispose()
    }

    // ----- Viewport & Render -----

    fun updateViewport(viewW: Float, viewH: Float) {
        metrics = GameConstants.computeFolioMetrics(viewW, viewH)
    }

    fun tickFrame(frameNanos: Long) {
        if (disposed) return
        if (lastFrameNanos == 0L) {
            lastFrameNanos = frameNanos
            frameTick++
            return
        }
        val rawDt = (frameNanos - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = frameNanos
        val dt = clamp(if (rawDt.isFinite()) rawDt else 0.016f, 0f, 0.05f)
        update(dt)
        frameTick++
    }

    fun draw(canvas: Canvas, viewW: Float, viewH: Float) {
        if (metrics.viewW != viewW || metrics.viewH != viewH) {
            metrics = GameConstants.computeFolioMetrics(viewW, viewH)
        }
        val anyBlaze = orbs.any { it.blazeCharges > 0 }
        val state = RenderState(
            phase = phase,
            time = time,
            cosmetics = cosmetics,
            wave = wave,
            waveBannerAlpha = min(1f, waveBannerAlpha),
            combo = combo,
            dangerLevel = dangerLevel,
            faydRatio = faydTimer / GameConstants.FAYD_DURATION,
            anyBlaze = anyBlaze,
            shakeX = shakeX,
            shakeY = shakeY,
            snapFlash = snapFlash,
            hurtVignette = hurtVignette,
            launchAngle = launchAngle,
            launchSpeed = GameConstants.LAUNCH_SPEED,
            vessel = vessel,
            orbs = orbs,
            tiles = tiles,
            inkDrops = inkDrops,
            cinderDrips = cinderDrips,
            counterSparks = counterSparks,
            particles = particles,
            stains = stains,
            rings = rings,
            slashes = slashes,
            callouts = callouts,
            motes = motes
        )
        renderer.render(canvas, metrics, state)
    }

    // ----- Touch & Keyboard input -----

    private fun screenToLogicalX(px: Float): Float = (px - metrics.folioX) / metrics.scale
    private fun screenToLogicalY(py: Float): Float = (py - metrics.folioY) / metrics.scale

    fun onPointerDown(pointerId: Long, xPx: Float, yPx: Float, isMouse: Boolean) {
        if (phase != GamePhase.PLAYING) return

        val lx = screenToLogicalX(xPx)
        val ly = screenToLogicalY(yPx)
        if (ly < 58f && lx > GameConstants.LOGICAL_W - 110f) return

        if (!isMouse) {
            if (!isTouch) {
                isTouch = true
                hudDirty = true
            }
            if (activeTouchId != null) {
                // Second simultaneous tap triggers instant snap even while dragging primary thumb!
                triggerSnapAction()
                return
            }
            activeTouchId = pointerId
            usePointerMode = true
            pointerTargetX = clamp(lx, GameConstants.CRESCENT_MIN_X, GameConstants.CRESCENT_MAX_X)
            pointerHasTarget = true
            val now = SystemClock.uptimeMillis()
            touchDownX = xPx
            touchDownY = yPx
            touchDownMs = now
            touchLastY = yPx
            touchLastMs = now
            touchMovedDist = 0f
            touchFlickConsumed = false
        } else {
            usePointerMode = true
            pointerTargetX = clamp(lx, GameConstants.CRESCENT_MIN_X, GameConstants.CRESCENT_MAX_X)
            pointerHasTarget = true
            triggerSnapAction()
        }
    }

    fun onPointerMove(pointerId: Long, xPx: Float, yPx: Float, isMouse: Boolean) {
        if (phase != GamePhase.PLAYING) return

        if (!isMouse) {
            if (pointerId != activeTouchId) return
            val lx = screenToLogicalX(xPx)
            usePointerMode = true
            pointerTargetX = clamp(lx, GameConstants.CRESCENT_MIN_X, GameConstants.CRESCENT_MAX_X)
            pointerHasTarget = true

            val dist = hypot(xPx - touchDownX, yPx - touchDownY)
            if (dist > touchMovedDist) touchMovedDist = dist

            val now = SystemClock.uptimeMillis()
            val dtMs = max(8L, now - touchLastMs).toFloat()
            val vyPxPerMs = (yPx - touchLastY) / dtMs
            if (!touchFlickConsumed && vyPxPerMs < -0.72f && touchLastY - yPx > 10f) {
                touchFlickConsumed = true
                triggerSnapAction()
            } else if (yPx > touchLastY + 6f) {
                touchFlickConsumed = false
            }
            touchLastY = yPx
            touchLastMs = now
        } else {
            val lx = screenToLogicalX(xPx)
            val ly = screenToLogicalY(yPx)
            if (ly > 60f && lx >= -90f && lx <= GameConstants.LOGICAL_W + 90f) {
                usePointerMode = true
                pointerTargetX = clamp(lx, GameConstants.CRESCENT_MIN_X, GameConstants.CRESCENT_MAX_X)
                pointerHasTarget = true
            }
        }
    }

    fun onPointerUp(pointerId: Long, isMouse: Boolean) {
        if (!isMouse) {
            if (pointerId != activeTouchId) return
            val elapsed = SystemClock.uptimeMillis() - touchDownMs
            val wasQuickTap = elapsed < 260L && touchMovedDist < 22f
            val master = orbs.firstOrNull { it.isMaster }
            if (phase == GamePhase.PLAYING &&
                !touchFlickConsumed &&
                (wasQuickTap || (master != null && master.docked))
            ) {
                triggerSnapAction()
            }
            activeTouchId = null
            releaseCradledOrbIfAny()
        } else {
            downHeld = false
            releaseCradledOrbIfAny()
        }
    }

    fun onKeyDown(keyCode: Int, repeatCount: Int): Boolean {
        if (modalOpen) return false
        val isRepeat = repeatCount > 0

        if (keyCode == KeyEvent.KEYCODE_M && !isRepeat) {
            toggleMute()
            return true
        }
        if ((keyCode == KeyEvent.KEYCODE_ESCAPE || keyCode == KeyEvent.KEYCODE_P) && !isRepeat) {
            if (phase == GamePhase.PLAYING || phase == GamePhase.PAUSED) {
                togglePause()
                return true
            }
        }
        if (keyCode == KeyEvent.KEYCODE_R && !isRepeat) {
            if (phase == GamePhase.PLAYING || phase == GamePhase.PAUSED || phase == GamePhase.GAMEOVER) {
                startGame()
                return true
            }
        }
        if (phase != GamePhase.PLAYING) return false

        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> {
                leftHeld = true
                usePointerMode = false
                true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                rightHeld = true
                usePointerMode = false
                true
            }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S,
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> {
                downHeld = true
                true
            }
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_Z -> {
                if (!isRepeat) triggerSnapAction()
                true
            }
            KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_E -> {
                if (!isRepeat) activateBowSkill()
                true
            }
            else -> false
        }
    }

    fun onKeyUp(keyCode: Int): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> {
                leftHeld = false
                true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                rightHeld = false
                true
            }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S,
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> {
                downHeld = false
                releaseCradledOrbIfAny()
                true
            }
            else -> false
        }
    }

    // ----- Core gameplay actions -----

    private fun triggerSnapAction() {
        val v = vessel

        val master = orbs.firstOrNull { it.isMaster && (it.docked || it.cradledTimer > 0f) }
        if (master != null) {
            v.startBlend = 0f
            v.y = GameConstants.CRESCENT_Y
            master.x = v.x
            master.y = dockedOrbY()
            val charged = master.cradledTimer > 0.16f
            launchMasterOrb(master, if (charged) 1.075f else 1.0f, charged)
            return
        }

        val halfW = effectiveHalfW()
        val parryScale = activeStats().parryWindowScale
        v.snapBufferTimer = GameConstants.SNAP_BUFFER_WINDOW * parryScale
        if (v.snapCooldown > 0f) return

        v.snapCooldown = GameConstants.SNAP_COOLDOWN
        v.snapTimer = GameConstants.SNAP_ANIM_DURATION
        v.snapActiveWindow = GameConstants.SNAP_ACTIVE_WINDOW * parryScale
        v.squash = -0.68f

        val dir = (if (rightHeld) 1 else 0) - (if (leftHeld) 1 else 0)
        if (!usePointerMode && dir != 0) {
            v.lungeBoost = dir * 235f
        }

        slashes.add(
            BrushSlash(
                x = v.x,
                y = v.y - 10f,
                tilt = v.tilt,
                width = halfW * 0.96f,
                life = 0.2f,
                maxLife = 0.2f,
                perfect = false
            )
        )

        var hitPerfect = false
        for (i in orbs.indices) {
            val orb = orbs[i]
            if (orb.docked || orb.lastCatchCooldown > 0f) continue
            if (orb.vy < -180f) continue
            val dx = orb.x - v.x
            val dy = orb.y - (v.y - 10f)
            if (abs(dx) <= halfW + orb.radius * (1.15f + (parryScale - 1f) * 0.4f) &&
                dy >= -50f * parryScale && dy <= 34f * parryScale
            ) {
                if (orb.isMaster) {
                    executePerfectSnap(orb, dx)
                    hitPerfect = true
                } else {
                    executeCupBounce(orb, dx, empoweredPhantom = true)
                }
            }
        }

        tryParryCinderDrips()

        if (!hitPerfect && v.vesselCharge >= 0.999f && faydTimer <= 0f) {
            activateFaydOverflow()
        } else if (!hitPerfect) {
            audio.playSnapWhoosh()
            spawnBurst(
                v.x,
                v.y - 14f,
                6,
                listOf(GameConstants.Palette.goldBright, GameConstants.Palette.goldLight),
                ParticleShape.SPARK,
                190f,
                0.24f
            )
        }
    }

    private fun releaseCradledOrbIfAny() {
        val master = orbs.firstOrNull { it.isMaster && it.cradledTimer > 0f } ?: return
        val bonus = master.cradledTimer > 0.16f
        launchMasterOrb(master, if (bonus) 1.07f else 1.0f, bonus)
    }

    private fun launchMasterOrb(orb: NuqtaOrb, power: Float, charged: Boolean) {
        val speed = GameConstants.LAUNCH_SPEED * power * activeStats().orbSpeedScale
        orb.docked = false
        orb.cradledTimer = 0f
        orb.vx = sin(launchAngle) * speed
        orb.vy = -cos(launchAngle) * speed
        orb.spin = (if (orb.vx >= 0f) 1f else -1f) * (6.2f + abs(orb.vx) * 0.008f)
        orb.lastCatchCooldown = 0.18f
        orb.airChain = 0
        orb.squashX = 1.38f
        orb.squashY = 0.7f
        orb.squashAngle = atan2(orb.vy, orb.vx)
        orb.trail.clear()
        orb.trail.add(TrailSample(orb.x, orb.y, orb.blazeCharges > 0))

        if (charged && orb.blazeCharges < 1) {
            orb.blazeCharges = 1
            orb.blazeGlow = 1f
        }

        vessel.squash = -0.66f
        vessel.flash = if (charged) 0.8f else 0.45f
        vessel.snapTimer = GameConstants.SNAP_ANIM_DURATION
        vessel.snapBufferTimer = 0f
        addTrauma(if (charged) 0.34f else 0.2f)

        slashes.add(
            BrushSlash(
                x = vessel.x,
                y = vessel.y - 14f,
                tilt = launchAngle * 0.45f,
                width = effectiveHalfW() * 1.06f,
                life = 0.24f,
                maxLife = 0.24f,
                perfect = charged
            )
        )
        spawnRing(orb.x, orb.y, 12f, 68f, GameConstants.Palette.goldLight, 2.2f, 0.28f, false)
        val stoneDef = CosmeticsCatalog.getStoneDef(cosmetics.stone)
        spawnBurst(
            orb.x,
            orb.y + 6f,
            if (charged) 16 else 10,
            stoneDef.sparkColors,
            ParticleShape.DIAMOND,
            250f,
            0.34f
        )
        audio.playLaunch(power)
        hudDirty = true
    }

    private fun executePerfectSnap(orb: NuqtaOrb, dx: Float) {
        val halfW = effectiveHalfW()
        val norm = clamp(dx / (halfW + 6f), -1f, 1f)
        val angle = clamp(norm * 0.8f + vessel.tilt * 0.34f, -0.95f, 0.95f)
        val speed = GameConstants.PERFECT_SPEED * activeStats().orbSpeedScale

        orb.vx = sin(angle) * speed
        orb.vy = -cos(angle) * speed
        orb.y = min(orb.y, vessel.y - 14f)
        orb.spin = (if (orb.vx >= 0f) 1f else -1f) * 12.5f
        orb.blazeCharges = GameConstants.BLAZE_CHARGES
        orb.blazeGlow = 1f
        orb.airChain = 0
        orb.lastCatchCooldown = 0.2f
        orb.squashX = 1.5f
        orb.squashY = 0.62f
        orb.squashAngle = atan2(orb.vy, orb.vx)

        vessel.squash = -0.88f
        vessel.flash = 1.0f
        vessel.snapTimer = GameConstants.SNAP_ANIM_DURATION * 1.2f
        vessel.snapBufferTimer = 0f
        vessel.snapActiveWindow = 0f

        combo += 1
        if (combo > maxCombo) maxCombo = combo
        perfects += 1

        val bonus = 80 * combo
        addScore(bonus)
        gainVesselCharge(GameConstants.FAYD_PERFECT_GAIN)

        hitstop = max(hitstop, 0.048f)
        snapFlash = 0.88f
        addTrauma(0.62f)

        slashes.add(
            BrushSlash(
                x = vessel.x,
                y = vessel.y - 14f,
                tilt = angle * 0.42f,
                width = halfW * 1.32f,
                life = 0.32f,
                maxLife = 0.32f,
                perfect = true
            )
        )
        spawnRing(orb.x, orb.y, 16f, 126f, GameConstants.Palette.goldMid, 3.2f, 0.42f, true)
        spawnRing(orb.x, orb.y, 8f, 76f, GameConstants.Palette.blazeWhite, 2.2f, 0.28f, false)
        spawnBurst(
            orb.x,
            orb.y,
            24,
            listOf(
                GameConstants.Palette.blazeWhite,
                GameConstants.Palette.goldBright,
                GameConstants.Palette.blazeFlame,
                GameConstants.Palette.goldMid
            ),
            ParticleShape.PETAL,
            380f,
            0.48f
        )

        val sub = if (combo >= 3) "×$combo BLAZE" else "QALAM BLAZE"
        spawnCallout(orb.x, orb.y - 34f, "PERFECT", GameConstants.Palette.goldDeep, 17f, sub)
        audio.playPerfectSnap()

        if (vessel.vesselCharge >= 0.999f && faydTimer <= 0f) {
            activateFaydOverflow()
        }
        hudDirty = true
    }

    private fun executeCupBounce(orb: NuqtaOrb, dx: Float, empoweredPhantom: Boolean = false) {
        if (orb.isMaster && downHeld && faydTimer <= 0f) {
            orb.cradledTimer = 0.001f
            orb.vx = 0f
            orb.vy = 0f
            orb.x = vessel.x
            orb.y = dockedOrbY()
            orb.airChain = 0
            vessel.squash = 0.56f
            audio.playCradleCatch()
            spawnBurst(
                orb.x,
                orb.y + 8f,
                7,
                listOf(GameConstants.Palette.goldBright, GameConstants.Palette.goldMid),
                ParticleShape.CIRCLE,
                130f,
                0.24f
            )
            hudDirty = true
            return
        }

        val norm = clamp(dx / (effectiveHalfW() + 4f), -1f, 1f)
        val angle = clamp(norm * 0.86f + vessel.tilt * 0.34f, -0.98f, 0.98f)
        val incoming = hypot(orb.vx, orb.vy)
        val spdScale = activeStats().orbSpeedScale
        val speed = if (empoweredPhantom) {
            GameConstants.PERFECT_SPEED * 0.95f * spdScale
        } else {
            clamp(incoming * 1.03f, GameConstants.CUP_MIN_SPEED * spdScale, GameConstants.CUP_MAX_SPEED * spdScale)
        }

        orb.vx = sin(angle) * speed
        orb.vy = -cos(angle) * speed
        orb.y = min(orb.y, vessel.y - 10f)
        orb.spin = (if (orb.vx >= 0f) 1f else -1f) * (6.4f + abs(norm) * 5.2f)
        orb.airChain = 0
        orb.lastCatchCooldown = 0.16f
        orb.squashX = 1.32f
        orb.squashY = 0.72f
        orb.squashAngle = atan2(orb.vy, orb.vx)

        vessel.squash = if (empoweredPhantom) -0.58f else 0.52f
        vessel.flash = if (empoweredPhantom) 0.55f else 0.24f
        addTrauma(if (empoweredPhantom) 0.24f else 0.15f)

        spawnRing(
            orb.x,
            orb.y + 4f,
            10f,
            46f,
            if (orb.isMaster) GameConstants.Palette.goldMid else GameConstants.Palette.emeraldGhost,
            1.7f,
            0.24f,
            false
        )
        val stoneDef = CosmeticsCatalog.getStoneDef(cosmetics.stone)
        spawnBurst(
            orb.x,
            orb.y + 4f,
            if (orb.isMaster) 10 else 7,
            if (orb.isMaster) stoneDef.sparkColors else listOf(GameConstants.Palette.emeraldGlow, GameConstants.Palette.emeraldGhost),
            ParticleShape.DIAMOND,
            195f,
            0.3f
        )
        audio.playCupBounce(combo)
    }

    private fun activateFaydOverflow() {
        vessel.vesselCharge = 0f
        vessel.vesselDisplay = 1f
        vesselReadyChimed = false
        faydTimer = GameConstants.FAYD_DURATION
        hitstop = max(hitstop, 0.055f)
        snapFlash = 0.95f
        vessel.flash = 1.0f
        addTrauma(0.72f)

        val originX = vessel.x
        val originY = vessel.y - 22f
        spawnPhantomOrb(originX - 18f, originY, -0.42f)
        spawnPhantomOrb(originX + 18f, originY, 0.42f)

        spawnRing(originX, originY, 18f, 220f, GameConstants.Palette.goldLight, 3.6f, 0.58f, true)
        spawnRing(originX, originY, 12f, 148f, GameConstants.Palette.emeraldGhost, 2.6f, 0.46f, true)
        spawnBurst(
            originX,
            originY,
            30,
            listOf(
                GameConstants.Palette.goldBright,
                GameConstants.Palette.emeraldGlow,
                GameConstants.Palette.goldMid,
                GameConstants.Palette.emeraldGhost
            ),
            ParticleShape.PETAL,
            420f,
            0.62f
        )
        spawnCallout(
            GameConstants.LOGICAL_W * 0.5f,
            GameConstants.LOGICAL_H * 0.62f,
            "FAYḌ",
            GameConstants.Palette.lapisInk,
            26f,
            "OVERFLOW · ×3 NUQTA"
        )
        audio.playFaydActivate()
        hudDirty = true
    }

    fun activateBowSkill() {
        if (phase != GamePhase.PLAYING || bowSkillCooldown > 0f || modalOpen) return
        val bow = activeBow()
        val st = bow.stats
        bowSkillCooldownMax = st.skillCooldownSec.coerceAtLeast(1f)
        bowSkillCooldown = bowSkillCooldownMax
        vessel.flash = 1.0f
        vessel.squash = -0.82f
        snapFlash = 0.65f
        addTrauma(0.55f)
        hitstop = max(hitstop, 0.035f)
        audio.playPerfectSnap()

        val accent = bow.rimColor
        val glow = bow.liquidTop
        spawnRing(vessel.x, vessel.y, 18f, 168f, glow, 3.2f, 0.48f, true)
        spawnBurst(vessel.x, vessel.y - 10f, 22, listOf(glow, accent, GameConstants.Palette.blazeWhite), ParticleShape.PETAL, 360f, 0.5f)
        spawnCallout(vessel.x, vessel.y - 54f, st.skillNameAr, accent, 15f, bow.nameAr)

        when (st.skillType) {
            BowSkillType.BLAZE_BOOST -> {
                orbs.forEach { it.blazeCharges = max(it.blazeCharges, 3); it.blazeGlow = 1f }
                slashes.add(BrushSlash(vessel.x, vessel.y - 16f, 0f, effectiveHalfW() * 1.4f, 0.34f, 0.34f, true))
            }
            BowSkillType.GOLD_MAGNET -> {
                midasTimer = 6f
                setSkillActive(6f)
                inkDrops.forEach {
                    it.vx = (vessel.x - it.x) * 4.5f
                    it.vy = (vessel.y - it.y) * 4.5f
                }
                spawnInkDrops(GameConstants.LOGICAL_W * 0.5f, GameConstants.ARENA_TOP + 120f, 4)
            }
            BowSkillType.WIDE_ARC -> {
                setSkillActive(4f)
                for (dx in listOf(-46f, 0f, 46f)) {
                    counterSparks.add(CounterSpark(clamp(vessel.x + dx, GameConstants.ARENA_LEFT + 18f, GameConstants.ARENA_RIGHT - 18f), vessel.y - 16f, -1080f, 11f, mutableListOf()))
                }
            }
            BowSkillType.CRIMSON_SLASH -> {
                val targets = tiles.filter { it.kind == TileKind.CRIMSON }.take(2)
                if (targets.isNotEmpty()) {
                    for (t in targets) {
                        val idx = tiles.indexOf(t)
                        if (idx >= 0) destroyTileAt(idx, 5, fromBlast = false)
                    }
                } else {
                    spawnCounterVolley(2)
                }
            }
            BowSkillType.EMERALD_HEAL -> {
                if (lives < GameConstants.MAX_LIVES) {
                    lives += 1
                    spawnCallout(vessel.x, vessel.y - 82f, "+1 حياة", GameConstants.Palette.emeraldGlow, 15f)
                } else {
                    bowShieldCharges = min(2, bowShieldCharges + 1)
                    spawnCallout(vessel.x, vessel.y - 82f, "درع زمردي", GameConstants.Palette.emeraldGlow, 15f)
                }
                pushTilesUpward(48f)
            }
            BowSkillType.LUNAR_ECHO -> {
                spawnPhantomOrb(vessel.x, vessel.y - 26f, -0.35f)
                spawnPhantomOrb(vessel.x, vessel.y - 26f, 0.35f)
                orbs.forEach { it.blazeCharges = max(it.blazeCharges, 2); it.blazeGlow = 1f }
            }
            BowSkillType.MOLTEN_SPLASH -> {
                val lowest = tiles.sortedByDescending { it.y }.take(4)
                for (t in lowest) {
                    val idx = tiles.indexOf(t)
                    if (idx >= 0) destroyTileAt(idx, 4, fromBlast = false)
                }
                spawnCounterVolley(2)
            }
            BowSkillType.FROST_SLOW -> {
                frostSlowTimer = 6.5f
                setSkillActive(6.5f)
                pushTilesUpward(36f)
                spawnRing(GameConstants.LOGICAL_W * 0.5f, GameConstants.LOGICAL_H * 0.35f, 30f, 260f, Color.parseColor("#88E5FF"), 2.8f, 0.56f, true)
            }
            BowSkillType.AMETHYST_SPLIT -> {
                val m = orbs.firstOrNull { it.isMaster }
                val ox = m?.x ?: vessel.x
                val oy = m?.y ?: (vessel.y - 24f)
                for (ang in listOf(-0.55f, 0f, 0.55f)) {
                    spawnPhantomOrb(ox, oy, ang)
                }
            }
            BowSkillType.SANDSTORM_PUSH -> {
                pushTilesUpward(118f)
                cinderDrips.clear()
                damageRandomTiles(3, 1)
                spawnRing(GameConstants.LOGICAL_W * 0.5f, GameConstants.DANGER_LINE_Y - 40f, 24f, 240f, Color.parseColor("#F4BA54"), 3.0f, 0.5f, true)
            }
            BowSkillType.ASTRO_LOCK -> {
                astroLockTimer = 6.5f
                setSkillActive(6.5f)
                orbs.forEach { it.blazeCharges = max(it.blazeCharges, 2); it.blazeGlow = 1f }
                spawnCounterVolley(3)
            }
            BowSkillType.CYBER_CHAIN -> {
                val targets = tiles.filter { it.kind != TileKind.CRIMSON }.sortedByDescending { it.y }.take(5)
                for (t in targets) {
                    val idx = tiles.indexOf(t)
                    if (idx >= 0) {
                        spawnRing(t.x, t.y, 8f, 66f, Color.parseColor("#38F8FF"), 2.4f, 0.34f, true)
                        destroyTileAt(idx, 6, fromBlast = false)
                    }
                }
            }
            BowSkillType.JADE_SHIELD -> {
                bowShieldCharges = min(3, bowShieldCharges + 2)
                pushTilesUpward(64f)
                cinderDrips.clear()
            }
            BowSkillType.BLOOD_FRENZY -> {
                frenzyDamageBonus = 2
                setSkillActive(6f)
                orbs.forEach { it.blazeCharges = max(it.blazeCharges, 4); it.blazeGlow = 1f }
                damageRandomTiles(4, 2)
            }
            BowSkillType.NEBULA_GRAVITY -> {
                nebulaGravityTimer = 6.5f
                setSkillActive(6.5f)
                val cx = GameConstants.LOGICAL_W * 0.5f
                tiles.forEach { it.baseX += (cx - it.baseX) * 0.25f }
                damageRandomTiles(4, 2)
                spawnRing(cx, GameConstants.LOGICAL_H * 0.32f, 20f, 220f, Color.parseColor("#C792FF"), 3.2f, 0.52f, true)
            }
            BowSkillType.ABYSS_PULL -> {
                val targets = tiles.sortedByDescending { it.y }.take(6)
                for (t in targets) {
                    val idx = tiles.indexOf(t)
                    if (idx >= 0) {
                        spawnRing(t.x, t.y, 10f, 70f, Color.parseColor("#2BE0E8"), 2.6f, 0.38f, true)
                        destroyTileAt(idx, 7, fromBlast = false)
                    }
                }
                cinderDrips.clear()
            }
            BowSkillType.PHOENIX_REBIRTH -> {
                bowShieldCharges = min(3, bowShieldCharges + 1)
                if (lives < GameConstants.MAX_LIVES) lives += 1
                orbs.forEach { it.blazeCharges = max(it.blazeCharges, 4); it.blazeGlow = 1f }
                damageRandomTiles(5, 2)
                pushTilesUpward(72f)
            }
            BowSkillType.PHARAOH_MIDAS -> {
                midasTimer = 8f
                setSkillActive(8f)
                val bonusGold = 25 + wave * 3
                val updated = storage.addWalletPoints(bonusGold)
                walletPoints = updated.points
                unlimitedPoints = updated.unlimitedPoints
                runPointsEarned += bonusGold
                callbacks.onShopChanged(updated)
                spawnCallout(vessel.x, vessel.y - 84f, "+$bonusGold ◆", GameConstants.Palette.goldBright, 16f)
                spawnInkDrops(GameConstants.LOGICAL_W * 0.5f, GameConstants.ARENA_TOP + 130f, 6)
                damageRandomTiles(3, 2)
            }
            BowSkillType.VOID_PIERCE -> {
                voidPierceTimer = 7f
                setSkillActive(7f)
                orbs.forEach { it.blazeCharges = max(it.blazeCharges, 5); it.blazeGlow = 1f }
                val crimson = tiles.filter { it.kind == TileKind.CRIMSON }.take(3)
                for (t in crimson) {
                    val idx = tiles.indexOf(t)
                    if (idx >= 0) destroyTileAt(idx, 8, fromBlast = false)
                }
                spawnCounterVolley(3)
            }
            BowSkillType.TEMPEST_LIGHTNING -> {
                val targets = tiles.sortedBy { abs(it.x - vessel.x) }.take(7)
                for (t in targets) {
                    val idx = tiles.indexOf(t)
                    if (idx >= 0) {
                        slashes.add(BrushSlash(t.x, t.y, 1.45f, 80f, 0.28f, 0.28f, true))
                        destroyTileAt(idx, 8, fromBlast = false)
                    }
                }
                cinderDrips.clear()
            }
            BowSkillType.PRISM_SUPER -> {
                frenzyDamageBonus = 2
                setSkillActive(5f)
                gainVesselCharge(1.0f)
                activateFaydOverflow()
                for (ang in listOf(-0.6f, -0.25f, 0.25f, 0.6f)) {
                    spawnPhantomOrb(vessel.x, vessel.y - 24f, ang)
                }
            }
            BowSkillType.HALO_AEGIS -> {
                bowShieldCharges = min(4, bowShieldCharges + 2)
                cinderDrips.clear()
                pushTilesUpward(110f)
                if (lives < GameConstants.MAX_LIVES) lives += 1
                orbs.forEach { it.blazeCharges = max(it.blazeCharges, 3); it.blazeGlow = 1f }
                damageRandomTiles(4, 2)
            }
            BowSkillType.CHRONO_FREEZE -> {
                chronoFreezeTimer = 7f
                frostSlowTimer = 7f
                frenzyDamageBonus = 2
                setSkillActive(7f)
                cinderDrips.clear()
                orbs.forEach { it.blazeCharges = max(it.blazeCharges, 5); it.blazeGlow = 1f }
                spawnRing(GameConstants.LOGICAL_W * 0.5f, GameConstants.LOGICAL_H * 0.36f, 28f, 280f, Color.parseColor("#FFE48C"), 3.6f, 0.6f, true)
                damageRandomTiles(5, 3)
            }
        }
        hudDirty = true
        emitHud(force = true)
    }

    private fun setSkillActive(duration: Float) {
        bowSkillActiveDuration = duration
        bowSkillActiveTimer = duration
    }

    private fun spawnCounterVolley(count: Int) {
        val spacing = if (count <= 1) 0f else 110f / (count - 1)
        val start = if (count <= 1) 0f else -55f
        for (i in 0 until count) {
            counterSparks.add(
                CounterSpark(
                    x = clamp(vessel.x + start + i * spacing, GameConstants.ARENA_LEFT + 18f, GameConstants.ARENA_RIGHT - 18f),
                    y = vessel.y - 14f,
                    vy = -1140f,
                    radius = 11f,
                    trail = mutableListOf()
                )
            )
        }
    }

    private fun damageRandomTiles(count: Int, dmg: Int) {
        val candidates = tiles.filter { it.kind != TileKind.CRIMSON }.shuffled().take(count)
        for (t in candidates) {
            val idx = tiles.indexOf(t)
            if (idx < 0) continue
            if (t.hp <= dmg) {
                destroyTileAt(idx, 5, fromBlast = false)
            } else {
                t.hp -= dmg
                t.hitFlash = 1.0f
                t.scale = 1.22f
                spawnBurst(t.x, t.y, 8, listOf(GameConstants.Palette.goldBright, GameConstants.Palette.blazeWhite), ParticleShape.SPARK, 220f, 0.3f)
            }
        }
    }

    private fun tryParryCinderDrips() {
        val v = vessel
        val reach = effectiveHalfW() + 20f * activeStats().parryWindowScale
        for (i in cinderDrips.indices.reversed()) {
            val c = cinderDrips[i]
            if (abs(c.x - v.x) <= reach && abs(c.y - (v.y - 6f)) <= 54f * activeStats().parryWindowScale) {
                cinderDrips.removeAt(i)
                counterSparks.add(
                    CounterSpark(
                        x = c.x,
                        y = c.y - 8f,
                        vy = -1160f,
                        radius = 10f,
                        trail = mutableListOf(c.x to c.y)
                    )
                )
                val bonus = 220 * combo
                addScore(bonus)
                gainVesselCharge(GameConstants.FAYD_PARRY_DRIP_GAIN)
                vessel.flash = 0.82f
                addTrauma(0.4f)
                hitstop = max(hitstop, 0.032f)
                spawnRing(c.x, c.y, 10f, 74f, GameConstants.Palette.goldBright, 2.6f, 0.3f, true)
                spawnBurst(
                    c.x,
                    c.y,
                    16,
                    listOf(GameConstants.Palette.blazeWhite, GameConstants.Palette.goldLight, GameConstants.Palette.crimsonBright),
                    ParticleShape.SPARK,
                    320f,
                    0.36f
                )
                spawnCallout(c.x, c.y - 26f, "PARRY", GameConstants.Palette.blazeFlame, 16f, "+$bonus")
                audio.playDripParry()
            }
        }
    }

    private fun gainVesselCharge(amount: Float) {
        if (faydTimer > 0f) return
        val scaled = amount * activeStats().chargeGainScale
        vessel.vesselCharge = clamp(vessel.vesselCharge + scaled, 0f, 1f)
        if (vessel.vesselCharge >= 0.999f && !vesselReadyChimed) {
            vesselReadyChimed = true
            audio.playVesselReady()
            spawnRing(vessel.x, vessel.y, 26f, 98f, GameConstants.Palette.goldBright, 2.2f, 0.44f, true)
            spawnCallout(
                vessel.x,
                vessel.y - 48f,
                "VESSEL FULL",
                GameConstants.Palette.goldDeep,
                13f,
                if (isTouch) "TAP TO OVERFLOW" else "SNAP TO OVERFLOW"
            )
            hudDirty = true
        }
    }

    private fun addScore(points: Int) {
        score += points
        if (score > bestScore) bestScore = score
        hudDirty = true
    }

    private fun addTrauma(amount: Float) {
        trauma = clamp(trauma + amount, 0f, 1f)
    }

    // ----- Main simulation update -----

    private fun update(dt: Float) {
        time += dt
        updateAmbientMotes(dt)

        if (trauma > 0f) {
            trauma = max(0f, trauma - dt * 2.35f)
            val power = trauma * trauma * 13.5f
            shakeX = (Random.nextFloat() * 2f - 1f) * power
            shakeY = (Random.nextFloat() * 2f - 1f) * power
        } else {
            shakeX = 0f
            shakeY = 0f
        }

        if (snapFlash > 0f) snapFlash = max(0f, snapFlash - dt * 3.1f)
        if (hurtVignette > 0f) hurtVignette = max(0f, hurtVignette - dt * 2.1f)

        if (phase == GamePhase.START) {
            vessel.vesselWavePhase += dt * 2.6f
            val master = orbs.firstOrNull()
            if (master != null) {
                master.x = vessel.x
                master.y = dockedOrbY()
            }
            updateEffects(dt)
            return
        }

        if (phase == GamePhase.PAUSED) return

        if (phase == GamePhase.GAMEOVER) {
            updateEffects(dt * 0.72f)
            return
        }

        if (hitstop > 0f) {
            hitstop = max(0f, hitstop - dt)
            updateEffects(dt * 0.22f)
            return
        }

        waveTime += dt
        if (waveBannerAlpha > 0f) {
            waveBannerAlpha = max(0f, waveBannerAlpha - dt * 0.62f)
        }

        if (faydTimer > 0f) {
            faydTimer = max(0f, faydTimer - dt)
            vessel.vesselDisplay = faydTimer / GameConstants.FAYD_DURATION
            if (faydTimer == 0f) {
                for (i in orbs.indices.reversed()) {
                    if (!orbs[i].isMaster) {
                        val p = orbs[i]
                        spawnBurst(
                            p.x,
                            p.y,
                            12,
                            listOf(GameConstants.Palette.emeraldGlow, GameConstants.Palette.emeraldGhost),
                            ParticleShape.PETAL,
                            180f,
                            0.42f
                        )
                        orbs.removeAt(i)
                    }
                }
                hudDirty = true
            }
        }

        if (bowSkillCooldown > 0f) {
            bowSkillCooldown = max(0f, bowSkillCooldown - dt)
            hudDirty = true
        }
        if (bowSkillActiveTimer > 0f) {
            bowSkillActiveTimer = max(0f, bowSkillActiveTimer - dt)
            if (bowSkillActiveTimer == 0f) {
                frenzyDamageBonus = 0
                bowSkillActiveDuration = 0f
            }
            hudDirty = true
        }
        if (chronoFreezeTimer > 0f) chronoFreezeTimer = max(0f, chronoFreezeTimer - dt)
        if (frostSlowTimer > 0f) frostSlowTimer = max(0f, frostSlowTimer - dt)
        if (voidPierceTimer > 0f) voidPierceTimer = max(0f, voidPierceTimer - dt)
        if (midasTimer > 0f) midasTimer = max(0f, midasTimer - dt)
        if (astroLockTimer > 0f) astroLockTimer = max(0f, astroLockTimer - dt)
        if (nebulaGravityTimer > 0f) nebulaGravityTimer = max(0f, nebulaGravityTimer - dt)

        updateVessel(dt)
        updateTiles(dt)
        updateOrbs(dt)
        updateInkDrops(dt)
        updateCinderDrips(dt)
        updateCounterSparks(dt)
        updateEffects(dt)
        checkWaveClear(dt)

        if (hudDirty || faydTimer > 0f || bowSkillCooldown > 0f || bowSkillActiveTimer > 0f || time - lastHudPushTime > 0.14f) {
            emitHud(force = false)
        }
    }

    private fun updateAmbientMotes(dt: Float) {
        for (i in motes.indices) {
            val m = motes[i]
            m.x += m.vx * dt
            m.y += m.vy * dt
            if (m.y < -0.02f) {
                m.y = 1.02f
                m.x = Random.nextFloat()
            }
            if (m.x < -0.02f) m.x = 1.02f
            if (m.x > 1.02f) m.x = -0.02f
        }
    }

    private fun updateVessel(dt: Float) {
        val v = vessel

        if (v.startBlend > 0f) {
            v.startBlend = if (v.startBlend < 0.004f) 0f else v.startBlend * exp(-10.5f * dt)
            v.y = GameConstants.CRESCENT_Y + (HERO_Y - GameConstants.CRESCENT_Y) * v.startBlend
        } else {
            v.y = GameConstants.CRESCENT_Y
        }

        val prevX = v.x
        if (!usePointerMode) {
            val dir = (if (rightHeld) 1 else 0) - (if (leftHeld) 1 else 0)
            if (dir != 0) {
                val reversing = dir * v.vx < 0f
                v.vx += dir * GameConstants.CRESCENT_ACCEL * (if (reversing) 1.85f else 1f) * dt
                v.vx = clamp(v.vx, -GameConstants.CRESCENT_MAX_SPEED, GameConstants.CRESCENT_MAX_SPEED)
            } else {
                val decel = GameConstants.CRESCENT_FRICTION * dt
                if (abs(v.vx) <= decel) v.vx = 0f else v.vx -= sign(v.vx) * decel
            }
            v.x += (v.vx + v.lungeBoost) * dt
        } else if (pointerHasTarget) {
            val follow = 1f - exp(-32f * dt)
            v.x += (pointerTargetX - v.x) * follow
            v.vx = (v.x - prevX) / max(dt, 0.001f)
        }

        if (v.x < GameConstants.CRESCENT_MIN_X) {
            v.x = GameConstants.CRESCENT_MIN_X
            if (v.vx < 0f) v.vx = 0f
        } else if (v.x > GameConstants.CRESCENT_MAX_X) {
            v.x = GameConstants.CRESCENT_MAX_X
            if (v.vx > 0f) v.vx = 0f
        }

        v.lungeBoost *= exp(-15f * dt)
        if (abs(v.lungeBoost) < 4f) v.lungeBoost = 0f

        val targetTilt = clamp(v.vx / GameConstants.CRESCENT_MAX_SPEED, -1f, 1f) * 0.21f
        v.tilt += (targetTilt - v.tilt) * (1f - exp(-18f * dt))
        v.squash *= exp(-13.5f * dt)
        if (abs(v.squash) < 0.005f) v.squash = 0f

        if (v.snapTimer > 0f) v.snapTimer = max(0f, v.snapTimer - dt)
        if (v.snapActiveWindow > 0f) {
            v.snapActiveWindow = max(0f, v.snapActiveWindow - dt)
            tryParryCinderDrips()
        }
        if (v.snapBufferTimer > 0f) v.snapBufferTimer = max(0f, v.snapBufferTimer - dt)
        if (v.snapCooldown > 0f) v.snapCooldown = max(0f, v.snapCooldown - dt)
        if (v.flash > 0f) v.flash = max(0f, v.flash - dt * 4.4f)
        if (v.hurtFlash > 0f) v.hurtFlash = max(0f, v.hurtFlash - dt * 3.6f)

        v.vesselWavePhase += dt * (3.6f + min(3.5f, abs(v.vx) * 0.006f))
        if (faydTimer <= 0f) {
            v.vesselDisplay += (v.vesselCharge - v.vesselDisplay) * (1f - exp(-10f * dt))
        }

        val sway = if (wave == 1 && score == 0) sin(time * 1.45f) * 0.065f else sin(time * 1.7f) * 0.14f
        val steerBias = clamp(v.vx / GameConstants.CRESCENT_MAX_SPEED, -1f, 1f) * 0.56f
        val targetAngle = clamp(sway + steerBias, -0.74f, 0.74f)
        launchAngle += (targetAngle - launchAngle) * (1f - exp(-12f * dt))

        val master = orbs.firstOrNull { it.isMaster && !it.docked && it.cradledTimer <= 0f }
        var prox = 0f
        if (master != null && master.vy > 80f) {
            val dy = v.y - master.y
            val dx = abs(master.x - v.x)
            val halfW = effectiveHalfW()
            if (dy > -12f && dy < 175f && dx < halfW + 76f) {
                val yScore = 1f - clamp(dy / 175f, 0f, 1f)
                val xScore = 1f - clamp((dx - halfW * 0.65f) / 76f, 0f, 1f)
                prox = yScore * xScore
            }
        }
        v.parryProximity += (prox - v.parryProximity) * (1f - exp(-22f * dt))
    }

    private fun updateTiles(dt: Float) {
        val baseDescent = if (waveClearTimer > 0f) 0f else WaveBuilder.getWaveDescentSpeed(wave)
        val timeScale = when {
            chronoFreezeTimer > 0f -> 0f
            frostSlowTimer > 0f -> 0.42f
            nebulaGravityTimer > 0f -> 0.62f
            else -> 1f
        }
        val descent = baseDescent * timeScale
        val (swayAmp, swaySpeed) = WaveBuilder.getWaveSwayParams(wave)
        val anyActiveOrb = orbs.any { !it.docked && it.cradledTimer <= 0f }
        val effectiveDescent = if (wave == 1 && score == 0 && !anyActiveOrb) 0f else descent

        var maxBottomY = GameConstants.ARENA_TOP
        var breached = false
        val canDropCinder = wave >= 3 && anyActiveOrb && cinderDrips.size < 2

        for (i in tiles.indices) {
            val t = tiles[i]
            if (t.spawnDelay > 0f) {
                t.spawnDelay = max(0f, t.spawnDelay - dt)
                continue
            }
            t.scale += (1f - t.scale) * (1f - exp(-14f * dt))
            t.enteringOffset *= exp(-11f * dt)
            if (abs(t.enteringOffset) < 0.25f) t.enteringOffset = 0f

            t.y += effectiveDescent * dt
            val waveOffset = sin(waveTime * swaySpeed) * swayAmp
            t.x = clamp(
                t.baseX + waveOffset,
                GameConstants.ARENA_LEFT + t.radius + 8f,
                GameConstants.ARENA_RIGHT - t.radius - 8f
            )
            t.angle += t.spinSpeed * dt
            if (t.hitFlash > 0f) t.hitFlash = max(0f, t.hitFlash - dt * 6.5f)

            val bottom = t.y + t.radius * 0.85f
            if (t.kind != TileKind.CRIMSON && bottom > maxBottomY) {
                maxBottomY = bottom
            }
            if (bottom >= GameConstants.DANGER_LINE_Y) {
                breached = true
            }

            if (t.kind == TileKind.CRIMSON) {
                if (t.telegraph > 0f) {
                    t.telegraph += dt / 1.08f
                    if (t.telegraph >= 1f) {
                        t.telegraph = 0f
                        val interval = max(4.6f, 8.6f - wave * 0.4f)
                        t.dripTimer = interval * randRange(0.82f, 1.25f)
                        cinderDrips.add(
                            CinderDrip(
                                x = t.x,
                                y = t.y + t.radius + 7f,
                                vy = min(340f, 225f + wave * 13f),
                                radius = 6.5f,
                                phase = Random.nextFloat() * (PI * 2.0).toFloat()
                            )
                        )
                        spawnBurst(
                            t.x,
                            t.y + t.radius + 5f,
                            5,
                            listOf(GameConstants.Palette.crimsonBright, Color.parseColor("#FFBE8A")),
                            ParticleShape.CIRCLE,
                            90f,
                            0.22f
                        )
                    }
                } else if (canDropCinder) {
                    t.dripTimer -= dt
                    if (t.dripTimer <= 0f && t.y < GameConstants.DANGER_LINE_Y - 120f) {
                        t.telegraph = 0.01f
                    }
                }
            }
        }

        val nextDanger = clamp((maxBottomY - (GameConstants.DANGER_LINE_Y - 150f)) / 150f, 0f, 1f)
        dangerLevel += (nextDanger - dangerLevel) * (1f - exp(-8f * dt))

        if (breached) {
            handleMarginBreach()
        }
    }

    private fun updateOrbs(dt: Float) {
        val v = vessel

        for (i in orbs.indices.reversed()) {
            if (i >= orbs.size) continue
            val orb = orbs[i]

            if (orb.docked) {
                orb.x = v.x
                orb.y = dockedOrbY()
                continue
            }

            if (orb.cradledTimer > 0f) {
                orb.cradledTimer += dt
                orb.x = v.x
                orb.y = dockedOrbY()
                if (orb.cradledTimer >= GameConstants.CRADLE_MAX_DURATION || !downHeld) {
                    launchMasterOrb(orb, 1.07f, charged = true)
                }
                continue
            }

            if (orb.lastCatchCooldown > 0f) orb.lastCatchCooldown = max(0f, orb.lastCatchCooldown - dt)
            if (orb.invulnTimer > 0f) {
                orb.invulnTimer = max(0f, orb.invulnTimer - dt)
                if (orb.invulnTimer == 0f) orb.invulnTileId = -1
            }

            val targetGlow = if (orb.blazeCharges > 0) 1f else 0f
            orb.blazeGlow += (targetGlow - orb.blazeGlow) * (1f - exp(-12f * dt))

            val speed = hypot(orb.vx, orb.vy)
            val steps = ceil((speed * dt) / (orb.radius * 0.46f)).toInt().coerceIn(1, 5)
            val subDt = dt / steps

            for (s in 0 until steps) {
                orb.vy += GameConstants.GRAVITY * subDt

                val curSpd = hypot(orb.vx, orb.vy)
                if (curSpd > GameConstants.MAX_ORB_SPEED) {
                    val ratio = GameConstants.MAX_ORB_SPEED / curSpd
                    orb.vx *= ratio
                    orb.vy *= ratio
                }

                orb.x += orb.vx * subDt
                orb.y += orb.vy * subDt

                val minX = GameConstants.ARENA_LEFT + orb.radius
                val maxX = GameConstants.ARENA_RIGHT - orb.radius
                if (orb.x < minX) {
                    orb.x = minX
                    orb.vx = abs(orb.vx) * 0.985f
                    onWallBounce(orb, minX, orb.y)
                } else if (orb.x > maxX) {
                    orb.x = maxX
                    orb.vx = -abs(orb.vx) * 0.985f
                    onWallBounce(orb, maxX, orb.y)
                }

                val minY = GameConstants.ARENA_TOP + orb.radius
                if (orb.y < minY) {
                    orb.y = minY
                    orb.vy = max(150f, abs(orb.vy) * 0.68f)
                    onWallBounce(orb, orb.x, minY)
                }

                if (astroLockTimer > 0f && orb.vy > 0f && orb.y > GameConstants.LOGICAL_H * 0.48f) {
                    val pull = (v.x - orb.x) * 2.2f
                    orb.vx += pull * subDt
                }

                if (orb.vy > 0f && orb.lastCatchCooldown <= 0f) {
                    val dx = orb.x - v.x
                    val halfW = effectiveHalfW()
                    val maxReach = halfW + orb.radius * 0.92f
                    if (abs(dx) <= maxReach) {
                        val norm = clamp(dx / halfW, -1f, 1f)
                        val pocketY = v.y - 8f + norm * norm * (GameConstants.CRESCENT_DEPTH * 0.56f)
                        val snapReady = v.snapBufferTimer > 0f || v.snapActiveWindow > 0f
                        val upperPad = if (snapReady) 34f * activeStats().parryWindowScale else 13f
                        if (orb.y >= pocketY - upperPad && orb.y <= pocketY + 26f) {
                            if (orb.isMaster && snapReady) {
                                executePerfectSnap(orb, dx)
                            } else {
                                executeCupBounce(orb, dx, !orb.isMaster && snapReady)
                            }
                            break
                        }
                    }
                }

                collideOrbWithTiles(orb)
            }

            orb.angle += orb.spin * dt
            val postSpd = hypot(orb.vx, orb.vy)
            val targetStretch = 1f + clamp((postSpd - 420f) / 1450f, 0f, 0.28f)
            orb.squashX += (targetStretch - orb.squashX) * (1f - exp(-16f * dt))
            orb.squashY += (1f / targetStretch - orb.squashY) * (1f - exp(-16f * dt))
            orb.squashAngle = atan2(orb.vy, orb.vx)

            orb.trail.add(TrailSample(orb.x, orb.y, orb.blazeCharges > 0))
            if (orb.trail.size > GameConstants.TRAIL_LENGTH) {
                orb.trail.removeAt(0)
            }

            if (orb.blazeCharges > 0 && Random.nextFloat() < 0.72f) {
                spawnParticle(
                    Particle(
                        x = orb.x + randRange(-5f, 5f),
                        y = orb.y + randRange(-5f, 5f),
                        vx = -orb.vx * 0.08f + randRange(-45f, 45f),
                        vy = -orb.vy * 0.08f + randRange(-45f, 45f),
                        size = randRange(2.4f, 4.4f),
                        endSize = 0.2f,
                        colorInt = if (Random.nextFloat() > 0.45f) GameConstants.Palette.goldBright else GameConstants.Palette.blazeFlame,
                        alpha = 0.85f,
                        life = 0.28f,
                        maxLife = 0.28f,
                        drag = 3.4f,
                        gravity = -40f,
                        angle = Random.nextFloat() * PI.toFloat(),
                        spin = randRange(-8f, 8f),
                        shape = ParticleShape.DIAMOND
                    )
                )
            }

            if (orb.y - orb.radius > GameConstants.LOGICAL_H + 22f) {
                if (orb.isMaster) {
                    handleMasterOrbMissed(orb.x)
                    return
                } else {
                    orbs.removeAt(i)
                }
            }
        }
    }

    private fun onWallBounce(orb: NuqtaOrb, wx: Float, wy: Float) {
        orb.squashX = 0.74f
        orb.squashY = 1.28f
        val spd = hypot(orb.vx, orb.vy)
        audio.playWallTap(spd / GameConstants.MAX_ORB_SPEED)
        spawnBurst(
            wx,
            wy,
            4,
            listOf(GameConstants.Palette.goldLight, GameConstants.Palette.vellumBright),
            ParticleShape.CIRCLE,
            110f,
            0.2f
        )
    }

    private fun collideOrbWithTiles(orb: NuqtaOrb) {
        val blazeBonus = if (orb.blazeCharges > 0) 4.5f else 1.0f

        var i = tiles.size - 1
        while (i >= 0) {
            if (i >= tiles.size) {
                i--
                continue
            }
            val t = tiles[i]
            if (t.scale < 0.45f || (orb.invulnTileId == t.id && orb.invulnTimer > 0f)) {
                i--
                continue
            }

            val ty = t.y + t.enteringOffset
            val dx = orb.x - t.x
            val dy = orb.y - ty
            val hitDist = orb.radius + t.radius + blazeBonus
            val distSq = dx * dx + dy * dy
            if (distSq > hitDist * hitDist) {
                i--
                continue
            }

            val dist = kotlin.math.sqrt(distSq).let { if (it == 0f) 1f else it }
            val nx = dx / dist
            val ny = dy / dist
            val isBlaze = orb.blazeCharges > 0

            val canPierceCrimson = isBlaze || voidPierceTimer > 0f || activeStats().skillType == BowSkillType.CRIMSON_SLASH
            if (t.kind == TileKind.CRIMSON && !canPierceCrimson) {
                orb.x = t.x + nx * (hitDist + 1.5f)
                orb.y = ty + ny * (hitDist + 1.5f)
                val spd = clamp(hypot(orb.vx, orb.vy) * 1.04f, 520f, 880f)
                val dot = orb.vx * nx + orb.vy * ny
                orb.vx = orb.vx - 2f * dot * nx
                orb.vy = orb.vy - 2f * dot * ny
                val post = hypot(orb.vx, orb.vy).let { if (it == 0f) 1f else it }
                orb.vx = (orb.vx / post) * spd
                orb.vy = (orb.vy / post) * spd
                if (abs(orb.vy) < 160f) orb.vy = if (ny >= 0f) 220f else -220f
                orb.invulnTileId = t.id
                orb.invulnTimer = 0.08f
                orb.squashX = 0.68f
                orb.squashY = 1.38f
                t.hitFlash = 0.9f
                addTrauma(0.2f)
                spawnBurst(
                    t.x + nx * t.radius,
                    ty + ny * t.radius,
                    9,
                    listOf(GameConstants.Palette.crimsonBright, Color.parseColor("#FFD0B0"), Color.parseColor("#4A0E12")),
                    ParticleShape.SPARK,
                    260f,
                    0.26f
                )
                audio.playTileHit(orb.airChain, TileKind.CRIMSON, false)
                return
            }

            val damage = activeStats().damage + frenzyDamageBonus + if (isBlaze) 1 else 0
            val destroyed = t.hp <= damage
            orb.airChain += 1

            if (isBlaze) {
                orb.blazeCharges = max(0, orb.blazeCharges - 1)
                orb.invulnTileId = t.id
                orb.invulnTimer = 0.09f
                orb.vy = min(orb.vy, -360f)
            } else {
                orb.x = t.x + nx * (hitDist + 0.8f)
                orb.y = ty + ny * (hitDist + 0.8f)
                val curSpd = hypot(orb.vx, orb.vy)
                val dot = orb.vx * nx + orb.vy * ny
                orb.vx = orb.vx - 2f * dot * nx + randRange(-20f, 20f)
                orb.vy = orb.vy - 2f * dot * ny
                if (ny < -0.25f && orb.vy > -380f) {
                    orb.vy = -440f
                }
                val newSpd = hypot(orb.vx, orb.vy).let { if (it == 0f) 1f else it }
                val desiredSpd = clamp(curSpd * 0.97f, 460f, 890f)
                orb.vx = (orb.vx / newSpd) * desiredSpd
                orb.vy = (orb.vy / newSpd) * desiredSpd
                orb.spin = (if (orb.vx >= 0f) 1f else -1f) * clamp(5.5f + orb.airChain * 1.1f, 5.5f, 13f)
                orb.squashX = 0.68f
                orb.squashY = 1.38f
                orb.invulnTileId = t.id
                orb.invulnTimer = 0.06f
            }

            if (orb.airChain >= 2 && orb.airChain % 2 == 0) {
                combo += 1
                if (combo > maxCombo) maxCombo = combo
            }

            if (destroyed) {
                destroyTileAt(i, orb.airChain, fromBlast = false)
            } else {
                t.hp -= damage
                t.hitFlash = 1.0f
                t.scale = 1.18f
                val pts = 60 * combo
                addScore(pts)
                addTrauma(0.18f)
                spawnBurst(
                    t.x,
                    ty,
                    10,
                    listOf(GameConstants.Palette.jadeBright, GameConstants.Palette.goldBright, Color.parseColor("#D2FFF7")),
                    ParticleShape.SHARD,
                    240f,
                    0.34f
                )
                spawnCallout(t.x, ty - 16f, "+$pts", GameConstants.Palette.jadeDeep, 12f)
                audio.playTileHit(orb.airChain, t.kind, false)
            }

            if (!isBlaze) return
            i--
        }
    }

    private fun destroyTileAt(index: Int, chain: Int, fromBlast: Boolean) {
        if (index !in tiles.indices) return
        val t = tiles.removeAt(index)

        val ty = t.y + t.enteringOffset
        val basePts = when (t.kind) {
            TileKind.CRIMSON -> 260
            TileKind.JADE -> 200
            TileKind.SHAMSA -> 180
            TileKind.INK -> 100
        }
        val mult = combo + floor(max(0, chain - 1) * 0.5f).toInt()
        val pts = basePts * mult
        addScore(pts)
        gainVesselCharge(if (t.kind == TileKind.SHAMSA) GameConstants.FAYD_TILE_GAIN * 2.1f else GameConstants.FAYD_TILE_GAIN)

        val stainColor = when (t.kind) {
            TileKind.INK -> Color.parseColor("#1A3863")
            TileKind.SHAMSA -> Color.parseColor("#D49422")
            TileKind.JADE -> Color.parseColor("#177B72")
            TileKind.CRIMSON -> Color.parseColor("#B12626")
        }
        spawnInkStain(t.x, ty, stainColor, if (t.kind == TileKind.SHAMSA) 28f else 20f)

        if (t.kind == TileKind.SHAMSA) {
            spawnRing(t.x, ty, 16f, 124f, GameConstants.Palette.goldMid, 3.2f, 0.44f, true)
            spawnRing(t.x, ty, 8f, 92f, GameConstants.Palette.goldBright, 2.2f, 0.34f, false)
            spawnBurst(
                t.x,
                ty,
                24,
                listOf(GameConstants.Palette.goldBright, GameConstants.Palette.goldLight, GameConstants.Palette.lapisInk, Color.parseColor("#FFF4CA")),
                ParticleShape.PETAL,
                360f,
                0.54f
            )
            hitstop = max(hitstop, 0.025f)
            addTrauma(0.46f)
            spawnInkDrops(t.x, ty, 3)
            spawnCallout(t.x, ty - 14f, "+$pts", GameConstants.Palette.goldDeep, 16f, "SHAMSA")
            audio.playTileHit(chain, TileKind.SHAMSA, true)

            val blastR = 112f
            val blastTargets = tiles.filter { hypot(it.x - t.x, it.y - t.y) <= blastR }
            for (target in blastTargets) {
                val idx = tiles.indexOf(target)
                if (idx == -1) continue
                if (target.kind == TileKind.JADE && target.hp > 1) {
                    target.hp = 1
                    target.hitFlash = 1f
                    target.scale = 1.22f
                    spawnBurst(
                        target.x,
                        target.y,
                        10,
                        listOf(GameConstants.Palette.jadeBright, GameConstants.Palette.goldBright),
                        ParticleShape.SHARD,
                        220f,
                        0.32f
                    )
                } else {
                    destroyTileAt(idx, chain + 1, fromBlast = true)
                }
            }
            return
        }

        when (t.kind) {
            TileKind.JADE -> {
                spawnRing(t.x, ty, 12f, 64f, GameConstants.Palette.jadeBright, 2.3f, 0.32f, true)
                spawnBurst(
                    t.x,
                    ty,
                    18,
                    listOf(GameConstants.Palette.jadeBright, GameConstants.Palette.jadeMid, GameConstants.Palette.goldBright, Color.parseColor("#D8FFF8")),
                    ParticleShape.SHARD,
                    300f,
                    0.46f
                )
                addTrauma(0.28f)
                spawnInkDrops(t.x, ty, 3)
                spawnCallout(t.x, ty - 12f, "+$pts", GameConstants.Palette.jadeDeep, 15f)
            }
            TileKind.CRIMSON -> {
                spawnRing(t.x, ty, 12f, 82f, GameConstants.Palette.crimsonBright, 2.8f, 0.36f, true)
                spawnBurst(
                    t.x,
                    ty,
                    22,
                    listOf(GameConstants.Palette.crimsonBright, GameConstants.Palette.crimsonDeep, GameConstants.Palette.goldBright, Color.parseColor("#FFD2A6")),
                    ParticleShape.SHARD,
                    360f,
                    0.5f
                )
                hitstop = max(hitstop, 0.032f)
                addTrauma(0.5f)
                spawnInkDrops(t.x, ty, 3)
                spawnCallout(t.x, ty - 14f, "+$pts", GameConstants.Palette.crimsonMid, 16f, if (fromBlast) null else "CLEAVED!")
            }
            TileKind.INK -> {
                spawnRing(t.x, ty, 10f, 52f, GameConstants.Palette.lapisTile, 1.9f, 0.28f, false)
                spawnBurst(
                    t.x,
                    ty,
                    13,
                    listOf(GameConstants.Palette.lapisTile, Color.parseColor("#2E5B99"), GameConstants.Palette.goldLight, GameConstants.Palette.lapisInk),
                    ParticleShape.PETAL,
                    250f,
                    0.4f
                )
                addTrauma(0.18f)
                spawnInkDrops(t.x, ty, if (chain >= 3) 2 else 1)
                spawnCallout(t.x, ty - 10f, "+$pts", GameConstants.Palette.lapisInk, if (chain >= 4) 15f else 13f)
            }
            else -> Unit
        }

        if (!fromBlast && activeStats().skillType == BowSkillType.MOLTEN_SPLASH) {
            val splashTargets = tiles.filter { it.kind != TileKind.CRIMSON && hypot(it.x - t.x, it.y - t.y) <= 78f }.take(2)
            for (st in splashTargets) {
                val idx = tiles.indexOf(st)
                if (idx >= 0) {
                    if (st.hp <= 1) destroyTileAt(idx, chain + 1, fromBlast = true)
                    else {
                        st.hp -= 1
                        st.hitFlash = 0.8f
                    }
                }
            }
        }

        if (!fromBlast) {
            audio.playTileHit(chain, t.kind, true)
        }
    }

    private fun spawnInkDrops(x: Float, y: Float, count: Int) {
        for (i in 0 until count) {
            inkDrops.add(
                InkDrop(
                    x = x + randRange(-8f, 8f),
                    y = y + randRange(-4f, 6f),
                    vx = randRange(-78f, 78f),
                    vy = randRange(-145f, -55f),
                    radius = 5.0f,
                    life = 6.5f,
                    shimmerPhase = Random.nextFloat() * (PI * 2.0).toFloat(),
                    value = 35
                )
            )
        }
    }

    private fun updateInkDrops(dt: Float) {
        val v = vessel
        val halfW = effectiveHalfW()
        val magnetRadius = when {
            nebulaGravityTimer > 0f || midasTimer > 0f -> 300f
            activeStats().skillType == BowSkillType.GOLD_MAGNET -> 205f
            else -> 118f
        }
        for (i in inkDrops.indices.reversed()) {
            val d = inkDrops[i]
            d.life -= dt
            d.vy += 320f * dt
            d.vy = min(d.vy, 300f)
            d.vx *= exp(-1.8f * dt)

            val dx = v.x - d.x
            val dy = v.y - d.y
            val dist = hypot(dx, dy)
            if (dist < magnetRadius) {
                val pull = (1f - dist / magnetRadius) * 1250f
                val safeDist = if (dist == 0f) 1f else dist
                d.vx += (dx / safeDist) * pull * dt
                d.vy += (dy / safeDist) * pull * dt
            }

            d.x = clamp(d.x + d.vx * dt, GameConstants.ARENA_LEFT + 8f, GameConstants.ARENA_RIGHT - 8f)
            d.y += d.vy * dt

            if (abs(d.x - v.x) <= halfW + 6f && abs(d.y - v.y) <= GameConstants.CRESCENT_DEPTH + 10f) {
                inkDrops.removeAt(i)
                val valMult = if (midasTimer > 0f) 2 else 1
                addScore(d.value * combo * valMult)
                gainVesselCharge(GameConstants.FAYD_DROP_GAIN)
                v.flash = max(v.flash, 0.22f)
                spawnBurst(d.x, d.y, 5, listOf(GameConstants.Palette.goldBright, Color.parseColor("#FFF9DF")), ParticleShape.CIRCLE, 120f, 0.22f)
                audio.playInkDrop(v.vesselCharge)
                continue
            }

            if (d.y > GameConstants.LOGICAL_H + 18f || d.life <= 0f) {
                inkDrops.removeAt(i)
            }
        }
    }

    private fun updateCinderDrips(dt: Float) {
        val v = vessel
        val halfW = effectiveHalfW()
        val dripScale = when {
            chronoFreezeTimer > 0f -> 0f
            frostSlowTimer > 0f -> 0.42f
            else -> 1f
        }
        for (i in cinderDrips.indices.reversed()) {
            if (i >= cinderDrips.size) continue
            val c = cinderDrips[i]
            c.y += c.vy * dripScale * dt

            if ((v.snapActiveWindow > 0f || v.snapBufferTimer > 0f) &&
                abs(c.x - v.x) <= halfW + 18f * activeStats().parryWindowScale &&
                abs(c.y - (v.y - 6f)) <= 50f * activeStats().parryWindowScale
            ) {
                tryParryCinderDrips()
                continue
            }

            if (abs(c.x - v.x) <= halfW - 6f &&
                abs(c.y - (v.y + 4f)) <= GameConstants.CRESCENT_DEPTH * 0.72f
            ) {
                cinderDrips.removeAt(i)
                if (bowShieldCharges > 0) {
                    bowShieldCharges -= 1
                    spawnRing(v.x, v.y, 16f, 96f, GameConstants.Palette.emeraldGlow, 2.8f, 0.36f, true)
                    spawnCallout(c.x, c.y - 26f, "صدّ الدرع", GameConstants.Palette.emeraldGlow, 14f)
                    audio.playDripParry()
                    hudDirty = true
                    continue
                }
                v.hurtFlash = 1.0f
                v.squash = 0.72f
                if (combo > 1) combo = 1
                if (faydTimer <= 0f) {
                    v.vesselCharge = max(0f, v.vesselCharge - 0.18f)
                    if (v.vesselCharge < 0.999f) vesselReadyChimed = false
                }
                addTrauma(0.45f)
                hurtVignette = max(hurtVignette, 0.42f)
                spawnBurst(
                    c.x,
                    c.y,
                    14,
                    listOf(GameConstants.Palette.crimsonBright, GameConstants.Palette.crimsonDeep, Color.parseColor("#FFB894")),
                    ParticleShape.SPARK,
                    240f,
                    0.36f
                )
                spawnCallout(c.x, c.y - 24f, "SINGED", GameConstants.Palette.crimsonMid, 13f, "SNAP TO PARRY")
                audio.playTileHit(0, TileKind.CRIMSON, false)
                hudDirty = true
                continue
            }

            if (c.y > GameConstants.LOGICAL_H + 24f) {
                cinderDrips.removeAt(i)
            }
        }
    }

    private fun updateCounterSparks(dt: Float) {
        for (i in counterSparks.indices.reversed()) {
            val sp = counterSparks[i]
            sp.y += sp.vy * dt
            sp.trail.add(sp.x to sp.y)
            if (sp.trail.size > 10) sp.trail.removeAt(0)

            var hit = false
            for (j in tiles.indices.reversed()) {
                val t = tiles[j]
                if (hypot(sp.x - t.x, sp.y - (t.y + t.enteringOffset)) <= t.radius + sp.radius + 4f) {
                    destroyTileAt(j, 6, fromBlast = false)
                    hit = true
                    break
                }
            }

            if (hit || sp.y < GameConstants.ARENA_TOP) {
                spawnBurst(
                    sp.x,
                    max(GameConstants.ARENA_TOP, sp.y),
                    12,
                    listOf(GameConstants.Palette.blazeWhite, GameConstants.Palette.goldLight),
                    ParticleShape.SPARK,
                    260f,
                    0.3f
                )
                counterSparks.removeAt(i)
            }
        }
    }

    private fun checkWaveClear(dt: Float) {
        val remainingTargets = tiles.any { it.kind != TileKind.CRIMSON }

        if (!remainingTargets && waveClearTimer == 0f) {
            for (i in tiles.indices.reversed()) {
                val t = tiles.removeAt(i)
                addScore(150)
                spawnBurst(
                    t.x,
                    t.y,
                    12,
                    listOf(GameConstants.Palette.goldBright, GameConstants.Palette.crimsonBright),
                    ParticleShape.PETAL,
                    240f,
                    0.44f
                )
                spawnRing(t.x, t.y, 8f, 52f, GameConstants.Palette.goldLight, 1.8f, 0.3f, false)
            }
            cinderDrips.clear()
            val clearBonus = 400 + wave * 150
            val baseReward = GameConstants.getStagePointsReward(wave)
            val bonusMult = if (midasTimer > 0f) 130 else 100
            val stageReward = ((baseReward * (100 + activeStats().goldBonusPct) / 100f) * (bonusMult / 100f)).toInt().coerceAtLeast(baseReward)
            stagesCleared += 1
            runPointsEarned += stageReward
            addScore(clearBonus)
            val updatedShop = storage.addWalletPoints(stageReward)
            walletPoints = updatedShop.points
            unlimitedPoints = updatedShop.unlimitedPoints
            callbacks.onShopChanged(updatedShop)

            waveClearTimer = 0.94f
            spawnRing(
                GameConstants.LOGICAL_W * 0.5f,
                GameConstants.LOGICAL_H * 0.38f,
                22f,
                196f,
                GameConstants.Palette.goldBright,
                3f,
                0.54f,
                true
            )
            val rewardLabel = if (unlimitedPoints) "+$clearBonus · ∞ ◆" else "+$clearBonus · +$stageReward ◆"
            spawnCallout(
                GameConstants.LOGICAL_W * 0.5f,
                GameConstants.LOGICAL_H * 0.36f,
                "STAGE CLEARED",
                GameConstants.Palette.goldDeep,
                20f,
                rewardLabel
            )
            audio.playWaveClear()
            hudDirty = true
            return
        }

        if (waveClearTimer > 0f) {
            waveClearTimer = max(0f, waveClearTimer - dt)
            if (waveClearTimer == 0f) {
                wave += 1
                waveTime = 0f
                waveBannerAlpha = 1.25f
                tiles = WaveBuilder.spawnWaveTiles(wave, nextId)
                hudDirty = true
            }
        }
    }

    private fun handleMasterOrbMissed(missX: Float) {
        if (bowShieldCharges > 0) {
            bowShieldCharges -= 1
            spawnRing(vessel.x, vessel.y, 20f, 148f, GameConstants.Palette.emeraldGlow, 3.2f, 0.45f, true)
            spawnCallout(vessel.x, vessel.y - 52f, "درع الإنقاذ!", GameConstants.Palette.emeraldGlow, 17f)
            pushTilesUpward(54f)
            spawnMasterOrb(docked = true)
            audio.playDripParry()
            hudDirty = true
            return
        }
        lives -= 1
        combo = 1
        faydTimer = 0f
        cinderDrips.clear()
        hurtVignette = 0.9f
        addTrauma(0.88f)
        vessel.hurtFlash = 1.0f

        val sx = clamp(missX, GameConstants.ARENA_LEFT + 32f, GameConstants.ARENA_RIGHT - 32f)
        for (i in 0 until 24) {
            spawnParticle(
                Particle(
                    x = sx + randRange(-26f, 26f),
                    y = GameConstants.LOGICAL_H - 4f,
                    vx = randRange(-180f, 180f),
                    vy = randRange(-480f, -160f),
                    size = randRange(3.2f, 7.2f),
                    endSize = 0.4f,
                    colorInt = if (i % 3 == 0) GameConstants.Palette.goldMid else GameConstants.Palette.lapisInk,
                    alpha = 0.9f,
                    life = randRange(0.45f, 0.78f),
                    maxLife = 0.78f,
                    drag = 1.4f,
                    gravity = 690f,
                    angle = Random.nextFloat() * (PI * 2.0).toFloat(),
                    spin = randRange(-7f, 7f),
                    shape = if (i % 2 == 0) ParticleShape.CIRCLE else ParticleShape.DIAMOND
                )
            )
        }

        if (lives <= 0) {
            triggerGameOver()
            return
        }

        pushTilesUpward(68f)
        spawnMasterOrb(docked = true)
        spawnRing(vessel.x, dockedOrbY(), 10f, 68f, GameConstants.Palette.goldLight, 2f, 0.34f, false)
        audio.playLifeLost()
        hudDirty = true
    }

    private fun handleMarginBreach() {
        if (bowShieldCharges > 0) {
            bowShieldCharges -= 1
            pushTilesUpward(132f)
            cinderDrips.clear()
            spawnRing(GameConstants.LOGICAL_W * 0.5f, GameConstants.DANGER_LINE_Y - 24f, 22f, 190f, GameConstants.Palette.emeraldGlow, 3.2f, 0.48f, true)
            spawnCallout(GameConstants.LOGICAL_W * 0.5f, GameConstants.DANGER_LINE_Y - 40f, "حماية الدرع!", GameConstants.Palette.emeraldGlow, 17f)
            audio.playDripParry()
            hudDirty = true
            return
        }
        lives -= 1
        combo = 1
        cinderDrips.clear()
        hurtVignette = 0.95f
        addTrauma(0.92f)
        vessel.hurtFlash = 1.0f

        for (i in tiles.indices.reversed()) {
            if (tiles[i].y + tiles[i].radius >= GameConstants.DANGER_LINE_Y - 58f) {
                val t = tiles.removeAt(i)
                spawnBurst(
                    t.x,
                    t.y,
                    12,
                    listOf(GameConstants.Palette.crimsonBright, GameConstants.Palette.lapisInk),
                    ParticleShape.SHARD,
                    260f,
                    0.42f
                )
            }
        }

        if (lives <= 0) {
            triggerGameOver()
            return
        }

        pushTilesUpward(96f)
        spawnCallout(
            GameConstants.LOGICAL_W * 0.5f,
            GameConstants.DANGER_LINE_Y - 28f,
            "MARGIN BREACHED",
            GameConstants.Palette.crimsonMid,
            16f
        )
        audio.playLifeLost()
        hudDirty = true
    }

    private fun pushTilesUpward(amount: Float) {
        var minY = Float.POSITIVE_INFINITY
        for (t in tiles) {
            if (t.y < minY) minY = t.y
        }
        if (!minY.isFinite()) return
        val maxLift = max(0f, minY - (GameConstants.ARENA_TOP + 42f))
        val lift = min(amount, maxLift)
        if (lift <= 0f) return
        for (t in tiles) {
            t.y -= lift
            t.enteringOffset += lift * 0.55f
        }
    }

    private fun triggerGameOver() {
        phase = GamePhase.GAMEOVER
        orbs.clear()
        cinderDrips.clear()
        counterSparks.clear()
        leftHeld = false
        rightHeld = false
        downHeld = false
        activeTouchId = null

        val progressBonus = if (score >= 120) max(5, floor(score / 75.0).toInt()) else 0
        if (progressBonus > 0) {
            runPointsEarned += progressBonus
            val updatedShop = storage.addWalletPoints(progressBonus)
            walletPoints = updatedShop.points
            unlimitedPoints = updatedShop.unlimitedPoints
            callbacks.onShopChanged(updatedShop)
        }

        val (scores, summary) = storage.recordRunScore(
            score = score,
            wave = wave,
            stagesCleared = stagesCleared,
            pointsEarned = runPointsEarned,
            maxCombo = maxCombo,
            perfects = perfects
        )
        lastSummary = summary
        bestScore = if (scores.isNotEmpty()) scores[0].score else bestScore
        audio.playGameOver()
        callbacks.onRunFinished(score = score, stagesCleared = stagesCleared, perfects = perfects)
        callbacks.onScoresChanged(scores)
        emitHud(force = true)
    }

    // ----- Particle & decal pools -----

    private fun spawnParticle(p: Particle) {
        if (particles.size >= GameConstants.MAX_PARTICLES) {
            particles.removeAt(0)
        }
        particles.add(p)
    }

    private fun spawnBurst(
        x: Float,
        y: Float,
        count: Int,
        colors: List<Int>,
        shape: ParticleShape,
        maxSpeed: Float,
        life: Float
    ) {
        for (i in 0 until count) {
            val a = (i.toFloat() / count) * (PI * 2.0).toFloat() + randRange(-0.35f, 0.35f)
            val spd = randRange(maxSpeed * 0.28f, maxSpeed)
            val maxLife = life * randRange(0.7f, 1.25f)
            spawnParticle(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(a) * spd,
                    vy = sin(a) * spd,
                    size = randRange(3.2f, 6.4f),
                    endSize = 0.3f,
                    colorInt = colors[i % colors.size],
                    alpha = 0.94f,
                    life = maxLife,
                    maxLife = maxLife,
                    drag = 3.1f,
                    gravity = 210f,
                    angle = if (shape == ParticleShape.SPARK) a else Random.nextFloat() * (PI * 2.0).toFloat(),
                    spin = if (shape == ParticleShape.SPARK) 0f else randRange(-10f, 10f),
                    shape = shape
                )
            )
        }
    }

    private fun spawnInkStain(x: Float, y: Float, colorInt: Int, baseR: Float) {
        if (stains.size >= GameConstants.MAX_INK_STAINS) {
            stains.removeAt(0)
        }
        val lobes = mutableListOf(InkStainLobe(0f, 0f, baseR * randRange(0.85f, 1.15f)))
        val extra = 5 + Random.nextInt(4)
        for (i in 0 until extra) {
            val a = Random.nextFloat() * (PI * 2.0).toFloat()
            val dist = baseR * randRange(0.65f, 1.75f)
            lobes.add(
                InkStainLobe(
                    ox = cos(a) * dist,
                    oy = sin(a) * dist,
                    r = baseR * randRange(0.14f, 0.42f)
                )
            )
        }
        stains.add(
            InkStain(
                x = x,
                y = y,
                colorInt = colorInt,
                alpha = 0.088f,
                life = 11.5f,
                maxLife = 11.5f,
                lobes = lobes
            )
        )
    }

    private fun spawnRing(
        x: Float,
        y: Float,
        radius: Float,
        maxRadius: Float,
        colorInt: Int,
        lineWidth: Float,
        maxLife: Float,
        ornate: Boolean
    ) {
        rings.add(ShockwaveRing(x, y, radius, maxRadius, colorInt, lineWidth, maxLife, maxLife, ornate))
    }

    private fun spawnCallout(
        x: Float,
        y: Float,
        text: String,
        colorInt: Int,
        size: Float,
        subtext: String? = null
    ) {
        if (callouts.size > 14) callouts.removeAt(0)
        val life = if (subtext != null) 0.92f else 0.66f
        callouts.add(
            FloatingCallout(
                x = clamp(x, GameConstants.ARENA_LEFT + 54f, GameConstants.ARENA_RIGHT - 54f),
                y = clamp(y, GameConstants.ARENA_TOP + 34f, GameConstants.LOGICAL_H - 96f),
                vy = -56f,
                text = text,
                subtext = subtext,
                colorInt = colorInt,
                size = size,
                life = life,
                maxLife = life
            )
        )
    }

    private fun updateEffects(dt: Float) {
        for (i in particles.indices.reversed()) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeAt(i)
                continue
            }
            val damp = exp(-p.drag * dt)
            p.vx *= damp
            p.vy = p.vy * damp + p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.angle += p.spin * dt
        }

        for (i in stains.indices.reversed()) {
            stains[i].life -= dt
            if (stains[i].life <= 0f) stains.removeAt(i)
        }

        for (i in rings.indices.reversed()) {
            rings[i].life -= dt
            if (rings[i].life <= 0f) rings.removeAt(i)
        }

        for (i in slashes.indices.reversed()) {
            slashes[i].life -= dt
            if (slashes[i].life <= 0f) slashes.removeAt(i)
        }

        for (i in callouts.indices.reversed()) {
            val c = callouts[i]
            c.life -= dt
            if (c.life <= 0f) {
                callouts.removeAt(i)
                continue
            }
            c.y += c.vy * dt
            c.vy *= exp(-3.2f * dt)
        }
    }

    private fun emitHud(force: Boolean) {
        if (!force && !hudDirty && time - lastHudPushTime < 0.08f) return
        hudDirty = false
        lastHudPushTime = time
        val master = orbs.firstOrNull { it.isMaster }

        val bow = activeBow()
        val st = bow.stats
        val cdRatio = if (bowSkillCooldownMax > 0f) clamp(bowSkillCooldown / bowSkillCooldownMax, 0f, 1f) else 0f
        val actRatio = if (bowSkillActiveDuration > 0f) clamp(bowSkillActiveTimer / bowSkillActiveDuration, 0f, 1f) else 0f

        callbacks.onHudUpdate(
            HudSnapshot(
                phase = phase,
                score = score,
                bestScore = bestScore,
                wave = wave,
                lives = lives,
                maxLives = GameConstants.MAX_LIVES,
                combo = combo,
                maxCombo = maxCombo,
                vesselCharge = vessel.vesselCharge,
                vesselReady = vessel.vesselCharge >= 0.999f && faydTimer <= 0f,
                faydRatio = faydTimer / GameConstants.FAYD_DURATION,
                isDocked = master?.docked == true,
                hasBlaze = (master?.blazeCharges ?: 0) > 0,
                dangerLevel = dangerLevel,
                muted = audio.isMuted(),
                isTouch = isTouch,
                walletPoints = walletPoints,
                unlimitedPoints = unlimitedPoints,
                runPointsEarned = runPointsEarned,
                bgIsDark = CosmeticsCatalog.getBackgroundDef(cosmetics.background).isDark,
                lastSummary = lastSummary,
                bowNameAr = bow.nameAr,
                bowPower = st.powerRating,
                bowDamage = st.damage + frenzyDamageBonus,
                bowSkillNameAr = st.skillNameAr,
                bowSkillCooldownRatio = cdRatio,
                bowSkillReady = bowSkillCooldown <= 0f,
                bowSkillActiveRatio = actRatio,
                bowShieldCharges = bowShieldCharges
            )
        )
    }

    companion object {
        private const val HERO_Y = GameConstants.LOGICAL_H * 0.468f
    }
}
