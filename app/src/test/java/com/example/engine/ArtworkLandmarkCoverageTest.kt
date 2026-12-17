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
    fun accentLandmarksDoNotLeakIntoOtherThemeRanges() {
        assertNull(newSetAccentKind(52))
        assertNull(newSetAccentKind(81))
        assertNull(newSetAccentKind(-1))
    }
}
