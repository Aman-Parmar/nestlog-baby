package com.singhsec.nestlog.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

object Logic {
    const val ML_PER_OZ = 29.5735
    const val KG_PER_LB = 0.45359237
    const val CM_PER_IN = 2.54

    fun mlToOz(ml: Double): Double = ml / ML_PER_OZ
    fun ozToMl(oz: Double): Double = oz * ML_PER_OZ
    fun kgToLb(kg: Double): Double = kg / KG_PER_LB
    fun lbToKg(lb: Double): Double = lb * KG_PER_LB
    fun cmToIn(cm: Double): Double = cm / CM_PER_IN
    fun inToCm(inches: Double): Double = inches * CM_PER_IN
    fun cToF(c: Double): Double = c * 9.0 / 5.0 + 32.0
    fun fToC(f: Double): Double = (f - 32.0) * 5.0 / 9.0

    fun formatDuration(ms: Long): String {
        val totalMin = (ms.coerceAtLeast(0) / 60_000L)
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            m > 0 -> "${m}m"
            else -> "<1m"
        }
    }

    fun formatClockDuration(ms: Long): String {
        val s = (ms.coerceAtLeast(0) / 1000L)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }

    fun formatAgo(fromMs: Long, nowMs: Long): String {
        val diff = (nowMs - fromMs).coerceAtLeast(0)
        val min = diff / 60_000L
        return when {
            min < 1 -> "just now"
            min < 60 -> "${min}m ago"
            min < 60 * 24 -> {
                val h = min / 60
                val m = min % 60
                if (m == 0L) "${h}h ago" else "${h}h ${m}m ago"
            }
            else -> "${min / (60 * 24)}d ago"
        }
    }

    fun ageLabel(birthEpochDay: Long, today: LocalDate): String {
        val birth = LocalDate.ofEpochDay(birthEpochDay)
        if (birth.isAfter(today)) return "not born yet"
        val days = ChronoUnit.DAYS.between(birth, today)
        val months = ChronoUnit.MONTHS.between(birth, today)
        val years = ChronoUnit.YEARS.between(birth, today)
        return when {
            days < 14 -> if (days == 1L) "1 day old" else "$days days old"
            days < 70 -> "${days / 7} weeks old"
            months < 24 -> if (months == 1L) "1 month old" else "$months months old"
            else -> {
                val remMonths = months - years * 12
                if (remMonths == 0L) "$years years old" else "$years yr $remMonths mo old"
            }
        }
    }

    fun dayStartMs(date: LocalDate, zone: ZoneId): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    /** Overlap of [startMs,endMs] with [fromMs,toMs], in ms. */
    fun overlapMs(startMs: Long, endMs: Long, fromMs: Long, toMs: Long): Long {
        val s = maxOf(startMs, fromMs)
        val e = minOf(endMs, toMs)
        return (e - s).coerceAtLeast(0)
    }

    /**
     * Totals for a window. Instant events count by start time; timed events
     * contribute their overlap with the window (so overnight sleep splits
     * correctly across days). Running timers count up to [nowMs].
     */
    fun totals(entries: List<EntryData>, fromMs: Long, toMs: Long, nowMs: Long): DayTotals {
        var t = DayTotals()
        for (e in entries) {
            val end = e.endMs ?: nowMs
            val inWindow = e.startMs in fromMs until toMs
            val overlap = overlapMs(e.startMs, end, fromMs, toMs)
            when (e.type) {
                // Feed count belongs to the start day; timed duration splits
                // across midnight like sleep/tummy (overnight breastfeed).
                EntryType.BREAST -> if (inWindow || overlap > 0) {
                    t = t.copy(
                        feeds = t.feeds + if (inWindow) 1 else 0,
                        breastMs = t.breastMs + overlap
                    )
                }
                EntryType.BOTTLE -> if (inWindow) {
                    val amount = e.amountMl?.takeIf { it.isFinite() && it > 0 } ?: 0.0
                    t = t.copy(feeds = t.feeds + 1, bottleMl = t.bottleMl + amount)
                }
                EntryType.SOLIDS -> if (inWindow) {
                    t = t.copy(feeds = t.feeds + 1, solids = t.solids + 1)
                }
                EntryType.DIAPER -> if (inWindow) {
                    t = t.copy(
                        diapers = t.diapers + 1,
                        wet = t.wet + if (e.subtype == "wet" || e.subtype == "mixed") 1 else 0,
                        dirty = t.dirty + if (e.subtype == "dirty" || e.subtype == "mixed") 1 else 0
                    )
                }
                EntryType.SLEEP -> if (overlap > 0) {
                    t = t.copy(sleepMs = t.sleepMs + overlap, sleepCount = t.sleepCount + if (inWindow) 1 else 0)
                }
                EntryType.PUMP -> if (inWindow || overlap > 0) {
                    val amount = if (inWindow) {
                        e.amountMl?.takeIf { it.isFinite() && it > 0 } ?: 0.0
                    } else 0.0
                    t = t.copy(pumpMs = t.pumpMs + overlap, pumpMl = t.pumpMl + amount)
                }
                EntryType.TUMMY -> if (overlap > 0) {
                    t = t.copy(tummyMs = t.tummyMs + overlap)
                }
                EntryType.TEMP, EntryType.NOTE -> Unit
            }
        }
        return t
    }

    fun median(values: List<Long>): Long? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid]
        else ((sorted[mid - 1] + sorted[mid]) / 2.0).roundToLong()
    }

    /**
     * Wake-window estimate from the child's own completed sleeps: median awake
     * gap between one sleep ending and the next starting, over the last
     * [lookbackDays]. Needs at least 4 usable gaps; gaps outside 20m..8h are
     * ignored as likely missed logs. This is descriptive arithmetic on the
     * parent's logs, not medical guidance.
     */
    fun wakeEstimate(
        entries: List<EntryData>,
        nowMs: Long,
        lookbackDays: Int = 14
    ): WakeEstimate? {
        val since = nowMs - lookbackDays * 24L * 3600_000L
        val sleeps = entries
            .filter { it.type == EntryType.SLEEP && it.endMs != null && it.endMs >= since }
            .sortedBy { it.startMs }
        if (sleeps.size < 5) return null
        val gaps = mutableListOf<Long>()
        for (i in 0 until sleeps.size - 1) {
            val gap = sleeps[i + 1].startMs - (sleeps[i].endMs ?: continue)
            if (gap in 20 * 60_000L..8 * 3600_000L) gaps.add(gap)
        }
        if (gaps.size < 4) return null
        val typical = median(gaps) ?: return null
        val lastWake = sleeps.maxOf { it.endMs ?: it.startMs }
        // If a sleep is currently running, the "next nap" question is moot.
        if (entries.any { it.type == EntryType.SLEEP && it.endMs == null }) return null
        // Stale estimate: last wake was so long ago that the predicted nap is
        // well past (missed logs / a day away from the app). Showing a past
        // clock time as "next nap" would mislead; hide it instead.
        if (nowMs > lastWake + typical + 60 * 60_000L) return null
        if (lastWake > nowMs) return null
        return WakeEstimate(
            typicalAwakeMs = typical,
            sampleCount = gaps.size,
            lastWakeMs = lastWake,
            nextNapMs = lastWake + typical
        )
    }

    /** Median gap between feed starts, for a gentle "usual interval" hint. */
    fun typicalFeedIntervalMs(entries: List<EntryData>, nowMs: Long): Long? {
        val since = nowMs - 7 * 24L * 3600_000L
        val feeds = entries.filter { it.type.isFeed && it.startMs in since..nowMs }
            .sortedBy { it.startMs }
        if (feeds.size < 5) return null
        val gaps = mutableListOf<Long>()
        for (i in 0 until feeds.size - 1) {
            val gap = feeds[i + 1].startMs - feeds[i].startMs
            if (gap in 30 * 60_000L..8 * 3600_000L) gaps.add(gap)
        }
        if (gaps.size < 4) return null
        return median(gaps)
    }

    data class DayPoint(val date: LocalDate, val totals: DayTotals)

    fun dailySeries(
        entries: List<EntryData>,
        endDate: LocalDate,
        days: Int,
        zone: ZoneId,
        nowMs: Long
    ): List<DayPoint> {
        val out = mutableListOf<DayPoint>()
        for (i in days - 1 downTo 0) {
            val date = endDate.minusDays(i.toLong())
            val from = dayStartMs(date, zone)
            val to = dayStartMs(date.plusDays(1), zone)
            out.add(DayPoint(date, totals(entries, from, to, nowMs)))
        }
        return out
    }

    fun timeLabel(ms: Long, zone: ZoneId): String =
        DateTimeFormatter.ofPattern("h:mm a")
            .format(Instant.ofEpochMilli(ms).atZone(zone))

    fun dateLabel(date: LocalDate): String =
        DateTimeFormatter.ofPattern("EEE, MMM d").format(date)

    fun entrySummary(e: EntryData, imperial: Boolean, nowMs: Long): String {
        val parts = mutableListOf<String>()
        when (e.type) {
            EntryType.BREAST -> {
                parts.add("Breastfeed")
                if (e.leftMs > 0 || e.rightMs > 0) {
                    parts.add("L ${formatDuration(e.leftMs)} · R ${formatDuration(e.rightMs)}")
                } else if (e.side != null) {
                    parts.add(if (e.side == "L") "Left" else "Right")
                }
                parts.add(formatDuration(e.durationMs(nowMs)))
            }
            EntryType.BOTTLE -> {
                parts.add("Bottle")
                e.amountMl?.let { parts.add(amountLabel(it, imperial)) }
                e.subtype?.let { parts.add(if (it == "formula") "formula" else "breast milk") }
            }
            EntryType.SOLIDS -> parts.add(if (e.note.isNotBlank()) "Solids: ${e.note}" else "Solids")
            EntryType.DIAPER -> parts.add(
                when (e.subtype) {
                    "wet" -> "Wet diaper"
                    "dirty" -> "Dirty diaper"
                    "mixed" -> "Wet + dirty diaper"
                    else -> "Diaper"
                }
            )
            EntryType.SLEEP -> {
                parts.add(if (e.endMs == null) "Sleeping" else "Sleep")
                parts.add(formatDuration(e.durationMs(nowMs)))
            }
            EntryType.PUMP -> {
                parts.add("Pumping")
                e.amountMl?.let { parts.add(amountLabel(it, imperial)) }
                parts.add(formatDuration(e.durationMs(nowMs)))
            }
            EntryType.TUMMY -> {
                parts.add("Tummy time")
                parts.add(formatDuration(e.durationMs(nowMs)))
            }
            EntryType.TEMP -> {
                parts.add("Temperature")
                e.tempC?.let {
                    parts.add(
                        if (imperial) "%.1f°F".format(cToF(it)) else "%.1f°C".format(it)
                    )
                }
            }
            EntryType.NOTE -> parts.add(if (e.note.isNotBlank()) e.note else "Note")
        }
        if (e.note.isNotBlank() && e.type != EntryType.SOLIDS && e.type != EntryType.NOTE) {
            parts.add(e.note)
        }
        return parts.joinToString(" · ")
    }

    fun amountLabel(ml: Double, imperial: Boolean): String =
        if (imperial) "%.1f oz".format(mlToOz(ml)) else "${ml.roundToLong()} ml"

    fun weightLabel(kg: Double, imperial: Boolean): String =
        if (imperial) "%.1f lb".format(kgToLb(kg)) else "%.2f kg".format(kg)

    fun lengthLabel(cm: Double, imperial: Boolean): String =
        if (imperial) "%.1f in".format(cmToIn(cm)) else "%.1f cm".format(cm)
}
