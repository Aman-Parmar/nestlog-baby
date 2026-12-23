package com.singhsec.nestlog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.singhsec.nestlog.core.ChildData
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.core.GrowthData
import com.singhsec.nestlog.core.Logic
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BirthDatePicker(
    initialEpochDay: Long,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit
) {
    val initialMillis = LocalDate.ofEpochDay(initialEpochDay)
        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = pickerState.selectedDateMillis ?: initialMillis
                onPick(
                    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                )
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        DatePicker(state = pickerState)
    }
}

@Composable
fun LogDialog(
    type: EntryType,
    state: UiState,
    onDismiss: () -> Unit,
    onLog: (EntryData) -> Unit,
    onStartTimer: (EntryType, String?) -> Unit
) {
    val child = state.selectedChild ?: return
    val imperial = state.settings.imperial
    var amountMl by remember { mutableDoubleStateOf(state.settings.lastBottleMl) }
    var subtype by remember {
        mutableStateOf(
            when (type) {
                EntryType.DIAPER -> "wet"
                EntryType.BOTTLE -> "breastmilk"
                else -> ""
            }
        )
    }
    var note by remember { mutableStateOf("") }
    var tempText by remember { mutableStateOf(if (imperial) "98.6" else "37.0") }
    var manualMinutes by remember { mutableStateOf(60) }
    val now = System.currentTimeMillis()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log ${type.label.lowercase()}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (type) {
                    EntryType.BREAST -> {
                        Text(
                            "Start the timer on a side. Switch sides anytime; " +
                                "Nesthaven tracks left and right separately.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onStartTimer(type, "L"); onDismiss() },
                                modifier = Modifier.weight(1f)
                            ) { Text("Start left") }
                            Button(
                                onClick = { onStartTimer(type, "R"); onDismiss() },
                                modifier = Modifier.weight(1f)
                            ) { Text("Start right") }
                        }
                    }
                    EntryType.BOTTLE -> {
                        Text(
                            Logic.amountLabel(amountMl, imperial),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Slider(
                            value = amountMl.toFloat(),
                            onValueChange = { amountMl = (it / 10).roundToInt() * 10.0 },
                            valueRange = 10f..300f,
                            steps = 28
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = subtype == "breastmilk",
                                onClick = { subtype = "breastmilk" },
                                label = { Text("Breast milk") }
                            )
                            FilterChip(
                                selected = subtype == "formula",
                                onClick = { subtype = "formula" },
                                label = { Text("Formula") }
                            )
                        }
                    }
                    EntryType.DIAPER -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("wet" to "Wet", "dirty" to "Dirty", "mixed" to "Both")
                                .forEach { (value, label) ->
                                    FilterChip(
                                        selected = subtype == value,
                                        onClick = { subtype = value },
                                        label = { Text(label) }
                                    )
                                }
                        }
                    }
                    EntryType.SLEEP -> {
                        Button(
                            onClick = { onStartTimer(type, null); onDismiss() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Start sleep timer") }
                        Text(
                            "Or log a finished sleep ending now:",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30, 60, 90, 120).forEach { minutes ->
                                FilterChip(
                                    selected = manualMinutes == minutes,
                                    onClick = { manualMinutes = minutes },
                                    label = { Text(Logic.formatDuration(minutes * 60_000L)) }
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                onLog(
                                    EntryData(
                                        childId = child.id, type = type,
                                        startMs = now - manualMinutes * 60_000L,
                                        endMs = now, note = note
                                    )
                                )
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Log ${Logic.formatDuration(manualMinutes * 60_000L)} sleep") }
                    }
                    EntryType.PUMP, EntryType.TUMMY -> {
                        Button(
                            onClick = { onStartTimer(type, null); onDismiss() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Start timer") }
                        if (type == EntryType.PUMP) {
                            Text(
                                "You'll add the amount when you stop, or log it now:",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                Logic.amountLabel(amountMl, imperial),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Slider(
                                value = amountMl.toFloat(),
                                onValueChange = { amountMl = (it / 10).roundToInt() * 10.0 },
                                valueRange = 0f..300f,
                                steps = 29
                            )
                        }
                    }
                    EntryType.SOLIDS -> {
                        OutlinedTextField(
                            value = note, onValueChange = { note = it },
                            label = { Text("What did they try?") },
                            placeholder = { Text("e.g. sweet potato") },
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                    EntryType.TEMP -> {
                        OutlinedTextField(
                            value = tempText, onValueChange = { tempText = it },
                            label = { Text(if (imperial) "Temperature °F" else "Temperature °C") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Logged for your records only. Nesthaven does not interpret readings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    EntryType.NOTE -> {
                        OutlinedTextField(
                            value = note, onValueChange = { note = it },
                            label = { Text("Note") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (type != EntryType.SOLIDS && type != EntryType.NOTE &&
                    type != EntryType.BREAST && type != EntryType.SLEEP &&
                    type != EntryType.PUMP && type != EntryType.TUMMY
                ) {
                    OutlinedTextField(
                        value = note, onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (type == EntryType.BOTTLE || type == EntryType.DIAPER ||
                type == EntryType.SOLIDS || type == EntryType.TEMP ||
                type == EntryType.NOTE || type == EntryType.PUMP
            ) {
                Button(onClick = {
                    val tempC = if (type == EntryType.TEMP) {
                        tempText.toDoubleOrNull()?.let {
                            if (imperial) Logic.fToC(it) else it
                        }
                    } else null
                    onLog(
                        EntryData(
                            childId = child.id, type = type, startMs = now,
                            endMs = if (type == EntryType.PUMP) now else null,
                            amountMl = if (type == EntryType.BOTTLE || type == EntryType.PUMP) {
                                amountMl
                            } else null,
                            subtype = subtype.ifBlank { null },
                            note = note, tempC = tempC
                        )
                    )
                    onDismiss()
                }) { Text("Save") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EditEntryDialog(
    entry: EntryData,
    state: UiState,
    onDismiss: () -> Unit,
    onSave: (EntryData) -> Unit,
    onDelete: (EntryData) -> Unit
) {
    var note by remember { mutableStateOf(entry.note) }
    var subtype by remember { mutableStateOf(entry.subtype ?: "") }
    var startMs by remember { mutableLongStateOf(entry.startMs) }
    var endMs by remember { mutableStateOf(entry.endMs) }
    var amountText by remember {
        mutableStateOf(entry.amountMl?.let { it.toInt().toString() } ?: "")
    }
    val zone = ZoneId.systemDefault()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${entry.type.label.lowercase()}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Started ${Logic.timeLabel(startMs, zone)}" +
                        (endMs?.let { " · ended ${Logic.timeLabel(it, zone)}" } ?: " · running"),
                    style = MaterialTheme.typography.bodyLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { startMs -= 5 * 60_000L }) { Text("Start −5m") }
                    OutlinedButton(onClick = { startMs += 5 * 60_000L }) { Text("Start +5m") }
                }
                if (endMs != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { endMs = (endMs ?: startMs) - 5 * 60_000L }) {
                            Text("End −5m")
                        }
                        OutlinedButton(onClick = { endMs = (endMs ?: startMs) + 5 * 60_000L }) {
                            Text("End +5m")
                        }
                    }
                }
                if (entry.type == EntryType.DIAPER) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("wet" to "Wet", "dirty" to "Dirty", "mixed" to "Both")
                            .forEach { (value, label) ->
                                FilterChip(
                                    selected = subtype == value,
                                    onClick = { subtype = value },
                                    label = { Text(label) }
                                )
                            }
                    }
                }
                if (entry.type == EntryType.BOTTLE || entry.type == EntryType.PUMP) {
                    OutlinedTextField(
                        value = amountText, onValueChange = { amountText = it },
                        label = { Text("Amount (ml)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Note") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { onDelete(entry); onDismiss() }) {
                    Text("Delete this entry", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    entry.copy(
                        startMs = startMs,
                        endMs = endMs,
                        subtype = subtype.ifBlank { entry.subtype },
                        amountMl = amountText.toDoubleOrNull() ?: entry.amountMl,
                        note = note
                    )
                )
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ChildDialog(
    existing: ChildData?,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var birthDay by remember {
        mutableLongStateOf(existing?.birthEpochDay ?: LocalDate.now().toEpochDay())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add a child" else "Edit child") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Name") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Born ${LocalDate.ofEpochDay(birthDay)}") }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name.ifBlank { "Baby" }, birthDay); onDismiss() }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
    if (showDatePicker) {
        BirthDatePicker(
            initialEpochDay = birthDay,
            onDismiss = { showDatePicker = false },
            onPick = { birthDay = it; showDatePicker = false }
        )
    }
}

@Composable
fun GrowthDialog(
    state: UiState,
    onDismiss: () -> Unit,
    onSave: (GrowthData) -> Unit
) {
    val child = state.selectedChild ?: return
    val imperial = state.settings.imperial
    var weight by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var head by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add measurement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = weight, onValueChange = { weight = it },
                    label = { Text(if (imperial) "Weight (lb)" else "Weight (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = height, onValueChange = { height = it },
                    label = { Text(if (imperial) "Height (in)" else "Height (cm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = head, onValueChange = { head = it },
                    label = { Text(if (imperial) "Head (in)" else "Head (cm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Fill any you measured. Stored on this phone only.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    GrowthData(
                        childId = child.id,
                        atMs = System.currentTimeMillis(),
                        weightKg = weight.toDoubleOrNull()?.let {
                            if (imperial) Logic.lbToKg(it) else it
                        },
                        heightCm = height.toDoubleOrNull()?.let {
                            if (imperial) Logic.inToCm(it) else it
                        },
                        headCm = head.toDoubleOrNull()?.let {
                            if (imperial) Logic.inToCm(it) else it
                        }
                    )
                )
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            Button(onClick = { onConfirm(); onDismiss() }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PumpStopDialog(
    state: UiState,
    onDismiss: () -> Unit,
    onStop: (Double) -> Unit
) {
    var amountMl by remember { mutableDoubleStateOf(state.settings.lastBottleMl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Finish pumping") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    Logic.amountLabel(amountMl, state.settings.imperial),
                    style = MaterialTheme.typography.titleLarge
                )
                Slider(
                    value = amountMl.toFloat(),
                    onValueChange = { amountMl = (it / 10).roundToInt() * 10.0 },
                    valueRange = 0f..300f,
                    steps = 29
                )
            }
        },
        confirmButton = {
            Button(onClick = { onStop(amountMl); onDismiss() }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
