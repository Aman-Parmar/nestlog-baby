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
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
    val todayUtcMillis = LocalDate.now(ZoneOffset.UTC)
        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = minOf(initialMillis, todayUtcMillis),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                utcTimeMillis <= todayUtcMillis
            override fun isSelectableYear(year: Int): Boolean =
                year <= LocalDate.now().year
        }
    )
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

/** Full date + time picker for editing an entry's start/end. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimePickerDialog(
    initialMs: Long,
    title: String,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val initial = Instant.ofEpochMilli(initialMs).atZone(zone)
    var pickedDay by remember { mutableStateOf<Long?>(null) }
    val day = pickedDay
    if (day == null) {
        BirthDatePicker(
            initialEpochDay = initial.toLocalDate().toEpochDay(),
            onDismiss = onDismiss,
            onPick = { pickedDay = it }
        )
    } else {
        val timeState = rememberTimePickerState(
            initialHour = initial.hour,
            initialMinute = initial.minute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val picked = LocalDate.ofEpochDay(day)
                        .atTime(timeState.hour, timeState.minute)
                        .atZone(zone).toInstant().toEpochMilli()
                    onPick(picked)
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        )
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log ${type.label.lowercase()}") },
        text = { LogDialogContent(type, state, onDismiss, onLog, onStartTimer) },
        confirmButton = {},
        dismissButton = {}
    )
}

/** Dialog body, separated so JVM tests can render it without a dialog window. */
@Composable
internal fun LogDialogContent(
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
    val alreadyRunning = type.isTimer && state.entries.any { it.type == type && it.isRunning }
    val tempC = tempText.toDoubleOrNull()?.let { if (imperial) Logic.fToC(it) else it }
    val tempValid = type != EntryType.TEMP || (tempC != null && tempC in 30.0..45.0)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (alreadyRunning) {
                    Text(
                        "${type.label} is already running — stop it from the Today tab first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                when (type) {
                    EntryType.BREAST -> {
                        Text(
                            "Left and right tracked separately.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onStartTimer(type, "L"); onDismiss() },
                                enabled = !alreadyRunning,
                                modifier = Modifier.weight(1f)
                            ) { Text("Start left") }
                            Button(
                                onClick = { onStartTimer(type, "R"); onDismiss() },
                                enabled = !alreadyRunning,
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
                            enabled = !alreadyRunning,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Start sleep timer") }
                        Text(
                            "Or log finished sleep:",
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
                                        startMs = System.currentTimeMillis() - manualMinutes * 60_000L,
                                        endMs = System.currentTimeMillis(), note = note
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
                            enabled = !alreadyRunning,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Start timer") }
                        if (type == EntryType.PUMP) {
                            Text(
                                "Amount when you stop, or log now:",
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
                            value = note, onValueChange = { note = it.take(500) },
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
                        if (!tempValid) {
                            Text(
                                if (imperial) "Enter a reading between 86°F and 113°F."
                                else "Enter a reading between 30°C and 45°C.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Text(
                            "Records only — not interpreted.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    EntryType.NOTE -> {
                        OutlinedTextField(
                            value = note, onValueChange = { note = it.take(500) },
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
                        value = note, onValueChange = { note = it.take(500) },
                        label = { Text("Note (optional)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            if (type == EntryType.BOTTLE || type == EntryType.DIAPER ||
                type == EntryType.SOLIDS || type == EntryType.TEMP ||
                type == EntryType.NOTE || type == EntryType.PUMP
            ) {
                Button(
                    enabled = tempValid,
                    onClick = {
                    val now = System.currentTimeMillis()
                    onLog(
                        EntryData(
                            childId = child.id, type = type, startMs = now,
                            endMs = if (type == EntryType.PUMP) now else null,
                            amountMl = if (type == EntryType.BOTTLE || type == EntryType.PUMP) {
                                amountMl
                            } else null,
                            subtype = subtype.ifBlank { null },
                            note = note, tempC = if (type == EntryType.TEMP) tempC else null
                        )
                    )
                    onDismiss()
                    }
                ) { Text("Save") }
            }
        }
    }
}

@Composable
fun EditEntryDialog(
    entry: EntryData,
    state: UiState,
    onDismiss: () -> Unit,
    onSave: (EntryData) -> Unit,
    onDelete: (EntryData) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${entry.type.label.lowercase()}") },
        text = { EditEntryDialogContent(entry, state, onDismiss, onSave, onDelete) },
        confirmButton = {},
        dismissButton = {}
    )
}

@Composable
internal fun EditEntryDialogContent(
    entry: EntryData,
    state: UiState,
    onDismiss: () -> Unit,
    onSave: (EntryData) -> Unit,
    onDelete: (EntryData) -> Unit
) {
    val imperial = state.settings.imperial
    var note by remember { mutableStateOf(entry.note) }
    var subtype by remember { mutableStateOf(entry.subtype ?: "") }
    var side by remember { mutableStateOf(entry.side ?: "L") }
    var startMs by remember { mutableLongStateOf(entry.startMs) }
    var endMs by remember { mutableStateOf(entry.endMs) }
    var amountText by remember {
        mutableStateOf(
            entry.amountMl?.let {
                if (imperial) "%.1f".format(Logic.mlToOz(it)) else it.toInt().toString()
            } ?: ""
        )
    }
    var tempText by remember {
        mutableStateOf(
            entry.tempC?.let {
                if (imperial) "%.1f".format(Logic.cToF(it)) else "%.1f".format(it)
            } ?: ""
        )
    }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val amountMl = amountText.toDoubleOrNull()?.let {
        if (imperial) Logic.ozToMl(it) else it
    }
    val amountValid = entry.type !in setOf(EntryType.BOTTLE, EntryType.PUMP) ||
        amountText.isBlank() || (amountMl != null && amountMl in 0.0..2000.0)
    val tempC = tempText.toDoubleOrNull()?.let { if (imperial) Logic.fToC(it) else it }
    val tempValid = entry.type != EntryType.TEMP ||
        tempText.isBlank() || (tempC != null && tempC in 30.0..45.0)
    val timesValid = startMs <= now + 5 * 60_000L &&
        (endMs == null || (endMs!! >= startMs && endMs!! <= now + 5 * 60_000L))
    val valid = amountValid && tempValid && timesValid

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Started ${Logic.dateLabel(java.time.Instant.ofEpochMilli(startMs).atZone(zone).toLocalDate())} " +
                        Logic.timeLabel(startMs, zone) +
                        (endMs?.let { " · ended ${Logic.timeLabel(it, zone)}" } ?: " · running"),
                    style = MaterialTheme.typography.bodyLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickingStart = true }) { Text("Start date/time") }
                    if (endMs != null) {
                        OutlinedButton(onClick = { pickingEnd = true }) { Text("End date/time") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { startMs -= 5 * 60_000L }) { Text("Start −5m") }
                    OutlinedButton(onClick = { startMs += 5 * 60_000L }) { Text("Start +5m") }
                }
                if (!timesValid) {
                    Text(
                        "End must be after start, and times can't be in the future.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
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
                if (entry.type == EntryType.BOTTLE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("breastmilk" to "Breast milk", "formula" to "Formula")
                            .forEach { (value, label) ->
                                FilterChip(
                                    selected = subtype == value,
                                    onClick = { subtype = value },
                                    label = { Text(label) }
                                )
                            }
                    }
                }
                if (entry.type == EntryType.BREAST) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("L" to "Left", "R" to "Right").forEach { (value, label) ->
                            FilterChip(
                                selected = side == value,
                                onClick = { side = value },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                if (entry.type == EntryType.BOTTLE || entry.type == EntryType.PUMP) {
                    OutlinedTextField(
                        value = amountText, onValueChange = { amountText = it },
                        label = { Text(if (imperial) "Amount (oz)" else "Amount (ml)") },
                        isError = !amountValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                if (entry.type == EntryType.TEMP) {
                    OutlinedTextField(
                        value = tempText, onValueChange = { tempText = it },
                        label = { Text(if (imperial) "Temperature °F" else "Temperature °C") },
                        isError = !tempValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it.take(500) },
                    label = { Text("Note") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { confirmDelete = true }) {
                    Text("Delete this entry", color = MaterialTheme.colorScheme.error)
                }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Button(
                enabled = valid,
                onClick = {
                    onSave(
                        entry.copy(
                            startMs = startMs,
                            endMs = endMs,
                            side = if (entry.type == EntryType.BREAST) side else entry.side,
                            subtype = if (entry.type == EntryType.DIAPER ||
                                entry.type == EntryType.BOTTLE
                            ) subtype.ifBlank { null } else entry.subtype,
                            amountMl = if (entry.type == EntryType.BOTTLE ||
                                entry.type == EntryType.PUMP
                            ) amountMl else entry.amountMl,
                            tempC = if (entry.type == EntryType.TEMP) tempC else entry.tempC,
                            note = note
                        )
                    )
                    onDismiss()
                }
            ) { Text("Save") }
        }
    }
    if (pickingStart) {
        DateTimePickerDialog(
            initialMs = startMs,
            title = "Start time",
            onDismiss = { pickingStart = false },
            onPick = { startMs = it; pickingStart = false }
        )
    }
    if (pickingEnd && endMs != null) {
        DateTimePickerDialog(
            initialMs = endMs!!,
            title = "End time",
            onDismiss = { pickingEnd = false },
            onPick = { endMs = it; pickingEnd = false }
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this entry?",
            body = "This removes the ${entry.type.label.lowercase()} entry from the log. " +
                "This cannot be undone.",
            confirmLabel = "Delete",
            onDismiss = { confirmDelete = false },
            onConfirm = { onDelete(entry); onDismiss() }
        )
    }
}


@Composable
fun ChildDialog(
    existing: ChildData?,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add a child" else "Edit child") },
        text = { ChildDialogContent(existing, onDismiss, onSave) },
        confirmButton = {},
        dismissButton = {}
    )
}

@Composable
internal fun ChildDialogContent(
    existing: ChildData?,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var birthDay by remember {
        mutableLongStateOf(existing?.birthEpochDay ?: LocalDate.now().toEpochDay())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(60) },
                    label = { Text("Name") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Born ${LocalDate.ofEpochDay(birthDay)}") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Button(onClick = { onSave(name.ifBlank { "Baby" }, birthDay); onDismiss() }) {
                Text("Save")
            }
        }
    }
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add measurement") },
        text = { GrowthDialogContent(state, onDismiss, onSave) },
        confirmButton = {},
        dismissButton = {}
    )
}

@Composable
internal fun GrowthDialogContent(
    state: UiState,
    onDismiss: () -> Unit,
    onSave: (GrowthData) -> Unit
) {
    val child = state.selectedChild ?: return
    val imperial = state.settings.imperial
    var weight by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var head by remember { mutableStateOf("") }
    var measuredDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var showDatePicker by remember { mutableStateOf(false) }
    val weightKg = weight.toDoubleOrNull()?.let { if (imperial) Logic.lbToKg(it) else it }
    val heightCm = height.toDoubleOrNull()?.let { if (imperial) Logic.inToCm(it) else it }
    val headCm = head.toDoubleOrNull()?.let { if (imperial) Logic.inToCm(it) else it }
    val anyFilled = weight.isNotBlank() || height.isNotBlank() || head.isNotBlank()
    val valid = anyFilled &&
        (weight.isBlank() || (weightKg != null && weightKg in 0.2..100.0)) &&
        (height.isBlank() || (heightCm != null && heightCm in 10.0..250.0)) &&
        (head.isBlank() || (headCm != null && headCm in 10.0..100.0))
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
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Measured ${LocalDate.ofEpochDay(measuredDay)}") }
                if (!valid) {
                    Text(
                        "Fill at least one measurement.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Text(
                    "Stored on this phone only.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Button(
                enabled = valid,
                onClick = {
                    val zone = ZoneId.systemDefault()
                    val atMs = if (measuredDay == LocalDate.now().toEpochDay()) {
                        System.currentTimeMillis()
                    } else {
                        LocalDate.ofEpochDay(measuredDay).atTime(12, 0)
                            .atZone(zone).toInstant().toEpochMilli()
                    }
                    onSave(
                        GrowthData(
                            childId = child.id,
                            atMs = atMs,
                            weightKg = weightKg,
                            heightCm = heightCm,
                            headCm = headCm
                        )
                    )
                    onDismiss()
                }
            ) { Text("Save") }
        }
    }
    if (showDatePicker) {
        BirthDatePicker(
            initialEpochDay = measuredDay,
            onDismiss = { showDatePicker = false },
            onPick = { measuredDay = it; showDatePicker = false }
        )
    }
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
