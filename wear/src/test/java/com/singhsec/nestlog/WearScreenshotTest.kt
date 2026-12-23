package com.singhsec.nestlog

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w192dp-h192dp-xxhdpi", sdk = [35])
class WearScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test fun watchHome() {
        val now = System.currentTimeMillis()
        val state = WearCache.State(
            childName = "Maya",
            lastFeedMs = now - 95 * 60_000L,
            lastDiaperMs = now - 40 * 60_000L,
            sleepingSinceMs = 0,
            pro = true
        )
        composeRule.setContent { WearApp(initialState = state) }
        composeRule.onRoot().captureRoboImage(
            file = File("build/outputs/roborazzi/01-watch-home.png")
        )
    }

    @Test fun watchSleeping() {
        val now = System.currentTimeMillis()
        val state = WearCache.State(
            childName = "Maya",
            lastFeedMs = now - 150 * 60_000L,
            lastDiaperMs = now - 170 * 60_000L,
            sleepingSinceMs = now - 55 * 60_000L,
            pro = false
        )
        composeRule.setContent { WearApp(initialState = state) }
        composeRule.onRoot().captureRoboImage(
            file = File("build/outputs/roborazzi/02-watch-sleeping.png")
        )
    }
}
