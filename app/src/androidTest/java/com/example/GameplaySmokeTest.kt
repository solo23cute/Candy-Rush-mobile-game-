package com.example

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.example.data.SaveRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameplaySmokeTest {
    @Test
    fun launchesStartsRunPausesAndResumesAndKeepsSaveData() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val target = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)

        // Exercise the real DataStore save path on the emulator and restore the
        // original snapshot so the smoke test does not leave test currency behind.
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

        val launchIntent = target.packageManager.getLaunchIntentForPackage(target.packageName)
            ?: throw AssertionError("Candy Rush launcher activity was not found")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        target.startActivity(launchIntent)

        assertTrue(
            "Start Game button did not appear",
            device.wait(Until.hasObject(By.text("START GAME")), 20_000)
        )
        device.findObject(By.text("START GAME")).click()

        assertTrue(
            "The gameplay HUD did not appear after starting a run",
            device.wait(Until.hasObject(By.desc("Pause game")), 20_000)
        )
        device.findObject(By.desc("Pause game")).click()

        assertTrue(
            "Pause overlay did not appear",
            device.wait(Until.hasObject(By.text("Paused")), 10_000)
        )
        assertTrue(
            "Resume action did not appear",
            device.wait(Until.hasObject(By.text("Resume")), 5_000)
        )
        device.findObject(By.text("Resume")).click()

        assertTrue(
            "Gameplay did not resume",
            device.wait(Until.hasObject(By.desc("Pause game")), 10_000)
        )
    }
}
