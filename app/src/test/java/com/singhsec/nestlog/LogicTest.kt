package com.singhsec.nestlog

import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.core.Logic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class LogicTest {
    private val zone: ZoneId = ZoneId.of("America/New_York")
    private val day: LocalDate = LocalDate.of(2026, 12, 20)
    private fun at(h: Int, m: Int = 0, plusDays: Long = 0): Long =
        day.plusDays(plusDays).atTime(h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun conversionsRoundTrip() {
        assertEquals(120.0, Logic.ozToMl(Logic.mlToOz(120.0)), 0.001)
        assertEquals(4.057, Logic.mlToOz(120.0), 0.01)
        assertEquals(6.5, Logic.lbToKg(Logic.kgToLb(6.5)), 0.001)
        assertEquals(65.0, Logic.inToCm(Logic.cmToIn(65.0)), 0.001)
        assertEquals(98.6, Logic.cToF(37.0), 0.01)
        assertEquals(37.0, Logic.fToC(98.6), 0.01)
    }

    @Test fun durationFormatting() {
        assertEquals("1h 5m", Logic.formatDuration(65 * 60_000L))
        assertEquals("45m", Logic.formatDuration(45 * 60_000L))
        assertEquals("2h", Logic.formatDuration(120 * 60_000L))
        assertEquals("1:05:09", Logic.formatClockDuration(3909_000L))
        assertEquals("5:09", Logic.formatClockDuration(309_000L))
        assertEquals("just now", Logic.formatAgo(1000, 30_000))
        assertEquals("2h 15m ago", Logic.formatAgo(0, 135 * 60_000L))
    }

    @Test fun ageLabels() {
        val birth = LocalDate.of(2026, 10, 1).toEpochDay()
        assertEquals("10 days old", Logic.ageLabel(birth, LocalDate.of(2026, 10, 11)))
        assertEquals("4 weeks old", Logic.ageLabel(birth, LocalDate.of(2026, 10, 29)))
        assertEquals("3 months old", Logic.ageLabel(birth, LocalDate.of(2027, 1, 1)))
        assertEquals("2 yr 3 mo old", Logic.ageLabel(birth, LocalDate.of(2029, 1, 1)))
    }

    @Test fun dayTotalsSplitOvernightSleep() {
        val entries = listOf(
            // Sleep 22:00 previous day -> 06:00 this day: 6h counts today.
            EntryData(childId = 1, type = EntryType.SLEEP, startMs = at(22, 0, -1), endMs = at(6)),
            EntryData(childId = 1, type = EntryType.BOTTLE, startMs = at(7), amountMl = 120.0, subtype = "formula"),
            EntryData(childId = 1, type = EntryType.BREAST, startMs = at(10), endMs = at(10, 20)),
            EntryData(childId = 1, type = EntryType.DIAPER, startMs = at(8), subtype = "mixed"),
            EntryData(childId = 1, type = EntryType.DIAPER, startMs = at(12), subtype = "wet"),
            EntryData(childId = 1, type = EntryType.SLEEP, startMs = at(13), endMs = at(14, 30)),
            EntryData(childId = 1, type = EntryType.BOTTLE, startMs = at(9, 0, 1), amountMl = 999.0)
        )
        val from = Logic.dayStartMs(day, zone)
        val to = Logic.dayStartMs(day.plusDays(1), zone)
        val t = Logic.totals(entries, from, to, at(20))
        assertEquals(2, t.feeds)
        assertEquals(120.0, t.bottleMl, 0.001)
        assertEquals(20 * 60_000L, t.breastMs)
        assertEquals(2, t.diapers)
        assertEquals(2, t.wet)
        assertEquals(1, t.dirty)
        assertEquals((6 * 60 + 90) * 60_000L, t.sleepMs)
        assertEquals(1, t.sleepCount)
    }

    @Test fun runningTimerCountsToNow() {
        val entries = listOf(
            EntryData(childId = 1, type = EntryType.SLEEP, startMs = at(13), endMs = null)
        )
        val from = Logic.dayStartMs(day, zone)
        val to = Logic.dayStartMs(day.plusDays(1), zone)
        val t = Logic.totals(entries, from, to, at(14))
        assertEquals(60 * 60_000L, t.sleepMs)
    }

    @Test fun wakeEstimateFromOwnLogs() {
        val entries = mutableListOf<EntryData>()
        // 6 sleeps, awake gaps of ~2h each.
        var cursor = at(0, 0, -3)
        repeat(6) {
            val start = cursor
            val end = start + 90 * 60_000L
            entries.add(EntryData(childId = 1, type = EntryType.SLEEP, startMs = start, endMs = end))
            cursor = end + 120 * 60_000L
        }
        val now = entries.last().endMs!! + 30 * 60_000L
        val est = Logic.wakeEstimate(entries, now)
        assertNotNull(est)
        assertEquals(120 * 60_000L, est!!.typicalAwakeMs)
        assertEquals(5, est.sampleCount)
        assertEquals(entries.last().endMs!! + 120 * 60_000L, est.nextNapMs)
    }

    @Test fun wakeEstimateNeedsEnoughDataAndNoRunningSleep() {
        val few = listOf(
            EntryData(childId = 1, type = EntryType.SLEEP, startMs = at(1), endMs = at(2)),
            EntryData(childId = 1, type = EntryType.SLEEP, startMs = at(4), endMs = at(5))
        )
        assertNull(Logic.wakeEstimate(few, at(6)))
        val many = mutableListOf<EntryData>()
        var cursor = at(0, 0, -2)
        repeat(6) {
            many.add(EntryData(childId = 1, type = EntryType.SLEEP, startMs = cursor, endMs = cursor + 3600_000L))
            cursor += 3 * 3600_000L
        }
        many.add(EntryData(childId = 1, type = EntryType.SLEEP, startMs = cursor, endMs = null))
        assertNull(Logic.wakeEstimate(many, cursor + 600_000L))
    }

    @Test fun medianAndFeedInterval() {
        assertEquals(3L, Logic.median(listOf(1, 3, 5)))
        assertEquals(3L, Logic.median(listOf(1, 2, 4, 5)))
        assertNull(Logic.median(emptyList()))
        val feeds = (0 until 6).map {
            EntryData(childId = 1, type = EntryType.BOTTLE, startMs = at(1) + it * 3 * 3600_000L, amountMl = 100.0)
        }
        assertEquals(3 * 3600_000L, Logic.typicalFeedIntervalMs(feeds, at(20)))
    }

    @Test fun dailySeriesLength() {
        val series = Logic.dailySeries(emptyList(), day, 7, zone, at(12))
        assertEquals(7, series.size)
        assertTrue(series.first().date.isBefore(series.last().date))
        assertEquals(day, series.last().date)
    }
}
