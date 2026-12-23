package com.singhsec.nestlog.wear

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.data.EntryEntity
import com.singhsec.nestlog.data.NesthavenDb
import com.singhsec.nestlog.data.SettingsStore
import com.singhsec.nestlog.widget.NesthavenWidget
import com.singhsec.nestlog.work.FeedReminderWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Phone <-> watch protocol (Wearable Data Layer, no server):
 *  - watch -> phone data items "/nesthaven/log/<eventId>":
 *    "TYPE|subtype|amountMl|epochMs|childId|eventId" (last two optional for
 *    older payloads). childId pins the log to the child shown on the watch
 *    when tapped, even if the phone selection changes before delivery;
 *    eventId dedupes redelivery after process death.
 *    Timer types (BREAST/SLEEP/PUMP/TUMMY) toggle: start if none running, stop if running.
 *  - phone -> watch data item "/nesthaven/state": child name, last feed/diaper,
 *    running sleep start, Pro flag. Watch Tile/complication read its cache.
 */
object WearProtocol {
    const val PATH_LOG = "/nesthaven/log"
    const val PATH_STATE = "/nesthaven/state"
}

object WearStatePublisher {
    suspend fun publish(context: Context) {
        runCatching {
            val settings = SettingsStore(context).flow.first()
            val dao = NesthavenDb.get(context).dao()
            val children = dao.children()
            val child = children.firstOrNull { it.id == settings.selectedChildId }
                ?: children.firstOrNull()
            if (child == null) {
                // Clear stale watch state (e.g. last child deleted).
                val clear = PutDataMapRequest.create(WearProtocol.PATH_STATE).apply {
                    dataMap.putString("childName", "Nesthaven")
                    dataMap.putLong("childId", 0L)
                    dataMap.putLong("lastFeedMs", 0L)
                    dataMap.putLong("lastDiaperMs", 0L)
                    dataMap.putLong("sleepingSinceMs", 0L)
                    dataMap.putBoolean("pro", settings.proCached)
                    dataMap.putLong("breastRunningSinceMs", 0L)
                    dataMap.putString("breastSide", "L")
                    dataMap.putLong("pumpRunningSinceMs", 0L)
                    dataMap.putLong("tummyRunningSinceMs", 0L)
                    dataMap.putDouble("lastBottleMl", settings.lastBottleMl)
                    dataMap.putBoolean("imperial", settings.imperial)
                    dataMap.putLong("updatedAtMs", System.currentTimeMillis())
                }.asPutDataRequest().setUrgent()
                Wearable.getDataClient(context).putDataItem(clear)
                return
            }
            val lastFeed = dao.latestFeed(child.id)
            val lastDiaper = dao.latestDiaper(child.id)
            val running = dao.runningEntries(child.id)
            val runningSleep = running.firstOrNull { it.type == EntryType.SLEEP.name }
            val runningBreast = running.firstOrNull { it.type == EntryType.BREAST.name }
            val runningPump = running.firstOrNull { it.type == EntryType.PUMP.name }
            val runningTummy = running.firstOrNull { it.type == EntryType.TUMMY.name }
            val lastBreast = dao.latestBreast(child.id)
            val request = PutDataMapRequest.create(WearProtocol.PATH_STATE).apply {
                dataMap.putString("childName", child.name)
                dataMap.putLong("childId", child.id)
                dataMap.putLong("lastFeedMs", lastFeed?.startMs ?: 0L)
                dataMap.putLong("lastDiaperMs", lastDiaper?.startMs ?: 0L)
                dataMap.putLong("sleepingSinceMs", runningSleep?.startMs ?: 0L)
                dataMap.putBoolean("pro", settings.proCached)
                dataMap.putLong("breastRunningSinceMs", runningBreast?.startMs ?: 0L)
                dataMap.putString("breastSide", runningBreast?.side ?: lastBreast?.side ?: "L")
                dataMap.putLong("pumpRunningSinceMs", runningPump?.startMs ?: 0L)
                dataMap.putLong("tummyRunningSinceMs", runningTummy?.startMs ?: 0L)
                dataMap.putDouble("lastBottleMl", settings.lastBottleMl)
                dataMap.putBoolean("imperial", settings.imperial)
                dataMap.putLong("updatedAtMs", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context).putDataItem(request)
        }
    }
}

class PhoneWearListenerService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        // Watch queues each log as a unique DataItem so it survives disconnects.
        val payloads = mutableListOf<Pair<android.net.Uri, String>>()
        for (event in dataEvents) {
            val path = event.dataItem.uri.path ?: continue
            if (event.type == DataEvent.TYPE_CHANGED && path.startsWith("/nesthaven/log/")) {
                val payload = DataMapItem.fromDataItem(event.dataItem).dataMap
                    .getString("payload") ?: continue
                payloads.add(event.dataItem.uri to payload)
            }
        }
        if (payloads.isEmpty()) return
        // Queued timer toggles must apply in tap order, not delivery order.
        val ordered = payloads.sortedBy { (_, payload) ->
            payload.split("|").getOrNull(3)?.toLongOrNull() ?: Long.MAX_VALUE
        }
        CoroutineScope(Dispatchers.IO).launch {
            for ((uri, payload) in ordered) {
                runCatching { handleLog(applicationContext, payload) }
                runCatching { Wearable.getDataClient(applicationContext).deleteDataItems(uri) }
            }
        }
    }

    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != WearProtocol.PATH_LOG) return
        val payload = String(event.data, Charsets.UTF_8)
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { handleLog(applicationContext, payload) }
        }
    }

    companion object {
        /** Also used by the home-screen widget quick-log actions. */
        suspend fun handleLog(context: Context, payload: String) {
            val parts = payload.split("|")
            if (parts.size < 4) return
            val type = EntryType.entries.firstOrNull { it.name == parts[0] } ?: return
            val subtype = when (type) {
                EntryType.DIAPER -> parts[1].takeIf { it in setOf("wet", "dirty", "mixed") }
                EntryType.BOTTLE -> parts[1].takeIf { it in setOf("breastmilk", "formula") }
                EntryType.BREAST -> parts[1].takeIf { it == "L" || it == "R" }
                else -> null
            }
            val amount = parts[2].toDoubleOrNull()
                ?.takeIf { it.isFinite() && it in 0.0..2000.0 }
            val now = System.currentTimeMillis()
            // Clamp clock skew: never log in the future, never absurdly old.
            val ts = (parts[3].toLongOrNull() ?: now).coerceIn(now - 30L * 24 * 3600_000, now)
            val pinnedChildId = parts.getOrNull(4)?.toLongOrNull()
            val eventId = parts.getOrNull(5)?.takeIf { it.isNotBlank() }?.take(64)
            val settings = SettingsStore(context).flow.first()
            // Watch Pro extras are enforced phone-side too, not just hidden UI.
            if (!settings.proCached &&
                type in setOf(EntryType.PUMP, EntryType.TUMMY, EntryType.SOLIDS)
            ) return
            val dao = NesthavenDb.get(context).dao()
            val kind = parts.getOrNull(6)?.takeIf { it == "widget" } ?: "watch"
            if (eventId != null && dao.entryByEventId(eventId) != null) {
                return // redelivery after process death; already logged
            }
            val children = dao.children()
            val child = children.firstOrNull { it.id == pinnedChildId }
                ?: children.firstOrNull { it.id == settings.selectedChildId }
                ?: children.firstOrNull() ?: return
            val source = if (eventId != null) "$kind:$eventId" else kind

            if (type.isTimer) {
                val running = dao.runningEntries(child.id)
                    .firstOrNull { it.type == type.name }
                if (running != null) {
                    // Record the stop event id too: redelivered stop payloads
                    // must dedupe, not start a fresh timer.
                    val stopped = running.toData()
                        .copy(
                            endMs = maxOf(ts, running.startMs),
                            source = if (eventId != null) {
                                "${running.source}|$kind:$eventId"
                            } else running.source
                        )
                    val withSides = if (type == EntryType.BREAST) {
                        val segment = (ts - running.startMs).coerceAtLeast(0) -
                            running.leftMs - running.rightMs
                        if (running.side == "R") {
                            stopped.copy(rightMs = running.rightMs + segment.coerceAtLeast(0))
                        } else {
                            stopped.copy(leftMs = running.leftMs + segment.coerceAtLeast(0))
                        }
                    } else stopped
                    dao.updateEntry(EntryEntity.from(withSides))
                } else {
                    dao.insertEntry(
                        EntryEntity.from(
                            EntryData(
                                childId = child.id, type = type, startMs = ts,
                                side = if (type == EntryType.BREAST) (subtype ?: "L") else null,
                                source = source
                            )
                        )
                    )
                }
            } else {
                dao.insertEntry(
                    EntryEntity.from(
                        EntryData(
                            childId = child.id, type = type, startMs = ts,
                            amountMl = amount, subtype = subtype, source = source
                        )
                    )
                )
            }
            if (type.isFeed && settings.reminderEnabled) {
                FeedReminderWorker.schedule(context, child.id, settings.reminderHours)
            }
            WearStatePublisher.publish(context)
            NesthavenWidget().updateAll(context)
        }
    }
}
