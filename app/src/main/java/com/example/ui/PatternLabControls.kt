package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameCatalog
import com.example.ui.theme.CandyPalette

@Composable
fun PatternLabSection(
    uiState: CandyUiState,
    onSelectPattern: (String) -> Unit,
    onSetCategory: (String) -> Unit,
    onCycleTile: () -> Unit,
    onToggleBump: () -> Unit,
    onToggleSpin: () -> Unit,
    onToggleKeepEyes: () -> Unit,
    onSaveBumpPng: () -> Unit,
    onSaveAll32Sheet: () -> Unit
) {
    val activePattern = remember(uiState.patternId) {
        GameCatalog.LAB_PATTERNS.find { it.id == uiState.patternId } ?: GameCatalog.LAB_PATTERNS.first()
    }
    val visiblePatterns = remember(uiState.patternCategory) {
        if (uiState.patternCategory == "All") {
            GameCatalog.LAB_PATTERNS
        } else {
            GameCatalog.LAB_PATTERNS.filter { it.category == uiState.patternCategory }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Active pattern title + description readout
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x1AFFFFFF))
                .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = activePattern.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                    color = CandyPalette.GoldHighlight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = activePattern.category.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = CandyPalette.TealBright
                )
            }
            Text(
                text = activePattern.desc,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = Color(0xFFD6C9FF),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Interactive Spin / Bump / Tile / Eyes controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PatternTogglePill(
                label = "Spin: ${if (uiState.patternSpinEnabled) "ON" else "OFF"}",
                active = uiState.patternSpinEnabled,
                modifier = Modifier.weight(1f).testTag("pattern_spin_btn"),
                onClick = onToggleSpin
            )
            PatternTogglePill(
                label = "Bump: ${if (uiState.patternBumpEnabled) "ON" else "OFF"}",
                active = uiState.patternBumpEnabled,
                modifier = Modifier.weight(1f).testTag("pattern_bump_btn"),
                onClick = onToggleBump
            )
            PatternTogglePill(
                label = "Tile: ${uiState.patternTileRepeat}x",
                active = uiState.patternTileRepeat > 1,
                modifier = Modifier.weight(1f).testTag("pattern_tile_btn"),
                onClick = onCycleTile
            )
            PatternTogglePill(
                label = if (uiState.patternKeepEyes) "Eyes: Keep" else "Full UV",
                active = uiState.patternKeepEyes,
                modifier = Modifier.weight(1f).testTag("pattern_eyes_btn"),
                onClick = onToggleKeepEyes
            )
        }

        // Category Filter Pills
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(GameCatalog.LAB_PATTERN_CATEGORIES) { cat ->
                val selected = uiState.patternCategory == cat
                val count = if (cat == "All") {
                    GameCatalog.LAB_PATTERNS.size
                } else {
                    GameCatalog.LAB_PATTERNS.count { it.category == cat }
                }
                Surface(
                    onClick = { onSetCategory(cat) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("pattern_cat_$cat"),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.5.dp, if (selected) CandyPalette.TealBright else Color(0x33FFFFFF)),
                    color = if (selected) Color(0x332FE0D2) else Color(0x14FFFFFF)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$cat ($count)",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp),
                            color = if (selected) CandyPalette.MintText else Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Pattern Cards Gallery Carousel
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(visiblePatterns, key = { it.id }) { pat ->
                val active = uiState.patternId == pat.id
                val thumb = uiState.patternThumbs[pat.id]
                Column(
                    modifier = Modifier
                        .width(96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) Color(0x29FDE047) else Color(0x12FFFFFF))
                        .border(
                            width = 2.dp,
                            color = if (active) CandyPalette.GoldHighlight else Color(0x29FFFFFF),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectPattern(pat.id) }
                        .padding(6.dp)
                        .testTag("pattern_card_${pat.id}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1A1033))
                    ) {
                        if (thumb != null) {
                            Image(
                                bitmap = thumb.asImageBitmap(),
                                contentDescription = pat.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Text(
                        text = pat.category,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = CandyPalette.TealBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pat.name,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.5.sp),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Export Bump & All 32 Sheet PNG row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onSaveBumpPng,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pattern_save_bump_btn"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, Color(0xFF34D399)),
                color = Color(0x2410B981)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Save Bump PNG",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp),
                        color = Color(0xFFA7F3D0),
                        textAlign = TextAlign.Center
                    )
                }
            }
            Surface(
                onClick = onSaveAll32Sheet,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pattern_save_atlas_btn"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, Color(0xFFFBBF24)),
                color = Color(0x29F59E0B)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "All 32 Sheet PNG",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp),
                        color = Color(0xFFFDE68A),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun PatternTogglePill(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.5.dp, if (active) CandyPalette.GoldHighlight else Color(0x2EFFFFFF)),
        color = if (active) Color(0x29FDE047) else Color(0x14FFFFFF)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = if (active) CandyPalette.GoldHighlight else Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
