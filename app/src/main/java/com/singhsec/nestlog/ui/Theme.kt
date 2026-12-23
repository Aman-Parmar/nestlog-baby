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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val Cream = Color(0xFFFFF6EA)
    val CreamDeep = Color(0xFFFBEEDD)
    val Paper = Color(0xFFFFFCF6)
    val Blush = Color(0xFFF6D9C6)
    val BlushDeep = Color(0xFFE8B394)
    val Rose = Color(0xFFC96F52)
    val RoseDeep = Color(0xFF9C4A30)
    val Sage = Color(0xFF7D9B76)
    val SageSoft = Color(0xFFDCE8D2)
    val SageDeep = Color(0xFF46603F)
    val Plum = Color(0xFF4A2E3F)
    val PlumSoft = Color(0xFF6E4A5E)
    val Honey = Color(0xFFE9B44C)
    val HoneySoft = Color(0xFFFBE8BE)
    val Cocoa = Color(0xFF3B2A24)
    val CocoaSoft = Color(0xFF7A655C)

    val Night = Color(0xFF241722)
    val NightSurface = Color(0xFF33202F)
    val NightRaised = Color(0xFF402A3B)
    val NightLine = Color(0xFF54384C)
    val Moonlight = Color(0xFFF7E8D8)
    val MoonlightSoft = Color(0xFFD8BFA9)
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

private val Display = FontFamily.Serif
private val Body = FontFamily.SansSerif

private val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = Display, fontSize = 56.sp, lineHeight = 60.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = Display, fontSize = 44.sp, lineHeight = 48.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = Display, fontSize = 34.sp, lineHeight = 40.sp,
        fontWeight = FontWeight.SemiBold
    ),
    headlineMedium = TextStyle(
        fontFamily = Display, fontSize = 28.sp, lineHeight = 34.sp,
        fontWeight = FontWeight.SemiBold
    ),
    headlineSmall = TextStyle(
        fontFamily = Display, fontSize = 23.sp, lineHeight = 29.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleLarge = TextStyle(
        fontFamily = Body, fontSize = 20.sp, lineHeight = 26.sp,
        fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontFamily = Body, fontSize = 16.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.Bold
    ),
    titleSmall = TextStyle(
        fontFamily = Body, fontSize = 14.sp, lineHeight = 19.sp,
        fontWeight = FontWeight.Bold
    ),
    bodyLarge = TextStyle(fontFamily = Body, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Body, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Body, fontSize = 12.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(
        fontFamily = Body, fontSize = 14.sp, lineHeight = 18.sp,
        fontWeight = FontWeight.Bold
    ),
    labelMedium = TextStyle(
        fontFamily = Body, fontSize = 12.sp, lineHeight = 16.sp,
        fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp
    ),
    labelSmall = TextStyle(
        fontFamily = Body, fontSize = 11.sp, lineHeight = 14.sp,
        fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp
    )
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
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
    Color(0xFFC96F52), Color(0xFF7D9B76), Color(0xFFB98A2F),
    Color(0xFF8A5A72), Color(0xFF5E8A8A), Color(0xFFD98CB3)
)

fun childColor(colorIndex: Int): Color =
    ChildColors[((colorIndex % ChildColors.size) + ChildColors.size) % ChildColors.size]
