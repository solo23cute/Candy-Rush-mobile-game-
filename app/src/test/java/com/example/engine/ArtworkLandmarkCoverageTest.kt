package com.example.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ArtworkLandmarkCoverageTest {
    @Test
    fun everyLaterIllustratedWorldHasItsOwnAccentLandmark() {
        val accents = (53..80).map { themeIndex ->
            newSetAccentKind(themeIndex).also {
                assertNotNull("Theme $themeIndex needs a signature 3D accent", it)
            }
        }
        assertEquals(28, accents.size)
    }

    @Test
    fun everyOriginalWorldHasAThemeSpecificThreeDimensionalLandmark() {
        val accents = (0..52).map { themeIndex ->
            classicThemeAccentKind(themeIndex).also {
                assertNotNull("Original theme $themeIndex needs a signature 3D landmark", it)
            }
        }
        assertEquals(53, accents.size)
    }

    @Test
    fun everyLevelCanUseTheNewSharedThreeDimensionalLandmarkSet() {
        val newLandmarks = setOf(
            SceneryKind.PRISM_CRYSTAL_TOWER,
            SceneryKind.GUMMY_GEAR_ORBIT,
            SceneryKind.RAINBOW_FOUNTAIN
        )
        assertEquals(3, newLandmarks.size)
        assertEquals(true, SceneryKind.values().toSet().containsAll(newLandmarks))
    }

    @Test
    fun newTraversalMechanicsAreAvailableAlongsideClassicBoosters() {
        val expected = setOf(
            BoosterKind.PAD,
            BoosterKind.RAMP,
            BoosterKind.BOUNCY,
            BoosterKind.SUGAR_RAIL,
            BoosterKind.SPRING_COIL
        )
        assertEquals(expected, BoosterKind.values().toSet())
    }

    @Test
    fun accentLandmarksDoNotLeakIntoOtherThemeRanges() {
        assertNull(newSetAccentKind(52))
        assertNull(newSetAccentKind(81))
        assertNull(newSetAccentKind(-1))
    }
}
