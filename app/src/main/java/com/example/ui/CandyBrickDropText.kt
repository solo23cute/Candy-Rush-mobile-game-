package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.TitanOneFontFamily
import kotlin.math.abs
import kotlin.math.sin

/**
 * Retro arcade "brick drop" title lettering, like the falling bricks in old
 * brick-break / puzzle games: every letter sits on its own chunky brick tile,
 * drops in from above one after another with gravity, squashes flat when it
 * lands, gives one little bounce, then holds still so the title stays easy to
 * read. After a hold the bricks clear downward and the drop plays again.
 *
 * The timing lives in [BrickDropMath] as pure functions so it can be unit
 * tested without a phone.
 */
object BrickDropMath {
    /** One full drop -> hold -> clear cycle. */
    const val CYCLE_MS = 5600f

    /** Delay between neighbouring letters starting their fall. */
    const val STAGGER_MS = 150f

    /** How long a single brick takes to fall. */
    const val FALL_MS = 640f

    /** Squash-and-bounce settle right after landing. */
    const val SETTLE_MS = 420f

    /** When bricks start clearing downward before the next drop. */
    const val CLEAR_START_MS = 4700f

    /** How long one brick takes to clear downward. */
    const val CLEAR_MS = 420f

    /** Fall distance in dp, above the resting spot. */
    const val DROP_DP = 150f

    data class Pose(
        val offsetYDp: Float,
        val scaleX: Float,
        val scaleY: Float,
        val rotationDeg: Float,
        val alpha: Float
    )

    /**
     * Pose of letter [index] at [timeMs] inside the cycle. [startDelayMs]
     * shifts a whole word (so RUSH can drop in after CANDY).
     */
    fun pose(index: Int, timeMs: Float, startDelayMs: Float = 0f): Pose {
        val t = ((timeMs - startDelayMs) % CYCLE_MS + CYCLE_MS) % CYCLE_MS
        val start = index * STAGGER_MS
        val tilt = if (index % 2 == 0) -5f else 5f

        // Clearing: bricks fall away downward, last letter first.
        val clearStart = CLEAR_START_MS - index * 60f
        if (t >= clearStart) {
            val p = ((t - clearStart) / CLEAR_MS).coerceIn(0f, 1f)
            val eased = p * p // gravity again
            return Pose(
                offsetYDp = eased * DROP_DP,
                scaleX = 1f,
                scaleY = 1f,
                rotationDeg = tilt * eased,
                alpha = 1f - p
            )
        }

        // Waiting for its turn: parked above, invisible.
        if (t < start) {
            return Pose(-DROP_DP, 1f, 1f, tilt, 0f)
        }

        val local = t - start

        // Falling: gravity easing, speeding up as it drops.
        if (local < FALL_MS) {
            val p = local / FALL_MS
            val eased = p * p
            return Pose(
                offsetYDp = -DROP_DP * (1f - eased),
                // Stretch a touch while falling fast, like a dropped brick.
                scaleX = 1f - 0.06f * p,
                scaleY = 1f + 0.08f * p,
                rotationDeg = tilt * (1f - p),
                alpha = (p * 4f).coerceIn(0f, 1f)
            )
        }

        // Landed: squash flat, then one small bounce back to shape.
        val settle = local - FALL_MS
        if (settle < SETTLE_MS) {
            val p = settle / SETTLE_MS
            // Damped wobble: strong squash at impact, shrinking bounce after.
            val wobble = sin(p * Math.PI.toFloat() * 2.2f) * (1f - p)
            val bounceUp = -abs(sin(p * Math.PI.toFloat())) * 5f * (1f - p)
            return Pose(
                offsetYDp = bounceUp,
                scaleX = 1f + 0.16f * wobble,
                scaleY = 1f - 0.20f * wobble,
                rotationDeg = 0f,
                alpha = 1f
            )
        }

        // Resting: perfectly still so the title is easy to read.
        return Pose(0f, 1f, 1f, 0f, 1f)
    }
}

@Composable
fun CandyBrickDropText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 42.sp,
    fontFamily: FontFamily = TitanOneFontFamily,
    fillColors: List<Color> = listOf(Color.White, Color(0xFFFFF3B0)),
    outlineColor: Color = Color(0xFF3A1450),
    startDelayMs: Float = 0f
) {
    val inf = rememberInfiniteTransition(label = "brickDrop")
    val timeMs by inf.animateFloat(
        initialValue = 0f,
        targetValue = BrickDropMath.CYCLE_MS,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = BrickDropMath.CYCLE_MS.toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "brickDropTime"
    )

    val chars = remember(text) { text.toList() }
    val tileWidth = (fontSize.value * 0.94f).dp
    val tileHeight = (fontSize.value * 1.22f).dp

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
    ) {
        chars.forEachIndexed { idx, ch ->
            if (ch == ' ') {
                Box(modifier = Modifier.size(width = tileWidth * 0.6f, height = tileHeight))
                return@forEachIndexed
            }
            val pose = BrickDropMath.pose(idx, timeMs, startDelayMs)
            // Retro brick colours cycle through the word; the letter itself
            // keeps the caller's gradient so CANDY and RUSH stay distinct.
            val brick = brickColor(idx, fillColors)
            Box(
                modifier = Modifier
                    .offset(y = pose.offsetYDp.dp)
                    .graphicsLayer {
                        scaleX = pose.scaleX
                        scaleY = pose.scaleY
                        rotationZ = pose.rotationDeg
                        alpha = pose.alpha
                        // Squash from the bottom edge, like hitting the floor.
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    }
                    .size(width = tileWidth, height = tileHeight)
                    .clip(RoundedCornerShape(7.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                lerpBrick(brick, Color.White, 0.30f),
                                lerpBrick(brick, Color.Black, 0.14f),
                                lerpBrick(brick, Color.Black, 0.40f)
                            )
                        )
                    )
                    .border(2.5.dp, outlineColor, RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center
            ) {
                // Hard retro top highlight, like a bevelled arcade brick.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(width = tileWidth * 0.82f, height = 4.dp)
                        .offset(y = 3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.55f))
                )
                CandyOutlinedText(
                    text = ch.toString(),
                    fontSize = fontSize,
                    fontFamily = fontFamily,
                    fillColors = listOf(Color.White, Color(0xFFFFF6D8)),
                    outlineColor = outlineColor,
                    strokeWidthDp = 3.5.dp,
                    letterSpacing = 0.sp
                )
            }
        }
    }
}

private fun brickColor(index: Int, fillColors: List<Color>): Color {
    if (fillColors.isEmpty()) return Color(0xFFFF5DA2)
    // Walk the word's own colours so the bricks match the title gradient.
    return fillColors[index % fillColors.size]
}

private fun lerpBrick(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = a.alpha + (b.alpha - a.alpha) * f
    )
}
