package com.example.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class CollectibleEconomyTest {
    @Test
    fun coinsPayMoreThanCommonJellybeansAndSparksArePremium() {
        assertEquals(1, collectibleCurrencyValue(PickupKind.JELLYBEAN))
        assertEquals(3, collectibleCurrencyValue(PickupKind.COIN))
        assertEquals(6, collectibleCurrencyValue(PickupKind.SPARK))
    }

    @Test
    fun allNewRoutesHaveAStageSpecificHazardPool() {
        repeat(18) { style ->
            val pool = expansionObstaclePool(style)
            assertEquals(3, pool?.size)
            assertEquals(3, pool?.distinct()?.size)
        }
        assertEquals(null, expansionObstaclePool(18))
    }

    @Test
    fun collectibleScoreRewardsMatchTheirRarity() {
        assertEquals(8, collectibleScoreValue(PickupKind.JELLYBEAN))
        assertEquals(15, collectibleScoreValue(PickupKind.COIN))
        assertEquals(30, collectibleScoreValue(PickupKind.SPARK))
    }
}
