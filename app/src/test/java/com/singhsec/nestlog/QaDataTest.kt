package com.singhsec.nestlog

import android.app.Application
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.singhsec.nestlog.core.ChildData
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.core.ExportFormat
import com.singhsec.nestlog.core.GrowthData
import com.singhsec.nestlog.data.AppSettings
import com.singhsec.nestlog.data.ChildEntity
import com.singhsec.nestlog.data.EntryEntity
import com.singhsec.nestlog.data.GrowthEntity
import com.singhsec.nestlog.data.MilestoneEntity
import com.singhsec.nestlog.data.NesthavenDb
import com.singhsec.nestlog.data.SettingsStore
import com.singhsec.nestlog.data.ThemeMode
import com.singhsec.nestlog.ui.AppViewModel
import com.singhsec.nestlog.wear.PhoneWearListenerService
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Exhaustive QA: Room, settings, watch/widget protocol, ViewModel flows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QaDataTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val db get() = NesthavenDb.get(app)
    private val dao get() = db.dao()
    private val settings get() = SettingsStore(app)

    @Before fun reset() = runBlocking {
        withContext(Dispatchers.IO) { db.clearAllTables() }
        settings.update { AppSettings() }
        Unit
    }

    private suspend fun child(name: String = "Maya"): Long = dao.insertChild(
        ChildEntity(name = name, birthEpochDay = LocalDate.now().minusDays(60).toEpochDay(),
            createdAtMs = System.currentTimeMillis())
    )

    private fun await(desc: String, cond: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (cond()) return
            Thread.sleep(25)
        }
        throw AssertionError("Timed out waiting for: $desc")
    }

    // ---- Room DAO ----
    @Test(timeout = 30_000) fun daoCrudAndQueries() = runBlocking {
        val c1 = child("Maya"); val c2 = child("Leo")
        assertEquals(listOf("Maya", "Leo"), dao.children().map { it.name })
        dao.updateChild(dao.children()[0].copy(name = "Maya Rose"))
        assertEquals("Maya Rose", dao.children()[0].name)

        val now = System.currentTimeMillis()
        dao.insertEntry(EntryEntity(childId = c1, type = "BOTTLE", startMs = now - 3000, amountMl = 90.0))
        dao.insertEntry(EntryEntity(childId = c1, type = "DIAPER", startMs = now - 2000, subtype = "wet"))
        dao.insertEntry(EntryEntity(childId = c1, type = "BREAST", startMs = now - 1000, side = "R"))
        dao.insertEntry(EntryEntity(childId = c1, type = "SLEEP", startMs = now - 500, endMs = null))
        dao.insertEntry(EntryEntity(childId = c2, type = "BOTTLE", startMs = now, amountMl = 50.0))
        dao.insertEntry(EntryEntity(childId = c1, type = "WIGGLE", startMs = now - 100))

        assertEquals(now - 100, dao.latestEntry(c1)!!.startMs)
        Unit
    }

    @Test(timeout = 30_000) fun daoLatestRunningAndSource() = runBlocking {
        val c1 = child()
        val now = System.currentTimeMillis()
        dao.insertEntry(EntryEntity(childId = c1, type = "BOTTLE", startMs = now - 9000, amountMl = 90.0, source = "watch:evt-1"))
        dao.insertEntry(EntryEntity(childId = c1, type = "SOLIDS", startMs = now - 8000, note = "pear"))
        dao.insertEntry(EntryEntity(childId = c1, type = "DIAPER", startMs = now - 7000, subtype = "dirty"))
        dao.insertEntry(EntryEntity(childId = c1, type = "BREAST", startMs = now - 6000, side = "L", endMs = now - 5000))
        dao.insertEntry(EntryEntity(childId = c1, type = "SLEEP", startMs = now - 4000, endMs = null))
        dao.insertEntry(EntryEntity(childId = c1, type = "NOTE", startMs = now - 3000, endMs = null))
        assertEquals("BREAST", dao.latestFeed(c1)!!.type)
        assertEquals("dirty", dao.latestDiaper(c1)!!.subtype)
        assertEquals("L", dao.latestBreast(c1)!!.side)
        // Only timer types count as running; NOTE with null end is not a timer.
        assertEquals(listOf("SLEEP"), dao.runningEntries(c1).map { it.type })
        assertNotNull(dao.entryBySource("watch:evt-1"))
        assertNotNull(dao.entryByEventId("evt-1"))
        assertNull(dao.entryByEventId("evt-zzz"))
        // Unknown stored type maps to NOTE, never crashes.
        dao.insertEntry(EntryEntity(childId = c1, type = "WIGGLE", startMs = now))
        assertEquals(EntryType.NOTE, dao.latestEntry(c1)!!.toData().type)
        // Entries flow ordered newest first.
        val flow = dao.entriesFlow(c1).first()
        assertEquals(flow.map { it.startMs }, flow.map { it.startMs }.sortedDescending())
        Unit
    }

    @Test(timeout = 30_000) fun daoGrowthMilestonesAndCascadeDeletes() = runBlocking {
        val c1 = child(); val c2 = child("Leo")
        dao.insertGrowth(GrowthEntity(childId = c1, atMs = 2000, weightKg = 5.0))
        val g1 = dao.insertGrowth(GrowthEntity(childId = c1, atMs = 1000, weightKg = 4.0))
        dao.insertGrowth(GrowthEntity(childId = c2, atMs = 1500, weightKg = 6.0))
        assertEquals(listOf(1000L, 2000L), dao.growthFlow(c1).first().map { it.atMs })
        dao.deleteGrowth(g1)
        assertEquals(1, dao.growthFlow(c1).first().size)

        dao.insertMilestone(MilestoneEntity(c1, "smile", 1234))
        dao.insertMilestone(MilestoneEntity(c1, "smile", 5678)) // REPLACE same key
        assertEquals(mapOf("smile" to 5678L),
            dao.milestonesFlow(c1).first().associate { it.key to it.doneAtMs })
        dao.deleteMilestone(c1, "smile")
        assertTrue(dao.milestonesFlow(c1).first().isEmpty())

        dao.insertEntry(EntryEntity(childId = c1, type = "NOTE", startMs = 1))
        dao.insertMilestone(MilestoneEntity(c1, "coo", 1))
        dao.deleteEntriesForChild(c1); dao.deleteGrowthForChild(c1)
        dao.deleteMilestonesForChild(c1); dao.deleteChild(c1)
        assertEquals(listOf("Leo"), dao.children().map { it.name })
        assertTrue(dao.allEntries().isEmpty())
        assertEquals(1, dao.allGrowth().size) // Leo's growth untouched
        Unit
    }

    @Test(timeout = 30_000) fun runningTimerSurvivesDbReopen() {
        // Process-death restore: file DB closed and reopened, timer still running.
        val name = "qa-reopen-${System.nanoTime()}.db"
        val start = System.currentTimeMillis() - 20 * 60_000L
        val db1 = Room.databaseBuilder(app, NesthavenDb::class.java, name).build()
        runBlocking {
            val c = db1.dao().insertChild(ChildEntity(name = "Maya", birthEpochDay = 20000))
            db1.dao().insertEntry(EntryEntity(childId = c, type = "SLEEP", startMs = start, endMs = null))
        }
        db1.close()
        val db2 = Room.databaseBuilder(app, NesthavenDb::class.java, name).build()
        runBlocking {
            val running = db2.dao().runningEntries(1)
            assertEquals(1, running.size)
            assertEquals(start, running[0].startMs)
            assertTrue(running[0].toData().isRunning)
            assertTrue(running[0].toData().durationMs(start + 3600_000L) == 3600_000L)
        }
        db2.close()
        app.deleteDatabase(name)
    }

    // ---- Settings ----
    @Test(timeout = 30_000) fun settingsRoundTripAndConcurrency() = runBlocking {
        settings.update {
            it.copy(imperial = true, themeMode = ThemeMode.DARK, reminderEnabled = true,
                reminderHours = 4f, appLock = true, onboarded = true, selectedChildId = 42,
                proCached = true, lastBottleMl = 150.0)
        }
        val s = settings.flow.first()
        assertTrue(s.imperial && s.appLock && s.onboarded && s.proCached && s.reminderEnabled)
        assertEquals(ThemeMode.DARK, s.themeMode)
        assertEquals(42L, s.selectedChildId)
        assertEquals(150.0, s.lastBottleMl, 0.01)
        // Concurrent transforms on different fields must not clobber each other.
        settings.update { AppSettings() }
        listOf(
            async { settings.update { it.copy(imperial = true) } },
            async { settings.update { it.copy(themeMode = ThemeMode.LIGHT) } },
            async { settings.update { it.copy(selectedChildId = 7) } },
            async { settings.update { it.copy(lastBottleMl = 90.0) } },
            async { settings.update { it.copy(proCached = true) } }
        ).awaitAll()
        val after = settings.flow.first()
        assertTrue(after.imperial && after.proCached)
        assertEquals(ThemeMode.LIGHT, after.themeMode)
        assertEquals(7L, after.selectedChildId)
        assertEquals(90.0, after.lastBottleMl, 0.01)
        Unit
    }

    // ---- Watch / widget protocol (handleLog) ----
    private fun payload(
        type: String, subtype: String = "", amount: String = "",
        ts: Long = System.currentTimeMillis(), childId: Long = 0,
        event: String = "evt-${System.nanoTime()}", kind: String? = null
    ) = "$type|$subtype|$amount|$ts|$childId|$event" + (kind?.let { "|$it" } ?: "")

    @Test(timeout = 30_000) fun handleLogInstantTypesAndValidation() = runBlocking {
        val c1 = child()
        val now = System.currentTimeMillis()
        PhoneWearListenerService.handleLog(app, payload("BOTTLE", "formula", "120.0", now, c1))
        PhoneWearListenerService.handleLog(app, payload("DIAPER", "mixed", "", now, c1))
        PhoneWearListenerService.handleLog(app, payload("DIAPER", "bogus", "", now, c1))
        PhoneWearListenerService.handleLog(app, payload("BOTTLE", "cola", "99999", now, c1))
        PhoneWearListenerService.handleLog(app, payload("NOTE", "", "", now, c1))
        // Rejected: unknown type, short payload.
        PhoneWearListenerService.handleLog(app, payload("WIGGLE", "", "", now, c1))
        PhoneWearListenerService.handleLog(app, "BOTTLE|formula")
        val entries = dao.allEntries()
        assertEquals(5, entries.size)
        assertEquals("formula", entries[0].subtype)
        assertEquals(120.0, entries[0].amountMl!!, 0.001)
        assertNull(entries[2].subtype) // bogus diaper subtype dropped, log kept
        assertNull(entries[3].subtype)
        assertNull(entries[3].amountMl) // absurd amount dropped
        assertTrue(entries.all { it.source.startsWith("watch:") })
        Unit
    }

    @Test(timeout = 30_000) fun handleLogClockSkewAndPinnedChild() = runBlocking {
        val c1 = child("Maya"); val c2 = child("Leo")
        settings.update { it.copy(selectedChildId = c1) }
        val now = System.currentTimeMillis()
        // Pinned to Leo even though Maya selected; future ts clamped to now.
        PhoneWearListenerService.handleLog(app, payload("DIAPER", "wet", "", now + 3600_000L, c2))
        // Ancient ts clamped to 30 days ago.
        PhoneWearListenerService.handleLog(app, payload("DIAPER", "dirty", "", 1L, c2))
        // Unknown pinned child falls back to selected.
        PhoneWearListenerService.handleLog(app, payload("DIAPER", "wet", "", now, 9999))
        val entries = dao.allEntries()
        assertEquals(c2, entries[0].childId)
        assertTrue(entries[0].startMs <= System.currentTimeMillis())
        assertTrue(entries[1].startMs >= now - 30L * 24 * 3600_000 - 60_000)
        assertEquals(c1, entries[2].childId)
        Unit
    }

    @Test(timeout = 30_000) fun handleLogTimerToggleAndStopRedelivery() = runBlocking {
        val c1 = child()
        val now = System.currentTimeMillis()
        // Start sleep, redeliver same start event (dedupe), stop, redeliver stop
        // (must NOT start a new timer), then a fresh toggle starts again.
        PhoneWearListenerService.handleLog(app, payload("SLEEP", "", "", now - 3600_000, c1, "start-1"))
        PhoneWearListenerService.handleLog(app, payload("SLEEP", "", "", now - 3600_000, c1, "start-1"))
        assertEquals(1, dao.runningEntries(c1).size)
        PhoneWearListenerService.handleLog(app, payload("SLEEP", "", "", now, c1, "stop-1"))
        assertEquals(0, dao.runningEntries(c1).size)
        PhoneWearListenerService.handleLog(app, payload("SLEEP", "", "", now, c1, "stop-1"))
        assertEquals(0, dao.runningEntries(c1).size)
        assertEquals(1, dao.allEntries().size)
        assertEquals(now, dao.allEntries()[0].endMs)
        PhoneWearListenerService.handleLog(app, payload("SLEEP", "", "", now, c1, "start-2"))
        assertEquals(1, dao.runningEntries(c1).size)
        Unit
    }

    @Test(timeout = 30_000) fun handleLogBreastSideSegments() = runBlocking {
        val c1 = child()
        val now = System.currentTimeMillis()
        PhoneWearListenerService.handleLog(app, payload("BREAST", "R", "", now - 20 * 60_000, c1, "b-start"))
        val running = dao.runningEntries(c1).single()
        assertEquals("R", running.side)
        PhoneWearListenerService.handleLog(app, payload("BREAST", "R", "", now, c1, "b-stop"))
        val done = dao.allEntries().single()
        assertEquals(20 * 60_000L, done.rightMs)
        assertEquals(0L, done.leftMs)
        Unit
    }

    @Test(timeout = 30_000) fun handleLogProGateAndWidgetKind() = runBlocking {
        val c1 = child()
        val now = System.currentTimeMillis()
        // Free: watch extras rejected phone-side.
        for (t in listOf("PUMP", "TUMMY", "SOLIDS")) {
            PhoneWearListenerService.handleLog(app, payload(t, "", "", now, c1))
        }
        assertTrue(dao.allEntries().isEmpty())
        // Widget free actions work and carry widget source.
        PhoneWearListenerService.handleLog(app, payload("BOTTLE", "breastmilk", "120", now, c1, "w-1", "widget"))
        PhoneWearListenerService.handleLog(app, payload("SLEEP", "", "", now, c1, "w-2", "widget"))
        assertEquals(2, dao.allEntries().size)
        assertTrue(dao.allEntries().all { it.source.startsWith("widget:") })
        // Pro: extras accepted.
        settings.update { it.copy(proCached = true) }
        PhoneWearListenerService.handleLog(app, payload("SOLIDS", "", "", now, c1))
        PhoneWearListenerService.handleLog(app, payload("PUMP", "", "", now, c1))
        assertEquals(4, dao.allEntries().size)
        Unit
    }

    @Test(timeout = 30_000) fun handleLogNoChildIsNoop() = runBlocking {
        PhoneWearListenerService.handleLog(app, payload("DIAPER", "wet"))
        assertTrue(dao.allEntries().isEmpty())
        Unit
    }

    // ---- ViewModel ----
    @Test(timeout = 30_000) fun viewModelChildAndLoggingFlow() {
        val vm = AppViewModel(app)
        await("loaded") { vm.state.value.loaded }
        vm.addChild("  Maya  ", LocalDate.now().minusDays(30).toEpochDay())
        await("child created") { vm.state.value.children.size == 1 }
        assertEquals("Maya", vm.state.value.children[0].name)
        await("onboarded") { vm.state.value.settings.onboarded }
        val childId = vm.state.value.children[0].id

        vm.log(EntryData(childId = childId, type = EntryType.BOTTLE,
            startMs = System.currentTimeMillis(), amountMl = 140.0, subtype = "formula"))
        await("bottle logged") { vm.state.value.entries.size == 1 }
        await("last bottle remembered") { vm.state.value.settings.lastBottleMl == 140.0 }

        // Stale-id log must insert fresh, never REPLACE the existing entry.
        val existing = vm.state.value.entries[0]
        vm.log(existing.copy(note = "overwrite attempt"))
        await("second entry") { vm.state.value.entries.size == 2 }
        assertTrue(vm.state.value.entries.none { it.note == "overwrite attempt" } ||
            vm.state.value.entries.count { it.id == existing.id } == 1)

        vm.updateEntry(existing.copy(note = "edited"))
        await("edited") { vm.state.value.entries.any { it.id == existing.id && it.note == "edited" } }
        vm.deleteEntry(existing)
        await("deleted") { vm.state.value.entries.none { it.id == existing.id } }

        vm.renameChild(vm.state.value.children[0], "  ", LocalDate.now().toEpochDay())
        await("renamed blank to Baby") { vm.state.value.children[0].name == "Baby" }
    }

    @Test(timeout = 30_000) fun viewModelTimers() {
        val vm = AppViewModel(app)
        await("loaded") { vm.state.value.loaded }
        vm.addChild("Maya", LocalDate.now().minusDays(30).toEpochDay())
        await("child") { vm.state.value.selectedChild != null }

        vm.startTimer(EntryType.BREAST, "L")
        vm.startTimer(EntryType.BREAST, "R") // double-tap race: only one running
        await("one breast timer") {
            vm.state.value.entries.count { it.type == EntryType.BREAST && it.isRunning } == 1
        }
        Thread.sleep(300); shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, vm.state.value.entries.count { it.type == EntryType.BREAST })

        val running = vm.state.value.entries.first { it.isRunning }
        vm.switchBreastSide(running)
        await("side switched") {
            vm.state.value.entries.first { it.id == running.id }.side == "R"
        }
        val switched = vm.state.value.entries.first { it.id == running.id }
        vm.stopTimer(switched)
        await("stopped") { vm.state.value.entries.first { it.id == running.id }.endMs != null }
        val stopped = vm.state.value.entries.first { it.id == running.id }
        vm.stopTimer(stopped) // stale stop no-op
        vm.switchBreastSide(stopped) // stale switch no-op
        Thread.sleep(300); shadowOf(Looper.getMainLooper()).idle()
        assertEquals(stopped.endMs, vm.state.value.entries.first { it.id == running.id }.endMs)

        // Pump stop with amount.
        vm.startTimer(EntryType.PUMP)
        await("pump running") { vm.state.value.entries.any { it.type == EntryType.PUMP && it.isRunning } }
        val pump = vm.state.value.entries.first { it.type == EntryType.PUMP }
        vm.stopTimer(pump, amountMl = 95.0)
        await("pump stopped with amount") {
            vm.state.value.entries.first { it.id == pump.id }.amountMl == 95.0
        }
    }

    @Test(timeout = 30_000) fun viewModelGrowthMilestonesDeleteChild() {
        val vm = AppViewModel(app)
        await("loaded") { vm.state.value.loaded }
        vm.addChild("Maya", LocalDate.now().minusDays(90).toEpochDay())
        await("child") { vm.state.value.selectedChild != null }
        val childId = vm.state.value.selectedChild!!.id
        vm.addGrowth(GrowthData(childId = childId, atMs = System.currentTimeMillis(), weightKg = 5.5))
        await("growth") { vm.state.value.growth.size == 1 }
        vm.deleteGrowth(vm.state.value.growth[0])
        await("growth deleted") { vm.state.value.growth.isEmpty() }
        vm.toggleMilestone("smile", true)
        await("milestone on") { vm.state.value.milestonesDone.containsKey("smile") }
        vm.toggleMilestone("smile", false)
        await("milestone off") { vm.state.value.milestonesDone.isEmpty() }
        vm.log(EntryData(childId = childId, type = EntryType.NOTE, startMs = System.currentTimeMillis()))
        await("entry") { vm.state.value.entries.size == 1 }
        vm.deleteChild(vm.state.value.children[0])
        await("child deleted") { vm.state.value.children.isEmpty() }
        runBlocking {
            assertTrue(dao.allEntries().isEmpty())
            assertTrue(dao.allMilestones().isEmpty())
        }
    }

    @Test(timeout = 30_000) fun viewModelImportExportAndCsv() {
        val vm = AppViewModel(app)
        await("loaded") { vm.state.value.loaded }
        val bundle = ExportFormat.Bundle(
            children = listOf(
                ChildData(10, "Ada", 20000, 1, 0),
                ChildData(10, "Ada duplicate id", 20000, 2, 0), // dup id skipped
                ChildData(11, "Ben", 20100, 3, 0)
            ),
            entries = listOf(
                EntryData(childId = 10, type = EntryType.BOTTLE, startMs = 1000, amountMl = 100.0),
                EntryData(childId = 11, type = EntryType.DIAPER, startMs = 2000, subtype = "wet"),
                EntryData(childId = 99, type = EntryType.NOTE, startMs = 3000) // orphan skipped
            ),
            growth = listOf(GrowthData(childId = 10, atMs = 4000, weightKg = 5.0)),
            milestones = listOf(Triple(10L, "smile", 5000L), Triple(99L, "coo", 5000L))
        )
        var summary = ""
        vm.importBundle(bundle) { summary = it }
        await("import done") { summary.isNotEmpty() }
        assertTrue(summary.contains("2 child"))
        assertTrue(summary.contains("2 entries"))
        await("children imported") { vm.state.value.children.size == 2 }
        runBlocking {
            val exported = vm.exportBundle()
            assertEquals(2, exported.children.size)
            assertEquals(2, exported.entries.size)
            assertEquals(1, exported.growth.size)
            assertEquals(1, exported.milestones.size)
            assertTrue(exported.entries.all { it.source == "import" })
        }
        // CSV import: existing name matched, new name created, blank name -> Baby.
        var csvSummary = ""
        vm.importCsvEntries(
            listOf(
                "Ada" to EntryData(childId = 0, type = EntryType.NOTE, startMs = 6000, note = "hi"),
                "Cleo" to EntryData(childId = 0, type = EntryType.DIAPER, startMs = 7000, subtype = "dirty"),
                "" to EntryData(childId = 0, type = EntryType.NOTE, startMs = 8000)
            )
        ) { csvSummary = it }
        await("csv import") { csvSummary.contains("3 entries") }
        await("csv children") { vm.state.value.children.size == 4 }
        assertTrue(vm.state.value.children.any { it.name == "Cleo" })
        assertTrue(vm.state.value.children.any { it.name == "Baby" })
    }

    @Test(timeout = 30_000) fun viewModelSeedDemoNoFutureEntries() {
        val vm = AppViewModel(app)
        await("loaded") { vm.state.value.loaded }
        var done = false
        vm.seedDemoData { done = true }
        await("seeded") { done && vm.state.value.entries.isNotEmpty() }
        val now = System.currentTimeMillis()
        assertTrue(vm.state.value.entries.all { it.startMs <= now })
        assertTrue(vm.state.value.entries.all { it.endMs == null || it.endMs!! <= now })
        assertEquals("Maya (sample)", vm.state.value.selectedChild!!.name)
        assertEquals(3, vm.state.value.growth.size)
        assertEquals(2, vm.state.value.milestonesDone.size)
        assertTrue(vm.state.value.entries.any { it.type == EntryType.SLEEP })
        assertTrue(vm.state.value.entries.any { it.type == EntryType.PUMP })
    }

    @Test(timeout = 30_000) fun viewModelStaleSelectedChildFallsBack() {
        val vm = AppViewModel(app)
        await("loaded") { vm.state.value.loaded }
        vm.addChild("Maya", LocalDate.now().minusDays(10).toEpochDay())
        await("child") { vm.state.value.selectedChild != null }
        vm.selectChild(999_999)
        Thread.sleep(400); shadowOf(Looper.getMainLooper()).idle()
        // Selected falls back to first child instead of blanking the app.
        assertEquals("Maya", vm.state.value.selectedChild!!.name)
    }
}
