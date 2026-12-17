package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopProgressionTest {
    @Test
    fun levelUnlocksFollowLifetimeBestScore() {
        val firstLocked = GameCatalog.LEVELS[1]
        assertTrue(SaveData(best = firstLocked.goal).isLevelOpen(firstLocked))
        assertFalse(SaveData(best = firstLocked.goal - 1).isLevelOpen(firstLocked))
        assertTrue(SaveData(best = GameCatalog.LEVELS.last().goal).isLevelOpen(GameCatalog.LEVELS.last()))
    }

    @Test
    fun dailyChallengePrizeCanOnlyBeClaimedOncePerUtcDay() {
        val claimDay = 20L
        val saved = SaveData(dailyChallengeClaimEpochDay = claimDay)
        assertFalse(saved.canClaimDailyChallenge(claimDay))
        assertFalse(saved.canClaimDailyChallenge(claimDay - 1))
        assertTrue(saved.canClaimDailyChallenge(claimDay + 1))
        assertTrue(SaveData().canClaimDailyChallenge(claimDay))
    }

    @Test
    fun shopCatalogHasUniqueIdsAndNonNegativePrices() {
        val catalog = listOf(
            GameCatalog.allSkins(false).map { it.id to it.price },
            GameCatalog.TRAILS.map { it.id to it.price },
            GameCatalog.WORLD_SKY.map { it.id to it.price },
            GameCatalog.WORLD_COIN.map { it.id to it.price },
            GameCatalog.WORLD_GEM.map { it.id to it.price }
        )
        catalog.forEach { entries ->
            assertEquals("Duplicate shop item id", entries.size, entries.map { it.first }.distinct().size)
            assertTrue("Negative shop price", entries.all { it.second >= 0 })
        }
    }

    @Test
    fun defaultCosmeticsRemainOwnedAndEquipped() {
        val save = SaveData()
        assertTrue("Puff should be owned", "puff" in save.skins)
        assertTrue("Plush should be owned", "plush" in save.skins)
        assertTrue("No trail should be owned", "none" in save.trails)
        assertEquals("puff", save.skin)
        assertEquals("none", save.trail)
    }
}
