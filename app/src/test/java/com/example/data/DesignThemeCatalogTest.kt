package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignThemeCatalogTest {
    @Test
    fun designPictureWorldsArePlayableThemesWithTwoStagesEach() {
        assertEquals(97, GameCatalog.THEMES.size)
        assertEquals(671, GameCatalog.LEVELS.size)
        assertEquals(647, GameCatalog.DESIGN_FIRST_INDEX)
        assertEquals(24, GameCatalog.DESIGN_LEVEL_COUNT)
        val design = GameCatalog.LEVELS.drop(GameCatalog.DESIGN_FIRST_INDEX)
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
