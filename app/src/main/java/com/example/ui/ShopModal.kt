package com.example.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CustomModelKind
import com.example.data.GameCatalog
import com.example.data.UnlockRuleType
import com.example.engine.MakerPreviewGLRenderer
import com.example.ui.theme.CandyPalette
import com.example.ui.theme.JetBrainsMonoFontFamily

private fun opaqueColor(rgb: Int): Color = Color((0xFF000000L or (rgb.toLong() and 0xFFFFFFL)))

@Composable
fun ShopOverlay(
    uiState: CandyUiState,
    makerRenderer: MakerPreviewGLRenderer,
    onClose: () -> Unit,
    onSelectTab: (ShopTab) -> Unit,
    onCloseCode: () -> Unit,
    onChooseSkinOrTrail: (isSkin: Boolean, id: String) -> Unit,
    onDeleteCustomChar: (String) -> Unit,
    onCreateFromImage: () -> Unit,
    onChooseWorld: (key: String, id: String) -> Unit,
    onSetLabSourceMode: (LabSourceMode) -> Unit,
    onSetLabName: (String) -> Unit,
    onSetLabImageStyle: (CustomModelKind) -> Unit,
    onSetLabUnlockType: (UnlockRuleType) -> Unit,
    onSetLabUnlockTarget: (Int) -> Unit,
    onToggleKeepOriginalTexture: (Boolean) -> Unit,
    onToggleLabKeepModelEyes: () -> Unit,
    onSelectMakerPalette: (String) -> Unit,
    onPickMakerColor: (Int) -> Unit,
    onPick3DModel: () -> Unit,
    onPickImageTo3D: () -> Unit,
    onPickAlbedoImage: () -> Unit,
    onPickRoughnessImage: () -> Unit,
    onSelectPattern: (String) -> Unit,
    onSetPatternCategory: (String) -> Unit,
    onCyclePatternTile: () -> Unit,
    onTogglePatternBump: () -> Unit,
    onTogglePatternSpin: () -> Unit,
    onTogglePatternKeepEyes: () -> Unit,
    onSaveBumpPng: () -> Unit,
    onSaveAll32Sheet: () -> Unit,
    onSaveAll12UvSkins: () -> Unit,
    onCreateCharacter: () -> Unit,
    onSaveMakerPng: () -> Unit
) {
    BackHandler {
        when {
            uiState.codeModalOpen -> onCloseCode()
            uiState.shopTab == ShopTab.MAKER -> onSelectTab(ShopTab.SKINS)
            else -> onClose()
        }
    }

    val walletShake = remember { Animatable(0f) }
    LaunchedEffect(uiState.walletShakeTick) {
        if (uiState.walletShakeTick > 0) {
            walletShake.animateTo(-6f, tween(60))
            walletShake.animateTo(6f, tween(80))
            walletShake.animateTo(-4f, tween(60))
            walletShake.animateTo(0f, tween(60))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x990A1228))
            .clickable(onClick = onClose)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(28.dp),
            color = CandyPalette.NavyDark,
            border = BorderStroke(5.dp, Color.White)
        ) {
            Box(modifier = Modifier.padding(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x24FFFFFF))
                                .border(2.5.dp, Color.White, RoundedCornerShape(12.dp))
                                .testTag("shop_back_button")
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
                                text = stringResource(R.string.label_shop),
                                fontSize = 26.sp,
                                primaryColors = listOf(Color.White, Color(0xFFFFC9EA)),
                                outlineColor = Color(0xFF470B3D),
                                waveAmplitudeDp = 1.0f,
                                tiltAmplitudeDeg = 0f,
                                strokeWidthDp = 3.dp
                            )
                        }
                        Surface(
                            modifier = Modifier.offset { IntOffset(walletShake.value.dp.roundToPx(), 0) },
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xA6144078)
                        ) {
                            Text(
                                text = "◆ ${uiState.save.gems}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Tabs
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ShopTabPill("Puff Bros", uiState.shopTab == ShopTab.SKINS, Modifier.weight(1f)) {
                                onSelectTab(ShopTab.SKINS)
                            }
                            ShopTabPill("Trails", uiState.shopTab == ShopTab.TRAILS, Modifier.weight(1f)) {
                                onSelectTab(ShopTab.TRAILS)
                            }
                            ShopTabPill("World", uiState.shopTab == ShopTab.WORLD, Modifier.weight(1f)) {
                                onSelectTab(ShopTab.WORLD)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ShopTabPill("Game Skin Code", uiState.codeModalOpen, Modifier.weight(1f)) {
                                onSelectTab(ShopTab.CODE)
                            }
                            ShopTabPill("Character Lab", uiState.shopTab == ShopTab.MAKER, Modifier.weight(1f)) {
                                onSelectTab(ShopTab.MAKER)
                            }
                        }
                    }

                    // Content grid
                    when (uiState.shopTab) {
                        ShopTab.SKINS -> SkinsGrid(uiState, onChooseSkinOrTrail, onDeleteCustomChar, onCreateFromImage) {
                            onSelectTab(ShopTab.MAKER)
                        }
                        ShopTab.TRAILS -> TrailsGrid(uiState, onChooseSkinOrTrail)
                        ShopTab.WORLD -> WorldGrid(uiState, onChooseWorld)
                        ShopTab.MAKER, ShopTab.CODE -> Spacer(Modifier.height(460.dp))
                    }
                }

                // Character Lab overlay sheet inside shop card
                if (uiState.shopTab == ShopTab.MAKER && !uiState.codeModalOpen) {
                    SkinMakerSheet(
                        uiState = uiState,
                        makerRenderer = makerRenderer,
                        onBack = { onSelectTab(ShopTab.SKINS) },
                        onSetLabSourceMode = onSetLabSourceMode,
                        onSetLabName = onSetLabName,
                        onSetLabImageStyle = onSetLabImageStyle,
                        onSetLabUnlockType = onSetLabUnlockType,
                        onSetLabUnlockTarget = onSetLabUnlockTarget,
                        onToggleKeepOriginalTexture = onToggleKeepOriginalTexture,
                        onToggleLabKeepModelEyes = onToggleLabKeepModelEyes,
                        onPick3DModel = onPick3DModel,
                        onPickImageTo3D = onPickImageTo3D,
                        onPickAlbedo = onPickAlbedoImage,
                        onPickRough = onPickRoughnessImage,
                        onPickColor = onPickMakerColor,
                        onSelectPalette = onSelectMakerPalette,
                        onSelectPattern = onSelectPattern,
                        onSetPatternCategory = onSetPatternCategory,
                        onCyclePatternTile = onCyclePatternTile,
                        onTogglePatternBump = onTogglePatternBump,
                        onTogglePatternSpin = onTogglePatternSpin,
                        onTogglePatternKeepEyes = onTogglePatternKeepEyes,
                        onSaveBumpPng = onSaveBumpPng,
                        onSaveAll32Sheet = onSaveAll32Sheet,
                        onSaveAll12UvSkins = onSaveAll12UvSkins,
                        onApply = onCreateCharacter,
                        onSavePng = onSaveMakerPng
                    )
                }

                // Game Skin Code overlay sheet
                if (uiState.codeModalOpen) {
                    GameSkinCodeSheet(
                        skinId = uiState.save.skin,
                        onClose = onCloseCode
                    )
                }
            }
        }
    }
}

@Composable
private fun ShopTabPill(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(2.5.dp, if (active) Color.White else Color(0x4DFFFFFF))
    ) {
        Box(
            modifier = Modifier
                .background(
                    if (active) Brush.linearGradient(listOf(CandyPalette.TealBright, CandyPalette.TealDeep))
                    else Brush.linearGradient(listOf(Color(0x14FFFFFF), Color(0x14FFFFFF)))
                )
                .padding(horizontal = 6.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                color = if (active) CandyPalette.TealText else Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SkinsGrid(
    uiState: CandyUiState,
    onChoose: (Boolean, String) -> Unit,
    onDeleteCustomChar: (String) -> Unit,
    onCreateFromImage: () -> Unit,
    onOpenLab: () -> Unit
) {
    val baseSkins = GameCatalog.allSkins(uiState.save.hasCustomSkin)
    val customChars = uiState.save.customCharacters

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        verticalArrangement = Arrangement.spacedBy(9.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        item(span = { GridItemSpan(3) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0x332FE0D2), Color(0x33FF8FC2))))
                    .border(2.dp, CandyPalette.TealBright, RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenLab)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "+ Create in Character Lab",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                        color = Color.White
                    )
                    Text(
                        text = "Import 3D models, turn any image into 3D, or set unlock goals",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = CandyPalette.IceBlue
                    )
                }
                Text(
                    text = "OPEN",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                    color = CandyPalette.GoldHighlight
                )
            }
        }

        item(span = { GridItemSpan(3) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0x33FFD93D), Color(0x33FF8FC2))))
                    .border(2.dp, CandyPalette.GoldHighlight, RoundedCornerShape(14.dp))
                    .clickable(onClick = onCreateFromImage)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "+ Make a character from an image",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                        color = Color.White
                    )
                    Text(
                        text = "Turn a photo into a playable 3D character. Set a score or gem goal to unlock it.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = CandyPalette.IceBlue
                    )
                }
                Text(
                    text = "OPEN",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                    color = CandyPalette.GoldHighlight
                )
            }
        }

        if (customChars.isNotEmpty()) {
            item(span = { GridItemSpan(3) }) {
                WorldSectionHeader("Your Custom Characters")
            }
            items(customChars, key = { it.id }) { ch ->
                val equipped = uiState.save.skin == ch.id
                val thumb = uiState.customCharThumbs[ch.id]
                val statusText = when {
                    equipped -> "Equipped"
                    ch.unlocked -> "Equip"
                    ch.unlockType == UnlockRuleType.SCORE -> "${ch.unlockTarget} pts"
                    else -> "${ch.unlockTarget} ◆"
                }
                Box {
                    ShopItemCard(
                        name = ch.name,
                        stateText = statusText,
                        equipped = equipped,
                        locked = !ch.unlocked,
                        art = {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(opaqueColor(ch.accentColor)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = ch.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                        alpha = if (ch.unlocked) 1f else 0.55f
                                    )
                                }
                                if (!ch.unlocked) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Locked",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .background(Color(0x990A1228), CircleShape)
                                            .padding(4.dp)
                                    )
                                }
                            }
                        },
                        onClick = { onChoose(true, ch.id) }
                    )
                    IconButton(
                        onClick = { onDeleteCustomChar(ch.id) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(28.dp)
                            .padding(2.dp)
                            .testTag("delete_char_${ch.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove ${ch.name}",
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            item(span = { GridItemSpan(3) }) {
                WorldSectionHeader("Puff Bros Roster")
            }
        }

        items(baseSkins, key = { it.id }) { skin ->
            val equipped = uiState.save.skin == skin.id
            val owned = skin.id in uiState.save.skins
            val thumb = if (skin.isCustom) uiState.makerThumbs["custom"] else uiState.skinThumbs[skin.id]
            ShopItemCard(
                name = skin.name,
                stateText = when {
                    equipped -> "Equipped"
                    owned || skin.price == 0 -> "Equip"
                    else -> "${skin.price} ◆"
                },
                equipped = equipped,
                art = {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(opaqueColor(skin.color)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumb != null) {
                            Image(
                                bitmap = thumb.asImageBitmap(),
                                contentDescription = skin.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                },
                onClick = { onChoose(true, skin.id) }
            )
        }
    }
}

@Composable
private fun TrailsGrid(
    uiState: CandyUiState,
    onChoose: (Boolean, String) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        verticalArrangement = Arrangement.spacedBy(9.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        items(GameCatalog.TRAILS, key = { it.id }) { trail ->
            val equipped = uiState.save.trail == trail.id
            val owned = trail.id in uiState.save.trails
            val thumb = uiState.trailThumbs[trail.id]
            val accentColor = trail.colors.firstOrNull() ?: 0x8FA0B8
            ShopItemCard(
                name = trail.name,
                stateText = when {
                    equipped -> "Equipped"
                    owned || trail.price == 0 -> "Equip"
                    else -> "${trail.price} ◆"
                },
                equipped = equipped,
                art = {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(opaqueColor(accentColor).copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumb != null) {
                            Image(
                                bitmap = thumb.asImageBitmap(),
                                contentDescription = trail.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                },
                onClick = { onChoose(false, trail.id) }
            )
        }
    }
}

@Composable
private fun WorldGrid(
    uiState: CandyUiState,
    onChooseWorld: (String, String) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        verticalArrangement = Arrangement.spacedBy(9.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        item(span = { GridItemSpan(3) }) {
            WorldSectionHeader("Sky")
        }
        items(GameCatalog.WORLD_SKY, key = { "sky:${it.id}" }) { item ->
            val tag = "sky:${item.id}"
            val equipped = uiState.save.sky == item.id
            val owned = tag in uiState.save.world
            ShopItemCard(
                name = item.name,
                stateText = if (equipped) "Equipped" else if (owned || item.price == 0) "Equip" else "${item.price} ◆",
                equipped = equipped,
                art = {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(opaqueColor(item.tint))
                    ) {
                        uiState.skyThumb?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = item.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                                alpha = 0.72f
                            )
                        }
                    }
                },
                onClick = { onChooseWorld("sky", item.id) }
            )
        }

        item(span = { GridItemSpan(3) }) {
            WorldSectionHeader("Coins")
        }
        items(GameCatalog.WORLD_COIN, key = { "coin:${it.id}" }) { item ->
            val tag = "coin:${item.id}"
            val equipped = uiState.save.coin == item.id
            val owned = tag in uiState.save.world
            val bmp = uiState.worldThumbs[tag]
            ShopItemCard(
                name = item.name,
                stateText = if (equipped) "Equipped" else if (owned || item.price == 0) "Equip" else "${item.price} ◆",
                equipped = equipped,
                art = { WorldThumbBox(bmp, item.name) },
                onClick = { onChooseWorld("coin", item.id) }
            )
        }

        item(span = { GridItemSpan(3) }) {
            WorldSectionHeader("Gems")
        }
        items(GameCatalog.WORLD_GEM, key = { "gem:${it.id}" }) { item ->
            val tag = "gem:${item.id}"
            val equipped = uiState.save.gem == item.id
            val owned = tag in uiState.save.world
            val bmp = uiState.worldThumbs[tag]
            ShopItemCard(
                name = item.name,
                stateText = if (equipped) "Equipped" else if (owned || item.price == 0) "Equip" else "${item.price} ◆",
                equipped = equipped,
                art = { WorldThumbBox(bmp, item.name) },
                onClick = { onChooseWorld("gem", item.id) }
            )
        }
    }
}

@Composable
private fun WorldSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp, fontSize = 14.sp),
        color = CandyPalette.IceBlue.copy(alpha = 0.9f),
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun WorldThumbBox(bmp: Bitmap?, desc: String) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x33144078)),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = desc,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(44.dp)
            )
        }
    }
}

@Composable
private fun ShopItemCard(
    name: String,
    stateText: String,
    equipped: Boolean,
    locked: Boolean = false,
    art: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                when {
                    equipped -> Color(0x402FE0D2)
                    locked -> Color(0x14FFD93D)
                    else -> Color(0x14FFFFFF)
                }
            )
            .border(
                width = 3.dp,
                color = when {
                    equipped -> CandyPalette.MintEquipped
                    locked -> CandyPalette.GoldHighlight.copy(alpha = 0.55f)
                    else -> Color(0x42FFFFFF)
                },
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        art()
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stateText,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.5.sp),
            color = when {
                equipped -> CandyPalette.MintText
                locked -> CandyPalette.GoldHighlight
                else -> Color.White.copy(alpha = 0.94f)
            }
        )
    }
}

@Composable
private fun GameSkinCodeSheet(
    skinId: String,
    onClose: () -> Unit
) {
    val code = remember(skinId) { GameCatalog.generateSkinCode(skinId) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(CandyPalette.MakerBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.label_game_skin_code),
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFDFF1FF)
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x24FFFFFF))
                    .border(2.dp, Color.White, RoundedCornerShape(12.dp))
                    .testTag("code_close_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = Color.White
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CandyPalette.CodeBg)
                .padding(10.dp)
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
        ) {
            Text(
                text = code,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = CandyPalette.IceBlue
            )
        }

        Text(
            text = "Save this as puffle_uv_<skin>.png in your game's textures folder, then call applySkinToModel(yourModel, 'skinId'). Make the skin in the Character Lab first: the PNG keeps the eyes of your 3D model, so only the body color changes.",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
            color = CandyPalette.MutedBlue,
            fontWeight = FontWeight.Normal
        )
    }
}
