package com.lenmus.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.lenmus.player.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FrostSlider(
    value: Float, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    timeline: Boolean = false,
) {
    val ink = LenMusAccent
    val reduced = rememberLenMusMotionReduced()
    val state = remember(valueRange) { SliderState(value, 0, valueRange) }
    val interaction = remember { MutableInteractionSource() }
    val thickness = if (timeline) {
        val dragging by interaction.collectIsDraggedAsState()
        val pressed by interaction.collectIsPressedAsState()
        animateDpAsState(
            if (dragging || pressed) 10.dp else 6.dp,
            if (reduced) snap() else tween(120, easing = FastOutSlowInEasing), label = "seekHeight",
        ).value
    } else 4.dp
    if (state.value != value) state.value = value
    Slider(state = state, onValueChange = onValueChange, modifier = modifier, enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        interactionSource = interaction,
        thumb = {
            if (timeline) Spacer(Modifier.size(width = 0.dp, height = 24.dp))
            else Spacer(Modifier.size(13.dp).background(ink, CircleShape))
        },
        track = {
            // Read the live SliderState value so the fill follows a drag directly, without a frame
            // of delay from the hoisted value, and without animating the position itself.
            val liveFraction = ((state.value - valueRange.start) /
                (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(thickness).clip(CircleShape).background(LenMusTextSecondary.copy(alpha = .24f), CircleShape)) {
                Spacer(Modifier.fillMaxWidth(liveFraction).fillMaxHeight().background(ink, CircleShape))
            }
        })
}

@Composable
internal fun FrostSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, enabled: Boolean = true) {
    val reduced = rememberLenMusMotionReduced()
    val shift by animateDpAsState(if (checked) 18.dp else 0.dp,
        if (reduced) snap() else tween(160, easing = FastOutSlowInEasing), label = "switch")
    val fill by animateColorAsState(if (checked) LenMusAccent else LenMusOutlineVariant,
        if (reduced) snap() else tween(160, easing = FastOutSlowInEasing), label = "switchFill")
    val tap = if (onCheckedChange == null) Modifier else
        Modifier.size(48.dp).toggleable(checked, enabled, Role.Switch, onValueChange = onCheckedChange)
    Box(tap.alpha(if (enabled) 1f else .5f), contentAlignment = Alignment.Center) {
        Box(Modifier.size(44.dp, 26.dp).background(fill, CircleShape).padding(4.dp)) {
            Spacer(Modifier.offset { IntOffset(shift.roundToPx(), 0) }.size(18.dp).background(
                if (checked) LenMusOnAccent else LenMusTextSecondary, CircleShape))
        }
    }
}

@Composable
internal fun FrostChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit) {
    val fill by animateColorAsState(if (selected) LenMusPrimaryContainer else LenMusText.copy(alpha = .06f),
        if (rememberLenMusMotionReduced()) snap() else tween(160, easing = FastOutSlowInEasing), label = "chip")
    val shape = RoundedCornerShape(13.dp)
    Box(Modifier.heightIn(min = 48.dp).clip(shape).semantics { this.selected = selected }
        .clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.background(fill, shape).padding(horizontal = 14.dp, vertical = 9.dp)) {
            CompositionLocalProvider(LocalContentColor provides if (selected) LenMusAccent else LenMusTextSecondary) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge, label)
            }
        }
    }
}
