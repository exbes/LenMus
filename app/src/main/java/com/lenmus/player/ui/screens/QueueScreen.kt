@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.lenmus.player.ui.screens

import com.lenmus.player.ui.components.FrostMenu
import com.lenmus.player.tr

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lenmus.player.ui.theme.frostPage
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lenmus.player.data.db.Track
import com.lenmus.player.playback.PlaybackUiState
import com.lenmus.player.playback.QueueEntry
import com.lenmus.player.ui.LibraryUiState
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.components.Artwork
import com.lenmus.player.ui.components.EmptyState
import com.lenmus.player.ui.components.formatCount
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusDanger
import com.lenmus.player.ui.theme.LenMusEasing
import com.lenmus.player.ui.theme.LenMusMicroMs
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusSurfaceHigh
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusTextTertiary
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.pressScale
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced
import com.lenmus.player.ui.theme.rememberLenMusMotionSpecs

@Composable
fun QueueScreen(
    viewModel: LenMusViewModel,
    library: LibraryUiState,
    playback: PlaybackUiState,
    onBack: () -> Unit,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    // Stable per-entry keys keep LazyColumn item identity across moves, including duplicates.
    val queueKeys = remember(playback.queue) {
        val seen = HashMap<Long, Int>()
        playback.queue.map { entry ->
            val occurrence = seen.getOrDefault(entry.id, 0)
            seen[entry.id] = occurrence + 1
            "${entry.id}#$occurrence"
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostPage()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = LenMusIcons.Back,
                    contentDescription = tr("Назад"),
                    tint = LenMusText,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = tr("Очередь"),
                    style = LenMusType.headlineSmallEmphasized,
                    color = LenMusText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (playback.queue.isNotEmpty()) {
                    Text(
                        text = formatCount(playback.queue.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LenMusTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (playback.queue.size > 1) {
                QueueShuffleButton(
                    active = playback.shuffle,
                    onClick = viewModel::toggleShuffle,
                )
            }
        }

        if (playback.queue.isEmpty()) {
            EmptyState(
                icon = LenMusIcons.Queue,
                title = tr("Очередь пуста"),
                message = tr("Включите трек из библиотеки — очередь соберётся из него и следующих треков."),
                actionText = tr("Назад"),
                onAction = onBack,
                modifier = Modifier.padding(top = 64.dp),
            )
            return@Column
        }

        if (playback.shuffle) {
            Text(
                text = tr("Порядок воспроизведения перемешан."),
                style = MaterialTheme.typography.bodySmall,
                color = LenMusTextSecondary,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 6.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(
                items = playback.queue,
                key = { index, _ -> queueKeys[index] },
            ) { index, entry ->
                val track = library.allTracksById[entry.id]
                QueueRow(
                    index = index,
                    entry = entry,
                    track = track,
                    isCurrent = index == playback.currentIndex,
                    isPast = index < playback.currentIndex,
                    isNext = index == playback.currentIndex + 1,
                    isLast = index == playback.queue.lastIndex,
                    onClick = { viewModel.jumpToQueueItem(index) },
                    onPlayNext = { viewModel.moveQueueItemAfterCurrent(index) },
                    onMoveUp = { viewModel.moveQueueItem(index, index - 1) },
                    onMoveDown = { viewModel.moveQueueItem(index, index + 1) },
                    onRemove = { viewModel.removeQueueItem(index) },
                    modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun QueueShuffleButton(
    active: Boolean,
    onClick: () -> Unit,
) {
    val motion = rememberLenMusMotionSpecs<Color>()
    val container by animateColorAsState(
        targetValue = if (active) LenMusSecondaryContainer else LenMusSurfaceHigh,
        animationSpec = motion.fastEffects,
        label = "queueShuffleContainer",
    )
    val content by animateColorAsState(
        targetValue = if (active) LenMusOnSecondaryContainer else LenMusTextSecondary,
        animationSpec = motion.fastEffects,
        label = "queueShuffleContent",
    )

    FilledTonalIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        modifier = Modifier.size(48.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = container,
            contentColor = content,
        ),
    ) {
        Icon(
            imageVector = LenMusIcons.Shuffle,
            contentDescription = if (active) tr("Выключить перемешивание") else tr("Перемешивать"),
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun QueueRow(
    index: Int,
    entry: QueueEntry,
    track: Track?,
    isCurrent: Boolean,
    isPast: Boolean,
    isNext: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val reducedMotion = rememberLenMusMotionReduced()
    val colorSpec = if (reducedMotion) snap<Color>() else tween(LenMusMicroMs, easing = LenMusEasing)
    val title = track?.title ?: entry.title.ifBlank { tr("Трек ${index + 1}", "Song ${index + 1}") }
    val artist = track?.displayArtist ?: entry.artist.orEmpty()
    val artwork = track?.artworkUri ?: entry.artworkUri
    val containerColor by animateColorAsState(
        targetValue = if (isCurrent) LenMusSecondaryContainer else LenMusBgElevated,
        animationSpec = colorSpec,
        label = "queueRowContainer",
    )
    val titleColor by animateColorAsState(
        targetValue = if (isCurrent) LenMusOnSecondaryContainer else LenMusText,
        animationSpec = colorSpec,
        label = "queueRowTitle",
    )
    val secondaryColor by animateColorAsState(
        targetValue = if (isCurrent) LenMusOnSecondaryContainer else LenMusTextSecondary,
        animationSpec = colorSpec,
        label = "queueRowSecondary",
    )

    Surface(
        onClick = onClick,
        enabled = !isCurrent,
        interactionSource = interaction,
        shape = RoundedCornerShape(LenMusRadius.lgIncreased),
        color = containerColor,
        modifier = Modifier
            .then(modifier)
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .pressScale(
                interactionSource = interaction,
                pressedScale = 0.98f,
                enabled = !isCurrent,
            ),
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(28.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isCurrent) {
                    Icon(
                        imageVector = LenMusIcons.Equalizer,
                        contentDescription = tr("Сейчас играет"),
                        tint = LenMusOnSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        text = (index + 1).toString(),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = LenMusTextTertiary,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Artwork(
                artworkUri = artwork,
                modifier = Modifier.size(48.dp),
                corner = LenMusRadius.md,
                iconSize = 20.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = if (isCurrent) {
                        LenMusType.titleMediumEmphasized
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (artist.isNotBlank()) {
                    Text(
                        text = artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isCurrent) {
                Text(
                    text = tr("сейчас"),
                    style = MaterialTheme.typography.labelMedium,
                    color = LenMusOnSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            } else {
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = LenMusIcons.More,
                            contentDescription = tr("Действия с треком в очереди"),
                            tint = LenMusTextSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    FrostMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        shape = RoundedCornerShape(LenMusRadius.lg),
                    ) {
                        if (!isNext) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = tr("Играть следующим"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LenMusText,
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onPlayNext()
                                },
                            )
                        }
                        if (!isPast && !isNext) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = tr("Переместить выше"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LenMusText,
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onMoveUp()
                                },
                            )
                        }
                        if (!isPast && !isLast) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = tr("Переместить ниже"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LenMusText,
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onMoveDown()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = tr("Убрать из очереди"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LenMusDanger,
                                )
                            },
                            onClick = {
                                menuOpen = false
                                onRemove()
                            },
                        )
                    }
                }
            }
        }
    }
}
