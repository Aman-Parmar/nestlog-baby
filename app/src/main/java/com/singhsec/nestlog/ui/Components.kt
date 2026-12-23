package com.singhsec.nestlog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.singhsec.nestlog.core.EntryType
import kotlin.math.max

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

@Composable
fun colorFor(type: EntryType): Color = when (type) {
    EntryType.BREAST, EntryType.BOTTLE -> MaterialTheme.colorScheme.secondary
    EntryType.SLEEP -> MaterialTheme.colorScheme.primary
    EntryType.DIAPER -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun SectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}

@Composable
fun StatBlock(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Simple rounded bar chart drawn with Canvas. Values >= 0. */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    barColor: Color,
    modifier: Modifier = Modifier,
    valueSuffix: String = ""
) {
    val maxValue = max(values.maxOrNull() ?: 0f, 0.001f)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(170.dp)
                .semantics {
                    contentDescription = "Bar chart, maximum ${trimNum(maxValue)}$valueSuffix"
                }
        ) {
            val chartH = size.height - 8.dp.toPx()
            // gridlines
            for (i in 0..3) {
                val y = chartH - chartH * i / 3f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            if (values.isEmpty()) return@Canvas
            val slot = size.width / values.size
            val barW = slot * 0.58f
            values.forEachIndexed { index, v ->
                val h = (v / maxValue) * chartH
                val x = slot * index + (slot - barW) / 2f
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, chartH - h),
                    size = Size(barW, h.coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val shown = if (labels.size <= 8) labels
            else listOf(labels.first(), labels[labels.size / 2], labels.last())
            shown.forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Line chart for growth measurements. */
@Composable
fun LineChart(
    values: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    contentDesc: String = "Growth chart"
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    Box(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(190.dp)
                .semantics { contentDescription = contentDesc }
        ) {
            val pad = 14.dp.toPx()
            val w = size.width - pad * 2
            val h = size.height - pad * 2
            for (i in 0..3) {
                val y = pad + h * i / 3f
                drawLine(gridColor, Offset(pad, y), Offset(pad + w, y), strokeWidth = 1f)
            }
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
                val path = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    points.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(path, lineColor, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
            }
            points.forEach { drawCircle(lineColor, radius = 5.5f, center = it) }
        }
    }
}

fun trimNum(v: Float): String =
    if (v == v.toInt().toFloat()) v.toInt().toString() else "%.1f".format(v)

@Composable
fun EmptyState(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Filled.ChildCare, contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            body, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
