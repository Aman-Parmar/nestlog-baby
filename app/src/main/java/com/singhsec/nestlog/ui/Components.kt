package com.singhsec.nestlog.ui

import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import kotlin.math.max

// ---------------------------------------------------------------------------
// Per-activity colour language. Each kind of log owns a hue everywhere it
// appears — dock, timeline ribbon, charts, watch — so a parent learns the
// colours once and reads the day at a glance, half-asleep.
// ---------------------------------------------------------------------------

data class TypePalette(val main: Color, val softLight: Color, val softDark: Color)

fun paletteFor(type: EntryType): TypePalette = when (type) {
    EntryType.BREAST -> TypePalette(Color(0xFFC96F52), Color(0xFFF8DFD2), Color(0xFF5E3428))
    EntryType.BOTTLE -> TypePalette(Color(0xFFC08A2D), Color(0xFFFBE8BE), Color(0xFF57431C))
    EntryType.DIAPER -> TypePalette(Color(0xFF6E8F66), Color(0xFFDCE8D2), Color(0xFF37492F))
    EntryType.SLEEP -> TypePalette(Color(0xFF6E4A5E), Color(0xFFEBDCE4), Color(0xFF4A2E3F))
    EntryType.SOLIDS -> TypePalette(Color(0xFFB4653A), Color(0xFFF6DEC9), Color(0xFF57331F))
    EntryType.PUMP -> TypePalette(Color(0xFF5E8A8A), Color(0xFFD8E8E4), Color(0xFF2C4442))
    EntryType.TUMMY -> TypePalette(Color(0xFF7FA36B), Color(0xFFE4EFD6), Color(0xFF3C4D2E))
    EntryType.TEMP -> TypePalette(Color(0xFFC0534A), Color(0xFFF8DCD6), Color(0xFF572A26))
    EntryType.NOTE -> TypePalette(Color(0xFF8A6D5C), Color(0xFFEEE1D4), Color(0xFF4A3A30))
}

@Composable
fun isDarkSurface(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.3f

@Composable
fun colorFor(type: EntryType): Color {
    val p = paletteFor(type)
    return if (isDarkSurface()) {
        // Lift the hue toward moonlight so it stays legible at night.
        Color(
            red = p.main.red + (1f - p.main.red) * 0.45f,
            green = p.main.green + (1f - p.main.green) * 0.45f,
            blue = p.main.blue + (1f - p.main.blue) * 0.45f
        )
    } else p.main
}

@Composable
fun softColorFor(type: EntryType): Color {
    val p = paletteFor(type)
    return if (isDarkSurface()) p.softDark else p.softLight
}

fun iconFor(type: EntryType): ImageVector = when (type) {
    EntryType.BREAST -> Icons.Filled.Favorite
    EntryType.BOTTLE -> Icons.Filled.LocalDrink
    EntryType.SOLIDS -> Icons.Filled.Restaurant
    EntryType.DIAPER -> Icons.Filled.ChildCare
    EntryType.SLEEP -> Icons.Filled.Bedtime
    EntryType.PUMP -> Icons.Filled.WaterDrop
    EntryType.TUMMY -> Icons.Filled.ChildCare
    EntryType.TEMP -> Icons.Filled.Thermostat
    EntryType.NOTE -> Icons.Filled.NoteAlt
}

// ---------------------------------------------------------------------------
// Motion: gentle, and off when the system animator scale says so.
// ---------------------------------------------------------------------------

@Composable
fun motionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
            ) > 0f
        }.getOrDefault(true)
    }
}

/** Soft press feedback: the button settles like a cushion, never bounces. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val enabled = motionEnabled()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.965f else 1f,
        animationSpec = tween(durationMillis = 140),
        label = "pressScale"
    )
    return this.scale(scale)
}

// ---------------------------------------------------------------------------
// Signature surfaces
// ---------------------------------------------------------------------------

/** The nest panel: 32dp corners, warm paper, a whisper of shadow. */
@Composable
fun NestPanel(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    contentPadding: Dp = 20.dp,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth()
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(32.dp),
                ambientColor = Nest.Rose.copy(alpha = 0.18f),
                spotColor = Nest.Rose.copy(alpha = 0.18f)),
        shape = RoundedCornerShape(32.dp),
        color = color
    ) {
        Column(Modifier.padding(contentPadding)) { content() }
    }
}

/** Small tracked-out label above a section — editorial, not a card title. */
@Composable
fun Eyebrow(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color
    )
}

/** Kept for compatibility; now renders as a nest panel with an eyebrow. */
@Composable
fun SectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    NestPanel(modifier = modifier) {
        if (title != null) {
            Eyebrow(title)
            Spacer(Modifier.height(12.dp))
        }
        content()
    }
}

/** A soft stat pebble: serif number over a quiet label. */
@Composable
fun StatPebble(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(tint)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
fun StatBlock(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Round icon medallion in the activity's own colour. */
@Composable
fun TypeMedallion(type: EntryType, size: Dp = 46.dp, iconSize: Dp = 23.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(softColorFor(type)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            iconFor(type), contentDescription = null,
            tint = colorFor(type), modifier = Modifier.size(iconSize)
        )
    }
}

// ---------------------------------------------------------------------------
// The nest motif — hand-drawn with Canvas, no image assets.
// A crescent moon over a woven nest with one egg, stars around.
// ---------------------------------------------------------------------------

@Composable
fun NestMoon(
    modifier: Modifier = Modifier,
    sky: Color,
    moon: Color = Nest.Honey,
    nest: Color = Nest.Rose,
    egg: Color = Nest.Cream,
    star: Color = Nest.Honey
) {
    Canvas(modifier.semantics { contentDescription = "Nesthaven nest and crescent moon" }) {
        val w = size.width
        val h = size.height
        // Stars
        val stars = listOf(
            0.12f to 0.16f, 0.30f to 0.08f, 0.78f to 0.12f,
            0.90f to 0.30f, 0.66f to 0.05f, 0.06f to 0.42f, 0.94f to 0.52f
        )
        stars.forEachIndexed { i, (fx, fy) ->
            val r = (if (i % 2 == 0) 3.2f else 2.1f) * (w / 320f).coerceAtLeast(0.6f)
            drawCircle(star.copy(alpha = 0.85f), radius = r, center = Offset(w * fx, h * fy))
        }
        // Crescent moon, upper right of the nest — a true clipped
        // crescent so it sits cleanly on any gradient sky.
        val moonCenter = Offset(w * 0.60f, h * 0.34f)
        val moonR = w * 0.21f
        val moonPath = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(moonCenter, moonR))
        }
        val cutPath = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    Offset(moonCenter.x + moonR * 0.52f, moonCenter.y - moonR * 0.30f),
                    moonR * 0.86f
                )
            )
        }
        val crescent = Path().apply {
            op(moonPath, cutPath, androidx.compose.ui.graphics.PathOperation.Difference)
        }
        drawPath(crescent, moon)
        // Egg resting in the nest
        drawOval(
            egg,
            topLeft = Offset(w * 0.435f, h * 0.54f),
            size = Size(w * 0.13f, h * 0.20f)
        )
        // Woven nest: layered arcs
        val nestColors = listOf(
            nest, nest.copy(alpha = 0.75f), nest.copy(alpha = 0.55f), nest.copy(alpha = 0.38f)
        )
        nestColors.forEachIndexed { i, c ->
            val inset = i * w * 0.035f
            drawArc(
                color = c,
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(w * 0.16f + inset, h * 0.40f + i * h * 0.045f),
                size = Size(w * 0.68f - inset * 2, h * 0.52f),
                style = Stroke(width = h * 0.045f, cap = StrokeCap.Round)
            )
        }
        // Twig ticks along the rim
        for (i in 0..8) {
            val fx = 0.24f + i * 0.065f
            val topY = h * (0.74f + kotlin.math.abs(i - 4) * 0.012f)
            drawLine(
                nest.copy(alpha = 0.8f),
                Offset(w * fx, topY),
                Offset(w * (fx + 0.018f), topY + h * 0.055f),
                strokeWidth = h * 0.016f, cap = StrokeCap.Round
            )
        }
    }
}

// ---------------------------------------------------------------------------
// The day ribbon: the whole day as one soft track. Sleep is a plum span,
// every log a coloured bead, "now" a honey marker. Readable at a glance.
// ---------------------------------------------------------------------------

@Composable
fun DayRibbon(
    entries: List<EntryData>,
    dayStartMs: Long,
    dayEndMs: Long,
    nowMs: Long,
    modifier: Modifier = Modifier
) {
    val track = if (isDarkSurface()) Nest.NightRaised else Nest.CreamDeep
    val sleepColor = colorFor(EntryType.SLEEP)
    val beadColors = entries.map { it.type to colorFor(it.type) }
    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(46.dp)
                .semantics { contentDescription = "Today's rhythm ribbon" }
        ) {
            val span = (dayEndMs - dayStartMs).coerceAtLeast(1L).toFloat()
            fun x(ms: Long): Float =
                ((ms - dayStartMs).coerceIn(0L, dayEndMs - dayStartMs) / span) * size.width
            val midY = size.height * 0.52f
            // Track
            drawRoundRect(
                color = track,
                topLeft = Offset(0f, midY - 11f),
                size = Size(size.width, 22f),
                cornerRadius = CornerRadius(11f, 11f)
            )
            // Sleep spans
            entries.filter { it.type == EntryType.SLEEP }.forEach { e ->
                val x1 = x(e.startMs)
                val x2 = x(e.endMs ?: nowMs)
                if (x2 > x1) {
                    drawRoundRect(
                        color = sleepColor.copy(alpha = 0.75f),
                        topLeft = Offset(x1, midY - 11f),
                        size = Size(max(x2 - x1, 12f), 22f),
                        cornerRadius = CornerRadius(11f, 11f)
                    )
                }
            }
            // Beads for everything else
            entries.forEachIndexed { i, e ->
                if (e.type == EntryType.SLEEP) return@forEachIndexed
                drawCircle(
                    color = beadColors[i].second,
                    radius = 12f,
                    center = Offset(x(e.startMs), midY)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = 4.2f,
                    center = Offset(x(e.startMs), midY)
                )
            }
            // Now marker
            if (nowMs in dayStartMs..dayEndMs) {
                val nx = x(nowMs)
                drawLine(
                    Nest.Honey, Offset(nx, 2f), Offset(nx, size.height - 2f),
                    strokeWidth = 4f, cap = StrokeCap.Round
                )
                drawCircle(Nest.Honey, radius = 7f, center = Offset(nx, 7f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("12a", "6a", "12p", "6p", "12a").forEach {
                Text(
                    it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Charts — soft fills, pill bars, a dashed average, no gridline cage.
// ---------------------------------------------------------------------------

@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    barColor: Color,
    modifier: Modifier = Modifier,
    valueSuffix: String = ""
) {
    val maxValue = max(values.maxOrNull() ?: 0f, 0.001f)
    val avg = if (values.isEmpty()) 0f else values.average().toFloat()
    val trackColor = if (isDarkSurface()) Nest.NightRaised else Nest.CreamDeep
    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(180.dp)
                .semantics {
                    contentDescription = "Bar chart, maximum ${trimNum(maxValue)}$valueSuffix"
                }
        ) {
            val chartH = size.height - 10.dp.toPx()
            if (values.isEmpty()) return@Canvas
            val slot = size.width / values.size
            val barW = (slot * 0.52f).coerceAtMost(34.dp.toPx())
            values.forEachIndexed { index, v ->
                val x = slot * index + (slot - barW) / 2f
                // Track behind each bar so quiet days still read as days.
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barW, chartH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
                val h = (v / maxValue) * chartH
                if (h > 4f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(barColor.copy(alpha = 0.75f), barColor)
                        ),
                        topLeft = Offset(x, chartH - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }
            // Dashed average line
            if (avg > 0f) {
                val y = chartH - (avg / maxValue) * chartH
                var dx = 0f
                while (dx < size.width) {
                    drawLine(
                        barColor.copy(alpha = 0.55f),
                        Offset(dx, y), Offset(minOf(dx + 14f, size.width), y),
                        strokeWidth = 3f, cap = StrokeCap.Round
                    )
                    dx += 26f
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val shown = if (labels.size <= 8) labels
            else listOf(labels.first(), labels[labels.size / 2], labels.last())
            shown.forEach {
                Text(
                    it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Growth curve: a smooth keepsake line over a soft wash. */
@Composable
fun LineChart(
    values: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    contentDesc: String = "Growth chart"
) {
    Box(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(200.dp)
                .semantics { contentDescription = contentDesc }
        ) {
            val pad = 16.dp.toPx()
            val w = size.width - pad * 2
            val h = size.height - pad * 2
            if (values.isEmpty()) return@Canvas
            val minV = values.min()
            val maxV = values.max()
            val span = max(maxV - minV, 0.001f)
            val points = values.mapIndexed { index, v ->
                val x = if (values.size == 1) pad + w / 2f
                else pad + w * index / (values.size - 1).toFloat()
                val y = pad + h - ((v - minV) / span) * h
                Offset(x, y)
            }
            if (points.size > 1) {
                val line = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        val prev = points[i - 1]
                        val cur = points[i]
                        val midX = (prev.x + cur.x) / 2f
                        cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                    }
                }
                val wash = Path().apply {
                    addPath(line)
                    lineTo(points.last().x, pad + h)
                    lineTo(points.first().x, pad + h)
                    close()
                }
                drawPath(
                    wash,
                    Brush.verticalGradient(
                        listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f))
                    )
                )
                drawPath(line, lineColor, style = Stroke(width = 5f, cap = StrokeCap.Round))
            }
            points.forEach { p ->
                drawCircle(lineColor.copy(alpha = 0.25f), radius = 13f, center = p)
                drawCircle(lineColor, radius = 6f, center = p)
                drawCircle(Color.White, radius = 2.4f, center = p)
            }
        }
    }
}

fun trimNum(v: Float): String =
    if (v == v.toInt().toFloat()) v.toInt().toString() else "%.1f".format(v)

@Composable
fun EmptyState(title: String, body: String) {
    val dark = isDarkSurface()
    Column(
        Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NestMoon(
            modifier = Modifier.size(width = 150.dp, height = 104.dp),
            sky = MaterialTheme.colorScheme.background,
            moon = if (dark) Nest.HoneyGlow else Nest.Honey,
            nest = if (dark) Nest.RoseGlow else Nest.Rose,
            egg = if (dark) Nest.Moonlight else Nest.Paper,
            star = if (dark) Nest.HoneyGlow else Nest.BlushDeep
        )
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            body, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** A quiet pill button used for secondary log actions and filters. */
@Composable
fun SoftPill(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val bg = if (selected) selectedColor
    else if (isDarkSurface()) Nest.NightRaised else Nest.CreamDeep
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    Box(
        modifier.pressScale(interaction)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
    }
}

@Composable
fun AvatarDot(name: String, color: Color, size: Dp = 44.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().firstOrNull()?.uppercase() ?: "•",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White, fontWeight = FontWeight.Bold
        )
    }
}
