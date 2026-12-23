package com.singhsec.nestlog

import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.core.ExportFormat
import com.singhsec.nestlog.core.Logic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class QaLogicTest {
    private val zone: ZoneId = ZoneId.of("America/New_York")
    private val day: LocalDate = LocalDate.of(2026, 12, 20)
    private fun at(h: Int, m: Int = 0, plusDays: Long = 0): Long =
        day.plusDays(plusDays).atTime(h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun overnightBreastDurationSplitsButFeedCountsOnStartDay() {
        val entries = listOf(
            EntryData(
                childId = 1, type = EntryType.BREAST,
                startMs = at(23, 50, -1), endMs = at(0, 10)
            )
        )
        val from = Logic.dayStartMs(day, zone)
        val to = Logic.dayStartMs(day.plusDays(1), zone)
        val t = Logic.totals(entries, from, to, at(12))
        assertEquals(0, t.feeds)
        assertEquals(10 * 60_000L, t.breastMs)
    }

    @Test fun staleWakeEstimateIsHidden() {
        val entries = mutableListOf<EntryData>()
        var cursor = at(0, 0, -3)
        repeat(6) {
            entries.add(
                EntryData(
                    childId = 1, type = EntryType.SLEEP,
                    startMs = cursor, endMs = cursor + 90 * 60_000L
                )
            )
            cursor += 210 * 60_000L
        }
        val lastWake = entries.last().endMs!!
        // 10 hours after last wake with a ~2h typical gap: estimate is stale.
        assertNull(Logic.wakeEstimate(entries, lastWake + 10 * 3600_000L))
    }

    @Test fun malformedJsonRejected() {
        for (bad in listOf(
            "{}",
            "{\"app\":\"other\",\"children\":[]}",
            "{\"children\":[]} trailing",
            "[".repeat(200) + "]".repeat(200),
            "{\"children\":[{\"name\":\"x\",\"birthEpochDay\":1e999}]}"
        )) {
            try {
                ExportFormat.fromJson(bad)
                fail("expected rejection: $bad")
            } catch (expected: IllegalArgumentException) {
                // expected
            }
        }
    }

    @Test fun importSanitizesAbsurdValues() {
        val json = """
            {"app":"nesthaven","format":1,
             "children":[{"id":1,"name":"  ","birthEpochDay":99999999,"colorIndex":-3}],
             "entries":[{"id":1,"childId":1,"type":"BOTTLE","startMs":1000,"endMs":500,
                          "amountMl":-50,"subtype":"cola","note":"hi"}],
             "growth":[{"id":1,"childId":1,"atMs":1000,"weightKg":-2,"heightCm":9999}],
             "milestones":[]}
        """.trimIndent()
        val bundle = ExportFormat.fromJson(json)
        assertEquals("Baby", bundle.children[0].name)
        assertTrue(bundle.children[0].colorIndex in 0..5)
        assertEquals(1000L, bundle.entries[0].endMs)
        assertNull(bundle.entries[0].amountMl)
        assertNull(bundle.entries[0].subtype)
        assertNull(bundle.growth[0].weightKg)
        assertNull(bundle.growth[0].heightCm)
    }

    @Test fun csvFormulaInjectionNeutralizedAndRoundTrips() {
        val entries = listOf(
            EntryData(
                childId = 1, type = EntryType.NOTE, startMs = 1000,
                note = "=HYPERLINK(\"http://evil.example\")"
            )
        )
        val csv = ExportFormat.entriesToCsv(entries, mapOf(1L to "@Maya"))
        assertTrue(csv.contains("'=HYPERLINK"))
        assertTrue(csv.contains("'@Maya"))
        val parsed = ExportFormat.entriesFromCsv(csv)
        assertEquals("=HYPERLINK(\"http://evil.example\")", parsed[0].second.note)
        assertEquals("@Maya", parsed[0].first)
    }

    @Test fun csvNonFiniteAndNegativeAmountsDropped() {
        val csv = "child,type,start_ms,end_ms,amount_ml,temp_c,note\n" +
            "Maya,BOTTLE,1000,,NaN,,x\n" +
            "Maya,TEMP,2000,,,Infinity,y\n" +
            "Maya,BOTTLE,3000,,-5,,z\n"
        val parsed = ExportFormat.entriesFromCsv(csv)
        assertEquals(3, parsed.size)
        assertNull(parsed[0].second.amountMl)
        assertNull(parsed[1].second.tempC)
        assertNull(parsed[2].second.amountMl)
    }
}
