package com.example.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CandyMusicLoopTest {
    @Test
    fun synthesizedLoopFadesBothEdgesToSilenceWithoutChangingTheMiddle() {
        val source = ShortArray(2_000) { 12_000 }
        val faded = fadeMusicLoopEdges(source, sampleRate = 1_000, fadeMs = 100)

        assertEquals(0, faded.first().toInt())
        assertEquals(0, faded.last().toInt())
        assertEquals(source[500], faded[500])
        assertEquals(source[1_500], faded[1_500])
        assertNotEquals(source[50], faded[50])
        assertNotEquals(source[source.lastIndex - 50], faded[source.lastIndex - 50])
    }

    @Test
    fun emptyAndShortLoopsAreHandledSafely() {
        assertEquals(0, fadeMusicLoopEdges(shortArrayOf(), 22_050).size)
        val tiny = shortArrayOf(1, 2, 3)
        assertEquals(tiny.toList(), fadeMusicLoopEdges(tiny, 22_050).toList())
    }
}
