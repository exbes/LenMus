package com.lenmus.player.ui.screens

import com.lenmus.player.tr

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import com.lenmus.player.ui.theme.dockInset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lenmus.player.data.MixKind
import com.lenmus.player.data.db.Track
import com.lenmus.player.playback.PlaybackUiState
import com.lenmus.player.ui.LibraryUiState
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.ScanUiState
import com.lenmus.player.ui.components.AccentButton
import com.lenmus.player.ui.components.Artwork
import com.lenmus.player.ui.components.EmptyState
import com.lenmus.player.ui.components.MixCard
import com.lenmus.player.ui.components.SectionTitle
import com.lenmus.player.ui.components.TrackRow
import com.lenmus.player.ui.components.formatCount
import com.lenmus.player.ui.components.formatListeningTime
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusEasing
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced
import com.lenmus.player.ui.theme.revealOnEnter
import com.lenmus.player.ui.theme.LenMusOnAccent
import com.lenmus.player.ui.theme.LenMusOnPrimaryContainer
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.pressMorph
import com.lenmus.player.ui.theme.pressScale

@Composable
fun HomeScreen(
    viewModel: LenMusViewModel,
    library: LibraryUiState,
    playback: PlaybackUiState,
    scanState: ScanUiState,
    onOpenMix: (MixKind) -> Unit,
    onTrackMenu: (Track, Long?) -> Unit,
) {
    val continueTrack = library.lastTrackId?.let { library.allTracksById[it] }
    val recentTracks = remember(library.tracks) { library.tracks
        .filter { it.lastPlayedAt != null }
        .sortedByDescending { it.lastPlayedAt }
        .take(10) }
    val recentlyAdded = library.mixes[MixKind.RECENTLY_ADDED].orEmpty().take(4)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Transparent),
        contentPadding = PaddingValues(bottom = 20.dp + dockInset),
    ) {
        if (library.tracks.isEmpty()) {
            item(key = "empty") {
                when {
                    scanState.scanning -> ScanningState()

                    else -> EmptyState(
                        icon = LenMusIcons.MusicNote,
                        title = tr("Музыка не найдена"),
                        message = scanState.error
                            ?: tr("Добавьте MP3, FLAC или WAV в память телефона и обновите библиотеку. Также проверьте, что доступ к аудиофайлам разрешён.", "Add MP3, FLAC or WAV files, check audio permissions and refresh your library."),
                        actionText = tr("Обновить"),
                        onAction = { viewModel.scanLibrary(notify = true) },
                    )
                }
            }
            return@LazyColumn
        }

        if (playback.currentId == null) item(key = "hero") {
            Box(Modifier.fillMaxWidth().revealOnEnter()) {
                if (continueTrack != null) {
                    ContinueCard(
                        track = continueTrack,
                        playing = false,
                        progress = 0f,
                        onClick = { viewModel.continuePlayback(continueTrack) },
                        onPlayPause = { viewModel.continuePlayback(continueTrack) },
                    )
                } else {
                    WelcomeBlock(
                        trackCount = library.tracks.size,
                        albumCount = library.albums.size,
                        onPlayAll = {
                            val first = library.tracks.firstOrNull()
                            if (first != null) viewModel.playTrack(first, library.tracks)
                        },
                    )
                }
            }
        }

        if (recentTracks.isNotEmpty()) {
            item(key = "recent_title") {
                SectionTitle(
                    title = tr("Недавно играли"),
                    modifier = Modifier.padding(top = 12.dp).revealOnEnter(delayMillis = 40),
                )
            }
            item(key = "recent_row") {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().revealOnEnter(delayMillis = 80),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(recentTracks, key = { it.id }) { track ->
                        RecentCover(
                            track = track,
                            isCurrent = playback.currentId == track.id,
                            isPlaying = playback.isPlaying && playback.currentId == track.id,
                            onClick = { viewModel.playTrack(track, recentTracks) },
                        )
                    }
                }
            }
        }

        if (recentlyAdded.isNotEmpty()) {
            item(key = "added_title") {
                SectionTitle(
                    title = tr("Недавно добавленные"),
                    actionText = tr("Все"),
                    onAction = { onOpenMix(MixKind.RECENTLY_ADDED) },
                    modifier = Modifier.padding(top = 12.dp).revealOnEnter(delayMillis = 60),
                )
            }
            itemsIndexed(recentlyAdded, key = { _, track -> "added-${track.id}" }) { _, track ->
                TrackRow(
                    track = track,
                    isCurrent = playback.currentId == track.id,
                    isPlaying = playback.isPlaying,
                    onClick = { viewModel.playTrack(track, recentlyAdded) },
                    onMenu = { onTrackMenu(track, null) },
                )
            }
        }

    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ContinueCard(
    track: Track,
    playing: Boolean,
    progress: Float,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
) {
    val cardInteraction = remember { MutableInteractionSource() }
    val playInteraction = remember { MutableInteractionSource() }
    val reduced = rememberLenMusMotionReduced()
    Surface(
        onClick = onClick,
        interactionSource = cardInteraction,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 8.dp)
            .pressMorph(
                interactionSource = cardInteraction,
                restCorner = LenMusRadius.xl,
                pressedCorner = LenMusRadius.lgIncreased,
                pressedScale = 0.98f,
            ),
        shape = RoundedCornerShape(LenMusRadius.xl),
        color = LenMusPrimaryContainer,
        contentColor = LenMusOnPrimaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 16.dp),
        ) {
            Text(
                text = tr("Продолжить"),
                style = LenMusType.labelLargeEmphasized,
                color = LenMusOnPrimaryContainer,
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Artwork(
                    artworkUri = track.artworkUri, seed = track.id.hashCode(),
                    modifier = Modifier.size(72.dp),
                    corner = LenMusRadius.lg,
                    iconSize = 28.dp,
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = LenMusType.titleLargeEmphasized,
                        color = LenMusOnPrimaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = track.displayArtist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LenMusOnPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LinearWavyProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.weight(1f),
                    color = LenMusAccent,
                    trackColor = LenMusOnPrimaryContainer.copy(alpha = 0.24f),
                )
                Spacer(Modifier.width(16.dp))
                Surface(
                    onClick = onPlayPause,
                    interactionSource = playInteraction,
                    modifier = Modifier
                        .size(56.dp)
                        .pressMorph(
                            interactionSource = playInteraction,
                            restCorner = 28.dp,
                            pressedCorner = 18.dp,
                            pressedScale = 0.97f,
                        ),
                    shape = CircleShape,
                    color = LenMusAccent,
                    contentColor = LenMusOnAccent,
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = playing,
                            transitionSpec = {
                                if (reduced) {
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else {
                                    (fadeIn(tween(150, easing = LenMusEasing)) +
                                        scaleIn(tween(150, easing = LenMusEasing), initialScale = 0.9f)) togetherWith
                                        (fadeOut(tween(120, easing = LenMusEasing)) +
                                            scaleOut(tween(150, easing = LenMusEasing), targetScale = 0.9f))
                                }
                            },
                            contentAlignment = Alignment.Center,
                            label = "homePlayPause",
                        ) { isPlaying ->
                            Icon(
                                imageVector = if (isPlaying) LenMusIcons.Pause else LenMusIcons.Play,
                                contentDescription = if (isPlaying) tr("Пауза") else tr("Продолжить"),
                                tint = LenMusOnAccent,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * First-run hero shown when the library has tracks but no "continue" track yet: a tilted
 * [MaterialShapes.Cookie9Sided] seat in [LenMusPrimaryContainer] behind the waveform glyph, an
 * emphasized title and the single accent action.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WelcomeBlock(
    trackCount: Int,
    albumCount: Int,
    onPlayAll: () -> Unit,
) {
    val seatShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 8.dp),
        shape = RoundedCornerShape(LenMusRadius.xl),
        color = LenMusBgElevated,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(seatShape)
                        .background(LenMusPrimaryContainer),
                )
                Icon(
                    imageVector = LenMusIcons.Waveform,
                    contentDescription = null,
                    tint = LenMusOnPrimaryContainer,
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = tr("Музыка на устройстве"),
                style = LenMusType.titleLargeEmphasized,
                color = LenMusText,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatCount(trackCount)} · ${formatAlbumCount(albumCount)}",
                style = MaterialTheme.typography.bodyMedium,
                color = LenMusTextSecondary,
            )
            Spacer(Modifier.height(20.dp))
            AccentButton(
                text = tr("Слушать всё"),
                onClick = onPlayAll,
                icon = LenMusIcons.Play,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Listening statistics as three equal tonal tiles: two quiet [LenMusBgElevated] tiles and one
 * highlighted [LenMusSecondaryContainer] tile for the listening time. Values stay in
 * [LenMusType.numeralSmall] so digits never jump; tiles stretch to the same height.
 */
@Composable
private fun StatsBlock(
    tracks: Int,
    albums: Int,
    listening: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 8.dp)
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatTile(
            value = tracks.toString(),
            label = tr("треков"),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        StatTile(
            value = albums.toString(),
            label = tr("альбомов"),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        StatTile(
            value = listening,
            label = tr("прослушано"),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            highlighted = true,
        )
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val container = if (highlighted) LenMusSecondaryContainer else LenMusBgElevated
    val content = if (highlighted) LenMusOnSecondaryContainer else LenMusText
    val labelColor = if (highlighted) LenMusOnSecondaryContainer else LenMusTextSecondary
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(LenMusRadius.xl),
        color = container,
        contentColor = content,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = value,
                style = LenMusType.numeralSmall,
                color = content,
                maxLines = 2,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun MixGrid(
    library: LibraryUiState,
    onOpenMix: (MixKind) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MixRow(
            leftKind = MixKind.FAVORITES,
            rightKind = MixKind.MOST_PLAYED,
            library = library,
            onOpenMix = onOpenMix,
        )
        MixRow(
            leftKind = MixKind.FORGOTTEN,
            rightKind = MixKind.RECENTLY_ADDED,
            library = library,
            onOpenMix = onOpenMix,
        )
    }
}

@Composable
private fun MixRow(
    leftKind: MixKind,
    rightKind: MixKind,
    library: LibraryUiState,
    onOpenMix: (MixKind) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MixCard(
            kind = leftKind,
            count = library.mixes[leftKind].orEmpty().size,
            onClick = { onOpenMix(leftKind) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        MixCard(
            kind = rightKind,
            count = library.mixes[rightKind].orEmpty().size,
            onClick = { onOpenMix(rightKind) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

/**
 * Recently played cover: 132dp artwork, emphasized title, quiet artist line and a press scale
 * that honours reduced motion; the current track carries a small equalizer glyph.
 */
@Composable
private fun RecentCover(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .width(132.dp)
            .pressScale(interactionSource = interaction, pressedScale = 0.97f)
            .clip(RoundedCornerShape(LenMusRadius.lg))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
    ) {
        Artwork(
            artworkUri = track.artworkUri, seed = track.id.hashCode(),
            modifier = Modifier.size(132.dp),
            corner = LenMusRadius.lg,
            iconSize = 40.dp,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isCurrent) {
                Icon(
                    imageVector = LenMusIcons.Equalizer,
                    contentDescription = if (isPlaying) tr("Играет") else tr("На паузе"),
                    tint = LenMusAccent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = track.title,
                style = LenMusType.titleSmallEmphasized,
                color = LenMusText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = track.displayArtist,
            style = MaterialTheme.typography.bodySmall,
            color = LenMusTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * First-scan state: the Material 3 Expressive contained loading indicator on a round
 * [LenMusPrimaryContainer] seat, an emphasized title and supporting copy.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScanningState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 80.dp, start = 32.dp, end = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ContainedLoadingIndicator(
            containerColor = LenMusPrimaryContainer,
            indicatorColor = LenMusOnPrimaryContainer,
            containerShape = CircleShape,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = tr("Сканируем музыку…"),
            style = LenMusType.titleMediumEmphasized,
            color = LenMusText,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = tr("Ищем MP3, FLAC и WAV в памяти телефона"),
            style = MaterialTheme.typography.bodyMedium,
            color = LenMusTextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

private fun formatAlbumCount(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> tr("$count альбомов", "$count albums")
        mod10 == 1 -> tr("$count альбом", "$count album")
        mod10 in 2..4 -> tr("$count альбома", "$count albums")
        else -> tr("$count альбомов", "$count albums")
    }
}
