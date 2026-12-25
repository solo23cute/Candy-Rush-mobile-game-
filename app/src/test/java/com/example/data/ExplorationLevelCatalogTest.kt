package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExplorationLevelCatalogTest {
    @Test
    fun newWorldsAppendWithoutReindexingExistingStages() {
        assertEquals(1551, GameCatalog.LEVELS.size)
        assertEquals(617, GameCatalog.LEVELS[617].index)
        assertEquals("Marigold Sugar Fiesta", GameCatalog.LEVELS[617].name)
        assertEquals(GameCatalog.EXPLORATION_FIRST_INDEX, 618)
        assertEquals(GameCatalog.EXPLORATION_LEVEL_COUNT, 5)
        assertEquals(629, GameCatalog.EXPANSION_FIRST_INDEX)
        assertEquals(18, GameCatalog.EXPANSION_LEVEL_COUNT)
        assertEquals("Prism Pop Boulevard", GameCatalog.LEVELS[629].name)
        assertEquals("Grand Sugar Prism Finale", GameCatalog.LEVELS[646].name)
        assertEquals("Neon Rooftop Rush", GameCatalog.LEVELS[670].name)
        assertEquals("Golden Honeycomb Garden", GameCatalog.LEVELS[694].name)
        assertEquals("Rainbow UFO Finale", GameCatalog.LEVELS.last().name)
        assertEquals(18, GameCatalog.LEVELS.drop(GameCatalog.EXPANSION_FIRST_INDEX)
            .take(GameCatalog.EXPANSION_LEVEL_COUNT)
            .map { it.themeIndex }.distinct().size)
    }

    @Test
    fun weatherWorldsRotateDailyAndKeepTheirOwnWeatherIdentity() {
        val expected = listOf(
            CandyWeather.RAIN, CandyWeather.SNOW, CandyWeather.THUNDER,
            CandyWeather.WIND, CandyWeather.SANDSTORM, CandyWeather.METEOR
        )
        assertEquals(6, GameCatalog.WEATHER_LEVEL_COUNT)
        val weatherThemes = listOf(63, 66, 75, 64, 62, 80)
        expected.forEachIndexed { offset, weather ->
            val index = GameCatalog.WEATHER_LEVEL_FIRST_INDEX + offset
            assertEquals(weather, GameCatalog.weatherForLevel(index))
            assertEquals(index, GameCatalog.dailyWeatherLevelIndex(offset))
            assertEquals(weatherThemes[offset], GameCatalog.LEVELS[index].themeIndex)
            assertTrue(GameCatalog.isPictureTheme(GameCatalog.LEVELS[index].themeIndex))
        }
        assertEquals(6, (0 until 6).map { GameCatalog.dailyWeatherLevelIndex(it) }.distinct().size)
        assertEquals(
            GameCatalog.dailyWeatherLevelIndex(2),
            GameCatalog.dailyWeatherLevelIndex(2 + GameCatalog.WEATHER_LEVEL_COUNT)
        )
        assertEquals(
            GameCatalog.WEATHER_LEVEL_FIRST_INDEX + 2,
            GameCatalog.dailyWeatherChallengeLevel(2).index
        )
        assertEquals(CandyWeather.CLEAR, GameCatalog.weatherForLevel(0))
    }

    @Test
    fun explorationLevelsUseTheirOwnDistinctWorldThemes() {
        val expected = listOf(
            "Coral Reef Secret Tides" to 62,
            "Jungle Temple Switchbacks" to 63,
            "Starlit Skyway Loops" to 64,
            "Amethyst Crystal Labyrinth" to 65,
            "Frozen Aurora Bridge Run" to 66
        )
        expected.forEachIndexed { offset, (name, theme) ->
            val index = GameCatalog.EXPLORATION_FIRST_INDEX + offset
            val level = GameCatalog.LEVELS[index]
            assertEquals(index, level.index)
            assertEquals(name, level.name)
            assertEquals(theme, level.themeIndex)
            assertTrue(GameCatalog.isExplorationLevel(index))
            assertTrue(GameCatalog.isPictureTheme(theme))
        }
    }
}
