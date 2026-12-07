package com.pepperonas.brutus.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.pepperonas.brutus.R

/**
 * Brand display face: Space Grotesk (OFL, variable wght 300–700) — geometric,
 * technical, distinctive numerals. Used for display/headline/title; body and
 * labels stay on the system font for quiet legibility.
 */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val SpaceGrotesk = FontFamily(
    Font(
        R.font.space_grotesk,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        R.font.space_grotesk,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        R.font.space_grotesk,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

// Tabular numerals — applied to EVERY style in the scale so all numbers in
// the app read like the stopwatch: fixed-width digits, no horizontal jitter
// while ticking (clocks, countdowns, counters, chips).
private const val TABULAR_NUMS = "tnum"

/**
 * Expressive scale: strong weight contrast on display/headline (the HERO time
 * readouts), calm body. displayLarge keeps default letterSpacing — a negative
 * override used to shift the TimePicker's hour/minute glyphs off-center.
 */
val BrutusTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    displayMedium = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    displaySmall = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    headlineLarge = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    headlineMedium = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    titleLarge = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = TABULAR_NUMS,
    ),
)

// ---- Hero numerals ---------------------------------------------------------------------------
// The big readouts sit above the M3 scale on purpose (a clock is read across a room). They live
// here as named roles so no screen invents its own size; `ThemeTokensTest` forbids `fontSize = N.sp`
// outside ui/theme/. Each keeps the line height of the role it grows from, as before.

/** Sunrise pre-alarm clock: calm, light weight. */
val Typography.sunriseClock: TextStyle
    get() = displayLarge.copy(fontSize = 88.sp, fontWeight = FontWeight.Light)

/** The ringing alarm's time. */
val Typography.alarmClock: TextStyle get() = displayLarge.copy(fontSize = 76.sp)

/** Remaining steps of the step challenge. */
val Typography.stepCounter: TextStyle get() = displayLarge.copy(fontSize = 72.sp)

/** Remaining shakes of the shake challenge. */
val Typography.shakeCounter: TextStyle get() = displayMedium.copy(fontSize = 64.sp)

/** Stopwatch readout. */
val Typography.stopwatchReadout: TextStyle get() = displayLarge.copy(fontSize = 60.sp)

/** Running timer countdown inside the wavy ring. */
val Typography.timerReadout: TextStyle get() = displayLarge.copy(fontSize = 56.sp)

/** Typeable hours/minutes/seconds fields of the timer setup. */
val Typography.timerField: TextStyle get() = displayMedium.copy(fontSize = 52.sp)

/** The math challenge's problem. */
val Typography.mathProblem: TextStyle get() = displaySmall.copy(fontSize = 40.sp)
