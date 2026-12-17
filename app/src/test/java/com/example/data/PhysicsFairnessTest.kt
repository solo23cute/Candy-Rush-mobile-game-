package com.example.data

import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicsFairnessTest {
    @Test
    fun obstacleContactRadiusIsMoreForgivingThanThePreviousRadius() {
        val obstacleRadius = 1.72f
        val updated = PhysicsConfig.obstacleCollisionRadius(obstacleRadius)
        val previous = obstacleRadius + PhysicsConfig.BALL_R * 0.9f
        assertTrue(updated < previous)
        assertTrue(updated > obstacleRadius)
    }

    @Test
    fun savedMusicVolumeDefaultIsAudibleAndWithinRange() {
        val volume = SaveData().musicVolume
        assertTrue(volume in 0f..1f)
        assertTrue(volume > 0f)
    }
}
