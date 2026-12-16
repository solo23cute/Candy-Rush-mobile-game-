package com.example.ui

import android.graphics.Bitmap
import android.opengl.GLSurfaceView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.CustomModelKind
import com.example.data.GameCatalog
import com.example.data.RecolorMode
import com.example.data.UnlockRuleType
import com.example.engine.MakerPreviewGLRenderer
import com.example.graphics.GltfMeshLoader
import com.example.ui.theme.CandyPalette

private val FUR_COLOR_SWATCHES = listOf(
    0xFFB07CF0.toInt(), 0xFFFF5C8A.toInt(), 0xFFFF8F5A.toInt(), 0xFFFFD93D.toInt(),
    0xFF5CE07A.toInt(), 0xFF5EEAD4.toInt(), 0xFF4DC3FF.toInt(), 0xFF3B2A6B.toInt(),
    0xFF1A1A2E.toInt(), 0xFFFFF6E2.toInt()
)

private val SCORE_TARGETS = listOf(250, 500, 1000, 2500)
private val GEM_TARGETS = listOf(150, 300, 500, 800)
// A run pays score / 10 crowns, and the daily rewards pay 2 to 30, so these are a few runs each.
private val COIN_TARGETS = listOf(250, 500, 1000, 2000)

@Composable
fun SkinMakerSheet(
    uiState: CandyUiState,
    makerRenderer: MakerPreviewGLRenderer,
    onBack: () -> Unit,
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
    onPick3DModel: () -> Unit,
    onPickImageTo3D: () -> Unit,
    onPickAlbedo: () -> Unit,
    onPickRough: () -> Unit,
    onPickColor: (Int) -> Unit,
    onSelectPalette: (String) -> Unit,
    onSelectRecolorMode: (RecolorMode) -> Unit,
    onSetTintStrength: (Float) -> Unit,
    onRandomSkin: () -> Unit,
    onToggleTwoTone: (Boolean) -> Unit,
    onPickTopColor: (Int) -> Unit,
    onPickBottomColor: (Int) -> Unit,
    onSelectPattern: (String) -> Unit,
    onSetPatternCategory: (String) -> Unit,
    onCyclePatternTile: () -> Unit,
    onTogglePatternBump: () -> Unit,
    onTogglePatternSpin: () -> Unit,
    onTogglePatternKeepEyes: () -> Unit,
    onSaveBumpPng: () -> Unit,
    onSaveAll32Sheet: () -> Unit,
    onSaveAll12UvSkins: () -> Unit,
    onApply: () -> Unit,
    onSavePng: () -> Unit,
    onSelectViewerModel: (String) -> Unit,
    onCloseViewer: () -> Unit,
    onViewerChooseSkin: (String) -> Unit,
    onViewerChoosePuffSkin: (String) -> Unit,
    onTargetModel: (String?) -> Unit,
    onApplySkinToTarget: () -> Unit,
    onToggleUvMap: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(CandyPalette.MakerBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x24FFFFFF))
                    .border(2.dp, Color.White, RoundedCornerShape(12.dp))
                    .testTag("maker_close_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.label_char_lab),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = Color(0xFFDFF1FF)
                )
                Text(
                    text = stringResource(R.string.label_char_lab_note),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = CandyPalette.MutedBlue
                )
            }
        }

        // Live 3D Character Lab preview (drag to rotate). Pinned at the top of the Lab, outside
        // the scroll, so the model stays in view while the skin tools scroll.
        ViewerGlBox(makerRenderer = makerRenderer)

        // Scrollable lab workspace
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // The whole UV set of the model, over its own texture. A skin never moves it.
            UvMapPanel(uiState = uiState, onToggleUvMap = onToggleUvMap)

            // The 3D viewer: every model, one row. A tap picks that model for the Lab tools.
            ModelViewerStrip(
                uiState = uiState,
                onSelectModel = onSelectViewerModel,
                onCloseViewer = onCloseViewer,
                onChooseSkin = onViewerChooseSkin,
                onChoosePuffSkin = onViewerChoosePuffSkin,
                onTargetModel = onTargetModel,
                onToggleUvMap = onToggleUvMap,
                autoTarget = true
            )

            // 4 Creation Source Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                LabSourceChip(
                    label = "Puff UV",
                    active = uiState.labSourceMode == LabSourceMode.PUFF_UV,
                    modifier = Modifier.weight(1f).testTag("lab_mode_puff"),
                    onClick = { onSetLabSourceMode(LabSourceMode.PUFF_UV) }
                )
                LabSourceChip(
                    label = "32 Patterns",
                    active = uiState.labSourceMode == LabSourceMode.PATTERN_LAB,
                    modifier = Modifier.weight(1f).testTag("lab_mode_patterns"),
                    onClick = { onSetLabSourceMode(LabSourceMode.PATTERN_LAB) }
                )
                LabSourceChip(
                    label = "3D Model",
                    active = uiState.labSourceMode == LabSourceMode.MODEL_3D,
                    modifier = Modifier.weight(1f).testTag("lab_mode_3d"),
                    onClick = { onSetLabSourceMode(LabSourceMode.MODEL_3D) }
                )
                LabSourceChip(
                    label = "From Image",
                    active = uiState.labSourceMode == LabSourceMode.FROM_IMAGE,
                    modifier = Modifier.weight(1f).testTag("lab_mode_image"),
                    onClick = { onSetLabSourceMode(LabSourceMode.FROM_IMAGE) }
                )
            }

            // Source-specific controls
            when (uiState.labSourceMode) {
                LabSourceMode.PATTERN_LAB -> {
                    PatternLabSection(
                        uiState = uiState,
                        onSelectPattern = onSelectPattern,
                        onSetCategory = onSetPatternCategory,
                        onCycleTile = onCyclePatternTile,
                        onToggleBump = onTogglePatternBump,
                        onToggleSpin = onTogglePatternSpin,
                        onToggleKeepEyes = onTogglePatternKeepEyes,
                        onSaveBumpPng = onSaveBumpPng,
                        onSaveAll32Sheet = onSaveAll32Sheet
                    )
                }

                LabSourceMode.MODEL_3D -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MakerUploadButton(
                            title = "Import 3D Model",
                            subtitle = uiState.labModelLoadedName ?: "Pick .glb / .gltf / .obj",
                            onClick = onPick3DModel,
                            modifier = Modifier.weight(1f).testTag("lab_pick_3d_model")
                        )
                        MakerUploadButton(
                            title = "Add Texture Image",
                            subtitle = if (uiState.makerUploadedAlbedo) "Texture loaded" else "Choose PNG/JPG",
                            onClick = onPickAlbedo,
                            modifier = Modifier.weight(1f).testTag("maker_albedo_btn")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LabChoiceChip(
                            label = "Keep Original Tex",
                            active = uiState.labKeepOriginalTexture,
                            modifier = Modifier.weight(1f),
                            onClick = { onToggleKeepOriginalTexture(true) }
                        )
                        LabChoiceChip(
                            label = "Recolor / Tint",
                            active = !uiState.labKeepOriginalTexture,
                            modifier = Modifier.weight(1f),
                            onClick = { onToggleKeepOriginalTexture(false) }
                        )
                    }
                    // The UV wrap: how the image goes on the model. Any image fits any model.
                    Text(
                        text = "UV wrap",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        color = CandyPalette.MutedBlue
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "uv:auto") {
                            LabChoiceChip(
                                label = "Auto",
                                active = uiState.labUvMode == GltfMeshLoader.UvMode.AUTO,
                                modifier = Modifier.testTag("lab_uv_auto"),
                                onClick = { onSetLabUvMode(GltfMeshLoader.UvMode.AUTO) }
                            )
                        }
                        item(key = "uv:box") {
                            LabChoiceChip(
                                label = "Box",
                                active = uiState.labUvMode == GltfMeshLoader.UvMode.BOX,
                                modifier = Modifier.testTag("lab_uv_box"),
                                onClick = { onSetLabUvMode(GltfMeshLoader.UvMode.BOX) }
                            )
                        }
                        item(key = "uv:sphere") {
                            LabChoiceChip(
                                label = "Ball",
                                active = uiState.labUvMode == GltfMeshLoader.UvMode.SPHERE,
                                modifier = Modifier.testTag("lab_uv_ball"),
                                onClick = { onSetLabUvMode(GltfMeshLoader.UvMode.SPHERE) }
                            )
                        }
                        item(key = "uv:cylinder") {
                            LabChoiceChip(
                                label = "Tube",
                                active = uiState.labUvMode == GltfMeshLoader.UvMode.CYLINDER,
                                modifier = Modifier.testTag("lab_uv_tube"),
                                onClick = { onSetLabUvMode(GltfMeshLoader.UvMode.CYLINDER) }
                            )
                        }
                        item(key = "uv:planar") {
                            LabChoiceChip(
                                label = "Front",
                                active = uiState.labUvMode == GltfMeshLoader.UvMode.PLANAR,
                                modifier = Modifier.testTag("lab_uv_front"),
                                onClick = { onSetLabUvMode(GltfMeshLoader.UvMode.PLANAR) }
                            )
                        }
                        item(key = "uv:flip") {
                            LabChoiceChip(
                                label = "Flip up/down",
                                active = uiState.labFlipV,
                                modifier = Modifier.testTag("lab_uv_flip"),
                                onClick = onToggleLabFlipV
                            )
                        }
                    }
                }

                LabSourceMode.FROM_IMAGE -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MakerUploadButton(
                            title = "Pick Any Image -> 3D",
                            subtitle = if (uiState.labImageSourceLoaded) "Image sculpted!" else "Choose photo or art",
                            onClick = onPickImageTo3D,
                            modifier = Modifier.weight(1f).testTag("lab_pick_image_3d")
                        )
                        MakerUploadButton(
                            title = "Custom Texture",
                            subtitle = if (uiState.makerUploadedAlbedo) "Texture loaded" else "Use sculpted art",
                            onClick = onPickAlbedo,
                            modifier = Modifier.weight(1f).testTag("maker_albedo_btn")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LabChoiceChip(
                            label = "3D Cutout",
                            active = uiState.labImageStyle == CustomModelKind.IMAGE_3D_RELIEF,
                            modifier = Modifier.weight(1f),
                            onClick = { onSetLabImageStyle(CustomModelKind.IMAGE_3D_RELIEF) }
                        )
                        LabChoiceChip(
                            label = "Plush Orb",
                            active = uiState.labImageStyle == CustomModelKind.IMAGE_3D_ORB,
                            modifier = Modifier.weight(1f),
                            onClick = { onSetLabImageStyle(CustomModelKind.IMAGE_3D_ORB) }
                        )
                        LabChoiceChip(
                            label = "Toy Block",
                            active = uiState.labImageStyle == CustomModelKind.IMAGE_3D_BLOCK,
                            modifier = Modifier.weight(1f),
                            onClick = { onSetLabImageStyle(CustomModelKind.IMAGE_3D_BLOCK) }
                        )
                    }
                    // The picture becomes a skin on the model picked in the viewer. The game puts
                    // it in that model's own texture, so the eyes of that model stay.
                    Surface(
                        onClick = onApplySkinToTarget,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                            .testTag("lab_image_skin_to_model"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, CandyPalette.GoldHighlight),
                        color = Color(0x24F59E0B)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Use this image as a skin on the picked model",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp),
                                color = Color(0xFFFDE68A),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    Text(
                        text = "Pick a model, tap SKIN THIS MODEL, then tap here. The eyes of that model stay.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CandyPalette.MutedBlue
                    )
                }

                LabSourceMode.PUFF_UV -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MakerUploadButton(
                            title = "UV Albedo Scan",
                            subtitle = if (uiState.makerUploadedAlbedo) "Albedo loaded" else "Choose photo",
                            onClick = onPickAlbedo,
                            modifier = Modifier.weight(1f).testTag("maker_albedo_btn")
                        )
                        MakerUploadButton(
                            title = "Roughness Scan",
                            subtitle = if (uiState.makerUploadedRough) "Roughness loaded" else "Choose photo",
                            onClick = onPickRough,
                            modifier = Modifier.weight(1f).testTag("maker_rough_btn")
                        )
                    }
                    Surface(
                        onClick = onSaveAll12UvSkins,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("maker_save_all_12_btn"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, Color(0xFFFBBF24)),
                        color = Color(0x24F59E0B)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Save All 12 UV Scan PNGs",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.5.sp),
                                color = Color(0xFFFDE68A),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            if (uiState.labSourceMode != LabSourceMode.PATTERN_LAB &&
                (uiState.labSourceMode != LabSourceMode.MODEL_3D || uiState.labModelHasEyes)
            ) {
                // Eyes stay as they are in the model texture unless you turn this off
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Eyes",
                        style = MaterialTheme.typography.labelSmall,
                        color = CandyPalette.IceBlue
                    )
                    LabChoiceChip(
                        label = if (uiState.labKeepModelEyes) "Keep model eyes" else "Recolor eyes too",
                        active = uiState.labKeepModelEyes,
                        modifier = Modifier.weight(1f).testTag("lab_keep_eyes_chip"),
                        onClick = onToggleLabKeepModelEyes
                    )
                }

                // How the colour goes on, as in the skin studio: fur, colorize or duotone.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Mode",
                        style = MaterialTheme.typography.labelSmall,
                        color = CandyPalette.IceBlue
                    )
                    RecolorMode.values().forEach { mode ->
                        LabChoiceChip(
                            label = mode.label,
                            active = uiState.labRecolorMode == mode,
                            modifier = Modifier.weight(1f).testTag("lab_mode_${mode.name.lowercase()}"),
                            onClick = { onSelectRecolorMode(mode) }
                        )
                    }
                }

                // How strong the colour is: 75% light up to 150% strong.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Strength",
                        style = MaterialTheme.typography.labelSmall,
                        color = CandyPalette.IceBlue
                    )
                    listOf(
                        0.75f to "Light",
                        1.00f to "Normal",
                        1.25f to "Strong",
                        1.50f to "Max"
                    ).forEach { (value, label) ->
                        LabChoiceChip(
                            label = label,
                            active = uiState.labTintStrength == value,
                            modifier = Modifier.weight(1f),
                            onClick = { onSetTintStrength(value) }
                        )
                    }
                }

                // Two colours at once: the top of the body and the bottom in different colours.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Two colours",
                        style = MaterialTheme.typography.labelSmall,
                        color = CandyPalette.IceBlue
                    )
                    LabChoiceChip(
                        label = if (uiState.labTwoTone) "On" else "Off",
                        active = uiState.labTwoTone,
                        modifier = Modifier.weight(1f).testTag("lab_two_tone"),
                        onClick = { onToggleTwoTone(!uiState.labTwoTone) }
                    )
                }
                if (uiState.labTwoTone) {
                    SwatchRow(label = "Top", selected = uiState.labTopColor, onPick = onPickTopColor)
                    SwatchRow(label = "Bottom", selected = uiState.labBottomColor, onPick = onPickBottomColor)
                }

                // Fur / Tint color swatches
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x12FFFFFF))
                        .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (uiState.labSourceMode == LabSourceMode.PUFF_UV) "Fur color" else "Tint",
                        style = MaterialTheme.typography.labelSmall,
                        color = CandyPalette.IceBlue
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        // One tap gives a new random tone from the loaded picture.
                        item(key = "random_tone") {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.sweepGradient(
                                            listOf(
                                                Color(0xFFFF5C8A), Color(0xFFFFD93D),
                                                Color(0xFF5CE07A), Color(0xFF4DC3FF),
                                                Color(0xFFB07CF0), Color(0xFFFF5C8A)
                                            )
                                        )
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                                    .clickable { onRandomSkin() }
                                    .testTag("lab_random_tone"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "🎲",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp)
                                )
                            }
                        }
                        items(FUR_COLOR_SWATCHES) { hex ->
                            val selected = !uiState.labKeepOriginalTexture && uiState.makerSelection == "custom" && uiState.makerColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) CandyPalette.GoldHighlight else Color.White.copy(alpha = 0.6f),
                                        shape = CircleShape
                                    )
                                    .clickable { onPickColor(hex) }
                            )
                        }
                    }
                }

                // UV Preset Swatches Carousel
                val cards = GameCatalog.MAKER_SKINS.map { it.id to it.name } +
                    ("custom" to "Custom Color") +
                    (if (uiState.save.hasCustomSkin) listOf("uvskin" to "My UV Skin") else emptyList())
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(cards, key = { it.first }) { (id, name) ->
                        val active = !uiState.labKeepOriginalTexture && uiState.makerSelection == id
                        val thumb = uiState.makerThumbs[id]
                        Column(
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0x29FDE047) else Color(0x0FFFFFFF))
                                .border(
                                    width = 2.dp,
                                    color = if (active) CandyPalette.GoldHighlight else Color(0x29FFFFFF),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectPalette(id) }
                                .padding(5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Color.Black)
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.5.sp),
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Text(
                text = uiState.makerStatus,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = CandyPalette.MutedBlue
            )

            // Character Name & Unlockability Configuration
            OutlinedTextField(
                value = uiState.labCharacterName,
                onValueChange = onSetLabName,
                singleLine = true,
                label = { Text("Character Name", fontSize = 13.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CandyPalette.TealBright,
                    unfocusedBorderColor = Color(0x40FFFFFF),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = CandyPalette.TealBright,
                    unfocusedLabelColor = CandyPalette.MutedBlue,
                    cursorColor = CandyPalette.TealBright
                ),
                modifier = Modifier.fillMaxWidth().testTag("lab_name_input")
            )

            Text(
                text = "Availability in Game",
                style = MaterialTheme.typography.labelSmall,
                color = CandyPalette.IceBlue
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LabChoiceChip(
                    label = "Play Now",
                    active = uiState.labUnlockType == UnlockRuleType.UNLOCKED,
                    modifier = Modifier.weight(1f).testTag("lab_unlock_now"),
                    onClick = { onSetLabUnlockType(UnlockRuleType.UNLOCKED) }
                )
                LabChoiceChip(
                    label = "Score",
                    active = uiState.labUnlockType == UnlockRuleType.SCORE,
                    modifier = Modifier.weight(1f).testTag("lab_unlock_score"),
                    onClick = { onSetLabUnlockType(UnlockRuleType.SCORE) }
                )
                LabChoiceChip(
                    label = "Gems",
                    active = uiState.labUnlockType == UnlockRuleType.GEMS,
                    modifier = Modifier.weight(1f).testTag("lab_unlock_gems"),
                    onClick = { onSetLabUnlockType(UnlockRuleType.GEMS) }
                )
                LabChoiceChip(
                    label = "Coins",
                    active = uiState.labUnlockType == UnlockRuleType.COINS,
                    modifier = Modifier.weight(1f).testTag("lab_unlock_coins"),
                    onClick = { onSetLabUnlockType(UnlockRuleType.COINS) }
                )
            }

            if (uiState.labUnlockType != UnlockRuleType.UNLOCKED) {
                val options = when (uiState.labUnlockType) {
                    UnlockRuleType.SCORE -> SCORE_TARGETS
                    UnlockRuleType.COINS -> COIN_TARGETS
                    else -> GEM_TARGETS
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    options.forEach { target ->
                        val suffix = when (uiState.labUnlockType) {
                            UnlockRuleType.SCORE -> "pts"
                            UnlockRuleType.COINS -> "👑"
                            else -> "◆"
                        }
                        LabChoiceChip(
                            label = "$target $suffix",
                            active = uiState.labUnlockTarget == target,
                            modifier = Modifier.weight(1f),
                            onClick = { onSetLabUnlockTarget(target) }
                        )
                    }
                }
            }

            // The prize works for every created skin, also for one made from an image.
            LabChoiceChip(
                label = if (uiState.labAsPrize) {
                    "Prize: day 7 + Plinko"
                } else {
                    "Make it the day 7 + Plinko prize"
                },
                active = uiState.labAsPrize,
                modifier = Modifier.fillMaxWidth().testTag("lab_prize_chip"),
                onClick = onToggleLabAsPrize
            )
            if (uiState.labAsPrize) {
                Text(
                    text = "Win it on day 7 of the daily reward, or from the Plinko board.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CandyPalette.IceBlue
                )
            } else if (uiState.labUnlockType == UnlockRuleType.UNLOCKED) {
                Text(
                    text = "Turning this on sets a gem price, so the skin can be won.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CandyPalette.IceBlue
                )
            }
        }

        // Puts the skin made here on the model picked in the viewer, eyes kept.
        val skinTargetId = uiState.labSkinTargetId
        if (skinTargetId != null) {
            val skinTargetName = if (skinTargetId == "puff") {
                "Puff Bro"
            } else {
                uiState.save.customCharacters.find { it.id == skinTargetId }?.name ?: "this model"
            }
            Surface(
                onClick = onApplySkinToTarget,
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp).testTag("lab_put_skin_on_model"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(2.dp, CandyPalette.GoldHighlight),
                color = Color(0x24F59E0B)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Put this skin on $skinTargetName",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 14.sp),
                        color = Color(0xFFFDE68A),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Apply / Add Character & Save PNG
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onApply,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("maker_apply_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(2.dp, Color.White),
                color = Color.Transparent
            ) {
                Box(
                    modifier = Modifier
                        .background(Brush.linearGradient(listOf(CandyPalette.TealBright, CandyPalette.TealDeep)))
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val price = when (uiState.labUnlockType) {
                        UnlockRuleType.UNLOCKED -> ""
                        UnlockRuleType.SCORE -> " (${uiState.labUnlockTarget} pts)"
                        UnlockRuleType.COINS -> " (${uiState.labUnlockTarget} 👑)"
                        UnlockRuleType.GEMS -> " (${uiState.labUnlockTarget} ◆)"
                    }
                    val ctaText = when {
                        uiState.labEditingCharId != null -> "Save Changes"
                        skinTargetId != null -> "Put this skin on ${if (skinTargetId == "puff") "Puff Bro" else uiState.save.customCharacters.find { it.id == skinTargetId }?.name ?: "this model"}"
                        uiState.labAsPrize -> "Add Prize Skin$price"
                        uiState.labUnlockType == UnlockRuleType.UNLOCKED -> "Add & Play Now"
                        else -> "Add Unlockable$price"
                    }
                    Text(
                        text = ctaText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 14.sp),
                        color = CandyPalette.TealText,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Surface(
                onClick = onSavePng,
                modifier = Modifier.weight(0.55f).heightIn(min = 48.dp).testTag("maker_save_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(2.dp, Color(0x38FFFFFF)),
                color = Color(0x1AFFFFFF)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_save_png),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 14.sp),
                        color = Color.White
                    )
                }
            }
        }
    }
}

/** The live 3D preview box. Drag to rotate. The maker renderer holds the model it shows. */
@Composable
fun ViewerGlBox(makerRenderer: MakerPreviewGLRenderer, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewGlView = remember(context) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(3)
            setRenderer(makerRenderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }
    DisposableEffect(lifecycleOwner, previewGlView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> previewGlView.onResume()
                Lifecycle.Event.ON_PAUSE -> previewGlView.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            previewGlView.onPause()
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(142.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(2.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { makerRenderer.setDragging(true) },
                    onDragEnd = { makerRenderer.setDragging(false) },
                    onDragCancel = { makerRenderer.setDragging(false) },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        makerRenderer.onDrag(dragAmount.x, dragAmount.y)
                    }
                )
            }
    ) {
        AndroidView(
            factory = { previewGlView },
            modifier = Modifier.fillMaxSize()
        )
        Text(
            text = "Drag 3D to rotate",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
            color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0x7A000000))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/**
 * The 3D viewer: the live model, the model chips and the skins of the model it shows. The character
 * lab and the shop both use it, so a model card opens the same viewer.
 */
@Composable
fun ModelViewerPanel(
    uiState: CandyUiState,
    makerRenderer: MakerPreviewGLRenderer,
    onSelectModel: (String) -> Unit,
    onCloseViewer: () -> Unit,
    onChooseSkin: (String) -> Unit,
    onChoosePuffSkin: (String) -> Unit,
    onTargetModel: (String?) -> Unit = {},
    onToggleUvMap: () -> Unit = {},
    closeLabel: String = "BACK TO LAB",
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ViewerGlBox(makerRenderer = makerRenderer)
        UvMapPanel(uiState = uiState, onToggleUvMap = onToggleUvMap)
        ModelViewerStrip(
            uiState = uiState,
            onSelectModel = onSelectModel,
            onCloseViewer = onCloseViewer,
            onChooseSkin = onChooseSkin,
            onChoosePuffSkin = onChoosePuffSkin,
            onTargetModel = onTargetModel,
            onToggleUvMap = onToggleUvMap,
            closeLabel = closeLabel
        )
    }
}

/** The whole UV set of the model over its own texture, with a hide chip. */
@Composable
private fun UvMapPanel(uiState: CandyUiState, onToggleUvMap: () -> Unit) {
    val uvMap = uiState.labUvMap
    if (uiState.labUvMapOpen && uvMap != null) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Image(
                bitmap = uvMap.asImageBitmap(),
                contentDescription = "UV map",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1A1426))
                    .border(1.5.dp, CandyPalette.TealBright, RoundedCornerShape(10.dp))
                    .testTag("lab_uv_map_image")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "UV map of ${uiState.labUvMapLabel ?: "this model"} - every skin keeps it",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = CandyPalette.MutedBlue,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "HIDE",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = CandyPalette.GoldHighlight,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleUvMap)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .testTag("lab_uv_map_hide")
                )
            }
        }
    }
}

/**
 * The 3D viewer row. One chip for the Puff Bro model and one for each model the player has, so
 * every model can be seen and compared in the same viewer. The model it shows also gets its own
 * skin row, so a skin goes on the model right here, not only in the shop.
 */
@Composable
private fun ModelViewerStrip(
    uiState: CandyUiState,
    onSelectModel: (String) -> Unit,
    onCloseViewer: () -> Unit,
    onChooseSkin: (String) -> Unit,
    onChoosePuffSkin: (String) -> Unit,
    onTargetModel: (String?) -> Unit = {},
    onToggleUvMap: () -> Unit = {},
    autoTarget: Boolean = false,
    closeLabel: String = "BACK TO LAB"
) {
    val viewerId = uiState.viewerCharId
    val models = uiState.save.customCharacters
    val viewerChar = models.find { it.id == viewerId }
    // In the Lab, also light the model that is open for editing.
    val activeModelId = viewerId ?: uiState.labEditingCharId
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "3D VIEWER",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = CandyPalette.MutedBlue
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (activeModelId != null && activeModelId != "puff") {
                    // Shows the whole UV set of the model over its own texture.
                    Text(
                        text = "UV MAP",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = if (uiState.labUvMapOpen) CandyPalette.MintText else CandyPalette.IceBlue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (uiState.labUvMapOpen) Color(0x332FE0D2) else Color(0x1AFFFFFF))
                            .clickable(onClick = onToggleUvMap)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("viewer_uv_map")
                    )
                }
                if (viewerId != null && !autoTarget) {
                    // Puts the Lab skin tools on the model in the viewer, so any model takes a skin.
                    val skinning = uiState.labSkinTargetId == viewerId
                    Text(
                        text = if (skinning) "SKINNING THIS" else "SKIN THIS MODEL",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = if (skinning) CandyPalette.MintText else CandyPalette.GoldHighlight,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (skinning) Color(0x332FE0D2) else Color(0x1AFFFFFF))
                            .clickable { onTargetModel(if (skinning) null else viewerId) }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("viewer_skin_this")
                    )
                }
                if (viewerId != null) {
                    Text(
                        text = closeLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = CandyPalette.GoldHighlight,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onCloseViewer)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("viewer_close")
                    )
                }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item(key = "viewer:puff") {
                LabChoiceChip(
                    label = "Puff Bro",
                    active = activeModelId == "puff",
                    modifier = Modifier.testTag("viewer_model_puff"),
                    onClick = { onSelectModel("puff") }
                )
            }
            items(models, key = { "viewer:${it.id}" }) { ch ->
                LabChoiceChip(
                    label = ch.name,
                    active = activeModelId == ch.id,
                    modifier = Modifier.widthIn(max = 130.dp).testTag("viewer_model_${ch.id}"),
                    onClick = { onSelectModel(ch.id) }
                )
            }
            if (models.isEmpty()) {
                item(key = "viewer:none") {
                    Text(
                        text = "Make a model, then it shows here.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
        if (viewerId == "puff") {
            // The Puff Bro skins are here too, so every model takes its skins in the viewer.
            val worn = uiState.viewerPuffSkin ?: uiState.save.skin
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(GameCatalog.allSkins(uiState.save.hasCustomSkin), key = { "viewer:p:${it.id}" }) { skin ->
                    val owned = skin.id in uiState.save.skins
                    val thumb = if (skin.isCustom) uiState.makerThumbs["custom"] else uiState.skinThumbs[skin.id]
                    ViewerSkinChip(
                        name = skin.name,
                        colorRgb = skin.color,
                        active = worn == skin.id,
                        thumb = thumb,
                        price = if (owned || skin.price == 0) null else skin.price,
                        tag = "viewer_puff_skin_${skin.id}",
                        onClick = { onChoosePuffSkin(skin.id) }
                    )
                }
            }
        }
        if (viewerChar != null) {
            // Every skin of this model, so a skin goes on it inside the viewer.
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item(key = "viewer:original") {
                    ViewerSkinChip(
                        name = "Original",
                        colorRgb = viewerChar.accentColor,
                        active = viewerChar.skin.isEmpty(),
                        thumb = uiState.customCharThumbs[viewerChar.id],
                        price = null,
                        tag = "viewer_skin_original",
                        onClick = { onChooseSkin("") }
                    )
                }
                items(GameCatalog.skinsForModel(uiState.save.hasCustomSkin), key = { "viewer:s:${it.id}" }) { skin ->
                    val owned = GameCatalog.characterSkinKey(viewerChar.id, skin.id) in uiState.save.skins
                    ViewerSkinChip(
                        name = skin.name,
                        colorRgb = skin.color,
                        active = viewerChar.skin == skin.id,
                        thumb = uiState.viewerSkinThumbs[skin.id],
                        price = if (owned) null else skin.price,
                        tag = "viewer_skin_${skin.id}",
                        onClick = { onChooseSkin(skin.id) }
                    )
                }
            }
        }
    }
}

/** One skin of the model in the viewer: its picture, its name and its price. */
@Composable
private fun ViewerSkinChip(
    name: String,
    colorRgb: Int,
    active: Boolean,
    thumb: Bitmap?,
    price: Int?,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(66.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(
                1.5.dp,
                if (active) CandyPalette.GoldHighlight else Color(0x2EFFFFFF),
                RoundedCornerShape(10.dp)
            )
            .background(if (active) Color(0x29FDE047) else Color(0x10FFFFFF))
            .clickable(onClick = onClick)
            .padding(4.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(0xFF000000L or (colorRgb.toLong() and 0xFFFFFFL))),
            contentAlignment = Alignment.Center
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (price != null) {
            Text(
                text = "$price \u25C6",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = CandyPalette.GoldHighlight,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LabSourceChip(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 40.dp),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(2.dp, if (active) CandyPalette.TealBright else Color(0x38FFFFFF)),
        color = if (active) Color(0x332FE0D2) else Color(0x12FFFFFF)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.5.sp),
                color = if (active) CandyPalette.MintText else Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SwatchRow(label: String, selected: Int, onPick: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x12FFFFFF))
            .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = CandyPalette.IceBlue
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(FUR_COLOR_SWATCHES) { hex ->
                val on = selected == hex
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (on) 2.5.dp else 1.dp,
                            color = if (on) CandyPalette.GoldHighlight else Color.White.copy(alpha = 0.6f),
                            shape = CircleShape
                        )
                        .clickable { onPick(hex) }
                )
            }
        }
    }
}

@Composable
private fun LabChoiceChip(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 40.dp),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.5.dp, if (active) CandyPalette.GoldHighlight else Color(0x2EFFFFFF)),
        color = if (active) Color(0x29FDE047) else Color(0x10FFFFFF)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.5.sp),
                color = if (active) CandyPalette.GoldHighlight else Color.White.copy(alpha = 0.92f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MakerUploadButton(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x12FFFFFF))
            .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp),
            color = CandyPalette.IceBlue,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
            color = Color(0xFF2FB2E0),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
