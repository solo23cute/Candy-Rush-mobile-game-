package com.example.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrickDropMathTest {

    @Test
    fun lettersWaitAboveThenFallWithGravity() {
        // Letter 2 has not started yet at t=0: parked above, invisible.
        val waiting = BrickDropMath.pose(index = 2, timeMs = 0f)
        assertEquals(-BrickDropMath.DROP_DP, waiting.offsetYDp, 0.01f)
        assertEquals(0f, waiting.alpha, 0.01f)

        // Halfway through the fall it has covered only a quarter of the
        // distance (gravity easing), and it is visible.
        val start = 2 * BrickDropMath.STAGGER_MS
        val mid = BrickDropMath.pose(2, start + BrickDropMath.FALL_MS / 2f)
        assertEquals(-BrickDropMath.DROP_DP * 0.75f, mid.offsetYDp, 0.5f)
        assertTrue(mid.alpha > 0.9f)

        // Later letters start later.
        val firstMid = BrickDropMath.pose(0, BrickDropMath.FALL_MS / 2f)
        val thirdSameTime = BrickDropMath.pose(2, BrickDropMath.FALL_MS / 2f)
        assertTrue(firstMid.offsetYDp > thirdSameTime.offsetYDp)
    }

    @Test
    fun landingSquashesThenSettlesStill() {
        val landTime = BrickDropMath.FALL_MS
        // Just after landing the brick squashes: wider and shorter.
        val squash = BrickDropMath.pose(0, landTime + 60f)
        assertTrue("expected squash, scaleY=${squash.scaleY}", squash.scaleY < 0.92f)
        assertTrue(squash.scaleX > 1.05f)

        // After settling it rests exactly in place, full size, readable.
        val rest = BrickDropMath.pose(0, landTime + BrickDropMath.SETTLE_MS + 500f)
        assertEquals(0f, rest.offsetYDp, 0.01f)
        assertEquals(1f, rest.scaleX, 0.01f)
        assertEquals(1f, rest.scaleY, 0.01f)
        assertEquals(1f, rest.alpha, 0.01f)
    }

    @Test
    fun bricksClearDownwardAndCycleRepeats() {
        val clearing = BrickDropMath.pose(0, BrickDropMath.CLEAR_START_MS + 200f)
        assertTrue(clearing.offsetYDp > 0f)
        assertTrue(clearing.alpha < 1f)

        // Same pose one full cycle later, and word delay shifts the drop.
        val a = BrickDropMath.pose(1, 900f)
        val b = BrickDropMath.pose(1, 900f + BrickDropMath.CYCLE_MS)
        assertEquals(a.offsetYDp, b.offsetYDp, 0.01f)
        // A delayed word is still clearing from the previous cycle just
        // before its drop starts, so it is fading out below the title.
        val delayed = BrickDropMath.pose(0, 100f, startDelayMs = 750f)
        assertTrue(delayed.alpha in 0f..1f)
        assertTrue(delayed.offsetYDp > 0f)
    }
}
