package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.TitanOneFontFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * Big, bouncy HUD lettering. Every letter hops on its own beat, tilts with the wave,
 * and pulses in size, so the text reads as clearly animated while staying chunky and legible.
 * Set [rainbow] to true to run a rainbow colour sweep through the letters.
 */
@Composable
fun CandyBouncingText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 28.sp,
    fontFamily: FontFamily = TitanOneFontFamily,
    fillColors: List<Color> = listOf(Color.White, Color(0xFFFFF3B0)),
    outlineColor: Color = Color(0xFF3A1450),
    bounceDp: Float = 4f,
    tiltDeg: Float = 8f,
    rainbow: Boolean = false,
    strokeWidthDp: Dp = 3.5.dp,
    periodMs: Int = 1000
) {
    val inf = rememberInfiniteTransition(label = "bouncingText")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = periodMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bouncePhase"
    )
    val hueShift by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bounceHue"
    )

    val chars = remember(text) { text.toList() }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        chars.forEachIndexed { idx, ch ->
            val theta = phase - idx * 0.52f
            val wave = sin(theta)
            val hop = abs(wave)                 // 0..1, always bouncing upward
            val lift = -hop * bounceDp
            val tilt = wave * tiltDeg
            val pulse = 1f + hop * 0.06f

            val fill = if (rainbow) {
                val c = candyHueColor(hueShift + idx * 0.08f)
                listOf(lerpCandy(c, Color.White, 0.35f), c)
            } else {
                listOf(fillColors.first(), fillColors.last())
            }

            CandyOutlinedText(
                text = ch.toString(),
                fontSize = fontSize,
                fontFamily = fontFamily,
                fillColors = fill,
                outlineColor = outlineColor,
                strokeWidthDp = strokeWidthDp,
                letterSpacing = 0.6.sp,
                modifier = Modifier
                    .offset(y = lift.dp)
                    .graphicsLayer {
                        rotationZ = tilt
                        scaleX = pulse
                        scaleY = pulse
                    }
            )
        }
    }
}

/** Full-saturation candy rainbow colour for a hue in [0, 1), wrapping around. */
fun candyHueColor(hue: Float): Color {
    val h = (hue - floor(hue)) * 6f
    val i = h.toInt()
    val f = h - i
    val q = 1f - f
    val c = when (i % 6) {
        0 -> Color(1f, f, 0f)
        1 -> Color(q, 1f, 0f)
        2 -> Color(0f, 1f, f)
        3 -> Color(0f, q, 1f)
        4 -> Color(f, 0f, 1f)
        else -> Color(1f, 0f, q)
    }
    return lerpCandy(c, Color.White, 0.18f)
}

private fun lerpCandy(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = a.alpha + (b.alpha - a.alpha) * f
    )
}
