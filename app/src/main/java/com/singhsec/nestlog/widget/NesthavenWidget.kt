package com.singhsec.nestlog.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import com.singhsec.nestlog.MainActivity
import com.singhsec.nestlog.core.Logic
import com.singhsec.nestlog.data.NesthavenDb
import com.singhsec.nestlog.data.SettingsStore
import com.singhsec.nestlog.ui.DarkColors
import com.singhsec.nestlog.ui.LightColors
import com.singhsec.nestlog.wear.PhoneWearListenerService
import kotlinx.coroutines.flow.first

class QuickLogAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val payload = parameters[PayloadKey] ?: return
        val ts = System.currentTimeMillis()
        PhoneWearListenerService.handleLog(
            context,
            payload.replace("{ts}", ts.toString())
                .replace("{event}", java.util.UUID.randomUUID().toString())
        )
        NesthavenWidget().update(context, glanceId)
    }

    companion object {
        val PayloadKey = ActionParameters.Key<String>("payload")
    }
}

class NesthavenWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val settings = SettingsStore(context).flow.first()
        val dao = NesthavenDb.get(context).dao()
        val children = dao.children()
        val child = children.firstOrNull { it.id == settings.selectedChildId }
            ?: children.firstOrNull()
        val now = System.currentTimeMillis()
        val lastFeed = child?.let { dao.latestFeed(it.id) }
        val lastDiaper = child?.let { dao.latestDiaper(it.id) }
        val feedAgo = lastFeed?.let { Logic.formatAgo(it.startMs, now) } ?: "no feeds yet"
        val diaperAgo = lastDiaper?.let { Logic.formatAgo(it.startMs, now) } ?: "no diapers yet"
        val bottleMl = settings.lastBottleMl.toInt()

        provideContent {
            androidx.glance.GlanceTheme(
                colors = ColorProviders(light = LightColors, dark = DarkColors)
            ) {
                WidgetContent(
                    childName = child?.name ?: "Nesthaven",
                    childId = child?.id ?: 0,
                    feedAgo = feedAgo,
                    diaperAgo = diaperAgo,
                    bottleMl = bottleMl
                )
            }
        }
    }
}

@Composable
private fun WidgetContent(
    childName: String,
    childId: Long,
    feedAgo: String,
    diaperAgo: String,
    bottleMl: Int
) {
    // The calm night nursery, widget-sized: warm paper/plum surface,
    // serif name, colour-coded quick logs matching the phone dock.
    val onSurface = androidx.glance.GlanceTheme.colors.onSurface
    val surface = androidx.glance.GlanceTheme.colors.surface
    val muted = androidx.glance.GlanceTheme.colors.onSurfaceVariant
    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(surface)
            .cornerRadius(28.dp)
            .padding(16.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            "☾  $childName",
            style = TextStyle(
                color = onSurface, fontSize = 19.sp,
                fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif
            )
        )
        Spacer(GlanceModifier.height(3.dp))
        Text("Last feed $feedAgo", style = TextStyle(color = onSurface, fontSize = 14.sp))
        Text("Last diaper $diaperAgo", style = TextStyle(color = muted, fontSize = 13.sp))
        Spacer(GlanceModifier.height(12.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            QuickButton(
                "Bottle ${bottleMl}ml",
                "BOTTLE|breastmilk|$bottleMl|{ts}|$childId|{event}|widget",
                ColorProvider(day = androidx.compose.ui.graphics.Color(0xFFFBE8BE), night = androidx.compose.ui.graphics.Color(0xFF57431C)),
                ColorProvider(day = androidx.compose.ui.graphics.Color(0xFF7A5510), night = androidx.compose.ui.graphics.Color(0xFFF6CD7E))
            )
            Spacer(GlanceModifier.width(8.dp))
            QuickButton(
                "Wet diaper",
                "DIAPER|wet||{ts}|$childId|{event}|widget",
                ColorProvider(day = androidx.compose.ui.graphics.Color(0xFFDCE8D2), night = androidx.compose.ui.graphics.Color(0xFF37492F)),
                ColorProvider(day = androidx.compose.ui.graphics.Color(0xFF46603F), night = androidx.compose.ui.graphics.Color(0xFFB7D3AC))
            )
        }
        Spacer(GlanceModifier.height(8.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            QuickButton(
                "Dirty diaper",
                "DIAPER|dirty||{ts}|$childId|{event}|widget",
                ColorProvider(day = androidx.compose.ui.graphics.Color(0xFFDCE8D2), night = androidx.compose.ui.graphics.Color(0xFF37492F)),
                ColorProvider(day = androidx.compose.ui.graphics.Color(0xFF46603F), night = androidx.compose.ui.graphics.Color(0xFFB7D3AC))
            )
            Spacer(GlanceModifier.width(8.dp))
            QuickButton(
                "Sleep on/off",
                "SLEEP|||{ts}|$childId|{event}|widget",
                ColorProvider(day = androidx.compose.ui.graphics.Color(0xFFEBDCE4), night = androidx.compose.ui.graphics.Color(0xFF4A2E3F)),
                ColorProvider(day = androidx.compose.ui.graphics.Color(0xFF4A2E3F), night = androidx.compose.ui.graphics.Color(0xFFEBDCE4))
            )
        }
    }
}

@Composable
private fun QuickButton(
    label: String,
    payload: String,
    bg: androidx.glance.unit.ColorProvider,
    fg: androidx.glance.unit.ColorProvider
) {
    Text(
        label,
        style = TextStyle(color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold),
        modifier = GlanceModifier
            .background(bg)
            .cornerRadius(50.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clickable(
                actionRunCallback<QuickLogAction>(
                    actionParametersOf(QuickLogAction.PayloadKey to payload)
                )
            )
    )
}

class NesthavenWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NesthavenWidget()
}
