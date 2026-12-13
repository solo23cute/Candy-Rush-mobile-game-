package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CandyPalette
import com.example.ui.theme.FredokaFontFamily
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Glossy outlined candy lettering with a crisp outer stroke + soft drop shadow,
 * supporting either solid color or vertical/shimmering candy brush fill.
 */
@Composable
fun CandyOutlinedText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 24.sp,
    fontFamily: FontFamily = FredokaFontFamily,
    fontWeight: FontWeight = FontWeight.Bold,
    fillColors: List<Color> = listOf(Color.White, Color(0xFFFFD8EE)),
    outlineColor: Color = Color(0xFF4D1142),
    shadowColor: Color = Color(0x99260426),
    strokeWidthDp: Dp = 3.dp,
    letterSpacing: TextUnit = 0.4.sp,
    textAlign: TextAlign = TextAlign.Center,
    lineHeight: TextUnit = TextUnit.Unspecified
) {
    val strokePx = with(LocalDensity.current) { strokeWidthDp.toPx() }
    val baseStyle = TextStyle(
        fontFamily = fontFamily,
        fontWeight = fontWeight,
        fontSize = fontSize,
        letterSpacing = letterSpacing,
        textAlign = textAlign,
        lineHeight = lineHeight
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = baseStyle.copy(
                color = outlineColor,
                drawStyle = Stroke(
                    width = strokePx,
                    miter = 8f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                ),
                shadow = Shadow(
                    color = shadowColor,
                    offset = Offset(0f, strokePx * 0.58f),
                    blurRadius = strokePx * 0.4f
                )
            )
        )
        Text(
            text = text,
            style = baseStyle.copy(
                brush = Brush.verticalGradient(fillColors)
            )
        )
    }
}

/**
 * Subtle "animated yet steady" candy display lettering:
 * keeps baselines straight and highly legible while sweeping a gentle sugar-glaze shimmer
 * and an almost imperceptible micro-float across characters.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CandyArcadeWaveText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 34.sp,
    fontFamily: FontFamily = FredokaFontFamily,
    primaryColors: List<Color> = listOf(Color(0xFFFFFFFF), Color(0xFFFFCBE8)),
    accentColors: List<Color> = listOf(Color(0xFFFFF7B2), Color(0xFFFFBA3B)),
    outlineColor: Color = Color(0xFF4A1240),
    waveAmplitudeDp: Float = 1.2f,
    tiltAmplitudeDeg: Float = 0f,
    squashStrength: Float = 0f,
    strokeWidthDp: Dp = 3.5.dp,
    alternateOnSecondWord: Boolean = true,
    rainbowCycle: Boolean = false
) {
    val inf = rememberInfiniteTransition(label = "candySubtleShimmer")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gentleFloatPhase"
    )
    val shimmerSweep by inf.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerSweep"
    )

    val rainbowStops = remember {
        listOf(
            listOf(Color(0xFFFFFFFF), Color(0xFFFFA6D6)),
            listOf(Color(0xFFFFF8B0), Color(0xFFFFC54D)),
            listOf(Color(0xFFC2FFF3), Color(0xFF4BE8DA)),
            listOf(Color(0xFFECD6FF), Color(0xFFC58BFF))
        )
    }

    // Clamp motion so characters never jitter or distort legibility
    val calmWave = (waveAmplitudeDp * 0.24f).coerceIn(0f, 1.4f)
    val calmTilt = (tiltAmplitudeDeg * 0.14f).coerceIn(0f, 1.0f)
    val calmSquash = (squashStrength * 0.15f).coerceIn(0f, 0.02f)

    val words = remember(text) { text.split(' ') }
    var globalCharIndex = 0

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalArrangement = Arrangement.Center
    ) {
        words.forEachIndexed { wordIdx, word ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                word.forEach { ch ->
                    val idx = globalCharIndex++
                    val theta = phase - idx * 0.38f
                    val wave = sin(theta)
                    val bounceY = -wave * calmWave
                    val tilt = wave * calmTilt
                    val scale = 1f + wave * calmSquash

                    val charPos = idx.toFloat() / (text.length.coerceAtLeast(1)).toFloat()
                    val glint = (1f - (abs(charPos - shimmerSweep) * 3.8f)).coerceIn(0f, 1f)

                    val baseFill = when {
                        rainbowCycle -> rainbowStops[idx % rainbowStops.size]
                        alternateOnSecondWord && wordIdx % 2 == 1 -> accentColors
                        else -> primaryColors
                    }
                    val litFill = if (glint > 0.04f) {
                        listOf(
                            lerpColor(baseFill.first(), Color.White, glint * 0.65f),
                            lerpColor(baseFill.last(), Color(0xFFFFF8D6), glint * 0.45f)
                        )
                    } else {
                        baseFill
                    }

                    CandyOutlinedText(
                        text = ch.toString(),
                        fontSize = fontSize,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fillColors = litFill,
                        outlineColor = outlineColor,
                        strokeWidthDp = strokeWidthDp,
                        letterSpacing = 0.2.sp,
                        modifier = Modifier
                            .offset(y = bounceY.dp)
                            .graphicsLayer {
                                if (calmTilt > 0.01f) rotationZ = tilt
                                if (calmSquash > 0.001f) {
                                    scaleX = scale
                                    scaleY = scale
                                }
                            }
                    )
                }
            }
            if (wordIdx < words.lastIndex) {
                Spacer(modifier = Modifier.width((fontSize.value * 0.30f).dp))
            }
        }
    }
}

/**
 * Clean rolling score readout with subtle pop on score increases.
 */
@Composable
fun CandyPopScoreText(
    score: Int,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 22.sp
) {
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val animatedScore by animateIntAsState(
        targetValue = score,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "rollingScore"
    )
    var lastScore by remember { mutableIntStateOf(score) }
    val popScale = remember { Animatable(1f) }

    LaunchedEffect(score) {
        if (score > lastScore) {
            popScale.snapTo(1.09f)
            popScale.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        lastScore = score
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        CandyOutlinedText(
            text = "SCORE",
            fontSize = (fontSize.value * 0.80f).sp,
            fontFamily = FredokaFontFamily,
            fillColors = listOf(Color.White, Color(0xFFD8F0FF)),
            outlineColor = Color(0xFF1A2952),
            strokeWidthDp = 2.6.dp
        )
        CandyOutlinedText(
            text = nf.format(animatedScore),
            fontSize = fontSize,
            fontFamily = FredokaFontFamily,
            fillColors = if (popScale.value > 1.03f) {
                listOf(Color.White, Color(0xFFFFF499))
            } else {
                listOf(Color(0xFFFFF5A8), Color(0xFFFFBD33))
            },
            outlineColor = Color(0xFF4D2000),
            strokeWidthDp = 3.dp,
            modifier = Modifier.graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
            }
        )
    }
}

/**
 * Crisp multiplier badge ("x1".."x6") with gentle sheen and soft pop on tier-up.
 */
@Composable
fun CandyMultiplierPopText(
    multiplier: Int,
    candyCrushActive: Boolean,
    modifier: Modifier = Modifier
) {
    val pop = remember { Animatable(1f) }
    LaunchedEffect(multiplier) {
        if (multiplier > 1) {
            pop.snapTo(1.16f)
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }

    val inf = rememberInfiniteTransition(label = "multPulse")
    val shimmer by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "multShimmer"
    )

    val fill = when {
        candyCrushActive -> listOf(
            lerpColor(Color(0xFFFF9EEB), Color.White, shimmer * 0.4f),
            lerpColor(Color(0xFF7AF2FF), CandyPalette.GoldBottom, shimmer)
        )
        multiplier >= 4 -> listOf(Color(0xFFFFB2F2), Color(0xFFFF59AD))
        multiplier >= 2 -> listOf(Color(0xFFFFF9AD), Color(0xFFFFC138))
        else -> listOf(Color(0xFFFFEE9E), Color(0xFFFFC83E))
    }

    CandyOutlinedText(
        text = "x$multiplier",
        fontSize = 23.sp,
        fontFamily = FredokaFontFamily,
        fillColors = fill,
        outlineColor = Color(0xFF4A1242),
        strokeWidthDp = 3.dp,
        modifier = modifier.graphicsLayer {
            scaleX = pop.value
            scaleY = pop.value
        }
    )
}

/**
 * Readable combo callout ("JUMP CLEAR!", "CRUSHED!", "x5 SUGAR RUSH!")
 * with a clean entrance pop and subtle shimmer.
 */
@Composable
fun CandyBrickBreakCallout(
    text: String,
    calloutId: Long,
    candyCrushActive: Boolean,
    modifier: Modifier = Modifier
) {
    key(calloutId) {
        val scale = remember { Animatable(0.86f) }
        LaunchedEffect(calloutId) {
            scale.animateTo(
                targetValue = 1.06f,
                animationSpec = tween(120, easing = FastOutSlowInEasing)
            )
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }

        CandyArcadeWaveText(
            text = text,
            fontSize = 20.sp,
            fontFamily = FredokaFontFamily,
            primaryColors = if (candyCrushActive) {
                listOf(Color(0xFFFFF8B0), Color(0xFFFF75CA))
            } else {
                listOf(Color(0xFFFFFFFF), Color(0xFFFFD86E))
            },
            accentColors = listOf(Color(0xFFB3FCFF), Color(0xFFFF92DC)),
            outlineColor = Color(0xFF450A3A),
            waveAmplitudeDp = 1.0f,
            tiltAmplitudeDeg = 0f,
            squashStrength = 0f,
            strokeWidthDp = 3.dp,
            alternateOnSecondWord = true,
            rainbowCycle = candyCrushActive,
            modifier = modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
        )
    }
}

/**
 * Gently shimmering readable label for HUD gauges such as CANDY BOOST.
 */
@Composable
fun CandyShimmerLabel(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 13.sp
) {
    val inf = rememberInfiniteTransition(label = "shimmerLabel")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "shimmerPulse"
    )
    CandyOutlinedText(
        text = text,
        fontSize = fontSize,
        fontFamily = FredokaFontFamily,
        fillColors = listOf(
            lerpColor(Color.White, Color(0xFFFFF6B3), pulse * 0.65f),
            lerpColor(Color(0xFFFFBEE5), Color(0xFFA6F6FF), pulse * 0.65f)
        ),
        outlineColor = Color(0xFF4A0D40),
        strokeWidthDp = 2.4.dp,
        lineHeight = (fontSize.value + 3f).sp,
        modifier = modifier
    )
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = a.alpha + (b.alpha - a.alpha) * f
    )
}
