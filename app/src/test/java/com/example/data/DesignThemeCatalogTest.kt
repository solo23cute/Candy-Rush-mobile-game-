package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignThemeCatalogTest {
    @Test
    fun designPictureWorldsArePlayableThemesWithTwoStagesEach() {
        assertEquals(109, GameCatalog.THEMES.size)
        assertEquals(695, GameCatalog.LEVELS.size)
        assertEquals(647, GameCatalog.DESIGN_FIRST_INDEX)
        assertEquals(24, GameCatalog.DESIGN_LEVEL_COUNT)
        val design = GameCatalog.LEVELS.drop(GameCatalog.DESIGN_FIRST_INDEX).take(GameCatalog.DESIGN_LEVEL_COUNT)
        assertEquals(24, design.size)
        assertEquals(12, design.map { it.themeIndex }.distinct().size)
        design.forEachIndexed { offset, level ->
            assertEquals(647 + offset, level.index)
            assertTrue(GameCatalog.isDesignLevel(level.index))
            assertTrue(GameCatalog.isPictureTheme(level.themeIndex))
            assertEquals(offset / 2, GameCatalog.designStyle(level.index))
        }
        assertEquals(
            listOf(
                "Marigold Festival", "Lantern Festival", "Ice Castle", "Toy Workshop",
                "Holiday Train Station", "Storybook Sky Library", "Bamboo Forest",
                "Desert Oasis", "Autumn Maple Forest", "Pirate Cove", "Snowy Hills",
                "Neon City Night"
            ),
            design.filterIndexed { i, _ -> i % 2 == 0 }.map { GameCatalog.THEMES[it.themeIndex].name }
        )
    }

    @Test
    fun namedStagesUseTheirDesignWorldInsideTheLevel() {
        fun themeOf(name: String) =
            GameCatalog.THEMES[GameCatalog.LEVELS.first { it.name == name }.themeIndex].name
        assertEquals("Holiday Train Station", themeOf("North Pole Express"))
        assertEquals("Toy Workshop", themeOf("Santa's Toy Workshop"))
        assertEquals("Ice Castle", themeOf("Frost Castle Run"))
        assertEquals("Lantern Festival", themeOf("Lantern Festival Boulevard"))
        assertEquals("Marigold Festival", themeOf("Marigold Sugar Fiesta"))
        assertEquals("Toy Workshop", themeOf("Toy Box Mayhem"))
        assertEquals("Storybook Sky Library", themeOf("Library of Lost Sweets"))
        assertEquals("Storybook Sky Library", themeOf("Fairy Tale Storybook"))
        assertEquals("Neon City Night", themeOf("Neon Arcade City"))
        assertEquals("Desert Oasis", themeOf("Desert Treasure Run"))
    }
}

class FoodThemeCatalogTest {
    @Test
    fun foodCandyWorldsArePlayableThemesWithTwoStagesEach() {
        assertEquals(671, GameCatalog.FOOD_FIRST_INDEX)
        assertEquals(24, GameCatalog.FOOD_LEVEL_COUNT)
        val food = GameCatalog.LEVELS.drop(GameCatalog.FOOD_FIRST_INDEX)
        assertEquals(24, food.size)
        assertEquals(12, food.map { it.themeIndex }.distinct().size)
        food.forEachIndexed { offset, level ->
            assertEquals(671 + offset, level.index)
            assertTrue(GameCatalog.isFoodLevel(level.index))
            assertTrue(GameCatalog.isPictureTheme(level.themeIndex))
            assertEquals(offset / 2, GameCatalog.foodStyle(level.index))
        }
        assertEquals(
            listOf(
                "Pizza Party", "Sushi Roll", "Taco Fiesta", "Popcorn Movie Night",
                "Bubble Gum Pop", "Sour Candy Splash", "Rock Candy Crystal",
                "Jellybean Falls", "Lollipop Lane", "Caramel River", "Pretzel Twist",
                "Honeycomb Hive"
            ),
            food.filterIndexed { i, _ -> i % 2 == 0 }.map { GameCatalog.THEMES[it.themeIndex].name }
        )
        assertEquals("Golden Honeycomb Garden", GameCatalog.LEVELS.last().name)
    }
}

class PetCatalogTest {
    @Test
    fun petsAreDistinctModelsWithAbilitiesAndFreeStarter() {
        assertEquals(8, GameCatalog.PETS.size)
        assertEquals(8, GameCatalog.PETS.map { it.id }.distinct().size)
        assertEquals(8, GameCatalog.PETS.map { it.modelAsset }.distinct().size)
        assertEquals(0, GameCatalog.PETS.first().price)
        assertTrue(GameCatalog.PETS.all { it.abilityLabel.isNotBlank() })
        assertEquals(GameCatalog.PETS.first(), GameCatalog.petById("missing"))
    }
}
