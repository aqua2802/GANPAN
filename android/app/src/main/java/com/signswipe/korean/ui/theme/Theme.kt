package com.signswipe.korean.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp

/** One screen mode's colors: the logo's green on black, or on near-white (SRS D-43). */
class AppColors(
    val bg: Color,
    val surface: Color,
    val sunken: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val line: Color,
    val line2: Color,
    /** text and icons in green; [accent] is too dark for them on black */
    val accentText: Color,
    val accent2: Color,
    val accentSoft: Color,
    /** fill of a round control (white on light, a raised grey on dark) */
    val control: Color,
    val mastered: Color,
    val learned: Color,
    val learning: Color,
    /** red text and icons; white text sits on [Palette.dontFill] */
    val dont: Color,
    /** what sits on a primary-colored Material control */
    val onPrimary: Color,
)

val DarkColors = AppColors(
    bg = Color(0xFF000000),
    surface = Color(0xFF121816),
    sunken = Color(0xFF1E2623),
    ink = Color(0xFFF2F6F4),
    ink2 = Color(0xFFBAC6C0),
    ink3 = Color(0xFF93A19A),
    line = Color(0x14FFFFFF),
    line2 = Color(0x2EFFFFFF),
    accentText = Color(0xFF10B981),
    accent2 = Color(0xFF10B981),
    accentSoft = Color(0xFF0C2A20),
    control = Color(0xFF1E2623),
    mastered = Color(0xFF10B981),
    learned = Color(0xFF0E9468),
    learning = Color(0xFF0F7055),
    dont = Color(0xFFEF5A5F),
    onPrimary = Color(0xFF000000),
)

val LightColors = AppColors(
    bg = Color(0xFFF4FAF7),
    surface = Color(0xFFFFFFFF),
    sunken = Color(0xFFE3F1EB),
    ink = Color(0xFF0B2A20),
    ink2 = Color(0xFF3D5A4E),
    ink3 = Color(0xFF566E63),
    line = Color(0x140B2A20),
    line2 = Color(0x240B2A20),
    accentText = Color(0xFF017854),
    accent2 = Color(0xFF015F43),
    accentSoft = Color(0xFFE3F3EC),
    control = Color(0xFFFFFFFF),
    mastered = Color(0xFF017854),
    learned = Color(0xFF4FA98B),
    learning = Color(0xFF8FC9B3),
    dont = Color(0xFFC62F33),
    onPrimary = Color(0xFFFFFFFF),
)

/** The current mode's colors. Reading one in composition or drawing redraws it when the mode changes. */
object Palette {
    var colors by mutableStateOf(DarkColors)

    val bg get() = colors.bg
    val surface get() = colors.surface
    val sunken get() = colors.sunken
    val ink get() = colors.ink
    val ink2 get() = colors.ink2
    val ink3 get() = colors.ink3
    val line get() = colors.line
    val line2 get() = colors.line2
    val accentText get() = colors.accentText
    val accent2 get() = colors.accent2
    val accentSoft get() = colors.accentSoft
    val control get() = colors.control
    val mastered get() = colors.mastered
    val learned get() = colors.learned
    val learning get() = colors.learning
    val dont get() = colors.dont

    /** the logo's green: fills that carry white text */
    val accent = Color(0xFF017854)
    val know = Color(0xFF017854)
    val dontFill = Color(0xFFC62F33)
    /** text on the white tags and buttons that sit on a photo, in either mode */
    val onPhotoTag = Color(0xFF3D5A4E)
    val signBackdrop = Color(0xFF06140F)
    /** word box on a photo; always inside a white outline so it holds on a green sign (D-28) */
    val highlight = Color(0xFF10B981)
}

object Radius {
    val large = 28.dp
    val medium = 16.dp
}

@Composable
fun SignSwipeTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    val colors = if (dark) DarkColors else LightColors
    Palette.colors = colors
    val scheme = remember(dark) {
        (if (dark) darkColorScheme() else lightColorScheme()).copy(
            primary = colors.accentText,
            onPrimary = colors.onPrimary,
            background = colors.bg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.sunken,
            onSurfaceVariant = colors.ink2,
            error = colors.dont,
            // without these Material falls back to its purple defaults in the date picker, slider and sheets (QA Q21)
            primaryContainer = colors.accentSoft,
            onPrimaryContainer = colors.ink,
            secondary = colors.accent2,
            onSecondary = colors.onPrimary,
            secondaryContainer = colors.sunken,
            onSecondaryContainer = colors.ink,
            tertiary = colors.accent2,
            onTertiary = colors.onPrimary,
            surfaceTint = colors.accentText,
            surfaceContainerLowest = colors.surface,
            surfaceContainerLow = colors.bg,
            surfaceContainer = colors.bg,
            surfaceContainerHigh = colors.surface,
            surfaceContainerHighest = colors.sunken,
            outline = colors.ink3,
            outlineVariant = colors.line2,
        )
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography) {
        // a Text with no color outside a Surface would otherwise be black, unreadable on the black screens
        CompositionLocalProvider(LocalContentColor provides colors.ink, content = content)
    }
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
