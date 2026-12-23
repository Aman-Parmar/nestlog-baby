package com.singhsec.nestlog.core

/** Plain data types shared by Room, UI, export and unit tests. No Android imports. */

enum class EntryType(val label: String) {
    BREAST("Breastfeed"),
    BOTTLE("Bottle"),
    SOLIDS("Solids"),
    DIAPER("Diaper"),
    SLEEP("Sleep"),
    PUMP("Pumping"),
    TUMMY("Tummy time"),
    TEMP("Temperature"),
    NOTE("Note");

    val isFeed: Boolean get() = this == BREAST || this == BOTTLE || this == SOLIDS
    val isTimer: Boolean get() = this == BREAST || this == SLEEP || this == PUMP || this == TUMMY

    companion object {
        fun fromName(name: String): EntryType =
            entries.firstOrNull { it.name == name } ?: NOTE
    }
}

data class ChildData(
    val id: Long = 0,
    val name: String,
    val birthEpochDay: Long,
    val colorIndex: Int = 0,
    val createdAtMs: Long = 0
)

data class EntryData(
    val id: Long = 0,
    val childId: Long,
    val type: EntryType,
    val startMs: Long,
    val endMs: Long? = null,
    val amountMl: Double? = null,
    /** "L" or "R" for breast/pump active or last side. */
    val side: String? = null,
    /** Diaper: wet/dirty/mixed. Bottle: breastmilk/formula. */
    val subtype: String? = null,
    val note: String = "",
    val tempC: Double? = null,
    val leftMs: Long = 0,
    val rightMs: Long = 0,
    /** phone | watch | widget | import */
    val source: String = "phone"
) {
    val isRunning: Boolean get() = type.isTimer && endMs == null
    fun durationMs(nowMs: Long): Long {
        val end = endMs ?: nowMs
        return (end - startMs).coerceAtLeast(0)
    }
}

data class GrowthData(
    val id: Long = 0,
    val childId: Long,
    val atMs: Long,
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val headCm: Double? = null
)

data class DayTotals(
    val feeds: Int = 0,
    val bottleMl: Double = 0.0,
    val breastMs: Long = 0,
    val diapers: Int = 0,
    val wet: Int = 0,
    val dirty: Int = 0,
    val sleepMs: Long = 0,
    val sleepCount: Int = 0,
    val pumpMs: Long = 0,
    val pumpMl: Double = 0.0,
    val tummyMs: Long = 0,
    val solids: Int = 0
)

data class WakeEstimate(
    /** Median awake gap between sleeps, from the child's own logs. */
    val typicalAwakeMs: Long,
    val sampleCount: Int,
    val lastWakeMs: Long,
    val nextNapMs: Long
)

data class MilestoneDef(val key: String, val label: String, val ageHint: String)

/** Generic, descriptive checklist. Not a screening or diagnostic tool. */
val MILESTONES: List<MilestoneDef> = listOf(
    MilestoneDef("smile", "First social smile", "around 2 months"),
    MilestoneDef("coo", "Coos and makes sounds back", "around 2 months"),
    MilestoneDef("head_up", "Holds head up during tummy time", "around 2-4 months"),
    MilestoneDef("laugh", "Laughs out loud", "around 4 months"),
    MilestoneDef("roll", "Rolls over", "around 4-6 months"),
    MilestoneDef("reach", "Reaches for and grabs toys", "around 4-6 months"),
    MilestoneDef("sit", "Sits without support", "around 6-9 months"),
    MilestoneDef("solids", "Started solid foods", "around 6 months"),
    MilestoneDef("babble", "Babbles consonant sounds", "around 6-9 months"),
    MilestoneDef("crawl", "Crawls or scoots", "around 7-10 months"),
    MilestoneDef("pincer", "Picks up small pieces with fingers", "around 9-12 months"),
    MilestoneDef("wave", "Waves bye-bye", "around 9-12 months"),
    MilestoneDef("first_word", "First word", "around 12 months"),
    MilestoneDef("stand", "Pulls to stand", "around 9-12 months"),
    MilestoneDef("steps", "First independent steps", "around 12-15 months"),
    MilestoneDef("cup", "Drinks from a cup with help", "around 12-15 months"),
    MilestoneDef("words10", "Says several words", "around 15-18 months"),
    MilestoneDef("run", "Runs", "around 18-24 months"),
    MilestoneDef("two_words", "Puts two words together", "around 24 months"),
    MilestoneDef("jump", "Jumps with both feet", "around 24-30 months")
)
