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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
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
    val onSurface = androidx.glance.GlanceTheme.colors.onSurface
    val surface = androidx.glance.GlanceTheme.colors.surface
    val primary = androidx.glance.GlanceTheme.colors.primary
    val onPrimary = androidx.glance.GlanceTheme.colors.onPrimary
    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(surface)
            .cornerRadius(20.dp)
            .padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            childName,
            style = TextStyle(color = onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        )
        Spacer(GlanceModifier.height(4.dp))
        Text("Last feed $feedAgo", style = TextStyle(color = onSurface, fontSize = 14.sp))
        Text("Last diaper $diaperAgo", style = TextStyle(color = onSurface, fontSize = 14.sp))
        Spacer(GlanceModifier.height(10.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            QuickButton("Bottle ${bottleMl}ml", "BOTTLE|breastmilk|$bottleMl|{ts}|$childId|{event}|widget", primary, onPrimary)
            Spacer(GlanceModifier.width(8.dp))
            QuickButton("Wet diaper", "DIAPER|wet||{ts}|$childId|{event}|widget", primary, onPrimary)
        }
        Spacer(GlanceModifier.height(8.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            QuickButton("Dirty diaper", "DIAPER|dirty||{ts}|$childId|{event}|widget", primary, onPrimary)
            Spacer(GlanceModifier.width(8.dp))
            QuickButton("Sleep on/off", "SLEEP|||{ts}|$childId|{event}|widget", primary, onPrimary)
        }
    }
}

@Composable
private fun QuickButton(
    label: String,
    payload: String,
    bg: ColorProvider,
    fg: ColorProvider
) {
    Text(
        label,
        style = TextStyle(color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium),
        modifier = GlanceModifier
            .background(bg)
            .cornerRadius(14.dp)
            .padding(horizontal = 12.dp, vertical = 9.dp)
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
