package com.example.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Original spin-dash style rolling for pet companions.
 *
 * Pure math only: no Android/GL types, no gameplay or collision state. The
 * engine feeds in the runner's current speed and the renderer applies the
 * resulting pose to the pet's body parts, so any companion (present or
 * future) can reuse this by rotating its part offsets with
 * [PetSpinDashMath.rotateOffsetY] / [PetSpinDashMath.rotateOffsetZ].
 *
 * Coordinate convention matches the runner: forward is -Z, up is +Y, so a
 * forward roll is a rotation about the X axis whose angle decreases over
 * time (the same sign as the hero's `rolloSpin`).
 */
data class PetSpinPose(
    /** Roll angle about the forward (X) axis, normalized to [-PI, PI]. */
    val angleRad: Float = 0f,
    /** 0 = upright and uncurled, 1 = fully curled into a rolling ball. */
    val curl: Float = 0f,
    /** Squash/stretch factors in pet-local space (X across, Y up, Z forward). */
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val scaleZ: Float = 1f,
    /** 0..1 strength for speed lines / trail particles behind the pet. */
    val trailIntensity: Float = 0f,
    /** How many trail streaks the renderer should draw (0 when calm). */
    val trailParticleCount: Int = 0,
    /** Current roll rate in rad/s (negative = rolling forward). */
    val angularSpeedRadPerSec: Float = 0f
) {
    val angleDeg: Float get() = angleRad * (180f / PI.toFloat())

    companion object {
        val IDLE = PetSpinPose()
    }
}

object PetSpinDashMath {
    /** Speed ratio (speed / baseSpeed) where the pet starts to curl. */
    const val CURL_START_RATIO = 0.25f

    /** Speed ratio where the pet is fully curled. */
    const val CURL_FULL_RATIO = 0.95f

    /** Cap so very fast boosts do not strobe into apparent reverse spin. */
    const val MAX_ANGULAR_SPEED = 55f

    private const val TWO_PI = (2.0 * PI).toFloat()

    /**
     * How curled the pet wants to be for the given motion. Boosting or
     * sliding/dashing curls fully even before top speed; standing still
     * (and not sliding) always unwinds to upright.
     */
    fun targetCurl(
        speed: Float,
        baseSpeed: Float,
        boosting: Boolean = false,
        sliding: Boolean = false
    ): Float {
        val safeSpeed = sanitize(speed)
        if (safeSpeed < 0.5f && !sliding) return 0f
        if (boosting || sliding) return 1f
        val ratio = safeSpeed / sanitize(baseSpeed).coerceAtLeast(1f)
        return smoothstep(CURL_START_RATIO, CURL_FULL_RATIO, ratio)
    }

    /**
     * Roll rate for a ball of [radius] moving at [speed]. Proportional to
     * speed, faster while boosting or sliding, capped for readability.
     * Negative because forward is -Z.
     */
    fun angularSpeed(
        speed: Float,
        radius: Float,
        boosting: Boolean = false,
        sliding: Boolean = false
    ): Float {
        val safeRadius = sanitize(radius).coerceIn(0.3f, 2f)
        var rate = sanitize(speed) / safeRadius * 0.85f
        if (boosting) rate *= 1.35f
        if (sliding) rate *= 1.2f
        val capped = rate.coerceAtMost(MAX_ANGULAR_SPEED)
        // Normalize -0.0 so an idle pose compares equal to PetSpinPose.IDLE
        // (Kotlin Float equality distinguishes -0.0f from 0.0f).
        return if (capped == 0f) 0f else -capped
    }

    /** Rotate a pet-local part offset about the X (forward-roll) axis. */
    fun rotateOffsetY(dy: Float, dz: Float, angleRad: Float): Float =
        dy * cos(angleRad) - dz * sin(angleRad)

    fun rotateOffsetZ(dy: Float, dz: Float, angleRad: Float): Float =
        dy * sin(angleRad) + dz * cos(angleRad)

    /** Wrap an angle to [-PI, PI]. */
    fun wrapAngle(angleRad: Float): Float {
        if (!angleRad.isFinite()) return 0f
        var wrapped = angleRad % TWO_PI
        if (wrapped > PI.toFloat()) wrapped -= TWO_PI
        if (wrapped < -PI.toFloat()) wrapped += TWO_PI
        return wrapped
    }

    internal fun smoothstep(edge0: Float, edge1: Float, value: Float): Float {
        val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    internal fun sanitize(value: Float): Float =
        if (value.isFinite()) abs(value) else 0f
}

/**
 * Stateful spin-dash pose for one pet. Call [update] once per frame with
 * the frame dt; the curl eases in and out so starting, boosting, sliding
 * and stopping all blend smoothly instead of snapping.
 */
class PetSpinDashState {
    private var angleRad = 0f
    private var curl = 0f

    fun reset() {
        angleRad = 0f
        curl = 0f
    }

    fun update(
        dt: Float,
        speed: Float,
        baseSpeed: Float,
        radius: Float,
        boosting: Boolean = false,
        sliding: Boolean = false
    ): PetSpinPose {
        val safeDt = if (dt.isFinite()) dt.coerceIn(0f, 0.1f) else 0f
        val target = PetSpinDashMath.targetCurl(speed, baseSpeed, boosting, sliding)

        // Curl in quickly when taking off / dashing, unwind a little more
        // gently when stopping so the pet settles back upright.
        val curlRate = if (target > curl) 6f else 3.5f
        curl += (target - curl) * (1f - exp(-curlRate * safeDt))
        curl = curl.coerceIn(0f, 1f)
        if (target == 0f && curl < 0.001f) curl = 0f

        val angularSpeed = PetSpinDashMath.angularSpeed(speed, radius, boosting, sliding)
        // Only the curled part of the pose rolls; as the pet unwinds the
        // roll naturally slows with it.
        angleRad = PetSpinDashMath.wrapAngle(angleRad + angularSpeed * curl * safeDt)
        if (target == 0f) {
            // Smooth unwind: ease the remaining roll back to upright
            // (nearest whole turn) instead of freezing mid-tumble.
            val settle = (1f - exp(-4f * safeDt)) * (1f - curl)
            angleRad = PetSpinDashMath.wrapAngle(angleRad * (1f - settle))
            if (abs(angleRad) < 0.0005f) angleRad = 0f
        }

        val ratio = PetSpinDashMath.sanitize(speed) /
            PetSpinDashMath.sanitize(baseSpeed).coerceAtLeast(1f)
        var trail = curl * (ratio / 1.6f).coerceIn(0f, 1f)
        if (boosting) trail += 0.25f * curl
        if (sliding) trail += 0.15f * curl
        trail = trail.coerceIn(0f, 1f)

        // Squash down / stretch forward as it curls, with a small wobble
        // twice per revolution so the roll reads as soft and bouncy.
        val wobble = sin(angleRad * 2f) * 0.035f * curl
        return PetSpinPose(
            angleRad = angleRad,
            curl = curl,
            scaleX = 1f - 0.07f * curl + wobble * 0.5f,
            scaleY = 1f - 0.14f * curl + wobble,
            scaleZ = 1f + 0.20f * curl - wobble,
            trailIntensity = trail,
            trailParticleCount = (trail * 6f).roundToInt().coerceIn(0, 6),
            angularSpeedRadPerSec = angularSpeed * curl
        )
    }
}
