package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.ColumnScope
import com.example.ui.theme.CandyPalette
import com.example.ui.theme.TitanOneFontFamily

/** Colours for the candy-cane modal frame and its ribbon headers. */
object CandyFrame {
    val Cream = Color(0xFFFFF3DC)
    val CaneRed = Color(0xFFE8365D)
    val Gold = Color(0xFFFFD23F)
    val PinkRibbon = listOf(Color(0xFFFF8BB8), Color(0xFFD62C74))
    val BlueRibbon = listOf(Color(0xFF7FE0FF), Color(0xFF2A8FE0))
    val GoldRibbon = listOf(Color(0xFFFFF0A0), Color(0xFFE8A417))
}

/**
 * Game modal in the mockup style: a candy-cane ring with a gold trim around the
 * dark panel, plus an optional ribbon banner that hangs over the top edge.
 * The inside keeps the game's light-on-dark text so every screen stays readable.
 */
@Composable
fun CandyModalFrame(
    modifier: Modifier = Modifier,
    title: String? = null,
    ribbon: List<Color> = CandyFrame.PinkRibbon,
    innerPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val ringDp = 14.dp
    val hangDp = if (title != null) 20.dp else 0.dp

    Box(modifier = modifier.fillMaxWidth()) {
        // Candy-cane ring: cream base, red dashed stripes, gold outer trim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = hangDp)
                .drawBehind {
                    val ring = ringDp.toPx()
                    val half = ring / 2f
                    val radius = CornerRadius(24.dp.toPx())
                    drawRoundRect(color = CandyFrame.Cream, cornerRadius = radius)
                    drawRoundRect(
                        color = CandyFrame.CaneRed,
                        topLeft = Offset(half, half),
                        size = Size(size.width - ring, size.height - ring),
                        cornerRadius = radius,
                        style = Stroke(
                            width = ring,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(14.dp.toPx(), 14.dp.toPx())
                            )
                        )
                    )
                    val trim = 3.dp.toPx()
                    drawRoundRect(
                        color = CandyFrame.Gold,
                        topLeft = Offset(trim / 2f, trim / 2f),
                        size = Size(size.width - trim, size.height - trim),
                        cornerRadius = radius,
                        style = Stroke(width = trim)
                    )
                }
                .padding(ringDp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CandyPalette.NavyCard)
                    .padding(
                        start = innerPadding,
                        end = innerPadding,
                        top = if (title != null) 24.dp else 18.dp,
                        bottom = 18.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content
            )
        }

        // Ribbon banner overlapping the top edge
        if (title != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(min = 200.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.verticalGradient(ribbon))
                    .border(3.dp, CandyFrame.Gold, RoundedCornerShape(10.dp))
                    .padding(horizontal = 26.dp),
                contentAlignment = Alignment.Center
            ) {
                CandyOutlinedText(
                    text = title,
                    fontSize = 20.sp,
                    fontFamily = TitanOneFontFamily,
                    fillColors = listOf(Color(0xFFFFFBE0), Color(0xFFFFE27A)),
                    outlineColor = Color(0xFF5A0A2A),
                    strokeWidthDp = 2.5.dp,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}
