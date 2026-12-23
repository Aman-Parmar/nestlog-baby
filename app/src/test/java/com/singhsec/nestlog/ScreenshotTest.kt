package com.singhsec.nestlog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onNode
import androidx.compose.ui.test.performScrollToIndex
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.data.ThemeMode
import com.singhsec.nestlog.ui.Actions
import com.singhsec.nestlog.ui.ChartsScreen
import com.singhsec.nestlog.ui.ChildHeader
import com.singhsec.nestlog.ui.Demo
import com.singhsec.nestlog.ui.GrowthScreen
import com.singhsec.nestlog.ui.MoreScreen
import com.singhsec.nestlog.ui.NesthavenTheme
import com.singhsec.nestlog.ui.OnboardingScreen
import com.singhsec.nestlog.ui.PaywallScreen
import com.singhsec.nestlog.ui.PrivacyTrustScreen
import com.singhsec.nestlog.ui.WidgetShowcaseScreen
import com.singhsec.nestlog.ui.TimelineScreen
import com.singhsec.nestlog.ui.TodayScreen
import com.singhsec.nestlog.ui.UiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h731dp-xxhdpi", sdk = [35]) // 9:16 Play format
class ScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun capture(
        name: String,
        beforeCapture: () -> Unit = {},
        content: @Composable () -> Unit
    ) {
        composeRule.setContent { content() }
        beforeCapture()
        composeRule.onRoot().captureRoboImage(
            file = File("build/outputs/roborazzi/$name.png"),
            roborazziOptions = RoborazziOptions(
                recordOptions = RoborazziOptions.RecordOptions(resizeScale = 1.0)
            )
        )
    }

    @Composable
    private fun Screen(state: UiState, body: @Composable () -> Unit) {
        NesthavenTheme(state.settings.themeMode) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(Modifier.fillMaxSize()) {
                    ChildHeader(state, Actions())
                    body()
                }
            }
        }
    }

    @Test fun onboarding() {
        val state = Demo.state(pro = false).copy(
            children = emptyList(), selectedChild = null,
            settings = Demo.state().settings.copy(themeMode = ThemeMode.LIGHT)
        )
        capture("01-onboarding") {
            NesthavenTheme(ThemeMode.LIGHT) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) { OnboardingScreen(state, Actions()) }
            }
        }
    }

    @Test fun today() {
        val state = Demo.state(pro = true)
        capture("02-today") { Screen(state) { TodayScreen(state, Actions(), nowMs = Demo.nowMs()) } }
    }

    @Test fun todayLogging() {
        // Dock in use: a feed timer running, one thumb from done.
        val base = Demo.state(pro = true)
        val now = Demo.nowMs()
        val running = EntryData(
            id = 9999, childId = 1, type = EntryType.BREAST,
            startMs = now - 12 * 60_000L, endMs = null,
            side = "L", leftMs = 12 * 60_000L, source = "phone"
        )
        val state = base.copy(entries = base.entries + running)
        capture("09-today-logging") {
            Screen(state) { TodayScreen(state, Actions(), nowMs = now) }
        }
    }

    // Dock close-up for Play screenshot 02: narrower viewport renders
    // the running timer + one-thumb dock bigger, still 9:16.
    @Config(qualifiers = "w300dp-h533dp-xxhdpi", sdk = [35])
    @Test fun dockCloseup() {
        val base = Demo.state(pro = true)
        val now = Demo.nowMs()
        val running = EntryData(
            id = 9999, childId = 1, type = EntryType.BREAST,
            startMs = now - 12 * 60_000L, endMs = null,
            side = "L", leftMs = 12 * 60_000L, source = "phone"
        )
        val state = base.copy(entries = base.entries + running)
        capture(
            "13-dock-closeup",
            beforeCapture = {
                // hero, rhythm, then the running-timer banner above the dock
                composeRule.onNode(hasScrollAction()).performScrollToIndex(2)
            }
        ) {
            Screen(state) { TodayScreen(state, Actions(), nowMs = now) }
        }
    }

    @Test fun timeline() {
        val state = Demo.state(pro = true)
        capture("03-timeline") { Screen(state) { TimelineScreen(state, Actions(), nowMs = Demo.nowMs(), initialDayOffset = 1L) } }
    }

    @Test fun charts() {
        val state = Demo.state(pro = true)
        capture("04-charts") { Screen(state) { ChartsScreen(state, Actions(), nowMs = Demo.nowMs()) } }
    }

    @Test fun growth() {
        val state = Demo.state(pro = true)
        capture("05-growth-milestones") { Screen(state) { GrowthScreen(state, Actions()) } }
    }

    @Test fun paywall() {
        val state = Demo.state(pro = false)
        capture("06-paywall") { Screen(state) { PaywallScreen(state, Actions()) } }
    }

    @Test fun settings() {
        val state = Demo.state(pro = true)
        capture("07-settings-data") { Screen(state) { MoreScreen(state, Actions()) } }
    }

    @Test fun widget() {
        val state = Demo.state(pro = true)
        capture("10-widget") {
            NesthavenTheme(ThemeMode.LIGHT) {
                Surface(modifier = Modifier.fillMaxSize()) { WidgetShowcaseScreen(state) }
            }
        }
    }

    @Test fun privacy() {
        val state = Demo.state(pro = true)
        capture("11-privacy") { Screen(state) { PrivacyTrustScreen(state, Actions()) } }
    }

    @Test fun todayLargeText() {
        val state = Demo.state(pro = true)
        capture("12-today-large-text") {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 1.3f)
            ) {
                Screen(state) { TodayScreen(state, Actions(), nowMs = Demo.nowMs()) }
            }
        }
    }

    @Test fun todayDark() {
        val state = Demo.state(pro = true, dark = true)
        capture("08-today-dark") { Screen(state) { TodayScreen(state, Actions(), nowMs = Demo.nowMs()) } }
    }
}
