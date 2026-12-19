package com.example.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HudLayoutTest {
    @Test
    fun compactHudIsUsedOnNarrowAndShortViewports() {
        assertTrue(compactHudForViewport(widthDp = 379f, heightDp = 800f, fontScale = 1f))
        assertTrue(compactHudForViewport(widthDp = 420f, heightDp = 619f, fontScale = 1f))
        assertFalse(compactHudForViewport(widthDp = 420f, heightDp = 800f, fontScale = 1f))
    }

    @Test
    fun compactHudIsUsedWhenSystemFontScaleIsEnlarged() {
        assertTrue(compactHudForViewport(widthDp = 420f, heightDp = 800f, fontScale = 1.2f))
        assertTrue(compactHudForViewport(widthDp = 600f, heightDp = 900f, fontScale = 1.5f))
        assertFalse(compactHudForViewport(widthDp = 600f, heightDp = 900f, fontScale = 1.1f))
    }
}
