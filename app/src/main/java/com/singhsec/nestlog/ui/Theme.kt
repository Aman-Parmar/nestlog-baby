package com.singhsec.nestlog.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.singhsec.nestlog.R
import com.singhsec.nestlog.data.ThemeMode

/**
 * Nesthaven design language — "the calm night nursery".
 *
 * Warm cream, blush and sage by day; deep plum-brown (never grey-black)
 * at night, so a 3am glance is gentle. Editorial serif display type for
 * the child's name and hero numbers, friendly sans for everything a tired
 * thumb has to read. Generous 28-36dp rounding, soft tinted surfaces,
 * no harsh dividers.
 */
object Nest {
    val Cream = Color(0xFFFFF6E8)
    val CreamDeep = Color(0xFFFBEEDD)
    val Paper = Color(0xFFFFFCF6)
    val Blush = Color(0xFFF6D9C6)
    val BlushDeep = Color(0xFFE8B394)
    val Rose = Color(0xFFB6543C)
    val RoseDeep = Color(0xFF9C4A30)
    val Sage = Color(0xFF7D9B76)
    val SageSoft = Color(0xFFDCE8D2)
    val SageDeep = Color(0xFF46603F)
    val Plum = Color(0xFF4A2E3F)
    val PlumSoft = Color(0xFF6E4A5E)
    val Honey = Color(0xFFE9B44C)
    val HoneySoft = Color(0xFFFBE8BE)
    val Cocoa = Color(0xFF33231D)
    val CocoaSoft = Color(0xFF7A655C)

    val Night = Color(0xFF2B1B26)
    val NightSurface = Color(0xFF33202F)
    val NightRaised = Color(0xFF402A3B)
    val NightLine = Color(0xFF54384C)
    val Moonlight = Color(0xFFFFF1E2)
    val MoonlightSoft = Color(0xFFD8BFAE)
    val RoseGlow = Color(0xFFF0B49B)
    val SageGlow = Color(0xFFB7D3AC)
    val HoneyGlow = Color(0xFFF6CD7E)
}

// Back-compat names used by the widget colour providers.
val Slate = Nest.Plum
val Terracotta = Nest.Rose
val Sage = Nest.Sage
val Cream = Nest.Cream
val Peach = Nest.Blush
val Gold = Nest.Honey

val LightColors = lightColorScheme(
    primary = Nest.Plum,
    onPrimary = Nest.Cream,
    primaryContainer = Color(0xFFF1DFE4),
    onPrimaryContainer = Nest.Plum,
    secondary = Nest.RoseDeep,
    onSecondary = Color.White,
    secondaryContainer = Nest.Blush,
    onSecondaryContainer = Color(0xFF5E2A17),
    tertiary = Nest.SageDeep,
    onTertiary = Color.White,
    tertiaryContainer = Nest.SageSoft,
    onTertiaryContainer = Color(0xFF2C4028),
    background = Nest.Cream,
    onBackground = Nest.Cocoa,
    surface = Nest.Paper,
    onSurface = Nest.Cocoa,
    surfaceVariant = Nest.CreamDeep,
    onSurfaceVariant = Nest.CocoaSoft,
    outline = Color(0xFFDEC7B2),
    outlineVariant = Color(0xFFF0DFCC),
    error = Color(0xFFB3261E),
    onError = Color.White
)

val DarkColors = darkColorScheme(
    primary = Nest.HoneyGlow,
    onPrimary = Color(0xFF3A2A10),
    primaryContainer = Nest.NightRaised,
    onPrimaryContainer = Nest.Moonlight,
    secondary = Nest.RoseGlow,
    onSecondary = Color(0xFF4A2415),
    secondaryContainer = Color(0xFF5E3428),
    onSecondaryContainer = Color(0xFFF6D9C6),
    tertiary = Nest.SageGlow,
    onTertiary = Color(0xFF22331F),
    tertiaryContainer = Color(0xFF37492F),
    onTertiaryContainer = Color(0xFFDCE8D2),
    background = Nest.Night,
    onBackground = Nest.Moonlight,
    surface = Nest.NightSurface,
    onSurface = Nest.Moonlight,
    surfaceVariant = Nest.NightRaised,
    onSurfaceVariant = Nest.MoonlightSoft,
    outline = Nest.NightLine,
    outlineVariant = Color(0xFF453040),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410)
)

// Fraunces (display) + Manrope (text), bundled OFL variable fonts —
// see docs/licenses/. Fraunces is instanced at SOFT 70 / WONK 1 in the
// shipped file; opsz is set per role below. Manrope numerals are tabular.
@OptIn(ExperimentalTextApi::class)
private fun fraunces(weight: Int, opsz: Float) = Font(
    R.font.fraunces_var,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.Setting("opsz", opsz)
    )
)

@OptIn(ExperimentalTextApi::class)
private fun manrope(weight: Int) = Font(
    R.font.manrope_var,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight))
)

val DisplayFamily = FontFamily(
    fraunces(400, 24f), fraunces(500, 24f), fraunces(600, 56f), fraunces(700, 34f)
)
val BodyFamily = FontFamily(manrope(400), manrope(500), manrope(700))

private fun display(size: Int, lineHeight: Int, tracking: Float) = TextStyle(
    fontFamily = FontFamily(fraunces(600, size.toFloat())),
    fontSize = size.sp, lineHeight = lineHeight.sp,
    fontWeight = FontWeight.SemiBold, letterSpacing = tracking.sp
)

private fun text(size: Int, weight: FontWeight, lineHeight: Int, tracking: Float = 0f) =
    TextStyle(
        fontFamily = BodyFamily, fontSize = size.sp, lineHeight = lineHeight.sp,
        fontWeight = weight, letterSpacing = tracking.sp,
        fontFeatureSettings = "tnum"
    )

private val AppTypography = Typography(
    displayLarge = display(56, 57, -1.12f),
    displayMedium = display(44, 46, -0.88f),
    displaySmall = display(36, 39, -0.72f),
    headlineLarge = display(34, 38, -0.34f),
    headlineMedium = display(24, 28, -0.24f),
    headlineSmall = display(20, 24, -0.2f),
    titleLarge = text(20, FontWeight.Bold, 25),
    titleMedium = text(16, FontWeight.Bold, 20),
    titleSmall = text(14, FontWeight.Bold, 18),
    bodyLarge = text(15, FontWeight.Normal, 23),
    bodyMedium = text(14, FontWeight.Normal, 21),
    bodySmall = text(13, FontWeight.Normal, 19),
    labelLarge = text(14, FontWeight.Bold, 18),
    labelMedium = text(12, FontWeight.Bold, 16, 0.96f),
    labelSmall = text(11, FontWeight.Bold, 14, 0.88f)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NesthavenTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}

val ChildColors = listOf(
    Color(0xFFB6543C), Color(0xFF7D9B76), Color(0xFFB98A2F),
    Color(0xFF8A5A72), Color(0xFF5E8A8A), Color(0xFFD98CB3)
)

fun childColor(colorIndex: Int): Color =
    ChildColors[((colorIndex % ChildColors.size) + ChildColors.size) % ChildColors.size]
