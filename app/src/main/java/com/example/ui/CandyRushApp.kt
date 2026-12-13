package com.example.ui

import android.annotation.SuppressLint
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.GameMode
import com.example.ui.theme.CandyPalette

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

    Box(modifier = Modifier.fillMaxSize()) {
        // 3D OpenGL ES 3.0 Game Canvas
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    setRenderer(viewModel.glRenderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    setOnTouchListener { _, event ->
                        if (uiState.shopOpen || uiState.levelsOpen) return@setOnTouchListener false
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> viewModel.engine.onTouchDown(event.x, event.y)
                            MotionEvent.ACTION_MOVE -> viewModel.engine.onTouchMove(event.x, event.y)
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> viewModel.engine.onTouchUp()
                        }
                        true
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // HUD Overlay
        GameHud(
            uiState = uiState,
            onPauseClick = { viewModel.togglePause() }
        )

        // Start Overlay
        if (hud.mode == GameMode.MENU && !uiState.shopOpen && !uiState.levelsOpen) {
            StartOverlay(
                save = uiState.save,
                onOpenShop = { viewModel.openShop(ShopTab.SKINS) },
                onOpenCharacterLab = { viewModel.openShop(ShopTab.MAKER) },
                onOpenLevels = { viewModel.openLevels() },
                onStartPlinko = { viewModel.startPlinkoRun() }
            )
        }

        // Pause Overlay
        if (hud.mode == GameMode.PAUSED && !uiState.shopOpen && !uiState.levelsOpen) {
            PauseOverlay(
                score = hud.score,
                best = hud.best,
                runGems = hud.runGems,
                characterName = uiState.save.activeCharacterName(),
                onResume = { viewModel.togglePause() },
                onOpenShop = { viewModel.openShop(ShopTab.SKINS, fromPause = true) },
                onRestart = { viewModel.startGame() },
                onMainMenu = { viewModel.returnToMenu() }
            )
        }

        // Game Over Overlay
        if (hud.mode == GameMode.OVER && !uiState.shopOpen && !uiState.levelsOpen) {
            GameOverOverlay(
                title = hud.overTitle,
                score = hud.score,
                best = hud.best,
                gems = hud.runGems,
                onAgain = { viewModel.startGame() },
                onOpenShop = { viewModel.openShop(ShopTab.SKINS) },
                onOpenLevels = { viewModel.openLevels() }
            )
        }

        // Plinko Cutscene Overlay
        if (hud.plinkoActive) {
            PlinkoOverlay(
                hud = hud,
                onDropBall = { viewModel.dropPlinkoBall() }
            )
        }

        // Levels Overlay
        if (uiState.levelsOpen) {
            LevelsOverlay(
                save = uiState.save,
                plushThumb = uiState.plushThumb,
                onSelectLevel = { viewModel.chooseLevel(it) },
                onBack = { viewModel.closeLevels() }
            )
        }

        // Shop & Character Lab Overlay
        if (uiState.shopOpen) {
            ShopOverlay(
                uiState = uiState,
                makerRenderer = viewModel.makerPreviewRenderer,
                onClose = { viewModel.closeShop() },
                onSelectTab = { viewModel.selectShopTab(it) },
                onCloseCode = { viewModel.closeCodeModal() },
                onChooseSkinOrTrail = { isSkin, id -> viewModel.chooseSkinOrTrail(isSkin, id) },
                onDeleteCustomChar = { viewModel.deleteCustomCharacter(it) },
                onChooseWorld = { key, id -> viewModel.chooseWorldItem(key, id) },
                onSetLabSourceMode = { viewModel.setLabSourceMode(it) },
                onSetLabName = { viewModel.setLabCharacterName(it) },
                onSetLabImageStyle = { viewModel.setLabImageStyle(it) },
                onSetLabUnlockType = { viewModel.setLabUnlockType(it) },
                onSetLabUnlockTarget = { viewModel.setLabUnlockTarget(it) },
                onToggleKeepOriginalTexture = { viewModel.setLabKeepOriginalTexture(it) },
                onSelectMakerPalette = { viewModel.selectMakerPalette(it) },
                onPickMakerColor = { viewModel.setMakerColor(it) },
                onPick3DModel = onPick3DModel,
                onPickImageTo3D = onPickImageTo3D,
                onPickAlbedoImage = onPickAlbedoImage,
                onPickRoughnessImage = onPickRoughnessImage,
                onCreateCharacter = { viewModel.createAndAddCharacter() },
                onSaveMakerPng = { viewModel.saveMakerPngToPictures() }
            )
        }

        // Stage & Unlock Toast (rendered above overlays so lab/gameplay feedback is always visible)
        StageToastBanner(message = uiState.toastMessage)
    }
}

@Composable
private fun GameHud(
    uiState: CandyUiState,
    onPauseClick: () -> Unit
) {
    val hud = uiState.hud
    val isMenu = hud.mode == GameMode.MENU
    val showPause = hud.mode != GameMode.MENU && hud.mode != GameMode.OVER
    val showBoost = hud.mode == GameMode.INTRO || hud.mode == GameMode.PLAYING
    val showProgress = hud.mode == GameMode.INTRO || hud.mode == GameMode.PLAYING

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        // Pause Button (shown during active run/pause, hidden on clean Title screen)
        if (showPause) {
            Surface(
                onClick = onPauseClick,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(width = 62.dp, height = 54.dp)
                    .testTag("pause_button"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(4.5.dp, Color.White),
                shadowElevation = 6.dp,
                color = Color.Transparent
            ) {
                Box(
                    modifier = Modifier.background(Brush.linearGradient(listOf(CandyPalette.TealBright, CandyPalette.TealDeep))),
                    contentAlignment = Alignment.Center
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(width = 9.dp, height = 18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.White)
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 9.dp, height = 18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.White)
                        )
                    }
                }
            }
        }

        // Candy Boost Meter
        if (showBoost) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 74.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.label_candy_boost),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        shadow = Shadow(Color(0x7314466E), Offset(0f, 2f), 1f)
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .size(width = 96.dp, height = 16.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x40FFFFFF))
                        .border(2.5.dp, Color.White, RoundedCornerShape(999.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction = (hud.boostPct / 100f).coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF7FF4FF), Color(0xFFFF8AD8), Color(0xFFFFE14D))
                                )
                            )
                    )
                }
            }
        }

        // Stats (Score / Best, Crowns, Gems)
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isMenu) "Best ${hud.best}" else hud.score.toString(),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (isMenu) 20.sp else 30.sp,
                    shadow = Shadow(Color(0x7314466E), Offset(0f, 4f), 2f)
                ),
                color = Color.White
            )
            StatPill(value = hud.crowns.toString(), icon = "👑")
            StatPill(value = hud.gemsDisplay.toString(), icon = "🪙")
        }

        // Level Progress Bar
        if (showProgress) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 74.dp)
                    .size(width = 200.dp, height = 20.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x8C102040))
                    .border(3.5.dp, Color.White, RoundedCornerShape(999.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(hud.progressRatio)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF2AF0D8), Color(0xFF11B9D6))))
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
            .background(Color(0x6B144078))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
            color = Color.White
        )
        Text(text = icon, fontSize = 15.sp)
    }
}
