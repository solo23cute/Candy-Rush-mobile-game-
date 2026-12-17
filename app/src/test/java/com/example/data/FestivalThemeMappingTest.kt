package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FestivalThemeMappingTest {
    @Test
    fun everyLaterIllustratedThemeUsesPictureRendering() {
        for (themeIndex in GameCatalog.NEW_SETS_THEME_FIRST..80) {
            assertTrue(
                "Theme index $themeIndex should use picture-theme rendering",
                GameCatalog.isPictureTheme(themeIndex)
            )
        }
    }

    @Test
    fun artworkLedNightWorldsKeepTheirNightLighting() {
        val nightThemes = listOf(58, 64, 65, 66, 72, 74, 78, 79, 80)
        for (themeIndex in nightThemes) {
            assertTrue(
                "Theme index $themeIndex should keep its fixed night lighting",
                GameCatalog.isFixedNightTheme(themeIndex)
            )
        }
    }

    @Test
    fun eachNewStageUsesItsMatchingBiomeTheme() {
        val actual = GameCatalog.LEVELS
            .drop(GameCatalog.FESTIVAL_FIRST_INDEX)
            .take(GameCatalog.FESTIVAL_LEVEL_COUNT)
            .map { GameCatalog.THEMES[it.themeIndex].name }

        assertEquals(
            listOf(
                "Ringed Galaxy Planets",
                "Lava Caverns",
                "Donut Factory",
                "Cupcake Chick Cottage",
                "Berry Swirl Sunset",
                "Crystal Kingdom",
                "Sugar Metropolis",
                "Moonlit Graveyard",
                "Marshmallow Meltdown",
                "Rainbow Arch Clouds",
                "Rainbow Candy Parade",
                "Gummy Bear Parade",
                "Neon Candy Arcade",
                "Sunken Pearl Palace",
                "Ringed Galaxy Planets",
                "Sakura Shrine Bridge",
                "Golden Dragon Palace",
                "Violet Crystal Cavern",
                "Carnival Pier",
                "Celestial Guardian Temple",
                "Golden Dragon Gate",
                "Cotton Candy Carnival"
            ),
            actual
        )
    }
}
