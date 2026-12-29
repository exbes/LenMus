package com.lenmus.player.ui.components

import com.lenmus.player.tr

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusDanger
import com.lenmus.player.ui.theme.LenMusMotion
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusOutline
import com.lenmus.player.ui.theme.LenMusOutlineVariant
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusSurfaceHigh
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusTextTertiary
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced

/** Rounded container shape shared by the outlined text field and the exposed dropdown. */
private val FieldShape = RoundedCornerShape(LenMusRadius.lg)

/** Expressive popup shape of the dropdown menu. */
private val MenuShape = RoundedCornerShape(LenMusRadius.xl)

/** Shape of the highlighted row inside the dropdown menu. */
private val MenuItemShape = RoundedCornerShape(LenMusRadius.lg)

/** Shared M3 outlined-field colours for [LenMusTextField] and [DropdownField]. */
@Composable
private fun lenMusFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = LenMusText,
    unfocusedTextColor = LenMusText,
    disabledTextColor = LenMusTextTertiary,
    errorTextColor = LenMusText,
    focusedContainerColor = LenMusSurfaceHigh,
    unfocusedContainerColor = LenMusBgElevated.copy(alpha = .82f),
    disabledContainerColor = LenMusBgElevated,
    errorContainerColor = LenMusSurfaceHigh,
    cursorColor = LenMusAccent,
    errorCursorColor = LenMusDanger,
    focusedBorderColor = LenMusAccent,
    unfocusedBorderColor = LenMusText.copy(alpha = .12f),
    disabledBorderColor = LenMusOutlineVariant,
    errorBorderColor = LenMusDanger,
    focusedLabelColor = LenMusAccent,
    unfocusedLabelColor = LenMusTextSecondary,
    disabledLabelColor = LenMusTextTertiary,
    errorLabelColor = LenMusDanger,
    focusedPlaceholderColor = LenMusTextTertiary,
    unfocusedPlaceholderColor = LenMusTextTertiary,
    disabledPlaceholderColor = LenMusTextTertiary,
    errorPlaceholderColor = LenMusTextTertiary,
)

/**
 * Standard M3 outlined text field on a [LenMusSurfaceHigh] container with a generously rounded
 * [LenMusRadius.lg] shape. Focus and error borders use [LenMusAccent] / [LenMusDanger] tokens.
 * A null or blank [label] / [placeholder] is treated as absent so the field never reserves an
 * empty floating-label slot. Behaviour and signature match the previous wrapper.
 */
@Composable
fun LenMusTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    enabled: Boolean = true,
    isError: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        singleLine = singleLine,
        maxLines = maxLines,
        isError = isError,
        shape = FieldShape,
        textStyle = MaterialTheme.typography.bodyLarge,
        label = label?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
        placeholder = placeholder?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        colors = lenMusFieldColors(),
    )
}

/**
 * Read-only M3 exposed dropdown: an outlined field (same [FieldShape] and colours as
 * [LenMusTextField]) with a plain [LenMusIcons.ChevronDown] that rotates with the spatial spring
 * on open, anchored to an expressive [LenMusRadius.xl] [DropdownMenu] on [LenMusSurfaceHigh].
 *
 * A blank [label] renders no floating label, so callers that already show a title above the field
 * (for example the Settings rows) get a clean single-line value instead of an empty label gap.
 * The selected menu item sits on an inset [LenMusSecondaryContainer] pill with
 * [LenMusOnSecondaryContainer] text and a check mark.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> DropdownField(
    label: String,
    selectedText: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val reducedMotion = rememberLenMusMotionReduced()
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) snap<Float>() else LenMusMotion.spatialFast<Float>(),
        label = "LenMusDropdownChevron",
    )
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            label = label.takeIf { it.isNotBlank() }?.let { { Text(it) } },
            trailingIcon = {
                Icon(
                    imageVector = LenMusIcons.ChevronDown,
                    contentDescription = null,
                    tint = when {
                        !enabled -> LenMusTextTertiary
                        expanded -> LenMusAccent
                        else -> LenMusTextSecondary
                    },
                    modifier = Modifier
                        .size(24.dp)
                        .rotate(rotation),
                )
            },
            shape = FieldShape,
            textStyle = MaterialTheme.typography.bodyLarge,
            colors = lenMusFieldColors(),
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled)
                .fillMaxWidth(),
        )
        FrostMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MenuShape,
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            options.forEach { (value, text) ->
                val selected = text == selectedText
                DropdownMenuItem(
                    text = {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selected) LenMusOnSecondaryContainer else LenMusText,
                        )
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = LenMusIcons.Check,
                                contentDescription = tr("Выбрано"),
                                tint = LenMusOnSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                    // Inset every item by the same amount so the selected pill never touches the
                    // rounded menu edge and unselected rows stay aligned with the highlighted one.
                    // DropdownMenuItem keeps its own 48dp minimum touch target inside the padding.
                    modifier = Modifier
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .then(
                            if (selected) {
                                Modifier.background(
                                    color = LenMusSecondaryContainer,
                                    shape = MenuItemShape,
                                )
                            } else {
                                Modifier
                            }
                        ),
                )
            }
        }
    }
}
