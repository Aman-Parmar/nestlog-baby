package com.singhsec.nestlog

import com.android.billingclient.api.Purchase
import com.singhsec.nestlog.billing.BillingLogic
import com.singhsec.nestlog.billing.Products
import com.singhsec.nestlog.core.ChildData
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.core.ExportFormat
import com.singhsec.nestlog.core.GrowthData
import com.singhsec.nestlog.core.Logic
import com.singhsec.nestlog.core.MILESTONES
import com.singhsec.nestlog.export.PdfSummary
import com.singhsec.nestlog.work.FeedReminderWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Exhaustive functional QA: pure-logic layer for every user-facing function. */
class QaExhaustiveLogicTest {
    private val zone: ZoneId = ZoneId.of("America/New_York")
    private val day: LocalDate = LocalDate.of(2026, 12, 20)
    private fun at(h: Int, m: Int = 0, plusDays: Long = 0, base: LocalDate = day): Long =
        base.plusDays(plusDays).atTime(h, m).atZone(zone).toInstant().toEpochMilli()
    private fun entry(
        type: EntryType, start: Long, end: Long? = null, amount: Double? = null,
        subtype: String? = null, side: String? = null, note: String = "",
        temp: Double? = null, left: Long = 0, right: Long = 0
    ) = EntryData(
        childId = 1, type = type, startMs = start, endMs = end, amountMl = amount,
        subtype = subtype, side = side, note = note, tempC = temp,
        leftMs = left, rightMs = right
    )

    // ---- formatting / conversions / age ----
    @Test fun formatEdges() {
        assertEquals("<1m", Logic.formatDuration(0))
        assertEquals("<1m", Logic.formatDuration(-5_000))
        assertEquals("<1m", Logic.formatDuration(59_999))
        assertEquals("1m", Logic.formatDuration(60_000))
        assertEquals("1h", Logic.formatDuration(3_600_000))
        assertEquals("25h 1m", Logic.formatDuration(25 * 3_600_000L + 60_000))
        assertEquals("0:00", Logic.formatClockDuration(0))
        assertEquals("0:00", Logic.formatClockDuration(-1))
        assertEquals("59:59", Logic.formatClockDuration(3_599_000))
        assertEquals("1:00:00", Logic.formatClockDuration(3_600_000))
        assertEquals("just now", Logic.formatAgo(10_000, 5_000)) // future
        assertEquals("59m ago", Logic.formatAgo(0, 59 * 60_000L))
        assertEquals("1h ago", Logic.formatAgo(0, 60 * 60_000L))
        assertEquals("1d ago", Logic.formatAgo(0, 24 * 3600_000L))
        assertEquals("3d ago", Logic.formatAgo(0, 3 * 24 * 3600_000L + 5 * 3600_000L))
    }

    @Test fun labelsImperialMetric() {
        assertEquals("120 ml", Logic.amountLabel(120.4, false))
        assertEquals("4.1 oz", Logic.amountLabel(120.0, true))
        assertEquals("6.50 kg", Logic.weightLabel(6.5, false))
        assertEquals("14.3 lb", Logic.weightLabel(6.5, true))
        assertEquals("65.0 cm", Logic.lengthLabel(65.0, false))
        assertEquals("25.6 in", Logic.lengthLabel(65.0, true))
        assertEquals("3:05 PM", Logic.timeLabel(at(15, 5), zone))
        assertEquals("12:00 AM", Logic.timeLabel(at(0, 0), zone))
    }

    @Test fun ageEdges() {
        val b = LocalDate.of(2026, 12, 20).toEpochDay()
        assertEquals("0 days old", Logic.ageLabel(b, day))
        assertEquals("1 day old", Logic.ageLabel(b, day.plusDays(1)))
        assertEquals("13 days old", Logic.ageLabel(b, day.plusDays(13)))
        assertEquals("2 weeks old", Logic.ageLabel(b, day.plusDays(14)))
        assertEquals("not born yet", Logic.ageLabel(b + 1, day))
        assertEquals("7 weeks old", Logic.ageLabel(b, day.plusMonths(1).plusDays(20)))
        assertEquals("3 months old", Logic.ageLabel(b, day.plusMonths(3)))
        assertEquals("2 years old", Logic.ageLabel(b, day.plusYears(2)))
    }

    @Test fun entryTypeClassification() {
        assertTrue(EntryType.BREAST.isFeed && EntryType.BOTTLE.isFeed && EntryType.SOLIDS.isFeed)
        assertFalse(EntryType.DIAPER.isFeed || EntryType.SLEEP.isFeed || EntryType.PUMP.isFeed)
        assertTrue(
            EntryType.BREAST.isTimer && EntryType.SLEEP.isTimer &&
                EntryType.PUMP.isTimer && EntryType.TUMMY.isTimer
        )
        assertFalse(EntryType.BOTTLE.isTimer || EntryType.DIAPER.isTimer || EntryType.TEMP.isTimer)
        assertEquals(EntryType.NOTE, EntryType.fromName("BOGUS"))
        assertEquals(EntryType.SLEEP, EntryType.fromName("SLEEP"))
        assertEquals(20, MILESTONES.size)
        assertEquals(20, MILESTONES.map { it.key }.toSet().size)
    }

    @Test fun entrySummaryEveryType() {
        val now = at(12)
        assertTrue(Logic.entrySummary(entry(EntryType.BREAST, at(11), at(11, 20), side = "L", left = 12 * 60_000, right = 8 * 60_000), false, now).contains("L 12m"))
        assertTrue(Logic.entrySummary(entry(EntryType.BREAST, at(11), at(11, 20), side = "R"), false, now).contains("Right"))
        assertTrue(Logic.entrySummary(entry(EntryType.BOTTLE, at(11), amount = 120.0, subtype = "formula"), true, now).contains("4.1 oz"))
        assertTrue(Logic.entrySummary(entry(EntryType.BOTTLE, at(11), amount = 90.0, subtype = "breastmilk"), false, now).contains("breast milk"))
        assertEquals("Solids: pear", Logic.entrySummary(entry(EntryType.SOLIDS, at(11), note = "pear"), false, now))
        assertEquals("Solids", Logic.entrySummary(entry(EntryType.SOLIDS, at(11)), false, now))
        assertEquals("Wet diaper", Logic.entrySummary(entry(EntryType.DIAPER, at(11), subtype = "wet"), false, now))
        assertEquals("Dirty diaper", Logic.entrySummary(entry(EntryType.DIAPER, at(11), subtype = "dirty"), false, now))
        assertEquals("Wet + dirty diaper", Logic.entrySummary(entry(EntryType.DIAPER, at(11), subtype = "mixed"), false, now))
        assertEquals("Diaper", Logic.entrySummary(entry(EntryType.DIAPER, at(11)), false, now))
        assertTrue(Logic.entrySummary(entry(EntryType.SLEEP, at(11), null), false, now).startsWith("Sleeping"))
        assertTrue(Logic.entrySummary(entry(EntryType.PUMP, at(11), at(11, 15), amount = 90.0), false, now).contains("90 ml"))
        assertTrue(Logic.entrySummary(entry(EntryType.TUMMY, at(11), at(11, 10)), false, now).contains("10m"))
        assertTrue(Logic.entrySummary(entry(EntryType.TEMP, at(11), temp = 37.0), true, now).contains("98.6°F"))
        assertTrue(Logic.entrySummary(entry(EntryType.TEMP, at(11), temp = 37.25), false, now).contains("37.3°C") ||
            Logic.entrySummary(entry(EntryType.TEMP, at(11), temp = 37.25), false, now).contains("37.2°C"))
        assertEquals("hello", Logic.entrySummary(entry(EntryType.NOTE, at(11), note = "hello"), false, now))
        assertEquals("Note", Logic.entrySummary(entry(EntryType.NOTE, at(11)), false, now))
        // Note appended once for other types, not duplicated for solids/note.
        val s = Logic.entrySummary(entry(EntryType.DIAPER, at(11), subtype = "wet", note = "rash"), false, now)
        assertEquals(1, s.split("rash").size - 1)
    }

    // ---- totals ----
    @Test fun totalsAllTypesAndBoundaries() {
        val from = Logic.dayStartMs(day, zone); val to = Logic.dayStartMs(day.plusDays(1), zone)
        val entries = listOf(
            entry(EntryType.BOTTLE, from, amount = 100.0),               // at start: in
            entry(EntryType.BOTTLE, to, amount = 100.0),                 // at end: out
            entry(EntryType.SOLIDS, at(9)),
            entry(EntryType.PUMP, at(23, 50), at(0, 20, 1), amount = 80.0),
            entry(EntryType.TUMMY, at(10), at(10, 12)),
            entry(EntryType.TEMP, at(11), temp = 37.0),
            entry(EntryType.NOTE, at(11), note = "x"),
            entry(EntryType.BOTTLE, at(12), amount = Double.NaN),
            entry(EntryType.BOTTLE, at(13), amount = -50.0),
            entry(EntryType.DIAPER, at(14), subtype = "dirty")
        )
        val t = Logic.totals(entries, from, to, at(20))
        assertEquals(4, t.feeds) // bottle@from, solids, NaN bottle, negative bottle; pump is not a feed
        assertEquals(100.0, t.bottleMl, 0.001)
        assertEquals(1, t.solids)
        assertEquals(10 * 60_000L, t.pumpMs) // 23:50->midnight today
        assertEquals(80.0, t.pumpMl, 0.001) // amount on start day
        assertEquals(12 * 60_000L, t.tummyMs)
        assertEquals(1, t.dirty); assertEquals(0, t.wet)
        // Next day: pump remainder, no amount double-count.
        val t2 = Logic.totals(entries, to, Logic.dayStartMs(day.plusDays(2), zone), at(20, 0, 1))
        assertEquals(20 * 60_000L, t2.pumpMs)
        assertEquals(0.0, t2.pumpMl, 0.001)
        assertEquals(1, t2.feeds) // bottle exactly at midnight belongs to next day
    }

    @Test fun totalsEmptyAndRunningFuture() {
        val from = Logic.dayStartMs(day, zone); val to = Logic.dayStartMs(day.plusDays(1), zone)
        assertEquals(0, Logic.totals(emptyList(), from, to, at(12)).feeds)
        // Running timer started yesterday counts overlap up to now.
        val t = Logic.totals(listOf(entry(EntryType.SLEEP, at(23, 0, -1), null)), from, to, at(7))
        assertEquals(7 * 3600_000L, t.sleepMs)
        assertEquals(0, t.sleepCount)
        // Zero-length and inverted entries contribute nothing.
        val t2 = Logic.totals(
            listOf(entry(EntryType.SLEEP, at(10), at(10)), entry(EntryType.TUMMY, at(11), at(10))),
            from, to, at(12)
        )
        assertEquals(0L, t2.sleepMs); assertEquals(0L, t2.tummyMs)
    }

    @Test fun dstDays() {
        // US spring forward 2026-03-08 (23h day), fall back 2026-11-01 (25h day).
        val spring = LocalDate.of(2026, 3, 8)
        val sFrom = Logic.dayStartMs(spring, zone); val sTo = Logic.dayStartMs(spring.plusDays(1), zone)
        assertEquals(23 * 3600_000L, sTo - sFrom)
        val sleep = entry(
            EntryType.SLEEP,
            spring.minusDays(1).atTime(22, 0).atZone(zone).toInstant().toEpochMilli(),
            spring.atTime(7, 0).atZone(zone).toInstant().toEpochMilli()
        )
        // 00:00->07:00 wall on spring day = 6 real hours.
        assertEquals(6 * 3600_000L, Logic.totals(listOf(sleep), sFrom, sTo, sTo).sleepMs)
        val fall = LocalDate.of(2026, 11, 1)
        val fFrom = Logic.dayStartMs(fall, zone); val fTo = Logic.dayStartMs(fall.plusDays(1), zone)
        assertEquals(25 * 3600_000L, fTo - fFrom)
        val series = Logic.dailySeries(listOf(sleep), spring, 3, zone, sTo)
        assertEquals(3, series.size)
        assertEquals(spring, series.last().date)
    }

    @Test fun overlapMath() {
        assertEquals(50L, Logic.overlapMs(0, 100, 50, 200))
        assertEquals(0L, Logic.overlapMs(0, 100, 100, 200))
        assertEquals(100L, Logic.overlapMs(0, 100, -50, 200))
        assertEquals(0L, Logic.overlapMs(100, 50, 0, 200))
    }

    // ---- wake / feed interval ----
    private fun sleepsWithGaps(gapsMin: List<Long>, endDaysAgo: Long = 1): List<EntryData> {
        val out = mutableListOf<EntryData>()
        var cursor = at(6, 0, -endDaysAgo - 2)
        out.add(entry(EntryType.SLEEP, cursor, cursor + 3600_000L))
        cursor += 3600_000L
        for (g in gapsMin) {
            val start = cursor + g * 60_000L
            out.add(entry(EntryType.SLEEP, start, start + 3600_000L))
            cursor = start + 3600_000L
        }
        return out
    }

    @Test fun wakeEstimateFiltersAndEdges() {
        // Outlier gaps (5m, 20h) ignored; median of usable.
        val entries = sleepsWithGaps(listOf(120, 5, 130, 1200, 110, 120))
        val lastWake = entries.last().endMs!!
        val est = Logic.wakeEstimate(entries, lastWake + 600_000L)
        assertTrue(est != null)
        assertEquals(4, est!!.sampleCount)
        // Future last wake hides estimate.
        assertNull(Logic.wakeEstimate(entries, lastWake - 3600_000L))
        // Exactly at stale boundary +1m hides.
        assertNull(Logic.wakeEstimate(entries, lastWake + est.typicalAwakeMs + 61 * 60_000L))
        // Too few usable gaps.
        assertNull(Logic.wakeEstimate(sleepsWithGaps(listOf(120, 120, 5, 5)), at(12)))
        assertNull(Logic.wakeEstimate(emptyList(), at(12)))
    }

    @Test fun feedIntervalFiltersAndFuture() {
        val feeds = (0 until 6).map { entry(EntryType.BOTTLE, at(1) + it * 3 * 3600_000L, amount = 100.0) }
        assertEquals(3 * 3600_000L, Logic.typicalFeedIntervalMs(feeds, at(20)))
        // A future-dated feed must not create a bogus gap.
        val withFuture = feeds + entry(EntryType.BOTTLE, at(20) + 10 * 3600_000L, amount = 100.0)
        assertEquals(3 * 3600_000L, Logic.typicalFeedIntervalMs(withFuture, at(20)))
        // Clustered feeds (<30m gaps) filtered out -> not enough samples.
        val clustered = (0 until 6).map { entry(EntryType.BREAST, at(1) + it * 10 * 60_000L, at(1) + it * 10 * 60_000L + 300_000) }
        assertNull(Logic.typicalFeedIntervalMs(clustered, at(20)))
        assertNull(Logic.typicalFeedIntervalMs(feeds.take(4), at(20)))
        // Old feeds outside 7d lookback ignored.
        val old = (0 until 6).map { entry(EntryType.BOTTLE, at(1, 0, -10) + it * 3 * 3600_000L, amount = 1.0) }
        assertNull(Logic.typicalFeedIntervalMs(old, at(20)))
    }

    // ---- export / import ----
    @Test fun jsonUnicodeAndNonFinite() {
        val bundle = ExportFormat.Bundle(
            listOf(ChildData(1, "Zoë 🌙 \"q\" \\ /", 20000, 1, 5)),
            listOf(
                entry(EntryType.NOTE, 1000, note = "line1\nline2\t émoji 🍼"),
                entry(EntryType.BOTTLE, 2000, amount = Double.NaN),
                entry(EntryType.TEMP, 3000, temp = Double.POSITIVE_INFINITY)
            ),
            listOf(GrowthData(1, 1, 4000, Double.NaN, 60.0, null)),
            listOf(Triple(1L, "smile", 5000L))
        )
        val json = ExportFormat.toJson(bundle, 1)
        assertFalse(json.contains("NaN")); assertFalse(json.contains("Infinity"))
        val parsed = ExportFormat.fromJson(json)
        assertEquals("Zoë 🌙 \"q\" \\ /", parsed.children[0].name)
        assertEquals(bundle.entries[0].note, parsed.entries[0].note)
        assertNull(parsed.entries[1].amountMl)
        assertNull(parsed.entries[2].tempC)
        assertNull(parsed.growth[0].weightKg)
        assertEquals(60.0, parsed.growth[0].heightCm!!, 0.001)
    }

    @Test fun jsonImportToleratesAndSanitizesMore() {
        // Missing optional fields, unknown type, orphan refs kept at parse level,
        // huge note truncated, side/subtype whitelists, source whitelist.
        val json = """{"app":"nesthaven","children":[{"id":3,"name":"  Ada  "}],
          "entries":[
            {"childId":3,"type":"WIGGLE","startMs":-5,"side":"X","subtype":"wet","source":"evil","note":"${"x".repeat(3000)}"},
            {"childId":99,"type":"DIAPER","startMs":100,"subtype":"mixed","leftMs":999999999},
            {"childId":3,"type":"BREAST","startMs":200,"side":"R"}],
          "growth":[{"childId":3,"atMs":-1,"weightKg":0,"headCm":50}],
          "milestones":[{"childId":3,"key":"smile","doneAtMs":-9}]}"""
        val b = ExportFormat.fromJson(json)
        assertEquals("Ada", b.children[0].name)
        assertEquals(EntryType.NOTE, b.entries[0].type)
        assertEquals(0L, b.entries[0].startMs)
        assertNull(b.entries[0].side); assertNull(b.entries[0].subtype)
        assertEquals("import", b.entries[0].source)
        assertEquals(2000, b.entries[0].note.length)
        assertEquals("mixed", b.entries[1].subtype)
        assertEquals(24 * 3600_000L, b.entries[1].leftMs)
        assertEquals("R", b.entries[2].side)
        assertNull(b.growth[0].weightKg); assertEquals(50.0, b.growth[0].headCm!!, 0.001)
        assertEquals(0L, b.milestones[0].third)
        // Entries-only and children-only files accepted; empty/garbage rejected.
        assertEquals(0, ExportFormat.fromJson("""{"entries":[]}""").children.size)
        for (bad in listOf("", "not json", "[]", "123", """{"app":"nesthaven"}""")) {
            try { ExportFormat.fromJson(bad); fail("should reject: $bad") }
            catch (expected: IllegalArgumentException) { }
        }
    }

    @Test fun csvEdges() {
        // CRLF, quoted commas/quotes/newlines, blank rows, short rows, unknown child name.
        val csv = "child,type,start_ms,end_ms,amount_ml,side,subtype,temp_c,left_ms,right_ms,note,source\r\n" +
            "\"Maya, Jr.\",BOTTLE,1000,,120,,formula,,,,\"said \"\"hi\"\"\",phone\r\n" +
            "\r\n" +
            "Maya,DIAPER,2000,,,,wet,,,,,watch\r\n" +
            "Maya,BOGUS,3000,,,,,,,,,,\r\n" +
            "Maya,BOTTLE,notanumber,,,,,,,,,,\r\n"
        val rows = ExportFormat.entriesFromCsv(csv)
        assertEquals(3, rows.size)
        assertEquals("Maya, Jr.", rows[0].first)
        assertEquals("said \"hi\"", rows[0].second.note)
        assertEquals(EntryType.NOTE, rows[2].second.type)
        assertEquals("import", rows[0].second.source)
        // Header-only and empty.
        assertEquals(0, ExportFormat.entriesFromCsv("child,type,start_ms\n").size)
        assertEquals(0, ExportFormat.entriesFromCsv("").size)
        // Export sorted by start, unknown child id as name.
        val out = ExportFormat.entriesToCsv(
            listOf(entry(EntryType.NOTE, 2000), entry(EntryType.NOTE, 1000)), emptyMap()
        )
        assertTrue(out.indexOf(",1000,") < out.indexOf(",2000,"))
        // parseCsv quoted newline cell.
        val parsed = ExportFormat.parseCsv("a,\"b\nc\",d\n1,2,3")
        assertEquals("b\nc", parsed[0][1]); assertEquals(2, parsed.size)
    }

    // ---- billing logic ----
    @Test fun billingEntitlement() {
        val purchased = Purchase.PurchaseState.PURCHASED
        val pending = Purchase.PurchaseState.PENDING
        assertTrue(BillingLogic.isPro(listOf(listOf(Products.ANNUAL) to purchased)))
        assertTrue(BillingLogic.isPro(listOf(listOf(Products.LIFETIME) to purchased)))
        assertTrue(BillingLogic.isPro(listOf(listOf("other", Products.MONTHLY) to purchased)))
        assertFalse(BillingLogic.isPro(listOf(listOf(Products.ANNUAL) to pending)))
        assertFalse(BillingLogic.isPro(listOf(listOf("someone_elses") to purchased)))
        assertFalse(BillingLogic.isPro(emptyList()))
    }

    @Test fun billingOfferPickAndPeriods() {
        // Annual: trial offer (0 phase) preferred wherever it sits.
        assertEquals(1, BillingLogic.pickOfferIndex(Products.ANNUAL, listOf(listOf(39990000L), listOf(0L, 39990000L))))
        assertEquals(0, BillingLogic.pickOfferIndex(Products.ANNUAL, listOf(listOf(0L, 39990000L), listOf(39990000L))))
        assertEquals(0, BillingLogic.pickOfferIndex(Products.ANNUAL, listOf(listOf(39990000L))))
        // Monthly/lifetime: plain offer preferred over trial offer.
        assertEquals(1, BillingLogic.pickOfferIndex(Products.MONTHLY, listOf(listOf(0L, 6990000L), listOf(6990000L))))
        assertEquals(0, BillingLogic.pickOfferIndex(Products.MONTHLY, listOf(listOf(6990000L))))
        assertEquals(-1, BillingLogic.pickOfferIndex(Products.ANNUAL, emptyList()))
        assertEquals("per month", BillingLogic.periodLabel("P1M"))
        assertEquals("per year", BillingLogic.periodLabel("P1Y"))
        assertEquals("P3M", BillingLogic.periodLabel("P3M"))
        assertEquals("", BillingLogic.periodLabel(null))
        assertEquals(
            listOf(Products.MONTHLY, Products.ANNUAL, Products.LIFETIME), Products.ALL
        )
    }

    // ---- reminder logic ----
    @Test fun reminderLogic() {
        val interval = 3 * 3600_000L
        assertTrue(FeedReminderWorker.shouldNotify(0, interval, interval))
        assertTrue(FeedReminderWorker.shouldNotify(0, interval - 5 * 60_000L, interval))
        assertFalse(FeedReminderWorker.shouldNotify(0, interval - 6 * 60_000L, interval))
        assertFalse(FeedReminderWorker.shouldNotify(1000, 1000, interval))
        assertEquals(interval, FeedReminderWorker.delayMs(null, 5000, interval))
        assertEquals(3600_000L, FeedReminderWorker.delayMs(0, 2 * 3600_000L, interval))
        assertEquals(60_000L, FeedReminderWorker.delayMs(0, 10 * 3600_000L, interval)) // overdue floor
    }

    // ---- PDF lines ----
    @Test fun pdfSummaryLines() {
        val child = ChildData(1, "Maya", day.minusDays(74).toEpochDay())
        val entries = listOf(
            entry(EntryType.BOTTLE, at(9), amount = 120.0, subtype = "formula"),
            entry(EntryType.DIAPER, at(10), subtype = "mixed"),
            entry(EntryType.SLEEP, at(22, 0, -1), at(6)),
            entry(EntryType.TEMP, at(11), temp = 37.4, note = "after nap")
        )
        val growth = listOf(GrowthData(1, 1, at(9, 0, -2), 5.6, 59.5, 39.8))
        val lines = PdfSummary.summaryLines(child, entries, growth, false, zone, day, at(18))
        val texts = lines.map { it.first }
        assertTrue(texts[0].contains("Maya"))
        assertTrue(texts.any { it == "Last 7 days" })
        assertTrue(texts.any { it.contains("1 feeds") && it.contains("120 ml") })
        assertTrue(texts.any { it == "Growth log" })
        assertTrue(texts.any { it.contains("5.60 kg") })
        assertTrue(texts.any { it.contains("37.4°C") && it.contains("after nap") })
        assertTrue(texts.any { it == "Recent entries" })
        val imperial = PdfSummary.summaryLines(child, entries, growth, true, zone, day, at(18))
            .map { it.first }
        assertTrue(imperial.any { it.contains("99.3°F") })
        assertTrue(imperial.any { it.contains("lb") })
        // Empty log still produces a valid summary skeleton.
        val empty = PdfSummary.summaryLines(child, emptyList(), emptyList(), false, zone, day, at(18))
        assertTrue(empty.map { it.first }.any { it == "Last 30 days (totals)" })
        assertFalse(empty.map { it.first }.any { it == "Growth log" })
    }
}
