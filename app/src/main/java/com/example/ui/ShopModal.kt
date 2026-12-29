package com.example.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.example.data.PuffleGlitch
import com.example.data.RecolorMode
import com.example.data.UnlockRuleType
import com.example.engine.MakerPreviewGLRenderer
import com.example.graphics.GltfMeshLoader
import com.example.ui.theme.CandyPalette
import com.example.ui.theme.JetBrainsMonoFontFamily

private fun opaqueColor(rgb: Int): Color = Color((0xFF000000L or (rgb.toLong() and 0xFFFFFFL)))

@Composable
fun ShopOverlay(
    uiState: CandyUiState,
    makerRenderer: MakerPreviewGLRenderer,
    onSelectViewerModel: (String) -> Unit,
    onOpenModelViewer: (String) -> Unit,
    onCloseViewer: () -> Unit,
    onViewerChooseSkin: (String) -> Unit,
    onViewerChoosePuffSkin: (String) -> Unit,
    onTargetModel: (String?) -> Unit,
    onApplySkinToTarget: () -> Unit,
    onToggleUvMap: () -> Unit,
    onClose: () -> Unit,
    onSelectTab: (ShopTab) -> Unit,
    onChooseSkinOrTrail: (isSkin: Boolean, id: String) -> Unit,
    onChoosePet: (String) -> Unit,
    onOpenGrotto: () -> Unit,
    onPlayAsPuff: () -> Unit,
    onChooseCharSkin: (String) -> Unit,
    onCloseCharSkins: () -> Unit,
    onDeleteCustomChar: (String) -> Unit,
    onEditCustomChar: (String) -> Unit,
    onCreateFromImage: () -> Unit,
    onChooseWorld: (key: String, id: String) -> Unit,
    onSetLabSourceMode: (LabSourceMode) -> Unit,
    onSetLabName: (String) -> Unit,
    onSetLabImageStyle: (CustomModelKind) -> Unit,
    onSetLabUnlockType: (UnlockRuleType) -> Unit,
    onSetLabUnlockTarget: (Int) -> Unit,
    onToggleLabAsPrize: () -> Unit,
    onToggleKeepOriginalTexture: (Boolean) -> Unit,
    onToggleLabKeepModelEyes: () -> Unit,
    onSetLabUvMode: (GltfMeshLoader.UvMode) -> Unit,
    onToggleLabFlipV: () -> Unit,
    onSelectMakerPalette: (String) -> Unit,
    onPickMakerColor: (Int) -> Unit,
    onSetRecolorMode: (RecolorMode) -> Unit,
    onSetTintStrength: (Float) -> Unit,
    onRandomSkinTone: () -> Unit,
    onToggleTwoTone: (Boolean) -> Unit,
    onPickTopColor: (Int) -> Unit,
    onPickBottomColor: (Int) -> Unit,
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
        if (uiState.shopTab == ShopTab.MAKER) onSelectTab(ShopTab.SKINS) else onClose()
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
        CandyModalFrame(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .heightIn(max = 720.dp)
                .clickable(enabled = false) {},
            innerPadding = 8.dp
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
                    }

                    // Wallet on its own line, so the title keeps the full width of the header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xA6144078)
                            ) {
                                Text(
                                    text = "👑 ${uiState.save.crowns}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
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
                            ShopTabPill("Pets", uiState.shopTab == ShopTab.PETS, Modifier.weight(1f)) {
                                onSelectTab(ShopTab.PETS)
                            }
                            ShopTabPill("World", uiState.shopTab == ShopTab.WORLD, Modifier.weight(1f)) {
                                onSelectTab(ShopTab.WORLD)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ShopTabPill("Skin from Image", false, Modifier.weight(1f)) {
                                onPickAlbedoImage()
                            }
                            ShopTabPill("Character Lab", uiState.shopTab == ShopTab.MAKER, Modifier.weight(1f)) {
                                onSelectTab(ShopTab.MAKER)
                            }
                        }
                    }

                    // Live preview: equipped Puffle in FRONT of its biome,
                    // animated ground trail painted behind it on the track.
                    if (uiState.shopTab != ShopTab.MAKER && uiState.shopTab != ShopTab.WORLD) {
                        PuffleTrailPreview(uiState = uiState)
                    }

                    // Content grid
                    when (uiState.shopTab) {
                        ShopTab.SKINS -> if (uiState.viewerOpen) {
                            // The 3D viewer opens in this tab, so a model card never sends you to the lab.
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ModelViewerPanel(
                                    uiState = uiState,
                                    makerRenderer = makerRenderer,
                                    onSelectModel = onSelectViewerModel,
                                    onCloseViewer = onCloseViewer,
                                    onChooseSkin = onViewerChooseSkin,
                                    onChoosePuffSkin = onViewerChoosePuffSkin,
                                    onTargetModel = onTargetModel,
                                    onToggleUvMap = onToggleUvMap,
                                    closeLabel = "DONE",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            SkinsGrid(
                                uiState, onChooseSkinOrTrail, onPlayAsPuff, onChooseCharSkin, onCloseCharSkins,
                                onDeleteCustomChar, onEditCustomChar, onCreateFromImage, onOpenModelViewer
                            ) {
                                onSelectTab(ShopTab.MAKER)
                            }
                        }
                        ShopTab.TRAILS -> TrailsGrid(uiState, onChooseSkinOrTrail)
                        ShopTab.PETS -> PetsGrid(uiState, onChoosePet, onOpenGrotto)
                        ShopTab.WORLD -> WorldGrid(uiState, onChooseWorld)
                        ShopTab.MAKER -> Spacer(Modifier.height(460.dp))
                    }
                }

                // Character Lab overlay sheet inside shop card
                if (uiState.shopTab == ShopTab.MAKER) {
                    SkinMakerSheet(
                        uiState = uiState,
                        makerRenderer = makerRenderer,
                        onBack = { onSelectTab(ShopTab.SKINS) },
                        onSetLabSourceMode = onSetLabSourceMode,
                        onSetLabName = onSetLabName,
                        onSetLabImageStyle = onSetLabImageStyle,
                        onSetLabUnlockType = onSetLabUnlockType,
                        onSetLabUnlockTarget = onSetLabUnlockTarget,
                        onToggleLabAsPrize = onToggleLabAsPrize,
                        onToggleKeepOriginalTexture = onToggleKeepOriginalTexture,
                        onToggleLabKeepModelEyes = onToggleLabKeepModelEyes,
                        onSetLabUvMode = onSetLabUvMode,
                        onToggleLabFlipV = onToggleLabFlipV,
                        onPick3DModel = onPick3DModel,
                        onPickImageTo3D = onPickImageTo3D,
                        onPickAlbedo = onPickAlbedoImage,
                        onPickRough = onPickRoughnessImage,
                        onPickColor = onPickMakerColor,
                        onSelectPalette = onSelectMakerPalette,
                        onSelectRecolorMode = onSetRecolorMode,
                        onSetTintStrength = onSetTintStrength,
                        onRandomSkin = onRandomSkinTone,
                        onToggleTwoTone = onToggleTwoTone,
                        onPickTopColor = onPickTopColor,
                        onPickBottomColor = onPickBottomColor,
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
                        onSavePng = onSaveMakerPng,
                        onSelectViewerModel = onSelectViewerModel,
                        onCloseViewer = onCloseViewer,
                        onViewerChooseSkin = onViewerChooseSkin,
                        onViewerChoosePuffSkin = onViewerChoosePuffSkin,
                        onTargetModel = onTargetModel,
                        onApplySkinToTarget = onApplySkinToTarget,
                        onToggleUvMap = onToggleUvMap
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
    onPlayAsPuff: () -> Unit,
    onChooseCharSkin: (String) -> Unit,
    onCloseCharSkins: () -> Unit,
    onDeleteCustomChar: (String) -> Unit,
    onEditCustomChar: (String) -> Unit,
    onCreateFromImage: () -> Unit,
    onOpenViewer: (String) -> Unit,
    onOpenLab: () -> Unit
) {
    val baseSkins = GameCatalog.allSkins(uiState.save.hasCustomSkin)
    val customChars = uiState.save.customCharacters
    // The model you play as, when it is a custom 3D model. Skins then go on that model.
    val equippedChar = customChars.find { it.id == uiState.save.skin }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                        text = "Turn a photo into a playable 3D character. Set a goal to unlock it, or make it the day 7 and Plinko prize.",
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
                val skinName = GameCatalog.allSkins(uiState.save.hasCustomSkin).find { it.id == ch.skin }?.name
                val statusText = when {
                    equipped -> if (skinName != null) "Equipped · $skinName" else "Equipped"
                    ch.unlocked -> "Equip"
                    ch.asPrize -> "🎁 Prize"
                    ch.unlockType == UnlockRuleType.SCORE -> "${ch.unlockTarget} pts"
                    ch.unlockType == UnlockRuleType.COINS -> "${ch.unlockTarget} 👑"
                    ch.unlockType == UnlockRuleType.GEMS -> "${ch.unlockTarget} coins"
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
                        onClick = { onEditCustomChar(ch.id) },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .size(28.dp)
                            .padding(2.dp)
                            .testTag("edit_char_${ch.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit ${ch.name}",
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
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
                    // Opens the 3D viewer here, so the model and its skins show without the lab tab.
                    Text(
                        text = "3D",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x990A1228))
                            .clickable { onOpenViewer(ch.id) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("viewer_card_${ch.id}")
                    )
                }
            }
            // The skins that belong to one custom model. A tap on the model opens this list.
            val skinChar = customChars.find { it.id == uiState.skinCharId }
            if (skinChar != null) {
                item(span = { GridItemSpan(3) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        WorldSectionHeader("${skinChar.name} Skins")
                        Text(
                            text = "HIDE",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                            color = CandyPalette.GoldHighlight,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onCloseCharSkins)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                item(key = "csk:${skinChar.id}:original") {
                    val applied = skinChar.skin.isEmpty()
                    ShopItemCard(
                        name = "Original",
                        stateText = if (applied) "On model" else "Use",
                        equipped = applied,
                        art = {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(opaqueColor(skinChar.accentColor)),
                                contentAlignment = Alignment.Center
                            ) {
                                uiState.customCharThumbs[skinChar.id]?.let { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Original",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        },
                        onClick = { onChooseCharSkin("") }
                    )
                }
                items(GameCatalog.skinsForModel(uiState.save.hasCustomSkin), key = { "csk:${skinChar.id}:${it.id}" }) { skin ->
                    val skinKey = GameCatalog.characterSkinKey(skinChar.id, skin.id)
                    val owned = skinKey in uiState.save.skins
                    val applied = skinChar.skin == skin.id
                    val thumb = uiState.charSkinThumbs[skin.id]
                    ShopItemCard(
                        name = skin.name,
                        stateText = when {
                            applied -> "On model"
                            owned -> "Use"
                            else -> "${skin.price} ◆"
                        },
                        equipped = applied,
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
                        onClick = { onChooseCharSkin(skin.id) }
                    )
                }
            }

            item(span = { GridItemSpan(3) }) {
                WorldSectionHeader("Puff Bros Roster")
            }
        }

        if (equippedChar != null) {
            item(span = { GridItemSpan(3) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0x332FE0D2), Color(0x33FF8FC2))))
                        .border(2.dp, CandyPalette.TealBright, RoundedCornerShape(14.dp))
                        .clickable(onClick = onPlayAsPuff)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Playing as ${equippedChar.name}",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                            color = Color.White
                        )
                        Text(
                            text = "This model takes its skins from its own list. Tap here to go back to the Puff ball.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = CandyPalette.IceBlue
                        )
                    }
                    Text(
                        text = "PUFF BRO",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                        color = CandyPalette.GoldHighlight
                    )
                }
            }
        }

        items(baseSkins.filter { !GameCatalog.isCrystalCharacter(it.id) }, key = { it.id }) { skin ->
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

        // Crystal-gummy characters: full 3D characters with a crystal trait.
        item(span = { GridItemSpan(3) }) {
            WorldSectionHeader("Crystal Gummy Characters")
        }
        item(span = { GridItemSpan(3) }) {
            Text(
                text = "Translucent crystal-gummy heroes. They attract candy crystals and earn bonus gems for each one collected.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = CandyPalette.IceBlue
            )
        }
        items(GameCatalog.CRYSTAL_CHARACTERS, key = { "crystal_char:" + it.id }) { ch ->
            val equipped = uiState.save.skin == ch.id
            val owned = ch.id in uiState.save.skins
            ShopItemCard(
                name = ch.name,
                stateText = when {
                    equipped -> "Equipped · +${ch.crystalBonus}◆/crystal"
                    owned -> "Equip · +${ch.crystalBonus}◆/crystal"
                    else -> "${ch.price} ◆ · ${ch.flavor}"
                },
                equipped = equipped,
                art = {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(opaqueColor(ch.bodyColor)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(opaqueColor(ch.coreColor)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "◆",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                                color = opaqueColor(ch.accentColor)
                            )
                        }
                    }
                },
                onClick = { onChoose(true, ch.id) }
            )
        }

        // Candy crystal collection: counts persist across runs.
        item(span = { GridItemSpan(3) }) {
            WorldSectionHeader(
                "Candy Crystal Collection ${uiState.save.distinctCrystalsCollected()}/${GameCatalog.CANDY_CRYSTALS.size} · ${uiState.save.totalCrystalsCollected()} found"
            )
        }
        item(span = { GridItemSpan(3) }) {
            Text(
                text = "Find candy crystals during runs. Rarer crystals pay more gems. Crystal worlds hide the most.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = CandyPalette.IceBlue
            )
        }
        items(GameCatalog.CANDY_CRYSTALS, key = { "candy_crystal:" + it.id }) { crystal ->
            val count = uiState.save.crystalCount(crystal.id)
            ShopItemCard(
                name = crystal.name,
                stateText = if (count > 0) "×$count · ${crystal.rarity.label}" else "Not found · ${crystal.rarity.label}",
                equipped = count > 0,
                locked = count == 0,
                art = {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(opaqueColor(crystal.color).copy(alpha = if (count > 0) 1f else 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "◆",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
                            color = opaqueColor(crystal.accent)
                        )
                    }
                },
                onClick = { }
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
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
private fun PetsGrid(
    uiState: CandyUiState,
    onChoosePet: (String) -> Unit,
    onOpenGrotto: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var tier by remember { mutableStateOf("All") }
    val tiers = listOf("All", "Native") + GameCatalog.PETS.map { it.bookTier }
        .filter { it.isNotEmpty() }.distinct()
    val pets = GameCatalog.PETS.filter { pet ->
        (tier == "All" || (tier == "Native" && pet.bookTier.isEmpty()) || pet.bookTier == tier) &&
            (query.isBlank() || "${pet.name} ${pet.bookFamily} ${pet.bookTier}"
                .contains(query, ignoreCase = true))
    }
    Column {
        // Entry to the candy-static grotto, where owned companion copies
        // pair up for the Static Duet.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF3B2064))
                .clickable { onOpenGrotto() }
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "✦ Candy-Static Grotto",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    PuffleGlitch.hintFor(uiState.save.companionInstances),
                    color = Color(0xFFE8D8FF),
                    fontSize = 12.sp
                )
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search ${GameCatalog.PETS.size} pets") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tiers.forEach { name ->
                ShopTabPill(name, tier == name, Modifier) { tier = name }
            }
        }
        Text("${pets.size} pets", fontSize = 12.sp)
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(pets, key = { it.id }) { pet ->
                val equipped = uiState.save.pet == pet.id
                val owned = pet.id in uiState.save.pets
                ShopItemCard(
                    name = pet.name,
                    stateText = when {
                        equipped -> pet.abilityLabel
                        owned || pet.price == 0 -> "Equip · ${pet.abilityLabel}"
                        else -> "${pet.price} ◆ · ${pet.abilityLabel}"
                    },
                    equipped = equipped,
                    art = {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .background(opaqueColor(pet.color)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(opaqueColor(pet.accent))
                            )
                        }
                    },
                    onClick = { onChoosePet(pet.id) }
                )
            }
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
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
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


/**
 * Shop preview, drawn strictly back-to-front so nothing hides the Puffle:
 * 1) biome background (sky, candy hills, lollipops),
 * 2) ground track with the equipped trail painted on it, animated and
 *    tapering/fading behind the Puffle,
 * 3) the equipped Puffle pet itself, fully opaque, in front.
 */
@Composable
private fun PuffleTrailPreview(uiState: CandyUiState) {
    val pet = GameCatalog.petById(uiState.save.pet)
    val trail = GameCatalog.TRAILS.firstOrNull { it.id == uiState.save.trail }
    val theme = GameCatalog.THEMES.getOrElse(
        GameCatalog.LEVELS.getOrNull(uiState.save.currentLevel().index)?.themeIndex ?: 0
    ) { GameCatalog.THEMES.first() }
    val pulse = rememberInfiniteTransition(label = "preview")
    val phase by pulse.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Restart),
        label = "trailPhase"
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            modifier = Modifier.fillMaxWidth().height(150.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(2.5.dp, Color.White, RoundedCornerShape(20.dp))
                .testTag("puffle_trail_preview")
        ) {
            val w = size.width; val h = size.height
            val groundY = h * 0.78f
            // 1) Biome background (behind everything)
            drawRect(Brush.verticalGradient(listOf(opaqueColor(theme.skyTint and 0xFFFFFF), Color(0xFFFFE3F2))))
            drawCircle(opaqueColor(theme.grassBase and 0xFFFFFF), w * 0.34f, Offset(w * 0.08f, groundY + h * 0.18f))
            drawCircle(opaqueColor(theme.spongeLight and 0xFFFFFF), w * 0.30f, Offset(w * 0.94f, groundY + h * 0.20f))
            // Lollipops in the biome
            listOf(0.14f to Color(0xFFFF5C8A), 0.86f to Color(0xFF5CC8FF)).forEach { (fx, c) ->
                drawLine(Color.White, Offset(w * fx, groundY), Offset(w * fx, h * 0.34f), 7f)
                drawCircle(c, h * 0.13f, Offset(w * fx, h * 0.26f))
                drawCircle(Color.White, h * 0.07f, Offset(w * fx, h * 0.26f))
                drawCircle(c, h * 0.035f, Offset(w * fx, h * 0.26f))
            }
            // 2) Ground track + painted trail behind the Puffle
            drawRect(opaqueColor(theme.sponge and 0xFFFFFF), Offset(0f, groundY), Size(w, h - groundY))
            drawRect(Color.White.copy(alpha = 0.55f), Offset(0f, groundY), Size(w, 4f))
            val puffleX = w * 0.68f
            val colors = trail?.colors?.takeIf { it.isNotEmpty() } ?: listOf(0xFF5C8A)
            if (trail != null && trail.id != "none") {
                for (i in 0 until 26) {
                    val t = i / 26f
                    val x = puffleX - t * w * 0.58f - phase * (w * 0.58f / 26f)
                    if (x < 6f) continue
                    val wave = kotlin.math.sin((t * 6f - phase * 6.28f)) * h * 0.012f
                    val r = (1f - t) * h * 0.075f + 3f
                    val c = opaqueColor(colors[i % colors.size])
                    // soft glow then bright core, both flat on the ground
                    drawOval(c.copy(alpha = (1f - t) * 0.35f),
                        Offset(x - r * 1.7f, groundY + h * 0.10f + wave - r * 0.42f),
                        Size(r * 3.4f, r * 0.84f))
                    drawOval(c.copy(alpha = (1f - t) * 0.95f),
                        Offset(x - r, groundY + h * 0.10f + wave - r * 0.30f),
                        Size(r * 2f, r * 0.60f))
                    if (trail.kind.name == "FIRE") {
                        val fh = r * (1.5f - t) * (0.8f + 0.3f * kotlin.math.sin(phase * 25f + i))
                        drawOval(Color(0xFFFFE94D).copy(alpha = (1f - t) * 0.9f),
                            Offset(x - r * 0.35f, groundY + h * 0.10f + wave - fh), Size(r * 0.7f, fh))
                    }
                    if (trail.kind.name == "LIGHTNING" && i % 3 == 0) {
                        drawLine(Color.White.copy(alpha = (1f - t) * 0.95f),
                            Offset(x, groundY + h * 0.10f + wave),
                            Offset(x - r * 0.8f, groundY + h * 0.10f + wave - r * 1.6f), 3.5f)
                        drawLine(Color.White.copy(alpha = (1f - t) * 0.95f),
                            Offset(x - r * 0.8f, groundY + h * 0.10f + wave - r * 1.6f),
                            Offset(x - r * 0.2f, groundY + h * 0.10f + wave - r * 2.3f), 3.5f)
                    }
                }
            }
            // 3) The Puffle, in front, fully opaque
            val bob = kotlin.math.sin(phase * 6.28f * 2f) * h * 0.02f
            val cx = puffleX; val cy = groundY - h * 0.20f + bob; val r = h * 0.21f
            val body = opaqueColor(pet.color); val accent = opaqueColor(pet.accent)
            drawOval(Color.Black.copy(alpha = 0.22f), Offset(cx - r * 0.9f, groundY + h * 0.055f), Size(r * 1.8f, r * 0.42f))
            for (a in 0..11) {
                val ang = a * 0.524f
                drawCircle(body, r * 0.36f, Offset(cx + kotlin.math.cos(ang) * r * 0.88f, cy + kotlin.math.sin(ang) * r * 0.88f))
            }
            drawCircle(body, r, Offset(cx, cy))
            drawOval(Color.White.copy(alpha = 0.85f), Offset(cx - r * 0.48f, cy + r * 0.18f), Size(r * 0.96f, r * 0.72f))
            drawCircle(Color.White, r * 0.30f, Offset(cx - r * 0.34f, cy - r * 0.18f))
            drawCircle(Color.White, r * 0.30f, Offset(cx + r * 0.34f, cy - r * 0.18f))
            drawCircle(Color(0xFF241430), r * 0.17f, Offset(cx - r * 0.30f, cy - r * 0.16f))
            drawCircle(Color(0xFF241430), r * 0.17f, Offset(cx + r * 0.38f, cy - r * 0.16f))
            drawCircle(Color.White, r * 0.06f, Offset(cx - r * 0.24f, cy - r * 0.24f))
            drawCircle(Color.White, r * 0.06f, Offset(cx + r * 0.44f, cy - r * 0.24f))
            drawCircle(Color(0xFFFF9AD5), r * 0.20f, Offset(cx - r * 0.62f, cy + r * 0.22f))
            drawCircle(Color(0xFFFF9AD5), r * 0.20f, Offset(cx + r * 0.62f, cy + r * 0.22f))
            drawCircle(accent, r * 0.16f, Offset(cx, cy - r * 1.08f))
            drawOval(accent, Offset(cx - r * 0.95f, groundY - h * 0.015f), Size(r * 0.62f, r * 0.30f))
            drawOval(accent, Offset(cx + r * 0.33f, groundY - h * 0.015f), Size(r * 0.62f, r * 0.30f))
        }
        Text(
            text = "${pet.name} · ${trail?.name ?: "No trail"} · ${theme.name}",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
            color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
