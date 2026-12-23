package com.singhsec.nestlog.ui

import com.singhsec.nestlog.core.ChildData
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.core.GrowthData
import com.singhsec.nestlog.data.AppSettings
import com.singhsec.nestlog.data.ThemeMode
import java.time.LocalDate
import java.time.ZoneId

/** Realistic seeded state for screenshot tests. Not used in production flows. */
object Demo {
    /** Fixed "now" (today 18:30 local) so screenshots are deterministic. */
    fun nowMs(): Long {
        val zone = ZoneId.systemDefault()
        return LocalDate.now(zone).atTime(18, 30).atZone(zone).toInstant().toEpochMilli()
    }

    fun state(pro: Boolean = true, dark: Boolean = false): UiState {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        fun at(daysAgo: Long, hour: Int, minute: Int): Long =
            today.minusDays(daysAgo).atTime(hour, minute).atZone(zone)
                .toInstant().toEpochMilli()
        val child = ChildData(
            id = 1, name = "Maya",
            birthEpochDay = today.minusDays(74).toEpochDay(),
            colorIndex = 0, createdAtMs = at(74, 9, 0)
        )
        val entries = mutableListOf<EntryData>()
        var id = 1L
        for (d in 13L downTo 0L) {
            fun add(
                type: EntryType, start: Long, end: Long? = null,
                amount: Double? = null, subtype: String? = null,
                side: String? = null, left: Long = 0, right: Long = 0,
                note: String = ""
            ) {
                entries.add(
                    EntryData(
                        id = id++, childId = 1, type = type, startMs = start, endMs = end,
                        amountMl = amount, subtype = subtype, side = side,
                        leftMs = left, rightMs = right, note = note, source = "phone"
                    )
                )
            }
            add(EntryType.SLEEP, at(d + 1, 21, 30), at(d, 5, 45))
            add(EntryType.BREAST, at(d, 6, 0), at(d, 6, 18), side = "L", left = 12 * 60_000, right = 6 * 60_000)
            add(EntryType.DIAPER, at(d, 6, 25), subtype = "wet")
            add(EntryType.SLEEP, at(d, 8, 15), at(d, 9, 30))
            add(EntryType.DIAPER, at(d, 9, 35), subtype = "mixed")
            add(EntryType.BOTTLE, at(d, 9, 40), amount = 120.0, subtype = "breastmilk")
            add(EntryType.TUMMY, at(d, 10, 30), at(d, 10, 42))
            add(EntryType.BREAST, at(d, 12, 20), at(d, 12, 37), side = "R", left = 7 * 60_000, right = 10 * 60_000)
            add(EntryType.SLEEP, at(d, 12, 45), at(d, 14, 0))
            add(EntryType.DIAPER, at(d, 14, 5), subtype = "wet")
            add(EntryType.BOTTLE, at(d, 15, 40), amount = 110.0, subtype = "formula")
            add(EntryType.SLEEP, at(d, 16, 30), at(d, 17, 15))
            add(EntryType.DIAPER, at(d, 18, 5), subtype = "wet")
            add(EntryType.BREAST, at(d, 19, 0), at(d, 19, 16), side = "L", left = 10 * 60_000, right = 6 * 60_000)
            add(EntryType.PUMP, at(d, 20, 0), at(d, 20, 15), amount = 90.0)
        }
        val now = nowMs()
        val visible = entries.filter {
            it.startMs <= now && (it.endMs == null || it.endMs <= now)
        }
        return UiState(
            loaded = true,
            settings = AppSettings(
                imperial = false,
                themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT,
                onboarded = true,
                selectedChildId = 1,
                proCached = pro
            ),
            children = listOf(child),
            selectedChild = child,
            entries = visible,
            growth = listOf(
                GrowthData(1, 1, at(60, 10, 0), 3.9, 52.0, 36.5),
                GrowthData(2, 1, at(45, 10, 0), 4.4, 54.0, 37.4),
                GrowthData(3, 1, at(30, 10, 0), 4.8, 56.0, 38.2),
                GrowthData(4, 1, at(14, 10, 0), 5.2, 58.0, 39.1),
                GrowthData(5, 1, at(2, 10, 0), 5.6, 59.5, 39.8)
            ),
            milestonesDone = mapOf("smile" to at(10, 9, 0), "coo" to at(8, 9, 0)),
            isPro = pro
        )
    }
}
