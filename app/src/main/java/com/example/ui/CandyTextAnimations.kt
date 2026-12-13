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
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.CandyPalette
import com.example.ui.theme.TitanOneFontFamily
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Glossy outlined candy lettering with a crisp outer stroke + 3D arcade drop shadow,
 * supporting either solid color or vertical/shimmering candy brush fill.
 */
@Composable
fun CandyOutlinedText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 24.sp,
    fontFamily: FontFamily = TitanOneFontFamily,
    fillColors: List<Color> = listOf(Color.White, Color(0xFFFFD8EE)),
    outlineColor: Color = Color(0xFF4D1142),
    shadowColor: Color = Color(0xAA260426),
    strokeWidthDp: Dp = 4.dp,
    letterSpacing: TextUnit = 0.5.sp,
    textAlign: TextAlign = TextAlign.Center,
    lineHeight: TextUnit = TextUnit.Unspecified
) {
    val strokePx = with(LocalDensity.current) { strokeWidthDp.toPx() }
    val baseStyle = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = fontSize,
        letterSpacing = letterSpacing,
        textAlign = textAlign,
        lineHeight = lineHeight
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // Hard 3D arcade drop shadow + thick candy border stroke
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
                    offset = Offset(0f, strokePx * 0.72f),
                    blurRadius = strokePx * 0.45f
                )
            )
        )
        // Glossy candy fill layer
        Text(
            text = text,
            style = baseStyle.copy(
                brush = Brush.verticalGradient(fillColors)
            )
        )
    }
}

/**
 * Brick-breaker style per-letter bouncing, squashing, tilting, and sugar-glossed candy title.
 * Characters hop sequentially in an arcade wave with glossy candy outlines and sweeping shimmer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CandyArcadeWaveText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 34.sp,
    fontFamily: FontFamily = TitanOneFontFamily,
    primaryColors: List<Color> = listOf(Color(0xFFFFFFFF), Color(0xFFFFB8DE)),
    accentColors: List<Color> = listOf(Color(0xFFFFF59E), Color(0xFFFFA81C)),
    outlineColor: Color = Color(0xFF5A114B),
    waveAmplitudeDp: Float = 5.5f,
    tiltAmplitudeDeg: Float = 6.5f,
    squashStrength: Float = 0.11f,
    strokeWidthDp: Dp = 5.dp,
    alternateOnSecondWord: Boolean = true,
    rainbowCycle: Boolean = false
) {
    val inf = rememberInfiniteTransition(label = "candyArcadeWave")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val shimmerSweep by inf.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerSweep"
    )

    val rainbowStops = remember {
        listOf(
            listOf(Color(0xFFFFFFFF), Color(0xFFFF88C8)),
            listOf(Color(0xFFFFF59D), Color(0xFFFFB72B)),
            listOf(Color(0xFFA8FFEF), Color(0xFF2FE0D2)),
            listOf(Color(0xFFE3C2FF), Color(0xFFB366FF))
        )
    }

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
                    val theta = phase - idx * 0.52f
                    val wave = sin(theta)
                    val cosine = cos(theta)
                    val bounceY = -abs(wave) * waveAmplitudeDp
                    val tilt = cosine * tiltAmplitudeDeg
                    // Squash on landing (wave near 0), stretch at apex (|wave| near 1)
                    val stretchY = 1f + (abs(wave) - 0.45f) * squashStrength
                    val squashX = 1f - (abs(wave) - 0.45f) * (squashStrength * 0.7f)

                    val charPos = idx.toFloat() / (text.length.coerceAtLeast(1)).toFloat()
                    val glint = (1f - (abs(charPos - shimmerSweep) * 4.5f)).coerceIn(0f, 1f)

                    val baseFill = when {
                        rainbowCycle -> rainbowStops[idx % rainbowStops.size]
                        alternateOnSecondWord && wordIdx % 2 == 1 -> accentColors
                        else -> primaryColors
                    }
                    val litFill = if (glint > 0.05f) {
                        listOf(
                            lerpColor(baseFill.first(), Color.White, glint * 0.8f),
                            lerpColor(baseFill.last(), Color(0xFFFFF6CC), glint * 0.55f)
                        )
                    } else {
                        baseFill
                    }

                    CandyOutlinedText(
                        text = ch.toString(),
                        fontSize = fontSize,
                        fontFamily = fontFamily,
                        fillColors = litFill,
                        outlineColor = outlineColor,
                        strokeWidthDp = strokeWidthDp,
                        letterSpacing = 0.sp,
                        modifier = Modifier
                            .offset(y = bounceY.dp)
                            .graphicsLayer {
                                rotationZ = tilt
                                scaleX = squashX
                                scaleY = stretchY
                            }
                    )
                }
            }
            if (wordIdx < words.lastIndex) {
                Spacer(modifier = Modifier.width((fontSize.value * 0.28f).dp))
            }
        }
    }
}

/**
 * Rolling + punching brick-breaker arcade score readout with candy outline.
 */
@Composable
fun CandyPopScoreText(
    score: Int,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 20.sp
) {
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val animatedScore by animateIntAsState(
        targetValue = score,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "rollingScore"
    )
    var lastScore by remember { mutableIntStateOf(score) }
    val popScale = remember { Animatable(1f) }
    val popTilt = remember { Animatable(0f) }

    LaunchedEffect(score) {
        if (score > lastScore) {
            popScale.snapTo(1.18f)
            popScale.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        lastScore = score
    }
    LaunchedEffect(score / 100) {
        if (score > 0) {
            popTilt.snapTo(if ((score / 100) % 2 == 0) -3.5f else 3.5f)
            popTilt.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CandyOutlinedText(
            text = "SCORE",
            fontSize = (fontSize.value * 0.82f).sp,
            fontFamily = TitanOneFontFamily,
            fillColors = listOf(Color.White, Color(0xFFD8F0FF)),
            outlineColor = Color(0xFF1A2952),
            strokeWidthDp = 3.dp
        )
        CandyOutlinedText(
            text = nf.format(animatedScore),
            fontSize = fontSize,
            fontFamily = TitanOneFontFamily,
            fillColors = if (popScale.value > 1.05f) {
                listOf(Color.White, Color(0xFFFFF280))
            } else {
                listOf(Color(0xFFFFF399), Color(0xFFFFB21E))
            },
            outlineColor = Color(0xFF5A2500),
            strokeWidthDp = 3.5.dp,
            modifier = Modifier.graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
                rotationZ = popTilt.value
            }
        )
    }
}

/**
 * Brick-breaker multiplier badge ("x1".."x6") that punches upward when tiered up
 * and glows in candy rainbow hues when hot.
 */
@Composable
fun CandyMultiplierPopText(
    multiplier: Int,
    candyCrushActive: Boolean,
    modifier: Modifier = Modifier
) {
    val pop = remember { Animatable(1f) }
    val spin = remember { Animatable(0f) }
    LaunchedEffect(multiplier) {
        pop.snapTo(if (multiplier > 1) 1.38f else 1f)
        spin.snapTo(if (multiplier % 2 == 0) -10f else 10f)
        pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium))
        spin.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }

    val inf = rememberInfiniteTransition(label = "multPulse")
    val shimmer by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "multShimmer"
    )

    val fill = when {
        candyCrushActive -> listOf(
            lerpColor(Color(0xFFFF88E8), Color.White, shimmer * 0.45f),
            lerpColor(Color(0xFF5EF0FF), CandyPalette.GoldBottom, shimmer)
        )
        multiplier >= 4 -> listOf(Color(0xFFFF9EF0), Color(0xFFFF3E9D))
        multiplier >= 2 -> listOf(Color(0xFFFFF89E), Color(0xFFFFB81E))
        else -> listOf(Color(0xFFFFEA8A), Color(0xFFFFC12A))
    }

    CandyOutlinedText(
        text = "x$multiplier",
        fontSize = 21.sp,
        fontFamily = TitanOneFontFamily,
        fillColors = fill,
        outlineColor = Color(0xFF4F1146),
        strokeWidthDp = 3.5.dp,
        modifier = modifier.graphicsLayer {
            scaleX = pop.value
            scaleY = pop.value
            rotationZ = spin.value
        }
    )
}

/**
 * Smash-in brick-breaker combo callout ("JUMP CLEAR!", "CRUSHED!", "x5 SUGAR RUSH!")
 * that pops freshly on every new calloutId.
 */
@Composable
fun CandyBrickBreakCallout(
    text: String,
    calloutId: Long,
    candyCrushActive: Boolean,
    modifier: Modifier = Modifier
) {
    key(calloutId) {
        val scale = remember { Animatable(0.45f) }
        val tilt = remember { Animatable(if (calloutId % 2L == 0L) -8f else 8f) }
        LaunchedEffect(calloutId) {
            scale.animateTo(
                targetValue = 1.14f,
                animationSpec = tween(110, easing = FastOutSlowInEasing)
            )
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        LaunchedEffect(calloutId) {
            tilt.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }

        CandyArcadeWaveText(
            text = text,
            fontSize = 18.sp,
            fontFamily = TitanOneFontFamily,
            primaryColors = if (candyCrushActive) {
                listOf(Color(0xFFFFF7A3), Color(0xFFFF5EC4))
            } else {
                listOf(Color(0xFFFFFFFF), Color(0xFFFFD15C))
            },
            accentColors = listOf(Color(0xFF9DFBFF), Color(0xFFFF79D4)),
            outlineColor = Color(0xFF4B0840),
            waveAmplitudeDp = 3.0f,
            tiltAmplitudeDeg = 5.0f,
            squashStrength = 0.08f,
            strokeWidthDp = 3.5.dp,
            alternateOnSecondWord = true,
            rainbowCycle = candyCrushActive,
            modifier = modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = tilt.value
            }
        )
    }
}

/**
 * Animated shimmering label for compact arcade callouts like CANDY BOOST.
 */
@Composable
fun CandyShimmerLabel(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 11.sp
) {
    val inf = rememberInfiniteTransition(label = "shimmerLabel")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "shimmerPulse"
    )
    CandyOutlinedText(
        text = text,
        fontSize = fontSize,
        fontFamily = TitanOneFontFamily,
        fillColors = listOf(
            lerpColor(Color.White, Color(0xFFFFF49A), pulse),
            lerpColor(Color(0xFFFFA3DB), Color(0xFF8EF4FF), pulse)
        ),
        outlineColor = Color(0xFF560E49),
        strokeWidthDp = 2.5.dp,
        lineHeight = (fontSize.value + 2f).sp,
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
