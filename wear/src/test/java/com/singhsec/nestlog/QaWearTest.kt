package com.singhsec.nestlog

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Exhaustive QA: watch cache, labels, wire payload. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QaWearTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun cacheRoundTrip() {
        WearCache.write(
            context, childName = "Maya", childId = 7, lastFeedMs = 111,
            lastDiaperMs = 222, sleepingSinceMs = 333, pro = true,
            breastRunningSinceMs = 444, breastSide = "R", pumpRunningSinceMs = 555,
            tummyRunningSinceMs = 666, lastBottleMl = 150.0, imperial = true
        )
        val s = WearCache.read(context)
        assertEquals("Maya", s.childName)
        assertEquals(7L, s.childId)
        assertEquals(111L, s.lastFeedMs)
        assertEquals(222L, s.lastDiaperMs)
        assertEquals(333L, s.sleepingSinceMs)
        assertEquals(true, s.pro)
        assertEquals(444L, s.breastRunningSinceMs)
        assertEquals("R", s.breastSide)
        assertEquals(555L, s.pumpRunningSinceMs)
        assertEquals(666L, s.tummyRunningSinceMs)
        assertEquals(150.0, s.lastBottleMl, 0.01)
        assertEquals(true, s.imperial)
        WearCache.setBreastRunning(context, 0)
        WearCache.setSleepingSince(context, 0)
        val cleared = WearCache.read(context)
        assertEquals(0L, cleared.breastRunningSinceMs)
        assertEquals(0L, cleared.sleepingSinceMs)
        assertEquals("Maya", cleared.childName) // other fields untouched
    }

    @Test fun agoLabels() {
        val now = 10 * 24 * 3600_000L
        assertEquals("—", WearCache.agoLabel(0, now))
        assertEquals("just now", WearCache.agoLabel(now - 30_000, now))
        assertEquals("45m ago", WearCache.agoLabel(now - 45 * 60_000, now))
        assertEquals("2h ago", WearCache.agoLabel(now - 2 * 3600_000, now))
        assertEquals("2h 15m ago", WearCache.agoLabel(now - 135 * 60_000, now))
        assertEquals("3d ago", WearCache.agoLabel(now - 3 * 24 * 3600_000L, now))
        assertEquals("just now", WearCache.agoLabel(now + 3600_000, now)) // future clamped
        assertEquals("—", WearCache.shortAgo(0, now))
        assertEquals("0m", WearCache.shortAgo(now, now))
        assertEquals("59m", WearCache.shortAgo(now - 59 * 60_000, now))
        assertEquals("2h", WearCache.shortAgo(now - 2 * 3600_000, now))
        assertEquals("2h5m", WearCache.shortAgo(now - 125 * 60_000, now))
        assertEquals("1d", WearCache.shortAgo(now - 25 * 3600_000L, now))
    }

    @Test fun payloadWireFormat() {
        assertEquals(
            "BOTTLE|breastmilk|120.0|12345|7|evt-1",
            WearLogSender.payload("BOTTLE", "breastmilk", 120.0, 12345, 7, "evt-1")
        )
        assertEquals(
            "SLEEP|||12345|0|evt-2",
            WearLogSender.payload("SLEEP", "", null, 12345, 0, "evt-2")
        )
        assertEquals(
            "BREAST|L||999|3|evt-3",
            WearLogSender.payload("BREAST", "L", null, 999, 3, "evt-3")
        )
    }
}
