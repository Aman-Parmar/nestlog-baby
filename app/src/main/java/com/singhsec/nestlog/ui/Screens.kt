package com.singhsec.nestlog.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

/**
 * Editorial header: the child's name set large in serif, age beneath it,
 * avatar medallion, and pill switchers when there are siblings. No app
 * chrome competing with the baby.
 */
@Composable
fun ChildHeader(state: UiState, actions: Actions) {
    val child = state.selectedChild
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (child != null) {
                AvatarDot(child.name, childColor(child.colorIndex), size = 52.dp)
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Eyebrow("Nesthaven · private logbook")
                Spacer(Modifier.height(2.dp))
                Text(
                    child?.name ?: "Nesthaven",
                    style = MaterialTheme.typography.headlineLarge,
                    maxLines = 1
                )
                if (child != null) {
                    Text(
                        Logic.ageLabel(child.birthEpochDay, LocalDate.now()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (state.isPro) {
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (isDarkSurface()) Nest.NightRaised else Nest.HoneySoft)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Star, contentDescription = null,
                        tint = Nest.Honey, modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text("Pro", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (state.children.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.children.forEach { c ->
                    val selected = c.id == child?.id
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        Modifier.pressScale(interaction)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) childColor(c.colorIndex)
                                else if (isDarkSurface()) Nest.NightRaised else Nest.CreamDeep
                            )
                            .clickable(interactionSource = interaction, indication = null) {
                                actions.onSelectChild(c.id)
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .semantics { contentDescription = "Show ${c.name}" },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(9.dp).clip(CircleShape)
                                .background(if (selected) Color.White else childColor(c.colorIndex))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            c.name, style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                SoftPill(
                    label = "+ Add child", selected = false,
                    selectedColor = Nest.Plum, onClick = actions.onAddChildClick
                )
            }
        }
    }
}

/**
 * Today, designed for one thumb at 3am: a hero that answers "how long
 * since the last feed" in one glance, the day as a ribbon, soft stat
 * pebbles, and a pinned colour-coded dock for the four logs that matter
 * most in the dark. Everything else is a quiet pill rail.
 */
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
    val dark = isDarkSurface()

    // The dock floats over the scroll content, so the list's bottom
    // padding is derived from the dock's measured height (font-scale
    // proof): the last card always scrolls fully clear of the dock.
    var dockHeightPx by remember { mutableIntStateOf(0) }
    val dockHeight = with(LocalDensity.current) { dockHeightPx.toDp() }
    val bottomClearance = if (dockHeightPx == 0) 148.dp else dockHeight + 28.dp

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp, end = 20.dp, top = 6.dp, bottom = bottomClearance
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---- Hero -------------------------------------------------
            item {
                val heroBrush = if (dark) {
                    Brush.linearGradient(listOf(Nest.NightRaised, Color(0xFF4A2A3A)))
                } else {
                    Brush.linearGradient(listOf(Nest.Blush, Nest.HoneySoft))
                }
                Box(
                    Modifier.fillMaxWidth()
                        .shadow(10.dp, RoundedCornerShape(36.dp),
                            ambientColor = Nest.Rose.copy(alpha = 0.25f),
                            spotColor = Nest.Rose.copy(alpha = 0.25f))
                        .clip(RoundedCornerShape(36.dp))
                        .background(heroBrush)
                ) {
                    NestMoon(
                        modifier = Modifier.align(Alignment.TopEnd)
                            .size(width = 150.dp, height = 104.dp)
                            .padding(top = 10.dp, end = 12.dp)
                            .alpha(0.95f),
                        sky = if (dark) Color(0xFF402A3B) else Nest.Blush,
                        moon = if (dark) Nest.HoneyGlow else Nest.Honey,
                        nest = if (dark) Nest.RoseGlow else Nest.Rose,
                        egg = if (dark) Nest.Moonlight else Nest.Paper,
                        star = if (dark) Nest.HoneyGlow else Nest.Rose
                    )
                    Column(Modifier.padding(24.dp)) {
                        Eyebrow(
                            "Since ${child?.name ?: "baby"}'s last feed",
                            color = if (dark) Nest.MoonlightSoft else Nest.RoseDeep
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            lastFeed?.let {
                                Logic.formatDuration(nowMs - it.startMs)
                            } ?: "—",
                            style = MaterialTheme.typography.displayLarge,
                            color = if (dark) Nest.Moonlight else Nest.Cocoa
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            buildString {
                                append(
                                    lastFeed?.let {
                                        "Last feed ${Logic.timeLabel(it.startMs, zone)}"
                                    } ?: "No feeds logged yet"
                                )
                                append("  ·  ")
                                append(
                                    lastDiaper?.let {
                                        "diaper ${Logic.formatAgo(it.startMs, nowMs)}"
                                    } ?: "no diapers yet"
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (dark) Nest.MoonlightSoft else Nest.CocoaSoft
                        )
                        if (state.isPro && wake != null) {
                            Spacer(Modifier.height(14.dp))
                            Row(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(
                                        if (dark) Nest.Night.copy(alpha = 0.45f)
                                        else Nest.Paper.copy(alpha = 0.75f)
                                    )
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "🌙 Next nap around ${Logic.timeLabel(wake.nextNapMs, zone)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (dark) Nest.Moonlight else Nest.Plum
                                )
                            }
                        }
                    }
                }
            }

            // ---- Day ribbon + stat pebbles ----------------------------
            item {
                NestPanel {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Eyebrow("Today's rhythm")
                        Text(
                            Logic.dateLabel(today),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    DayRibbon(
                        entries = state.entries.filter { it.startMs in from until to || (it.isRunning && it.startMs < to) },
                        dayStartMs = from, dayEndMs = to, nowMs = nowMs
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatPebble("feeds", totals.feeds.toString(),
                            softColorFor(EntryType.BREAST), Modifier.weight(1f))
                        StatPebble("diapers", totals.diapers.toString(),
                            softColorFor(EntryType.DIAPER), Modifier.weight(1f))
                        StatPebble("sleep", Logic.formatDuration(totals.sleepMs),
                            softColorFor(EntryType.SLEEP), Modifier.weight(1f))
                        StatPebble(
                            "bottle",
                            Logic.amountLabel(totals.bottleMl, state.settings.imperial),
                            softColorFor(EntryType.BOTTLE), Modifier.weight(1f)
                        )
                    }
                }
            }

            // ---- Running timers: a living banner ----------------------
            if (running.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        running.forEach { entry -> RunningBanner(entry, nowMs, actions) }
                    }
                }
            }

            // ---- Secondary logs + quick diapers -----------------------
            item {
                Eyebrow("Also log")
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        EntryType.PUMP, EntryType.SOLIDS, EntryType.TUMMY,
                        EntryType.TEMP, EntryType.NOTE
                    ).forEach { type ->
                        val interaction = remember { MutableInteractionSource() }
                        Row(
                            Modifier.pressScale(interaction)
                                .clip(RoundedCornerShape(50))
                                .background(softColorFor(type))
                                .clickable(interactionSource = interaction, indication = null) {
                                    actions.onLogType(type)
                                }
                                .heightIn(min = 52.dp)
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                                .semantics { contentDescription = "Log ${type.label}" },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                iconFor(type), contentDescription = null,
                                tint = colorFor(type), modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(type.label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickDiaperPill("Wet diaper now", Modifier.weight(1f)) {
                        actions.onQuickDiaper("wet")
                    }
                    QuickDiaperPill("Dirty diaper now", Modifier.weight(1f)) {
                        actions.onQuickDiaper("dirty")
                    }
                }
            }

            // ---- Next nap / Pro teaser --------------------------------
            item {
                if (state.isPro) {
                    NestPanel(color = softColorFor(EntryType.SLEEP)) {
                        Eyebrow("Next nap estimate", color = colorFor(EntryType.SLEEP))
                        Spacer(Modifier.height(8.dp))
                        if (wake != null) {
                            Text(
                                "Usually awake ~${Logic.formatDuration(wake.typicalAwakeMs)}",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Next nap around ${Logic.timeLabel(wake.nextNapMs, zone)}",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                "From your logs only — not medical guidance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                "Log a few days of sleep to see the estimate.",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                } else {
                    ProTeaser(
                        title = "Next nap, from your own logs",
                        body = "From your baby's own sleep log.",
                        actions = actions
                    )
                }
            }

            // ---- Recent -----------------------------------------------
            item {
                val recent = state.entries.sortedByDescending { it.startMs }.take(5)
                Eyebrow("Recent")
                Spacer(Modifier.height(6.dp))
                if (recent.isEmpty()) {
                    NestPanel {
                        EmptyState(
                            "The nest is quiet",
                            "Tap a colour below to log."
                        )
                    }
                } else {
                    NestPanel(contentPadding = 12.dp) {
                        recent.forEachIndexed { index, entry ->
                            EntryRow(entry, state, nowMs, actions)
                            if (index < recent.lastIndex) {
                                Box(
                                    Modifier.fillMaxWidth().padding(start = 70.dp, end = 12.dp)
                                        .height(1.dp)
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fade scrim: content tucks under the dock instead of being
        // sliced by it, so a peeking card reads as "scroll for more".
        Box(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(bottomClearance + 24.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                        1f to MaterialTheme.colorScheme.background
                    )
                )
        )

        // ---- One-thumb dock -------------------------------------------
        LogDock(
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .onSizeChanged { dockHeightPx = it.height },
            onLog = actions.onLogType
        )
    }
}

@Composable
private fun QuickDiaperPill(label: String, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier.pressScale(interaction)
            .clip(RoundedCornerShape(50))
            .background(softColorFor(EntryType.DIAPER))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, style = MaterialTheme.typography.labelLarge,
            color = colorFor(EntryType.DIAPER), maxLines = 1
        )
    }
}

/**
 * The dock: four big colour-coded buttons a thumb can find without
 * looking. Feed rose, bottle honey, diaper sage, sleep plum.
 */
@Composable
private fun LogDock(modifier: Modifier, onLog: (EntryType) -> Unit) {
    val dark = isDarkSurface()
    Surface(
        modifier = modifier.fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(36.dp),
                ambientColor = Nest.Plum.copy(alpha = 0.30f),
                spotColor = Nest.Plum.copy(alpha = 0.30f)),
        shape = RoundedCornerShape(36.dp),
        color = if (dark) Nest.NightSurface else Nest.Paper
    ) {
        Row(
            Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                EntryType.BREAST to "Feed",
                EntryType.BOTTLE to "Bottle",
                EntryType.DIAPER to "Diaper",
                EntryType.SLEEP to "Sleep"
            ).forEach { (type, label) ->
                val interaction = remember { MutableInteractionSource() }
                Column(
                    Modifier.weight(1f).pressScale(interaction)
                        .clip(RoundedCornerShape(28.dp))
                        .background(softColorFor(type))
                        .clickable(interactionSource = interaction, indication = null) {
                            onLog(type)
                        }
                        .heightIn(min = 98.dp)
                        .padding(vertical = 10.dp)
                        .semantics { contentDescription = "Log $label" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .background(if (dark) Nest.Night.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            iconFor(type), contentDescription = null,
                            tint = colorFor(type), modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        label, style = MaterialTheme.typography.labelLarge,
                        color = colorFor(type), maxLines = 1
                    )
                }
            }
        }
    }
}

/** A running timer that breathes gently until you stop it. */
@Composable
private fun RunningBanner(entry: EntryData, nowMs: Long, actions: Actions) {
    val motion = motionEnabled()
    val transition = rememberInfiniteTransition(label = "timerPulse")
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    Surface(
        modifier = Modifier.fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(32.dp),
                ambientColor = paletteFor(entry.type).main.copy(alpha = 0.30f),
                spotColor = paletteFor(entry.type).main.copy(alpha = 0.30f)),
        shape = RoundedCornerShape(32.dp),
        color = softColorFor(entry.type)
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(52.dp).clip(CircleShape)
                            .background(colorFor(entry.type).copy(alpha = if (motion) pulse * 0.35f else 0.25f))
                    )
                    Icon(
                        iconFor(entry.type), contentDescription = null,
                        tint = colorFor(entry.type), modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Eyebrow(
                        entry.type.label + if (entry.type == EntryType.BREAST) {
                            " · ${if (entry.side == "R") "Right" else "Left"}"
                        } else "",
                        color = colorFor(entry.type)
                    )
                    Text(
                        Logic.formatClockDuration(entry.durationMs(nowMs)),
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (entry.type == EntryType.BREAST) {
                    OutlinedButton(
                        onClick = { actions.onSwitchSide(entry) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                    ) { Text("Switch side") }
                }
                Button(
                    onClick = { actions.onStopTimer(entry) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = paletteFor(entry.type).main,
                        contentColor = Color.White
                    )
                ) { Text("Stop") }
            }
        }
    }
}

@Composable
fun EntryRow(entry: EntryData, state: UiState, nowMs: Long, actions: Actions) {
    val zone = ZoneId.systemDefault()
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { actions.onEditEntry(entry) }
            .heightIn(min = 60.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .semantics { contentDescription = "Edit ${entry.type.label} entry" },
        verticalAlignment = Alignment.CenterVertically
    ) {
        TypeMedallion(entry.type)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                Logic.entrySummary(entry, state.settings.imperial, nowMs),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                Logic.timeLabel(entry.startMs, zone) +
                    if (entry.source == "watch") " · from watch" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (entry.isRunning) {
            Row(
                Modifier.clip(RoundedCornerShape(50))
                    .background(softColorFor(entry.type))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(7.dp).clip(CircleShape)
                        .background(colorFor(entry.type))
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    Logic.formatClockDuration(entry.durationMs(nowMs)),
                    style = MaterialTheme.typography.labelLarge,
                    color = colorFor(entry.type)
                )
            }
        }
    }
}

/**
 * The day as a story: date set in serif, the ribbon up top, then a
 * threaded timeline — a soft line with a coloured bead for every log.
 */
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

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DayStepButton(
                    icon = Icons.Filled.ArrowBack, desc = "Previous day", enabled = true
                ) { dayOffset++ }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when (dayOffset) {
                            0L -> "Today"
                            1L -> "Yesterday"
                            else -> Logic.dateLabel(date)
                        },
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        Logic.dateLabel(date),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DayStepButton(
                    icon = Icons.Filled.ArrowForward, desc = "Next day",
                    enabled = dayOffset > 0
                ) { if (dayOffset > 0) dayOffset-- }
            }
        }
        item {
            NestPanel {
                Eyebrow("The day at a glance")
                Spacer(Modifier.height(10.dp))
                DayRibbon(dayEntries, from, to, nowMs)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatPebble("feeds", totals.feeds.toString(),
                        softColorFor(EntryType.BREAST), Modifier.weight(1f))
                    StatPebble("diapers", "${totals.diapers} · ${totals.wet}w ${totals.dirty}d",
                        softColorFor(EntryType.DIAPER), Modifier.weight(1.4f))
                    StatPebble("sleep", Logic.formatDuration(totals.sleepMs),
                        softColorFor(EntryType.SLEEP), Modifier.weight(1f))
                    StatPebble("tummy", Logic.formatDuration(totals.tummyMs),
                        softColorFor(EntryType.TUMMY), Modifier.weight(1f))
                }
            }
        }
        if (dayEntries.isEmpty()) {
            item {
                NestPanel {
                    EmptyState(
                        "A blank page",
                        "Nothing logged this day."
                    )
                }
            }
        } else {
            items(dayEntries, key = { it.id }) { entry ->
                Row(Modifier.fillMaxWidth()) {
                    // Thread: bead + line down to the next entry
                    Column(
                        Modifier.width(46.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TypeMedallion(entry.type, size = 42.dp, iconSize = 21.dp)
                        Box(
                            Modifier.width(2.dp).height(26.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(softColorFor(entry.type).copy(alpha = 0.55f))
                            .clickable { actions.onEditEntry(entry) }
                            .heightIn(min = 58.dp)
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                            .semantics {
                                contentDescription = "Edit ${entry.type.label} entry"
                            }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                Logic.entrySummary(entry, state.settings.imperial, nowMs),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (entry.isRunning) {
                                Text(
                                    Logic.formatClockDuration(entry.durationMs(nowMs)),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colorFor(entry.type)
                                )
                            }
                        }
                        Text(
                            Logic.timeLabel(entry.startMs, zone) +
                                if (entry.source == "watch") " · from watch" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun DayStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.size(52.dp).pressScale(interaction)
            .clip(CircleShape)
            .background(
                if (enabled) {
                    if (isDarkSurface()) Nest.NightRaised else Nest.CreamDeep
                } else {
                    (if (isDarkSurface()) Nest.NightRaised else Nest.CreamDeep)
                        .copy(alpha = 0.4f)
                }
            )
            .clickable(
                interactionSource = interaction, indication = null,
                enabled = enabled, onClick = onClick
            )
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface
                .copy(alpha = if (enabled) 1f else 0.35f)
        )
    }
}

/** Patterns: pill segmented controls, one soft chart, the rhythm card. */
@Composable
fun ChartsScreen(state: UiState, actions: Actions, nowMs: Long = rememberNow()) {
    val zone = ZoneId.systemDefault()
    if (!state.isPro) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text("Patterns", style = MaterialTheme.typography.headlineLarge)
            }
            item {
                ProTeaser(
                    title = "Patterns over 7 and 30 days",
                    body = "Feeds, sleep, diapers and bottle, charted.",
                    actions = actions
                )
            }
            item {
                val series = Logic.dailySeries(
                    state.entries,
                    Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate(), 7, zone, nowMs
                )
                NestPanel {
                    Eyebrow("Feeds · last 7 days · free preview")
                    Spacer(Modifier.height(14.dp))
                    BarChart(
                        values = series.map { it.totals.feeds.toFloat() },
                        labels = series.map {
                            it.date.format(DateTimeFormatter.ofPattern("EEE"))
                        },
                        barColor = colorFor(EntryType.BREAST)
                    )
                }
            }
        }
        return
    }
    var days by remember { mutableStateOf(7) }
    var metric by remember { mutableStateOf("Feeds") }
    val series = Logic.dailySeries(
        state.entries, Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate(), days, zone, nowMs
    )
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
    val metricType = when (metric) {
        "Sleep" -> EntryType.SLEEP
        "Diapers" -> EntryType.DIAPER
        "Bottle" -> EntryType.BOTTLE
        else -> EntryType.BREAST
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Patterns", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(16.dp))
            // Segmented range control
            Row(
                Modifier.clip(RoundedCornerShape(50))
                    .background(if (isDarkSurface()) Nest.NightRaised else Nest.CreamDeep)
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                listOf(7 to "7 days", 30 to "30 days").forEach { (d, label) ->
                    SoftPill(
                        label = label, selected = days == d,
                        selectedColor = Nest.Plum, modifier = Modifier.weight(1f)
                    ) { days = d }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Feeds" to EntryType.BREAST, "Sleep" to EntryType.SLEEP,
                    "Diapers" to EntryType.DIAPER, "Bottle" to EntryType.BOTTLE
                ).forEach { (m, type) ->
                    SoftPill(
                        label = m, selected = metric == m,
                        selectedColor = paletteFor(type).main
                    ) { metric = m }
                }
            }
        }
        item {
            NestPanel {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Eyebrow("$metric per day", color = colorFor(metricType))
                    Text(
                        "avg ${trimNum(if (values.isEmpty()) 0f else values.average().toFloat())}$suffix",
                        style = MaterialTheme.typography.labelLarge,
                        color = colorFor(metricType)
                    )
                }
                Spacer(Modifier.height(16.dp))
                BarChart(
                    values = values,
                    labels = series.map { it.date.format(DateTimeFormatter.ofPattern("M/d")) },
                    barColor = colorFor(metricType),
                    valueSuffix = suffix
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Best day: ${trimNum(values.maxOrNull() ?: 0f)}$suffix",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            val wake = Logic.wakeEstimate(state.entries, nowMs)
            val feedInterval = Logic.typicalFeedIntervalMs(state.entries, nowMs)
            NestPanel(color = softColorFor(EntryType.SLEEP)) {
                Eyebrow("Your baby's usual rhythm", color = colorFor(EntryType.SLEEP))
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            wake?.let { Logic.formatDuration(it.typicalAwakeMs) } ?: "—",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            "usual awake stretch",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            feedInterval?.let { Logic.formatDuration(it) } ?: "—",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            "usual gap between feeds",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "From your logs only — not medical guidance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Growth as a keepsake: a soft curve, measurements threaded down a line,
 * milestones as gentle round checks. Records stay readable if Pro lapses.
 */
@Composable
fun GrowthScreen(state: UiState, actions: Actions) {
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
    val unit = when (metric) {
        "Weight" -> if (state.settings.imperial) "lb" else "kg"
        else -> if (state.settings.imperial) "in" else "cm"
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Growing", style = MaterialTheme.typography.headlineLarge)
        }
        if (!canEdit) {
            item {
                ProTeaser(
                    title = "Growth log & milestones",
                    body = "Already logged stays readable, free forever.",
                    actions = actions
                )
            }
        }
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Weight", "Height", "Head").forEach { m ->
                    SoftPill(
                        label = m, selected = metric == m,
                        selectedColor = Nest.SageDeep
                    ) { metric = m }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = if (canEdit) actions.onAddGrowthClick else actions.onOpenPaywall,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Nest.SageDeep, contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }
        item {
            NestPanel {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Eyebrow("$metric over time", color = Nest.SageDeep)
                    if (values.isNotEmpty()) {
                        Text(
                            "${trimNum(values.last())} $unit",
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (values.size < 2) {
                    EmptyState(
                        "The first marks",
                        "Add two measurements to see the curve."
                    )
                } else {
                    LineChart(
                        values = values,
                        lineColor = if (isDarkSurface()) Nest.SageGlow else Nest.Sage,
                        contentDesc = "$metric chart, ${values.size} measurements, " +
                            "latest ${trimNum(values.last())} $unit"
                    )
                    Text(
                        "No percentiles. No interpretation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        items(growth.reversed(), key = { it.id }) { g ->
            val date = Instant.ofEpochMilli(g.atMs).atZone(ZoneId.systemDefault()).toLocalDate()
            Row(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.width(46.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(42.dp).clip(CircleShape)
                            .background(softColorFor(EntryType.TUMMY)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier.size(12.dp).clip(CircleShape)
                                .background(if (isDarkSurface()) Nest.SageGlow else Nest.Sage)
                        )
                    }
                    Box(
                        Modifier.width(2.dp).height(22.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(Logic.dateLabel(date), style = MaterialTheme.typography.titleMedium)
                        val parts = mutableListOf<String>()
                        g.weightKg?.let { parts.add(Logic.weightLabel(it, state.settings.imperial)) }
                        g.heightCm?.let { parts.add(Logic.lengthLabel(it, state.settings.imperial)) }
                        g.headCm?.let { parts.add("head ${Logic.lengthLabel(it, state.settings.imperial)}") }
                        Text(
                            parts.joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { actions.onDeleteGrowth(g.id) }) {
                        Icon(
                            Icons.Filled.Delete, contentDescription = "Delete measurement",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            NestPanel {
                Eyebrow("Milestones")
                Spacer(Modifier.height(8.dp))
                Text(
                    "Not a screening tool — ask your pediatrician with questions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                MILESTONES.forEach { milestone ->
                    val doneAt = state.milestonesDone[milestone.key]
                    val done = doneAt != null
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(enabled = canEdit) {
                                actions.onToggleMilestone(milestone.key, !done)
                            }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .semantics {
                                contentDescription =
                                    "${milestone.label}, ${if (done) "done" else "not yet"}"
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(34.dp).clip(CircleShape)
                                .background(
                                    if (done) Nest.Sage
                                    else if (isDarkSurface()) Nest.NightRaised else Nest.CreamDeep
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (done) {
                                Icon(
                                    Icons.Filled.Check, contentDescription = null,
                                    tint = Color.White, modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                milestone.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (done) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Text(
                                if (doneAt != null) {
                                    "Done " + Logic.dateLabel(
                                        Instant.ofEpochMilli(doneAt)
                                            .atZone(ZoneId.systemDefault()).toLocalDate()
                                    )
                                } else milestone.ageHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

/** A calm invitation, never a locked door: moon, plain words, one button. */
@Composable
fun ProTeaser(title: String, body: String, actions: Actions) {
    val dark = isDarkSurface()
    Box(
        Modifier.fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(36.dp),
                ambientColor = Nest.Plum.copy(alpha = 0.25f),
                spotColor = Nest.Plum.copy(alpha = 0.25f))
            .clip(RoundedCornerShape(36.dp))
            .background(
                if (dark) Brush.linearGradient(listOf(Nest.NightRaised, Color(0xFF4A2A3A)))
                else Brush.linearGradient(listOf(Color(0xFFF1DFE4), Nest.Blush))
            )
    ) {
        NestMoon(
            modifier = Modifier.align(Alignment.TopEnd)
                .size(width = 118.dp, height = 82.dp)
                .padding(top = 8.dp, end = 10.dp)
                .alpha(0.9f),
            sky = if (dark) Color(0xFF402A3B) else Color(0xFFF1DFE4),
            moon = if (dark) Nest.HoneyGlow else Nest.Honey,
            nest = if (dark) Nest.RoseGlow else Nest.Rose,
            egg = if (dark) Nest.Moonlight else Nest.Paper,
            star = if (dark) Nest.HoneyGlow else Nest.Rose
        )
        Column(Modifier.padding(24.dp)) {
            Eyebrow("Nesthaven Pro", color = if (dark) Nest.HoneyGlow else Nest.RoseDeep)
            Spacer(Modifier.height(6.dp))
            Text(
                title, style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(end = 84.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                body, style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(end = 40.dp)
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = actions.onOpenPaywall,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (dark) Nest.HoneyGlow else Nest.Plum,
                    contentColor = if (dark) Color(0xFF3A2A10) else Nest.Cream
                )
            ) { Text("See Nesthaven Pro") }
            Spacer(Modifier.height(8.dp))
            Text(
                "Core logging, timeline and export stay free forever.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * The paywall as a trust page: plum night-sky hero, an honest free-vs-Pro
 * comparison, plans as calm selectable cards. No countdowns, no pressure —
 * this is a privacy product for parents.
 */
@Composable
fun PaywallScreen(state: UiState, actions: Actions, onClose: () -> Unit = {}) {
    val fallback = listOf(
        Triple(Products.ANNUAL, "$39.99", "per year"),
        Triple(Products.MONTHLY, "$6.99", "per month"),
        Triple(Products.LIFETIME, "$79.99", "one-time, yours for good")
    )
    // Annual preselected; tapping a plan only selects it — purchase
    // happens on the explicit CTA below.
    var selected by remember { mutableStateOf(Products.ANNUAL) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Eyebrow("Nesthaven Pro", color = Nest.RoseDeep)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = actions.onRestore) { Text("Restore") }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Pro plans")
                    }
                }
            }
            Text(
                "Depth, never hostage.",
                style = MaterialTheme.typography.displaySmall
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Everything stays on your phone, free or Pro.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (state.isPro) {
            item {
                NestPanel(color = softColorFor(EntryType.TUMMY)) {
                    Eyebrow("You're Pro", color = Nest.SageDeep)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Manage or cancel in Google Play subscriptions.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        } else {
            items(fallback) { (productId, fallbackPrice, period) ->
                val offer = state.offers.firstOrNull { it.productId == productId }
                val price = offer?.priceLabel?.ifBlank { fallbackPrice } ?: fallbackPrice
                val isSelected = selected == productId
                val featured = productId == Products.ANNUAL
                val perMonth = if (featured) perMonthLabel(price) else null
                val periodLabel = buildString {
                    append("$price ")
                    append(offer?.periodLabel?.ifBlank { period } ?: period)
                    if (perMonth != null) append(" · $perMonth/mo")
                }
                val interaction = remember { MutableInteractionSource() }
                Surface(
                    modifier = Modifier.fillMaxWidth().pressScale(interaction)
                        .shadow(if (isSelected) 10.dp else 3.dp, RoundedCornerShape(32.dp),
                            ambientColor = Nest.Rose.copy(alpha = 0.22f),
                            spotColor = Nest.Rose.copy(alpha = 0.22f))
                        .clickable(interactionSource = interaction, indication = null) {
                            selected = productId
                        }
                        .semantics {
                            contentDescription =
                                "Select ${planName(productId)} plan, $periodLabel"
                        },
                    shape = RoundedCornerShape(32.dp),
                    color = when {
                        isSelected && isDarkSurface() -> Color(0xFF5E3428)
                        isSelected -> Nest.Blush
                        else -> MaterialTheme.colorScheme.surface
                    }
                ) {
                    Row(
                        Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape)
                                .background(
                                    if (isSelected) Nest.Plum
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Filled.Check, contentDescription = null,
                                    tint = Nest.Cream, modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    planName(productId),
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                if (featured) {
                                    Spacer(Modifier.width(10.dp))
                                    Box(
                                        Modifier.clip(RoundedCornerShape(50))
                                            .background(Nest.Plum)
                                            .padding(horizontal = 11.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            "7 DAYS FREE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Nest.HoneyGlow
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(periodLabel, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                when (productId) {
                                    Products.ANNUAL -> "Best value"
                                    Products.MONTHLY -> "Flexible, cancel anytime"
                                    else -> "Pay once"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (selected == Products.ANNUAL) {
                item {
                    NestPanel {
                        Eyebrow("How the trial works")
                        Spacer(Modifier.height(12.dp))
                        TrialStep("Today", "Full Pro, no charge")
                        TrialStep("Day 5", "Reminder before billing")
                        TrialStep("Day 7", "Annual plan starts unless cancelled")
                    }
                }
            }
            item {
                Button(
                    onClick = { actions.onPurchase(selected) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Nest.Plum, contentColor = Nest.Cream
                    )
                ) {
                    Text(
                        if (selected == Products.ANNUAL) "Start 7-day free trial"
                        else "Continue with ${planName(selected)}",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = actions.onRestore) {
                        Text("Restore purchases")
                    }
                    TextButton(onClick = onClose) { Text("Not now") }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Subscriptions renew automatically unless cancelled in Google Play " +
                        "at least 24 hours before the period ends. The 7-day trial " +
                        "converts to the annual plan unless cancelled during the trial. " +
                        "Prices come from Google Play for your country (US list prices " +
                        "are shown until Play prices load); taxes may apply. " +
                        "Lifetime is a one-time purchase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.billingMessage?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        it, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        item {
            NestPanel {
                Eyebrow("Free forever")
                Spacer(Modifier.height(12.dp))
                listOf(
                    "One child, all core logging",
                    "Timeline and daily totals",
                    "Feeding reminders and home-screen widget",
                    "Basic watch logging",
                    "Export and import, always free"
                ).forEach { line -> CheckLine(line, Nest.Sage) }
                Spacer(Modifier.height(18.dp))
                Eyebrow("Pro adds", color = Nest.RoseDeep)
                Spacer(Modifier.height(12.dp))
                listOf(
                    "Unlimited children",
                    "7/30-day pattern charts",
                    "Next-nap estimate",
                    "Growth curve + milestones",
                    "Pediatrician summary PDF",
                    "Watch extras"
                ).forEach { line -> CheckLine(line, Nest.Rose) }
                Spacer(Modifier.height(14.dp))
                Text(
                    "If Pro lapses, entries stay readable and exportable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

private fun planName(productId: String): String = when (productId) {
    Products.ANNUAL -> "Annual"
    Products.MONTHLY -> "Monthly"
    else -> "Lifetime"
}

/** "$39.99" -> "$3.33"; null when the price label has no parseable number. */
private fun perMonthLabel(price: String): String? {
    val match = Regex("""[0-9]+(?:[.,][0-9]+)?""").find(price) ?: return null
    val value = match.value.replace(',', '.').toDoubleOrNull() ?: return null
    val prefix = price.substring(0, match.range.first).trim()
    return prefix + String.format(java.util.Locale.US, "%.2f", value / 12.0)
}

@Composable
private fun TrialStep(day: String, text: String) {
    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(
            day,
            style = MaterialTheme.typography.titleSmall,
            color = Nest.RoseDeep,
            modifier = Modifier.width(64.dp)
        )
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun CheckLine(text: String, tint: Color) {
    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(26.dp).clip(CircleShape)
                .background(tint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Check, contentDescription = null,
                tint = tint, modifier = Modifier.size(15.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** More: children, settings, your data, Pro, about — grouped soft panels. */
@Composable
fun MoreScreen(state: UiState, actions: Actions) {
    val settings = state.settings
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("The nest", style = MaterialTheme.typography.headlineLarge)
        }
        item {
            NestPanel {
                Eyebrow("Children")
                Spacer(Modifier.height(14.dp))
                state.children.forEach { child ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AvatarDot(child.name, childColor(child.colorIndex))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                child.name, style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                Logic.ageLabel(child.birthEpochDay, LocalDate.now()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { actions.onRenameChild(child) }) {
                            Text("Edit")
                        }
                        IconButton(onClick = { actions.onDeleteChild(child) }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete ${child.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = actions.onAddChildClick,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add a child")
                }
                if (!state.isPro) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Free: one child. Existing children are never locked.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            NestPanel {
                Eyebrow("Settings")
                Spacer(Modifier.height(8.dp))
                SettingRow(
                    title = "Imperial units (oz, lb, °F)",
                    checked = settings.imperial
                ) { v -> actions.onUpdateSettings { it.copy(imperial = v) } }
                Spacer(Modifier.height(14.dp))
                Text("Theme", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { actions.onCreateChild(name.ifBlank { "Baby" }, birthDay) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Nest.Rose, contentColor = Color.White
                    )
                ) {
                    Text(
                        "Start logging — free",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = actions.onSeedDemo,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    shape = RoundedCornerShape(50)
                ) { Text("Explore with sample data first") }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (isDarkSurface()) Nest.NightRaised else Nest.CreamDeep)
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        SoftPill(
                            label = mode.name.lowercase()
                                .replaceFirstChar { it.uppercase() },
                            selected = settings.themeMode == mode,
                            selectedColor = Nest.Plum,
                            modifier = Modifier.weight(1f)
                        ) { actions.onUpdateSettings { it.copy(themeMode = mode) } }
                    }
                }
                Spacer(Modifier.height(14.dp))
                SettingRow(
                    title = "Feeding reminder",
                    checked = settings.reminderEnabled
                ) { v ->
                    actions.onSetReminder(v, settings.reminderHours)
                    if (v) actions.onRequestNotifications()
                }
                if (settings.reminderEnabled) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2f, 3f, 4f).forEach { hours ->
                            SoftPill(
                                label = "after ${hours.toInt()}h",
                                selected = settings.reminderHours == hours,
                                selectedColor = Nest.Rose
                            ) { actions.onSetReminder(true, hours) }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                SettingRow(
                    title = "App lock",
                    subtitle = "Fingerprint, face or device PIN.",
                    checked = settings.appLock
                ) { v -> actions.onSetAppLock(v) }
            }
        }
        item {
            NestPanel {
                Eyebrow("Your data")
                Spacer(Modifier.height(10.dp))
                Text(
                    "Always free. No server, no INTERNET permission.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = actions.onOpenPrivacy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(50)
                ) { Text("Why your data stays here") }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = actions.onExportJson,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDarkSurface()) Nest.HoneyGlow else Nest.Plum,
                        contentColor = if (isDarkSurface()) Color(0xFF3A2A10) else Nest.Cream
                    )
                ) { Text("Export backup (JSON)") }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = actions.onExportCsv,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(50)
                ) { Text("Export entries (CSV)") }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = actions.onImport,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(50)
                ) { Text("Import backup (JSON or CSV)") }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { if (state.isPro) actions.onExportPdf() else actions.onOpenPaywall() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        if (state.isPro) "Pediatrician summary (PDF)"
                        else "Pediatrician summary PDF (Pro)"
                    )
                }
            }
        }
        item {
            NestPanel(color = softColorFor(EntryType.BREAST)) {
                Eyebrow("Nesthaven Pro", color = Nest.RoseDeep)
                Spacer(Modifier.height(10.dp))
                if (state.isPro) {
                    Text(
                        "Pro is active.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                } else {
                    Text(
                        "Charts, growth, milestones and more.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = actions.onOpenPaywall,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Nest.Plum, contentColor = Nest.Cream
                        )
                    ) { Text("See Pro plans") }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = actions.onRestore,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(50)
                ) { Text("Restore purchases") }
            }
        }
        item {
            NestPanel {
                Eyebrow("About & privacy")
                Spacer(Modifier.height(12.dp))
                Text(
                    "No account, no ads, no analytics. Your logs stay on this " +
                        "phone unless you export them. The watch talks only to " +
                        "your phone.",
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Not a medical device — no advice, diagnosis or assessment. " +
                        "Talk to your pediatrician with health questions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftPill(
                        label = "Privacy policy", selected = false,
                        selectedColor = Nest.Plum
                    ) { actions.onOpenUrl(Links.PRIVACY) }
                    SoftPill(
                        label = "Support", selected = false,
                        selectedColor = Nest.Plum
                    ) { actions.onOpenUrl(Links.SUPPORT) }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Questions? ${Links.EMAIL}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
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
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(
                    subtitle, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Nest.Sage,
                checkedThumbColor = Color.White,
                uncheckedTrackColor = if (isDarkSurface()) Nest.NightRaised else Nest.CreamDeep,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

/**
 * Onboarding as a welcome card: plum night sky, the nest illustration,
 * a serif greeting, then the form resting in a cream sheet.
 */
@Composable
fun OnboardingScreen(state: UiState, actions: Actions) {
    var name by remember { mutableStateOf("") }
    var birthDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var showDatePicker by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(
                Modifier.fillMaxWidth()
                    .shadow(12.dp, RoundedCornerShape(40.dp),
                        ambientColor = Nest.Plum.copy(alpha = 0.35f),
                        spotColor = Nest.Plum.copy(alpha = 0.35f))
                    .clip(RoundedCornerShape(40.dp))
                    .background(
                        Brush.verticalGradient(listOf(Nest.Plum, Color(0xFF33202F)))
                    )
            ) {
                Column(
                    Modifier.padding(horizontal = 28.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = actions.onSeedDemo) {
                            Text("Skip", color = Nest.HoneyGlow)
                        }
                    }
                    NestMoon(
                        modifier = Modifier.size(width = 148.dp, height = 102.dp),
                        sky = Nest.Plum,
                        moon = Nest.HoneyGlow,
                        nest = Nest.RoseGlow,
                        egg = Nest.Moonlight,
                        star = Nest.HoneyGlow
                    )
                    Spacer(Modifier.height(6.dp))
                    Eyebrow("Welcome to Nesthaven", color = Nest.HoneyGlow)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "A quiet logbook\nfor loud nights.",
                        style = MaterialTheme.typography.displayMedium,
                        color = Nest.Moonlight,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "No account. No ads. Data never leaves this phone.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Nest.MoonlightSoft,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        item {
            NestPanel(contentPadding = 24.dp) {
                Eyebrow("Who are we logging for?")
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Baby's name") },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Born ${LocalDate.ofEpochDay(birthDay)}")
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (isDarkSurface()) Nest.NightRaised else Nest.CreamDeep)
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SoftPill(
                        label = "Metric (ml, kg)",
                        selected = !state.settings.imperial,
                        selectedColor = Nest.Plum,
                        modifier = Modifier.weight(1f)
                    ) { actions.onUpdateSettings { it.copy(imperial = false) } }
                    SoftPill(
                        label = "Imperial (oz, lb)",
                        selected = state.settings.imperial,
                        selectedColor = Nest.Plum,
                        modifier = Modifier.weight(1f)
                    ) { actions.onUpdateSettings { it.copy(imperial = true) } }
                }

            }
        }
        item {
            Column(
                Modifier.padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Nesthaven is a logbook, not a medical device, and does not " +
                        "provide medical advice or diagnosis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
            }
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

/**
 * Designed trust screen: the privacy story as one calm panel, not a
 * settings list. Export actions are the real ones.
 */
@Composable
fun PrivacyTrustScreen(state: UiState, actions: Actions) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(
                Modifier.fillMaxWidth()
                    .shadow(10.dp, RoundedCornerShape(36.dp),
                        ambientColor = Nest.Plum.copy(alpha = 0.35f),
                        spotColor = Nest.Plum.copy(alpha = 0.35f))
                    .clip(RoundedCornerShape(36.dp))
                    .background(Brush.linearGradient(listOf(Nest.Plum, Color(0xFF33202F))))
            ) {
                NestMoon(
                    modifier = Modifier.align(Alignment.TopEnd)
                        .size(width = 138.dp, height = 96.dp)
                        .padding(top = 12.dp, end = 14.dp),
                    sky = Nest.Plum, moon = Nest.HoneyGlow,
                    nest = Nest.RoseGlow, egg = Nest.Moonlight, star = Nest.HoneyGlow
                )
                Column(Modifier.padding(22.dp)) {
                    Eyebrow("Private by design", color = Nest.HoneyGlow)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Nothing leaves\nthis phone.",
                        style = MaterialTheme.typography.displaySmall,
                        color = Nest.Moonlight
                    )
                }
            }
        }
        item {
            NestPanel {
                listOf(
                    "No account" to "Open it and log. Nothing to sign up for.",
                    "No INTERNET permission" to
                        "Android itself blocks uploads — there is no server.",
                    "No ads, no analytics" to "Nobody is watching the logbook.",
                    "Watch talks to your phone" to "Never to a cloud."
                ).forEach { (title, body) ->
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape)
                                .background(Nest.Sage.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Check, contentDescription = null,
                                tint = Nest.SageDeep, modifier = Modifier.size(15.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                body, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        item {
            NestPanel {
                Eyebrow("Your data, your file")
                Spacer(Modifier.height(8.dp))
                Text(
                    "Export is always free — free plan included.",
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = actions.onExportJson,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDarkSurface()) Nest.HoneyGlow else Nest.Plum,
                        contentColor = if (isDarkSurface()) Color(0xFF3A2A10) else Nest.Cream
                    )
                ) { Text("Export backup (JSON)") }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = actions.onExportCsv,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(50)
                ) { Text("Export entries (CSV)") }
            }
        }
    }
}

/**
 * Phone-UI rendering of the home-screen widget (mirrors the Glance
 * widget's content and colours) for the Play screenshot story.
 */
@Composable
fun WidgetShowcaseScreen(state: UiState) {
    val child = state.selectedChild
    val now = Demo.nowMs()
    val lastFeed = state.entries
        .filter { it.type == EntryType.BREAST || it.type == EntryType.BOTTLE }
        .maxByOrNull { it.startMs }
    val lastDiaper = state.entries
        .filter { it.type == EntryType.DIAPER }
        .maxByOrNull { it.startMs }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Nest.PlumSoft, Nest.Plum)))
            .padding(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Eyebrow("Wednesday, Dec 23", color = Nest.HoneyGlow)
        Spacer(Modifier.height(8.dp))
        Text(
            "Log from your\nhome screen",
            style = MaterialTheme.typography.displaySmall,
            color = Nest.Moonlight
        )
        Spacer(Modifier.height(28.dp))
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = Nest.Paper,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(22.dp)) {
                Text(
                    "☾  ${child?.name ?: "Nesthaven"}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Nest.Cocoa
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Last feed " + (lastFeed?.let { Logic.formatAgo(it.startMs, now) }
                        ?: "no feeds yet"),
                    style = MaterialTheme.typography.bodyLarge, color = Nest.Cocoa
                )
                Text(
                    "Last diaper " + (lastDiaper?.let { Logic.formatAgo(it.startMs, now) }
                        ?: "no diapers yet"),
                    style = MaterialTheme.typography.bodyMedium, color = Nest.CocoaSoft
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WidgetPill("Bottle 120ml", Nest.HoneySoft, Color(0xFF7A5510), Modifier.weight(1f))
                    WidgetPill("Wet diaper", Nest.SageSoft, Nest.SageDeep, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WidgetPill("Dirty diaper", Nest.SageSoft, Nest.SageDeep, Modifier.weight(1f))
                    WidgetPill("Sleep on/off", Color(0xFFEBDCE4), Nest.Plum, Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            "One tap. Phone back down.",
            style = MaterialTheme.typography.titleMedium,
            color = Nest.MoonlightSoft
        )
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            listOf(Nest.HoneyGlow, Nest.MoonlightSoft, Nest.MoonlightSoft).forEach { c ->
                Box(
                    Modifier.padding(horizontal = 4.dp).size(8.dp)
                        .clip(CircleShape).background(c)
                )
            }
        }
    }
}

@Composable
private fun WidgetPill(label: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(bg)
            .padding(horizontal = 14.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}
