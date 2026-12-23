package com.singhsec.nestlog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.singhsec.nestlog.billing.Products
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.core.Logic
import com.singhsec.nestlog.core.MILESTONES
import com.singhsec.nestlog.data.ThemeMode
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun rememberNow(tickMs: Long = 30_000L): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(tickMs) {
        while (true) {
            delay(tickMs)
            now = System.currentTimeMillis()
        }
    }
    return now
}

@Composable
fun ChildHeader(state: UiState, actions: Actions) {
    val child = state.selectedChild
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    child?.name ?: "Nesthaven",
                    style = MaterialTheme.typography.headlineMedium
                )
                if (child != null) {
                    Text(
                        Logic.ageLabel(child.birthEpochDay, LocalDate.now()),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (state.isPro) {
                AssistChip(
                    onClick = {},
                    label = { Text("Pro") },
                    leadingIcon = {
                        Icon(Icons.Filled.Star, contentDescription = null, Modifier.size(16.dp))
                    }
                )
            }
        }
        if (state.children.size > 1 || state.children.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.children.forEach { c ->
                    FilterChip(
                        selected = c.id == child?.id,
                        onClick = { actions.onSelectChild(c.id) },
                        label = { Text(c.name) },
                        leadingIcon = {
                            Box(
                                Modifier.size(10.dp).clip(CircleShape)
                                    .background(ChildColors[((c.colorIndex % ChildColors.size) + ChildColors.size) % ChildColors.size])
                            )
                        }
                    )
                }
                AssistChip(
                    onClick = actions.onAddChildClick,
                    label = { Text("Add child") },
                    leadingIcon = {
                        Icon(Icons.Filled.Add, contentDescription = null, Modifier.size(16.dp))
                    }
                )
            }
        }
    }
}

@Composable
fun TodayScreen(
    state: UiState,
    actions: Actions,
    nowMs: Long = rememberNow(if (state.entries.any { it.isRunning }) 1_000L else 30_000L)
) {
    val child = state.selectedChild
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    val from = Logic.dayStartMs(today, zone)
    val to = Logic.dayStartMs(today.plusDays(1), zone)
    val totals = Logic.totals(state.entries, from, to, nowMs)
    val running = state.entries.filter { it.isRunning }
    val lastFeed = state.entries.filter { it.type.isFeed }.maxByOrNull { it.startMs }
    val lastDiaper = state.entries.filter { it.type == EntryType.DIAPER }.maxByOrNull { it.startMs }
    val wake = if (state.isPro) Logic.wakeEstimate(state.entries, nowMs) else null

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatBlock("feeds today", totals.feeds.toString())
                    StatBlock("diapers", totals.diapers.toString())
                    StatBlock("sleep", Logic.formatDuration(totals.sleepMs))
                    StatBlock(
                        "bottle",
                        Logic.amountLabel(totals.bottleMl, state.settings.imperial)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Last feed ${lastFeed?.let { Logic.formatAgo(it.startMs, nowMs) } ?: "—"} · " +
                        "Last diaper ${lastDiaper?.let { Logic.formatAgo(it.startMs, nowMs) } ?: "—"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (running.isNotEmpty()) {
            item {
                SectionCard(title = "Running now") {
                    running.forEach { entry ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                iconFor(entry.type), contentDescription = null,
                                tint = colorFor(entry.type), modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    entry.type.label +
                                        if (entry.type == EntryType.BREAST) {
                                            " · ${if (entry.side == "R") "Right" else "Left"}"
                                        } else "",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    Logic.formatClockDuration(entry.durationMs(nowMs)),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            if (entry.type == EntryType.BREAST) {
                                OutlinedButton(onClick = { actions.onSwitchSide(entry) }) {
                                    Text("Switch side")
                                }
                                Spacer(Modifier.width(8.dp))
                            }
                            Button(onClick = { actions.onStopTimer(entry) }) { Text("Stop") }
                        }
                    }
                }
            }
        }

        item {
            Text("Log", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            val types = listOf(
                EntryType.BREAST, EntryType.BOTTLE, EntryType.DIAPER,
                EntryType.SLEEP, EntryType.SOLIDS, EntryType.PUMP,
                EntryType.TUMMY, EntryType.TEMP, EntryType.NOTE
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                types.chunked(3).forEach { rowTypes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowTypes.forEach { type ->
                            LogTile(type, Modifier.weight(1f)) { actions.onLogType(type) }
                        }
                        repeat(3 - rowTypes.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { actions.onQuickDiaper("wet") }, label = { Text("Wet diaper now") })
                AssistChip(onClick = { actions.onQuickDiaper("dirty") }, label = { Text("Dirty diaper now") })
            }
        }

        item {
            if (state.isPro) {
                SectionCard(title = "Next nap estimate") {
                    if (wake != null) {
                        Text(
                            "Usually awake about ${Logic.formatDuration(wake.typicalAwakeMs)} " +
                                "between sleeps (from ${wake.sampleCount} gaps in ${child?.name ?: "your baby"}'s own log).",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Next nap around ${Logic.timeLabel(wake.nextNapMs, zone)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Estimate from your logs only — not medical guidance.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            "Keep logging sleep for a few days and Nesthaven will estimate " +
                                "the usual awake stretch from your own logs.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            } else {
                ProTeaser(
                    title = "Next nap estimate",
                    body = "Pro estimates the usual awake stretch from your baby's own sleep log — no generic schedules, no medical claims.",
                    actions = actions
                )
            }
        }

        item {
            val recent = state.entries.sortedByDescending { it.startMs }.take(5)
            SectionCard(title = "Recent") {
                if (recent.isEmpty()) {
                    Text(
                        "Nothing logged yet. Tap a tile above — one thumb, half-asleep friendly.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                } else {
                    recent.forEach { entry -> EntryRow(entry, state, nowMs, actions) }
                }
            }
        }
    }
}

@Composable
private fun LogTile(type: EntryType, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.height(92.dp).clickable(onClick = onClick)
            .semantics { contentDescription = "Log ${type.label}" },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            Modifier.fillMaxSize().padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                iconFor(type), contentDescription = null,
                tint = colorFor(type), modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(type.label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun EntryRow(entry: EntryData, state: UiState, nowMs: Long, actions: Actions) {
    val zone = ZoneId.systemDefault()
    Row(
        Modifier.fillMaxWidth().clickable { actions.onEditEntry(entry) }
            .padding(vertical = 8.dp)
            .semantics { contentDescription = "Edit ${entry.type.label} entry" },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(iconFor(entry.type), contentDescription = null, tint = colorFor(entry.type))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                Logic.entrySummary(entry, state.settings.imperial, nowMs),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                Logic.timeLabel(entry.startMs, zone) +
                    if (entry.source == "watch") " · watch" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (entry.isRunning) {
            Text(
                Logic.formatClockDuration(entry.durationMs(nowMs)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
fun TimelineScreen(
    state: UiState,
    actions: Actions,
    nowMs: Long = rememberNow(if (state.entries.any { it.isRunning }) 1_000L else 30_000L),
    initialDayOffset: Long = 0L
) {
    var dayOffset by remember { mutableStateOf(initialDayOffset) }
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().minusDays(dayOffset)
    val from = Logic.dayStartMs(date, zone)
    val to = Logic.dayStartMs(date.plusDays(1), zone)
    val dayEntries = state.entries
        .filter { e -> if (e.type.isTimer) e.startMs < to && (e.endMs ?: nowMs) > from else e.startMs in from until to }
        .sortedByDescending { it.startMs }
    val totals = Logic.totals(state.entries, from, to, nowMs)

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { dayOffset++ }) { Text("← Prev") }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    when (dayOffset) {
                        0L -> "Today"
                        1L -> "Yesterday"
                        else -> Logic.dateLabel(date)
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    Logic.dateLabel(date),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            OutlinedButton(
                onClick = { if (dayOffset > 0) dayOffset-- },
                enabled = dayOffset > 0
            ) { Text("Next →") }
        }
        Spacer(Modifier.height(12.dp))
        SectionCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                StatBlock("feeds", totals.feeds.toString())
                StatBlock("diapers", "${totals.diapers} (${totals.wet}w/${totals.dirty}d)")
                StatBlock("sleep", Logic.formatDuration(totals.sleepMs))
                StatBlock("tummy", Logic.formatDuration(totals.tummyMs))
            }
        }
        Spacer(Modifier.height(12.dp))
        if (dayEntries.isEmpty()) {
            EmptyState("Nothing logged this day", "Entries you log will appear here, newest first.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(dayEntries, key = { it.id }) { entry ->
                    EntryRow(entry, state, nowMs, actions)
                }
            }
        }
    }
}

@Composable
fun ChartsScreen(state: UiState, actions: Actions, nowMs: Long = rememberNow()) {
    if (!state.isPro) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            ProTeaser(
                title = "Patterns over 7 and 30 days",
                body = "Pro charts feeds, bottle volume, sleep and diapers from your own logs, so you can see the rhythm change week to week.",
                actions = actions
            )
            Spacer(Modifier.height(14.dp))
            // Free preview with real data: today's totals are always free.
            val zone = ZoneId.systemDefault()
            val series = Logic.dailySeries(state.entries, Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate(), 7, zone, nowMs)
            SectionCard(title = "Feeds, last 7 days (preview)") {
                BarChart(
                    values = series.map { it.totals.feeds.toFloat() },
                    labels = series.map {
                        it.date.format(DateTimeFormatter.ofPattern("EEE"))
                    },
                    barColor = MaterialTheme.colorScheme.secondary
                )
            }
        }
        return
    }
    var days by remember { mutableStateOf(7) }
    var metric by remember { mutableStateOf("Feeds") }
    val zone = ZoneId.systemDefault()
    val series = Logic.dailySeries(state.entries, Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate(), days, zone, nowMs)
    val values: List<Float> = when (metric) {
        "Sleep" -> series.map { (it.totals.sleepMs / 3600_000f) }
        "Diapers" -> series.map { it.totals.diapers.toFloat() }
        "Bottle" -> series.map {
            if (state.settings.imperial) Logic.mlToOz(it.totals.bottleMl).toFloat()
            else it.totals.bottleMl.toFloat()
        }
        else -> series.map { it.totals.feeds.toFloat() }
    }
    val suffix = when (metric) {
        "Sleep" -> "h"
        "Bottle" -> if (state.settings.imperial) " oz" else " ml"
        else -> ""
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = days == 7, onClick = { days = 7 }, label = { Text("7 days") })
                FilterChip(selected = days == 30, onClick = { days = 30 }, label = { Text("30 days") })
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Feeds", "Sleep", "Diapers", "Bottle").forEach { m ->
                    FilterChip(selected = metric == m, onClick = { metric = m }, label = { Text(m) })
                }
            }
        }
        item {
            SectionCard(title = "$metric per day") {
                BarChart(
                    values = values,
                    labels = series.map { it.date.format(DateTimeFormatter.ofPattern("M/d")) },
                    barColor = when (metric) {
                        "Sleep" -> MaterialTheme.colorScheme.primary
                        "Diapers" -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.secondary
                    },
                    valueSuffix = suffix
                )
                Spacer(Modifier.height(8.dp))
                val avg = if (values.isEmpty()) 0f else values.average().toFloat()
                Text(
                    "Daily average: ${trimNum(avg)}$suffix · " +
                        "Best day: ${trimNum(values.maxOrNull() ?: 0f)}$suffix",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
        item {
            val wake = Logic.wakeEstimate(state.entries, nowMs)
            val feedInterval = Logic.typicalFeedIntervalMs(state.entries, nowMs)
            SectionCard(title = "Your baby's usual rhythm") {
                Text(
                    "Usual awake stretch: " +
                        (wake?.let { Logic.formatDuration(it.typicalAwakeMs) } ?: "not enough sleep logs yet"),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    "Usual gap between feeds: " +
                        (feedInterval?.let { Logic.formatDuration(it) } ?: "not enough feed logs yet"),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    "Medians from your own logs. Descriptive only — not medical guidance.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun GrowthScreen(state: UiState, actions: Actions) {
    // Existing growth/milestone records stay readable if Pro lapses (data is
    // never locked); only adding/ticking new ones is a Pro feature.
    val canEdit = state.isPro
    var metric by remember { mutableStateOf("Weight") }
    val growth = state.growth.sortedBy { it.atMs }
    val values: List<Float> = when (metric) {
        "Height" -> growth.mapNotNull { it.heightCm }.map {
            if (state.settings.imperial) Logic.cmToIn(it).toFloat() else it.toFloat()
        }
        "Head" -> growth.mapNotNull { it.headCm }.map {
            if (state.settings.imperial) Logic.cmToIn(it).toFloat() else it.toFloat()
        }
        else -> growth.mapNotNull { it.weightKg }.map {
            if (state.settings.imperial) Logic.kgToLb(it).toFloat() else it.toFloat()
        }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!canEdit) {
            item {
                ProTeaser(
                    title = "Growth log & milestones",
                    body = "Pro adds new weight, height and head-circumference entries plus the milestones checklist. Anything already logged stays readable below, free forever.",
                    actions = actions
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Weight", "Height", "Head").forEach { m ->
                    FilterChip(selected = metric == m, onClick = { metric = m }, label = { Text(m) })
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = if (canEdit) actions.onAddGrowthClick else actions.onOpenPaywall) {
                    Icon(Icons.Filled.Add, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }
        item {
            SectionCard(title = "$metric over time") {
                if (values.size < 2) {
                    Text(
                        "Add at least two measurements to see the curve. " +
                            "Your records only — Nesthaven does not interpret growth.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                } else {
                    LineChart(
                        values = values,
                        lineColor = MaterialTheme.colorScheme.tertiary,
                        contentDesc = "$metric chart, ${values.size} measurements, " +
                            "latest ${trimNum(values.last())}"
                    )
                    Text(
                        "Latest: ${trimNum(values.last())} " +
                            when (metric) {
                                "Weight" -> if (state.settings.imperial) "lb" else "kg"
                                else -> if (state.settings.imperial) "in" else "cm"
                            },
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
        items(growth.reversed(), key = { it.id }) { g ->
            val date = Instant.ofEpochMilli(g.atMs).atZone(ZoneId.systemDefault()).toLocalDate()
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(Logic.dateLabel(date), style = MaterialTheme.typography.titleMedium)
                        val parts = mutableListOf<String>()
                        g.weightKg?.let { parts.add(Logic.weightLabel(it, state.settings.imperial)) }
                        g.heightCm?.let { parts.add(Logic.lengthLabel(it, state.settings.imperial)) }
                        g.headCm?.let { parts.add("head ${Logic.lengthLabel(it, state.settings.imperial)}") }
                        Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
                    }
                    IconButton(onClick = { actions.onDeleteGrowth(g.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete measurement")
                    }
                }
            }
        }
        item {
            SectionCard(title = "Milestones") {
                Text(
                    "A memory checklist, not a screening tool. Every baby runs on their own clock; " +
                        "talk to your pediatrician with any questions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                MILESTONES.forEach { milestone ->
                    val doneAt = state.milestonesDone[milestone.key]
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(enabled = canEdit) {
                                actions.onToggleMilestone(milestone.key, doneAt == null)
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = doneAt != null,
                            enabled = canEdit,
                            onCheckedChange = { actions.onToggleMilestone(milestone.key, it) }
                        )
                        Column(Modifier.weight(1f)) {
                            Text(milestone.label, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (doneAt != null) {
                                    "Done " + Logic.dateLabel(
                                        Instant.ofEpochMilli(doneAt)
                                            .atZone(ZoneId.systemDefault()).toLocalDate()
                                    )
                                } else milestone.ageHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (doneAt != null) {
                            Icon(
                                Icons.Filled.Check, contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProTeaser(title: String, body: String, actions: Actions) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, contentDescription = null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(12.dp))
            Button(onClick = actions.onOpenPaywall) { Text("See Nesthaven Pro") }
            Text(
                "Core logging, timeline and export stay free forever.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PaywallScreen(state: UiState, actions: Actions) {
    val fallback = listOf(
        Triple(Products.ANNUAL, "$39.99", "per year · 7-day free trial"),
        Triple(Products.MONTHLY, "$6.99", "per month"),
        Triple(Products.LIFETIME, "$79.99", "one-time, yours for good")
    )
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Nesthaven Pro", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "Everything stays on your phone either way. Pro adds depth, never holds your data hostage.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            SectionCard(title = "Pro includes") {
                listOf(
                    "Unlimited children (twins, siblings)",
                    "7/30-day charts for feeds, sleep, diapers, bottle volume",
                    "Next-nap estimate from your baby's own sleep log",
                    "Growth charts + milestones checklist",
                    "Pediatrician summary PDF",
                    "Watch extras: pumping, tummy time and solids from your wrist"
                ).forEach { feature ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Icon(
                            Icons.Filled.Check, contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(feature, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Free forever: one child, all core logging, timeline, daily totals, " +
                        "reminders, widget, basic watch logging, CSV/JSON export and import. " +
                        "If Pro lapses, every entry stays readable and exportable.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (state.isPro) {
            item {
                SectionCard(title = "You're Pro") {
                    Text(
                        "Thanks for supporting a private, ad-free logbook. " +
                            "Manage or cancel anytime in Google Play subscriptions.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        } else {
            items(fallback) { (productId, fallbackPrice, period) ->
                val offer = state.offers.firstOrNull { it.productId == productId }
                val price = offer?.priceLabel?.ifBlank { fallbackPrice } ?: fallbackPrice
                val periodLabel = if (offer != null && offer.hasTrial) {
                    "7-day free trial, then $price ${offer.periodLabel}"
                } else if (offer != null) {
                    "$price ${offer.periodLabel}"
                } else {
                    "$price $period"
                }
                Card(
                    Modifier.fillMaxWidth().clickable { actions.onPurchase(productId) }
                        .semantics { contentDescription = "Buy Pro, $periodLabel" },
                    colors = CardDefaults.cardColors(
                        containerColor = if (productId == Products.ANNUAL) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                when (productId) {
                                    Products.ANNUAL -> "Annual"
                                    Products.MONTHLY -> "Monthly"
                                    else -> "Lifetime"
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(periodLabel, style = MaterialTheme.typography.bodyLarge)
                            if (productId == Products.ANNUAL) {
                                Text(
                                    "Best value",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(onClick = { actions.onPurchase(productId) }) { Text("Choose") }
                    }
                }
            }
            item {
                OutlinedButton(onClick = actions.onRestore, modifier = Modifier.fillMaxWidth()) {
                    Text("Restore purchases")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Subscriptions renew automatically unless cancelled in Google Play at least " +
                        "24 hours before the period ends. The 7-day trial converts to the annual " +
                        "plan unless cancelled during the trial. Prices come from Google Play for " +
                        "your country (US list prices are shown until Play prices load); taxes " +
                        "may apply. Lifetime is a one-time purchase.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.billingMessage?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
fun MoreScreen(state: UiState, actions: Actions) {
    val settings = state.settings
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(title = "Children") {
                state.children.forEach { child ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(14.dp).clip(CircleShape)
                                .background(ChildColors[((child.colorIndex % ChildColors.size) + ChildColors.size) % ChildColors.size])
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(child.name, style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium)
                            Text(
                                Logic.ageLabel(child.birthEpochDay, LocalDate.now()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { actions.onRenameChild(child) }) { Text("Edit") }
                        IconButton(onClick = { actions.onDeleteChild(child) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete ${child.name}")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = actions.onAddChildClick, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add a child")
                }
                if (!state.isPro) {
                    Text(
                        "Free includes one child. Pro adds unlimited children; " +
                            "existing children are never locked.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            SectionCard(title = "Settings") {
                SettingRow(
                    title = "Imperial units (oz, lb, °F)",
                    checked = settings.imperial
                ) { v -> actions.onUpdateSettings { it.copy(imperial = v) } }
                Spacer(Modifier.height(8.dp))
                Text("Theme", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { actions.onUpdateSettings { it.copy(themeMode = mode) } },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SettingRow(
                    title = "Feeding reminder",
                    subtitle = "A gentle nudge if no feed is logged for a while.",
                    checked = settings.reminderEnabled
                ) { v ->
                    actions.onSetReminder(v, settings.reminderHours)
                    if (v) actions.onRequestNotifications()
                }
                if (settings.reminderEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2f, 3f, 4f).forEach { hours ->
                            FilterChip(
                                selected = settings.reminderHours == hours,
                                onClick = { actions.onSetReminder(true, hours) },
                                label = { Text("after ${hours.toInt()}h") }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                SettingRow(
                    title = "App lock (biometric)",
                    subtitle = "Require fingerprint/face or device PIN to open Nesthaven.",
                    checked = settings.appLock
                ) { v -> actions.onSetAppLock(v) }
            }
        }
        item {
            SectionCard(title = "Your data") {
                Text(
                    "Export and import are always free. Files go where you put them; " +
                        "Nesthaven has no server and no INTERNET permission.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(onClick = actions.onExportJson, modifier = Modifier.fillMaxWidth()) {
                    Text("Export backup (JSON)")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = actions.onExportCsv, modifier = Modifier.fillMaxWidth()) {
                    Text("Export entries (CSV)")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = actions.onImport, modifier = Modifier.fillMaxWidth()) {
                    Text("Import backup (JSON or CSV)")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { if (state.isPro) actions.onExportPdf() else actions.onOpenPaywall() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.isPro) "Pediatrician summary (PDF)" else "Pediatrician summary PDF (Pro)")
                }
            }
        }
        item {
            SectionCard(title = "Nesthaven Pro") {
                if (state.isPro) {
                    Text("Pro is active. Thank you!", style = MaterialTheme.typography.bodyLarge)
                } else {
                    Text(
                        "Charts, growth, milestones, next-nap estimates, PDF summaries " +
                            "and unlimited children.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = actions.onOpenPaywall, modifier = Modifier.fillMaxWidth()) {
                        Text("See Pro plans")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = actions.onRestore, modifier = Modifier.fillMaxWidth()) {
                    Text("Restore purchases")
                }
            }
        }
        item {
            SectionCard(title = "About & privacy") {
                Text(
                    "Nesthaven is a private logbook for parents. No account, no ads, " +
                        "no analytics. Everything you log stays in this app on your phone " +
                        "unless you export it yourself. The watch talks only to your phone.",
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Not a medical device. Nesthaven does not provide medical advice, " +
                        "diagnosis, feeding recommendations, or developmental assessment. " +
                        "Estimates come from your own logs. Talk to your pediatrician " +
                        "with any health questions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { actions.onOpenUrl(Links.PRIVACY) }) {
                    Text("Privacy policy")
                }
                TextButton(onClick = { actions.onOpenUrl(Links.SUPPORT) }) {
                    Text("Support")
                }
                Text(
                    "Questions? ${Links.EMAIL}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    subtitle, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun OnboardingScreen(state: UiState, actions: Actions) {
    var name by remember { mutableStateOf("") }
    var birthDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var showDatePicker by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(24.dp))
            Text("Nesthaven", style = MaterialTheme.typography.headlineMedium)
            Text(
                "A private baby logbook",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Log feeds, diapers and sleep one-handed at 3am. No account, no ads, " +
                    "and your baby's data never leaves this phone — Nesthaven doesn't " +
                    "even hold the INTERNET permission.",
                style = MaterialTheme.typography.bodyLarge
            )
        }
        item {
            SectionCard(title = "Who are we logging for?") {
                androidx.compose.material3.OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Baby's name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Born ${LocalDate.ofEpochDay(birthDay)}")
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !state.settings.imperial,
                        onClick = { actions.onUpdateSettings { it.copy(imperial = false) } },
                        label = { Text("Metric (ml, kg)") }
                    )
                    FilterChip(
                        selected = state.settings.imperial,
                        onClick = { actions.onUpdateSettings { it.copy(imperial = true) } },
                        label = { Text("Imperial (oz, lb)") }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { actions.onCreateChild(name.ifBlank { "Baby" }, birthDay) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Start logging — free") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = actions.onSeedDemo, modifier = Modifier.fillMaxWidth()) {
                    Text("Explore with sample data first")
                }
            }
        }
        item {
            Text(
                "Free forever: one child, all core logging, timeline, export. " +
                    "Pro adds charts, growth, milestones and unlimited children when you want them.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Nesthaven is a logbook, not a medical device, and does not provide " +
                    "medical advice or diagnosis.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (showDatePicker) {
        BirthDatePicker(
            initialEpochDay = birthDay,
            onDismiss = { showDatePicker = false },
            onPick = { picked ->
                birthDay = picked
                showDatePicker = false
            }
        )
    }
}
