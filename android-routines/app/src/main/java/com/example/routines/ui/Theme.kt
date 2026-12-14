package com.example.routines.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Violet = Color(0xFF8E7BFF)

private val Dark = darkColorScheme(
    primary = Violet, onPrimary = Color(0xFF14102B),
    primaryContainer = Color(0xFF2A2450), onPrimaryContainer = Color(0xFFE4DEFF),
    background = Color(0xFF0E0F14), onBackground = Color(0xFFF2F2F7),
    surface = Color(0xFF0E0F14), onSurface = Color(0xFFF2F2F7),
    surfaceContainer = Color(0xFF171923), surfaceContainerHigh = Color(0xFF1F2230), surfaceContainerHighest = Color(0xFF282C3B),
    onSurfaceVariant = Color(0xFF9AA0B4), outline = Color(0xFF3A3F52), outlineVariant = Color(0xFF272B3A),
    error = Color(0xFFFF6B6B), tertiary = Color(0xFF4DE0B0),
)

private val Light = lightColorScheme(
    primary = Color(0xFF5B3FE0), onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E0FF), onPrimaryContainer = Color(0xFF1B0F5E),
    background = Color(0xFFF6F5FB), onBackground = Color(0xFF14141C),
    surface = Color(0xFFF6F5FB), onSurface = Color(0xFF14141C),
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFEFEDF8), surfaceContainerHighest = Color(0xFFE6E3F3),
    onSurfaceVariant = Color(0xFF5F6379), outline = Color(0xFFC3C5D6), outlineVariant = Color(0xFFE0E0EC),
    error = Color(0xFFD93B3B), tertiary = Color(0xFF0E9F74),
)

private val AppType = Typography().run {
    copy(
        headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, letterSpacing = (-0.8).sp),
        titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.3).sp),
        titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
        labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.2.sp),
    )
}

@Composable
fun RoutinesTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = AppType, content = content)
}

/** Gradient pairs for routine tiles (iOS‑Shortcuts‑style colour coding). */
val TileColors = listOf(
    Color(0xFF6C5CE7) to Color(0xFF9B8CFF),
    Color(0xFFF2545B) to Color(0xFFFF9466),
    Color(0xFF00A98F) to Color(0xFF4FDDB8),
    Color(0xFFE08A00) to Color(0xFFFFC145),
    Color(0xFF1E6FE0) to Color(0xFF4FC3F7),
    Color(0xFFD63384) to Color(0xFFFF7EB3),
    Color(0xFF3B4252) to Color(0xFF6B7690),
    Color(0xFF0097A7) to Color(0xFF6FE7E0),
)

fun tileBrush(i: Int) = TileColors[i.mod(TileColors.size)].let { Brush.linearGradient(listOf(it.first, it.second)) }
