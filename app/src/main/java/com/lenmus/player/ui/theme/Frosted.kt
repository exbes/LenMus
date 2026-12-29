package com.lenmus.player.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lenmus.player.data.Frost
import dev.chrisbanes.haze.*
import dev.chrisbanes.haze.blur.*

internal val LocalFrost = staticCompositionLocalOf { Frost.SOFT }
internal val LocalScene = staticCompositionLocalOf<HazeState?> { null }
internal val LocalDockInsets = compositionLocalOf<PaddingValues> { PaddingValues(0.dp) }
internal val dockInset: Dp @Composable get() = LocalDockInsets.current.calculateBottomPadding()
internal val panelStroke: Color @Composable get() = LenMusText.copy(alpha = if (LenMusIsDark) .105f else .12f)
internal val glassEnabled: Boolean @Composable get() =
    LocalFrost.current != Frost.OFF && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

// Only overlays sample the scene. The rows under them stay in a single capture layer.
@Composable
internal fun Modifier.sceneSource(): Modifier {
    val scene = LocalScene.current
    return if (scene != null && glassEnabled) hazeSource(scene) else this
}

@Composable
internal fun Modifier.frostOverlay(shape: Shape, sheet: Boolean = false, scene: HazeState? = LocalScene.current): Modifier {
    val deep = LocalFrost.current == Frost.DEEP
    val base = LenMusBg
    val fill = lerp(LenMusBgElevated, LenMusAccent, if (sheet) .034f else .084f)
    val frame = clip(shape).border(.75.dp, panelStroke, shape)
    if (!glassEnabled || scene == null) return frame.background(fill)
    val style = remember(deep, base, fill, sheet) {
        HazeBlurStyle {
            backgroundColor(base)
            blurRadius(if (deep) 34.dp else 24.dp)
            noiseFactor(0f)
            colorEffects(listOf(HazeColorEffect.tint(fill.copy(alpha =
                if (sheet) .81f else if (deep) .63f else .73f))))
            fallbackColorEffect(HazeColorEffect.tint(fill))
        }
    }
    return frame.hazeBlur(HazeInput.Sources(scene), style, HazePerformanceMode.Performance)
}

// Blurring an isolated photograph avoids registering a separate scene for every card.
@Composable
internal fun Modifier.softFocus(radius: Dp): Modifier {
    if (!glassEnabled) return this
    val style = remember(radius) { HazeBlurStyle { blurRadius(radius); noiseFactor(0f) } }
    return hazeBlur(HazeInput.Content, style, HazePerformanceMode.Performance, expandLayerBounds = false)
}

@Composable
internal fun Modifier.matte(shape: Shape = RoundedCornerShape(22.dp), fill: Color = LenMusBgElevated): Modifier =
    clip(shape).background(fill.copy(alpha = if (glassEnabled) .65f else 1f)).border(.75.dp, panelStroke, shape)

// A diffuse top tint drops to true black across the rest of the AMOLED page.
@Composable
internal fun Modifier.frostPage(): Modifier {
    val floor = LenMusBg
    val haze = LenMusAccent.copy(alpha = if (LenMusIsDark) .085f else .04f).compositeOver(floor)
    if (LocalFrost.current == Frost.OFF) return background(floor)
    return drawWithCache {
        val tone = Brush.verticalGradient(listOf(haze, floor), endY = 280.dp.toPx())
        onDrawBehind { drawRect(tone) }
    }
}
