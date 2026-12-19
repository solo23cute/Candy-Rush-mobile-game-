package com.example.ui

/**
 * Keeps the gameplay HUD in its compact arrangement on narrow/short screens and when
 * the user's Android font scale is enlarged for readability.
 */
internal fun compactHudForViewport(widthDp: Float, heightDp: Float, fontScale: Float): Boolean =
    widthDp < 380f || heightDp < 620f || fontScale >= 1.2f
