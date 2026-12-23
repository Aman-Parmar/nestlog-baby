package com.singhsec.nestlog

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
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

    private fun capture(name: String, sleeping: Boolean, pro: Boolean) {
        val now = System.currentTimeMillis()
        val state = WearCache.State(
            childName = "Maya",
            lastFeedMs = now - 95 * 60_000L,
            lastDiaperMs = now - 40 * 60_000L,
            sleepingSinceMs = if (sleeping) now - 55 * 60_000L else 0L,
            breastRunningSinceMs = 0L,
            pro = pro
        )
        composeRule.setContent { WearApp(initialState = state, initialCenterItemIndex = if (sleeping) 6 else 0) }
        composeRule.onRoot().captureRoboImage(
            file = File("build/outputs/roborazzi/$name.png"),
            roborazziOptions = RoborazziOptions(
                recordOptions = RoborazziOptions.RecordOptions(resizeScale = 1.0)
            )
        )
    }

    @Test fun watchHome() = capture("01-watch-home", sleeping = false, pro = true)

    @Test fun watchSleeping() = capture("02-watch-sleeping", sleeping = true, pro = false)
}
