package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FestivalThemeMappingTest {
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
