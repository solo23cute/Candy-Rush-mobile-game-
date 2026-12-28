package com.example.data

import com.example.engine.PowerUpKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RushFeaturesTest {

    @Test
    fun collectionIsAtLeastNinetyVariantsAndPets() {
        // 46 skins (28 existing incl. 10 crystal + 18 new) + 597 pets
        // (424 native/SpriteHollow book + 12 alien puffles + 161 Companion
        // Puffles) = 643.
        assertEquals(46, GameCatalog.BASE_SKINS.size)
        assertEquals(597, GameCatalog.PETS.size)
        assertEquals(643, RushFeatures.collectionCount())
        assertTrue(RushFeatures.collectionCount() >= 90)
        assertEquals(
            GameCatalog.BASE_SKINS.size,
            GameCatalog.BASE_SKINS.map { it.id }.distinct().size
        )
    }

    @Test
    fun fireAndLightningTrailsCoverManyColors() {
        val fire = GameCatalog.TRAILS.filter { it.kind == TrailKind.FIRE }
        val lightning = GameCatalog.TRAILS.filter { it.kind == TrailKind.LIGHTNING }
        val ribbon = GameCatalog.TRAILS.filter { it.kind == TrailKind.GROUND_RIBBON }
        assertEquals(7, fire.size)
        assertEquals(6, lightning.size)
        assertEquals(6, ribbon.size)
        assertTrue(fire.any { it.id == "fire_blue" })
        assertTrue(fire.any { it.id == "fire_rainbow" })
        assertTrue(lightning.any { it.id == "lightning_purple" })
        assertTrue(lightning.any { it.id == "lightning_rainbow" })
        assertEquals(
            GameCatalog.TRAILS.size,
            GameCatalog.TRAILS.map { it.id }.distinct().size
        )
    }

    @Test
    fun groundTrailTapersAndFadesSmoothly() {
        val (freshW, freshA) = RushFeatures.groundTrailTaper(1f)
        val (midW, midA) = RushFeatures.groundTrailTaper(0.5f)
        val (oldW, oldA) = RushFeatures.groundTrailTaper(0f)
        assertTrue(freshW > midW && midW > oldW && oldW > 0f)
        assertTrue(freshA > midA && midA > oldA)
        assertEquals(0f, oldA, 0.0001f)
        // Lane following eases, never snaps across the track in one frame.
        val eased = RushFeatures.smoothTrailX(0f, 8.4f, 1f / 60f)
        assertTrue(eased > 0f && eased < 4f)
    }

    @Test
    fun corePowerUpsExist() {
        val kinds = PowerUpKind.entries
        assertTrue(PowerUpKind.MAGNET in kinds)
        assertTrue(PowerUpKind.SHIELD in kinds)
        assertTrue(PowerUpKind.SUGAR_RUSH in kinds) // boost
        assertTrue(PowerUpKind.DOUBLE_COINS in kinds)
    }

    @Test
    fun localLeaderboardKeepsTopTenSorted() {
        var board = emptyList<LeaderboardEntry>()
        for (score in listOf(100, 5000, 300, 9000, 50, 700, 800, 900, 1000, 1100, 1200, 1300)) {
            board = RushFeatures.insertLeaderboard(board, LeaderboardEntry(score, "lv1", 1L))
        }
        assertEquals(10, board.size)
        assertEquals(9000, board.first().score)
        assertEquals(board.sortedByDescending { it.score }, board)
    }

    @Test
    fun recordRunProgressAddsLeaderboardEntryWithoutLosingBest() {
        val save = SaveData(best = 4000, skins = listOf("puff", "rainbow_prism"), trails = listOf("none", "fire_blue"))
        val result = save.recordRunProgress(2500, comboStreak = 5, epochDay = 20000L)
        assertEquals(4000, result.save.best)
        assertEquals(1, result.save.localLeaderboard.size)
        assertEquals(2500, result.save.localLeaderboard.first().score)
        assertTrue("rainbow_prism" in result.save.skins)
        assertTrue("fire_blue" in result.save.trails)
    }

    @Test
    fun luckyDropClaimsOncePerDayAndCanGrantRare() {
        val save = SaveData()
        val first = save.claimLuckyDrop(20000L)
        assertTrue(first.claimed)
        val second = first.save.claimLuckyDrop(20000L)
        assertFalse(second.claimed)
        assertEquals(first.save.gems, second.save.gems)
        assertTrue(first.save.canClaimLuckyDrop(20001L))
        // Across a year of days the rare slice is reachable and deterministic.
        val prizes = (0L until 365L).map { RushFeatures.luckyDropPrize(19000L + it, save) }
        assertTrue(prizes.any { it.rare })
        assertEquals(
            RushFeatures.luckyDropPrize(20000L, save),
            RushFeatures.luckyDropPrize(20000L, save)
        )
    }

    @Test
    fun alienPufflesUseClassicPuffleBodyWithTiers() {
        assertEquals(12, RushFeatures.ALIEN_PUFFLE_PETS.size)
        assertTrue(RushFeatures.ALIEN_PUFFLE_PETS.all { it.body == PetBodyKind.ROUND })
        assertTrue(RushFeatures.ALIEN_PUFFLE_PETS.all { it.modelAsset == "models/puffle.glb" })
        for (tier in listOf("Common", "Rare", "Epic", "Legendary")) {
            assertTrue(RushFeatures.ALIEN_PUFFLE_PETS.any { tier in it.name })
        }
        assertEquals(GameCatalog.PETS.size, GameCatalog.PETS.map { it.id }.distinct().size)
    }

    @Test
    fun candyAlienLevelsAppendedWithoutRenumbering() {
        assertEquals(1551 + ArmyverseCosmosCatalog.WORLD_COUNT, GameCatalog.LEVELS.size)
        assertEquals("lv707", GameCatalog.LEVELS[706].id)
        assertEquals("lv708", GameCatalog.LEVELS[707].id)
        assertEquals("Gummy UFO Landing", GameCatalog.LEVELS[707].name)
        assertEquals("lv719", GameCatalog.LEVELS[718].id)
        assertTrue(GameCatalog.isSpaceCandyLevel(707))
        assertTrue(GameCatalog.isSpaceCandyLevel(718))
        assertFalse(GameCatalog.isSpaceCandyLevel(706))
        assertEquals(113, GameCatalog.LEVELS[707].themeIndex)
        assertEquals(116, GameCatalog.LEVELS[718].themeIndex)
        assertEquals(221, GameCatalog.THEMES.size)
    }

    @Test
    fun playerStatsTrackDaysOpensStreakAndPlayTime() {
        var save = SaveData(best = 1234, skins = listOf("puff", "gold"))
        save = save.recordAppOpen(20000L)
        assertEquals(20000L, save.firstPlayedEpochDay)
        assertEquals(1, save.daysPlayed); assertEquals(1, save.openCount)
        assertEquals(1, save.playStreakDays)
        save = save.recordAppOpen(20000L) // same day: open counts, day does not
        assertEquals(1, save.daysPlayed); assertEquals(2, save.openCount)
        save = save.recordAppOpen(20001L).recordAppOpen(20002L)
        assertEquals(3, save.daysPlayed); assertEquals(3, save.playStreakDays)
        assertEquals(3, save.longestPlayStreakDays)
        save = save.recordAppOpen(20010L) // gap resets streak, keeps longest
        assertEquals(1, save.playStreakDays); assertEquals(3, save.longestPlayStreakDays)
        assertEquals(20010L, save.lastPlayedEpochDay)
        save = save.recordPlayTime(3661L).recordPlayTime(-5L)
        assertEquals(3661L, save.totalPlayTimeSec)
        assertEquals("1h 1m", formatPlayTime(save.totalPlayTimeSec))
        // Existing progress preserved through stats updates.
        assertEquals(1234, save.best); assertTrue("gold" in save.skins)
    }

    @Test
    fun highScoreSavesUnlocksNextLevelAndUpdatesLeaderboard() {
        // Regression: a big new high score must not break the level,
        // progression or leaderboard (no soft-lock after a record run).
        val start = SaveData(best = 0, level = "lv1")
        val goal = GameCatalog.LEVELS[1].goal
        val result = start.recordRunProgress(goal + 5000, comboStreak = 9, epochDay = 20000L)
        assertEquals(goal + 5000, result.save.best)
        assertTrue(result.save.isLevelOpen(GameCatalog.LEVELS[1]))
        assertEquals(goal + 5000, result.save.localLeaderboard.first().score)
        assertEquals(goal + 5000, result.save.levelBest["lv1"])
        // Selected level stays valid/open after the record.
        assertTrue(result.save.isLevelOpen(result.save.currentLevel()))
        // A second, lower run never reduces best, unlocks or leaderboard top.
        val again = result.save.recordRunProgress(10, comboStreak = 0, epochDay = 20001L)
        assertEquals(goal + 5000, again.save.best)
        assertTrue(again.save.isLevelOpen(GameCatalog.LEVELS[1]))
        assertEquals(goal + 5000, again.save.localLeaderboard.first().score)
        // Extreme scores cannot overflow crowns negative.
        val extreme = start.copy(crowns = Int.MAX_VALUE - 5)
            .recordRunProgress(Int.MAX_VALUE, comboStreak = 0, epochDay = 20002L)
        assertTrue(extreme.save.crowns >= 0)
        assertEquals(Int.MAX_VALUE, extreme.save.best)
        assertTrue(extreme.save.isLevelOpen(GameCatalog.LEVELS.last()))
    }

    @Test
    fun speedRushBiomesRotateFrostyToVolcanic() {
        assertEquals("Frosty", RushFeatures.rushBiomeForDistance(0f).label)
        assertEquals("Volcanic", RushFeatures.rushBiomeForDistance(RushFeatures.BIOME_BAND_METERS).label)
        assertEquals(
            RushFeatures.RUSH_BIOMES.size,
            RushFeatures.RUSH_BIOMES.map { RushFeatures.rushBiomeThemeIndex(
                RushFeatures.RUSH_BIOMES.indexOf(it) * RushFeatures.BIOME_BAND_METERS
            ) }.distinct().size
        )
        assertTrue(RushFeatures.SPEED_RUSH_MULTIPLIER > 1f)
    }
}
