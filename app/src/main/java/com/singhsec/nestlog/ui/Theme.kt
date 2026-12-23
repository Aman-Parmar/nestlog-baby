package com.singhsec.nestlog.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.singhsec.nestlog.data.ThemeMode

// Warm nursery palette: deep slate, terracotta, sage, cream. Calm at 3am.
val Slate = Color(0xFF2E4057)
val Terracotta = Color(0xFFC97B5D)
val Sage = Color(0xFF7D9B76)
val Cream = Color(0xFFFFF9F2)
val Peach = Color(0xFFF3D9C8)
val Gold = Color(0xFFF6C177)

val LightColors = lightColorScheme(
    primary = Slate,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6F2),
    onPrimaryContainer = Slate,
    secondary = Terracotta,
    onSecondary = Color.White,
    secondaryContainer = Peach,
    onSecondaryContainer = Color(0xFF5A2E1D),
    tertiary = Sage,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDDE8D8),
    onTertiaryContainer = Color(0xFF2C4028),
    background = Cream,
    onBackground = Color(0xFF23201C),
    surface = Color.White,
    onSurface = Color(0xFF23201C),
    surfaceVariant = Color(0xFFF1E7DB),
    onSurfaceVariant = Color(0xFF5C554C),
    outline = Color(0xFFC9BBA9)
)

val DarkColors = darkColorScheme(
    primary = Color(0xFFB9CDE6),
    onPrimary = Color(0xFF16283D),
    primaryContainer = Slate,
    onPrimaryContainer = Color(0xFFDCE6F2),
    secondary = Color(0xFFE8B4A0),
    onSecondary = Color(0xFF4A2415),
    secondaryContainer = Color(0xFF6B3A26),
    onSecondaryContainer = Peach,
    tertiary = Color(0xFFB5CCAE),
    onTertiary = Color(0xFF22331F),
    tertiaryContainer = Color(0xFF3A4F36),
    onTertiaryContainer = Color(0xFFDDE8D8),
    background = Color(0xFF14171C),
    onBackground = Color(0xFFF2EDE6),
    surface = Color(0xFF1D2129),
    onSurface = Color(0xFFF2EDE6),
    surfaceVariant = Color(0xFF2A2F3A),
    onSurfaceVariant = Color(0xFFC9C2B8),
    outline = Color(0xFF4A505E)
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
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
        content = content
    )
}

val ChildColors = listOf(
    Color(0xFFC97B5D), Color(0xFF7D9B76), Color(0xFF5B8DB8),
    Color(0xFFF6C177), Color(0xFF9B7EBD), Color(0xFFD98CB3)
)
