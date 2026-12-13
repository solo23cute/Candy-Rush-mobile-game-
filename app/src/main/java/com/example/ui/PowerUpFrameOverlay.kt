package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.engine.ActivePowerUpHud
import com.example.engine.PowerUpKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen animated arcade candy frame rendered around the gameplay viewport
 * whenever any Candy Power-Up or Candy Crush Boost is active.
 * Touch-passthrough by design (pure Canvas with no pointer modifier).
 */
@Composable
fun PowerUpScreenFrame(
    activePowerUps: List<ActivePowerUpHud>,
    candyCrushActive: Boolean,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible && (activePowerUps.isNotEmpty() || candyCrushActive),
        enter = fadeIn(tween(220)) + scaleIn(initialScale = 1.03f, animationSpec = tween(260)),
        exit = fadeOut(tween(320)),
        modifier = modifier
    ) {
        val primaryKind = activePowerUps.firstOrNull()?.kind
        val accentList = if (activePowerUps.isNotEmpty()) {
            activePowerUps.flatMap { listOf(Color(it.kind.accentHex), Color(it.kind.secondaryHex)) }
        } else {
            listOf(Color(0xFFFF4D9E), Color(0xFFFFD84D), Color(0xFF5EE8FF), Color(0xFFB366FF))
        }
        val minRatio = activePowerUps.minOfOrNull { it.ratio } ?: 1f
        val expiringSoon = activePowerUps.isNotEmpty() && minRatio < 0.24f

        val inf = rememberInfiniteTransition(label = "powerUpFrame")
        val chasePhase by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "chasePhase"
        )
        val pulsePhase by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (expiringSoon) 280 else 720, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulsePhase"
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val primaryCol = accentList.first()
            val secondaryCol = accentList.getOrElse(1) { Color(0xFF5EE8FF) }
            val thirdCol = accentList.getOrElse(2) { Color(0xFFFFD84D) }
            val pulseAlpha = if (expiringSoon) 0.40f + pulsePhase * 0.55f else 0.72f + pulsePhase * 0.25f

            val inset = 8.dp.toPx()
            val cornerR = 26.dp.toPx()
            val strokePx = 6.dp.toPx()
            val edgeGlowDepth = 34.dp.toPx()

            // 1. Soft inward edge glow along all 4 sides
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(primaryCol.copy(alpha = 0.34f * pulseAlpha), Color.Transparent),
                    startY = 0f,
                    endY = edgeGlowDepth
                ),
                topLeft = Offset.Zero,
                size = Size(w, edgeGlowDepth)
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, secondaryCol.copy(alpha = 0.34f * pulseAlpha)),
                    startY = h - edgeGlowDepth,
                    endY = h
                ),
                topLeft = Offset(0f, h - edgeGlowDepth),
                size = Size(w, edgeGlowDepth)
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(primaryCol.copy(alpha = 0.30f * pulseAlpha), Color.Transparent),
                    startX = 0f,
                    endX = edgeGlowDepth
                ),
                topLeft = Offset.Zero,
                size = Size(edgeGlowDepth, h)
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, secondaryCol.copy(alpha = 0.30f * pulseAlpha)),
                    startX = w - edgeGlowDepth,
                    endX = w
                ),
                topLeft = Offset(w - edgeGlowDepth, 0f),
                size = Size(edgeGlowDepth, h)
            )

            // 2. Animated sweeping candy-cane / neon perimeter frame
            val sweepShift = sin(chasePhase * 2f * PI.toFloat())
            val frameBrush = Brush.linearGradient(
                colors = listOf(
                    primaryCol.copy(alpha = pulseAlpha),
                    secondaryCol.copy(alpha = pulseAlpha),
                    thirdCol.copy(alpha = pulseAlpha),
                    primaryCol.copy(alpha = pulseAlpha)
                ),
                start = Offset(w * (0.25f + 0.25f * sweepShift), 0f),
                end = Offset(w * (0.75f - 0.25f * sweepShift), h)
            )
            drawRoundRect(
                brush = frameBrush,
                topLeft = Offset(inset, inset),
                size = Size(w - inset * 2f, h - inset * 2f),
                cornerRadius = CornerRadius(cornerR, cornerR),
                style = Stroke(width = strokePx * 1.45f)
            )

            // Dashed candy-cane inner chase line marching around the perimeter
            val dashLen = 22.dp.toPx()
            val gapLen = 18.dp.toPx()
            val dashPhase = -chasePhase * (dashLen + gapLen) * 4f
            drawRoundRect(
                color = Color.White.copy(alpha = 0.82f * pulseAlpha),
                topLeft = Offset(inset, inset),
                size = Size(w - inset * 2f, h - inset * 2f),
                cornerRadius = CornerRadius(cornerR, cornerR),
                style = Stroke(
                    width = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLen, gapLen), dashPhase)
                )
            )

            // 3. Chasing arcade star orbs gliding along the 4 edges
            val orbCount = 10
            val rectLeft = inset
            val rectRight = w - inset
            val rectTop = inset
            val rectBottom = h - inset
            val rectW = (rectRight - rectLeft).coerceAtLeast(1f)
            val rectH = (rectBottom - rectTop).coerceAtLeast(1f)
            val perim = 2f * (rectW + rectH)

            for (i in 0 until orbCount) {
                val u = ((chasePhase + i.toFloat() / orbCount) % 1f)
                val d = u * perim
                val pt = when {
                    d < rectW -> Offset(rectLeft + d, rectTop)
                    d < rectW + rectH -> Offset(rectRight, rectTop + (d - rectW))
                    d < 2f * rectW + rectH -> Offset(rectRight - (d - rectW - rectH), rectBottom)
                    else -> Offset(rectLeft, rectBottom - (d - 2f * rectW - rectH))
                }
                val orbColor = accentList[i % accentList.size]
                val orbRadius = (5.dp.toPx()) + pulsePhase * 2.dp.toPx()
                drawCircle(
                    color = orbColor.copy(alpha = 0.45f * pulseAlpha),
                    radius = orbRadius * 1.9f,
                    center = pt
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.95f * pulseAlpha),
                    radius = orbRadius * 0.72f,
                    center = pt
                )
            }

            // 4. Corner Candy Brackets & Power-Up Motif Sparkles
            val cornerLen = 28.dp.toPx()
            val corners = listOf(
                Offset(rectLeft + 10.dp.toPx(), rectTop + 10.dp.toPx()),
                Offset(rectRight - 10.dp.toPx(), rectTop + 10.dp.toPx()),
                Offset(rectRight - 10.dp.toPx(), rectBottom - 10.dp.toPx()),
                Offset(rectLeft + 10.dp.toPx(), rectBottom - 10.dp.toPx())
            )
            corners.forEachIndexed { cIdx, center ->
                val starRot = chasePhase * 360f + cIdx * 45f
                val starR = (7.dp.toPx()) + sin((chasePhase * 2f * PI + cIdx).toDouble()).toFloat() * 2.dp.toPx()
                rotate(starRot, pivot = center) {
                    val path = Path().apply {
                        moveTo(center.x, center.y - starR)
                        lineTo(center.x + starR * 0.32f, center.y - starR * 0.32f)
                        lineTo(center.x + starR, center.y)
                        lineTo(center.x + starR * 0.32f, center.y + starR * 0.32f)
                        lineTo(center.x, center.y + starR)
                        lineTo(center.x - starR * 0.32f, center.y + starR * 0.32f)
                        lineTo(center.x - starR, center.y)
                        lineTo(center.x - starR * 0.32f, center.y - starR * 0.32f)
                        close()
                    }
                    val starColor = when (primaryKind) {
                        PowerUpKind.PEPPERMINT_FREEZE -> Color(0xFFD6FAFF)
                        PowerUpKind.DOUBLE_SCORE -> Color(0xFFFFEA8A)
                        PowerUpKind.SHIELD -> Color(0xFFFFA8E6)
                        PowerUpKind.SUPER_JUMP -> Color(0xFF9BFFB8)
                        PowerUpKind.MAGNET -> Color(0xFF8FF6FF)
                        else -> accentList[cIdx % accentList.size]
                    }
                    drawPath(path, color = starColor.copy(alpha = 0.85f * pulseAlpha))
                }

                // Subtle corner L-frame accent
                val sx = if (cIdx == 0 || cIdx == 3) 1f else -1f
                val sy = if (cIdx == 0 || cIdx == 1) 1f else -1f
                val bx = if (sx > 0) rectLeft + 4.dp.toPx() else rectRight - 4.dp.toPx()
                val by = if (sy > 0) rectTop + 4.dp.toPx() else rectBottom - 4.dp.toPx()
                drawLine(
                    color = Color.White.copy(alpha = 0.7f * pulseAlpha),
                    start = Offset(bx, by),
                    end = Offset(bx + sx * cornerLen, by),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.7f * pulseAlpha),
                    start = Offset(bx, by),
                    end = Offset(bx, by + sy * cornerLen),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 5. Extra theme-specific side wave pulses for Magnet & Bubblegum Shield
            if (primaryKind == PowerUpKind.MAGNET || activePowerUps.any { it.kind == PowerUpKind.MAGNET }) {
                val waveY = h * (0.28f + 0.44f * (0.5f + 0.5f * sin(chasePhase * 2f * PI.toFloat())))
                for (side in intArrayOf(0, 1)) {
                    val ax = if (side == 0) rectLeft + 6.dp.toPx() else rectRight - 6.dp.toPx()
                    drawCircle(
                        color = Color(0xFF5EE8FF).copy(alpha = 0.35f * pulseAlpha),
                        radius = 16.dp.toPx() * (0.7f + 0.4f * abs(cos(chasePhase * PI.toFloat()))),
                        center = Offset(ax, waveY),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }
            }
        }
    }
}
