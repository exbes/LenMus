@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.lenmus.player.ui.screens

import com.lenmus.player.tr

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lenmus.player.ui.theme.frostPage
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lenmus.player.data.db.Track
import com.lenmus.player.playback.PlaybackUiState
import com.lenmus.player.ui.LibraryUiState
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.components.Artwork
import com.lenmus.player.ui.components.EmptyState
import com.lenmus.player.ui.components.SectionTitle
import com.lenmus.player.ui.components.TrackRow
import com.lenmus.player.ui.components.formatCount
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusOnPrimaryContainer
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSurface
import com.lenmus.player.ui.theme.LenMusSurfaceHigh
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusTextTertiary
import com.lenmus.player.ui.theme.LenMusEasing
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.pressScale
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced
import com.lenmus.player.ui.theme.revealOnEnter
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    viewModel: LenMusViewModel,
    library: LibraryUiState,
    playback: PlaybackUiState,
    onBack: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
    onTrackMenu: (Track, Long?) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val reducedMotion = rememberLenMusMotionReduced()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        delay(180)
        focusRequester.requestFocus()
        keyboard?.show()
    }

    val trimmedQuery = query.trim()
    var showAllTracks by rememberSaveable(trimmedQuery) { mutableStateOf(false) }
    val trackResults = remember(trimmedQuery, library.tracks) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            library.tracks.filter { track ->
                track.title.contains(trimmedQuery, ignoreCase = true) ||
                    track.displayArtist.contains(trimmedQuery, ignoreCase = true) ||
                    track.displayAlbum.contains(trimmedQuery, ignoreCase = true) ||
                    track.displayAlbumArtist.contains(trimmedQuery, ignoreCase = true) ||
                    track.genre.orEmpty().contains(trimmedQuery, ignoreCase = true) ||
                    track.fileName.contains(trimmedQuery, ignoreCase = true)
            }
        }
    }
    val albumResults = remember(trimmedQuery, library.albums) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            library.albums.filter { album ->
                album.title.contains(trimmedQuery, ignoreCase = true) ||
                    album.artist.contains(trimmedQuery, ignoreCase = true)
            }
        }
    }
    val artistResults = remember(trimmedQuery, library.artists) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            library.artists.filter { artist -> artist.name.contains(trimmedQuery, ignoreCase = true) }
        }
    }
    val folderResults = remember(trimmedQuery, library.tracks) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            library.tracks
                .map { it.folderPath }
                .filter { it.isNotBlank() && it.contains(trimmedQuery, ignoreCase = true) }
                .distinct()
                .take(10)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostPage()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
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
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .focusRequester(focusRequester),
                singleLine = true,
                shape = CircleShape,
                textStyle = MaterialTheme.typography.bodyLarge,
                placeholder = {
                    Text(
                        text = tr("Трек, исполнитель, альбом…"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = LenMusTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = LenMusIcons.Search,
                        contentDescription = null,
                        tint = LenMusTextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = LenMusIcons.Close,
                                contentDescription = tr("Очистить"),
                                tint = LenMusTextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                } else {
                    null
                },
                colors = TextFieldDefaults.colors(
                    focusedTextColor = LenMusText,
                    unfocusedTextColor = LenMusText,
                    focusedContainerColor = LenMusSurfaceHigh,
                    unfocusedContainerColor = LenMusSurfaceHigh,
                    disabledContainerColor = LenMusSurfaceHigh,
                    cursorColor = LenMusAccent,
                    // Filled field: the indicator paints in the container colour so the pill reads
                    // as one clean tonal surface with no underline.
                    focusedIndicatorColor = LenMusSurfaceHigh,
                    unfocusedIndicatorColor = LenMusSurfaceHigh,
                    disabledIndicatorColor = LenMusSurfaceHigh,
                    focusedLeadingIconColor = LenMusTextSecondary,
                    unfocusedLeadingIconColor = LenMusTextSecondary,
                    focusedTrailingIconColor = LenMusTextSecondary,
                    unfocusedTrailingIconColor = LenMusTextSecondary,
                    focusedPlaceholderColor = LenMusTextSecondary,
                    unfocusedPlaceholderColor = LenMusTextSecondary,
                ),
            )
        }

        val hasResults = trackResults.isNotEmpty() || albumResults.isNotEmpty() ||
            artistResults.isNotEmpty() || folderResults.isNotEmpty()
        val contentState = when {
            trimmedQuery.isEmpty() -> 0
            !hasResults -> 1
            else -> 2
        }

        Box(modifier = Modifier.weight(1f)) {
            AnimatedContent(
                targetState = contentState,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    fadeIn(tween(if (reducedMotion) 120 else 180, easing = LenMusEasing)) togetherWith
                        fadeOut(tween(if (reducedMotion) 80 else 120, easing = LenMusEasing))
                },
                label = "searchContent",
            ) { state ->
                when (state) {
                    0 -> SearchPrompt()

                    1 -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            icon = LenMusIcons.Search,
                            title = tr("Ничего не найдено"),
                            message = tr("Попробуйте изменить запрос или обновить библиотеку в настройках."),
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
                    ) {
                    if (trackResults.isNotEmpty()) {
                        item(key = "tracks_title") {
                            SectionTitle(title = tr("Треки · ${trackResults.size}", "Songs · ${trackResults.size}"))
                        }
                        val visibleTracks = if (showAllTracks) trackResults else trackResults.take(40)
                        items(visibleTracks, key = { "track-${it.id}" }) { track ->
                            TrackRow(
                                track = track,
                                isCurrent = playback.currentId == track.id,
                                isPlaying = playback.isPlaying,
                                onClick = { viewModel.playTrack(track, trackResults) },
                                onMenu = { onTrackMenu(track, null) },
                                modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                            )
                        }
                        if (!showAllTracks && trackResults.size > 40) {
                            item(key = "show_all_tracks") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FilledTonalButton(
                                        onClick = { showAllTracks = true },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        shape = CircleShape,
                                    ) {
                                        Text(
                                            text = tr("Показать все ${trackResults.size}", "Show all ${trackResults.size}"),
                                            style = LenMusType.labelLargeEmphasized,
                                            maxLines = 1,
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = LenMusIcons.ChevronDown,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (albumResults.isNotEmpty()) {
                        item(key = "albums_title") {
                            SectionTitle(tr("Альбомы"), modifier = Modifier.padding(top = 8.dp))
                        }
                        items(albumResults.take(10), key = { "album-${it.title}" }) { album ->
                            SearchResultRow(
                                title = album.title,
                                meta = "${album.artist} · ${formatCount(album.tracks.size)}",
                                onClick = { onOpenAlbum(album.title) },
                                leading = {
                                    Artwork(
                                        artworkUri = album.artworkTrack?.artworkUri, seed = album.artworkTrack?.id.hashCode(),
                                        modifier = Modifier.size(48.dp),
                                        corner = LenMusRadius.md,
                                        iconSize = 20.dp,
                                    )
                                },
                                modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                            )
                        }
                    }
                    if (artistResults.isNotEmpty()) {
                        item(key = "artists_title") {
                            SectionTitle(tr("Исполнители"), modifier = Modifier.padding(top = 8.dp))
                        }
                        items(artistResults.take(10), key = { "artist-${it.name}" }) { artist ->
                            SearchResultRow(
                                title = artist.name,
                                meta = tr("Альбомов: ${artist.albumsCount} · ${formatCount(artist.tracks.size)}", "Albums: ${artist.albumsCount} · ${formatCount(artist.tracks.size)}"),
                                onClick = { onOpenArtist(artist.name) },
                                leading = {
                                    Artwork(
                                        artworkUri = artist.artworkTrack?.artworkUri, seed = artist.artworkTrack?.id.hashCode(),
                                        modifier = Modifier.size(48.dp),
                                        corner = LenMusRadius.xl,
                                        iconSize = 20.dp,
                                    )
                                },
                                modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                            )
                        }
                    }
                    if (folderResults.isNotEmpty()) {
                        item(key = "folders_title") {
                            SectionTitle(tr("Папки"), modifier = Modifier.padding(top = 8.dp))
                        }
                        items(folderResults, key = { "folder-$it" }) { folder ->
                            SearchResultRow(
                                title = folder,
                                meta = null,
                                onClick = { onOpenFolder(folder) },
                                leading = {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(LenMusRadius.md))
                                            .background(LenMusSurfaceHigh),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = LenMusIcons.FolderOpen,
                                            contentDescription = null,
                                            tint = LenMusTextSecondary,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                },
                                modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchPrompt() {
    val heroShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .revealOnEnter()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(heroShape)
                .background(LenMusPrimaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = LenMusIcons.Search,
                contentDescription = null,
                tint = LenMusOnPrimaryContainer,
                modifier = Modifier.size(40.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = tr("Найдите трек, альбом, исполнителя или папку"),
            style = LenMusType.titleLargeEmphasized,
            color = LenMusText,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SearchResultRow(
    title: String,
    meta: String?,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(LenMusRadius.lgIncreased),
        color = LenMusBgElevated,
        modifier = Modifier
            .then(modifier)
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .heightIn(min = 64.dp)
            .pressScale(interactionSource = interaction, pressedScale = 0.98f),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = LenMusText,
                    maxLines = if (meta == null) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (meta != null) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = LenMusTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = LenMusIcons.ChevronRight,
                contentDescription = null,
                tint = LenMusTextTertiary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
