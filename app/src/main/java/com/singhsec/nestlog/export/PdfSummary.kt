package com.singhsec.nestlog.export

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.singhsec.nestlog.core.ChildData
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.GrowthData
import com.singhsec.nestlog.core.Logic
import java.io.OutputStream
import java.time.LocalDate
import java.time.ZoneId

/**
 * Pediatrician-visit summary PDF, generated on-device with PdfDocument.
 * Facts from the parent's logs only; no interpretation.
 */
object PdfSummary {

    fun write(
        out: OutputStream,
        child: ChildData,
        entries: List<EntryData>,
        growth: List<GrowthData>,
        imperial: Boolean,
        zone: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zone),
        nowMs: Long = System.currentTimeMillis()
    ) {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 at 72dpi
        val pageHeight = 842
        val margin = 48f
        val title = Paint().apply { textSize = 20f; isFakeBoldText = true }
        val heading = Paint().apply { textSize = 13f; isFakeBoldText = true }
        val body = Paint().apply { textSize = 11f }
        val small = Paint().apply { textSize = 9f; color = 0xFF666666.toInt() }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin + 20f

        fun newPageIfNeeded(lines: Int = 1) {
            if (y + lines * 16f > pageHeight - margin) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                )
                canvas = page.canvas
                y = margin + 20f
            }
        }
        fun line(text: String, paint: Paint = body, gap: Float = 16f) {
            newPageIfNeeded()
            // Long names/notes must not run off the page or break lines.
            val flat = text.replace(Regex("\\s+"), " ").trim()
            val maxWidth = pageWidth - margin * 2
            val shown = if (paint.measureText(flat) <= maxWidth) {
                flat
            } else {
                val count = paint.breakText(flat, true, maxWidth - paint.measureText("…"), null)
                flat.take(count.coerceAtLeast(0)).trimEnd() + "…"
            }
            canvas.drawText(shown, margin, y, paint)
            y += gap
        }

        for ((text, level, gap) in summaryLines(child, entries, growth, imperial, zone, today, nowMs)) {
            val paint = when (level) { 0 -> title; 1 -> heading; 3 -> small; else -> body }
            line(text, paint, gap)
        }

        try {
            doc.finishPage(page)
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    /** (text, level, gapAfter) — level 0 title, 1 heading, 2 body, 3 small. Pure, unit-tested. */
    internal fun summaryLines(
        child: ChildData,
        entries: List<EntryData>,
        growth: List<GrowthData>,
        imperial: Boolean,
        zone: ZoneId,
        today: LocalDate,
        nowMs: Long
    ): List<Triple<String, Int, Float>> {
        val out = mutableListOf<Triple<String, Int, Float>>()
        fun add(text: String, level: Int = 2, gap: Float = 16f) {
            out.add(Triple(text, level, gap))
        }
    add("Nesthaven summary for ${child.name}", 0, 26f)
    add(
        "Born ${LocalDate.ofEpochDay(child.birthEpochDay)} · ${Logic.ageLabel(child.birthEpochDay, today)} · " +
            "generated $today",
        small, 24f
    )
    add(
        "Parent-kept logbook export. Tracking only; not medical advice or diagnosis.",
        small, 28f
    )

    add("Last 7 days", 1, 20f)
    val series = Logic.dailySeries(entries, today, 7, zone, nowMs)
    for (point in series) {
        val t = point.totals
        val bottle = if (t.bottleMl > 0) " · bottle ${Logic.amountLabel(t.bottleMl, imperial)}" else ""
        val breast = if (t.breastMs > 0) " · breast ${Logic.formatDuration(t.breastMs)}" else ""
        add(
            "${Logic.dateLabel(point.date)}: ${t.feeds} feeds$bottle$breast · " +
                "${t.diapers} diapers (${t.wet} wet, ${t.dirty} dirty) · " +
                "sleep ${Logic.formatDuration(t.sleepMs)}"
        )
    }
    add("", 2, 10f)

    val last30 = Logic.totals(
        entries,
        Logic.dayStartMs(today.minusDays(29), zone),
        Logic.dayStartMs(today.plusDays(1), zone),
        nowMs
    )
    add("Last 30 days (totals)", 1, 20f)
    add(
        "${last30.feeds} feeds · bottle ${Logic.amountLabel(last30.bottleMl, imperial)} · " +
            "breast ${Logic.formatDuration(last30.breastMs)} · ${last30.diapers} diapers · " +
            "sleep ${Logic.formatDuration(last30.sleepMs)}"
    )
    add("", 2, 10f)

    if (growth.isNotEmpty()) {
        add("Growth log", 1, 20f)
        for (g in growth.sortedBy { it.atMs }.takeLast(12)) {
            val date = java.time.Instant.ofEpochMilli(g.atMs).atZone(zone).toLocalDate()
            val parts = mutableListOf<String>()
            g.weightKg?.let { parts.add("weight ${Logic.weightLabel(it, imperial)}") }
            g.heightCm?.let { parts.add("height ${Logic.lengthLabel(it, imperial)}") }
            g.headCm?.let { parts.add("head ${Logic.lengthLabel(it, imperial)}") }
            if (parts.isNotEmpty()) add("$date: ${parts.joinToString(" · ")}")
        }
        add("", 2, 10f)
    }

    val temps = entries.filter { it.tempC != null }.sortedByDescending { it.startMs }.take(5)
    if (temps.isNotEmpty()) {
        add("Recent temperature logs", 1, 20f)
        for (e in temps) {
            val whenLabel = java.time.Instant.ofEpochMilli(e.startMs).atZone(zone)
                .format(java.time.format.DateTimeFormatter.ofPattern("MMM d, h:mm a"))
            val temp = e.tempC?.let {
                if (imperial) "%.1f°F".format(Logic.cToF(it)) else "%.1f°C".format(it)
            } ?: ""
            add("$whenLabel: $temp${if (e.note.isNotBlank()) " · ${e.note}" else ""}")
        }
        add("", 2, 10f)
    }

    add("Recent entries", 1, 20f)
    for (e in entries.sortedByDescending { it.startMs }.take(25)) {
        val whenLabel = java.time.Instant.ofEpochMilli(e.startMs).atZone(zone)
            .format(java.time.format.DateTimeFormatter.ofPattern("MMM d, h:mm a"))
        add("$whenLabel — ${Logic.entrySummary(e, imperial, nowMs)}")
    }

        return out
    }
}
