package com.signswipe.korean.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Colors from the HTML prototype's CSS variables (blue and white, SRS D-23). */
object Palette {
    val bg = Color(0xFFF4F8FF)
    val surface = Color(0xFFFFFFFF)
    val sunken = Color(0xFFE7EFFF)
    val ink = Color(0xFF0B2447)
    val ink2 = Color(0xFF44597C)
    val ink3 = Color(0xFF8A9BB8)
    val line = Color(0x140B2447)
    val line2 = Color(0x240B2447)
    val accent = Color(0xFF2563EB)
    val accent2 = Color(0xFF1D4ED8)
    val accentSoft = Color(0xFFEAF1FF)
    val know = Color(0xFF1D4ED8)
    val learned = Color(0xFF6EA2F8)
    val learning = Color(0xFFC6D9FC)
    val dont = Color(0xFFE5484D)
    val signBackdrop = Color(0xFF0B1B3D)
    val highlightBlue = Color(0xFF2563EB)
}

object Radius {
    val large = 28.dp
    val medium = 16.dp
}

@Composable
fun SignSwipeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.accent,
            onPrimary = Color.White,
            background = Palette.bg,
            onBackground = Palette.ink,
            surface = Palette.surface,
            onSurface = Palette.ink,
            surfaceVariant = Palette.sunken,
            onSurfaceVariant = Palette.ink2,
            error = Palette.dont,
        ),
        content = content,
    )
}
