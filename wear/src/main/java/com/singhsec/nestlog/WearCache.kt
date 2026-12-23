package com.singhsec.nestlog

import android.content.Context

/** Last state pushed from the phone, cached for Tile/complication/glance. */
object WearCache {
    private const val PREFS = "wear_state"

    data class State(
        val childName: String = "Nesthaven",
        val lastFeedMs: Long = 0,
        val lastDiaperMs: Long = 0,
        val sleepingSinceMs: Long = 0,
        val pro: Boolean = false,
        val breastRunningSinceMs: Long = 0
    )

    fun read(context: Context): State {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return State(
            childName = p.getString("childName", "Nesthaven") ?: "Nesthaven",
            lastFeedMs = p.getLong("lastFeedMs", 0),
            lastDiaperMs = p.getLong("lastDiaperMs", 0),
            sleepingSinceMs = p.getLong("sleepingSinceMs", 0),
            pro = p.getBoolean("pro", false),
            breastRunningSinceMs = p.getLong("breastRunningSinceMs", 0)
        )
    }

    fun write(
        context: Context,
        childName: String,
        lastFeedMs: Long,
        lastDiaperMs: Long,
        sleepingSinceMs: Long,
        pro: Boolean
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("childName", childName)
            .putLong("lastFeedMs", lastFeedMs)
            .putLong("lastDiaperMs", lastDiaperMs)
            .putLong("sleepingSinceMs", sleepingSinceMs)
            .putBoolean("pro", pro)
            .apply()
    }

    fun setBreastRunning(context: Context, sinceMs: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("breastRunningSinceMs", sinceMs)
            .apply()
    }

    fun setSleepingSince(context: Context, sinceMs: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("sleepingSinceMs", sinceMs)
            .apply()
    }

    fun agoLabel(fromMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (fromMs <= 0) return "—"
        val min = ((nowMs - fromMs).coerceAtLeast(0)) / 60_000L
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

    fun shortAgo(fromMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (fromMs <= 0) return "—"
        val min = ((nowMs - fromMs).coerceAtLeast(0)) / 60_000L
        return when {
            min < 60 -> "${min}m"
            min < 60 * 24 -> "${min / 60}h${if (min % 60 > 0) "${min % 60}m" else ""}"
            else -> "${min / (60 * 24)}d"
        }
    }
}
