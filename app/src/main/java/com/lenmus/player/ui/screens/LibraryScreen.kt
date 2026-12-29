@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.lenmus.player.ui.screens

import com.lenmus.player.ui.components.FrostMenu
import com.lenmus.player.tr

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.lenmus.player.ui.theme.dockInset
import androidx.compose.ui.Modifier
import com.lenmus.player.ui.theme.frostOverlay
import com.lenmus.player.ui.theme.glassEnabled
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lenmus.player.data.AlbumGroup
import com.lenmus.player.data.ArtistGroup
import com.lenmus.player.data.LibrarySort
import com.lenmus.player.data.db.Track
import com.lenmus.player.playback.PlaybackUiState
import com.lenmus.player.ui.LibraryUiState
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.ScanUiState
import com.lenmus.player.ui.components.Artwork
import com.lenmus.player.ui.components.EmptyState
import com.lenmus.player.ui.components.TrackRow
import com.lenmus.player.ui.components.formatCount
import com.lenmus.player.ui.components.MainTab
import com.lenmus.player.data.AppearanceSettings
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusMotion
import com.lenmus.player.ui.theme.LenMusOnPrimaryContainer
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusSurface
import com.lenmus.player.ui.theme.LenMusSurfaceHigh
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.pressMorph
import com.lenmus.player.ui.theme.pressScale
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced

@Composable
fun LibraryScreen(
    section: MainTab,
    appearance: AppearanceSettings,
    onOpenGenre: (String) -> Unit,
    viewModel: LenMusViewModel,
    library: LibraryUiState,
    playback: PlaybackUiState,
    scanState: ScanUiState,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onTrackMenu: (Track, Long?) -> Unit,
) {
    val chooseFiles = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments(),
        viewModel::addDocuments,
    )
    val addFiles = { chooseFiles.launch(arrayOf("audio/*", "video/*")) }
    var sortExpanded by remember { mutableStateOf(false) }
    val reducedMotion = rememberLenMusMotionReduced()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Transparent),
    ) {
        if (library.tracks.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                if (scanState.scanning) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ContainedLoadingIndicator(
                            containerColor = LenMusPrimaryContainer,
                            indicatorColor = LenMusOnPrimaryContainer,
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = tr("Сканируем музыку…"),
                            style = LenMusType.titleMediumEmphasized,
                            color = LenMusText,
                        )
                    }
                } else {
                    EmptyState(
                        icon = LenMusIcons.MusicNote,
                        title = tr("Библиотека пуста"),
                        message = scanState.error
                            ?: tr("Добавьте MP3, FLAC или WAV в память телефона и нажмите «Обновить»."),
                        actionText = tr("Добавить файлы"),
                        onAction = addFiles,
                    )
                }
            }
            return@Column
        }

        when (section) {
            MainTab.LIBRARY -> TracksSection(
                    appearance = appearance,
                    addFiles = addFiles,
                    viewModel = viewModel,
                    library = library,
                    playback = playback,
                    sortExpanded = sortExpanded,
                    onSortExpandedChange = { sortExpanded = it },
                    onTrackMenu = onTrackMenu,
                )

            MainTab.ALBUMS -> AlbumsGrid(albums = library.albums, onOpenAlbum = onOpenAlbum)
            MainTab.ARTISTS -> ArtistsList(artists = library.artists, onOpenArtist = onOpenArtist)
            else -> {
                val genres = remember(library.tracks) {
                    library.tracks.groupBy { it.genreName() }.entries.sortedBy { it.key.lowercase() }
                }
                LazyColumn(contentPadding = PaddingValues(bottom = 20.dp + dockInset)) {
                    items(genres, key = { it.key }) { (genre, songs) ->
                        Surface(
                            onClick = { onOpenGenre(genre) },
                            color = LenMusBg,
                            modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Artwork(songs.first(), Modifier.size(54.dp))
                                Text(genre, Modifier.weight(1f).padding(horizontal = 14.dp), color = LenMusText,
                                    style = LenMusType.titleMediumEmphasized)
                                Text(formatCount(songs.size), color = LenMusTextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun Track.genreName() = genre?.trim()?.ifBlank { null } ?: tr("Без жанра")

@Composable
private fun TracksSection(
    addFiles: () -> Unit,
    appearance: AppearanceSettings,
    viewModel: LenMusViewModel,
    library: LibraryUiState,
    playback: PlaybackUiState,
    sortExpanded: Boolean,
    onSortExpandedChange: (Boolean) -> Unit,
    onTrackMenu: (Track, Long?) -> Unit,
) {
    val songs = dev.chrisbanes.haze.rememberHazeState()
    val reducedMotion = rememberLenMusMotionReduced()
    Box(modifier = Modifier.fillMaxSize()) {
        val grouped = remember(library.tracks, library.sort, appearance.showLetters) {
            if (appearance.showLetters && library.sort == LibrarySort.TITLE) library.tracks.groupBy { alphabetKey(it.title) } else emptyMap()
        }
        LazyColumn(
            modifier = if (glassEnabled) Modifier.fillMaxSize().hazeSource(songs) else Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 66.dp, bottom = 20.dp + dockInset),
        ) {
            if (appearance.showLetters && library.sort == LibrarySort.TITLE) {
                grouped.forEach { (letter, tracks) ->
                    item(key = "letter-$letter") {
                        Text(letter, style = LenMusType.titleSmallEmphasized,
                            color = LenMusTextSecondary,
                            modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 2.dp))
                    }
                    items(tracks, key = { it.id }) { track ->
                        TrackRow(
                            track = track,
                            isCurrent = playback.currentId == track.id,
                            isPlaying = playback.isPlaying,
                            onClick = { viewModel.playTrack(track, library.tracks) },
                            onToggleFavorite = if (appearance.showHearts) ({ viewModel.toggleFavorite(track.id) }) else null,
                            songStyle = true, hasLyrics = track.id in library.lyricsIds,
                            onMenu = { onTrackMenu(track, null) },
                            modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                        )
                    }
                }
            } else {
                items(library.tracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = playback.currentId == track.id,
                        isPlaying = playback.isPlaying,
                        onClick = { viewModel.playTrack(track, library.tracks) },
                        onToggleFavorite = if (appearance.showHearts) ({ viewModel.toggleFavorite(track.id) }) else null,
                        songStyle = true, hasLyrics = track.id in library.lyricsIds,
                        onMenu = { onTrackMenu(track, null) },
                        modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 5.dp)
                .frostOverlay(RoundedCornerShape(18.dp), scene = songs)
                .padding(horizontal = 6.dp, vertical = 1.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.TextButton(onClick = addFiles, modifier = Modifier.weight(1f, fill = false)) {
                Icon(LenMusIcons.Add, null, tint = LenMusTextSecondary)
                Spacer(Modifier.width(6.dp))
                Text(tr("Добавить"), color = LenMusTextSecondary, maxLines = 1)
            }
            Spacer(Modifier.weight(.1f))
            androidx.compose.material3.IconButton(
                onClick = { viewModel.playAll(library.tracks, shuffle = true) },
                enabled = library.tracks.isNotEmpty(),
                modifier = Modifier.size(48.dp),
            ) {
                Icon(LenMusIcons.Shuffle, tr("Перемешать все треки"), tint = LenMusTextSecondary)
            }
            Box {
                val sortInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onSortExpandedChange(true) },
                    shape = CircleShape,
                    color = Color.Transparent,
                    contentColor = LenMusText,
                    interactionSource = sortInteraction,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pressMorph(
                            interactionSource = sortInteraction,
                            restCorner = 24.dp,
                            pressedCorner = 16.dp,
                            pressedScale = 0.97f,
                        ),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = LenMusIcons.Sort,
                            contentDescription = tr("Сортировка: ${library.sort.label}", "Sort: ${library.sort.label}"),
                            tint = LenMusAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(LenMusIcons.ChevronDown, null, tint = LenMusTextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
                FrostMenu(
                    expanded = sortExpanded,
                    onDismissRequest = { onSortExpandedChange(false) },
                    shape = RoundedCornerShape(LenMusRadius.lg),
                ) {
                    LibrarySort.entries.forEach { sort ->
                        val selected = sort == library.sort
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = sort.label,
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
                                onSortExpandedChange(false)
                                viewModel.setLibrarySort(sort)
                            },
                            modifier = if (selected) {
                                Modifier.background(
                                    color = LenMusSecondaryContainer,
                                    shape = RoundedCornerShape(LenMusRadius.sm),
                                )
                            } else {
                                Modifier
                            },
                        )
                    }
                }
            }
        }

    }
}

private fun alphabetKey(title: String): String {
    val first = title.trim().firstOrNull() ?: return "#"
    val upper = first.uppercaseChar()
    return if (upper.isLetter()) upper.toString() else "#"
}

@Composable
private fun AlbumsGrid(
    albums: List<AlbumGroup>,
    onOpenAlbum: (String) -> Unit,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 20.dp + dockInset),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(albums, key = { it.title }) { album ->
            val interaction = remember { MutableInteractionSource() }
            Surface(
                onClick = { onOpenAlbum(album.title) },
                shape = RoundedCornerShape(LenMusRadius.lgIncreased),
                color = LenMusBgElevated,
                contentColor = LenMusText,
                interactionSource = interaction,
                modifier = Modifier
                    .then(if (reducedMotion) Modifier else Modifier.animateItem())
                    .fillMaxWidth()
                    .pressMorph(
                        interactionSource = interaction,
                        restCorner = LenMusRadius.lgIncreased,
                        pressedCorner = LenMusRadius.md,
                        pressedScale = 0.97f,
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                ) {
                    Artwork(
                        artworkUri = album.artworkTrack?.artworkUri, seed = album.artworkTrack?.id.hashCode(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                        corner = LenMusRadius.lg,
                        iconSize = 40.dp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = album.title,
                        style = LenMusType.titleMediumEmphasized,
                        color = LenMusText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = album.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = LenMusTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatCount(album.tracks.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = LenMusTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistsList(
    artists: List<ArtistGroup>,
    onOpenArtist: (String) -> Unit,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 20.dp + dockInset),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(artists, key = { it.name }) { artist ->
            val interaction = remember { MutableInteractionSource() }
            Surface(
                onClick = { onOpenArtist(artist.name) },
                shape = RoundedCornerShape(LenMusRadius.lgIncreased),
                color = LenMusBgElevated,
                contentColor = LenMusText,
                interactionSource = interaction,
                modifier = Modifier
                    .then(if (reducedMotion) Modifier else Modifier.animateItem())
                    .fillMaxWidth()
                    .pressMorph(
                        interactionSource = interaction,
                        restCorner = LenMusRadius.lgIncreased,
                        pressedCorner = LenMusRadius.md,
                        pressedScale = 0.97f,
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Artwork(
                        artworkUri = artist.artworkTrack?.artworkUri, seed = artist.artworkTrack?.id.hashCode(),
                        modifier = Modifier.size(56.dp),
                        corner = LenMusRadius.xl,
                        iconSize = 24.dp,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.name,
                            style = LenMusType.titleMediumEmphasized,
                            color = LenMusText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${albumCountLabel(artist.albumsCount)} · ${formatCount(artist.tracks.size)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LenMusTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = LenMusIcons.ChevronRight,
                        contentDescription = null,
                        tint = LenMusTextSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

private fun albumCountLabel(count: Int): String =
    "$count ${pluralRu(count, tr("альбом"), tr("альбома"), tr("альбомов"))}"

private fun pluralRu(count: Int, one: String, few: String, many: String): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
}
