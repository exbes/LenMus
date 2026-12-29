package com.lenmus.player.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ---------------------------------------------------------------------------------------------
// LenMus palette.
//
// Base color roles. The theme applies the selected accent and surface contrast
// before exposing the colors to screens and composables.

/**
 * Fully resolved LenMus colour tokens.
 *
 * Wraps the Material 3 [ColorScheme] (read by Material components through
 * `MaterialTheme.colorScheme`) together with the LenMus-specific [isDark] flag and [success]
 * role. The convenience getters below back the public `LenMus*` tokens in Theme.kt and are
 * derived from [scheme], so an overlay such as [toAmoled] only has to remap the scheme.
 *
 * Do not construct this directly in UI code — read tokens such as [LenMusAccent] or [LenMusBg]
 * (or `LocalLenMusColors.current`) inside composables.
 */
@Immutable
data class LenMusColors(
    val scheme: ColorScheme,
    val isDark: Boolean,
    val success: Color,
) {
    // Surface ramp: page → highest tonal step.
    val bg: Color get() = scheme.surface
    val bgElevated: Color get() = scheme.surfaceContainerLow
    val surface: Color get() = scheme.surfaceContainer
    val surfaceHigh: Color get() = scheme.surfaceContainerHigh
    val surfaceHighest: Color get() = scheme.surfaceContainerHighest

    // Primary / accent family.
    val accent: Color get() = scheme.primary
    val onAccent: Color get() = scheme.onPrimary
    val primaryContainer: Color get() = scheme.primaryContainer
    val onPrimaryContainer: Color get() = scheme.onPrimaryContainer

    // Secondary family.
    val secondary: Color get() = scheme.secondary
    val onSecondary: Color get() = scheme.onSecondary
    val secondaryContainer: Color get() = scheme.secondaryContainer
    val onSecondaryContainer: Color get() = scheme.onSecondaryContainer

    // Tertiary family.
    val tertiary: Color get() = scheme.tertiary
    val onTertiary: Color get() = scheme.onTertiary
    val tertiaryContainer: Color get() = scheme.tertiaryContainer
    val onTertiaryContainer: Color get() = scheme.onTertiaryContainer

    // Fixed families (identical in light and dark).
    val primaryFixed: Color get() = scheme.primaryFixed
    val onPrimaryFixed: Color get() = scheme.onPrimaryFixed
    val secondaryFixed: Color get() = scheme.secondaryFixed
    val onSecondaryFixed: Color get() = scheme.onSecondaryFixed
    val tertiaryFixed: Color get() = scheme.tertiaryFixed
    val onTertiaryFixed: Color get() = scheme.onTertiaryFixed

    // Text and outlines.
    val text: Color get() = scheme.onSurface
    val textSecondary: Color get() = scheme.onSurfaceVariant
    val textTertiary: Color get() = scheme.onSurfaceVariant
    val outline: Color get() = scheme.outline
    val outlineVariant: Color get() = scheme.outlineVariant

    // Status colours.
    val danger: Color get() = scheme.error
    val onDanger: Color get() = scheme.onError
    val dangerDim: Color get() = scheme.errorContainer
    val onDangerDim: Color get() = scheme.onErrorContainer

    // Inverse roles (snackbars, tooltips, inverse chips).
    val inverseSurface: Color get() = scheme.inverseSurface
    val inverseOnSurface: Color get() = scheme.inverseOnSurface
    val inversePrimary: Color get() = scheme.inversePrimary
}

/**
 * Composition local holding the active [LenMusColors]. Provided by [LenMusTheme] and updated
 * whenever the theme mode or AMOLED setting changes. It is a static local on purpose: a theme
 * change should recolor every composable that reads a token. Defaults to [LenMusDarkColors] so
 * previews and call sites outside the theme stay readable.
 */
val LocalLenMusColors: ProvidableCompositionLocal<LenMusColors> =
    staticCompositionLocalOf { LenMusDarkColors }

// ── Shared fixed roles (identical in light and dark) ─────────────────────────────────────────

private val FixedPrimary = Color(0xFFD5E3FF)          // blue tone 90
private val FixedPrimaryDim = Color(0xFFABC7FF)       // blue tone 80
private val OnFixedPrimary = Color(0xFF02124E)        // blue tone 10
private val OnFixedPrimaryVariant = Color(0xFF0B34AE) // blue tone 30

private val FixedSecondary = Color(0xFFD7E3FB)        // blue-grey tone 90
private val FixedSecondaryDim = Color(0xFFBBC7DE)     // blue-grey tone 80
private val OnFixedSecondary = Color(0xFF131B2C)      // blue-grey tone 10
private val OnFixedSecondaryVariant = Color(0xFF3D475A) // blue-grey tone 30

private val FixedTertiary = Color(0xFFCBE6FF)         // blue-cyan tone 90 (pale blue, not neon)
private val FixedTertiaryDim = Color(0xFFA6CBED)      // blue-cyan tone 80
private val OnFixedTertiary = Color(0xFF001D35)       // blue-cyan tone 10
private val OnFixedTertiaryVariant = Color(0xFF294A66) // blue-cyan tone 30

// ── Material 3 schemes ───────────────────────────────────────────────────────────────────────

private val LenMusLightScheme: ColorScheme = lightColorScheme(
    // Primary blue family (seed #4F84FF kept exactly; deep navy onPrimary meets AA 5.07:1).
    primary = Color(0xFF4F84FF),
    onPrimary = Color(0xFF02124E),
    primaryContainer = Color(0xFFD5E3FF),
    onPrimaryContainer = Color(0xFF02124E),
    inversePrimary = Color(0xFFABC7FF),
    // Secondary: desaturated blue-grey, same hue.
    secondary = Color(0xFF545F73),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD7E3FB),
    onSecondaryContainer = Color(0xFF131B2C),
    // Tertiary: close blue-cyan tonal step inside the blue family.
    tertiary = Color(0xFF406280),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCBE6FF),
    onTertiaryContainer = Color(0xFF001D35),
    // Error red (standard M3).
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    // Blue-tinted neutrals.
    background = Color(0xFFF7F9FF),
    onBackground = Color(0xFF181C22),
    surface = Color(0xFFF7F9FF),
    onSurface = Color(0xFF181C22),
    surfaceVariant = Color(0xFFDFE2EE),
    onSurfaceVariant = Color(0xFF414752),
    outline = Color(0xFF717783),
    outlineVariant = Color(0xFFC2C6D2),
    inverseSurface = Color(0xFF2A2F39),
    inverseOnSurface = Color(0xFFEEF1F9),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFF4F84FF),
    surfaceBright = Color(0xFFF7F9FF),
    surfaceDim = Color(0xFFD7DAE2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F4FB),
    surfaceContainer = Color(0xFFEDF1F8),
    surfaceContainerHigh = Color(0xFFE7EBF3),
    surfaceContainerHighest = Color(0xFFDFE3EA),
    // Fixed roles.
    primaryFixed = FixedPrimary,
    primaryFixedDim = FixedPrimaryDim,
    onPrimaryFixed = OnFixedPrimary,
    onPrimaryFixedVariant = OnFixedPrimaryVariant,
    secondaryFixed = FixedSecondary,
    secondaryFixedDim = FixedSecondaryDim,
    onSecondaryFixed = OnFixedSecondary,
    onSecondaryFixedVariant = OnFixedSecondaryVariant,
    tertiaryFixed = FixedTertiary,
    tertiaryFixedDim = FixedTertiaryDim,
    onTertiaryFixed = OnFixedTertiary,
    onTertiaryFixedVariant = OnFixedTertiaryVariant,
)

private val LenMusDarkScheme: ColorScheme = darkColorScheme(
    // Primary: light blue tone 80 of the same family, deep navy onPrimary.
    primary = Color(0xFFABC7FF),
    onPrimary = Color(0xFF05227D),
    primaryContainer = Color(0xFF1D4ED3),
    onPrimaryContainer = Color(0xFFD5E3FF),
    inversePrimary = Color(0xFF2456CC),
    // Secondary: desaturated blue-grey.
    secondary = Color(0xFFBBC7DE),
    onSecondary = Color(0xFF273042),
    secondaryContainer = Color(0xFF3D475A),
    onSecondaryContainer = Color(0xFFD7E3FB),
    // Tertiary: close blue-cyan tonal step.
    tertiary = Color(0xFFA6CBED),
    onTertiary = Color(0xFF11334E),
    tertiaryContainer = Color(0xFF294A66),
    onTertiaryContainer = Color(0xFFCBE6FF),
    // Error red (standard M3).
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    // Blue-tinted near-black surfaces (#0B0E14 → #2E333B, bright #33373E).
    background = Color(0xFF10131A),
    onBackground = Color(0xFFDEE3EC),
    surface = Color(0xFF10131A),
    onSurface = Color(0xFFDEE3EC),
    surfaceVariant = Color(0xFF414753),
    onSurfaceVariant = Color(0xFFC5CCDB),
    outline = Color(0xFF8B919D),
    outlineVariant = Color(0xFF414753),
    inverseSurface = Color(0xFFDEE3EC),
    inverseOnSurface = Color(0xFF292C33),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFFABC7FF),
    surfaceBright = Color(0xFF33373E),
    surfaceDim = Color(0xFF10131A),
    surfaceContainerLowest = Color(0xFF0B0E14),
    surfaceContainerLow = Color(0xFF181C22),
    surfaceContainer = Color(0xFF1D2127),
    surfaceContainerHigh = Color(0xFF252930),
    surfaceContainerHighest = Color(0xFF2E333B),
    // Fixed roles (identical in light and dark).
    primaryFixed = FixedPrimary,
    primaryFixedDim = FixedPrimaryDim,
    onPrimaryFixed = OnFixedPrimary,
    onPrimaryFixedVariant = OnFixedPrimaryVariant,
    secondaryFixed = FixedSecondary,
    secondaryFixedDim = FixedSecondaryDim,
    onSecondaryFixed = OnFixedSecondary,
    onSecondaryFixedVariant = OnFixedSecondaryVariant,
    tertiaryFixed = FixedTertiary,
    tertiaryFixedDim = FixedTertiaryDim,
    onTertiaryFixed = OnFixedTertiary,
    onTertiaryFixedVariant = OnFixedTertiaryVariant,
)

// Extra semantic role (text/icon only, AA on every light and dark surface step).
private val LightSuccess = Color(0xFF1B6D3B)
private val DarkSuccess = Color(0xFF7FD9A3)

/** Resolved light blue palette. */
internal val LenMusLightColors: LenMusColors = LenMusColors(
    scheme = LenMusLightScheme,
    isDark = false,
    success = LightSuccess,
)

/** Resolved dark blue palette. */
internal val LenMusDarkColors: LenMusColors = LenMusColors(
    scheme = LenMusDarkScheme,
    isDark = true,
    success = DarkSuccess,
)

// ── AMOLED overlay (dark only) ───────────────────────────────────────────────────────────────

private val AmoledSurfaceLow = Color(0xFF080B11)
private val AmoledSurfaceContainer = Color(0xFF0C1017)
private val AmoledSurfaceHigh = Color(0xFF131821)
private val AmoledSurfaceHighest = Color(0xFF1C222C)
private val AmoledOutlineVariant = Color(0xFF2B313C)

/**
 * AMOLED overlay: true-black page with blue-tinted near-black container steps and a darker
 * outline variant. Only applies to a dark [LenMusColors]; a light palette is returned unchanged.
 * Accents, surface tint, error and fixed roles are untouched, and every scheme role stays on the
 * same ramp so Material components match the LenMus tokens. Text, outline and success roles keep
 * or improve their AA contrast on the darker steps.
 */
internal fun LenMusColors.toAmoled(): LenMusColors {
    if (!isDark) return this
    return copy(
        scheme = scheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = AmoledSurfaceLow,
            surfaceContainer = AmoledSurfaceContainer,
            surfaceContainerHigh = AmoledSurfaceHigh,
            surfaceContainerHighest = AmoledSurfaceHighest,
            surfaceBright = AmoledSurfaceHighest,
            outlineVariant = AmoledOutlineVariant,
        ),
    )
}

internal fun LenMusColors.deeperGray(): LenMusColors {
    val gray = Color(0xFF090909)
    return copy(scheme = scheme.copy(
        surface = gray, background = gray, surfaceDim = gray,
        surfaceContainerLowest = Color(0xFF050505), surfaceContainerLow = Color(0xFF111111),
        surfaceContainer = Color(0xFF171717), surfaceContainerHigh = Color(0xFF202020),
        surfaceContainerHighest = Color(0xFF292929),
    ))
}

internal val LocalAccent = staticCompositionLocalOf { com.lenmus.player.data.Accent.BLUE }
val ControlBlue: Color @androidx.compose.runtime.Composable get() = Color(LocalAccent.current.rgb)
val OnControlBlue: Color @androidx.compose.runtime.Composable get() =
    if (LocalAccent.current == com.lenmus.player.data.Accent.BLUE) Color(0xFF02124E) else Color(0xFF12131A)

internal fun LenMusColors.tinted(accent: com.lenmus.player.data.Accent): LenMusColors {
    if (accent == com.lenmus.player.data.Accent.ICE) {
        val dark = isDark
        val ink = if (dark) Color(0xffecf1f5) else Color(0xff152431)
        val accentColor = if (dark) Color(0xffadcee6) else Color(0xff345f79)
        val fill = if (dark) Color(0xff20303e) else Color(0xffdcebf5)
        val neutral = if (dark) Color(0xff1a222a) else Color(0xffe6edf2)
        return copy(scheme = scheme.copy(
            primary = accentColor, onPrimary = if (dark) Color(0xff0a1c29) else Color.White,
            primaryContainer = fill, onPrimaryContainer = ink,
            secondary = accentColor, onSecondary = if (dark) Color.Black else Color.White,
            secondaryContainer = neutral, onSecondaryContainer = ink,
            tertiary = accentColor, onTertiary = if (dark) Color.Black else Color.White,
            tertiaryContainer = fill, onTertiaryContainer = ink,
            primaryFixed = Color(0xffdbeaf3), primaryFixedDim = Color(0xffa7c7df),
            onPrimaryFixed = Color(0xff101820), onPrimaryFixedVariant = Color(0xff304859),
            surfaceTint = Color.Transparent, onSurface = ink, onBackground = ink,
            onSurfaceVariant = if (dark) Color(0xffa7b3bf) else Color(0xff485c6b),
            surfaceContainerLow = if (dark) Color(0xff101419) else Color(0xfff0f4f8),
            surfaceContainer = if (dark) Color(0xff151b21) else Color(0xffebf0f5),
            surfaceContainerHigh = if (dark) Color(0xff1b2229) else Color(0xffe5edf3),
            surfaceContainerHighest = if (dark) Color(0xff273039) else Color(0xffdbe5ed),
            outlineVariant = if (dark) Color(0xff343e47) else Color(0xffbccbd5)
        ))
    }
    if (accent == com.lenmus.player.data.Accent.BLUE) return this
    val seed = Color(accent.rgb)
    fun tint(base: Color, amount: Float) = androidx.compose.ui.graphics.lerp(base, seed, amount)
    val dark = Color(0xff101116)
    val strong = if (isDark) tint(Color.White, .78f) else tint(Color.Black, .26f)
    val ink = if (isDark) dark else Color.White
    val container = if (isDark) tint(dark, .12f) else tint(Color.White, .32f)
    val text = if (isDark) tint(Color.White, .17f) else dark
    fun surface(c: Color) = if (c == Color.Black) c else tint(c, if (isDark) .008f else .055f)
    return copy(scheme = scheme.copy(
        primary = strong, onPrimary = ink, primaryContainer = container, onPrimaryContainer = text,
        secondary = strong, onSecondary = ink, secondaryContainer = container, onSecondaryContainer = text,
        tertiary = strong, onTertiary = ink, tertiaryContainer = container, onTertiaryContainer = text,
        primaryFixed = tint(Color.White, .38f), primaryFixedDim = seed,
        onPrimaryFixed = dark, onPrimaryFixedVariant = tint(Color.Black, .12f),
        surfaceTint = strong, background = surface(scheme.background), surface = surface(scheme.surface),
        surfaceContainer = surface(scheme.surfaceContainer), surfaceContainerLow = surface(scheme.surfaceContainerLow),
        surfaceContainerHigh = surface(scheme.surfaceContainerHigh), surfaceContainerHighest = surface(scheme.surfaceContainerHighest)
    ))
}
