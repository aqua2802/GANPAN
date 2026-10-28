package com.signswipe.korean.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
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
            // without these Material falls back to its purple defaults in the date picker, slider and sheets (QA Q21)
            primaryContainer = Palette.accentSoft,
            onPrimaryContainer = Palette.ink,
            secondary = Palette.accent2,
            onSecondary = Color.White,
            secondaryContainer = Palette.sunken,
            onSecondaryContainer = Palette.ink,
            tertiary = Palette.accent2,
            onTertiary = Color.White,
            surfaceTint = Palette.accent,
            surfaceContainerLowest = Palette.surface,
            surfaceContainerLow = Palette.bg,
            surfaceContainer = Palette.bg,
            surfaceContainerHigh = Palette.surface,
            surfaceContainerHighest = Palette.sunken,
            outline = Palette.ink3,
            outlineVariant = Palette.line2,
        ),
        typography = AppTypography,
        content = content,
    )
}

/**
 * Phrase-aware line breaking for every text style: Japanese no longer breaks inside a word ("読|める",
 * "ヤック|ク", QA Q27). It changes only CJK text; English keeps its usual breaks.
 */
private val phraseBreak = LineBreak(LineBreak.Strategy.HighQuality, LineBreak.Strictness.Strict, LineBreak.WordBreak.Phrase)
private fun TextStyle.phrase() = copy(lineBreak = phraseBreak)
private val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.phrase(), displayMedium = displayMedium.phrase(), displaySmall = displaySmall.phrase(),
        headlineLarge = headlineLarge.phrase(), headlineMedium = headlineMedium.phrase(), headlineSmall = headlineSmall.phrase(),
        titleLarge = titleLarge.phrase(), titleMedium = titleMedium.phrase(), titleSmall = titleSmall.phrase(),
        bodyLarge = bodyLarge.phrase(), bodyMedium = bodyMedium.phrase(), bodySmall = bodySmall.phrase(),
        labelLarge = labelLarge.phrase(), labelMedium = labelMedium.phrase(), labelSmall = labelSmall.phrase(),
    )
}
