package com.example.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class PetSpinDashTest {
    private val baseSpeed = 21.5f
    private val radius = 0.55f

    private fun runFrames(
        state: PetSpinDashState,
        seconds: Float,
        speed: Float,
        boosting: Boolean = false,
        sliding: Boolean = false
    ): PetSpinPose {
        var pose = PetSpinPose.IDLE
        var elapsed = 0f
        while (elapsed < seconds) {
            pose = state.update(1f / 60f, speed, baseSpeed, radius, boosting, sliding)
            elapsed += 1f / 60f
        }
        return pose
    }

    @Test
    fun standingStillStaysUprightAndCalm() {
        val pose = runFrames(PetSpinDashState(), 1f, speed = 0f)
        assertEquals(0f, pose.curl, 0.0001f)
        assertEquals(0f, pose.angleRad, 0.0001f)
        assertEquals(1f, pose.scaleX, 0.0001f)
        assertEquals(1f, pose.scaleY, 0.0001f)
        assertEquals(1f, pose.scaleZ, 0.0001f)
        assertEquals(0f, pose.trailIntensity, 0.0001f)
        assertEquals(0, pose.trailParticleCount)
    }

    @Test
    fun runningAtBaseSpeedCurlsFullyAndRollsForward() {
        val state = PetSpinDashState()
        val pose = runFrames(state, 1.5f, speed = baseSpeed)
        assertTrue("curl=${pose.curl}", pose.curl > 0.98f)
        // Forward is -Z, so a forward roll has negative angular speed.
        assertTrue(pose.angularSpeedRadPerSec < 0f)
        // Curled pose squashes down and stretches forward.
        assertTrue(pose.scaleY < 0.9f)
        assertTrue(pose.scaleZ > 1.15f)
        assertTrue(pose.trailIntensity > 0.4f)
        assertTrue(pose.trailParticleCount >= 3)
    }

    @Test
    fun rollAngleActuallyAdvancesFrameToFrame() {
        val state = PetSpinDashState()
        runFrames(state, 1f, speed = baseSpeed)
        val before = state.update(1f / 60f, baseSpeed, baseSpeed, radius)
        val after = state.update(1f / 60f, baseSpeed, baseSpeed, radius)
        val delta = PetSpinDashMath.wrapAngle(after.angleRad - before.angleRad)
        assertTrue("delta=$delta", delta < -0.2f)
    }

    @Test
    fun fasterSpeedRollsFasterAndBoostAndSlideAddMore() {
        val slow = PetSpinDashMath.angularSpeed(baseSpeed * 0.5f, radius)
        val fast = PetSpinDashMath.angularSpeed(baseSpeed * 2f, radius)
        assertTrue(abs(fast) > abs(slow) * 1.9f)

        val plain = PetSpinDashMath.angularSpeed(baseSpeed, radius)
        val boosted = PetSpinDashMath.angularSpeed(baseSpeed, radius, boosting = true)
        val sliding = PetSpinDashMath.angularSpeed(baseSpeed, radius, sliding = true)
        assertTrue(abs(boosted) > abs(plain))
        assertTrue(abs(sliding) > abs(plain))
        // Readability cap holds even at extreme speed.
        val extreme = PetSpinDashMath.angularSpeed(10_000f, radius, boosting = true)
        assertTrue(abs(extreme) <= PetSpinDashMath.MAX_ANGULAR_SPEED + 0.0001f)
    }

    @Test
    fun boostAndSlideCurlFullyEvenBelowFullSpeed() {
        assertEquals(
            1f,
            PetSpinDashMath.targetCurl(baseSpeed * 0.4f, baseSpeed, boosting = true),
            0.0001f
        )
        assertEquals(
            1f,
            PetSpinDashMath.targetCurl(baseSpeed * 0.4f, baseSpeed, sliding = true),
            0.0001f
        )
        val gentle = PetSpinDashMath.targetCurl(baseSpeed * 0.4f, baseSpeed)
        assertTrue(gentle in 0f..0.5f)
        assertEquals(0f, PetSpinDashMath.targetCurl(0f, baseSpeed), 0.0001f)
    }

    @Test
    fun stoppingUnwindsSmoothlyBackToUpright() {
        val state = PetSpinDashState()
        runFrames(state, 1.5f, speed = baseSpeed * 1.5f, boosting = true)
        // One frame after stopping it must not snap upright instantly...
        val justStopped = state.update(1f / 60f, 0f, baseSpeed, radius)
        assertTrue(justStopped.curl > 0.5f)
        // ...but given a moment it settles fully upright and calm.
        val settled = runFrames(state, 3f, speed = 0f)
        assertEquals(0f, settled.curl, 0.001f)
        assertEquals(0f, settled.angleRad, 0.01f)
        assertEquals(1f, settled.scaleY, 0.01f)
        assertEquals(0f, settled.trailIntensity, 0.0001f)
        assertEquals(0, settled.trailParticleCount)
    }

    @Test
    fun curlEasesInInsteadOfSnapping() {
        val state = PetSpinDashState()
        val firstFrame = state.update(1f / 60f, baseSpeed, baseSpeed, radius)
        assertTrue(firstFrame.curl in 0.01f..0.5f)
    }

    @Test
    fun partOffsetsOrbitTheCenterWhenRolling() {
        // An ear above the center (dy>0, dz=0) rolled a quarter turn
        // forward ends up in front of the center (dz<0, since forward=-Z).
        val quarterTurn = (-PI / 2).toFloat()
        val earY = PetSpinDashMath.rotateOffsetY(1f, 0f, quarterTurn)
        val earZ = PetSpinDashMath.rotateOffsetZ(1f, 0f, quarterTurn)
        assertEquals(0f, earY, 0.0001f)
        assertEquals(-1f, earZ, 0.0001f)
        // Eyes on the front face (dz<0) tuck underneath after a quarter turn.
        val eyeY = PetSpinDashMath.rotateOffsetY(0.22f, -0.82f, quarterTurn)
        assertTrue(eyeY < -0.8f)
        // Rotation preserves distance from the center.
        val dy = 0.4f
        val dz = -0.3f
        val ry = PetSpinDashMath.rotateOffsetY(dy, dz, 1.1f)
        val rz = PetSpinDashMath.rotateOffsetZ(dy, dz, 1.1f)
        assertEquals(dy * dy + dz * dz, ry * ry + rz * rz, 0.0001f)
    }

    @Test
    fun angleStaysWrappedAndBadInputIsSafe() {
        val state = PetSpinDashState()
        val pose = runFrames(state, 5f, speed = baseSpeed * 3f, boosting = true)
        assertTrue(abs(pose.angleRad) <= PI.toFloat() + 0.0001f)
        assertTrue(abs(pose.angleDeg) <= 180.01f)

        val safe = PetSpinDashState().update(
            dt = Float.NaN, speed = Float.NaN, baseSpeed = 0f, radius = 0f
        )
        assertEquals(0f, safe.curl, 0.0001f)
        assertEquals(0f, safe.angleRad, 0.0001f)
    }

    @Test
    fun resetReturnsToIdle() {
        val state = PetSpinDashState()
        runFrames(state, 1f, speed = baseSpeed, boosting = true)
        state.reset()
        val pose = state.update(0f, 0f, baseSpeed, radius)
        assertEquals(PetSpinPose.IDLE, pose)
    }
}
