package com.example.data

import com.example.engine.PowerUpKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArmyverseCosmosCatalogTest {
    @Test
    fun generatesAllStableCosmosDimensions() {
        assertEquals(100, ArmyverseCosmosCatalog.GALAXY_COUNT)
        assertEquals(10_000, ArmyverseCosmosCatalog.WORLD_COUNT)
        assertEquals(1_000_000, ArmyverseCosmosCatalog.BLOODLINE_COUNT)
        assertEquals(400, ArmyverseCosmosCatalog.DISH_COUNT)
        assertEquals(100, ArmyverseCosmosCatalog.galaxy(100).id)
        assertEquals(10_000, ArmyverseCosmosCatalog.world(10_000).id)
        assertEquals(1_000_000, ArmyverseCosmosCatalog.bloodline(1_000_000).id)
        assertEquals(400, ArmyverseCosmosCatalog.dish(400).id)
    }

    @Test
    fun appendsTenThousandPlayableLevelsWithoutReindexingTheCampaign() {
        val originalCount = GameCatalog.LEVELS.size - ArmyverseCosmosCatalog.WORLD_COUNT
        val generated = ArmyverseCosmosCatalog.levels(GameCatalog.THEMES.size, originalCount)
        assertEquals(10_000, generated.size)
        assertEquals(originalCount, generated.first().index)
        assertEquals(originalCount + 9_999, generated.last().index)
        assertEquals(10_000, generated.map { it.id }.distinct().size)
        assertTrue(generated.first().goal > GameCatalog.LEVELS[originalCount - 1].goal)
        assertTrue(generated.zipWithNext().all { (a, b) -> a.goal < b.goal })
    }

    @Test
    fun allFourHundredDishesMapToRealGameplayPowerUps() {
        val dishes = (1..ArmyverseCosmosCatalog.DISH_COUNT).map(ArmyverseCosmosCatalog::dish)
        assertEquals(400, dishes.map { it.name }.distinct().size)
        assertTrue(dishes.all { it.durationSeconds >= 6f })
        assertTrue(dishes.all { it.effect in PowerUpKind.entries })
    }

    @Test
    fun bloodlinesHaveUniqueIDsAndReusableModelFamilies() {
        val first = ArmyverseCosmosCatalog.bloodline(1)
        val last = ArmyverseCosmosCatalog.bloodline(1_000_000)
        assertEquals(1, first.familyId)
        assertEquals(1_000_000, last.familyId)
        assertTrue(first.modelFamilyId in 1..300)
        assertTrue(last.modelFamilyId in 1..300)
        assertTrue(first.modelArchetype.isNotBlank())
    }
}
