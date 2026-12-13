package com.example.engine

import com.example.audio.CandyAudio
import com.example.data.GameCatalog
import com.example.data.GameMode
import com.example.data.PhysicsConfig
import com.example.data.SaveData
import com.example.data.TrailKind
import com.example.data.TreeKind
import com.example.data.UnlockRuleType
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class ObstacleKind { FENCE, MACARON, LOLLIPOP, CHOCOLATE, CITRUS, CLOUD, BAR }
enum class BoosterKind { PAD, RAMP, BOUNCY }
enum class PickupKind { COIN, SPARK }
enum class SceneryKind {
    SIDE_WALK, DECK_RAMP, TERRACE, SHELF, CANDY_HILL, GINGER_HOUSE,
    CANDY_TREE, ICE_CREAM, CRYSTAL_CLUSTER, CUPCAKE, GUMMY_BEAR,
    CAKE_ISLET, CANDY_CANE, CANE_COLUMN, BUSH, POSTER, GATE,
    MACARON_DECOR, LOLLIPOP_DECOR, GUMDROP_DECOR, MARSHMALLOW_DECOR
}

data class ObstacleObj(
    val kind: ObstacleKind,
    val x: Float,
    val z: Float,
    val hitRadius: Float,
    val top: Float,
    val variant: Int = 0,
    var rotY: Float = 0f,
    var spinZ: Float = 0f
)

data class BoosterObj(
    val kind: BoosterKind,
    val x: Float,
    val z: Float,
    val scale: Float = 1f
)

data class PickupObj(
    val kind: PickupKind,
    val x: Float,
    val y: Float,
    val z: Float,
    var visible: Boolean = true,
    var rotZ: Float = 0f
)

data class SceneryObj(
    val kind: SceneryKind,
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float = 1f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val side: Int = 1,
    val variant: Int = 0,
    val treeKind: TreeKind = TreeKind.MACARON
)

class TrackSegment(var z: Float) {
    val obstacles = mutableListOf<ObstacleObj>()
    val boosters = mutableListOf<BoosterObj>()
    val pickups = mutableListOf<PickupObj>()
    val scenery = mutableListOf<SceneryObj>()
}

data class TrailParticle(
    var active: Boolean = false,
    var kind: TrailKind = TrailKind.DOT,
    var color: Int = 0xFFFFFF,
    var opacity: Float = 1f,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var size: Float = 0.6f,
    var rotZ: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.7f,
    var rise: Float = 0.35f
)

data class PlinkoPeg(val x: Float, val y: Float, val z: Float)
data class PlinkoSlot(val x: Float, val y: Float, val z: Float, val rotZ: Float)

enum class PlinkoPhase { BOARD, DROP, DONE }

data class HudSnapshot(
    val mode: GameMode = GameMode.MENU,
    val score: Int = 0,
    val best: Int = 0,
    val crowns: Int = 0,
    val gemsDisplay: Int = 0,
    val runGems: Int = 0,
    val boostPct: Int = 0,
    val progressRatio: Float = 0f,
    val overTitle: String = "Crash!",
    val toastText: String? = null,
    val toastId: Long = 0L,
    val plinkoActive: Boolean = false,
    val plinkoPhase: PlinkoPhase = PlinkoPhase.BOARD,
    val plinkoSlotsHit: List<Boolean> = listOf(false, false, false, false),
    val plinkoResult: String = ""
)

interface EngineEventListener {
    fun onHudUpdated(snapshot: HudSnapshot)
    fun onRunEnded(score: Int, runGems: Int, isNewBest: Boolean)
    fun onSaveMutated(newSave: SaveData)
    fun onVibrate(ms: Long)
    fun onToast(message: String)
}

class CandyRushEngine(
    private val audio: CandyAudio,
    private val listener: EngineEventListener
) {
    private val queue = ConcurrentLinkedQueue<() -> Unit>()

    var save = SaveData()
        private set

    var mode = GameMode.MENU
    var score = 0f
    var runGems = 0
    var speed = PhysicsConfig.BASE_SPEED
    var boost = 0f
    var charge = 0f
    var tier = 0
    var gravMult = 1f
    var jumpMult = 1f
    var t = 0f
    var runT = 0f
    var introT = 0f
    var crashT = 0f
    var lockTheme = false

    // Ball state
    var ballX = 0f
    var ballY = PhysicsConfig.BALL_R
    var ballZ = 0f
    var ballVy = 0f
    var ballAir = false
    var ballSlam = false
    var ballSquash = 0f
    var ballDuck = 0f

    // RolloRushController visual state
    var heroScaleX = 1f
    var heroScaleY = 1f
    var heroScaleZ = 1f
    var heroRotX = 0f
    var heroRotY = 0f
    var heroRotZ = 0f
    var heroGroupRotY = 0f
    var heroGroupRotZ = 0f
    var heroRenderY = PhysicsConfig.BALL_R
    var heroBobY = 0f
    var rolloSpin = 0f
    var rolloCurl = 0f
    var curlRotZ = 0f
    var emoteT = 0f
    var emoteName = ""

    // Input & timers
    private var targetX = 0f
    private var rearZ = 0f
    private var slamCooldown = 0f
    private var coyoteT = 0f
    private var jumpBufT = 0f
    private var hopCooldown = 0f
    private var duckTimer = 0f

    private var pointerDown = false
    private var dragging = false
    private var fingerOn = false
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var lastPointerX = 0f
    private var lastPointerY = 0f
    private var viewWidth = 1080f
    private var viewHeight = 1920f
    private var swipeThresholdPx = 90f
    private var swipeUsed = false

    // Dust ring
    var dustLife = 0f
    var dustX = 0f
    var dustZ = 0f

    // Camera
    val camPos = floatArrayOf(0f, 16f, 26f)
    val camLook = floatArrayOf(0f, 1.2f, -8f)

    // Blended biome colors (0..1 RGB)
    val fogRgb = floatArrayOf(0.957f, 0.804f, 0.910f)
    val fogTargetRgb = floatArrayOf(0.957f, 0.804f, 0.910f)
    val waterRgb = floatArrayOf(0.961f, 0.722f, 0.855f)
    val waterTargetRgb = floatArrayOf(0.961f, 0.722f, 0.855f)
    val skyTintRgb = floatArrayOf(1f, 1f, 1f)
    val skyTintTargetRgb = floatArrayOf(1f, 1f, 1f)
    val hurdleRgb = floatArrayOf(1f, 0.494f, 0.702f)
    val hurdleTargetRgb = floatArrayOf(1f, 0.494f, 0.702f)
    private val worldSkyRgb = floatArrayOf(1f, 1f, 1f)

    var activeThemeIndex = 0
        private set

    // World segments & trails
    val segments = List(PhysicsConfig.SEG_COUNT) { TrackSegment(0f) }
    val trailPool = Array(64) { TrailParticle() }
    private var trailTimer = 0f
    private var trailIndex = 0

    // Plinko state
    var plinkoPending = false
    var plinkoActive = false
    var plinkoPhase = PlinkoPhase.BOARD
    var plinkoDropT = 0f
    var plinkoSlotT = 0f
    var plinkoSlotsHit = booleanArrayOf(false, false, false, false)
    var plinkoResult = ""
    var plinkoBallX = 0f
    var plinkoBallY = 7.1f
    var plinkoBallZ = 0f
    var plinkoBallVisible = false
    var plinkoBallRotX = 0f
    var plinkoBallRotZ = 0f
    var plinkoVx = 0f
    var plinkoVy = 0f
    var plinkoSlamT = 0f
    val plinkoPegs = mutableListOf<PlinkoPeg>()
    val plinkoSlots = mutableListOf<PlinkoSlot>()

    private var overTitle = "Crash!"
    private var hudEmitTimer = 0f
    private var toastSeq = 0L

    init {
        buildPlinkoBoard()
        applyTheme(0, silent = true)
        resetWorld()
    }

    fun post(action: () -> Unit) {
        queue.add(action)
    }

    fun syncSave(newSave: SaveData, resetTheme: Boolean = false) {
        post {
            save = newSave
            val sky = GameCatalog.WORLD_SKY.find { it.id == save.sky } ?: GameCatalog.WORLD_SKY[0]
            hexToRgb(sky.tint, worldSkyRgb)
            if (resetTheme || mode == GameMode.MENU) {
                applyTheme(save.currentLevel().themeIndex, silent = true)
            } else {
                applyTheme(tier, silent = true)
            }
            emitHud(force = true)
        }
    }

    fun setViewport(w: Float, h: Float, density: Float) {
        viewWidth = max(1f, w)
        viewHeight = max(1f, h)
        swipeThresholdPx = 42f * max(1f, density)
    }

    fun onTouchDown(x: Float, y: Float) {
        post {
            pointerDown = true
            lastPointerX = x
            lastPointerY = y
            fingerOn = true
            if (plinkoActive) {
                onPlinkoTap()
                return@post
            }
            if (mode == GameMode.MENU) {
                startGameInternal()
                dragging = true
                dragStartX = x
                dragStartY = y
                swipeUsed = false
                return@post
            }
            if (mode != GameMode.PLAYING) return@post
            dragging = true
            swipeUsed = false
            dragStartX = x
            dragStartY = y
            targetX = worldXUnderFinger(x)
        }
    }

    fun onTouchMove(x: Float, y: Float) {
        post {
            lastPointerX = x
            lastPointerY = y
            if (!dragging || mode != GameMode.PLAYING) return@post
            val dy = y - dragStartY
            if (!swipeUsed && dy < -swipeThresholdPx) {
                swipeUsed = true
                hop()
            }
            if (!swipeUsed && dy > swipeThresholdPx * 1.2f) {
                swipeUsed = true
                if (ballAir) slam()
                else {
                    duck()
                    slam()
                }
            }
            targetX = worldXUnderFinger(x)
            val pad = padUnderFinger(x, y)
            if (pad != null && !ballAir) {
                val dz = pad.second - ballZ
                if (dz > 0f && dz < 14f) {
                    targetX = pad.first.x.coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
                    if (abs(ballX - pad.first.x) < 2.2f && dz < 9f) launch(BoosterKind.PAD)
                }
            }
        }
    }

    fun onTouchUp() {
        post {
            pointerDown = false
            dragging = false
            fingerOn = false
        }
    }

    fun startGame() = post { startGameInternal() }
    fun startPlinkoRun() = post {
        plinkoPending = true
        startGameInternal()
    }
    fun dropPlinko() = post { dropPlinkoBall() }

    fun togglePause() = post {
        if (plinkoActive) return@post
        if (mode == GameMode.PLAYING) {
            mode = GameMode.PAUSED
            dragging = false
            targetX = ballX.coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
            emitHud(force = true)
        } else if (mode == GameMode.PAUSED) {
            mode = GameMode.PLAYING
            if (pointerDown) {
                dragging = true
                dragStartX = lastPointerX
            }
            emitHud(force = true)
        }
    }

    fun pauseIfPlaying() = post {
        if (mode == GameMode.PLAYING) {
            mode = GameMode.PAUSED
            dragging = false
            targetX = ballX.coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
            emitHud(force = true)
        }
    }

    fun returnToMenu() = post {
        plinkoActive = false
        mode = GameMode.MENU
        dragging = false
        speed = PhysicsConfig.BASE_SPEED
        boost = 0f
        ballX = 0f; ballY = PhysicsConfig.BALL_R; ballZ = 0f
        ballVy = 0f; ballAir = false; ballSlam = false
        heroGroupRotY = 0f; heroGroupRotZ = 0f
        heroRotX = 0f; heroRotY = 0f; heroRotZ = 0f
        applyTheme(save.currentLevel().themeIndex, silent = true)
        resetWorld()
        emitHud(force = true)
    }

    private fun startGameInternal() {
        plinkoActive = false
        plinkoPhase = PlinkoPhase.BOARD
        plinkoSlotsHit.fill(false)
        plinkoResult = ""
        plinkoBallVisible = false

        val lv = save.currentLevel()
        mode = GameMode.INTRO
        introT = 0f
        score = 0f
        runGems = 0
        speed = PhysicsConfig.BASE_SPEED
        boost = 0f
        charge = 0f
        tier = lv.themeIndex
        crashT = 0f
        runT = 0f
        lockTheme = true

        applyTheme(lv.themeIndex, silent = true)

        ballX = 0f; ballY = PhysicsConfig.BALL_R; ballZ = 0f
        ballVy = 0f; ballAir = false; ballSlam = false; ballSquash = 0f; ballDuck = 0f
        slamCooldown = 0f; hopCooldown = 0f; duckTimer = 0f; coyoteT = 0f; jumpBufT = 0f
        targetX = 0f
        heroGroupRotY = 0f; heroGroupRotZ = 0f
        heroRotX = 0f; heroRotY = 0f; heroRotZ = 0f
        rolloSpin = 0f; rolloCurl = 0f; emoteT = 0f
        heroRenderY = PhysicsConfig.BALL_R

        resetWorld()
        emitHud(force = true)
    }

    private fun beginRun() {
        mode = GameMode.PLAYING
        speed = 0f
        heroGroupRotY = PI.toFloat()
        heroRenderY = PhysicsConfig.BALL_R
    }

    fun step(dtRaw: Float) {
        while (true) {
            val cmd = queue.poll() ?: break
            cmd()
        }
        val dt = min(dtRaw, 0.05f)
        t += dt

        val blend = 1f - exp(-1.6f * dt)
        lerpRgb(fogRgb, fogTargetRgb, blend)
        lerpRgb(waterRgb, waterTargetRgb, blend)
        lerpRgb(hurdleRgb, hurdleTargetRgb, blend)
        lerpRgb(skyTintRgb, skyTintTargetRgb, blend)

        when (mode) {
            GameMode.INTRO -> introStep(dt)
            GameMode.PLAYING -> playStep(dt)
            GameMode.FALLING -> fallStep(dt)
            GameMode.MENU -> menuStep(dt)
            GameMode.PLINKO -> stepPlinko(dt)
            GameMode.OVER, GameMode.PAUSED -> {}
        }

        spinGems(dt)
        spinObstacles(dt)
        updateTrail(dt)
        updateDust(dt)
        updateCamera(dt)

        hudEmitTimer += dt
        if (hudEmitTimer >= 0.06f) {
            hudEmitTimer = 0f
            emitHud(force = false)
        }
    }

    private fun introStep(dt: Float) {
        introT += dt
        val turn = ((introT - PhysicsConfig.INTRO_LOOK) / PhysicsConfig.INTRO_TURN).coerceIn(0f, 1f)
        val e = turn * turn * (3f - 2f * turn)
        heroGroupRotY = PI.toFloat() * e
        val bob = sin(introT * 6f) * 0.05f * (1f - e)
        val hopArc = sin((introT / PhysicsConfig.INTRO_TOTAL).coerceIn(0f, 1f) * PI.toFloat()) * 0.18f
        heroRenderY = PhysicsConfig.BALL_R + bob + hopArc
        heroGroupRotZ = sin(introT * 3f) * 0.06f * (1f - e)
        if (fingerOn && mode == GameMode.INTRO) {
            targetX = worldXUnderFinger(lastPointerX)
        }
        if (introT > PhysicsConfig.INTRO_TOTAL) {
            if (plinkoPending) {
                plinkoPending = false
                beginRun()
                mode = GameMode.PLINKO
                showPlinko()
                return
            }
            beginRun()
        }
    }

    private fun playStep(dt: Float) {
        val currentTier = (score / PhysicsConfig.TIER_DIST).toInt()
        runT += dt
        val goalSpeed = min(PhysicsConfig.MAX_SPEED, PhysicsConfig.BASE_SPEED + runT * PhysicsConfig.SPEED_INCREASE_RATE)
        val rate = if (goalSpeed > speed) PhysicsConfig.ACCELERATION else PhysicsConfig.DECELERATION
        speed = if (goalSpeed > speed) min(goalSpeed, speed + rate * dt) else max(goalSpeed, speed - rate * dt)

        boost = max(0f, boost - dt)
        boost = min(1.5f, boost + charge * dt)

        val onDeck = abs(ballX) > PhysicsConfig.DECK_EDGE
        val spd = speed * (if (boost > 0f) 1.25f else 1f) * (if (onDeck) PhysicsConfig.DECK_SLOW else 1f)
        score += spd * dt
        ballZ -= spd * dt

        // Unlock custom characters with a SCORE milestone as the player passes them
        val curScore = score.toInt()
        if (save.customCharacters.any { !it.unlocked && it.unlockType == UnlockRuleType.SCORE && curScore >= it.unlockTarget }) {
            val newlyUnlocked = mutableListOf<String>()
            val updatedChars = save.customCharacters.map { ch ->
                if (!ch.unlocked && ch.unlockType == UnlockRuleType.SCORE && curScore >= ch.unlockTarget) {
                    newlyUnlocked.add(ch.name)
                    ch.copy(unlocked = true)
                } else {
                    ch
                }
            }
            if (newlyUnlocked.isNotEmpty()) {
                save = save.copy(customCharacters = updatedChars)
                listener.onSaveMutated(save)
                audio.sfxPlinkoWin()
                listener.onVibrate(35L)
                listener.onToast("Unlocked ${newlyUnlocked.joinToString(", ")}!")
            }
        }

        if (!lockTheme && currentTier != tier) {
            tier = currentTier
            applyTheme(currentTier, silent = false)
        }

        val prevX = ballX
        val airK = min(PhysicsConfig.AIR_TURN_SPEED, PhysicsConfig.TURN_SPEED * PhysicsConfig.AIR_CONTROL_PERCENT)
        val steerK = (if (ballAir) airK else PhysicsConfig.TURN_SPEED) * 0.108f
        ballX = damp(ballX, targetX, steerK, dt)
        if (!ballAir) ballY = PhysicsConfig.groundY(ballX) + PhysicsConfig.BALL_R

        slamCooldown = max(0f, slamCooldown - dt)
        hopCooldown = max(0f, hopCooldown - dt)
        duckTimer = max(0f, duckTimer - dt)
        coyoteT = max(0f, coyoteT - dt)
        if (jumpBufT > 0f) jumpBufT = max(0f, jumpBufT - dt)

        checkBoosters()
        if (fingerOn && !ballAir && mode == GameMode.PLAYING) {
            val pad = padUnderFinger(lastPointerX, lastPointerY)
            if (pad != null) {
                val dz = pad.second - ballZ
                if (dz > -2f && dz < 12f) {
                    targetX = pad.first.x.coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
                    if (abs(ballX - pad.first.x) < 2.6f && dz < 9f) launch(BoosterKind.PAD)
                }
            }
        }

        updateVertical(dt)
        animateBall(dt, ballX - prevX)

        trailTimer -= dt
        if (trailTimer <= 0f) {
            val def = currentTrail()
            val interval = def.rate * (PhysicsConfig.BASE_SPEED / max(speed, 1f))
            trailTimer = min(interval, trailTimer + interval)
            val burst = if (duckTimer > 0f || boost > 0f || ballSlam) 2 else 1
            repeat(burst) { spawnTrailDot() }
        }

        recycle()
        checkHits()
    }

    private fun fallStep(dt: Float) {
        ballVy -= 26f * dt
        ballY += ballVy * dt
        val floor = PhysicsConfig.groundY(ballX) + PhysicsConfig.BALL_R
        if (ballY <= floor) {
            ballY = floor
            ballVy = if (ballVy < -1.8f) -ballVy * PhysicsConfig.BOUNCE_MULTIPLIER else 0f
        }
        ballX = damp(ballX, targetX, 6f, dt)
        ballSquash = max(ballSquash, 0f)
        heroRenderY = ballY
        heroRotX = damp(heroRotX, 0f, 6f, dt)
        heroRotY = damp(heroRotY, 0f, 6f, dt)
        crashT += dt
        if (crashT > 0.8f) endRun()
    }

    private fun menuStep(dt: Float) {
        ballX = 0f; ballZ = 0f
        heroRenderY = PhysicsConfig.BALL_R + sin(t * 2f) * 0.04f
        heroGroupRotY = sin(t * 0.7f) * 0.18f
        heroGroupRotZ = 0f
        heroRotX = damp(heroRotX, 0f, 6f, dt)
        heroRotY = damp(heroRotY, 0f, 6f, dt)
        heroScaleX = 1f; heroScaleY = 1f; heroScaleZ = 1f
        heroBobY = 0f

        trailTimer -= dt
        if (trailTimer <= 0f) {
            val def = currentTrail()
            val interval = def.rate * (PhysicsConfig.BASE_SPEED / max(speed, 1f))
            trailTimer = min(interval, trailTimer + interval)
            val burst = if (boost > 0f) 2 else 1
            repeat(burst) { spawnTrailDot() }
        }
    }

    private fun animateBall(dt: Float, dx: Float) {
        ballSquash = max(0f, ballSquash - dt)
        ballDuck = damp(ballDuck, if (duckTimer > 0f) 1f else 0f, 16f, dt)

        val pop = if (ballSquash > 0f) sin((ballSquash / 0.2f) * PI.toFloat()) * 0.22f else 0f
        val stretch = if (ballAir) 0.07f else 0f
        val low = 1f - 0.45f * ballDuck
        heroScaleX = 1f + pop * 0.6f + ballDuck * 0.18f
        heroScaleY = (1f - pop + stretch) * low
        heroScaleZ = 1f + pop * 0.6f + ballDuck * 0.18f

        rolloCurl = max(0f, rolloCurl - dt * 1.8f)
        if (speed > 0.1f) {
            val mul = PhysicsConfig.ANGULAR_SPEED_MULT * PhysicsConfig.VISUAL_SPIN_MULT
            rolloSpin -= (speed * dt * mul) / PhysicsConfig.BALL_R
        }
        heroRotX = rolloSpin
        heroRotZ = -dx / PhysicsConfig.BALL_R
        heroRotY = damp(heroRotY, 0f, 10f, dt)
        heroBobY = abs(sin(t * 10f)) * 0.035f

        val lean = ((-dx / max(dt, 0.001f)) * 0.012f).coerceIn(-0.4f, 0.4f)
        heroGroupRotZ = damp(heroGroupRotZ, lean, 8f, dt)

        emoteT = max(0f, emoteT - dt)
        heroRenderY = if (emoteT > 0f && emoteName == "celebrate") {
            ballY + abs(sin(emoteT * 8f)) * 0.6f
        } else {
            ballY
        }
        curlRotZ += dt * 6f
    }

    private fun hop() {
        if (mode != GameMode.PLAYING || hopCooldown > 0f) return
        if (ballAir) {
            jumpBufT = PhysicsConfig.JUMP_BUFFER
            return
        }
        hopCooldown = 0.22f
        ballAir = true
        ballSlam = false
        ballVy = PhysicsConfig.HOP_VY * jumpMult
        ballSquash = 0f
        dustBurst()
        listener.onVibrate(15L)
    }

    private fun duck() {
        if (mode != GameMode.PLAYING) return
        duckTimer = PhysicsConfig.DUCK_TIME
        ballSquash = 0.18f
        rolloCurl = (rolloCurl + 0.4f * 0.8f).coerceIn(0f, 1f)
    }

    private fun launch(kind: BoosterKind) {
        ballAir = true
        ballSlam = false
        ballVy = (if (kind == BoosterKind.PAD) PhysicsConfig.PAD_VY else PhysicsConfig.RAMP_VY) * jumpMult
        ballSquash = 0f
        if (kind == BoosterKind.PAD) {
            boost = 1.5f
            score += 50f
        }
        audio.sfxLaunch(kind == BoosterKind.PAD)
    }

    private fun smashNearby() {
        for (seg in segments) {
            if (abs(seg.z - ballZ) > 9f) continue
            val iter = seg.obstacles.iterator()
            while (iter.hasNext()) {
                val o = iter.next()
                val dx = o.x - ballX
                val dz = seg.z + o.z - ballZ
                if (dx * dx + dz * dz <= 4.5f * 4.5f) {
                    iter.remove()
                    score += 10f
                }
            }
        }
    }

    private fun slam() {
        if (mode != GameMode.PLAYING || ballSlam || slamCooldown > 0f) return
        slamCooldown = 0.8f
        if (ballAir) {
            ballSlam = true
            ballVy = min(ballVy, -PhysicsConfig.SLAM_VY)
            rolloCurl = (rolloCurl + 0.4f).coerceIn(0f, 1f)
            return
        }
        ballSquash = 0.2f
        rolloCurl = (rolloCurl + 0.4f).coerceIn(0f, 1f)
        smashNearby()
        dustBurst()
        audio.sfxSmash()
        listener.onVibrate(30L)
    }

    private fun updateVertical(dt: Float) {
        if (!ballAir) return
        ballVy = max(PhysicsConfig.MAX_FALL_SPEED, ballVy - PhysicsConfig.GRAVITY * gravMult * dt)
        ballY += ballVy * dt
        val floor = PhysicsConfig.groundY(ballX) + PhysicsConfig.BALL_R
        if (ballY > floor) return

        val impact = -ballVy
        ballY = floor
        ballVy = 0f
        ballAir = false
        coyoteT = PhysicsConfig.COYOTE_TIME
        ballSquash = 0.2f
        if (jumpBufT > 0f) {
            jumpBufT = 0f
            hop()
        }
        val slammed = ballSlam
        ballSlam = false
        if (slammed) {
            smashNearby()
            dustBurst()
            rolloCurl = (rolloCurl + 0.4f).coerceIn(0f, 1f)
            audio.sfxSmash()
            listener.onVibrate(40L)
        } else if (impact > 4f) {
            audio.sfxLand(impact)
        }
    }

    private fun checkBoosters() {
        if (ballAir || mode != GameMode.PLAYING) return
        for (seg in segments) {
            if (abs(seg.z - ballZ) > 20f) continue
            for (b in seg.boosters) {
                if (b.kind == BoosterKind.BOUNCY) continue
                if (hits(b.x, seg.z + b.z, 1.5f)) {
                    launch(b.kind)
                    return
                }
            }
        }
    }

    private fun checkHits() {
        for (seg in segments) {
            if (abs(seg.z - ballZ) > 34f) continue
            for (b in seg.boosters) {
                if (b.kind != BoosterKind.BOUNCY || ballY > 2.4f) continue
                val dz = seg.z + b.z - ballZ
                val dx = b.x - ballX
                if (dx * dx + dz * dz < 3.4f * 3.4f && ballY < 1.6f) {
                    ballAir = true
                    ballSlam = false
                    ballVy = PhysicsConfig.PAD_VY * jumpMult * 1.35f
                    ballSquash = 0f
                    dustBurst()
                    audio.sfxLaunch(true)
                }
            }
            for (o in seg.obstacles) {
                if (ballY - PhysicsConfig.BALL_R > o.top) continue
                if (o.kind == ObstacleKind.BAR && duckTimer > 0f) continue
                if (hits(o.x, seg.z + o.z, o.hitRadius + PhysicsConfig.BALL_R * 0.9f)) {
                    crash()
                    return
                }
            }
            for (p in seg.pickups) {
                if (!p.visible) continue
                if (abs(p.y - ballY) > 1.2f) continue
                if (hits(p.x, seg.z + p.z, PhysicsConfig.PICK_R)) {
                    p.visible = false
                    runGems += 1
                    charge += 0.55f
                    save = save.copy(gems = save.gems + 1)
                    audio.sfxGem()
                }
            }
        }
    }

    private fun crash() {
        if (mode != GameMode.PLAYING) return
        mode = GameMode.FALLING
        crashT = 0f
        dragging = false
        targetX = ballX.coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
        ballVy = 3.2f * (PhysicsConfig.BOUNCE_MULTIPLIER / 0.3f)
        listener.onVibrate(110L)
        audio.sfxSmash()
    }

    private fun endRun() {
        mode = GameMode.OVER
        val finalScore = score.toInt()
        val isBest = finalScore > save.best
        val newCrowns = save.crowns + (finalScore / 10)
        val newBest = if (isBest) finalScore else save.best
        val lvBestMap = save.levelBest.toMutableMap()
        if (finalScore > (lvBestMap[save.level] ?: 0)) {
            lvBestMap[save.level] = finalScore
        }
        save = save.copy(
            best = newBest,
            crowns = newCrowns,
            levelBest = lvBestMap
        )
        overTitle = if (isBest) "New best!" else "Crash!"
        if (isBest) {
            emoteName = "celebrate"
            emoteT = 1.8f
        }
        listener.onSaveMutated(save)
        listener.onRunEnded(finalScore, runGems, isBest)
        emitHud(force = true)
    }

    private fun hits(ox: Float, oz: Float, radius: Float): Boolean {
        val dx = ox - ballX
        val dz = oz - ballZ
        return dx * dx + dz * dz < radius * radius
    }

    private fun dustBurst() {
        dustX = ballX
        dustZ = ballZ
        dustLife = 0.4f
    }

    private fun updateDust(dt: Float) {
        if (dustLife <= 0f) return
        dustLife = max(0f, dustLife - dt)
        dustX = ballX
        dustZ = ballZ
    }

    private fun currentTrail() = GameCatalog.TRAILS.find { it.id == save.trail } ?: GameCatalog.TRAILS[0]

    private fun spawnTrailDot() {
        val def = currentTrail()
        if (def.colors.isEmpty()) return
        val dot = trailPool[trailIndex++ % trailPool.size]
        val kind = def.kind
        dot.kind = kind
        dot.color = def.colors[Random.nextInt(def.colors.size)]
        dot.opacity = when (kind) {
            TrailKind.BUBBLE -> 0.75f
            TrailKind.DRIZZLE -> 0.80f
            else -> 0.95f
        }
        dot.rotZ = when (kind) {
            TrailKind.HEART -> rand(-0.25f, 0.25f)
            TrailKind.DRIZZLE -> 0f
            TrailKind.FIREWORK -> rand(0f, (2.0 * PI).toFloat())
            else -> rand(0f, PI.toFloat())
        }
        dot.x = ballX + rand(-0.9f, 0.9f)
        dot.y = ballY + rand(-0.95f, -0.45f)
        dot.z = ballZ + rand(0.5f, 1.1f)
        dot.size = def.size * rand(0.75f, 1.25f)
        dot.life = def.life
        dot.maxLife = def.life
        dot.rise = when (kind) {
            TrailKind.BUBBLE -> 0.6f
            TrailKind.FIREWORK -> 0.7f
            TrailKind.HEART -> 0.45f
            TrailKind.DRIZZLE -> 0.2f
            else -> 0.35f
        }
        dot.active = true
    }

    private fun updateTrail(dt: Float) {
        for (dot in trailPool) {
            if (!dot.active) continue
            dot.life -= dt
            if (dot.life <= 0f) {
                dot.active = false
                continue
            }
            dot.y += dt * dot.rise
        }
    }

    private fun spinObstacles(dt: Float) {
        for (seg in segments) {
            for (o in seg.obstacles) {
                if (o.spinZ != 0f) o.rotY += o.spinZ * dt
            }
        }
    }

    private fun spinGems(dt: Float) {
        for (seg in segments) {
            for (p in seg.pickups) {
                if (p.visible) p.rotZ += dt * 1.1f
            }
        }
    }

    private fun updateCamera(dt: Float) {
        val wx: Float; val wy: Float; val wz: Float
        val lx: Float; val ly: Float; val lz: Float
        if (mode == GameMode.PLINKO) {
            wx = 0f; wy = 15.5f; wz = 13.5f
            lx = 0f; ly = 5.4f; lz = -4f
        } else if (mode == GameMode.MENU || (mode == GameMode.INTRO && introT < PhysicsConfig.INTRO_LOOK)) {
            wx = sin(t * 0.35f) * 1.8f; wy = 4.2f; wz = 10.5f
            lx = 0f; ly = 1.1f; lz = -1f
        } else if (mode == GameMode.FALLING || mode == GameMode.OVER) {
            val base = PhysicsConfig.groundY(ballX) + PhysicsConfig.BALL_R
            wx = ballX * 0.55f
            wy = base + PhysicsConfig.CAM_FOLLOW_HEIGHT + PhysicsConfig.groundY(ballX) * 0.9f
            wz = ballZ + PhysicsConfig.CAM_FOLLOW_DISTANCE
            lx = ballX * 0.85f; ly = base + 0.6f; lz = ballZ - 8f
        } else {
            val base = PhysicsConfig.groundY(ballX) + PhysicsConfig.BALL_R
            val rise = max(0f, ballY - base)
            wx = ballX * 0.55f
            wy = base + PhysicsConfig.CAM_FOLLOW_HEIGHT + PhysicsConfig.groundY(ballX) * 0.9f + rise * 0.45f
            wz = ballZ + PhysicsConfig.CAM_FOLLOW_DISTANCE
            lx = ballX * 0.85f; ly = base + 0.6f + rise * 0.55f; lz = ballZ - 8f
        }
        val ease = 1f - exp(-dt / max(PhysicsConfig.CAM_SMOOTHING, 0.02f))
        camPos[0] += (wx - camPos[0]) * ease
        camPos[1] += (wy - camPos[1]) * ease
        camPos[2] += (wz - camPos[2]) * ease
        camLook[0] += (lx - camLook[0]) * ease
        camLook[1] += (ly - camLook[1]) * ease
        camLook[2] += (lz - camLook[2]) * ease
    }

    private fun worldXUnderFinger(clientX: Float): Float {
        val viewX = ballX * 0.85f
        val halfSpan = PhysicsConfig.STEER_LIMIT * 1.45f
        val u = (clientX / viewWidth - 0.5f) * 2f
        return (viewX + u * halfSpan).coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
    }

    private fun padUnderFinger(clientX: Float, clientY: Float): Pair<BoosterObj, Float>? {
        val wantX = worldXUnderFinger(clientX)
        var best: Pair<BoosterObj, Float>? = null
        var bestD = 81f
        for (seg in segments) {
            for (b in seg.boosters) {
                if (b.kind != BoosterKind.PAD) continue
                val worldZ = seg.z + b.z
                val dz = worldZ - ballZ
                if (dz < -4f || dz > 26f) continue
                val dx = b.x - wantX
                val dz2 = dz - 6f
                val d = dx * dx + dz2 * dz2
                if (d < bestD) {
                    bestD = d
                    best = b to worldZ
                }
            }
        }
        return best
    }

    private fun applyTheme(index: Int, silent: Boolean) {
        val safeIdx = ((index % GameCatalog.THEMES.size) + GameCatalog.THEMES.size) % GameCatalog.THEMES.size
        activeThemeIndex = safeIdx
        val th = GameCatalog.THEMES[safeIdx]
        hexToRgb(th.fogColor, fogTargetRgb)
        hexToRgb(th.waterColor, waterTargetRgb)
        hexToRgb(th.hurdle, hurdleTargetRgb)
        hexToRgb(th.skyTint, skyTintTargetRgb)
        skyTintTargetRgb[0] *= worldSkyRgb[0]
        skyTintTargetRgb[1] *= worldSkyRgb[1]
        skyTintTargetRgb[2] *= worldSkyRgb[2]
        gravMult = th.grav
        jumpMult = th.jump

        if (silent) {
            fogTargetRgb.copyInto(fogRgb)
            waterTargetRgb.copyInto(waterRgb)
            hurdleTargetRgb.copyInto(hurdleRgb)
            skyTintTargetRgb.copyInto(skyTintRgb)
        } else {
            listener.onToast("Stage ${safeIdx + 1}: ${th.name}")
        }
    }

    private fun resetWorld() {
        var z = PhysicsConfig.WORLD_START_Z
        for (seg in segments) {
            seg.z = z
            fillSegment(seg)
            z -= PhysicsConfig.SEG_LEN
        }
        rearZ = PhysicsConfig.WORLD_START_Z - (PhysicsConfig.SEG_COUNT - 1) * PhysicsConfig.SEG_LEN
    }

    private fun recycle() {
        for (seg in segments) {
            if (seg.z <= ballZ + 28f) continue
            seg.z = rearZ - PhysicsConfig.SEG_LEN
            rearZ = seg.z
            fillSegment(seg)
        }
    }

    private fun fillSegment(seg: TrackSegment) {
        seg.obstacles.clear()
        seg.boosters.clear()
        seg.pickups.clear()
        seg.scenery.clear()

        val lv = save.currentLevel()
        val treeKind = GameCatalog.LEVEL_TREES[lv.themeIndex % GameCatalog.LEVEL_TREES.size]
        val halfW = PhysicsConfig.HALF_W

        // Side walkways + deck ramps
        for (s in intArrayOf(-1, 1)) {
            seg.scenery.add(SceneryObj(SceneryKind.SIDE_WALK, 0f, 0f, 0f, side = s))
            if (Random.nextFloat() < 0.4f) {
                seg.scenery.add(SceneryObj(SceneryKind.DECK_RAMP, 0f, 0f, rand(-7f, 7f), side = s))
            }
        }
        // Terraces
        for (s in intArrayOf(-1, 1)) {
            if (Random.nextFloat() < 0.3f) {
                val tz = rand(-6f, 6f)
                seg.scenery.add(SceneryObj(SceneryKind.TERRACE, 0f, 0f, tz, side = s))
                val dx = s * (halfW + 2.6f)
                if (Random.nextFloat() < 0.75f) seg.scenery.add(SceneryObj(SceneryKind.CANE_COLUMN, dx, 2.5f, tz))
                if (Random.nextFloat() < 0.6f) seg.scenery.add(SceneryObj(SceneryKind.CANDY_TREE, dx + rand(-1f, 1f), 2.5f, tz + rand(-2f, 2f), rand(0.8f, 1f), treeKind = treeKind))
            }
        }
        // Poster
        if (Random.nextFloat() < 0.45f) {
            val s = sideSign()
            seg.scenery.add(SceneryObj(SceneryKind.POSTER, s * (halfW + 4.9f), 0f, rand(-6f, 6f), side = s, rotY = if (s > 0) -0.35f else 0.35f))
        }
        // Candy hills
        if (Random.nextFloat() < 0.85f) seg.scenery.add(SceneryObj(SceneryKind.CANDY_HILL, sideSign() * rand(24f, 34f), 0f, rand(-8f, 8f), rand(6f, 10f), variant = Random.nextInt(3)))
        if (Random.nextFloat() < 0.55f) seg.scenery.add(SceneryObj(SceneryKind.CANDY_HILL, sideSign() * rand(34f, 48f), 0f, rand(-8f, 8f), rand(9f, 15f), variant = Random.nextInt(3)))

        // Sweets on walkways
        for (s in intArrayOf(-1, 1)) {
            val dx = s * (halfW + 4.3f)
            if (Random.nextFloat() < 0.7f) seg.scenery.add(SceneryObj(SceneryKind.LOLLIPOP_DECOR, dx + rand(-0.3f, 0.3f), PhysicsConfig.DECK_TOP, rand(-7f, 7f), rand(0.7f, 0.95f), variant = Random.nextInt(2)))
            if (Random.nextFloat() < 0.6f) seg.scenery.add(SceneryObj(SceneryKind.GUMDROP_DECOR, dx + rand(-0.3f, 0.3f), PhysicsConfig.DECK_TOP, rand(-7f, 7f), rand(0.6f, 0.9f), variant = Random.nextInt(5)))
            if (Random.nextFloat() < 0.35f) seg.scenery.add(SceneryObj(SceneryKind.MARSHMALLOW_DECOR, dx + rand(-0.3f, 0.3f), PhysicsConfig.DECK_TOP, rand(-7f, 7f), rand(0.6f, 0.9f)))
        }

        // Cake stands/shelves
        for (s in intArrayOf(-1, 1)) {
            if (Random.nextFloat() < 0.65f) seg.scenery.add(SceneryObj(SceneryKind.SHELF, s * rand(15.5f, 19.5f), rand(2.2f, 2.9f), rand(-6f, 6f), side = s))
            if (Random.nextFloat() < 0.35f) seg.scenery.add(SceneryObj(SceneryKind.SHELF, s * rand(15.5f, 19.5f), rand(4.6f, 5.4f), rand(-6f, 6f), side = s))
        }

        if (Random.nextFloat() < 0.7f) seg.scenery.add(SceneryObj(SceneryKind.GINGER_HOUSE, sideSign() * rand(15f, 22f), 0f, rand(-8f, 8f), rand(1f, 1.4f), rotY = rand(-0.3f, 0.3f)))
        if (Random.nextFloat() < 0.85f) seg.scenery.add(SceneryObj(SceneryKind.CANDY_TREE, sideSign() * rand(14f, 20f), 0f, rand(-8.5f, 8.5f), rand(1f, 1.4f), treeKind = treeKind))
        if (Random.nextFloat() < 0.6f) seg.scenery.add(SceneryObj(SceneryKind.CANDY_TREE, sideSign() * rand(19f, 26f), 0f, rand(-8.5f, 8.5f), rand(1.1f, 1.6f), treeKind = GameCatalog.LEVEL_TREES[Random.nextInt(GameCatalog.LEVEL_TREES.size)]))
        if (Random.nextFloat() < 0.5f) seg.scenery.add(SceneryObj(SceneryKind.ICE_CREAM, sideSign() * rand(26f, 38f), 0f, rand(-9f, 9f), rand(1.2f, 1.8f), variant = Random.nextInt(4)))
        if (Random.nextFloat() < 0.4f) seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CLUSTER, sideSign() * rand(13f, 17f), 0f, rand(-9f, 9f), rand(0.9f, 1.3f), variant = Random.nextInt(2)))
        if (Random.nextFloat() < 0.35f) seg.scenery.add(SceneryObj(SceneryKind.CUPCAKE, sideSign() * rand(16f, 23f), 0f, rand(-9f, 9f), rand(0.9f, 1.3f)))
        if (Random.nextFloat() < 0.3f) seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR, sideSign() * rand(13f, 17f), 0f, rand(-9f, 9f), rand(1f, 1.5f), rotY = rand(-0.4f, 0.4f)))
        if (Random.nextFloat() < 0.4f) seg.scenery.add(SceneryObj(SceneryKind.CAKE_ISLET, sideSign() * rand(28f, 42f), 0f, rand(-6f, 6f)))
        if (Random.nextFloat() < 0.3f) seg.scenery.add(SceneryObj(SceneryKind.CANE_COLUMN, sideSign() * rand(16f, 20f), 0f, rand(-7f, 7f)))
        if (Random.nextFloat() < 0.5f) seg.scenery.add(SceneryObj(SceneryKind.BUSH, sideSign() * rand(13f, 18f), 0f, rand(-8.5f, 8.5f), rand(0.9f, 1.3f)))

        // Gate check
        val d0 = -seg.z
        val k = ceil(d0 / PhysicsConfig.TIER_DIST).toInt()
        if (k >= 1) {
            val bigK = k * PhysicsConfig.TIER_DIST
            if (bigK > d0 && bigK <= d0 + PhysicsConfig.SEG_LEN) {
                seg.scenery.add(SceneryObj(SceneryKind.GATE, 0f, 0f, d0 - bigK, variant = lv.themeIndex))
            }
        }

        // Gem line
        val baseX = rand(-5.5f, 5.5f)
        val startZ = rand(-6f, 6f)
        val count = rand(3f, 5f).roundToInt()
        for (i in 0 until count) {
            val gx = (baseX + sin(i * 0.8f) * 0.9f).coerceIn(-6.6f, 6.6f)
            val gy = 1.15f + sin(i * 0.9f) * 0.15f
            seg.pickups.add(PickupObj(PickupKind.COIN, gx, gy, startZ - i * 2.2f))
        }

        // Side lane coins
        for (s in intArrayOf(-1, 1)) {
            if (Random.nextFloat() > 0.6f) continue
            val z0 = rand(-5f, 5f)
            for (i in 0 until 4) {
                seg.pickups.add(PickupObj(PickupKind.COIN, s * (halfW + 1.9f) + rand(-0.2f, 0.2f), PhysicsConfig.DECK_TOP + 1.2f, z0 - i * 1.8f))
            }
        }

        // Candy cane road marker
        val caneX = sideSign() * (halfW + 2.4f)
        seg.scenery.add(SceneryObj(SceneryKind.CANDY_CANE, caneX, 0f, rand(-4f, 4f), rand(0.9f, 1.3f)))

        if (seg.z > -PhysicsConfig.SPAWN_SAFE_ZONE) return

        // Booster
        var avoidX: Float? = null
        if (Random.nextFloat() <= 0.42f) {
            val bx = rand(-4f, 4f)
            val bz = rand(-4f, 4f)
            val kind = if (Random.nextFloat() < 0.55f) BoosterKind.PAD else BoosterKind.RAMP
            seg.boosters.add(BoosterObj(kind, bx, bz))
            val n = 5
            for (i in 0 until n) {
                val u = i.toFloat() / (n - 1)
                val py = 1.2f + sin(u * PI.toFloat()) * 2.4f
                val gz = bz - (i - (n - 1) / 2f) * 2f
                seg.pickups.add(PickupObj(PickupKind.SPARK, bx, py, gz))
            }
            avoidX = bx
        }

        // Obstacles
        addObstacles(seg, avoidX)

        // Entry bouncy cupcakes
        if (seg.z > -PhysicsConfig.SPAWN_SAFE_ZONE - 40f && seg.z < -PhysicsConfig.SPAWN_SAFE_ZONE + 40f) {
            seg.boosters.add(BoosterObj(BoosterKind.BOUNCY, rand(-3f, 3f), rand(-5f, -1f), rand(0.9f, 1.2f)))
            if (Random.nextFloat() < 0.8f) {
                seg.boosters.add(BoosterObj(BoosterKind.PAD, rand(-3f, 3f), rand(-9f, -6f)))
            }
            seg.boosters.add(BoosterObj(BoosterKind.BOUNCY, rand(-3f, 3f), rand(-12f, -9f), rand(0.9f, 1.2f)))
        }
    }

    private fun addObstacles(seg: TrackSegment, avoidX: Float?) {
        val diff = (score / 2600f).coerceIn(0f, 1f)
        val count = 1 +
            (if (Random.nextFloat() < 0.35f + diff * 0.45f) 1 else 0) +
            (if (Random.nextFloat() < diff * 0.35f) 1 else 0)
        val blockers = mutableListOf<Pair<Float, Float>>()

        for (i in 0 until count) {
            val x = freeSpot(blockers, avoidX) ?: break
            val kind = ObstacleKind.entries[Random.nextInt(ObstacleKind.entries.size)]
            val (hitR, top) = when (kind) {
                ObstacleKind.FENCE -> 1.72f to 1.9f
                ObstacleKind.MACARON -> 1.02f to 1.7f
                ObstacleKind.LOLLIPOP -> 0.95f to 3.8f
                ObstacleKind.CHOCOLATE -> 1.45f to 1.95f
                ObstacleKind.CITRUS -> 0.98f to 1.95f
                ObstacleKind.CLOUD -> 1.05f to 1.6f
                ObstacleKind.BAR -> 1.60f to 2.0f
            }
            val oz = rand(-PhysicsConfig.SPAWN_Z_RANGE, PhysicsConfig.SPAWN_Z_RANGE)
            val rotY = when (kind) {
                ObstacleKind.MACARON -> rand(0f, PI.toFloat())
                ObstacleKind.CHOCOLATE -> rand(-0.22f, 0.22f)
                ObstacleKind.CLOUD -> rand(-0.3f, 0.3f)
                else -> 0f
            }
            val spinZ = if (kind == ObstacleKind.CITRUS) 2.2f else 0f
            seg.obstacles.add(
                ObstacleObj(
                    kind = kind,
                    x = x,
                    z = oz,
                    hitRadius = hitR,
                    top = top,
                    variant = Random.nextInt(3),
                    rotY = rotY,
                    spinZ = spinZ
                )
            )
            blockers.add(x to hitR)
        }

        while (seg.obstacles.size > 1 && freeLaneWidth(blockers) < PhysicsConfig.SPAWN_LANE) {
            seg.obstacles.removeAt(seg.obstacles.lastIndex)
            blockers.removeAt(blockers.lastIndex)
        }
    }

    private fun freeSpot(blockers: List<Pair<Float, Float>>, avoidX: Float?): Float? {
        for (i in 0 until 14) {
            val x = rand(-PhysicsConfig.SPAWN_MARGIN, PhysicsConfig.SPAWN_MARGIN)
            if (blockers.any { abs(it.first - x) <= PhysicsConfig.SPAWN_GAP }) continue
            if (avoidX != null && abs(avoidX - x) <= 3f) continue
            return x
        }
        return null
    }

    private fun freeLaneWidth(blockers: List<Pair<Float, Float>>): Float {
        val blocked = blockers.map { (bx, br) ->
            (bx - (br + PhysicsConfig.BALL_R * 0.9f)) to (bx + (br + PhysicsConfig.BALL_R * 0.9f))
        }.sortedBy { it.first }
        var cursor = -PhysicsConfig.HALF_W
        var best = 0f
        for ((a, b) in blocked) {
            if (a > cursor) best = max(best, a - cursor)
            cursor = max(cursor, b)
        }
        return max(best, PhysicsConfig.HALF_W - cursor)
    }

    // ------------------------------------------------------------------
    // Plinko Board & Physics
    // ------------------------------------------------------------------
    private fun buildPlinkoBoard() {
        plinkoPegs.clear()
        plinkoSlots.clear()
        var row = 0
        var y = 6.4f
        while (y > 1.2f) {
            val count = 5 + row
            for (i in 0 until count) {
                val x = (i - (count - 1) / 2f) * 1.05f * 1.4f
                if (abs(x) > 8.4f) continue
                plinkoPegs.add(PlinkoPeg(x, y, -6f + (row % 2) * 0.9f))
            }
            row += 1
            y -= 1.15f
        }
        for (i in 0 until 4) {
            val x = (i - 1.5f) * 3.4f
            plinkoSlots.add(PlinkoSlot(x, 0.55f, 1.6f, (i - 1.5f) * 0.12f))
        }
    }

    private fun showPlinko() {
        plinkoActive = true
        plinkoPhase = PlinkoPhase.BOARD
        plinkoDropT = 0f
        plinkoSlotT = 0f
        plinkoResult = ""
        plinkoSlotsHit.fill(false)
        plinkoVx = 0f; plinkoVy = 0f; plinkoSlamT = 0f
        plinkoBallX = 0f; plinkoBallY = 7.1f; plinkoBallZ = 0f
        plinkoBallVisible = false
        emitHud(force = true)
    }

    private fun dropPlinkoBall() {
        if (!plinkoActive || plinkoPhase != PlinkoPhase.BOARD) return
        plinkoPhase = PlinkoPhase.DROP
        plinkoDropT = 0f
        plinkoVx = rand(-0.6f, 0.6f)
        plinkoVy = 0f
        plinkoSlamT = 0f
        plinkoBallX = 0f; plinkoBallY = 7.1f; plinkoBallZ = 0f
        plinkoBallVisible = true
        audio.sfxPlinkoDrop()
        emitHud(force = true)
    }

    private fun onPlinkoTap() {
        if (!plinkoActive) return
        if (plinkoPhase == PlinkoPhase.BOARD) {
            dropPlinkoBall()
        } else if (plinkoPhase == PlinkoPhase.DROP && plinkoVy < 0f && plinkoSlamT <= 0f) {
            plinkoSlamT = 0.35f
            plinkoVy = -PhysicsConfig.SLAM_VY * 0.8f
            audio.sfxPlinkoSlam()
        }
    }

    private fun stepPlinko(dt: Float) {
        if (!plinkoActive) return
        plinkoBallRotX += plinkoVx * dt * 1.2f
        plinkoBallRotZ += plinkoVx * dt * 0.6f

        if (plinkoPhase == PlinkoPhase.DROP) {
            plinkoDropT += dt
            plinkoVy = max(PhysicsConfig.MAX_FALL_SPEED, plinkoVy - PhysicsConfig.GRAVITY * gravMult * dt)
            if (plinkoSlamT > 0f) {
                plinkoSlamT -= dt
                plinkoVy = min(plinkoVy, -PhysicsConfig.SLAM_VY * 0.8f)
            }
            plinkoBallY += plinkoVy * dt
            plinkoBallX = (plinkoBallX + plinkoVx * dt).coerceIn(-8.4f, 8.4f)
            plinkoBallZ = plinkoBallZ.coerceIn(-10.5f, 2.5f)

            for (peg in plinkoPegs) {
                val dx = plinkoBallX - peg.x
                val dy = plinkoBallY - peg.y
                val dz = plinkoBallZ - peg.z
                val d2 = dx * dx + dy * dy + dz * dz
                val r = 1.05f
                if (d2 < r * r && d2 > 0.0001f) {
                    val d = sqrt(d2)
                    val nx = dx / d; val ny = dy / d; val nz = dz / d
                    plinkoBallX += nx * (r - d) * 1.6f
                    plinkoBallY += ny * (r - d) * 1.6f
                    plinkoBallZ += nz * (r - d) * 1.6f
                    val dot = plinkoVx * nx + plinkoVy * ny
                    plinkoVx = (plinkoVx - 1.9f * dot * nx).coerceIn(-9f, 9f)
                    plinkoVy = min(plinkoVy - 1.9f * dot * ny, 2.5f)
                    audio.sfxPlinkoPeg()
                }
            }

            if (plinkoVy < -0.5f) {
                for (i in 0 until 4) {
                    val s = plinkoSlots[i]
                    if (abs(plinkoBallX - s.x) < 1.7f && abs(plinkoBallZ - s.z) < 2.2f && plinkoBallY < 1.4f) {
                        plinkoPhase = PlinkoPhase.DONE
                        plinkoSlotT = 0f
                        plinkoBallVisible = false
                        resolvePlinkoSlot(i)
                        audio.sfxPlinkoWin()
                        emitHud(force = true)
                        return
                    }
                }
            }

            if (plinkoBallY < -1f) {
                plinkoPhase = PlinkoPhase.BOARD
                plinkoBallVisible = false
                plinkoResult = "The ball missed. Tap to drop again."
                plinkoVx = 0f; plinkoVy = 0f; plinkoSlamT = 0f
                plinkoBallX = 0f; plinkoBallY = 7.1f; plinkoBallZ = 0f
                emitHud(force = true)
            }
        } else if (plinkoPhase == PlinkoPhase.DONE) {
            plinkoSlotT += dt
            if (plinkoSlotT > 2.6f) {
                plinkoActive = false
                plinkoPhase = PlinkoPhase.BOARD
                startGameInternal()
            }
        }
    }

    private fun resolvePlinkoSlot(index: Int) {
        plinkoSlotsHit[index] = true
        val owned = save.skins.toSet()
        if (GameCatalog.PLINKO_SKINS.all { it in owned }) {
            save = save.copy(gems = save.gems + GameCatalog.PLINKO_GEMS)
            plinkoResult = "All four skins owned. +${GameCatalog.PLINKO_GEMS} gems"
        } else {
            val pool = GameCatalog.PLINKO_SKINS.filter { it !in owned }
            val pick = pool[Random.nextInt(pool.size)]
            save = save.copy(skins = (save.skins + pick).distinct())
            plinkoResult = "New skin: ${GameCatalog.PLINKO_SKIN_NAMES[pick] ?: pick}"
        }
        listener.onSaveMutated(save)
    }

    private fun emitHud(force: Boolean) {
        val nextGoal = GameCatalog.LEVELS.map { it.goal }.firstOrNull { it > save.best } ?: 0
        val span = if (nextGoal > 0) nextGoal.toFloat() else PhysicsConfig.TIER_DIST
        val pct = ((boost / 1.5f).coerceIn(0f, 1f) * 100f).roundToInt()
        listener.onHudUpdated(
            HudSnapshot(
                mode = mode,
                score = score.toInt(),
                best = save.best,
                crowns = save.crowns,
                gemsDisplay = if (mode == GameMode.MENU) save.gems else runGems,
                runGems = runGems,
                boostPct = pct,
                progressRatio = (score / span).coerceIn(0f, 1f),
                overTitle = overTitle,
                toastId = toastSeq,
                plinkoActive = plinkoActive,
                plinkoPhase = plinkoPhase,
                plinkoSlotsHit = plinkoSlotsHit.toList(),
                plinkoResult = plinkoResult
            )
        )
    }

    private fun rand(a: Float, b: Float) = a + Random.nextFloat() * (b - a)
    private fun sideSign() = if (Random.nextBoolean()) 1 else -1
    private fun damp(cur: Float, target: Float, lambda: Float, dt: Float) =
        cur + (target - cur) * (1f - exp(-lambda * dt))

    private fun hexToRgb(hex: Int, out: FloatArray) {
        out[0] = ((hex shr 16) and 0xFF) / 255f
        out[1] = ((hex shr 8) and 0xFF) / 255f
        out[2] = (hex and 0xFF) / 255f
    }

    private fun lerpRgb(cur: FloatArray, target: FloatArray, k: Float) {
        cur[0] += (target[0] - cur[0]) * k
        cur[1] += (target[1] - cur[1]) * k
        cur[2] += (target[2] - cur[2]) * k
    }
}
