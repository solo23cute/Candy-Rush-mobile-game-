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
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.PackageInfoCompat
import com.example.R
import com.example.data.GameCatalog
import com.example.data.RushFeatures
import com.example.data.canClaimLuckyDrop
import com.example.data.formatPlayTime
import com.example.data.GameLevel
import com.example.data.SaveData
import com.example.engine.HudSnapshot
import com.example.engine.PlinkoPhase
import com.example.ui.theme.CandyPalette
import com.example.ui.theme.FredokaFontFamily
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.sin

@Composable
fun AnimatedCandyBrand(
    modifier: Modifier = Modifier,
    text: String = "CANDY RUSH",
    fontSize: androidx.compose.ui.unit.TextUnit = 36.sp,
    rainbowCycle: Boolean = false
) {
    CandyArcadeWaveText(
        text = text,
        modifier = modifier,
        fontSize = fontSize,
        fontFamily = FredokaFontFamily,
        primaryColors = listOf(Color.White, Color(0xFFFFCBE7)),
        accentColors = listOf(Color(0xFFFFF7A8), Color(0xFFFFBA38)),
        outlineColor = Color(0xFF5A114B),
        waveAmplitudeDp = 1.2f,
        tiltAmplitudeDeg = 0f,
        squashStrength = 0f,
        strokeWidthDp = 3.8.dp,
        alternateOnSecondWord = true,
        rainbowCycle = rainbowCycle
    )
}

/**
 * Candy Rush's own UI identity: glossy frosting, not pixel blocks.
 * Deep plum-berry panels with cream frosting rims, sprinkle dots, candy-pink
 * / teal / gold accents and chunky rounded pill buttons with a shine stripe.
 * Deliberately different from Puffle Rush's screens so the two games never
 * read as the same UI recolored. Touch targets stay >= 52dp, text stays
 * high-contrast white/gold on deep plum.
 */
object CandyRushStyle {
    val PlumPanel = Color(0xE62A1440)
    val PlumDeep = Color(0xFF1E0E33)
    val FrostingCream = Color(0xFFFFF3E0)
    val CandyPink = Color(0xFFFF4D8D)
    val CandyTeal = Color(0xFF2ED3C6)
    val CandyGold = Color(0xFFFFC93D)
    val Sprinkles = listOf(
        Color(0xFFFF5C8A), Color(0xFFFFE94D), Color(0xFF5CE07A),
        Color(0xFF4DC3FF), Color(0xFFB07CFF)
    )
}

@Composable
fun FrostingPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(26.dp))
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF23A1A5C), CandyRushStyle.PlumPanel, CandyRushStyle.PlumDeep)
                )
            )
            .border(3.dp, CandyRushStyle.FrostingCream, RoundedCornerShape(26.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
        // Sprinkle dots along the frosting rim.
        Row(
            modifier = Modifier.align(Alignment.TopCenter).offset(y = (-8).dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CandyRushStyle.Sprinkles.forEach { color ->
                Box(
                    Modifier.size(width = 14.dp, height = 5.dp)
                        .clip(RoundedCornerShape(999.dp)).background(color)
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
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .shadow(8.dp, RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(Brush.verticalGradient(gradient))
            .border(3.dp, CandyRushStyle.FrostingCream, RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        // Glossy frosting shine stripe.
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth(0.72f).height(7.dp)
                .offset(y = (-6).dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0x55FFFFFF))
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 16.sp, fontWeight = FontWeight.ExtraBold
            ),
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
fun CandyActionButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    PixelButton(
        text = text,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        fill = if (primary) {
            listOf(Color(0xFF45F0DC), Color(0xFF0FA6BD))
        } else {
            listOf(Color(0xFF4A5C8A), Color(0xFF2B3A62))
        },
        textFill = if (primary) {
            listOf(Color(0xFFFFFFFF), Color(0xFFE0FFFA))
        } else {
            listOf(Color.White, Color(0xFFD8E4FF))
        },
        textOutline = if (primary) Color(0xFF034E5C) else Color(0xFF101A3A),
        fontSize = 20.sp
    )
}

/**
 * Reads the version name and code of the installed APK, so a phone shows which build it runs.
 */
@Composable
fun appVersionLabel(): String {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            context.getString(
                R.string.label_version,
                info.versionName ?: "?",
                PackageInfoCompat.getLongVersionCode(info)
            )
        }.getOrDefault("")
    }
}

@Composable
fun StartOverlay(
    save: SaveData,
    dailyClaimable: Boolean,
    onOpenDailyAwards: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenCharacterLab: () -> Unit,
    onOpenLevels: () -> Unit,
    onStartPlinko: () -> Unit,
    onStartGame: () -> Unit,
    onToggleRushMode: () -> Unit = {},
    onClaimLuckyDrop: () -> Unit = {}
) {
    var leaderboardOpen by remember { mutableStateOf(false) }
    var luckyDropOpen by remember { mutableStateOf(false) }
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
                .padding(top = 104.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Retro brick-drop title: letters fall in like stacked bricks,
            // squash when they land, then hold still. Both words drop
            // together so the rows never fall through each other.
            CandyBrickDropText(
                text = "CANDY",
                fontSize = 42.sp,
                fillColors = listOf(Color(0xFFFF7AC8), Color(0xFFFFE066), Color(0xFF6EF0FF)),
                outlineColor = PixelPalette.Outline
            )
            CandyBrickDropText(
                text = "RUSH",
                fontSize = 42.sp,
                fillColors = listOf(Color(0xFFFFF27A), Color(0xFFFFB02E), Color(0xFFFF8A00)),
                outlineColor = PixelPalette.Outline
            )

            FrostingPanel {
                Text(
                    text = "Level $levelNum · ${curLevel.name} · Bro: $activeHero",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }

            // Progress toward the next level that the best score opens.
            val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
            val nextLevel = GameCatalog.LEVELS.firstOrNull { it.goal > save.best }
            if (nextLevel != null) {
                val ratio = (save.best.toFloat() / nextLevel.goal.coerceAtLeast(1)).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Next: ${nextLevel.name} at ${nf.format(nextLevel.goal)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x40FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Brush.horizontalGradient(listOf(Color(0xFFFF7AC8), Color(0xFFFFE066), Color(0xFF6EF0FF))))
                        )
                    }
                }
            } else {
                Text(
                    text = "All ${GameCatalog.LEVELS.size} levels are open!",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                    color = CandyPalette.GoldTop,
                    textAlign = TextAlign.Center
                )
            }

            PixelButton(
                text = stringResource(R.string.action_start_game),
                onClick = onStartGame,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("start_game_button"),
                fill = listOf(Color(0xFFFF4D7D), Color(0xFFB8124E)),
                textFill = listOf(Color(0xFFFFF59A), Color(0xFFFFB92E)),
                textOutline = Color(0xFF5A0A2A),
                fontSize = 22.sp
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CandyPillButton(
                    text = stringResource(R.string.action_shop),
                    onClick = onOpenShop,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shop_button"),
                    gradient = listOf(Color(0xFFB57BFF), Color(0xFF7A3FD6))
                )
                CandyPillButton(
                    text = stringResource(R.string.action_char_lab),
                    onClick = onOpenCharacterLab,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("title_char_lab_button"),
                    gradient = listOf(CandyPalette.TealBright, CandyPalette.TealDeep),
                    textColor = CandyPalette.TealText
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CandyPillButton(
                    text = stringResource(R.string.action_levels),
                    onClick = onOpenLevels,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("levels_button"),
                    gradient = listOf(Color(0xFF5EC8FF), Color(0xFF2D7FE0))
                )
                CandyPillButton(
                    text = stringResource(R.string.action_plinko),
                    onClick = onStartPlinko,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("plinko_button"),
                    gradient = listOf(Color(0xFFFF8FC2), Color(0xFFE0457F))
                )
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                CandyPillButton(
                    text = if (dailyClaimable) "🎁 Daily Gift!" else "🎁 Daily",
                    onClick = onOpenDailyAwards,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_awards_button"),
                    gradient = if (dailyClaimable) {
                        listOf(CandyPalette.GoldTop, CandyPalette.GoldBottom)
                    } else {
                        listOf(Color(0xFF475C88), Color(0xFF2B3A5E))
                    },
                    textColor = if (dailyClaimable) Color(0xFF5A2A00) else Color.White
                )
                if (dailyClaimable) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 4.dp, y = (-4).dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF3366))
                            .border(2.dp, Color.White, CircleShape)
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CandyPillButton(
                    text = if (save.rushMode) "⚡ Speed Rush ON" else "⚡ Speed Rush",
                    onClick = onToggleRushMode,
                    modifier = Modifier.weight(1f).testTag("speed_rush_button"),
                    gradient = if (save.rushMode) listOf(Color(0xFFFF8A00), Color(0xFFFF2A5C))
                        else listOf(Color(0xFF475C88), Color(0xFF2B3A5E))
                )
                val luckyReady = save.canClaimLuckyDrop(System.currentTimeMillis() / 86_400_000L)
                CandyPillButton(
                    text = if (luckyReady) "🍀 Lucky Drop!" else "🍀 Lucky Drop ✓",
                    onClick = { luckyDropOpen = true },
                    modifier = Modifier.weight(1f).testTag("lucky_drop_button"),
                    gradient = if (luckyReady) listOf(Color(0xFF5CE07A), Color(0xFF1F9A5C))
                        else listOf(Color(0xFF475C88), Color(0xFF2B3A5E))
                )
            }
            FrostingPanel(modifier = Modifier.clickable { leaderboardOpen = true }.testTag("leaderboard_panel")) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Collection ${RushFeatures.ownedCollectionCount(save)}/${RushFeatures.collectionCount()} variants + pets · ${GameCatalog.TRAILS.size} trails",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = Color.White, textAlign = TextAlign.Center
                    )
                    Text(
                        text = "🏆 Local leaderboard (this device)",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = CandyPalette.GoldTop, textAlign = TextAlign.Center
                    )
                    if (save.localLeaderboard.isEmpty()) {
                        Text("No runs yet - set the first best score!",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = Color.White, textAlign = TextAlign.Center)
                    } else {
                        save.localLeaderboard.take(3).forEachIndexed { i, entry ->
                            Text(
                                text = "${i + 1}. ${entry.score}" + if (entry.rushMode) " ⚡" else "",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = Color.White, textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
            FrostingPanel {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📊 Your Candy Rush stats",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                        color = CandyPalette.GoldTop, textAlign = TextAlign.Center)
                    val dateFmt = remember { java.text.SimpleDateFormat("MMM d, yyyy", Locale.US) }
                    fun dayLabel(epochDay: Long): String =
                        if (epochDay < 0) "today" else dateFmt.format(java.util.Date(epochDay * 86_400_000L))
                    Text("Days played: ${save.daysPlayed} · Times opened: ${save.openCount}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = Color.White, textAlign = TextAlign.Center)
                    Text("Play streak: ${save.playStreakDays} day(s) · Longest: ${save.longestPlayStreakDays}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = Color.White, textAlign = TextAlign.Center)
                    Text("First played: ${dayLabel(save.firstPlayedEpochDay)} · Last: ${dayLabel(save.lastPlayedEpochDay)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = Color.White, textAlign = TextAlign.Center)
                    Text("Total play time: ${formatPlayTime(save.totalPlayTimeSec)} · Best: ${save.best}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = Color.White, textAlign = TextAlign.Center)
                }
            }
            CandyPillButton(
                text = "🏆 View Leaderboard",
                onClick = { leaderboardOpen = true },
                modifier = Modifier.fillMaxWidth().testTag("leaderboard_button"),
                gradient = listOf(Color(0xFFFFC93D), Color(0xFFFF8A00)),
                textColor = Color(0xFF5A2A00)
            )
        }
        if (leaderboardOpen) {
            LeaderboardOverlay(save = save, onClose = { leaderboardOpen = false })
        }
        if (luckyDropOpen) {
            LuckyDropOverlay(
                save = save,
                onClaim = onClaimLuckyDrop,
                onClose = { luckyDropOpen = false }
            )
        }
    }

}

/** Full local leaderboard: rank, score, level, date and Speed Rush marker. */
@Composable
fun LeaderboardOverlay(save: SaveData, onClose: () -> Unit) {
    val dateFmt = remember { java.text.SimpleDateFormat("MMM d, yyyy", Locale.US) }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xB31E0E33))
            .padding(horizontal = 16.dp, vertical = 24.dp)
            .clickable { onClose() },
        contentAlignment = Alignment.Center
    ) {
        FrostingPanel(modifier = Modifier.widthIn(max = 420.dp).clickable { }) {
            Text("🏆 Candy Rush Leaderboard",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold),
                color = CandyRushStyle.CandyGold, textAlign = TextAlign.Center)
            Text("Local best scores on this device",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = Color.White, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            if (save.localLeaderboard.isEmpty()) {
                Text("No runs yet - finish a run to get on the board!",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                    color = Color.White, textAlign = TextAlign.Center)
            } else {
                save.localLeaderboard.forEachIndexed { i, entry ->
                    val medal = when (i) { 0 -> "🥇"; 1 -> "🥈"; 2 -> "🥉"; else -> "${i + 1}." }
                    val levelName = GameCatalog.LEVELS.firstOrNull { it.id == entry.levelId }?.name ?: entry.levelId
                    val date = if (entry.epochDay < 0) "" else
                        dateFmt.format(java.util.Date(entry.epochDay * 86_400_000L))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("$medal ${entry.score}" + if (entry.rushMode) " ⚡" else "",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            color = if (i == 0) CandyRushStyle.CandyGold else Color.White)
                        Text("$levelName · $date",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = Color(0xFFD8C8F0), textAlign = TextAlign.End)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            CandyPillButton(
                text = "Close",
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().testTag("leaderboard_close"),
                gradient = listOf(CandyRushStyle.CandyPink, Color(0xFFB8124E))
            )
        }
    }
}

@Composable
fun CandyCardDialog(
    title: String,
    ribbon: List<Color>,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x660A1228))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            CandyModalFrame(
                modifier = modifier
                    .widthIn(max = 380.dp)
                    .heightIn(max = maxHeight - 8.dp),
                title = title,
                ribbon = ribbon,
                content = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        content = content
                    )
                }
            )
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
    maxStreak: Int,
    bestStreak: Int,
    obstaclesCleared: Int,
    candiesCrushed: Int,
    characterName: String,
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    musicVolume: Float,
    onMusicVolumeChange: (Float) -> Unit,
    onMusicVolumeChangeFinished: () -> Unit,
    onResume: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenShop: () -> Unit,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit,
    onQuitGame: () -> Unit
) {
    BackHandler(onBack = onResume)
    CandyCardDialog(title = stringResource(R.string.label_paused), ribbon = CandyFrame.BlueRibbon) {
        CardStatRow(stringResource(R.string.label_score), score.toString())
        CardStatRow(stringResource(R.string.label_best), best.toString())
        CardStatRow(stringResource(R.string.label_gems), runGems.toString())
        CardStatRow(stringResource(R.string.label_best_streak), "$maxStreak · Best $bestStreak")
        CardStatRow(stringResource(R.string.label_cleared_crushed), "$obstaclesCleared / $candiesCrushed")
        CardStatRow(stringResource(R.string.label_character), characterName)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Music volume · ${(musicVolume * 100f).toInt()}%",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            modifier = Modifier.fillMaxWidth()
        )
        Slider(
            value = musicVolume.coerceIn(0f, 1f),
            onValueChange = onMusicVolumeChange,
            onValueChangeFinished = onMusicVolumeChangeFinished,
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth().testTag("music_volume_slider")
        )
        CandyActionButton(
            text = stringResource(R.string.action_resume),
            onClick = onResume,
            primary = true,
            modifier = Modifier.testTag("resume_button")
        )
        CandyActionButton(
            text = when {
                !soundEnabled -> "Sound: muted"
                !musicEnabled -> "Sound: effects only"
                else -> "Sound: music + effects"
            },
            onClick = onToggleSound,
            primary = false,
            modifier = Modifier.testTag("pause_sound_button")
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
        CandyActionButton(
            text = stringResource(R.string.action_quit_game),
            onClick = onQuitGame,
            primary = false,
            modifier = Modifier.testTag("pause_quit_button")
        )
        Text(
            text = appVersionLabel(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
            color = Color.White.copy(alpha = 0.55f)
        )
    }
}

@Composable
fun DailyAwardsOverlay(
    streak: Int,
    nextDayIndex: Int,
    claimable: Boolean,
    prizeName: String? = null,
    onClaim: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val rewards = GameCatalog.DAILY_REWARDS
    val safeNextDayIndex = nextDayIndex.coerceIn(0, rewards.lastIndex)
    val claimedUpTo = if (claimable) safeNextDayIndex else safeNextDayIndex + 1

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x990A1228))
            .clickable(onClick = onClose)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            CandyModalFrame(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .heightIn(max = maxHeight - 8.dp)
                    .clickable(enabled = false) {},
                innerPadding = 10.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(Modifier.size(42.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CandyArcadeWaveText(
                                text = stringResource(R.string.action_daily_awards),
                                fontSize = 23.sp,
                                primaryColors = listOf(Color(0xFFFFF59E), Color(0xFFFFB22E)),
                                accentColors = listOf(Color.White, Color(0xFFFFB8DE)),
                                outlineColor = Color(0xFF4D1142),
                                waveAmplitudeDp = 1.0f,
                                tiltAmplitudeDeg = 0f,
                                strokeWidthDp = 3.dp
                            )
                            Text(
                                text = "Streak: $streak ${if (streak == 1) "Day" else "Days"}",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                                color = CandyPalette.IceBlue
                            )
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x24FFFFFF))
                                .border(2.dp, Color.White, RoundedCornerShape(12.dp))
                                .testTag("daily_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = Color.White
                            )
                        }
                    }

                    // Six regular rewards remain in a compact, even 3-by-2 grid.
                    rewards.take(6).chunked(3).forEach { rowRewards ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            rowRewards.forEach { def ->
                                val idx = def.day - 1
                                val isClaimed = idx < claimedUpTo
                                val isToday = claimable && idx == safeNextDayIndex
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = when {
                                        isToday -> Color(0xFF47300A)
                                        isClaimed -> Color(0xFF12453F)
                                        else -> Color(0x1EFFFFFF)
                                    },
                                    border = BorderStroke(
                                        width = if (isToday) 2.5.dp else 1.5.dp,
                                        color = when {
                                            isToday -> CandyPalette.GoldTop
                                            isClaimed -> CandyPalette.MintEquipped
                                            else -> Color(0x52FFFFFF)
                                        }
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "DAY ${def.day}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            color = if (isToday) CandyPalette.GoldTop else CandyPalette.IceBlue
                                        )
                                        Text(
                                            text = if (isClaimed) "✓" else "🪙",
                                            fontSize = 19.sp,
                                            color = if (isClaimed) CandyPalette.MintEquipped else Color.White
                                        )
                                        Text(
                                            text = "+${def.gems} ◆",
                                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "+${def.crowns} 👑",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            color = CandyPalette.GoldTop,
                                            maxLines = 1
                                        )
                                        if (isToday) {
                                            Text(
                                                text = "TODAY",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                                                color = CandyPalette.GoldTop
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Day 7 is a separate jackpot panel so its skin and character prizes
                    // are visible instead of being squeezed into a normal reward tile.
                    val jackpot = rewards.last()
                    val jackpotClaimed = jackpot.day - 1 < claimedUpTo
                    val jackpotToday = claimable && safeNextDayIndex == jackpot.day - 1
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = when {
                            jackpotToday -> Color(0xFF563208)
                            jackpotClaimed -> Color(0xFF12453F)
                            else -> Color(0x332D245C)
                        },
                        border = BorderStroke(
                            width = if (jackpotToday) 3.dp else 2.dp,
                            color = when {
                                jackpotToday -> CandyPalette.GoldTop
                                jackpotClaimed -> CandyPalette.MintEquipped
                                else -> CandyPalette.PinkBright
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("🏆", fontSize = 30.sp)
                                Column(
                                    modifier = Modifier.weight(1f).padding(start = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = "DAY 7 JACKPOT",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
                                        color = CandyPalette.GoldTop
                                    )
                                    Text(
                                        text = jackpot.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (jackpotClaimed) {
                                    Text("✓", fontSize = 25.sp, color = CandyPalette.MintEquipped)
                                } else if (jackpotToday) {
                                    Text("TODAY", style = MaterialTheme.typography.labelSmall, color = CandyPalette.GoldTop)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                listOf(
                                    "+${jackpot.gems} Gems",
                                    "+${jackpot.crowns} Crowns",
                                    "${jackpot.bonusSkinId?.replaceFirstChar { it.uppercase() } ?: "Bonus skin"} Skin"
                                ).forEach { rewardLabel ->
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        color = Color(0x33FFD45A),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = rewardLabel,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 7.dp),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                            color = Color(0xFFFFEAA3),
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (prizeName != null) {
                                Text(
                                    text = "PLUS: Unlock your custom character — $prizeName",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                                    color = CandyPalette.IceBlue,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    CandyActionButton(
                        text = if (claimable) {
                            stringResource(R.string.action_claim_daily, rewards[safeNextDayIndex].day)
                        } else {
                            stringResource(R.string.label_daily_claimed)
                        },
                        onClick = onClaim,
                        primary = claimable,
                        enabled = claimable,
                        modifier = Modifier.testTag("claim_daily_button")
                    )
                }
            }
        }
    }
}
@Composable
fun GameOverOverlay(
    title: String,
    score: Int,
    best: Int,
    gems: Int,
    maxStreak: Int,
    bestStreak: Int,
    obstaclesCleared: Int,
    candiesCrushed: Int,
    powerUpsCollected: Int = 0,
    unlockedLevelName: String = "",
    nextLevelName: String? = null,
    nextLevelGoal: Int = 0,
    onAgain: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenLevels: () -> Unit,
    onQuitGame: () -> Unit
) {
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    CandyCardDialog(title = title, ribbon = CandyFrame.GoldRibbon) {
        if (unlockedLevelName.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x33FFD24D))
                    .border(2.dp, CandyPalette.GoldTop, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "🌙 New level open: $unlockedLevelName",
                    style = MaterialTheme.typography.titleMedium,
                    color = CandyPalette.GoldTop,
                    textAlign = TextAlign.Center
                )
            }
        }
        CardStatRow(stringResource(R.string.label_score), score.toString())
        CardStatRow(stringResource(R.string.label_best), best.toString())
        CardStatRow(stringResource(R.string.label_gems), gems.toString())
        CardStatRow(stringResource(R.string.label_best_streak), "$maxStreak · Best $bestStreak")
        CardStatRow(stringResource(R.string.label_cleared_crushed), "$obstaclesCleared / $candiesCrushed")
        CardStatRow(stringResource(R.string.label_powerups), powerUpsCollected.toString())
        if (unlockedLevelName.isEmpty() && nextLevelName != null && nextLevelGoal > 0) {
            val ratio = (best.toFloat() / nextLevelGoal).coerceIn(0f, 1f)
            Text(
                text = "Next: $nextLevelName at ${nf.format(nextLevelGoal)}",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x40FFFFFF))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFFF7AC8), Color(0xFFFFE066), Color(0xFF6EF0FF))))
                )
            }
        }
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
        CandyActionButton(
            text = stringResource(R.string.action_quit_game),
            onClick = onQuitGame,
            primary = false,
            modifier = Modifier.testTag("over_quit_button")
        )
    }
}

@Composable
fun QuitMenuOverlay(
    activeLevelName: String,
    bestScore: Int,
    gems: Int,
    dailyStreak: Int,
    inRun: Boolean,
    onStay: () -> Unit,
    onChooseLevel: () -> Unit,
    onMainMenu: () -> Unit,
    onExitApp: () -> Unit
) {
    BackHandler(onBack = onStay)
    CandyCardDialog(title = stringResource(R.string.label_quit_title), ribbon = CandyFrame.PinkRibbon) {
        // Candy decoration strip, as in the Quit Game mockup
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x40FF8BB8))
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "💎  🍭  🧸  🍬",
                fontSize = 26.sp,
                textAlign = TextAlign.Center
            )
        }
        Text(
            text = stringResource(R.string.label_quit_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = CandyPalette.IceBlue,
            textAlign = TextAlign.Center
        )
        CardStatRow("Level", activeLevelName)
        CardStatRow(stringResource(R.string.label_best), bestScore.toString())
        CardStatRow(stringResource(R.string.label_gems), "◆ $gems")
        CardStatRow("Daily Streak", "${dailyStreak}d")
        Spacer(Modifier.height(4.dp))
        // CANCEL: teal, keeps the player in the run
        PixelButton(
            text = stringResource(R.string.action_stay_play),
            onClick = onStay,
            fill = listOf(Color(0xFF5FF0E4), Color(0xFF14A8A0)),
            textFill = listOf(Color(0xFFFFFFFF), Color(0xFFD8FFFA)),
            textOutline = Color(0xFF0B4D4A),
            modifier = Modifier.fillMaxWidth().testTag("quit_stay_button")
        )
        CandyActionButton(
            text = stringResource(R.string.action_choose_level),
            onClick = onChooseLevel,
            primary = false,
            modifier = Modifier.testTag("quit_choose_level_button")
        )
        if (inRun) {
            CandyActionButton(
                text = stringResource(R.string.action_main_menu),
                onClick = onMainMenu,
                primary = false,
                modifier = Modifier.testTag("quit_to_menu_button")
            )
        }
        // QUIT: red, closes the app
        PixelButton(
            text = stringResource(R.string.action_exit_app),
            onClick = onExitApp,
            fill = listOf(Color(0xFFFF5470), Color(0xFFC4123F)),
            textFill = listOf(Color(0xFFFFF7B0), Color(0xFFFFC53D)),
            textOutline = Color(0xFF5A0A2A),
            modifier = Modifier.fillMaxWidth().testTag("quit_exit_button")
        )
    }
}

@Composable
fun PlinkoOverlay(
    hud: HudSnapshot,
    prizeName: String? = null,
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
        CandyModalFrame(
            modifier = Modifier.widthIn(max = 380.dp),
            title = stringResource(R.string.label_plinko),
            ribbon = CandyFrame.BlueRibbon
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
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
                if (prizeName != null) {
                    Text(
                        text = "Prize skin on the board: $prizeName",
                        style = MaterialTheme.typography.titleSmall,
                        color = CandyPalette.GoldTop,
                        textAlign = TextAlign.Center
                    )
                }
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
    onSaveAndQuit: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val listState = rememberLazyListState()
    LaunchedEffect(save.level) {
        val idx = GameCatalog.LEVELS.indexOfFirst { it.id == save.level }.coerceAtLeast(0)
        listState.scrollToItem(idx)
    }
    val curLevel = save.currentLevel()
    val dailyLevel = GameCatalog.dailyChallengeLevel()
    val weatherLevel = GameCatalog.dailyWeatherChallengeLevel()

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
        CandyModalFrame(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .heightIn(max = 640.dp)
                .clickable(enabled = false) {}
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
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CandyArcadeWaveText(
                            text = stringResource(R.string.label_levels),
                            fontSize = 26.sp,
                            primaryColors = listOf(Color.White, Color(0xFFBFE6FF)),
                            outlineColor = Color(0xFF142450),
                            waveAmplitudeDp = 1.0f,
                            tiltAmplitudeDeg = 0f,
                            strokeWidthDp = 3.dp
                        )
                    }
                    Spacer(Modifier.size(48.dp))
                }
                Spacer(Modifier.height(12.dp))
                // Banner art for the selected level, newest sets first.
                Image(
                    painter = painterResource(
                        when {
                            GameCatalog.isFestivalLevel(curLevel.index) -> festivalLevelBanners[
                                GameCatalog.festivalStyle(curLevel.index).coerceIn(festivalLevelBanners.indices)
                            ]
                            curLevel.index >= GameCatalog.NEW_SETS3_FIRST_INDEX -> newSetBanners[
                                GameCatalog.NEW_SETS_COUNT + GameCatalog.NEW_SETS2_COUNT +
                                    ((curLevel.index - GameCatalog.NEW_SETS3_FIRST_INDEX) / 10)
                                        .coerceAtMost(GameCatalog.NEW_SETS3_COUNT - 1)
                            ]
                            curLevel.index >= GameCatalog.NEW_SETS2_FIRST_INDEX -> newSetBanners[
                                GameCatalog.NEW_SETS_COUNT +
                                    ((curLevel.index - GameCatalog.NEW_SETS2_FIRST_INDEX) / 10)
                                        .coerceAtMost(GameCatalog.NEW_SETS2_COUNT - 1)
                            ]
                            curLevel.index >= GameCatalog.NEW_SETS_FIRST_INDEX -> newSetBanners[
                                ((curLevel.index - GameCatalog.NEW_SETS_FIRST_INDEX) / 10)
                                    .coerceAtMost(GameCatalog.NEW_SETS_COUNT - 1)
                            ]
                            // Christmas stages use snowy village, train, workshop and ice-castle artwork.
                            GameCatalog.christmasStyle(curLevel.index) == 0 -> R.drawable.level_design_gingerbread_aurora
                            GameCatalog.christmasStyle(curLevel.index) == 1 -> R.drawable.level_design_frozen_aurora_bridge
                            GameCatalog.christmasStyle(curLevel.index) == 2 -> R.drawable.level_design_chocolate_factory
                            GameCatalog.christmasStyle(curLevel.index) == 3 -> R.drawable.level_design_frost_crystal_grotto
                            // The newest picture levels get their own banner art, keyed by theme.
                            curLevel.themeIndex == GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX -> R.drawable.level_design_celestial_temple
                            curLevel.themeIndex == GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> R.drawable.level_design_starlight_dreamland
                            curLevel.themeIndex == GameCatalog.RAINBOW_FALLS_THEME_INDEX -> R.drawable.level_design_rainbow_crystal_falls
                            curLevel.themeIndex == GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> R.drawable.level_design_mushroom_grove
                            curLevel.themeIndex == GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> R.drawable.level_design_cloud_kingdom
                            curLevel.themeIndex == GameCatalog.FROST_GROTTO_THEME_INDEX -> R.drawable.level_design_frost_crystal_grotto
                            curLevel.themeIndex == GameCatalog.PATISSERIE_CITY_THEME_INDEX -> R.drawable.level_design_patisserie_city
                            curLevel.themeIndex == GameCatalog.DONUT_FACTORY_THEME_INDEX -> R.drawable.level_design_donut_factory
                            curLevel.themeIndex == GameCatalog.COVE_BOARDWALK_THEME_INDEX -> R.drawable.level_design_candy_cove_boardwalk
                            curLevel.themeIndex == GameCatalog.COTTON_CARNIVAL_THEME_INDEX -> R.drawable.level_design_cotton_candy_carnival
                            curLevel.themeIndex == GameCatalog.PANCAKE_HILLS_THEME_INDEX -> R.drawable.level_design_pancake_hills
                            curLevel.themeIndex == GameCatalog.CHURRO_CANYON_THEME_INDEX -> R.drawable.level_design_churro_canyon
                            curLevel.themeIndex == GameCatalog.GUMMY_JUNGLE_THEME_INDEX -> R.drawable.level_design_gummy_jungle
                            curLevel.themeIndex == GameCatalog.NEON_ARCADE_THEME_INDEX -> R.drawable.level_design_neon_candy_arcade
                            curLevel.themeIndex == GameCatalog.GINGERBREAD_THEME_INDEX -> R.drawable.level_design_gingerbread_aurora
                            curLevel.themeIndex == GameCatalog.CRYSTAL_CAVE_THEME_INDEX -> R.drawable.level_design_crystal_cavern
                            curLevel.themeIndex == GameCatalog.MARSHMALLOW_THEME_INDEX -> R.drawable.level_design_marshmallow_meltdown
                            curLevel.themeIndex == GameCatalog.BOBA_THEME_INDEX -> R.drawable.level_design_boba_lantern_lane
                            curLevel.themeIndex == GameCatalog.ICE_CREAM_THEME_INDEX -> R.drawable.level_design_ice_cream_cloudland
                            // The three daytime city levels get their own banner art, keyed by theme.
                            curLevel.themeIndex == GameCatalog.CRITTER_KINGDOM_THEME_INDEX -> R.drawable.level_design_candy_critter_kingdom
                            curLevel.themeIndex == GameCatalog.SUGAR_METROPOLIS_THEME_INDEX -> R.drawable.level_design_sugar_metropolis
                            curLevel.themeIndex == GameCatalog.SUGAR_BOULEVARD_THEME_INDEX -> R.drawable.level_design_sugar_boulevard
                            // The newest night levels get their own banner art, keyed by theme.
                            curLevel.themeIndex == GameCatalog.CRYSTAL_NEST_THEME_INDEX -> R.drawable.level_design_crystal_nest
                            curLevel.themeIndex == GameCatalog.GUMMY_PARADE_THEME_INDEX -> R.drawable.level_design_gummy_parade
                            curLevel.themeIndex == GameCatalog.GOLDEN_COOP_THEME_INDEX -> R.drawable.level_design_golden_coop
                            curLevel.themeIndex == GameCatalog.BURGER_THEME_INDEX -> R.drawable.level_design_burger_boulevard
                            curLevel.themeIndex == GameCatalog.RUNWAY_THEME_INDEX -> R.drawable.level_design_candy_runway
                            // Six night picture levels get their own banner art.
                            curLevel.index >= GameCatalog.SNACK_FIRST_INDEX -> R.drawable.level_design_snack
                            curLevel.index >= GameCatalog.CUPCAKE_HOUSE_FIRST_INDEX -> R.drawable.level_design_cupcake_house
                            curLevel.index >= GameCatalog.GARDEN_FIRST_INDEX -> R.drawable.level_design_garden
                            curLevel.index >= GameCatalog.RAINY_FIRST_INDEX -> R.drawable.level_design_rainy
                            curLevel.index >= GameCatalog.GUMMY_EGG_FIRST_INDEX -> R.drawable.level_design_gummy_egg
                            curLevel.index >= GameCatalog.CHICK_FIRST_INDEX -> R.drawable.level_design_chick
                            curLevel.index >= 226 -> R.drawable.level_design_cotton_b
                            curLevel.index >= GameCatalog.COTTON_FIRST_INDEX -> R.drawable.level_design_cotton_a
                            curLevel.index >= GameCatalog.SWEETS_FIRST_INDEX -> R.drawable.level_design_sweets
                            curLevel.index >= GameCatalog.CAKE_FIRST_INDEX -> R.drawable.level_design_cake
                            curLevel.index >= GameCatalog.CAFE_FIRST_INDEX -> R.drawable.level_design_cafe
                            curLevel.index >= GameCatalog.ALIEN_FIRST_INDEX -> R.drawable.level_design_alien
                            curLevel.index >= GameCatalog.SUNRISE_FIRST_INDEX -> R.drawable.level_design_sunrise
                            curLevel.index >= GameCatalog.TWILIGHT_FIRST_INDEX -> R.drawable.level_design_twilight
                            curLevel.index >= GameCatalog.DREAM_FIRST_INDEX -> R.drawable.level_design_dream
                            curLevel.index >= 120 -> R.drawable.level_design_new
                            else -> R.drawable.level_design_preview
                        }
                    ),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(118.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(2.dp, Color.White, RoundedCornerShape(18.dp))
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    item(key = "daily_challenge_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "TODAY'S DAILY CHALLENGE",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.Black),
                                color = Color(0xFFFFE28A)
                            )
                            Text(
                                text = "A rotating bonus course · ${dailyLevel.name} · Win for 100 gems + 5 crowns",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                    item(key = "daily_challenge_level") {
                        LevelRow(
                            level = dailyLevel,
                            isOpen = true,
                            isSelected = save.level == dailyLevel.id,
                            best = save.levelBest[dailyLevel.id] ?: 0,
                            plushThumb = plushThumb,
                            onClick = { onSelectLevel(dailyLevel.id) }
                        )
                    }
                    item(key = "daily_weather_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "TODAY'S WEATHER RUN",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.Black),
                                color = Color(0xFF9DEBFF)
                            )
                            Text(
                                text = "A daily-changing weather course · ${weatherLevel.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                    item(key = "daily_weather_level") {
                        LevelRow(
                            level = weatherLevel,
                            isOpen = true,
                            isSelected = save.level == weatherLevel.id,
                            best = save.levelBest[weatherLevel.id] ?: 0,
                            plushThumb = plushThumb,
                            onClick = { onSelectLevel(weatherLevel.id) }
                        )
                    }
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
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CandyPillButton(
                        text = stringResource(R.string.action_play_level),
                        onClick = onBack,
                        gradient = listOf(CandyPalette.TealBright, CandyPalette.TealDeep),
                        textColor = CandyPalette.TealText,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("levels_play_button")
                    )
                    CandyPillButton(
                        text = "${stringResource(R.string.action_save_level_quit)} · Lv.${curLevel.index + 1}",
                        onClick = onSaveAndQuit,
                        gradient = listOf(CandyPalette.PinkBright, CandyPalette.PinkDeep),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("levels_quit_button")
                    )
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
                text = if (GameCatalog.isFixedNightTheme(level.themeIndex)) "🌙 ${level.name}" else level.name,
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
            Box(
                modifier = Modifier
                    .shadow(8.dp, RoundedCornerShape(999.dp))
                    .background(Color(0xA6132248), RoundedCornerShape(999.dp))
                    .border(2.5.dp, Color(0x99FFFFFF), RoundedCornerShape(999.dp))
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                CandyArcadeWaveText(
                    text = message.orEmpty(),
                    fontSize = 22.sp,
                    primaryColors = listOf(Color.White, Color(0xFFFFC9EA)),
                    accentColors = listOf(Color(0xFFFFF6A8), Color(0xFFFFBA2E)),
                    outlineColor = Color(0xFF470B3D),
                    waveAmplitudeDp = 1.0f,
                    tiltAmplitudeDeg = 0f,
                    strokeWidthDp = 3.dp,
                    rainbowCycle = true
                )
            }
        }
    }
}

/** Banner art ordered to match the 22 art-directed festival stage names. */
private val festivalLevelBanners = listOf(
    R.drawable.level_design_ringed_galaxy_planets,
    R.drawable.level_design_lava_caverns,
    R.drawable.level_design_donut_factory,
    R.drawable.level_design_cupcake_house,
    R.drawable.level_design_garden,
    R.drawable.level_design_crystal_kingdom,
    R.drawable.level_design_sugar_metropolis,
    R.drawable.level_design_moonlit_star_stairway,
    R.drawable.level_design_marshmallow_meltdown,
    R.drawable.level_design_rainbow_arch_clouds,
    R.drawable.level_design_candy_rainbow_road,
    R.drawable.level_design_gummy_parade,
    R.drawable.level_design_neon_candy_arcade,
    R.drawable.level_design_sunken_pearl_palace,
    R.drawable.level_design_ringed_galaxy_planets,
    R.drawable.level_design_sakura_shrine_bridge,
    R.drawable.level_design_dragon_palace,
    R.drawable.level_design_violet_crystal_cavern,
    R.drawable.level_design_carnival_pier,
    R.drawable.level_design_celestial_temple,
    R.drawable.level_design_golden_dragon_gate,
    R.drawable.level_design_cotton_candy_carnival
)

/** Level banner art for the new biome sets, in order: 13, then 10, then 5. */
private val newSetBanners = listOf(
    R.drawable.level_design_chocolate_factory,
    R.drawable.level_design_gingerbread_galaxy,
    R.drawable.level_design_dragon_palace,
    R.drawable.level_design_gummy_rainbow,
    R.drawable.level_design_crystal_kingdom,
    R.drawable.level_design_neon_star_road,
    R.drawable.level_design_ice_cream_sundae,
    R.drawable.level_design_carnival_pier,
    R.drawable.level_design_lava_caverns,
    R.drawable.level_design_coral_reef,
    R.drawable.level_design_jungle_temple,
    R.drawable.level_design_sky_islands,
    R.drawable.level_design_amethyst_caverns,
    R.drawable.level_design_frozen_aurora_bridge,
    R.drawable.level_design_jungle_waterfall_temple,
    R.drawable.level_design_sunken_pearl_palace,
    R.drawable.level_design_sakura_shrine_bridge,
    R.drawable.level_design_dragonfire_lava_bridge,
    R.drawable.level_design_golden_sky_temple,
    R.drawable.level_design_moonlit_star_stairway,
    R.drawable.level_design_rainbow_crystal_falls_biome,
    R.drawable.level_design_glowing_mushroom_grove,
    R.drawable.level_design_rainbow_arch_clouds,
    R.drawable.level_design_pink_crystal_castle,
    R.drawable.level_design_candy_rainbow_road,
    R.drawable.level_design_golden_dragon_gate,
    R.drawable.level_design_violet_crystal_cavern,
    R.drawable.level_design_ringed_galaxy_planets
)

/**
 * Daily Lucky Drop mini-game: pick one of three candy capsules. The prize
 * (rare character variant, rare trail, unowned variant/trail, or gems) is
 * rolled once per day; picking any capsule reveals that day's prize and
 * unlocks it immediately. Already-claimed days show the capsules checked.
 */
@Composable
fun LuckyDropOverlay(save: SaveData, onClaim: () -> Unit, onClose: () -> Unit) {
    val ready = save.canClaimLuckyDrop(System.currentTimeMillis() / 86_400_000L)
    var picked by remember { mutableStateOf(-1) }
    // Candy elevator ride down into the mini-game: the cabin (with Puffles
    // riding inside) descends the frosting shaft, then the doors open on
    // the capsule room where characters unlock.
    val descent = remember { Animatable(0f) }
    var arrived by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        descent.animateTo(1f, tween(2200, easing = FastOutSlowInEasing))
        arrived = true
    }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xB31E0E33))
            .padding(horizontal = 16.dp, vertical = 24.dp)
            .clickable { onClose() },
        contentAlignment = Alignment.Center
    ) {
        FrostingPanel(modifier = Modifier.widthIn(max = 420.dp).clickable { }.testTag("lucky_drop_overlay")) {
            Text("🍀 Lucky Drop",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold),
                color = CandyRushStyle.CandyGold, textAlign = TextAlign.Center)
            Text(
                when {
                    !arrived -> "🛗 Riding the candy elevator down with the Puffles..."
                    ready -> "Pick a candy capsule! Rare Puffles and trails hide inside - one drop every day."
                    else -> "Today's drop is claimed ✓ - a new capsule set drops tomorrow!"
                },
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                color = Color.White, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            if (!arrived) {
                CandyElevatorDescent(progress = descent.value)
                Spacer(Modifier.height(10.dp))
            }
            if (arrived) Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                listOf("🍬", "🍭", "🧁").forEachIndexed { i, candy ->
                    val isPicked = picked == i
                    Box(
                        modifier = Modifier.weight(1f).heightIn(min = 92.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                if (isPicked) Color(0xFFFFC93D)
                                else if (ready) Color(0xFFFF5C8A) else Color(0xFF475C88)
                            )
                            .border(3.dp, CandyRushStyle.FrostingCream, RoundedCornerShape(24.dp))
                            .clickable(enabled = ready && picked < 0) {
                                picked = i
                                onClaim()
                            }
                            .testTag("lucky_capsule_$i"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (isPicked) "✨" else candy, fontSize = 40.sp, textAlign = TextAlign.Center)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                when {
                    picked >= 0 -> "✨ Prize unlocked and added to your collection! Come back tomorrow for another drop."
                    ready -> "Top prizes: Rainbow Prism, Golden Ember, Rainbow Fire + Rainbow Lightning trails!"
                    else -> "Rare variants drop here - check back daily so you don't miss one."
                },
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = Color.White, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            CandyPillButton(
                text = "Close",
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().testTag("lucky_drop_close"),
                gradient = listOf(Color(0xFFFF5C8A), Color(0xFFD6336C))
            )
        }
    }
}

/**
 * Animated candy elevator: frosting shaft, striped cabin descending with
 * three Puffles visible through the glass, floor lights passing by.
 * Drawn back-to-front so the Puffles stay clearly visible in the cabin.
 */
@Composable
fun CandyElevatorDescent(progress: Float) {
    Canvas(modifier = Modifier.fillMaxWidth().height(240.dp).testTag("lucky_elevator")) {
        val w = size.width; val h = size.height
        // Shaft (background)
        drawRoundRect(Color(0xFF2A1245), Offset(w * 0.30f, 0f), Size(w * 0.40f, h),
            CornerRadius(24f, 24f))
        drawRoundRect(Color(0xFFFF5C8A), Offset(w * 0.30f, 0f), Size(10f, h))
        drawRoundRect(Color(0xFFFF5C8A), Offset(w * 0.70f - 10f, 0f), Size(10f, h))
        // Passing floor lights
        for (i in 0..5) {
            val y = ((i / 6f + progress * 1.4f) % 1f) * h
            drawCircle(Color(0xFFFFC93D), 7f, Offset(w * 0.345f, y))
            drawCircle(Color(0xFF5CC8FF), 7f, Offset(w * 0.655f, y))
        }
        // Cabin descending
        val cabinW = w * 0.34f; val cabinH = h * 0.42f
        val cabinX = w * 0.33f
        val cabinY = progress * (h - cabinH - 14f) + 6f
        drawRoundRect(Color(0xFFFFF6EA), Offset(cabinX, cabinY), Size(cabinW, cabinH),
            CornerRadius(26f, 26f))
        drawRoundRect(Color(0xFFD6336C), Offset(cabinX, cabinY), Size(cabinW, cabinH * 0.20f),
            CornerRadius(26f, 26f))
        // Glass
        drawRoundRect(Color(0xFFBFEFFF), Offset(cabinX + 12f, cabinY + cabinH * 0.24f),
            Size(cabinW - 24f, cabinH * 0.62f), CornerRadius(18f, 18f))
        // Puffles riding inside (front layer, fully opaque)
        val puffleColors = listOf(Color(0xFF4FB3E8), Color(0xFFFF8FC8), Color(0xFF7AE08A))
        puffleColors.forEachIndexed { i, color ->
            val cx = cabinX + cabinW * (0.26f + i * 0.24f)
            val cy = cabinY + cabinH * 0.60f
            val r = cabinW * 0.105f
            // fluff bumps
            for (a in 0..7) {
                val ang = a * 0.785f
                drawCircle(color, r * 0.42f,
                    Offset(cx + kotlin.math.cos(ang) * r * 0.82f, cy + kotlin.math.sin(ang) * r * 0.82f))
            }
            drawCircle(color, r, Offset(cx, cy))
            drawCircle(Color.White, r * 0.30f, Offset(cx - r * 0.34f, cy - r * 0.12f))
            drawCircle(Color.White, r * 0.30f, Offset(cx + r * 0.34f, cy - r * 0.12f))
            drawCircle(Color(0xFF241430), r * 0.16f, Offset(cx - r * 0.34f, cy - r * 0.10f))
            drawCircle(Color(0xFF241430), r * 0.16f, Offset(cx + r * 0.34f, cy - r * 0.10f))
            drawCircle(Color(0xFFFF9AD5), r * 0.20f, Offset(cx - r * 0.58f, cy + r * 0.30f))
            drawCircle(Color(0xFFFF9AD5), r * 0.20f, Offset(cx + r * 0.58f, cy + r * 0.30f))
        }
        // Floor indicator arrow
        val arrowY = cabinY + cabinH * 0.10f
        drawCircle(Color(0xFFFFC93D), 13f, Offset(w * 0.5f, arrowY))
        drawLine(Color(0xFF5A2A00), Offset(w * 0.5f, arrowY - 7f), Offset(w * 0.5f, arrowY + 7f), 5f)
        drawLine(Color(0xFF5A2A00), Offset(w * 0.5f - 6f, arrowY + 1f), Offset(w * 0.5f, arrowY + 8f), 5f)
        drawLine(Color(0xFF5A2A00), Offset(w * 0.5f + 6f, arrowY + 1f), Offset(w * 0.5f, arrowY + 8f), 5f)
    }
}
