package com.singhsec.nestlog

import android.content.Context
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import kotlinx.coroutines.delay

class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WearApp() }
    }
}

private val WearColors = Colors(
    primary = Color(0xFFF6C177),
    onPrimary = Color(0xFF2E1F0E),
    secondary = Color(0xFFE8B4A0),
    onSecondary = Color(0xFF2E1F0E),
    background = Color(0xFF14171C),
    onBackground = Color(0xFFF2EDE6),
    surface = Color(0xFF232833),
    onSurface = Color(0xFFF2EDE6)
)

@Composable
fun WearApp(initialState: WearCache.State? = null, initialCenterItemIndex: Int = 0) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(initialState ?: WearCache.read(context)) }
    var confirmation by remember { mutableStateOf<String?>(null) }
    var bottleMl by remember { mutableDoubleStateOf(state.lastBottleMl) }
    LaunchedEffect(state.lastBottleMl) {
        // Follow the phone's last-used amount until the parent adjusts here.
        if (bottleMl == 120.0 && state.lastBottleMl != 120.0) bottleMl = state.lastBottleMl
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            now = System.currentTimeMillis()
            if (initialState == null) state = WearCache.read(context)
        }
    }
    LaunchedEffect(confirmation) {
        if (confirmation != null) {
            delay(2500)
            confirmation = null
        }
    }

    fun log(type: String, subtype: String = "", amountMl: Double? = null, label: String) {
        if (initialState == null) {
            WearLogSender.send(context, type, subtype, amountMl, state.childId)
            vibrate(context)
        }
        confirmation = "$label ✓"
    }

    MaterialTheme(colors = WearColors) {
        Scaffold(
            timeText = { TimeText() },
            vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) }
        ) {
            val listState = rememberScalingLazyListState(initialCenterItemIndex = initialCenterItemIndex)
            ScalingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState
            ) {
                item {
                    Text(
                        state.childName,
                        style = MaterialTheme.typography.title2,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 28.dp)
                    )
                }
                item {
                    Text(
                        confirmation
                            ?: "Feed ${WearCache.agoLabel(state.lastFeedMs, now)} · " +
                            "Diaper ${WearCache.agoLabel(state.lastDiaperMs, now)}",
                        style = MaterialTheme.typography.caption1,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)
                    )
                }
                item {
                    val amountLabel = if (state.imperial) {
                        "%.1f oz".format(bottleMl / 29.5735)
                    } else "${bottleMl.toInt()}ml"
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
                    ) {
                        Chip(
                            onClick = { bottleMl = (bottleMl - 10).coerceAtLeast(10.0) },
                            label = { Text("−") },
                            modifier = Modifier.weight(0.6f),
                            colors = ChipDefaults.secondaryChipColors()
                        )
                        Chip(
                            onClick = {
                                log("BOTTLE", "breastmilk", bottleMl, "Bottle logged")
                                state = state.copy(lastFeedMs = System.currentTimeMillis())
                            },
                            label = { Text("🍼 Bottle $amountLabel") },
                            modifier = Modifier.weight(2f),
                            colors = ChipDefaults.primaryChipColors()
                        )
                        Chip(
                            onClick = { bottleMl = (bottleMl + 10).coerceAtMost(400.0) },
                            label = { Text("+") },
                            modifier = Modifier.weight(0.6f),
                            colors = ChipDefaults.secondaryChipColors()
                        )
                    }
                }
                item {
                    val running = state.breastRunningSinceMs > 0
                    if (running) {
                        WearChip(
                            "🤱 Stop breastfeed (${WearCache.shortAgo(state.breastRunningSinceMs, now)})"
                        ) {
                            log("BREAST", state.breastSide, null, "Breastfeed saved")
                            if (initialState == null) WearCache.setBreastRunning(context, 0L)
                            state = state.copy(breastRunningSinceMs = 0L)
                        }
                    } else {
                        // Suggest the opposite side from the last feed, but let
                        // the parent pick either with one tap.
                        val suggested = if (state.breastSide == "R") "L" else "R"
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                            horizontalArrangement =
                                androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("L" to "🤱 Left", "R" to "🤱 Right").forEach { (side, label) ->
                                Chip(
                                    onClick = {
                                        log("BREAST", side, null, "Breastfeed started")
                                        val next = System.currentTimeMillis()
                                        if (initialState == null) {
                                            WearCache.setBreastRunning(context, next)
                                        }
                                        state = state.copy(
                                            breastRunningSinceMs = next,
                                            breastSide = side,
                                            lastFeedMs = next
                                        )
                                    },
                                    label = {
                                        Text(if (side == suggested) "$label •" else label)
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ChipDefaults.primaryChipColors()
                                )
                            }
                        }
                    }
                }
                item {
                    WearChip("💧 Wet diaper") {
                        log("DIAPER", "wet", null, "Wet diaper logged")
                        state = state.copy(lastDiaperMs = System.currentTimeMillis())
                    }
                }
                item {
                    WearChip("💩 Dirty diaper") {
                        log("DIAPER", "dirty", null, "Dirty diaper logged")
                        state = state.copy(lastDiaperMs = System.currentTimeMillis())
                    }
                }
                item {
                    val sleeping = state.sleepingSinceMs > 0
                    WearChip(
                        if (sleeping) {
                            "🌙 Wake up (${WearCache.shortAgo(state.sleepingSinceMs, now)})"
                        } else "🌙 Start sleep"
                    ) {
                        log("SLEEP", "", null, if (sleeping) "Sleep saved" else "Sleep started")
                        val next = if (sleeping) 0L else System.currentTimeMillis()
                        if (initialState == null) WearCache.setSleepingSince(context, next)
                        state = state.copy(sleepingSinceMs = next)
                    }
                }
                if (state.pro) {
                    item {
                        val running = state.pumpRunningSinceMs > 0
                        WearChip(
                            if (running) {
                                "🥛 Stop pumping (${WearCache.shortAgo(state.pumpRunningSinceMs, now)})"
                            } else "🥛 Start pumping"
                        ) {
                            log("PUMP", "", null, if (running) "Pumping saved" else "Pumping started")
                            state = state.copy(
                                pumpRunningSinceMs = if (running) 0L else System.currentTimeMillis()
                            )
                        }
                    }
                    item {
                        val running = state.tummyRunningSinceMs > 0
                        WearChip(
                            if (running) {
                                "🐣 Stop tummy (${WearCache.shortAgo(state.tummyRunningSinceMs, now)})"
                            } else "🐣 Start tummy time"
                        ) {
                            log("TUMMY", "", null, if (running) "Tummy time saved" else "Tummy time started")
                            state = state.copy(
                                tummyRunningSinceMs = if (running) 0L else System.currentTimeMillis()
                            )
                        }
                    }
                    item {
                        WearChip("🥣 Solids") {
                            log("SOLIDS", "", null, "Solids logged")
                            state = state.copy(lastFeedMs = System.currentTimeMillis())
                        }
                    }
                } else {
                    item {
                        Text(
                            "Pro adds pumping, tummy time\nand solids on the watch.",
                            style = MaterialTheme.typography.caption2,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(14.dp)
                        )
                    }
                }
                item {
                    Text(
                        "Logs sync to your phone.\nNo account, no cloud.",
                        style = MaterialTheme.typography.caption2,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp, top = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WearChip(label: String, onClick: () -> Unit) {
    Chip(
        onClick = onClick,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp),
        colors = ChipDefaults.primaryChipColors()
    )
}

private fun vibrate(context: Context) {
    runCatching {
        val vibrator = context.getSystemService(Vibrator::class.java)
        vibrator?.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}
