package com.singhsec.nestlog

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/** Sends a log event to the phone as a unique DataItem (queued until reconnect). */
object WearLogSender {
    /** Wire format parsed phone-side by PhoneWearListenerService.handleLog. */
    internal fun payload(
        type: String, subtype: String, amountMl: Double?,
        ts: Long, childId: Long, eventId: String
    ): String = "$type|$subtype|${amountMl?.toString() ?: ""}|$ts|$childId|$eventId"

    fun send(
        context: Context,
        type: String,
        subtype: String = "",
        amountMl: Double? = null,
        childId: Long = 0
    ) {
        val ts = System.currentTimeMillis()
        val eventId = java.util.UUID.randomUUID().toString()
        val payload = payload(type, subtype, amountMl, ts, childId, eventId)
        val request = PutDataMapRequest.create("/nesthaven/log/$eventId").apply {
            dataMap.putString("payload", payload)
            dataMap.putLong("ts", ts)
        }.asPutDataRequest().setUrgent()
        Wearable.getDataClient(context.applicationContext).putDataItem(request)
    }
}

fun requestTileAndComplicationUpdate(context: Context) {
    runCatching<Unit> {
        TileService.getUpdater(context)
            .requestUpdate(NesthavenTileService::class.java)
    }
    runCatching<Unit> {
        ComplicationDataSourceUpdateRequester.create(
            context,
            ComponentName(context, LastFeedComplicationService::class.java)
        ).requestUpdateAll()
    }
}

class WearListenerService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            val path = event.dataItem.uri.path ?: continue
            if (event.type == DataEvent.TYPE_CHANGED && path == "/nesthaven/state") {
                val map = DataMapItem.fromDataItem(event.dataItem).dataMap
                WearCache.write(
                    context = applicationContext,
                    childName = map.getString("childName") ?: "Nesthaven",
                    childId = map.getLong("childId"),
                    lastFeedMs = map.getLong("lastFeedMs"),
                    lastDiaperMs = map.getLong("lastDiaperMs"),
                    sleepingSinceMs = map.getLong("sleepingSinceMs"),
                    pro = map.getBoolean("pro"),
                    breastRunningSinceMs = map.getLong("breastRunningSinceMs"),
                    breastSide = map.getString("breastSide") ?: "L",
                    pumpRunningSinceMs = map.getLong("pumpRunningSinceMs"),
                    tummyRunningSinceMs = map.getLong("tummyRunningSinceMs"),
                    lastBottleMl = map.getDouble("lastBottleMl", 120.0),
                    imperial = map.getBoolean("imperial")
                )
                requestTileAndComplicationUpdate(applicationContext)
            }
        }
    }
}

class NesthavenTileService : TileService() {
    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest
    ): ListenableFuture<TileBuilders.Tile> {
        val state = WearCache.read(this)
        val deviceParams = requestParams.deviceConfiguration
        val layout = tileLayout(this, state, deviceParams)
        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setFreshnessIntervalMillis(15 * 60 * 1000L)
            .setTileTimeline(
                TimelineBuilders.Timeline.Builder()
                    .addTimelineEntry(
                        TimelineBuilders.TimelineEntry.Builder()
                            .setLayout(
                                LayoutElementBuilders.Layout.Builder()
                                    .setRoot(layout)
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
            .build()
        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> =
        Futures.immediateFuture(
            ResourceBuilders.Resources.Builder().setVersion(RESOURCES_VERSION).build()
        )

    companion object {
        private const val RESOURCES_VERSION = "1"
    }
}

private fun tileLayout(
    context: Context,
    state: WearCache.State,
    deviceParams: DeviceParametersBuilders.DeviceParameters
): LayoutElementBuilders.LayoutElement {
    val clickable = ModifiersBuilders.Clickable.Builder()
        .setId("open_app")
        .setOnClick(
            ActionBuilders.LaunchAction.Builder()
                .setAndroidActivity(
                    ActionBuilders.AndroidActivity.Builder()
                        .setPackageName(context.packageName)
                        .setClassName(WearMainActivity::class.java.name)
                        .build()
                )
                .build()
        )
        .build()
    val content = LayoutElementBuilders.Column.Builder()
        .setWidth(DimensionBuilders.wrap())
        .setHeight(DimensionBuilders.wrap())
        .addContent(
            Text.Builder(context, state.childName)
                .setTypography(Typography.TYPOGRAPHY_TITLE3)
                .setColor(ColorBuilders.argb(0xFFF6CD7E.toInt()))
                .build()
        )
        .addContent(
            Text.Builder(context, "Feed ${WearCache.agoLabel(state.lastFeedMs)}")
                .setTypography(Typography.TYPOGRAPHY_BODY1)
                .build()
        )
        .addContent(
            Text.Builder(context, "Diaper ${WearCache.agoLabel(state.lastDiaperMs)}")
                .setTypography(Typography.TYPOGRAPHY_BODY1)
                .build()
        )
        .addContent(
            Text.Builder(
                context,
                if (state.sleepingSinceMs > 0) {
                    "Sleeping ${WearCache.agoLabel(state.sleepingSinceMs).removeSuffix(" ago")}"
                } else "Tap to log"
            )
                .setTypography(Typography.TYPOGRAPHY_CAPTION1)
                .build()
        )
        .build()
    return PrimaryLayout.Builder(deviceParams)
        .setContent(
            LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.expand())
                .setHeight(DimensionBuilders.expand())
                .setModifiers(
                    ModifiersBuilders.Modifiers.Builder().setClickable(clickable).build()
                )
                .addContent(content)
                .build()
        )
        .build()
}

class LastFeedComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        buildData("2h")

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val state = WearCache.read(this)
        return buildData(WearCache.shortAgo(state.lastFeedMs))
    }

    private fun buildData(text: String): ComplicationData {
        val intent = Intent(this, WearMainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this, 7, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return ShortTextComplicationData.Builder(
            PlainComplicationText.Builder(text).build(),
            PlainComplicationText.Builder("Time since last feed: $text").build()
        )
            .setTitle(PlainComplicationText.Builder("Feed").build())
            .setTapAction(pending)
            .build()
    }
}
