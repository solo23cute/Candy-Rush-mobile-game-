package com.example.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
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
 * with a hard pixel drop shadow. Each line takes its own candy gradient and
 * bobs up and down, staggered so the lines ripple rather than move in unison.
 */
@Composable
fun PixelCandyTitle(
    lines: List<String>,
    lineFills: List<List<Color>>,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 58.sp
) {
    val transition = rememberInfiniteTransition(label = "pixelTitle")
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        lines.forEachIndexed { idx, line ->
            val bob by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(idx * 220)
                ),
                label = "titleBob$idx"
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.graphicsLayer {
                    translationY = -6.dp.toPx() * bob
                    val s = 1f + 0.025f * bob
                    scaleX = s
                    scaleY = s
                }
            ) {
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
 * It breathes gently and a bright band sweeps across it every couple of seconds.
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
    val transition = rememberInfiniteTransition(label = "pixelButton")
    val breathe by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "buttonBreathe"
    )
    // 0 → 1 across each sweep cycle, then a pause so the shine reads as a flash
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "buttonSweep"
    )
    val pulse = if (enabled) breathe else 0f

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .semantics { contentDescription = text }
            .heightIn(min = 48.dp)
            .graphicsLayer {
                val s = 1f + 0.02f * pulse
                scaleX = s
                scaleY = s
            },
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
        border = BorderStroke(3.dp, PixelPalette.Gold)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.verticalGradient(fill))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            // Shine band: sweeps left to right, then rests while the cycle finishes
            if (enabled) {
                val shineX = if (sweep < 0.75f) sweep / 0.75f else 1f
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset {
                            IntOffset(
                                (-80.dp.toPx() + 400.dp.toPx() * shineX).toInt(),
                                0
                            )
                        }
                        .width(40.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color(0x55FFFFFF), Color.Transparent)
                            )
                        )
                )
            }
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

/** Dark navy info panel with a gold pixel frame whose glow gently pulses. */
@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "pixelPanel")
    val glow by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "panelGlow"
    )
    val frame = Color(
        red = PixelPalette.Gold.red,
        green = PixelPalette.Gold.green,
        blue = PixelPalette.Gold.blue,
        alpha = 0.6f + 0.4f * glow
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(PixelPalette.Panel)
            .border(3.dp, frame, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
