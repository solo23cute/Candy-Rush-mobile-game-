package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameCatalog
import com.example.data.GameLevel
import com.example.data.SaveData
import com.example.engine.HudSnapshot
import com.example.engine.PlinkoPhase
import com.example.ui.theme.CandyPalette
import com.example.ui.theme.FredokaFontFamily
import kotlin.math.sin

@Composable
fun AnimatedCandyBrand(
    text: String = "CANDY RUSH",
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "brand")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "brandPhase"
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.Center
    ) {
        var word = 0
        text.forEachIndexed { idx, ch ->
            if (ch == ' ') {
                word = 1
                Spacer(modifier = Modifier.width(8.dp))
            } else {
                val bob = sin(phase + idx * 0.45f) * 4f
                val isAlt = word == 1
                Text(
                    text = ch.toString(),
                    modifier = Modifier.offset(y = bob.dp),
                    style = TextStyle(
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        color = if (isAlt) CandyPalette.GoldTop else Color.White,
                        shadow = Shadow(
                            color = if (isAlt) Color(0xFFD98C00) else Color(0xFFC93F76),
                            offset = Offset(0f, 6f),
                            blurRadius = 4f
                        )
                    )
                )
            }
        }
    }
}

@Composable
fun CandyPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    gradient: List<Color> = listOf(CandyPalette.PinkBright, CandyPalette.PinkDeep),
    textColor: Color = Color.White
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(999.dp),
        color = Color.Transparent,
        border = BorderStroke(3.dp, Color.White),
        shadowElevation = 6.dp
    ) {
        Box(
            modifier = Modifier
                .background(Brush.linearGradient(gradient))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CandyActionButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(3.5.dp, Color.White),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) CandyPalette.TealBright else Color(0x29FFFFFF),
            contentColor = if (primary) CandyPalette.TealText else Color.White
        ),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = if (primary) CandyPalette.TealText else Color.White
        )
    }
}

@Composable
fun StartOverlay(
    save: SaveData,
    onOpenShop: () -> Unit,
    onOpenCharacterLab: () -> Unit,
    onOpenLevels: () -> Unit,
    onStartPlinko: () -> Unit
) {
    val curLevel = save.currentLevel()
    val levelNum = curLevel.index + 1
    val activeHero = save.activeCharacterName()
    val pulse = rememberInfiniteTransition(label = "ring")
    val ringScale by pulse.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "ringScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedCandyBrand()

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CandyPalette.NavyCard,
                border = BorderStroke(3.dp, Color.White)
            ) {
                Text(
                    text = "Level $levelNum · ${curLevel.name} · Bro: $activeHero",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CandyPillButton(
                        text = stringResource(R.string.action_shop),
                        onClick = onOpenShop,
                        modifier = Modifier.testTag("shop_button")
                    )
                    CandyPillButton(
                        text = stringResource(R.string.action_char_lab),
                        onClick = onOpenCharacterLab,
                        gradient = listOf(CandyPalette.TealBright, CandyPalette.TealDeep),
                        textColor = CandyPalette.TealText,
                        modifier = Modifier.testTag("title_char_lab_button")
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CandyPillButton(
                        text = stringResource(R.string.action_levels),
                        onClick = onOpenLevels,
                        modifier = Modifier.testTag("levels_button")
                    )
                    CandyPillButton(
                        text = stringResource(R.string.action_plinko),
                        onClick = onStartPlinko,
                        modifier = Modifier.testTag("plinko_button")
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size((152 * ringScale).dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0x28FFFFFF), Color.Transparent)
                        )
                    )
                    .border(6.dp, Color(0x88FFFFFF), CircleShape)
            )
            Text(
                text = stringResource(R.string.hint_place_finger),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 28.sp,
                    shadow = Shadow(Color(0x73104064), Offset(0f, 4f), 2f)
                ),
                color = Color.White
            )
            Text(
                text = stringResource(R.string.controls_subtitle),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun CandyCardDialog(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x660A1228))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = modifier.widthIn(max = 380.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = CandyPalette.NavyCard,
            border = BorderStroke(5.dp, Color.White),
            shadowElevation = 14.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                content()
            }
        }
    }
}

@Composable
fun CardStatRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.titleLarge, color = Color.White)
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = CandyPalette.GoldTop)
    }
    HorizontalDivider(color = Color(0x30FFFFFF), thickness = 1.dp)
}

@Composable
fun PauseOverlay(
    score: Int,
    best: Int,
    runGems: Int,
    characterName: String,
    onResume: () -> Unit,
    onOpenShop: () -> Unit,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit
) {
    BackHandler(onBack = onResume)
    CandyCardDialog {
        Text(
            text = stringResource(R.string.label_paused),
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 30.sp),
            color = Color.White
        )
        CardStatRow(stringResource(R.string.label_score), score.toString())
        CardStatRow(stringResource(R.string.label_best), best.toString())
        CardStatRow(stringResource(R.string.label_gems), runGems.toString())
        CardStatRow(stringResource(R.string.label_character), characterName)
        Spacer(Modifier.height(4.dp))
        CandyActionButton(
            text = stringResource(R.string.action_resume),
            onClick = onResume,
            primary = true,
            modifier = Modifier.testTag("resume_button")
        )
        CandyActionButton(
            text = stringResource(R.string.action_shop_from_pause),
            onClick = onOpenShop,
            primary = false,
            modifier = Modifier.testTag("pause_shop_button")
        )
        CandyActionButton(
            text = stringResource(R.string.action_restart),
            onClick = onRestart,
            primary = false,
            modifier = Modifier.testTag("restart_button")
        )
        CandyActionButton(
            text = stringResource(R.string.action_main_menu),
            onClick = onMainMenu,
            primary = false,
            modifier = Modifier.testTag("pause_menu_button")
        )
    }
}

@Composable
fun GameOverOverlay(
    title: String,
    score: Int,
    best: Int,
    gems: Int,
    onAgain: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenLevels: () -> Unit
) {
    CandyCardDialog {
        AnimatedCandyBrand(text = title)
        CardStatRow(stringResource(R.string.label_score), score.toString())
        CardStatRow(stringResource(R.string.label_best), best.toString())
        CardStatRow(stringResource(R.string.label_gems), gems.toString())
        Spacer(Modifier.height(4.dp))
        CandyActionButton(
            text = stringResource(R.string.action_roll_again),
            onClick = onAgain,
            primary = true,
            modifier = Modifier.testTag("again_button")
        )
        CandyActionButton(
            text = stringResource(R.string.action_shop),
            onClick = onOpenShop,
            primary = false,
            modifier = Modifier.testTag("over_shop_button")
        )
        CandyActionButton(
            text = stringResource(R.string.action_levels),
            onClick = onOpenLevels,
            primary = false,
            modifier = Modifier.testTag("over_levels_button")
        )
    }
}

@Composable
fun PlinkoOverlay(
    hud: HudSnapshot,
    onDropBall: () -> Unit
) {
    val slotIds = GameCatalog.PLINKO_SKINS
    Box(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = CandyPalette.NavyCard,
            border = BorderStroke(4.dp, Color.White),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.label_plinko),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = if (hud.plinkoPhase == PlinkoPhase.BOARD) {
                        "Tap the board to drop the ball"
                    } else {
                        "Tap again mid-fall to slam the ball down"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    slotIds.forEachIndexed { idx, id ->
                        val hit = hud.plinkoSlotsHit.getOrElse(idx) { false }
                        val name = GameCatalog.PLINKO_SKIN_NAMES[id] ?: id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (hit) Brush.linearGradient(listOf(CandyPalette.TealBright, CandyPalette.TealDeep))
                                    else Brush.linearGradient(listOf(Color(0x14FFFFFF), Color(0x14FFFFFF)))
                                )
                                .border(2.5.dp, Color.White, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (hit) "$name owned" else name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hit) CandyPalette.TealText else CandyPalette.IceBlue,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(4.dp)
                            )
                        }
                    }
                }
                if (hud.plinkoResult.isNotEmpty()) {
                    Text(
                        text = hud.plinkoResult,
                        style = MaterialTheme.typography.titleMedium,
                        color = CandyPalette.GoldTop,
                        textAlign = TextAlign.Center
                    )
                }
                CandyActionButton(
                    text = stringResource(R.string.action_drop_ball),
                    onClick = onDropBall,
                    primary = true,
                    enabled = hud.plinkoPhase == PlinkoPhase.BOARD,
                    modifier = Modifier.testTag("plinko_drop_button")
                )
            }
        }
    }
}

@Composable
fun LevelsOverlay(
    save: SaveData,
    plushThumb: android.graphics.Bitmap?,
    onSelectLevel: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val listState = rememberLazyListState()
    LaunchedEffect(save.level) {
        val idx = GameCatalog.LEVELS.indexOfFirst { it.id == save.level }.coerceAtLeast(0)
        listState.scrollToItem(idx)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x990A1228))
            .clickable(onClick = onBack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(28.dp),
            color = CandyPalette.NavyDark,
            border = BorderStroke(5.dp, Color.White)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x24FFFFFF))
                            .border(2.5.dp, Color.White, RoundedCornerShape(12.dp))
                            .testTag("levels_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = Color.White
                        )
                    }
                    Text(
                        text = stringResource(R.string.label_levels),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.size(48.dp))
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items(GameCatalog.LEVELS, key = { it.id }) { lv ->
                        LevelRow(
                            level = lv,
                            isOpen = save.isLevelOpen(lv),
                            isSelected = save.level == lv.id,
                            best = save.levelBest[lv.id] ?: 0,
                            plushThumb = plushThumb,
                            onClick = { onSelectLevel(lv.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelRow(
    level: GameLevel,
    isOpen: Boolean,
    isSelected: Boolean,
    best: Int,
    plushThumb: android.graphics.Bitmap?,
    onClick: () -> Unit
) {
    val bgBrush = if (isSelected) {
        Brush.linearGradient(listOf(CandyPalette.TealBright, CandyPalette.TealDeep))
    } else {
        Brush.linearGradient(listOf(Color(0x14FFFFFF), Color(0x14FFFFFF)))
    }
    val textColor = if (isSelected) CandyPalette.TealText else Color.White
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgBrush)
            .border(
                width = 3.dp,
                color = if (isSelected) Color.White else Color(0x52FFFFFF),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(level.tintColor))
                .border(2.5.dp, Color(0xBFFFFFFF), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (level.themeIndex == 5 && plushThumb != null) {
                Image(
                    bitmap = plushThumb.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    alpha = 0.72f
                )
            }
            Text(
                text = (level.index + 1).toString().padStart(2, '0'),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = level.name,
                style = MaterialTheme.typography.titleMedium,
                color = textColor.copy(alpha = if (isOpen) 1f else 0.55f)
            )
            Text(
                text = if (isOpen) "Best $best" else "Reach ${level.goal} to open",
                style = MaterialTheme.typography.bodyMedium,
                color = textColor.copy(alpha = if (isOpen) 0.85f else 0.5f)
            )
        }
        Text(
            text = when {
                isSelected -> "Playing"
                isOpen -> "Pick"
                else -> "Locked"
            },
            style = MaterialTheme.typography.labelLarge,
            color = textColor.copy(alpha = if (isOpen) 0.95f else 0.55f)
        )
    }
}

@Composable
fun StageToastBanner(message: String?) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.9f),
        exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.9f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 140.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 24.sp,
                    shadow = Shadow(Color(0x738C1E5A), Offset(0f, 4f), 6f)
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .shadow(8.dp, RoundedCornerShape(999.dp))
                    .background(Color(0x880C2C4E), RoundedCornerShape(999.dp))
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }
    }
}
