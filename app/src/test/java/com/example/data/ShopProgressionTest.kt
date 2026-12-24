package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopProgressionTest {
    @Test
    fun saveRecoveryPrefersValidPrimarySnapshot() {
        val primary = SaveData(best = 420, gems = 18)
        val backup = SaveData(best = 300, gems = 12)

        val decision = chooseSaveRecovery(primary, backup)

        assertEquals(primary, decision.data)
        assertFalse(decision.restoreBackup)
    }

    @Test
    fun saveRecoveryRestoresBackupWhenPrimaryIsInvalid() {
        val backup = SaveData(best = 275, crowns = 44, gems = 9)

        val decision = chooseSaveRecovery(primary = null, backup = backup)

        assertEquals(backup, decision.data)
        assertTrue(decision.restoreBackup)
    }

    @Test
    fun saveRecoveryUsesDefaultsOnlyWhenBothSnapshotsAreInvalid() {
        val decision = chooseSaveRecovery(primary = null, backup = null)

        assertEquals(SaveData(), decision.data)
        assertFalse(decision.restoreBackup)
    }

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
    fun dailyRewardClaimLocksForTheSameDayAndResetsAfterTheSeventhDay() {
        val seventhDayClaim = SaveData(dailyStreak = 7, lastClaimEpochDay = 100L)
        assertFalse(seventhDayClaim.canClaimDaily(100L))
        assertEquals(6, seventhDayClaim.nextDailyDayIndex(100L))
        assertTrue(seventhDayClaim.canClaimDaily(101L))
        assertEquals(0, seventhDayClaim.nextDailyDayIndex(101L))
    }

    @Test
    fun dailyRewardClaimGrantsDaySevenJackpotAndGoldSkinOnce() {
        val start = SaveData(
            gems = 10,
            crowns = 2,
            dailyStreak = 6,
            lastClaimEpochDay = 99L
        )

        val first = start.claimDailyReward(todayEpochDay = 100L)
        assertTrue(first.claimed)
        assertEquals(7, first.reward?.day)
        assertEquals("Grand Sugar Jackpot", first.reward?.title)
        assertEquals(1010, first.save.gems)
        assertEquals(32, first.save.crowns)
        assertTrue("gold" in first.save.skins)
        assertEquals(7, first.save.dailyStreak)
        assertEquals(100L, first.save.lastClaimEpochDay)

        val repeated = first.save.claimDailyReward(todayEpochDay = 100L)
        assertFalse(repeated.claimed)
        assertEquals(first.save, repeated.save)
    }

    @Test
    fun daySevenDailyRewardUnlocksTheCustomPrizeCharacter() {
        val prizeCharacter = CustomCharacterDef(
            id = "daily_prize",
            name = "Sugar Star",
            modelKind = CustomModelKind.PUFF_BASE,
            unlocked = false,
            asPrize = true
        )
        val start = SaveData(
            dailyStreak = 6,
            lastClaimEpochDay = 199L,
            customCharacters = listOf(prizeCharacter)
        )

        val result = start.claimDailyReward(todayEpochDay = 200L)

        assertTrue(result.claimed)
        assertEquals("Sugar Star", result.prizeCharacterName)
        assertTrue(result.save.customCharacters.single().unlocked)
        assertTrue("gold" in result.save.skins)
    }

    @Test
    fun missedDailyRewardResetsStreakToDayOne() {
        val start = SaveData(dailyStreak = 4, lastClaimEpochDay = 90L)

        val result = start.claimDailyReward(todayEpochDay = 92L)

        assertTrue(result.claimed)
        assertEquals(1, result.save.dailyStreak)
        assertEquals(0, result.reward?.day?.minus(1))
    }

    @Test
    fun invalidRunScoreNeverReducesCurrencyOrProgressRecords() {
        val start = SaveData(
            best = 250,
            crowns = 40,
            bestStreak = 12,
            levelBest = mapOf(GameCatalog.LEVELS.first().id to 250)
        )
        val result = start.recordRunProgress(finalScore = -20, comboStreak = -3)
        assertEquals(250, result.save.best)
        assertEquals(40, result.save.crowns)
        assertEquals(12, result.save.bestStreak)
        assertEquals(250, result.save.levelBest[GameCatalog.LEVELS.first().id])
        assertEquals(null, result.newlyUnlockedLevel)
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
    @Test
    fun shopPurchasesDeductOnceAcrossEveryCategoryAndEquipImmediately() {
        val categories = listOf(
            ShopCategory.SKIN to "cotton",
            ShopCategory.TRAIL to "sprinkle",
            ShopCategory.SKY to "sunset",
            ShopCategory.COIN to "heart",
            ShopCategory.GEM to "diamond",
            ShopCategory.PET to "pet_bunny"
        )
        categories.forEach { (category, id) ->
            val start = SaveData(gems = 100)
            val first = start.purchaseShopItem(category, id, 17)
            assertTrue("$category should purchase", first.success)
            assertTrue("$category should report a purchase", first.purchased)
            assertEquals("$category should charge exactly once", 83, first.save.gems)

            val equippedAgain = first.save.purchaseShopItem(category, id, 17)
            assertTrue("$category should allow re-equipping", equippedAgain.success)
            assertFalse("$category should not repurchase an owned item", equippedAgain.purchased)
            assertEquals("$category should not charge twice", 83, equippedAgain.save.gems)

            when (category) {
                ShopCategory.SKIN -> assertEquals(id, equippedAgain.save.skin)
                ShopCategory.TRAIL -> assertEquals(id, equippedAgain.save.trail)
                ShopCategory.SKY -> assertEquals(id, equippedAgain.save.sky)
                ShopCategory.COIN -> assertEquals(id, equippedAgain.save.coin)
                ShopCategory.GEM -> assertEquals(id, equippedAgain.save.gem)
                ShopCategory.PET -> assertEquals(id, equippedAgain.save.pet)
            }
        }
    }

    @Test
    fun unknownCatalogIdsCannotChargeGemsOrEquipItems() {
        val start = SaveData(gems = 500)
        ShopCategory.entries.forEach { category ->
            val result = start.purchaseShopItem(category, "not_a_catalog_item", 1)
            assertFalse("$category should reject an unknown item", result.success)
            assertFalse("$category should not report a purchase", result.purchased)
            assertEquals("$category should preserve the full save", start, result.save)
        }
    }

    @Test
    fun insufficientGemsDoNotChangeCurrencyOwnershipOrEquippedItem() {
        val start = SaveData(gems = 4, skin = "puff", trail = "none", sky = "pastel", coin = "star", gem = "spark")
        val categories = listOf(
            ShopCategory.SKIN,
            ShopCategory.TRAIL,
            ShopCategory.SKY,
            ShopCategory.COIN,
            ShopCategory.GEM
        )
        categories.forEachIndexed { index, category ->
            val result = start.purchaseShopItem(category, listOf("galaxy", "sprinkle", "sunset", "heart", "diamond")[index], 5)
            assertFalse("$category should reject an unaffordable purchase", result.success)
            assertFalse("$category should not report a purchase", result.purchased)
            assertEquals("$category should preserve the original save", start, result.save)
        }
    }

    @Test
    fun ownedItemsCanBeEquippedWithoutChargingAgain() {
        val start = SaveData(
            gems = 23,
            skins = listOf("puff", "cotton"),
            trails = listOf("none", "sprinkle"),
            world = listOf("sky:sunset", "coin:heart", "gem:diamond")
        )
        val items = listOf(
            ShopCategory.SKIN to "cotton",
            ShopCategory.TRAIL to "sprinkle",
            ShopCategory.SKY to "sunset",
            ShopCategory.COIN to "heart",
            ShopCategory.GEM to "diamond"
        )
        items.forEach { (category, id) ->
            val result = start.purchaseShopItem(category, id, 999)
            assertTrue("$category owned item should equip", result.success)
            assertFalse("$category owned item should not be charged", result.purchased)
            assertEquals(23, result.save.gems)
        }
    }


    @Test
    fun completedRunUpdatesLifetimeAndPerLevelRecordsTogether() {
        val first = GameCatalog.LEVELS.first()
        val start = SaveData(level = first.id, best = 25, crowns = 7, bestStreak = 4)
        val result = start.recordRunProgress(finalScore = 137, comboStreak = 9)

        assertEquals(137, result.save.best)
        assertEquals(20, result.save.crowns)
        assertEquals(137, result.save.levelBest[first.id])
        assertEquals(9, result.save.bestStreak)
        assertEquals(result.newlyUnlockedLevel?.id ?: first.id, result.save.level)
    }

    @Test
    fun replayingEarlierLevelNeverReducesUnlockedProgressOrRecords() {
        val later = GameCatalog.LEVELS.last()
        val earlier = GameCatalog.LEVELS.first()
        val start = SaveData(
            level = earlier.id,
            best = later.goal,
            levelBest = mapOf(earlier.id to 300, later.id to later.goal),
            crowns = 50,
            bestStreak = 12
        )
        val result = start.recordRunProgress(finalScore = 80, comboStreak = 3)

        assertEquals(later.goal, result.save.best)
        assertEquals(300, result.save.levelBest[earlier.id])
        assertEquals(later.goal, result.save.levelBest[later.id])
        assertEquals(12, result.save.bestStreak)
        assertEquals(earlier.id, result.save.level)
        assertTrue(result.save.isLevelOpen(later))
        assertEquals(null, result.newlyUnlockedLevel)
    }

    @Test
    fun oneRunCanUnlockMultipleLevelsAndSelectsHighestNewLevel() {
        val levels = GameCatalog.LEVELS
        val start = SaveData(level = levels.first().id, best = levels.first().goal)
        val target = levels[minOf(4, levels.lastIndex)]
        val result = start.recordRunProgress(finalScore = target.goal, comboStreak = 0)

        assertEquals(target.id, result.newlyUnlockedLevel?.id)
        assertEquals(target.id, result.save.level)
        levels.filter { it.goal <= target.goal }.forEach { level ->
            assertTrue("Level ${level.id} should remain unlocked", result.save.isLevelOpen(level))
        }
    }

    @Test
    fun invalidShopTransactionsLeaveSaveUntouched() {
        val start = SaveData(gems = 20)
        assertEquals(start, start.purchaseShopItem(ShopCategory.SKIN, "", 5).save)
        assertFalse(start.purchaseShopItem(ShopCategory.SKIN, "bad_price", -1).success)
        assertEquals(start, start.purchaseShopItem(ShopCategory.SKIN, "bad_price", -1).save)
    }

    @Test
    fun formerGenericKingdomBlockContainsThirtyTwoNamedThemedLevels() {
        val first = GameCatalog.KINGDOM_FIRST_INDEX
        val kingdom = GameCatalog.LEVELS.subList(first, first + GameCatalog.KINGDOM_LEVEL_COUNT)

        assertEquals(32, kingdom.size)
        assertEquals(32, kingdom.map { it.name }.distinct().size)
        assertTrue(kingdom.none { it.name.startsWith("Candy Kingdom") })

        val themeGroups = kingdom.chunked(4).map { group -> group.map { it.themeIndex }.distinct() }
        assertEquals(8, themeGroups.size)
        assertTrue(themeGroups.all { it.size == 1 })
        assertEquals(8, themeGroups.map { it.single() }.distinct().size)
    }

}
