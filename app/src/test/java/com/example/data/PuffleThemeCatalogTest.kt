package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PuffleThemeCatalogTest {
    @Test
    fun puffleNativeWorldsArePlayableThemesWithEightStagesEach() {
        assertEquals(221, GameCatalog.THEMES.size)
        assertEquals(1551 + ArmyverseCosmosCatalog.WORLD_COUNT, GameCatalog.LEVELS.size)
        assertEquals(719, GameCatalog.PUFFLE_FIRST_INDEX)
        assertEquals(832, GameCatalog.PUFFLE_LEVEL_COUNT)
        assertEquals(117, GameCatalog.PUFFLE_THEME_FIRST)
        assertEquals(104, GameCatalog.PUFFLE_THEME_COUNT)
        val puffle = GameCatalog.LEVELS.drop(GameCatalog.PUFFLE_FIRST_INDEX).take(GameCatalog.PUFFLE_LEVEL_COUNT)
        assertEquals(832, puffle.size)
        assertEquals(104, puffle.map { it.themeIndex }.distinct().size)
        puffle.forEachIndexed { offset, level ->
            assertEquals(719 + offset, level.index)
            assertEquals("lv${720 + offset}", level.id)
            assertTrue(GameCatalog.isPuffleLevel(level.index))
            assertTrue(GameCatalog.isPuffleTheme(level.themeIndex))
            assertTrue(GameCatalog.isPictureTheme(level.themeIndex))
            assertEquals(offset / 8, GameCatalog.puffleStyle(level.index))
            assertEquals(117 + offset / 8, level.themeIndex)
        }
        assertEquals("Spooky Wonderland", GameCatalog.THEMES[puffle.first().themeIndex].name)
        assertEquals("Waffle Cone Skyway", GameCatalog.THEMES[puffle.last().themeIndex].name)
        // The candy-alien finale keeps its old index, id and theme.
        assertEquals("lv719", GameCatalog.LEVELS[718].id)
        assertEquals(116, GameCatalog.LEVELS[718].themeIndex)
    }
}
