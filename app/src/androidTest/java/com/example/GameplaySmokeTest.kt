package com.example

import android.os.Environment
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.example.data.SaveRepository
import kotlinx.coroutines.runBlocking
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameplaySmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun saveRepositoryPersistsAndRestoresCurrency() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        runBlocking {
            val repository = SaveRepository(target)
            val original = repository.load()
            val marker = original.copy(gems = original.gems + 1, crowns = original.crowns + 1)
            repository.save(marker)
            val reloaded = repository.load()
            assertEquals(marker.gems, reloaded.gems)
            assertEquals(marker.crowns, reloaded.crowns)
            repository.save(original)
            val restored = repository.load()
            assertEquals(original.gems, restored.gems)
            assertEquals(original.crowns, restored.crowns)
        }
    }

    @Test
    fun launchesStartsRunPausesAndResumes() {
        // Query Compose's semantics tree directly. UiAutomator's external
        // accessibility snapshot can omit custom Compose Surface semantics,
        // even while the button is visibly rendered and clickable.
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithTag("start_game_button")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("start_game_button")
            .assertExists()
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithTag("pause_button")
            .assertExists()
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithText("Paused").assertExists()
        composeRule.onNodeWithText("Resume").assertExists().performClick()

        composeRule.onNodeWithTag("pause_button")
            .assertExists()
            .assertIsDisplayed()
    }

    @Test
    fun capturesMenuGameplayAndPausedScreenshotsForVisualReview() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val target = instrumentation.targetContext
        val screenshotDir = File(
            target.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
            "candy-rush-review"
        ).apply { mkdirs() }
        val device = UiDevice.getInstance(instrumentation)

        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithTag("start_game_button")
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue("Menu screenshot should be saved", device.takeScreenshot(File(screenshotDir, "01-menu.png")))

        composeRule.onNodeWithTag("start_game_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithTag("pause_button")
                .fetchSemanticsNodes().isNotEmpty()
        }
        Thread.sleep(1_200)
        assertTrue("Gameplay screenshot should be saved", device.takeScreenshot(File(screenshotDir, "02-gameplay.png")))

        composeRule.onNodeWithTag("pause_button").performClick()
        composeRule.onNodeWithText("Paused").assertExists()
        assertTrue("Paused screenshot should be saved", device.takeScreenshot(File(screenshotDir, "03-paused.png")))
    }

}
