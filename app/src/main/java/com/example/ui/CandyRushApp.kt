package com.example.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import com.example.R
import com.example.data.GameMode
import com.example.engine.ActivePowerUpHud
import com.example.engine.HudSnapshot
import com.example.engine.PowerUpKind
import com.example.ui.theme.CandyPalette
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.TitanOneFontFamily
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

@SuppressLint("ClickableViewAccessibility")
@Composable
fun CandyRushApp(
    viewModel: GameViewModel,
    onPickAlbedoImage: () -> Unit,
    onPickRoughnessImage: () -> Unit,
    onPickImageTo3D: () -> Unit,
    onPick3DModel: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val hud = uiState.hud
    val isModalOpen by rememberUpdatedState(
        uiState.shopOpen || uiState.levelsOpen || uiState.dailyOpen || uiState.quitMenuOpen || uiState.grottoOpen
    )
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val exitApp = remember(activity) {
        {
            viewModel.saveAndQuit {
                activity?.finishAndRemoveTask() ?: activity?.finish()
            }
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current

    if (hud.mode == GameMode.MENU && !isModalOpen && !hud.plinkoActive) {
        BackHandler { viewModel.openQuitMenu() }
    }

    val glView = remember(context) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(3)
            setRenderer(viewModel.glRenderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            setOnTouchListener { _, event ->
                if (isModalOpen) return@setOnTouchListener false
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> viewModel.engine.onTouchDown(event.x, event.y)
                    MotionEvent.ACTION_MOVE -> viewModel.engine.onTouchMove(event.x, event.y)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> viewModel.engine.onTouchUp()
                }
                true
            }
        }
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 3D OpenGL ES 3.0 Game Canvas
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize()
        )

        // Animated Candy Arcade Frame Overlay whenever any power-up or Candy Crush Boost is active
        PowerUpScreenFrame(
            activePowerUps = hud.activePowerUps,
            candyCrushActive = hud.candyCrushActive,
            visible = hud.mode == GameMode.PLAYING
        )

        // HUD Overlay
        GameHud(
            uiState = uiState,
            onPauseClick = { viewModel.togglePause() },
            onToggleSound = { viewModel.toggleSound() },
            onQuitClick = { viewModel.openQuitMenu() }
        )

        // Start Overlay
        if (hud.mode == GameMode.MENU && !uiState.shopOpen && !uiState.levelsOpen && !uiState.dailyOpen && !uiState.quitMenuOpen) {
            StartOverlay(
                save = uiState.save,
                dailyClaimable = uiState.dailyClaimable,
                onOpenDailyAwards = { viewModel.openDailyAwards() },
                onOpenShop = { viewModel.openShop(ShopTab.SKINS) },
                onOpenCharacterLab = { viewModel.openShop(ShopTab.MAKER) },
                onOpenLevels = { viewModel.openLevels() },
                onStartPlinko = { viewModel.startPlinkoRun() },
                onStartGame = { viewModel.startGame() },
                onToggleRushMode = { viewModel.toggleRushMode() },
                onClaimLuckyDrop = { viewModel.claimLuckyDrop() }
            )
        }

        // Pause Overlay
        if (hud.mode == GameMode.PAUSED && !uiState.shopOpen && !uiState.levelsOpen && !uiState.dailyOpen && !uiState.quitMenuOpen) {
            val bestStreak = maxOf(uiState.save.bestStreak, hud.maxComboStreak)
            PauseOverlay(
                score = hud.score,
                best = hud.best,
                runGems = hud.runGems,
                maxStreak = hud.maxComboStreak,
                bestStreak = bestStreak,
                obstaclesCleared = hud.obstaclesCleared,
                candiesCrushed = hud.candiesCrushed,
                characterName = uiState.save.activeCharacterName(),
                soundEnabled = uiState.save.soundEnabled,
                musicEnabled = uiState.save.musicEnabled,
                musicVolume = uiState.save.musicVolume,
                onMusicVolumeChange = { viewModel.previewMusicVolume(it) },
                onMusicVolumeChangeFinished = { viewModel.commitMusicVolume() },
                onResume = { viewModel.togglePause() },
                onToggleSound = { viewModel.toggleSound() },
                onOpenShop = { viewModel.openShop(ShopTab.SKINS, fromPause = true) },
                onRestart = { viewModel.startGame() },
                onMainMenu = { viewModel.returnToMenu() },
                onQuitGame = { viewModel.openQuitMenu() }
            )
        }

        // Game Over Overlay
        if (hud.mode == GameMode.OVER && !uiState.shopOpen && !uiState.levelsOpen && !uiState.dailyOpen && !uiState.quitMenuOpen) {
            val bestStreak = maxOf(uiState.save.bestStreak, hud.maxComboStreak)
            val nextLocked = com.example.data.GameCatalog.LEVELS.firstOrNull { it.goal > uiState.save.best }
            GameOverOverlay(
                title = hud.overTitle,
                score = hud.score,
                best = hud.best,
                gems = hud.runGems,
                maxStreak = hud.maxComboStreak,
                bestStreak = bestStreak,
                obstaclesCleared = hud.obstaclesCleared,
                candiesCrushed = hud.candiesCrushed,
                powerUpsCollected = hud.powerUpsCollected,
                unlockedLevelName = hud.unlockedLevelName,
                nextLevelName = nextLocked?.name,
                nextLevelGoal = nextLocked?.goal ?: 0,
                onAgain = { viewModel.startGame() },
                onOpenShop = { viewModel.openShop(ShopTab.SKINS) },
                onOpenLevels = { viewModel.openLevels() },
                onQuitGame = { viewModel.openQuitMenu() }
            )
        }

        // Plinko Cutscene Overlay
        if (hud.plinkoActive) {
            PlinkoOverlay(
                hud = hud,
                prizeName = uiState.save.customCharacters.firstOrNull { it.asPrize && !it.unlocked }?.name,
                onDropBall = { viewModel.dropPlinkoBall() }
            )
        }

        // Daily Awards Modal
        if (uiState.dailyOpen) {
            DailyAwardsOverlay(
                streak = uiState.save.dailyStreak,
                nextDayIndex = uiState.dailyNextDayIndex,
                claimable = uiState.dailyClaimable,
                prizeName = uiState.save.customCharacters.firstOrNull { it.asPrize && !it.unlocked }?.name,
                onClaim = { viewModel.claimDailyReward() },
                onClose = { viewModel.closeDailyAwards() }
            )
        }

        // Levels Overlay
        if (uiState.levelsOpen) {
            LevelsOverlay(
                save = uiState.save,
                plushThumb = uiState.plushThumb,
                onSelectLevel = { viewModel.chooseLevel(it) },
                onSaveAndQuit = exitApp,
                onBack = { viewModel.closeLevels() }
            )
        }

        // Quit Menu Overlay
        if (uiState.quitMenuOpen) {
            val curLv = uiState.save.currentLevel()
            QuitMenuOverlay(
                activeLevelName = "Lv.${curLv.index + 1} · ${curLv.name}",
                bestScore = uiState.save.best,
                gems = uiState.save.gems,
                dailyStreak = uiState.save.dailyStreak,
                inRun = hud.mode != GameMode.MENU,
                onStay = { viewModel.closeQuitMenu() },
                onChooseLevel = {
                    viewModel.closeQuitMenu()
                    viewModel.openLevels(fromQuit = true)
                },
                onMainMenu = { viewModel.returnToMenu() },
                onExitApp = exitApp
            )
        }

        // Shop & Character Lab Overlay
        if (uiState.shopOpen) {
            ShopOverlay(
                uiState = uiState,
                makerRenderer = viewModel.makerPreviewRenderer,
                onClose = { viewModel.closeShop() },
                onSelectTab = { viewModel.selectShopTab(it) },
                onChooseSkinOrTrail = { isSkin, id -> viewModel.chooseSkinOrTrail(isSkin, id) },
                onChoosePet = { id -> viewModel.choosePet(id) },
                onOpenGrotto = { viewModel.openGrotto() },
                onPlayAsPuff = { viewModel.playAsPuff() },
                onChooseCharSkin = { viewModel.chooseCharSkin(it) },
                onCloseCharSkins = { viewModel.closeCharSkins() },
                onSelectViewerModel = { viewModel.viewerSelectModel(it) },
                onOpenModelViewer = { viewModel.openModelViewer(it) },
                onCloseViewer = { viewModel.viewerClose() },
                onViewerChooseSkin = { viewModel.viewerChooseSkin(it) },
                onViewerChoosePuffSkin = { viewModel.viewerChoosePuffSkin(it) },
                onTargetModel = { viewModel.labTargetModel(it) },
                onApplySkinToTarget = { viewModel.labApplySkinToTarget() },
                onToggleUvMap = { viewModel.toggleLabUvMap() },
                onDeleteCustomChar = { viewModel.deleteCustomCharacter(it) },
                onEditCustomChar = { viewModel.editCustomCharacter(it) },
                onCreateFromImage = {
                    viewModel.selectShopTab(ShopTab.MAKER)
                    viewModel.setLabSourceMode(LabSourceMode.FROM_IMAGE)
                },
                onChooseWorld = { key, id -> viewModel.chooseWorldItem(key, id) },
                onSetLabSourceMode = { viewModel.setLabSourceMode(it) },
                onSetLabName = { viewModel.setLabCharacterName(it) },
                onSetLabImageStyle = { viewModel.setLabImageStyle(it) },
                onSetLabUnlockType = { viewModel.setLabUnlockType(it) },
                onSetLabUnlockTarget = { viewModel.setLabUnlockTarget(it) },
                onToggleLabAsPrize = { viewModel.toggleLabAsPrize() },
                onToggleKeepOriginalTexture = { viewModel.setLabKeepOriginalTexture(it) },
                onToggleLabKeepModelEyes = { viewModel.toggleLabKeepModelEyes() },
                onSetLabUvMode = { viewModel.setLabUvMode(it) },
                onToggleLabFlipV = { viewModel.toggleLabFlipV() },
                onSelectMakerPalette = { viewModel.selectMakerPalette(it) },
                onPickMakerColor = { viewModel.setMakerColor(it) },
                onSetRecolorMode = { viewModel.setRecolorMode(it) },
                onSetTintStrength = { viewModel.setTintStrength(it) },
                onRandomSkinTone = { viewModel.randomSkinTone() },
                onToggleTwoTone = { viewModel.setTwoTone(it) },
                onPickTopColor = { viewModel.setTwoToneTop(it) },
                onPickBottomColor = { viewModel.setTwoToneBottom(it) },
                onPick3DModel = onPick3DModel,
                onPickImageTo3D = onPickImageTo3D,
                onPickAlbedoImage = onPickAlbedoImage,
                onPickRoughnessImage = onPickRoughnessImage,
                onSelectPattern = { viewModel.selectPattern(it) },
                onSetPatternCategory = { viewModel.setPatternCategory(it) },
                onCyclePatternTile = { viewModel.cyclePatternTile() },
                onTogglePatternBump = { viewModel.togglePatternBump() },
                onTogglePatternSpin = { viewModel.togglePatternSpin() },
                onTogglePatternKeepEyes = { viewModel.togglePatternKeepEyes() },
                onSaveBumpPng = { viewModel.saveMakerBumpPngToPictures() },
                onSaveAll32Sheet = { viewModel.saveAll32AtlasToPictures() },
                onSaveAll12UvSkins = { viewModel.saveAll12UvSkinsToPictures() },
                onCreateCharacter = { viewModel.createAndAddCharacter() },
                onSaveMakerPng = { viewModel.saveMakerPngToPictures() }
            )
        }

        // Candy-Static Grotto Overlay (opened from the shop's Pets tab)
        if (uiState.grottoOpen) {
            GrottoOverlay(
                uiState = uiState,
                onClose = { viewModel.closeGrotto() },
                onBondCopy = { key -> viewModel.bondCompanionCopy(key) },
                onPerformDuet = { youngId, raisedId -> viewModel.performStaticDuet(youngId, raisedId) }
            )
        }

        // Stage & Unlock Toast (rendered above overlays so lab/gameplay feedback is always visible)
        StageToastBanner(message = uiState.toastMessage)
    }
}

/** Bonus feedback stays in the lower play area, clear of the score and multiplier HUD. */
private val calloutSpots: List<Alignment> = listOf(
    BiasAlignment(0f, 0.34f),
    BiasAlignment(-0.28f, 0.25f),
    BiasAlignment(0.28f, 0.25f),
    BiasAlignment(0f, 0.48f)
)

/** 1 during the day, 0 during the night, matching the sky day and night cycle. */
private fun uiDayAmount(t: Float): Float {
    fun smooth(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }
    return when {
        t < 0.08f -> smooth((t + 0.08f) / 0.16f)
        t <= 0.42f -> 1f
        t < 0.58f -> 1f - smooth((t - 0.42f) / 0.16f)
        t <= 0.92f -> 0f
        else -> smooth((t - 0.92f) / 0.16f)
    }
}

/** Small HUD badge that shows the current time of day: sun by day, moon at night, with a clock ring. */
@Composable
private fun TimeOfDayBadge(hud: HudSnapshot, modifier: Modifier = Modifier) {
    val phase = if (hud.fixedNight) 0.75f else ((hud.dayCycle % 1f) + 1f) % 1f
    val day = if (hud.fixedNight) 0f else uiDayAmount(phase)
    val isNight = day < 0.35f
    val isTwilight = day >= 0.35f && day < 0.85f
    val label = when {
        hud.fixedNight || isNight -> "Night"
        isTwilight && phase in 0.38f..0.62f -> "Sunset"
        isTwilight -> "Sunrise"
        else -> "Day"
    }
    val badgeBrush = when {
        hud.fixedNight || isNight -> Brush.verticalGradient(listOf(Color(0xFF1B1F52), Color(0xFF322A7A)))
        isTwilight -> Brush.verticalGradient(listOf(Color(0xFFFF9E6B), Color(0xFFB4569A)))
        else -> Brush.verticalGradient(listOf(Color(0xFF7BD8FF), Color(0xFF3E8FE0)))
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(badgeBrush)
            .border(2.5.dp, Color.White, CircleShape)
            .semantics { contentDescription = "Time of day: $label" }
            .testTag("time_of_day_badge"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            val stroke = 2.2.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val ringR = (size.minDimension - stroke) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val ringCol = when {
                hud.fixedNight || isNight -> Color(0xFFBFD4FF)
                isTwilight -> Color(0xFFFFF0D0)
                else -> Color(0xFFFFE98A)
            }
            drawArc(
                color = Color.White.copy(alpha = 0.30f),
                startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = ringCol,
                startAngle = -90f, sweepAngle = (phase * 360f).coerceAtLeast(8f), useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(width = stroke * 1.35f, cap = StrokeCap.Round)
            )
            // Marker dot on the day clock ring.
            val ang = (-90.0 + phase * 360.0) * PI / 180.0
            val mx = center.x + cos(ang).toFloat() * ringR
            val my = center.y + sin(ang).toFloat() * ringR
            drawCircle(color = Color.White, radius = stroke * 0.85f, center = Offset(mx, my))
            if (hud.fixedNight || isNight) {
                // Pale moon with craters and a small star.
                val moonCol = Color(0xFFFFF3C4)
                val mr = ringR * 0.42f
                drawCircle(color = moonCol.copy(alpha = 0.25f), radius = mr * 1.5f, center = center)
                drawCircle(color = moonCol, radius = mr, center = center)
                drawCircle(color = Color(0xFFD8C79E), radius = mr * 0.24f, center = Offset(center.x - mr * 0.35f, center.y - mr * 0.22f))
                drawCircle(color = Color(0xFFD8C79E), radius = mr * 0.17f, center = Offset(center.x + mr * 0.32f, center.y + mr * 0.30f))
                drawCircle(color = Color(0xFFD8C79E), radius = mr * 0.13f, center = Offset(center.x - mr * 0.02f, center.y + mr * 0.46f))
                drawCircle(color = Color.White, radius = 1.5.dp.toPx(), center = Offset(center.x + ringR * 0.52f, center.y - ringR * 0.50f))
            } else {
                val sunCol = if (isTwilight) Color(0xFFFFB347) else Color(0xFFFFE45C)
                val core = ringR * 0.34f
                val rayIn = core * 1.45f
                val rayOut = core * 2.15f
                for (i in 0 until 8) {
                    val a = i * (PI / 4.0) + 0.3927
                    val sx = center.x + cos(a).toFloat() * rayIn
                    val sy = center.y + sin(a).toFloat() * rayIn
                    val ex = center.x + cos(a).toFloat() * rayOut
                    val ey = center.y + sin(a).toFloat() * rayOut
                    drawLine(color = sunCol, start = Offset(sx, sy), end = Offset(ex, ey), strokeWidth = 1.9.dp.toPx(), cap = StrokeCap.Round)
                }
                drawCircle(color = Color(0x55FFD166), radius = core * 1.5f, center = center)
                drawCircle(color = sunCol, radius = core, center = center)
                drawCircle(color = Color.White.copy(alpha = 0.55f), radius = core * 0.42f, center = Offset(center.x - core * 0.26f, center.y - core * 0.26f))
            }
        }
    }
}

@Composable
private fun GameHud(
    uiState: CandyUiState,
    onPauseClick: () -> Unit,
    onToggleSound: () -> Unit,
    onQuitClick: () -> Unit
) {
    val hud = uiState.hud
    val isMenu = hud.mode == GameMode.MENU
    val isInRun = hud.mode == GameMode.INTRO || hud.mode == GameMode.PLAYING || hud.mode == GameMode.PAUSED || hud.mode == GameMode.FALLING
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        val compactHud = compactHudForViewport(maxWidth.value, maxHeight.value, LocalDensity.current.fontScale)
        if (isMenu) {
            // Top-Left Sound + Quit buttons on Menu
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SoundCircleButton(
                    soundEnabled = uiState.save.soundEnabled,
                    musicEnabled = uiState.save.musicEnabled,
                    onClick = onToggleSound
                )
                QuitCircleButton(onClick = onQuitClick)
            }
            // Top-Right summary pills on Menu: placed under the sound/quit row so they never overlap it
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CandyOutlinedText(
                    text = "Best ${nf.format(hud.best)}",
                    fontSize = 20.sp,
                    fontFamily = FredokaFontFamily,
                    fillColors = listOf(Color.White, Color(0xFFFFF3B0)),
                    outlineColor = Color(0xFF143566),
                    strokeWidthDp = 2.6.dp
                )
                StatPill(value = hud.crowns.toString(), icon = "👑")
                StatPill(value = hud.gemsDisplay.toString(), icon = "🪙")
            }
        } else if (isInRun) {
            // Top-Left Cluster: purple SCORE pill, multiplier pill with candy icons, coin pill, power-ups
            val multLabel = stringResource(R.string.label_multiplier)
            Column(
                modifier = Modifier.align(Alignment.TopStart).widthIn(max = if (compactHud) 166.dp else 260.dp),
                verticalArrangement = Arrangement.spacedBy(if (compactHud) 4.dp else 6.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xF51B0F3A),
                    border = BorderStroke(3.5.dp, Color(0xFFFFE98A)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.semantics {
                        contentDescription = "Score ${nf.format(hud.score)}"
                    }
                ) {
                    CandyPopScoreText(
                        score = hud.score,
                        fontSize = if (compactHud) 22.sp else 28.sp,
                        fontFamily = TitanOneFontFamily,
                        modifier = Modifier.padding(horizontal = if (compactHud) 9.dp else 14.dp, vertical = 5.dp)
                    )
                }

                val multBorderColor = when {
                    hud.candyCrushActive -> CandyPalette.GoldTop
                    hud.multiplier >= 4 -> Color(0xFFFF7AD9)
                    hud.multiplier >= 2 -> Color(0xFF6EF5A8)
                    else -> Color.White
                }
                val multScale by animateFloatAsState(
                    targetValue = if (hud.comboCalloutId > 0L && hud.comboStreak > 0) 1.04f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "multScale"
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (hud.candyCrushActive) Color(0xF2FF4D9E) else Color(0xF0A06BFF),
                    border = BorderStroke(3.dp, multBorderColor),
                    shadowElevation = 5.dp,
                    modifier = Modifier
                        .semantics {
                            contentDescription = "Multiplier ${hud.multiplier} times, ${hud.comboStreak} combo streak"
                        }
                        .testTag("combo_multiplier_card")
                        .graphicsLayer {
                            scaleX = multScale
                            scaleY = multScale
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = if (compactHud) 5.dp else 9.dp, vertical = 3.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (compactHud) 4.dp else 9.dp)
                        ) {
                            val candyColors = listOf(
                                Color(0xFFFF4D8D),
                                Color(0xFFB366FF),
                                Color(0xFF4BE06F),
                                Color(0xFF3FD4FF)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                candyColors.forEachIndexed { idx, col ->
                                    WrappedCandyGlyph(
                                        color = col,
                                        active = idx < hud.multiplierCandies,
                                        modifier = Modifier.size(if (compactHud) 11.dp else 15.dp)
                                    )
                                }
                            }
                            CandyBouncingText(
                                text = "x${hud.multiplier}",
                                fontSize = if (compactHud) 14.sp else 17.sp,
                                fontFamily = FredokaFontFamily,
                                fillColors = listOf(Color(0xFFFFF9AD), Color(0xFFFFC138)),
                                outlineColor = Color(0xFF4A1242),
                                bounceDp = 2f,
                                tiltDeg = 3f,
                                rainbow = hud.candyCrushActive,
                                strokeWidthDp = 2.5.dp
                            )
                        }
                        Row(
                            modifier = Modifier.width(if (compactHud) 126.dp else 150.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = multLabel.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (compactHud) 9.sp else 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = Color.White
                            )
                            if (hud.comboStreak > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (hud.candyCrushActive) Color(0xFFFF4D8D) else Color(0x66551D7A)
                                ) {
                                    Text(
                                        text = "${hud.comboStreak}🔥",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = if (compactHud) 11.sp else 12.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        if (hud.comboRank.isNotEmpty() || hud.comboStreak > 0) {
                            Row(
                                modifier = Modifier.width(if (compactHud) 126.dp else 150.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (hud.comboRank.isNotEmpty()) {
                                    Text(
                                        text = hud.comboRank,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = if (compactHud) 11.sp else 15.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (hud.candyCrushActive) CandyPalette.GoldTop else Color(0xFFE6FBFF)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = if (hud.comboRank.isNotEmpty()) 6.dp else 0.dp)
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0x440B1328))
                                ) {
                                    val timerFrac = hud.streakTimerRatio.coerceIn(0f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(timerFrac)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(Color(0xFFFF7AE0), CandyPalette.GoldTop, Color(0xFF5EE8FF))
                                                )
                                            )
                                    )
                                }
                            }
                        }
                    }
                }

                // Lilac coin pill with gold coin and bouncing count
                val gemPop = remember { Animatable(1f) }
                LaunchedEffect(hud.gemsDisplay) {
                    if (hud.gemsDisplay > 0) {
                        gemPop.snapTo(1.22f)
                        gemPop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xF0C9A8FF),
                    border = BorderStroke(3.dp, Color.White),
                    shadowElevation = 5.dp
                ) {
                    Row(
                        modifier = Modifier.padding(start = 5.dp, end = 11.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GoldCoinBadge(modifier = Modifier.size(22.dp))
                        CandyBouncingText(
                            text = nf.format(hud.gemsDisplay),
                            fontSize = if (compactHud) 14.sp else 18.sp,
                            fillColors = listOf(Color.White, Color(0xFFFFEEA0)),
                            outlineColor = Color(0xFF4B1F7A),
                            bounceDp = 3f,
                            tiltDeg = 5f,
                            strokeWidthDp = 3.5.dp,
                            modifier = Modifier.graphicsLayer {
                                scaleX = gemPop.value
                                scaleY = gemPop.value
                            }
                        )
                    }
                }

                // Active Candy Power-Up Badges with live countdown timer bars
                if (hud.activePowerUps.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("active_powerups_column")
                    ) {
                        hud.activePowerUps.forEach { power ->
                            ActivePowerUpBadge(power = power)
                        }
                    }
                }

                // Keep the Candy Crush banner inside the left HUD stack, below the
                // multiplier and rewards. It no longer floats across the top-center
                // where it could cover the multiplier or the pause/sound controls.
                AnimatedVisibility(
                    visible = hud.candyCrushActive,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.85f),
                    exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.9f),
                    modifier = Modifier.testTag("candy_crush_active_banner")
                ) {
                    val pulse = rememberInfiniteTransition(label = "crushPulse")
                    val alphaPulse by pulse.animateFloat(
                        initialValue = 0.86f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                        label = "crushAlpha"
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Transparent,
                        border = BorderStroke(2.dp, Color.White),
                        shadowElevation = 6.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFFFF4D9E).copy(alpha = alphaPulse),
                                            Color(0xFFFFB830).copy(alpha = alphaPulse),
                                            Color(0xFF4BE0FF).copy(alpha = alphaPulse)
                                        )
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                        ) {
                            CandyBouncingText(
                                text = stringResource(R.string.label_candy_crush_active),
                                fontSize = if (compactHud) 16.sp else 24.sp,
                                outlineColor = Color(0xFF4D093A),
                                bounceDp = 4f,
                                tiltDeg = 8f,
                                rainbow = true,
                                strokeWidthDp = 3.dp
                            )
                        }
                    }
                }
            }

            // Place-your-finger prompt: shown only inside the run, before it starts
            if (hud.mode == GameMode.INTRO && !uiState.shopOpen && !uiState.levelsOpen && !uiState.dailyOpen && !uiState.quitMenuOpen) {
                PixelPanel(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp)) {
                    CandyBouncingText(
                        text = stringResource(R.string.hint_place_finger),
                        fontSize = 18.sp,
                        fontFamily = FredokaFontFamily,
                        fillColors = listOf(Color.White, Color(0xFFFFD8EF)),
                        outlineColor = Color(0xFF28164F),
                        bounceDp = 2f,
                        tiltDeg = 0f,
                        strokeWidthDp = 3.dp
                    )
                }
            }

            // Top-Right Cluster: blue distance pill + candy-cane pause ring
            Column(
                modifier = Modifier.align(Alignment.TopEnd).widthIn(max = if (compactHud) 122.dp else 210.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimeOfDayBadge(
                        hud = hud,
                        modifier = Modifier.size(36.dp)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFFA8E6FF), Color(0xFF3FA9F5)))
                            )
                            .border(3.dp, Color.White, RoundedCornerShape(999.dp))
                            .padding(horizontal = if (compactHud) 8.dp else 20.dp, vertical = 6.dp)
                    ) {
                        CandyBouncingText(
                            text = "${nf.format(hud.distanceMeters)} m",
                            fontSize = if (compactHud) 13.sp else 18.sp,
                            fillColors = listOf(Color.White, Color(0xFFE6F7FF)),
                            outlineColor = Color(0xFF1A2A54),
                            bounceDp = 3f,
                            tiltDeg = 5f,
                            strokeWidthDp = 3.dp
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                SoundCircleButton(
                    soundEnabled = uiState.save.soundEnabled,
                    musicEnabled = uiState.save.musicEnabled,
                    onClick = onToggleSound,
                    modifier = Modifier.size(48.dp)
                )

                Surface(
                    onClick = onPauseClick,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Pause game" }
                        .testTag("pause_button"),
                    shape = CircleShape,
                    color = Color.Transparent,
                    shadowElevation = 6.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                // Red & white candy-cane ring around the button
                                val ringWidth = (if (compactHud) 8.dp else 10.dp).toPx()
                                val segments = 12
                                val sweep = 360f / segments
                                for (i in 0 until segments) {
                                    drawArc(
                                        color = if (i % 2 == 0) Color(0xFFE8334F) else Color.White,
                                        startAngle = i * sweep,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        style = Stroke(width = ringWidth)
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize(0.74f)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(listOf(Color(0xFF7DD8FF), Color(0xFF2D8CD8)))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(width = if (compactHud) 5.dp else 6.dp, height = if (compactHud) 15.dp else 18.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.White)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(width = 6.dp, height = 18.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
                }
            }

            // Bonus feedback appears near the lower play area as candy is collected.
            // It never shares the score/multiplier row, and the compact chip leaves the track visible.
            val calloutSpot = calloutSpots[Math.floorMod(hud.comboCalloutId, calloutSpots.size.toLong()).toInt()]
            AnimatedVisibility(
                visible = !hud.comboCalloutText.isNullOrEmpty(),
                modifier = Modifier
                    .align(calloutSpot)
                    .padding(horizontal = 12.dp),
                enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.78f) + slideInVertically { it / 3 },
                exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.88f) + slideOutVertically { -it / 4 }
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, Color(0xFFFFE58A)),
                    shadowElevation = 10.dp,
                    modifier = Modifier.testTag("combo_callout_pill")
                ) {
                    Row(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xF52A155C), Color(0xF56B278C), Color(0xF52A155C))
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = "🍬", fontSize = 20.sp)
                        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text(
                                text = "BONUS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.4.sp
                                ),
                                color = Color(0xFFFFE58A)
                            )
                            CandyBrickBreakCallout(
                                text = hud.comboCalloutText.orEmpty(),
                                calloutId = hud.comboCalloutId,
                                candyCrushActive = hud.candyCrushActive,
                                fontSize = 16.sp,
                                strokeWidthDp = 2.4.dp
                            )
                        }
                        if (hud.multiplier > 1) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFFFFD65C),
                                shadowElevation = 2.dp
                            ) {
                                Text(
                                    text = "×${hud.multiplier}",
                                    color = Color(0xFF51206F),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Right edge: compact boost meter. Its measured tube stays within its
            // parent bounds so it cannot intrude into the pause/sound controls.
            val boostPercent = hud.boostPct.coerceIn(0, 100)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = if (compactHud) 28.dp else 40.dp, end = 2.dp)
                    .semantics {
                        contentDescription = "Candy boost: $boostPercent percent"
                    }
                    .testTag("candy_boost_meter"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = "🍬", fontSize = 26.sp)
                CandyShimmerLabel(
                    text = stringResource(R.string.label_candy_boost),
                    fontSize = 13.sp
                )
                Text(
                    text = "$boostPercent%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color.White
                )
                if (boostPercent >= 85) {
                    Text(
                        text = "READY!",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        ),
                        color = Color(0xFFFFE58A),
                        modifier = Modifier.testTag("candy_boost_ready_label")
                    )
                }
                Box(modifier = Modifier.width(34.dp).height(if (compactHud) 132.dp else 176.dp)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .width(26.dp)
                            .height(if (compactHud) 132.dp else 176.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x8C101830))
                            .border(3.dp, Color.White, RoundedCornerShape(999.dp))
                            .padding(3.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        val fillFrac = (boostPercent / 100f).coerceIn(0.06f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fillFrac)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0xFFFF7AE0),
                                            Color(0xFFFFD84D),
                                            Color(0xFF6EF5A8),
                                            Color(0xFF4CD6FF),
                                            Color(0xFFB366FF)
                                        )
                                    )
                                )
                        )
                    }
                    // Small bulb stays inside the meter's measured height.
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .size(if (compactHud) 30.dp else 38.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(listOf(Color(0xFFFF7AE0), Color(0xFFB366FF)))
                            )
                            .border(3.dp, Color.White, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun SoundCircleButton(
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "Sound effects ${if (soundEnabled) "on" else "off"}, music ${if (musicEnabled) "on" else "off"}"
            }
            .testTag("sound_toggle_button"),
        shape = CircleShape,
        color = Color(0x8835466B),
        border = BorderStroke(2.5.dp, Color.White),
        shadowElevation = 4.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (!soundEnabled && !musicEnabled) {
                    Icons.AutoMirrored.Filled.VolumeOff
                } else {
                    Icons.AutoMirrored.Filled.VolumeUp
                },
                contentDescription = stringResource(R.string.cd_sound_toggle),
                // A dimmed icon indicates one audio channel is muted; both remain independently selectable.
                tint = if (soundEnabled && musicEnabled) Color.White else Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun QuitCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .testTag("menu_quit_button"),
        shape = CircleShape,
        color = Color(0x99A6265C),
        border = BorderStroke(2.5.dp, Color.White),
        shadowElevation = 4.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                contentDescription = stringResource(R.string.cd_quit_menu),
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun WrappedCandyGlyph(
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val fill = if (active) color else Color(0x55222C42)
        val rim = if (active) Color.White else Color(0x44FFFFFF)
        val cx = size.width / 2f
        val cy = size.height / 2f
        rotate(-30f, pivot = Offset(cx, cy)) {
            val left = Path().apply {
                moveTo(cx - size.width * 0.16f, cy)
                lineTo(cx - size.width * 0.44f, cy - size.height * 0.22f)
                lineTo(cx - size.width * 0.44f, cy + size.height * 0.22f)
                close()
            }
            val right = Path().apply {
                moveTo(cx + size.width * 0.16f, cy)
                lineTo(cx + size.width * 0.44f, cy - size.height * 0.22f)
                lineTo(cx + size.width * 0.44f, cy + size.height * 0.22f)
                close()
            }
            drawPath(left, fill)
            drawPath(right, fill)
            drawRoundRect(
                color = fill,
                topLeft = Offset(cx - size.width * 0.24f, cy - size.height * 0.19f),
                size = Size(size.width * 0.48f, size.height * 0.38f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawCircle(
                color = rim,
                radius = size.minDimension * 0.08f,
                center = Offset(cx - size.width * 0.08f, cy - size.height * 0.06f)
            )
        }
    }
}

@Composable
private fun GoldCoinBadge(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFFF6B0), Color(0xFFFFC926), Color(0xFFD98200)),
                center = Offset(c.x * 0.8f, c.y * 0.7f),
                radius = r * 1.1f
            ),
            radius = r,
            center = c
        )
        drawCircle(color = Color(0xFFFFEC85), radius = r * 0.72f, center = c, alpha = 0.75f)
        drawCircle(color = Color(0xFFE08C00), radius = r * 0.42f, center = c)
    }
}

@Composable
private fun ActivePowerUpBadge(power: ActivePowerUpHud) {
    val primaryColor = Color(power.kind.accentHex)
    val secondaryColor = Color(power.kind.secondaryHex)
    val glyph = when (power.kind) {
        PowerUpKind.MAGNET -> "🧲"
        PowerUpKind.SHIELD -> "🫧"
        PowerUpKind.DOUBLE_SCORE -> "2×"
        PowerUpKind.DOUBLE_COINS -> "🪙2×"
        PowerUpKind.SUPER_JUMP -> "▲"
        PowerUpKind.SUGAR_RUSH -> "🚀"
        PowerUpKind.CANDY_RAIN -> "🍬"
        PowerUpKind.PEPPERMINT_FREEZE -> "❄"
        PowerUpKind.JAWBREAKER -> "◉"
        PowerUpKind.CARAMEL_GLIDE -> "☂"
        PowerUpKind.TRIPLE_SPRINKLE -> "3×"
        PowerUpKind.CANE_COMBO_LOCK -> "🔒"
        PowerUpKind.TURBO_TAFFY -> "»"
        PowerUpKind.CANDY_COMET -> "☄"
        PowerUpKind.SUGAR_WINGS -> "✦"
        PowerUpKind.BERRY_BONUS -> "🍓"
        PowerUpKind.STAR_STOMP -> "⭐"
        PowerUpKind.MARSHMALLOW_FLOAT -> "☁"
        PowerUpKind.CARAMEL_TIME -> "⏳"
    }
    val secs = ceil(power.remainingSec).toInt().coerceAtLeast(1)
    val inf = rememberInfiniteTransition(label = "badgeFrame_${power.kind.name}")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (power.ratio < 0.25f) 300 else 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badgePulse"
    )
    val animatedFrameBrush = Brush.horizontalGradient(
        colors = listOf(
            primaryColor.copy(alpha = 0.65f + pulse * 0.35f),
            Color.White.copy(alpha = 0.55f + pulse * 0.4f),
            secondaryColor.copy(alpha = 0.65f + pulse * 0.35f)
        )
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xB8162044),
        border = BorderStroke(2.2.dp, animatedFrameBrush),
        shadowElevation = 6.dp,
        modifier = Modifier.testTag("powerup_badge_${power.kind.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .width(200.dp)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = glyph,
                        fontSize = 19.sp,
                        color = secondaryColor,
                        fontWeight = FontWeight.ExtraBold
                    )
                    CandyOutlinedText(
                        text = power.kind.shortLabel,
                        fontSize = 16.sp,
                        fontFamily = FredokaFontFamily,
                        fillColors = listOf(Color.White, secondaryColor),
                        outlineColor = Color(0xFF280D3E),
                        strokeWidthDp = 2.5.dp
                    )
                }
                CandyOutlinedText(
                    text = "${secs}s",
                    fontSize = 16.sp,
                    fontFamily = FredokaFontFamily,
                    fillColors = listOf(Color.White, primaryColor),
                    outlineColor = Color(0xFF280D3E),
                    strokeWidthDp = 2.dp
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x550A1024))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(power.ratio.coerceIn(0.03f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(Brush.horizontalGradient(listOf(primaryColor, secondaryColor)))
                )
            }
        }
    }
}

@Composable
private fun StatPill(value: String, icon: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0x78144078))
            .padding(horizontal = 13.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp),
            color = Color.White
        )
        Text(text = icon, fontSize = 16.sp)
    }
}
