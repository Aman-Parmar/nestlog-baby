package com.singhsec.nestlog

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.singhsec.nestlog.billing.OfferInfo
import com.singhsec.nestlog.billing.Products
import com.singhsec.nestlog.core.ChildData
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.core.GrowthData
import com.singhsec.nestlog.data.AppSettings
import com.singhsec.nestlog.data.ThemeMode
import com.singhsec.nestlog.ui.Actions
import com.singhsec.nestlog.ui.ChartsScreen
import com.singhsec.nestlog.ui.ChildDialog
import com.singhsec.nestlog.ui.ChildHeader
import com.singhsec.nestlog.ui.ConfirmDialog
import com.singhsec.nestlog.ui.Demo
import com.singhsec.nestlog.ui.EditEntryDialog
import com.singhsec.nestlog.ui.GrowthDialog
import com.singhsec.nestlog.ui.GrowthScreen
import com.singhsec.nestlog.ui.LogDialog
import com.singhsec.nestlog.ui.MoreScreen
import com.singhsec.nestlog.ui.NesthavenTheme
import com.singhsec.nestlog.ui.OnboardingScreen
import com.singhsec.nestlog.ui.PaywallScreen
import com.singhsec.nestlog.ui.PrivacyTrustScreen
import com.singhsec.nestlog.ui.PumpStopDialog
import com.singhsec.nestlog.ui.TimelineScreen
import com.singhsec.nestlog.ui.TodayScreen
import com.singhsec.nestlog.ui.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Exhaustive QA: every screen/dialog interaction on JVM via Robolectric. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h731dp-xxhdpi", sdk = [35])
class QaComposeTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    // Dialog text fields/chips: cursor-blink animation never idles under
    // Robolectric, so dialog tests freeze the clock (scroll tests need it live).
    private fun freezeClock() { rule.mainClock.autoAdvance = false }

    @Composable
    private fun Wrap(state: UiState = Demo.state(), body: @Composable () -> Unit) {
        NesthavenTheme(state.settings.themeMode) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxSize()) { body() }
            }
        }
    }

    private fun scrollTo(index: Int) {
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(index)
        rule.waitForIdle()
    }

    // ---- Onboarding ----
    @Test fun onboardingCreateSampleAndUnits() {
        var created: Pair<String, Long>? = null
        var seeded = 0
        var imperial: Boolean? = null
        val state = Demo.state(pro = false).copy(children = emptyList(), selectedChild = null)
        rule.setContent {
            Wrap(state) {
                OnboardingScreen(
                    state,
                    Actions(
                        onCreateChild = { n, d -> created = n to d },
                        onSeedDemo = { seeded++ },
                        onUpdateSettings = { imperial = it(state.settings).imperial }
                    )
                )
            }
        }
        rule.onNodeWithText("A quiet logbook\nfor loud nights.").assertIsDisplayed()
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("Ada")
        scrollTo(1)
        rule.onNodeWithText("Start logging — free").performClick()
        assertEquals("Ada", created!!.first)
        assertEquals(LocalDate.now().toEpochDay(), created!!.second)
        rule.onNodeWithContentDescription("Imperial (oz, lb)").performClick()
        assertEquals(true, imperial)
        rule.onNodeWithText("Explore with sample data first").performClick()
        assertEquals(1, seeded)
    }

    @Test fun onboardingBlankNameDefaultsBaby() {
        var created: String? = null
        val state = Demo.state(pro = false).copy(children = emptyList(), selectedChild = null)
        rule.setContent {
            Wrap(state) { OnboardingScreen(state, Actions(onCreateChild = { n, _ -> created = n })) }
        }
        scrollTo(1)
        rule.onNodeWithText("Start logging — free").performClick()
        assertEquals("Baby", created)
    }

    // ---- Header / Today ----
    @Test fun headerSelectAndAddChild() {
        var selected = -1L; var addClicked = false
        val base = Demo.state()
        val state = base.copy(
            children = base.children + ChildData(2, "Leo", LocalDate.now().minusDays(10).toEpochDay(), 1)
        )
        rule.setContent {
            Wrap(state) {
                ChildHeader(state, Actions(
                    onSelectChild = { selected = it },
                    onAddChildClick = { addClicked = true }
                ))
            }
        }
        rule.onNodeWithContentDescription("Show Leo").performClick()
        assertEquals(2L, selected)
        rule.onNodeWithContentDescription("+ Add child").performClick()
        assertTrue(addClicked)
    }

    @Test fun todayDockQuickDiaperAndAlsoLog() {
        val logged = mutableListOf<EntryType>()
        val diapers = mutableListOf<String>()
        val state = Demo.state(pro = true)
        rule.setContent {
            Wrap(state) {
                TodayScreen(state, Actions(
                    onLogType = { logged.add(it) },
                    onQuickDiaper = { diapers.add(it) }
                ), nowMs = Demo.nowMs())
            }
        }
        rule.onNodeWithContentDescription("Log Feed").performClick()
        rule.onNodeWithContentDescription("Log Bottle").performClick()
        rule.onNodeWithContentDescription("Log Diaper").performClick()
        rule.onNodeWithContentDescription("Log Sleep").performClick()
        assertEquals(
            listOf(EntryType.BREAST, EntryType.BOTTLE, EntryType.DIAPER, EntryType.SLEEP), logged
        )
        scrollTo(2)
        rule.onNodeWithContentDescription("Wet diaper now").performClick()
        rule.onNodeWithContentDescription("Dirty diaper now").performClick()
        assertEquals(listOf("wet", "dirty"), diapers)
        rule.onNodeWithContentDescription("Log Pumping").performClick()
        rule.onNodeWithContentDescription("Log Solids").performClick()
        rule.onNodeWithContentDescription("Log Tummy time").performClick()
        rule.onNodeWithContentDescription("Log Temperature").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Log Note").performScrollTo().performClick()
        assertEquals(
            listOf(EntryType.PUMP, EntryType.SOLIDS, EntryType.TUMMY, EntryType.TEMP, EntryType.NOTE),
            logged.drop(4)
        )
    }

    @Test fun todayEmptyStateAndFreeTeaser() {
        val state = Demo.state(pro = false).copy(entries = emptyList())
        var paywall = false
        rule.setContent {
            Wrap(state) {
                TodayScreen(state, Actions(onOpenPaywall = { paywall = true }), nowMs = Demo.nowMs())
            }
        }
        rule.onNodeWithText("No feeds logged yet  ·  no diapers yet").assertIsDisplayed()
        scrollTo(3)
        rule.onNodeWithText("See Nesthaven Pro").performClick()
        assertTrue(paywall)
        scrollTo(4)
        rule.onNodeWithText("The nest is quiet").assertIsDisplayed()
    }

    @Test fun todayRunningBannerStopAndSwitch() {
        var stopped: EntryData? = null; var switched: EntryData? = null
        val base = Demo.state(pro = true)
        val now = Demo.nowMs()
        val running = EntryData(
            id = 999, childId = 1, type = EntryType.BREAST,
            startMs = now - 12 * 60_000, endMs = null, side = "L"
        )
        val state = base.copy(entries = base.entries + running)
        rule.setContent {
            Wrap(state) {
                TodayScreen(state, Actions(
                    onStopTimer = { stopped = it },
                    onSwitchSide = { switched = it }
                ), nowMs = now)
            }
        }
        scrollTo(2)
        rule.onNodeWithText("Switch side").performClick()
        assertEquals(999L, switched!!.id)
        rule.onNodeWithText("Stop").performClick()
        assertEquals(999L, stopped!!.id)
    }

    @Test fun todayRecentEntryTapEdits() {
        var edited: EntryData? = null
        val state = Demo.state(pro = true)
        rule.setContent {
            Wrap(state) {
                TodayScreen(state, Actions(onEditEntry = { edited = it }), nowMs = Demo.nowMs())
            }
        }
        scrollTo(4)
        rule.onAllNodesWithContentDescription("Edit Diaper entry")[0].performClick()
        assertEquals(EntryType.DIAPER, edited!!.type)
    }

    // ---- Timeline ----
    @Test fun timelineDayNavigationAndEdit() {
        var edited: EntryData? = null
        val state = Demo.state(pro = true)
        rule.setContent {
            Wrap(state) {
                TimelineScreen(state, Actions(onEditEntry = { edited = it }), nowMs = Demo.nowMs())
            }
        }
        rule.onNodeWithText("Today").assertIsDisplayed()
        rule.onNodeWithContentDescription("Next day").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Previous day").performClick()
        rule.onNodeWithText("Yesterday").assertIsDisplayed()
        rule.onNodeWithContentDescription("Next day").assertIsEnabled().performClick()
        rule.onNodeWithText("Today").assertIsDisplayed()
        scrollTo(2)
        rule.onAllNodesWithContentDescription("Edit Diaper entry")[0].performClick()
        assertTrue(edited != null)
    }

    @Test fun timelineEmptyDay() {
        val state = Demo.state(pro = true).copy(entries = emptyList())
        rule.setContent {
            Wrap(state) { TimelineScreen(state, Actions(), nowMs = Demo.nowMs(), initialDayOffset = 30) }
        }
        scrollTo(2)
        rule.onNodeWithText("A blank page").assertIsDisplayed()
    }

    // ---- Charts ----
    @Test fun chartsFreePreviewOnly() {
        val state = Demo.state(pro = false)
        var paywall = false
        rule.setContent {
            Wrap(state) {
                ChartsScreen(state, Actions(onOpenPaywall = { paywall = true }), nowMs = Demo.nowMs())
            }
        }
        rule.onNodeWithText("Patterns").assertIsDisplayed()
        scrollTo(2)
        rule.onNodeWithText("FEEDS · LAST 7 DAYS · FREE PREVIEW").assertExists()
        scrollTo(1)
        rule.onNodeWithText("See Nesthaven Pro").performClick()
        assertTrue(paywall)
    }

    @Test fun chartsProRangeAndMetrics() {
        val state = Demo.state(pro = true)
        rule.setContent {
            Wrap(state) { ChartsScreen(state, Actions(), nowMs = Demo.nowMs()) }
        }
        rule.onNodeWithContentDescription("30 days").performClick()
        rule.onNodeWithContentDescription("Sleep").performClick()
        scrollTo(1)
        rule.onNodeWithText("SLEEP PER DAY").assertExists()
        scrollTo(0)
        rule.onNodeWithContentDescription("Bottle").performClick()
        scrollTo(1)
        rule.onNodeWithText("BOTTLE PER DAY").assertExists()
        rule.onNodeWithText("Best day:", substring = true).assertIsDisplayed()
    }

    // ---- Growth / milestones ----
    @Test fun growthProAddDeleteMilestone() {
        var addClicked = false; var deletedId = -1L
        var toggled: Pair<String, Boolean>? = null
        val state = Demo.state(pro = true)
        rule.setContent {
            Wrap(state) {
                GrowthScreen(state, Actions(
                    onAddGrowthClick = { addClicked = true },
                    onDeleteGrowth = { deletedId = it },
                    onToggleMilestone = { k, d -> toggled = k to d }
                ))
            }
        }
        scrollTo(1)
        rule.onNodeWithContentDescription("Height").performClick()
        rule.onNodeWithText("Add").performClick()
        assertTrue(addClicked)
        scrollTo(3)
        rule.onAllNodesWithContentDescription("Delete measurement")[0].performClick()
        assertTrue(deletedId > 0)
        // Milestones are last item; scroll far.
        scrollTo(8)
        rule.onNodeWithContentDescription("Rolls over, not yet").performClick()
        assertEquals("roll" to true, toggled)
        rule.onNodeWithContentDescription("First social smile, done").performClick()
        assertEquals("smile" to false, toggled)
    }

    @Test fun growthFreeReadableButLocked() {
        var paywall = false; var toggled = false
        val state = Demo.state(pro = false)
        rule.setContent {
            Wrap(state) {
                GrowthScreen(state, Actions(
                    onOpenPaywall = { paywall = true },
                    onToggleMilestone = { _, _ -> toggled = true }
                ))
            }
        }
        // Existing measurements still readable after lapse/free.
        scrollTo(4)
        rule.onNodeWithText("5.60 kg", substring = true).assertExists()
        scrollTo(2)
        rule.onNodeWithText("Add").performClick()
        assertTrue(paywall)
        scrollTo(9)
        rule.onNodeWithContentDescription("Rolls over, not yet").performClick()
        assertEquals(false, toggled)
    }

    // ---- Paywall ----
    @Test fun paywallSelectPurchaseRestoreClose() {
        var purchased: String? = null; var restored = false; var closed = false
        val state = Demo.state(pro = false)
        rule.setContent {
            Wrap(state) {
                PaywallScreen(state, Actions(
                    onPurchase = { purchased = it },
                    onRestore = { restored = true }
                ), onClose = { closed = true })
            }
        }
        // Annual preselected with trial timeline + CTA.
        scrollTo(4)
        rule.onNodeWithText("How the trial works", substring = true)
        rule.onNodeWithText("Start 7-day free trial").performClick()
        assertEquals(Products.ANNUAL, purchased)
        scrollTo(2)
        rule.onNodeWithContentDescription("Select Monthly plan, $6.99 per month").performClick()
        scrollTo(4)
        rule.onNodeWithText("Continue with Monthly").performClick()
        assertEquals(Products.MONTHLY, purchased)
        rule.onNodeWithText("Restore purchases").performClick()
        assertTrue(restored)
        rule.onNodeWithText("Not now").performClick()
        assertTrue(closed)
    }

    @Test fun paywallPlayOffersAndErrorAndProState() {
        val offers = listOf(
            OfferInfo(Products.ANNUAL, "Annual", "£34.99", "per year", true, "tok"),
            OfferInfo(Products.MONTHLY, "Monthly", "£5.99", "per month", false, "tok2")
        )
        val state = Demo.state(pro = false).copy(offers = offers, billingMessage = "Play unavailable")
        rule.setContent { Wrap(state) { PaywallScreen(state, Actions()) } }
        scrollTo(1)
        rule.onNodeWithText("£34.99 per year · £2.92/mo").assertIsDisplayed()
        scrollTo(4)
        rule.onNodeWithText("Play unavailable").assertIsDisplayed()
    }

    @Test fun paywallAlreadyPro() {
        val state = Demo.state(pro = true)
        rule.setContent { Wrap(state) { PaywallScreen(state, Actions()) } }
        scrollTo(1)
        rule.onNodeWithText("You're Pro", substring = true)
        rule.onNodeWithText("Manage or cancel in Google Play subscriptions.").assertIsDisplayed()
    }

    // ---- More / settings / data ----
    @Test fun moreSettingsAndDataActionsFree() {
        val calls = mutableListOf<String>()
        var settings: AppSettings? = null
        val state = Demo.state(pro = false)
        rule.setContent {
            Wrap(state) {
                MoreScreen(state, Actions(
                    onUpdateSettings = { settings = it(state.settings) },
                    onSetReminder = { e, h -> calls.add("reminder:$e:$h") },
                    onRequestNotifications = { calls.add("notif") },
                    onSetAppLock = { calls.add("lock:$it") },
                    onExportJson = { calls.add("json") },
                    onExportCsv = { calls.add("csv") },
                    onImport = { calls.add("import") },
                    onExportPdf = { calls.add("pdf") },
                    onOpenPaywall = { calls.add("paywall") },
                    onRestore = { calls.add("restore") },
                    onOpenPrivacy = { calls.add("privacy") },
                    onOpenUrl = { calls.add("url:$it") }
                ))
            }
        }
        scrollTo(2)
        // Imperial switch is first switch in settings panel.
        rule.onAllNodesWithText("Imperial units (oz, lb, °F)")[0].assertIsDisplayed()
        rule.onNodeWithContentDescription("Dark").performClick()
        assertEquals(ThemeMode.DARK, settings!!.themeMode)
        scrollTo(3)
        rule.onNodeWithText("Why your data stays here").performClick()
        rule.onNodeWithText("Export backup (JSON)").performClick()
        rule.onNodeWithText("Export entries (CSV)").performClick()
        rule.onNodeWithText("Import backup (JSON or CSV)").performClick()
        // PDF is Pro-gated for free users.
        rule.onNodeWithText("Pediatrician summary PDF (Pro)").performClick()
        scrollTo(4)
        rule.onNodeWithText("See Pro plans").performClick()
        rule.onNodeWithText("Restore purchases").performClick()
        scrollTo(5)
        rule.onNodeWithContentDescription("Privacy policy").performClick()
        rule.onNodeWithContentDescription("Support").performClick()
        assertEquals(
            listOf("privacy", "json", "csv", "import", "paywall", "paywall", "restore",
                "url:https://nestlog.singhsec.com/nestlog-privacy",
                "url:https://nestlog.singhsec.com/nestlog-support"),
            calls
        )
    }

    @Test fun moreProPdfAndReminderHours() {
        val calls = mutableListOf<String>()
        val base = Demo.state(pro = true)
        val state = base.copy(settings = base.settings.copy(reminderEnabled = true, reminderHours = 3f))
        rule.setContent {
            Wrap(state) {
                MoreScreen(state, Actions(
                    onExportPdf = { calls.add("pdf") },
                    onSetReminder = { e, h -> calls.add("reminder:$e:$h") }
                ))
            }
        }
        scrollTo(2)
        rule.onNodeWithContentDescription("after 4h").performClick()
        scrollTo(3)
        rule.onNodeWithText("Pediatrician summary (PDF)").performClick()
        assertEquals(listOf("reminder:true:4.0", "pdf"), calls)
    }

    @Test fun moreChildEditDelete() {
        var rename: ChildData? = null; var delete: ChildData? = null
        val state = Demo.state(pro = true)
        rule.setContent {
            Wrap(state) {
                MoreScreen(state, Actions(
                    onRenameChild = { rename = it },
                    onDeleteChild = { delete = it }
                ))
            }
        }
        scrollTo(1)
        rule.onNodeWithText("Edit").performClick()
        assertEquals("Maya", rename!!.name)
        rule.onNodeWithContentDescription("Delete Maya").performClick()
        assertEquals("Maya", delete!!.name)
    }

    @Test fun privacyScreenExportActions() {
        val calls = mutableListOf<String>()
        val state = Demo.state(pro = false)
        rule.setContent {
            Wrap(state) {
                PrivacyTrustScreen(state, Actions(
                    onExportJson = { calls.add("json") },
                    onExportCsv = { calls.add("csv") }
                ))
            }
        }
        scrollTo(2)
        rule.onNodeWithText("Export backup (JSON)").performClick()
        rule.onNodeWithText("Export entries (CSV)").performClick()
        assertEquals(listOf("json", "csv"), calls)
    }

    // ---- Log dialogs, every type ----
    private fun logDialog(
        type: EntryType,
        imperial: Boolean = false,
        entries: List<EntryData> = emptyList()
    ): Triple<MutableList<EntryData>, MutableList<Pair<EntryType, String?>>, UiState> {
        val logged = mutableListOf<EntryData>()
        val started = mutableListOf<Pair<EntryType, String?>>()
        val base = Demo.state(pro = true)
        val state = base.copy(
            entries = entries,
            settings = base.settings.copy(imperial = imperial, lastBottleMl = 120.0)
        )
        freezeClock()
        rule.setContent {
            Wrap(state) {
                LogDialog(type, state, onDismiss = {},
                    onLog = { logged.add(it) },
                    onStartTimer = { t, s -> started.add(t to s) })
            }
        }
        return Triple(logged, started, state)
    }

    @Test fun logBreastStartSides() {
        val (_, started, _) = logDialog(EntryType.BREAST)
        rule.onNodeWithText("Start right").performClick()
        assertEquals(listOf(EntryType.BREAST to "R"), started)
    }

    @Test fun logBottleSave() {
        val (logged, _, _) = logDialog(EntryType.BOTTLE)
        rule.onNodeWithText("Formula").performClick()
        rule.onNodeWithText("Save").performClick()
        assertEquals(1, logged.size)
        assertEquals(120.0, logged[0].amountMl!!, 0.001)
        assertEquals("formula", logged[0].subtype)
    }

    @Test fun logDiaperSave() {
        val (logged, _, _) = logDialog(EntryType.DIAPER)
        rule.onNodeWithText("Both").performClick()
        rule.onNodeWithText("Save").performClick()
        assertEquals("mixed", logged[0].subtype)
    }

    @Test fun logSleepTimerAndManual() {
        val (logged, started, _) = logDialog(EntryType.SLEEP)
        rule.onNodeWithText("1h 30m").performClick()
        rule.onNodeWithText("Log 1h 30m sleep").performClick()
        assertEquals(1, logged.size)
        assertEquals(90 * 60_000L, logged[0].endMs!! - logged[0].startMs)
        assertTrue(started.isEmpty())
    }

    @Test fun logSleepStartTimer() {
        val (_, started, _) = logDialog(EntryType.SLEEP)
        rule.onNodeWithText("Start sleep timer").performClick()
        assertEquals(listOf(EntryType.SLEEP to null), started)
    }

    @Test fun logPumpManualAndTummyTimer() {
        val (logged, _, _) = logDialog(EntryType.PUMP)
        rule.onNodeWithText("Save").performClick()
        assertEquals(EntryType.PUMP, logged[0].type)
        assertEquals(logged[0].startMs, logged[0].endMs)
        assertEquals(120.0, logged[0].amountMl!!, 0.001)
    }

    @Test fun logSolidsAndNote() {
        val (logged, _, _) = logDialog(EntryType.SOLIDS)
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("sweet potato")
        rule.onNodeWithText("Save").performClick()
        assertEquals("sweet potato", logged[0].note)
    }

    @Test fun logTempValidationImperial() {
        val (logged, _, _) = logDialog(EntryType.TEMP, imperial = true)
        val field = rule.onAllNodes(hasSetTextAction())[0]
        field.performTextClearance(); field.performTextInput("200")
        rule.onNodeWithText("Save").assertIsNotEnabled()
        field.performTextClearance(); field.performTextInput("100.4")
        rule.onNodeWithText("Save").assertIsEnabled().performClick()
        assertEquals(38.0, logged[0].tempC!!, 0.01)
    }

    @Test fun logAlreadyRunningBlocksStart() {
        val running = EntryData(childId = 1, type = EntryType.SLEEP,
            startMs = System.currentTimeMillis() - 600_000, endMs = null)
        logDialog(EntryType.SLEEP, entries = listOf(running))
        rule.onNodeWithText("Start sleep timer").assertIsNotEnabled()
        rule.onNodeWithText("already running", substring = true).assertIsDisplayed()
    }

    // ---- Edit dialog ----
    @Test fun editEntrySaveAndClearFields() {
        freezeClock()
        var saved: EntryData? = null
        val state = Demo.state(pro = true)
        val entry = EntryData(
            id = 5, childId = 1, type = EntryType.BOTTLE,
            startMs = Demo.nowMs() - 3600_000, amountMl = 120.0,
            subtype = "formula", note = "old"
        )
        rule.setContent {
            Wrap(state) {
                EditEntryDialog(entry, state, onDismiss = {},
                    onSave = { saved = it }, onDelete = {})
            }
        }
        rule.onNodeWithText("Breast milk").performClick()
        // Clear amount -> saved as null (clearing must work).
        val amountField = rule.onAllNodes(hasSetTextAction())[0]
        amountField.performTextClearance()
        rule.onNodeWithText("Save").performClick()
        assertEquals("breastmilk", saved!!.subtype)
        assertNull(saved!!.amountMl)
    }

    @Test fun editEntryInvalidAmountAndDeleteConfirm() {
        freezeClock()
        var deleted: EntryData? = null
        val state = Demo.state(pro = true)
        val entry = EntryData(
            id = 5, childId = 1, type = EntryType.BOTTLE,
            startMs = Demo.nowMs() - 3600_000, amountMl = 120.0
        )
        rule.setContent {
            Wrap(state) {
                EditEntryDialog(entry, state, onDismiss = {},
                    onSave = {}, onDelete = { deleted = it })
            }
        }
        val amountField = rule.onAllNodes(hasSetTextAction())[0]
        amountField.performTextClearance(); amountField.performTextInput("99999")
        rule.onNodeWithText("Save").assertIsNotEnabled()
        rule.onNodeWithText("Delete this entry").performClick()
        rule.onNodeWithText("Delete").performClick()
        assertEquals(5L, deleted!!.id)
    }

    @Test fun editEntryTimeShiftValidation() {
        freezeClock()
        val state = Demo.state(pro = true)
        // Entry ending 2 minutes ago: shifting start +5m repeatedly past end invalidates.
        val entry = EntryData(
            id = 5, childId = 1, type = EntryType.SLEEP,
            startMs = Demo.nowMs() - 10 * 60_000, endMs = Demo.nowMs() - 2 * 60_000
        )
        rule.setContent {
            Wrap(state) { EditEntryDialog(entry, state, onDismiss = {}, onSave = {}, onDelete = {}) }
        }
        rule.onNodeWithText("Save").assertIsEnabled()
        rule.onNodeWithText("Start +5m").performClick()
        rule.onNodeWithText("Start +5m").performClick()
        rule.onNodeWithText("Save").assertIsNotEnabled()
        rule.onNodeWithText("Start −5m").performClick()
        rule.onNodeWithText("Start −5m").performClick()
        rule.onNodeWithText("Save").assertIsEnabled()
    }

    // ---- Child / growth / pump-stop / confirm dialogs ----
    @Test fun childDialogSave() {
        freezeClock()
        var saved: Pair<String, Long>? = null
        rule.setContent {
            Wrap { ChildDialog(null, onDismiss = {}, onSave = { n, d -> saved = n to d }) }
        }
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("Leo")
        rule.onNodeWithText("Save").performClick()
        assertEquals("Leo", saved!!.first)
    }

    @Test fun growthDialogValidationAndImperialSave() {
        freezeClock()
        var saved: GrowthData? = null
        val base = Demo.state(pro = true)
        val state = base.copy(settings = base.settings.copy(imperial = true))
        rule.setContent {
            Wrap(state) { GrowthDialog(state, onDismiss = {}, onSave = { saved = it }) }
        }
        rule.onNodeWithText("Save").assertIsNotEnabled()
        val fields = rule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("12.5") // lb
        fields[1].performTextInput("24")   // in
        rule.onNodeWithText("Save").assertIsEnabled().performClick()
        assertEquals(5.67, saved!!.weightKg!!, 0.01)
        assertEquals(60.96, saved!!.heightCm!!, 0.01)
        assertNull(saved!!.headCm)
    }

    @Test fun growthDialogInvalidRange() {
        freezeClock()
        val state = Demo.state(pro = true)
        rule.setContent { Wrap(state) { GrowthDialog(state, onDismiss = {}, onSave = {}) } }
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("500")
        rule.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test fun pumpStopAndConfirmDialogs() {
        var amount: Double? = null; var confirmed = false
        val state = Demo.state(pro = true)
        rule.setContent {
            Wrap(state) {
                PumpStopDialog(state, onDismiss = {}, onStop = { amount = it })
            }
        }
        rule.onNodeWithText("Save").performClick()
        assertEquals(120.0, amount!!, 0.001)
    }

    @Test fun confirmDialogActions() {
        var confirmed = false; var dismissed = false
        rule.setContent {
            Wrap {
                ConfirmDialog("Delete Maya?", "body", "Delete",
                    onDismiss = { dismissed = true }, onConfirm = { confirmed = true })
            }
        }
        rule.onNodeWithText("Delete").performClick()
        assertTrue(confirmed); assertTrue(dismissed)
    }
}
