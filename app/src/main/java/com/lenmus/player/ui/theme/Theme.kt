package com.lenmus.player.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.lenmus.player.R
import com.lenmus.player.data.AppCoverStyle
import com.lenmus.player.data.AppListDensity
import com.lenmus.player.data.AppMotion
import com.lenmus.player.data.AppThemeMode

// ---------------------------------------------------------------------------------------------
// Shared by the Compose controls and Frosted Glass panels. The settings resolve the
// base colors, optional AMOLED black and Ice Blue or another user-selected accent.

// ── Surface ramp ─────────────────────────────────────────────────────────────────────────────

/** Page background behind every screen (`scheme.surface`). */
val LenMusBg: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.bg

/** Cards, groups and sheets (`scheme.surfaceContainerLow`). */
val LenMusBgElevated: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.bgElevated

/** Default container and control fill (`scheme.surfaceContainer`). */
val LenMusSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.surface

/** Inputs, menus and unselected segments (`scheme.surfaceContainerHigh`). */
val LenMusSurfaceHigh: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.surfaceHigh

/** Pressed rows and popovers (`scheme.surfaceContainerHighest`). */
val LenMusSurfaceHighest: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.surfaceHighest

// ── Primary / accent family ──────────────────────────────────────────────────────────────────

/** Primary blue accent: the main action, active states, progress, current track. */
val LenMusAccent: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.accent

/** Text and icons that sit on [LenMusAccent] fills. */
val LenMusOnAccent: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.onAccent

/** Tonal primary container for grouped, quieter emphasis than [LenMusAccent]. */
val LenMusPrimaryContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.primaryContainer

/** Text and icons on [LenMusPrimaryContainer]. */
val LenMusOnPrimaryContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.onPrimaryContainer

// ── Secondary family ─────────────────────────────────────────────────────────────────────────

/** Secondary role from the Material scheme. */
val LenMusSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.secondary

/** Text and icons on [LenMusSecondary]. */
val LenMusOnSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.onSecondary

/** Secondary container: selected / pressed row fills and tonal pills. */
val LenMusSecondaryContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.secondaryContainer

/** Text and icons on [LenMusSecondaryContainer]. */
val LenMusOnSecondaryContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.onSecondaryContainer

// ── Tertiary family ──────────────────────────────────────────────────────────────────────────

/** Tertiary: a close blue-cyan tonal step inside the blue family, never a separate hue accent. */
val LenMusTertiary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.tertiary

/** Text and icons on [LenMusTertiary]. */
val LenMusOnTertiary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.onTertiary

/** Tertiary container. */
val LenMusTertiaryContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.tertiaryContainer

/** Text and icons on [LenMusTertiaryContainer]. */
val LenMusOnTertiaryContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.onTertiaryContainer

// ── Fixed roles (identical in light and dark) ────────────────────────────────────────────────

/** Fixed primary container role, independent of the active theme mode. */
val LenMusPrimaryFixed: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.primaryFixed

/** Text and icons on [LenMusPrimaryFixed]. */
val LenMusOnPrimaryFixed: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.onPrimaryFixed

/** Fixed secondary container role. */
val LenMusSecondaryFixed: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.secondaryFixed

/** Text and icons on [LenMusSecondaryFixed]. */
val LenMusOnSecondaryFixed: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.onSecondaryFixed

/** Fixed tertiary container role. */
val LenMusTertiaryFixed: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.tertiaryFixed

/** Text and icons on [LenMusTertiaryFixed]. */
val LenMusOnTertiaryFixed: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.onTertiaryFixed

// ── Text and outlines ────────────────────────────────────────────────────────────────────────

/** Primary text and icons on every surface step (`scheme.onSurface`). */
val LenMusText: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.text

/** Supporting text and icons (`scheme.onSurfaceVariant`). */
val LenMusTextSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.textSecondary

/** Tertiary metadata: durations, hints, captions. Meets AA on every surface step. */
val LenMusTextTertiary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.textTertiary

/** Outlines and visible borders (`scheme.outline`). */
val LenMusOutline: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.outline

/** Subtle outline / divider role (`scheme.outlineVariant`). */
val LenMusOutlineVariant: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.outlineVariant

// ── Status ───────────────────────────────────────────────────────────────────────────────────

/** Destructive actions and errors (`scheme.error`). */
val LenMusDanger: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.danger

/** Text and icons on [LenMusDanger] fills. */
val LenMusOnDanger: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.onDanger

/** Error container fill (`scheme.errorContainer`). */
val LenMusDangerDim: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.dangerDim

/** Text and icons on [LenMusDangerDim]. */
val LenMusOnDangerDim: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.onDangerDim

/** Positive / success status (saved tags, completed scans); text and icons only. */
val LenMusSuccess: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.success

// ── Inverse roles ────────────────────────────────────────────────────────────────────────────

/** Inverse surface for snackbars and tooltips (`scheme.inverseSurface`). */
val LenMusInverseSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.inverseSurface

/** Text and icons on [LenMusInverseSurface]. */
val LenMusInverseOnSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.inverseOnSurface

/** Inverse primary for accents on [LenMusInverseSurface]. */
val LenMusInversePrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusColors.current.inversePrimary

// ── Theme state ──────────────────────────────────────────────────────────────────────────────

/**
 * Whether the resolved theme is dark (including AMOLED black), provided by [LenMusTheme].
 * Defaults to `true` to match the dark [LocalLenMusColors] fallback.
 */
internal val LocalLenMusDarkTheme: ProvidableCompositionLocal<Boolean> =
    staticCompositionLocalOf { true }

/** True when the active theme is dark; use for icon/illustration choices, not for colours. */
val LenMusIsDark: Boolean
    @Composable
    @ReadOnlyComposable
    get() = LocalLenMusDarkTheme.current

// ── Appearance locals ────────────────────────────────────────────────────────────────────────

/**
 * Active cover-art style, provided by [LenMusTheme].
 *
 * `Artwork` in `ui/components/Common.kt` reads this to pick its clip shape:
 * [AppCoverStyle.ROUNDED] keeps the per-call corner, [AppCoverStyle.SOFT] uses a generously
 * rounded squircle and [AppCoverStyle.CIRCLE] clips to a circle.
 */
val LocalLenMusCoverStyle: ProvidableCompositionLocal<AppCoverStyle> =
    staticCompositionLocalOf { AppCoverStyle.ROUNDED }

/**
 * Active list density for track rows, provided by [LenMusTheme].
 *
 * `TrackRow` in `ui/components/Common.kt` reads this: [AppListDensity.STANDARD] is the regular
 * 52dp-artwork row, [AppListDensity.COMPACT] tightens it to 42dp artwork and smaller type while
 * keeping 48dp touch targets.
 */
val LocalLenMusListDensity: ProvidableCompositionLocal<AppListDensity> =
    staticCompositionLocalOf { AppListDensity.STANDARD }

// ---------------------------------------------------------------------------------------------
// Radius scale — shared corner values for components and screens.
// ---------------------------------------------------------------------------------------------

/** LenMus corner scale. Pills, buttons, chips, search fields and indicators use `CircleShape`. */
object LenMusRadius {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val lgIncreased = 20.dp
    val xl = 22.dp
    val xxl = 26.dp
}

// ---------------------------------------------------------------------------------------------
// Type — bundled Roboto Flex (variable font, real weights 400–800) with a compact hierarchy.
// Every style keeps its Material name so existing `MaterialTheme.typography.*` calls update
// automatically. Emphasized twins step up to 700–800 for hero moments; body copy stays 400/500.
// Extra styles without a Material slot live in [LenMusType].
// ---------------------------------------------------------------------------------------------

/** Single resource of the bundled Roboto Flex variable font (`res/font/roboto_flex.ttf`). */
@OptIn(ExperimentalTextApi::class)
private fun robotoFlex(weight: Int, fontWeight: FontWeight): Font = Font(
    resId = R.font.roboto_flex,
    weight = fontWeight,
    style = FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Roboto Flex with real `wght` axis instances for 400, 500, 600, 700 and 800. */
@OptIn(ExperimentalTextApi::class)
private val RobotoFlex: FontFamily = FontFamily(
    robotoFlex(400, FontWeight.W400),
    robotoFlex(500, FontWeight.W500),
    robotoFlex(600, FontWeight.W600),
    robotoFlex(700, FontWeight.W700),
    robotoFlex(800, FontWeight.W800),
)

private fun lenMusStyle(
    weight: Int,
    size: Int,
    lineHeight: Int,
    letterSpacing: Double = 0.0,
): TextStyle = TextStyle(
    fontFamily = RobotoFlex,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp,
)

private fun numeralStyle(weight: Int, size: Int, lineHeight: Int): TextStyle = TextStyle(
    fontFamily = RobotoFlex,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontFeatureSettings = "tnum",
)

/**
 * LenMus typography extras that have no Material slot: a quiet eyebrow kicker, tabular hero
 * numerals and emphasized twins of the most-used headline/title/label styles (Roboto Flex
 * weights up to 800). Body emphasis stays at 500 so long copy never turns heavy.
 */
object LenMusType {
    /** Small kicker above a section title or list group. Use sparingly, sentence case, never accent-coloured. */
    val eyebrow: TextStyle = lenMusStyle(600, 11, 16, 0.4)

    /** The single hero figure on a screen (counts, totals), tabular so digits never jump. */
    val numeralLarge: TextStyle = numeralStyle(700, 52, 56)

    /** Secondary hero figures and stat values. */
    val numeralMedium: TextStyle = numeralStyle(700, 36, 42)

    /** Compact numerals in dense tiles and rows. */
    val numeralSmall: TextStyle = numeralStyle(700, 24, 30)

    /** Expressive 800-weight twin of `headlineLarge` for the single most important line on a screen. */
    val headlineLargeEmphasized: TextStyle = lenMusStyle(600, 31, 38, -0.65)

    /** Expressive 800-weight twin of `headlineMedium`. */
    val headlineMediumEmphasized: TextStyle = lenMusStyle(600, 27, 34, -0.5)

    /** Expressive 700-weight twin of `headlineSmall`. */
    val headlineSmallEmphasized: TextStyle = lenMusStyle(600, 24, 30, -0.45)

    /** Expressive 700-weight twin of `titleLarge`. */
    val titleLargeEmphasized: TextStyle = lenMusStyle(600, 20, 26, -0.35)

    /** Expressive 700-weight twin of `titleMedium`. */
    val titleMediumEmphasized: TextStyle = lenMusStyle(600, 16, 22, -0.16)

    /** Expressive 700-weight twin of `titleSmall`. */
    val titleSmallEmphasized: TextStyle = lenMusStyle(500, 14, 20, 0.0)

    /** Emphasized twin of `labelLarge` for pills and buttons. */
    val labelLargeEmphasized: TextStyle = lenMusStyle(500, 14, 20, 0.0)

    /** Slightly heavier `bodyMedium` for lead paragraphs and empty-state copy (never heavy). */
    val bodyMediumEmphasized: TextStyle = lenMusStyle(500, 14, 20, 0.2)
}

private val LenMusTypography = Typography(
    displayLarge = lenMusStyle(500, 52, 60, -0.5),
    displayMedium = lenMusStyle(500, 44, 52, -0.5),
    displaySmall = lenMusStyle(500, 36, 44, -0.25),
    headlineLarge = lenMusStyle(600, 32, 40, -0.25),
    headlineMedium = lenMusStyle(600, 28, 36, -0.2),
    headlineSmall = lenMusStyle(600, 24, 32, -0.1),
    titleLarge = lenMusStyle(600, 22, 28, -0.1),
    titleMedium = lenMusStyle(500, 16, 23, -0.1),
    titleSmall = lenMusStyle(600, 14, 20, 0.1),
    bodyLarge = lenMusStyle(400, 16, 24, 0.15),
    bodyMedium = lenMusStyle(400, 14, 20, 0.05),
    bodySmall = lenMusStyle(400, 12, 16, 0.3),
    labelLarge = lenMusStyle(600, 14, 20, 0.1),
    labelMedium = lenMusStyle(600, 12, 16, 0.4),
    labelSmall = lenMusStyle(500, 11, 16, 0.5),
)

// ---------------------------------------------------------------------------------------------
// Shapes — contract shape scale: 4 / 8 / 12 / 16 / 28. Pills use CircleShape at call sites.
// ---------------------------------------------------------------------------------------------

private val LenMusShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

// ---------------------------------------------------------------------------------------------
// Theme
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val LenMusMotionScheme: MotionScheme = MotionScheme.standard()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LenMusTheme(
    accent: com.lenmus.player.data.Accent = com.lenmus.player.data.Accent.ICE,
    frost: com.lenmus.player.data.Frost = com.lenmus.player.data.Frost.SOFT,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    amoledBlack: Boolean = false,
    deepGray: Boolean = false,
    motion: AppMotion = AppMotion.SYSTEM,
    coverStyle: AppCoverStyle = AppCoverStyle.ROUNDED,
    listDensity: AppListDensity = AppListDensity.STANDARD,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val colors = remember(darkTheme, amoledBlack, deepGray, accent) {
        val base = if (darkTheme) LenMusDarkColors else LenMusLightColors
        // AMOLED is a dark-only overlay; it is never applied in light mode.
        when {
            darkTheme && amoledBlack -> base.toAmoled()
            darkTheme && deepGray -> base.deeperGray()
            else -> base
        }.tinted(accent)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalScene provides dev.chrisbanes.haze.rememberHazeState(),
        LocalFrost provides frost,
        LocalAccent provides accent,
        LocalLenMusColors provides colors,
        LocalLenMusDarkTheme provides darkTheme,
        LocalLenMusMotion provides motion,
        LocalLenMusCoverStyle provides coverStyle,
        LocalLenMusListDensity provides listDensity,
    ) {
        MaterialTheme(
            colorScheme = colors.scheme,
            motionScheme = LenMusMotionScheme,
            shapes = LenMusShapes,
            typography = LenMusTypography,
            content = content,
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
