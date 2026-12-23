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
 *  - watch -> phone message "/nesthaven/log": "TYPE|subtype|amountMl|epochMs"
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
                ?: children.firstOrNull() ?: return
            val lastFeed = dao.latestFeed(child.id)
            val lastDiaper = dao.latestDiaper(child.id)
            val runningSleep = dao.runningEntries(child.id)
                .firstOrNull { it.type == EntryType.SLEEP.name }
            val request = PutDataMapRequest.create(WearProtocol.PATH_STATE).apply {
                dataMap.putString("childName", child.name)
                dataMap.putLong("childId", child.id)
                dataMap.putLong("lastFeedMs", lastFeed?.startMs ?: 0L)
                dataMap.putLong("lastDiaperMs", lastDiaper?.startMs ?: 0L)
                dataMap.putLong("sleepingSinceMs", runningSleep?.startMs ?: 0L)
                dataMap.putBoolean("pro", settings.proCached)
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
        CoroutineScope(Dispatchers.IO).launch {
            for ((uri, payload) in payloads) {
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
            val type = EntryType.fromName(parts[0])
            val subtype = parts[1].ifBlank { null }
            val amount = parts[2].toDoubleOrNull()
            val ts = parts[3].toLongOrNull() ?: System.currentTimeMillis()
            val settings = SettingsStore(context).flow.first()
            val dao = NesthavenDb.get(context).dao()
            val children = dao.children()
            val child = children.firstOrNull { it.id == settings.selectedChildId }
                ?: children.firstOrNull() ?: return

            if (type.isTimer) {
                val running = dao.runningEntries(child.id)
                    .firstOrNull { it.type == type.name }
                if (running != null) {
                    val stopped = running.toData().copy(endMs = ts)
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
                                source = "watch"
                            )
                        )
                    )
                }
            } else {
                dao.insertEntry(
                    EntryEntity.from(
                        EntryData(
                            childId = child.id, type = type, startMs = ts,
                            amountMl = amount, subtype = subtype, source = "watch"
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
