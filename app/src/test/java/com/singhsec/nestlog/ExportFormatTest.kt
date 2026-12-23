package com.singhsec.nestlog

import com.singhsec.nestlog.core.ChildData
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.core.ExportFormat
import com.singhsec.nestlog.core.GrowthData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportFormatTest {
    private fun sample(): ExportFormat.Bundle {
        val child = ChildData(id = 7, name = "Maya \"M\" , Jr.", birthEpochDay = 20000, colorIndex = 2, createdAtMs = 123)
        val entries = listOf(
            EntryData(
                id = 1, childId = 7, type = EntryType.BREAST, startMs = 1000, endMs = 2000,
                side = "L", note = "sleepy, \"fussy\"\nsecond line", leftMs = 600, rightMs = 400
            ),
            EntryData(
                id = 2, childId = 7, type = EntryType.BOTTLE, startMs = 3000,
                amountMl = 120.5, subtype = "formula"
            ),
            EntryData(id = 3, childId = 7, type = EntryType.TEMP, startMs = 4000, tempC = 37.2)
        )
        val growth = listOf(GrowthData(id = 1, childId = 7, atMs = 5000, weightKg = 6.5, heightCm = 65.0))
        val milestones = listOf(Triple(7L, "smile", 6000L))
        return ExportFormat.Bundle(listOf(child), entries, growth, milestones)
    }

    @Test fun jsonRoundTrip() {
        val original = sample()
        val json = ExportFormat.toJson(original, 999)
        val parsed = ExportFormat.fromJson(json)
        assertEquals(original.children, parsed.children)
        assertEquals(original.entries, parsed.entries)
        assertEquals(original.growth, parsed.growth)
        assertEquals(original.milestones, parsed.milestones)
    }

    @Test fun csvRoundTrip() {
        val original = sample()
        val csv = ExportFormat.entriesToCsv(original.entries, mapOf(7L to "Maya"))
        val parsed = ExportFormat.entriesFromCsv(csv)
        assertEquals(3, parsed.size)
        assertEquals("Maya", parsed[0].first)
        assertEquals(EntryType.BREAST, parsed[0].second.type)
        assertEquals("sleepy, \"fussy\"\nsecond line", parsed[0].second.note)
        assertEquals(120.5, parsed[1].second.amountMl!!, 0.001)
        assertEquals(37.2, parsed[2].second.tempC!!, 0.001)
        assertTrue(csv.contains("start_iso"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun badCsvRejected() {
        ExportFormat.entriesFromCsv("a,b,c\n1,2,3\n")
    }
}
