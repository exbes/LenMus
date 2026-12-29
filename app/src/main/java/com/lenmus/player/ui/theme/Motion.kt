package com.lenmus.player.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lenmus.player.data.AppMotion

// Use restrained springs and respect the system animator scale and the in-app preference.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val StandardMotionScheme: MotionScheme = MotionScheme.standard()

/** Shared short durations so new micro-interactions stay consistent across screens. */
internal const val LenMusMicroMs = 160
internal const val LenMusContentMs = 200
internal val LenMusEasing = FastOutSlowInEasing

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object LenMusMotion {
    /** Standard scheme, fast spatial: small movement / shape change (0.9 / 1400). */
    fun <T> spatialFast(): FiniteAnimationSpec<T> = StandardMotionScheme.fastSpatialSpec<T>()

    /** Standard scheme, default spatial: larger movement / shape change (0.9 / 700). */
    fun <T> spatialDefault(): FiniteAnimationSpec<T> = StandardMotionScheme.defaultSpatialSpec<T>()

    /** Standard scheme, fast effects: small colour / opacity change, no overshoot (1.0 / 3800). */
    fun <T> effectsFast(): FiniteAnimationSpec<T> = StandardMotionScheme.fastEffectsSpec<T>()

    /** Standard scheme, default effects: container colour / content cross-fade (1.0 / 1600). */
    fun <T> effectsDefault(): FiniteAnimationSpec<T> = StandardMotionScheme.defaultEffectsSpec<T>()

}

// ---------------------------------------------------------------------------------------------
// Motion preference
// ---------------------------------------------------------------------------------------------

/** Active in-app motion preference, provided by [LenMusTheme] (SYSTEM by default). */
internal val LocalLenMusMotion: ProvidableCompositionLocal<AppMotion> =
    staticCompositionLocalOf { AppMotion.SYSTEM }

/**
 * True when movement should be minimised for the current appearance settings:
 *
 * - [AppMotion.REDUCED] — always true, regardless of the system setting.
 * - [AppMotion.FULL] — always false, even if the system animator scale is 0.
 * - [AppMotion.SYSTEM] (default) — true when Android's `ANIMATOR_DURATION_SCALE` is 0, i.e. the
 *   user turned on "Remove animations" / "Animator duration scale: off".
 *
 * Components can use this to swap animations for [snap] or to skip ambient motion.
 * [Modifier.pressMorph], [Modifier.pressScale] and [rememberPressScale] already honor it, and
 * [rememberLenMusMotionSpecs] returns [snap] specs while it is true.
 */
@Composable
fun rememberLenMusMotionReduced(): Boolean {
    return when (LocalLenMusMotion.current) {
        AppMotion.REDUCED -> true
        AppMotion.FULL -> false
        AppMotion.SYSTEM -> {
            val context = LocalContext.current
            remember(context) { isSystemAnimatorScaleZero(context) }
        }
    }
}

private fun isSystemAnimatorScaleZero(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

// ---------------------------------------------------------------------------------------------
// Motion specs for composables
// ---------------------------------------------------------------------------------------------

/**
 * Snapshot of the active `MaterialTheme.motionScheme` specs for one value type [T], ready to be
 * passed to `animate*AsState`, `updateTransition`, `AnimatedContent`, `animateTo`, etc.
 *
 * All four specs are [snap] when motion is reduced ([rememberLenMusMotionReduced]), so callers do
 * not need their own `if (reduced) snap() else …` branches.
 */
@Immutable
data class LenMusMotionSpecs<T>(
    /** Snappy press / selection movement: `motionScheme.fastSpatialSpec()`. */
    val fastSpatial: FiniteAnimationSpec<T>,
    /** Larger movement such as nav indicators and sheets: `motionScheme.defaultSpatialSpec()`. */
    val defaultSpatial: FiniteAnimationSpec<T>,
    /** Small colour / alpha changes: `motionScheme.fastEffectsSpec()`. */
    val fastEffects: FiniteAnimationSpec<T>,
    /** Container colour / cross-fade changes: `motionScheme.defaultEffectsSpec()`. */
    val defaultEffects: FiniteAnimationSpec<T>,
)

/**
 * Reads the live [MaterialTheme.motionScheme] (expressive, installed by [LenMusTheme]) and
 * returns its fast/default spatial and effects specs for the type [T] inferred by the caller:
 *
 *     val motion = rememberLenMusMotionSpecs<Float>()
 *     val alpha by animateFloatAsState(target, animationSpec = motion.defaultEffects)
 *
 * When motion is reduced every spec is [snap].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> rememberLenMusMotionSpecs(): LenMusMotionSpecs<T> {
    val scheme = MaterialTheme.motionScheme
    val reduced = rememberLenMusMotionReduced()
    return remember(scheme, reduced) {
        if (reduced) {
            LenMusMotionSpecs<T>(
                fastSpatial = snap(),
                defaultSpatial = snap(),
                fastEffects = snap(),
                defaultEffects = snap(),
            )
        } else {
            LenMusMotionSpecs<T>(
                fastSpatial = scheme.fastSpatialSpec<T>(),
                defaultSpatial = scheme.defaultSpatialSpec<T>(),
                fastEffects = scheme.fastEffectsSpec<T>(),
                defaultEffects = scheme.defaultEffectsSpec<T>(),
            )
        }
    }
}

/**
 * One-shot content reveal: fades in and rises by [travel]. Runs once when the caller enters the
 * composition; stays visible immediately when motion is reduced or [enabled] is false.
 */
@Composable
fun Modifier.revealOnEnter(
    enabled: Boolean = true,
    delayMillis: Int = 0,
    travel: Dp = 10.dp,
): Modifier {
    if (!enabled) return this
    val reduced = rememberLenMusMotionReduced()
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val spec = remember(reduced, delayMillis) {
        if (reduced) snap<Float>() else tween(LenMusContentMs, delayMillis = delayMillis, easing = LenMusEasing)
    }
    val progress by animateFloatAsState(
        targetValue = if (reduced || started) 0f else 1f,
        animationSpec = spec,
        label = "LenMusReveal",
    )
    val travelPx = with(LocalDensity.current) { travel.toPx() }
    return graphicsLayer {
        alpha = 1f - progress
        translationY = progress * travelPx
    }
}

// ---------------------------------------------------------------------------------------------
// Press feedback helpers
//
// Typical use on a clickable Surface / Button / Box:
//
//     val interaction = remember { MutableInteractionSource() }
//     Surface(
//         onClick = onClick,
//         interactionSource = interaction,
//         shape = RoundedCornerShape(28.dp),
//         modifier = Modifier.pressMorph(interaction),
//     ) { ... }
//
// [pressMorph] clips the layer to the animated corner radius, so [restCorner] should match the
// container's resting corner radius. [pressScale] only scales and never clips. Both use a short
// no-bounce tween, and when [rememberLenMusMotionReduced] is true they stay at their resting
// values (no scale, no corner morph) and snap instead of animating.
// ---------------------------------------------------------------------------------------------

private const val PressDurationMillis = 130

/**
 * Animated 1f ↔ [pressedScale] while [interactionSource] is pressed. Uses a short no-bounce tween
 * for a calm, consistent press response, and stays at 1f (snapping) when motion is reduced
 * ([rememberLenMusMotionReduced]).
 */
@Composable
fun rememberPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
    enabled: Boolean = true,
): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val reduced = rememberLenMusMotionReduced()
    val active = enabled && pressed && !reduced
    val spec: FiniteAnimationSpec<Float> = remember(reduced) {
        if (reduced) snap() else tween(PressDurationMillis, easing = FastOutSlowInEasing)
    }
    return animateFloatAsState(
        targetValue = if (active) pressedScale else 1f,
        animationSpec = spec,
        label = "LenMusPressScale",
    ).value
}

/**
 * Scales the element down to [pressedScale] while [interactionSource] is pressed. Does nothing
 * when motion is reduced ([rememberLenMusMotionReduced]).
 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
    enabled: Boolean = true,
): Modifier {
    val scale = rememberPressScale(interactionSource, pressedScale, enabled)
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Material 3 Expressive shape morph on press: the corner radius animates from [restCorner] to
 * [pressedCorner] while the element softly shrinks to [pressedScale], returning on release.
 * Uses a short no-bounce tween; when motion is reduced ([rememberLenMusMotionReduced]) the layer
 * stays at its resting shape and scale and snaps.
 *
 * Apply it to the outer modifier of a pressable container, after any sizing modifier, and pass
 * the same [InteractionSource] to that container's click handling.
 */
@Composable
fun Modifier.pressMorph(
    interactionSource: InteractionSource,
    restCorner: Dp = 28.dp,
    pressedCorner: Dp = 12.dp,
    pressedScale: Float = 0.97f,
    enabled: Boolean = true,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val reduced = rememberLenMusMotionReduced()
    val active = enabled && pressed && !reduced
    val scaleSpec: FiniteAnimationSpec<Float> = remember(reduced) {
        if (reduced) snap() else tween(PressDurationMillis, easing = FastOutSlowInEasing)
    }
    val cornerSpec: FiniteAnimationSpec<Dp> = remember(reduced) {
        if (reduced) snap() else tween(PressDurationMillis, easing = FastOutSlowInEasing)
    }
    val scale by animateFloatAsState(
        targetValue = if (active) pressedScale else 1f,
        animationSpec = scaleSpec,
        label = "LenMusPressMorphScale",
    )
    val corner by animateDpAsState(
        targetValue = if (active) pressedCorner else restCorner,
        animationSpec = cornerSpec,
        label = "LenMusPressMorphCorner",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        shape = RoundedCornerShape(corner)
        clip = true
    }
}
