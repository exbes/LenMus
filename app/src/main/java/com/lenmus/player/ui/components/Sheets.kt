package com.lenmus.player.ui.components

import com.lenmus.player.tr

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lenmus.player.ui.theme.frostOverlay
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lenmus.player.data.db.Playlist
import com.lenmus.player.data.db.Track
import com.lenmus.player.playback.SleepTimerState
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusDanger
import com.lenmus.player.ui.theme.LenMusMotion
import com.lenmus.player.ui.theme.LenMusOnAccent
import com.lenmus.player.ui.theme.LenMusOnDanger
import com.lenmus.player.ui.theme.LenMusOnPrimaryContainer
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusOutlineVariant
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusSurfaceHigh
import com.lenmus.player.ui.theme.LenMusSurfaceHighest
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusTextTertiary
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.pressMorph
import com.lenmus.player.ui.theme.pressScale
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced

// Expressive corner geometry shared by every sheet, dialog and row in this file.
private val SheetShape = RoundedCornerShape(topStart = LenMusRadius.xxl, topEnd = LenMusRadius.xxl)
private val DialogShape = RoundedCornerShape(LenMusRadius.xxl)
private val MenuRowShape = RoundedCornerShape(LenMusRadius.lgIncreased)

/**
 * Expressive menu row: an inline 24dp icon, a [label] and optional trailing content. Minimum
 * height is 56dp. The pill-like container morphs to a tighter corner and softly shrinks while
 * pressed. [containerColor] defaults to [LenMusSurfaceHigh]; selected rows on sheets pass
 * [LenMusSecondaryContainer] with matching [LenMusOnSecondaryContainer] text tones.
 */
@Composable
fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LenMusText,
    iconTint: Color = LenMusAccent,
    iconRotation: Float = 0f,
    trailing: (@Composable () -> Unit)? = null,
    containerColor: Color = LenMusText.copy(alpha = .043f),
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressMorph(
                interactionSource = interaction,
                restCorner = LenMusRadius.lgIncreased,
                pressedCorner = LenMusRadius.md,
                pressedScale = 0.98f,
            )
            .clip(MenuRowShape)
            .background(containerColor)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
                .size(24.dp)
                .rotate(iconRotation),
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/** Plain vertical group of [MenuRow]s separated by a 6dp gap (no nested card). */
@Composable
private fun MenuGroup(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetDragHandle() {
    BottomSheetDefaults.DragHandle(
        color = LenMusOutlineVariant,
        width = 36.dp,
        height = 4.dp,
    )
}

/**
 * Shared sheet chrome: [LenMusBgElevated] tonal container with large 32dp top corners, the
 * expressive drag handle and standard sheet elevation. Every sheet in this file goes through it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LenMusSheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.Transparent,
        contentColor = LenMusText,
        shape = SheetShape,
        dragHandle = null,
        contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) },
    ) {
        Column(Modifier.fillMaxWidth().frostOverlay(SheetShape, sheet = true).navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SheetDragHandle() }
            content()
        }
    }
}

/** 48dp tonal favorite toggle with a tactile press scale. */
@Composable
private fun FavoriteButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val reduced = rememberLenMusMotionReduced()
    val container by animateColorAsState(
        targetValue = if (isFavorite) LenMusPrimaryContainer else LenMusSurfaceHigh,
        animationSpec = if (reduced) snap() else tween(160, easing = FastOutSlowInEasing),
        label = "sheetFavoriteContainer",
    )
    val content by animateColorAsState(
        targetValue = if (isFavorite) LenMusOnPrimaryContainer else LenMusTextSecondary,
        animationSpec = if (reduced) snap() else tween(160, easing = FastOutSlowInEasing),
        label = "sheetFavoriteContent",
    )
    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .pressScale(interactionSource = interaction, pressedScale = 0.97f),
        shape = CircleShape,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = container,
            contentColor = content,
        ),
        interactionSource = interaction,
    ) {
        AnimatedContent(
            targetState = isFavorite,
            transitionSpec = {
                if (reduced) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (fadeIn(tween(150, easing = FastOutSlowInEasing)) +
                        scaleIn(tween(150, easing = FastOutSlowInEasing), initialScale = 0.9f)) togetherWith
                        (fadeOut(tween(100, easing = FastOutSlowInEasing)) +
                            scaleOut(tween(150, easing = FastOutSlowInEasing), targetScale = 0.9f))
                }
            },
            contentAlignment = androidx.compose.ui.Alignment.Center,
            label = "sheetFavoriteIcon",
        ) { favorite ->
            Icon(
                imageVector = if (favorite) LenMusIcons.Favorite else LenMusIcons.FavoriteBorder,
                contentDescription = if (favorite) tr("Убрать из избранного") else tr("В избранное"),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** Rounded tappable tile used for playlist destinations; morphs and shrinks while pressed. */
@Composable
private fun SheetActionTile(
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = MenuRowShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .pressMorph(
                interactionSource = interaction,
                restCorner = LenMusRadius.lgIncreased,
                pressedCorner = LenMusRadius.md,
                pressedScale = 0.98f,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackMenuSheet(
    track: Track,
    isFavorite: Boolean,
    playlistContextId: Long?,
    playlistContextName: String?,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onHide: () -> Unit,
    onLyrics: () -> Unit,
    onEditTags: () -> Unit,
    onDeleted: (Boolean) -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    LenMusSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Artwork(
                    artworkUri = track.artworkUri, seed = track.id.hashCode(),
                    modifier = Modifier.size(64.dp),
                    corner = LenMusRadius.lg,
                    iconSize = 26.dp,
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = LenMusType.titleLargeEmphasized,
                        color = LenMusText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${track.displayArtist} · ${track.displayAlbum}",
                        style = MaterialTheme.typography.bodySmall,
                        color = LenMusTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                FavoriteButton(
                    isFavorite = isFavorite,
                    onClick = onToggleFavorite,
                )
            }

            AccentButton(
                text = tr("Слушать сейчас"),
                onClick = onPlay,
                icon = LenMusIcons.Play,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))
            MenuGroup {
                MenuRow(icon = LenMusIcons.PlayNext, label = tr("Играть следующим"), onClick = onPlayNext)
                MenuRow(icon = LenMusIcons.Queue, label = tr("Добавить в очередь"), onClick = onAddToQueue)
                MenuRow(icon = LenMusIcons.PlaylistAdd, label = tr("Добавить в плейлист"), onClick = onAddToPlaylist)
            }

            Spacer(Modifier.height(10.dp))
            MenuGroup {
                MenuRow(icon = LenMusIcons.FolderOff, label = tr("Скрыть песню"), onClick = onHide)
                MenuRow(icon = LenMusIcons.Lyrics, label = tr("Текст песни"), onClick = onLyrics)
                MenuRow(icon = LenMusIcons.Edit, label = tr("Изменить теги"), onClick = onEditTags)
                FileActions(track, onDeleted)
                if (onMoveUp != null) {
                    MenuRow(
                        icon = LenMusIcons.ArrowUp,
                        label = tr("Переместить выше"),
                        onClick = onMoveUp,
                    )
                }
                if (onMoveDown != null) {
                    MenuRow(
                        icon = LenMusIcons.ArrowDown,
                        label = tr("Переместить ниже"),
                        onClick = onMoveDown,
                    )
                }
                if (playlistContextId != null && onRemoveFromPlaylist != null) {
                    MenuRow(
                        icon = LenMusIcons.PlaylistRemove,
                        label = tr("Убрать из «${playlistContextName.orEmpty()}»", "Remove from ${playlistContextName.orEmpty()}"),
                        onClick = onRemoveFromPlaylist,
                        tint = LenMusDanger,
                        iconTint = LenMusDanger,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    track: Track,
    playlists: List<Playlist>,
    trackCount: (Long) -> Int,
    onDismiss: () -> Unit,
    onAdd: (Long) -> Unit,
    onCreate: (String) -> Unit,
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    LenMusSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 20.dp),
        ) {
            Text(
                text = tr("Куда добавить?"),
                style = LenMusType.titleLargeEmphasized,
                color = LenMusText,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp),
            )
            Surface(
                shape = RoundedCornerShape(LenMusRadius.lgIncreased),
                color = LenMusSecondaryContainer,
                contentColor = LenMusOnSecondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Artwork(
                        artworkUri = track.artworkUri, seed = track.id.hashCode(),
                        modifier = Modifier.size(48.dp),
                        corner = LenMusRadius.md,
                        iconSize = 20.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = LenMusType.titleSmallEmphasized,
                            color = LenMusOnSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.displayArtist,
                            style = MaterialTheme.typography.bodySmall,
                            color = LenMusOnSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                playlists.forEach { playlist ->
                    SheetActionTile(
                        onClick = { onAdd(playlist.id) },
                        containerColor = LenMusSurfaceHigh,
                        contentColor = LenMusText,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(LenMusSecondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = LenMusIcons.Playlists,
                                contentDescription = null,
                                tint = LenMusOnSecondaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                style = LenMusType.titleMediumEmphasized,
                                color = LenMusText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = formatCount(trackCount(playlist.id)),
                                style = MaterialTheme.typography.bodySmall,
                                color = LenMusTextSecondary,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = LenMusIcons.Add,
                            contentDescription = tr("Добавить"),
                            tint = LenMusTextSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                SheetActionTile(
                    onClick = { showCreateDialog = true },
                    containerColor = LenMusPrimaryContainer,
                    contentColor = LenMusOnPrimaryContainer,
                ) {
                    Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = LenMusIcons.PlaylistAdd,
                            contentDescription = null,
                            tint = LenMusOnPrimaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = tr("Новый плейлист"),
                        style = LenMusType.titleMediumEmphasized,
                        color = LenMusOnPrimaryContainer,
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        TextInputDialog(
            title = tr("Новый плейлист"),
            initial = "",
            confirmText = tr("Создать"),
            onConfirm = { name ->
                showCreateDialog = false
                onCreate(name)
            },
            onDismiss = { showCreateDialog = false },
        )
    }
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    confirmText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    supportingText: String? = null,
) {
    var text by remember(initial) { mutableStateOf(initial) }
    val confirmInteraction = remember { MutableInteractionSource() }
    val dismissInteraction = remember { MutableInteractionSource() }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.frostOverlay(DialogShape, sheet = true),
        containerColor = Color.Transparent,
        titleContentColor = LenMusText,
        textContentColor = LenMusTextSecondary,
        shape = DialogShape,
        title = {
            Text(
                text = title,
                style = LenMusType.titleLargeEmphasized,
            )
        },
        text = {
            Column {
                LenMusTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = tr("Название"),
                    placeholder = tr("Например, «В дорогу»"),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (supportingText != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.bodySmall,
                        color = LenMusTextSecondary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text.trim()) },
                enabled = text.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LenMusAccent,
                    contentColor = LenMusOnAccent,
                    disabledContainerColor = LenMusSurfaceHigh,
                    disabledContentColor = LenMusTextTertiary,
                ),
                interactionSource = confirmInteraction,
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .pressScale(
                        interactionSource = confirmInteraction,
                        pressedScale = 0.97f,
                        enabled = text.isNotBlank(),
                    ),
            ) {
                Text(text = confirmText, style = LenMusType.labelLargeEmphasized)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                interactionSource = dismissInteraction,
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .pressScale(interactionSource = dismissInteraction, pressedScale = 0.97f),
            ) {
                Text(
                    text = tr("Отмена"),
                    style = LenMusType.labelLargeEmphasized,
                    color = LenMusTextSecondary,
                )
            }
        },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false,
) {
    val confirmInteraction = remember { MutableInteractionSource() }
    val dismissInteraction = remember { MutableInteractionSource() }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.frostOverlay(DialogShape, sheet = true),
        containerColor = Color.Transparent,
        titleContentColor = LenMusText,
        textContentColor = LenMusTextSecondary,
        shape = DialogShape,
        title = {
            Text(
                text = title,
                style = LenMusType.titleLargeEmphasized,
            )
        },
        text = { Text(text = text, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (danger) LenMusDanger else LenMusAccent,
                    contentColor = if (danger) LenMusOnDanger else LenMusOnAccent,
                ),
                interactionSource = confirmInteraction,
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .pressScale(interactionSource = confirmInteraction, pressedScale = 0.97f),
            ) {
                Text(text = confirmText, style = LenMusType.labelLargeEmphasized)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                interactionSource = dismissInteraction,
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .pressScale(interactionSource = dismissInteraction, pressedScale = 0.97f),
            ) {
                Text(
                    text = tr("Отмена"),
                    style = LenMusType.labelLargeEmphasized,
                    color = LenMusTextSecondary,
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SleepTimerSheet(
    timer: SleepTimerState,
    onDismiss: () -> Unit,
    onMinutes: (Int) -> Unit,
    onEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
) {
    val activeMinutes = (timer as? SleepTimerState.Timed)?.totalMinutes
    val presets = listOf(5, 15, 30, 45, 60)
    var customOpen by remember { mutableStateOf(false) }
    var customMinutes by remember { mutableStateOf("") }
    var customError by remember { mutableStateOf(false) }
    val reducedMotion = rememberLenMusMotionReduced()
    val badgeShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    val chevronRotation by animateFloatAsState(
        targetValue = if (customOpen) 90f else 0f,
        animationSpec = if (reducedMotion) {
            snap<Float>()
        } else {
            tween(150, easing = FastOutSlowInEasing)
        },
        label = "sleepCustomChevron",
    )
    val status = when (timer) {
        SleepTimerState.Off -> tr("Таймер выключен")
        is SleepTimerState.Timed -> tr("Осталось ${formatSleepRemaining(timer.remainingMs)}", "${formatSleepRemaining(timer.remainingMs)} remaining")
        SleepTimerState.EndOfTrack -> tr("Плеер остановится в конце текущего трека")
    }

    LenMusSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        
                        .clip(badgeShape)
                        .background(LenMusPrimaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = LenMusIcons.Sleep,
                        contentDescription = null,
                        tint = LenMusOnPrimaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Таймер сна"),
                        style = LenMusType.titleLargeEmphasized,
                        color = LenMusText,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LenMusTextSecondary,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            MenuGroup {
                presets.forEach { minutes ->
                    val selected = activeMinutes == minutes
                    MenuRow(
                        icon = LenMusIcons.Timer,
                        label = tr("Через $minutes минут", "In $minutes minutes"),
                        onClick = { onMinutes(minutes) },
                        tint = if (selected) LenMusOnSecondaryContainer else LenMusText,
                        iconTint = if (selected) LenMusOnSecondaryContainer else LenMusTextSecondary,
                        containerColor = if (selected) LenMusSecondaryContainer else LenMusSurfaceHigh,
                        trailing = if (selected) {
                            {
                                Icon(
                                    imageVector = LenMusIcons.Check,
                                    contentDescription = null,
                                    tint = LenMusAccent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
                val customActive = activeMinutes != null && activeMinutes !in presets
                MenuRow(
                    icon = LenMusIcons.Edit,
                    label = if (customActive) tr("Своё время · $activeMinutes мин", "Custom · $activeMinutes min") else tr("Своё время…"),
                    onClick = {
                        customOpen = !customOpen
                        customError = false
                    },
                    tint = if (customOpen || customActive) LenMusAccent else LenMusText,
                    iconTint = if (customOpen || customActive) LenMusAccent else LenMusTextSecondary,
                    trailing = {
                        Icon(
                            imageVector = LenMusIcons.ChevronRight,
                            contentDescription = if (customOpen) tr("Свернуть") else tr("Указать минуты"),
                            tint = LenMusTextSecondary,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(chevronRotation),
                        )
                    },
                )
                AnimatedVisibility(
                    visible = customOpen,
                    enter = if (reducedMotion) {
                        fadeIn(tween(140, easing = FastOutSlowInEasing))
                    } else {
                        expandVertically(
                            animationSpec = tween(170, easing = FastOutSlowInEasing),
                        ) + fadeIn(tween(140, easing = FastOutSlowInEasing))
                    },
                    exit = if (reducedMotion) {
                        fadeOut(tween(100, easing = FastOutSlowInEasing))
                    } else {
                        shrinkVertically(
                            animationSpec = tween(160, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(100, easing = FastOutSlowInEasing))
                    },
                ) {
                    Column(
                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
                    ) {
                        LenMusTextField(
                            value = customMinutes,
                            onValueChange = { value ->
                                customMinutes = value.filter(Char::isDigit).take(3)
                                customError = false
                            },
                            label = tr("Минуты"),
                            placeholder = tr("От 1 до 240"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = customError,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (customError) {
                            Text(
                                text = tr("Введите целое число от 1 до 240"),
                                style = MaterialTheme.typography.bodySmall,
                                color = LenMusDanger,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        AccentButton(
                            text = tr("Запустить таймер"),
                            onClick = {
                                val minutes = customMinutes.toIntOrNull()
                                if (minutes == null || minutes !in 1..240) {
                                    customError = true
                                } else {
                                    onMinutes(minutes)
                                }
                            },
                            icon = LenMusIcons.Play,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            MenuGroup {
                val endSelected = timer == SleepTimerState.EndOfTrack
                MenuRow(
                    icon = LenMusIcons.Sleep,
                    label = tr("До конца трека"),
                    onClick = onEndOfTrack,
                    tint = if (endSelected) LenMusOnSecondaryContainer else LenMusText,
                    iconTint = if (endSelected) LenMusOnSecondaryContainer else LenMusTextSecondary,
                    containerColor = if (endSelected) LenMusSecondaryContainer else LenMusSurfaceHigh,
                    trailing = if (endSelected) {
                        {
                            Icon(
                                imageVector = LenMusIcons.Check,
                                contentDescription = null,
                                tint = LenMusAccent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        null
                    },
                )
                if (timer != SleepTimerState.Off) {
                    MenuRow(
                        icon = LenMusIcons.Close,
                        label = tr("Выключить таймер"),
                        onClick = onCancel,
                        tint = LenMusDanger,
                        iconTint = LenMusDanger,
                    )
                }
            }
        }
    }
}

fun formatSleepRemaining(remainingMs: Long): String {
    val totalSeconds = ((remainingMs.coerceAtLeast(0L) + 999L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

@Composable
internal fun FrostMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    androidx.compose.material3.DropdownMenu(
        expanded = expanded, onDismissRequest = onDismissRequest,
        modifier = modifier.frostOverlay(shape, sheet = true),
        shape = shape, containerColor = Color.Transparent,
        tonalElevation = 0.dp, shadowElevation = 0.dp, content = content,
    )
}

@Composable
internal fun FrostDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = Modifier.frostOverlay(DialogShape, sheet = true),
        shape = DialogShape, containerColor = Color.Transparent,
        titleContentColor = LenMusText, textContentColor = LenMusTextSecondary,
        title = title, text = text, confirmButton = confirmButton, dismissButton = dismissButton,
    )
}
