package com.singhsec.nestlog

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the real Wear activity via Robolectric (the compose test rule's
 * instrumentation does not start under the watch manifest), seeded through
 * the same cache the phone state sync writes.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w192dp-h192dp-xxhdpi", sdk = [35])
class WearScreenshotTest {

    @Before
    fun warmUp() {
        // First activity launch in the process renders blank under
        // Robolectric; burn it here so captures show real content.
        val controller = Robolectric.buildActivity(WearMainActivity::class.java).setup()
        shadowOf(Looper.getMainLooper()).idle()
        controller.pause().stop().destroy()
    }

    private fun capture(name: String, sleeping: Boolean, pro: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = System.currentTimeMillis()
        WearCache.write(
            context = context,
            childName = "Maya",
            lastFeedMs = now - 95 * 60_000L,
            lastDiaperMs = now - 40 * 60_000L,
            sleepingSinceMs = if (sleeping) now - 55 * 60_000L else 0L,
            pro = pro
        )
        val controller = Robolectric.buildActivity(WearMainActivity::class.java).setup()
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(400)
        shadowOf(Looper.getMainLooper()).idle()
        controller.get().window.decorView.captureRoboImage(
            file = File("build/outputs/roborazzi/$name.png")
        )
        controller.pause().stop().destroy()
    }

    @Test fun watchHome() = capture("01-watch-home", sleeping = false, pro = true)

    @Test fun watchSleeping() = capture("02-watch-sleeping", sleeping = true, pro = false)
}
