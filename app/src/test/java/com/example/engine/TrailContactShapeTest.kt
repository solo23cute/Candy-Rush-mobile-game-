package com.example.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrailContactShapeTest {
    @Test
    fun airborneParticlesDoNotStampGroundPressure() {
        val shape = buildTrailContactShape(
            groundLocked = false,
            slidePressure = 1f,
            rollPressure = 1f,
            speedRatio = 1f,
            boostActive = true,
            lateralDelta = 0.8f
        )

        assertEquals(0f, shape.pressure, 0.0001f)
        assertEquals(0.72f, shape.width, 0.0001f)
    }

    @Test
    fun groundedSlidingAndRollingWidenAndLengthenTheImprint() {
        val normal = buildTrailContactShape(true, 0f, 0f, 1f, false, 0f)
        val sliding = buildTrailContactShape(true, 1f, 0f, 1f, false, 0f)
        val rolling = buildTrailContactShape(true, 0f, 1f, 1f, false, 0f)

        assertTrue(sliding.pressure > normal.pressure)
        assertTrue(sliding.width > normal.width)
        assertTrue(sliding.length > normal.length)
        assertTrue(rolling.pressure > normal.pressure)
        assertTrue(rolling.width > normal.width)
    }

    @Test
    fun boostAndSpeedIncreaseStampLengthWithinSafeBounds() {
        val normal = buildTrailContactShape(true, 0.4f, 0f, 1f, false, 0.2f)
        val boosted = buildTrailContactShape(true, 0.4f, 0f, 1.8f, true, 0.2f)

        assertTrue(boosted.length > normal.length)
        val clamped = buildTrailContactShape(true, 0f, 0f, 99f, false, 0f)
        assertTrue(clamped.length <= 0.9f * 1.8f + 0.0001f)
    }

    @Test
    fun steeringControlsImprintAngleAndLateralDrift() {
        val left = buildTrailContactShape(true, 0f, 0f, 1f, false, -0.5f)
        val right = buildTrailContactShape(true, 0f, 0f, 1f, false, 0.5f)

        assertTrue(left.angle > 0f)
        assertTrue(right.angle < 0f)
        assertTrue(left.lateralDriftX > 0f)
        assertTrue(right.lateralDriftX < 0f)
        assertTrue(kotlin.math.abs(left.angle) <= 0.7f)
    }
}
