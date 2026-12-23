package com.singhsec.nestlog

import android.content.Context
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
import androidx.wear.compose.material.Typography
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import kotlinx.coroutines.delay

class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WearApp() }
    }
}

// The calm night nursery on the wrist: plum-brown night, moonlight text,
// and the same per-activity colours as the phone dock.
private val WearColors = Colors(
    primary = Color(0xFFF6CD7E),
    onPrimary = Color(0xFF3A2A10),
    secondary = Color(0xFFF0B49B),
    onSecondary = Color(0xFF4A2415),
    background = Color(0xFF2B1B26),
    onBackground = Color(0xFFFFF1E2),
    surface = Color(0xFF402A3B),
    onSurface = Color(0xFFFFF1E2)
)


@OptIn(ExperimentalTextApi::class)
private fun wearManrope(weight: Int) = Font(
    R.font.manrope_var, weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight))
)

@OptIn(ExperimentalTextApi::class)
private val WearTypography = Typography(
    title2 = TextStyle(
        fontFamily = FontFamily(
            Font(
                R.font.fraunces_var, weight = FontWeight.SemiBold,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(600), FontVariation.Setting("opsz", 20f)
                )
            )
        ),
        fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold
    ),
    body1 = TextStyle(
        fontFamily = FontFamily(wearManrope(400), wearManrope(700)),
        fontSize = 15.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum"
    ),
    caption1 = TextStyle(
        fontFamily = FontFamily(wearManrope(500)),
        fontSize = 13.sp, lineHeight = 17.sp, fontFeatureSettings = "tnum"
    ),
    caption2 = TextStyle(
        fontFamily = FontFamily(wearManrope(400)),
        fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = "tnum"
    ),
    button = TextStyle(
        fontFamily = FontFamily(wearManrope(700)),
        fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum"
    )
)

private val ChipBottle = Color(0xFF57431C) to Color(0xFFF6CD7E)
private val ChipBreast = Color(0xFF5E3428) to Color(0xFFF8DFD2)
private val ChipDiaper = Color(0xFF37492F) to Color(0xFFDCE8D2)
private val ChipSleep = Color(0xFF4A2E3F) to Color(0xFFEBDCE4)
private val ChipPump = Color(0xFF2C4442) to Color(0xFFD8E8E4)
private val ChipTummy = Color(0xFF3C4D2E) to Color(0xFFE4EFD6)
private val ChipSolids = Color(0xFF57331F) to Color(0xFFF6DEC9)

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

    MaterialTheme(colors = WearColors, typography = WearTypography) {
        Scaffold(
            timeText = { TimeText() },
            vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) }
        ) {
            val listState = rememberScalingLazyListState(initialCenterItemIndex = initialCenterItemIndex)
            ScalingLazyColumn(
                modifier = Modifier.fillMaxSize().background(Color(0xFF2B1B26)),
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
                            label = { Text("Bottle $amountLabel") },
                            modifier = Modifier.weight(2f),
                            colors = ChipDefaults.chipColors(
                                backgroundColor = ChipBottle.first,
                                contentColor = ChipBottle.second
                            )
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
                            "Stop breastfeed (${WearCache.shortAgo(state.breastRunningSinceMs, now)})",
                            ChipBreast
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
                            listOf("L" to "Left", "R" to "Right").forEach { (side, label) ->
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
                                    colors = ChipDefaults.chipColors(
                                        backgroundColor = ChipBreast.first,
                                        contentColor = ChipBreast.second
                                    )
                                )
                            }
                        }
                    }
                }
                item {
                    WearChip("Wet diaper", ChipDiaper) {
                        log("DIAPER", "wet", null, "Wet diaper logged")
                        state = state.copy(lastDiaperMs = System.currentTimeMillis())
                    }
                }
                item {
                    WearChip("Dirty diaper", ChipDiaper) {
                        log("DIAPER", "dirty", null, "Dirty diaper logged")
                        state = state.copy(lastDiaperMs = System.currentTimeMillis())
                    }
                }
                item {
                    val sleeping = state.sleepingSinceMs > 0
                    WearChip(
                        if (sleeping) {
                            "Wake up (${WearCache.shortAgo(state.sleepingSinceMs, now)})"
                        } else "Start sleep"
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
                                "Stop pumping (${WearCache.shortAgo(state.pumpRunningSinceMs, now)})"
                            } else "Start pumping",
                            ChipPump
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
                                "Stop tummy (${WearCache.shortAgo(state.tummyRunningSinceMs, now)})"
                            } else "Start tummy time",
                            ChipTummy
                        ) {
                            log("TUMMY", "", null, if (running) "Tummy time saved" else "Tummy time started")
                            state = state.copy(
                                tummyRunningSinceMs = if (running) 0L else System.currentTimeMillis()
                            )
                        }
                    }
                    item {
                        WearChip("Solids", ChipSolids) {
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
private fun WearChip(
    label: String,
    colors: Pair<Color, Color> = ChipSleep,
    onClick: () -> Unit
) {
    Chip(
        onClick = onClick,
        label = { Text(label, fontWeight = FontWeight.Bold) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp),
        colors = ChipDefaults.chipColors(
            backgroundColor = colors.first,
            contentColor = colors.second
        )
    )
}

private fun vibrate(context: Context) {
    runCatching {
        val vibrator = context.getSystemService(Vibrator::class.java)
        vibrator?.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}
