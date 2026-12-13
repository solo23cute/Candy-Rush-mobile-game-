package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.TitanOneFontFamily

/** Pixel-game palette shared by the title, buttons and panels. */
object PixelPalette {
    val Outline = Color(0xFF3A0B45)
    val Gold = Color(0xFFFFD23F)
    val GoldDeep = Color(0xFFD9860B)
    val Panel = Color(0xE6261046)
}

/**
 * Blocky candy title in the style of the start screen: chunky outlined letters
 * with a hard pixel drop shadow. Each line takes its own candy gradient.
 */
@Composable
fun PixelCandyTitle(
    lines: List<String>,
    lineFills: List<List<Color>>,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 58.sp
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        lines.forEachIndexed { idx, line ->
            Box(contentAlignment = Alignment.Center) {
                // Hard pixel shadow, offset down and right
                CandyOutlinedText(
                    text = line,
                    fontSize = fontSize,
                    fontFamily = TitanOneFontFamily,
                    fillColors = listOf(PixelPalette.Outline, PixelPalette.Outline),
                    outlineColor = PixelPalette.Outline,
                    strokeWidthDp = 10.dp,
                    letterSpacing = 2.sp,
                    modifier = Modifier.offset(x = 4.dp, y = 5.dp)
                )
                CandyOutlinedText(
                    text = line,
                    fontSize = fontSize,
                    fontFamily = TitanOneFontFamily,
                    fillColors = lineFills.getOrElse(idx) { lineFills.last() },
                    outlineColor = Color(0xFF2A0F4A),
                    strokeWidthDp = 8.dp,
                    letterSpacing = 2.sp
                )
            }
        }
    }
}

/**
 * Chunky pixel button: gradient body, gold frame, dark bottom bevel and outlined text.
 */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: List<Color> = listOf(Color(0xFFFF5C9A), Color(0xFFC91E5E)),
    textFill: List<Color> = listOf(Color(0xFFFFF7B0), Color(0xFFFFC53D)),
    textOutline: Color = Color(0xFF5A0A2A),
    fontSize: TextUnit = 18.sp,
    enabled: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
        border = BorderStroke(3.dp, PixelPalette.Gold)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(fill))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            // Dark bevel strip along the bottom edge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color(0x66000000))
            )
            CandyOutlinedText(
                text = text,
                fontSize = fontSize,
                fontFamily = TitanOneFontFamily,
                fillColors = textFill,
                outlineColor = textOutline,
                strokeWidthDp = 2.5.dp,
                letterSpacing = 1.sp
            )
        }
    }
}

/** Dark navy info panel with a gold pixel frame. */
@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(PixelPalette.Panel)
            .border(3.dp, PixelPalette.Gold, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
