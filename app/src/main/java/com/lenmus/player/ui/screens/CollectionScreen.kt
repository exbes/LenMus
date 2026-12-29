@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.lenmus.player.ui.screens

import com.lenmus.player.ui.components.FrostMenu
import com.lenmus.player.tr

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.lenmus.player.ui.theme.dockInset
import androidx.compose.ui.Modifier
import com.lenmus.player.ui.theme.frostPage
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lenmus.player.data.MixKind
import com.lenmus.player.data.ROOT_FOLDER_LABEL
import com.lenmus.player.data.db.Playlist
import com.lenmus.player.data.db.SmartPlaylistWithRules
import com.lenmus.player.data.db.Track
import com.lenmus.player.playback.PlaybackUiState
import com.lenmus.player.ui.LibraryUiState
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.components.Artwork
import com.lenmus.player.ui.components.BackTopBar
import com.lenmus.player.ui.components.ConfirmDialog
import com.lenmus.player.ui.components.EmptyState
import com.lenmus.player.ui.components.SectionTitle
import com.lenmus.player.ui.components.TextInputDialog
import com.lenmus.player.ui.components.TrackRow
import com.lenmus.player.ui.components.formatCount
import com.lenmus.player.ui.components.mixColor
import com.lenmus.player.ui.components.mixIcon
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusDanger
import com.lenmus.player.ui.theme.LenMusOnAccent
import com.lenmus.player.ui.theme.LenMusOnPrimaryContainer
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusSurface
import com.lenmus.player.ui.theme.LenMusSurfaceHigh
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusTextTertiary
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.pressMorph
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced
import com.lenmus.player.ui.theme.revealOnEnter

private data class SubfolderItem(
    val name: String,
    val path: String,
    val count: Int,
)

private data class ResolvedCollection(
    val kindLabel: String,
    val title: String,
    val subtitle: String,
    val emptyTitle: String,
    val emptyMessage: String,
    val artworkUri: String?,
    val placeholderIcon: ImageVector,
    val playableTracks: List<Track>,
    val listTracks: List<Track>,
    val subfolders: List<SubfolderItem> = emptyList(),
    val playlist: Playlist? = null,
    val smart: SmartPlaylistWithRules? = null,
    val folderPath: String? = null,
    val mixKind: MixKind? = null,
)

@Composable
fun CollectionScreen(
    viewModel: LenMusViewModel,
    library: LibraryUiState,
    playback: PlaybackUiState,
    type: String,
    key: String,
    onBack: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onEditSmart: (Long) -> Unit,
    onTrackMenu: (Track, Long?) -> Unit,
) {
    val resolved = rememberCollection(type, key, library)
    var menuExpanded by remember { mutableStateOf(false) }
    var renamePlaylist by remember { mutableStateOf<Playlist?>(null) }
    var deletePlaylist by remember { mutableStateOf<Playlist?>(null) }
    var deleteSmart by remember { mutableStateOf<SmartPlaylistWithRules?>(null) }
    var exportPlaylist by remember { mutableStateOf<Playlist?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
    ) { uri ->
        val playlist = exportPlaylist
        exportPlaylist = null
        if (uri != null && playlist != null) {
            viewModel.exportPlaylistM3u(playlist.id, playlist.name, uri)
        }
    }

    if (resolved == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .frostPage()
                .statusBarsPadding(),
        ) {
            BackTopBar(title = tr("Подборка"), onBack = onBack)
            EmptyState(
                icon = LenMusIcons.MusicNote,
                title = tr("Ничего не найдено"),
                message = tr("Возможно, список был удалён или очищен."),
                actionText = tr("Назад"),
                onAction = onBack,
                modifier = Modifier.padding(top = 64.dp),
            )
        }
        return
    }

    var editing by remember(key) { mutableStateOf(false) }
    if (editing) resolved.playlist?.let { playlist ->
        PlaylistEditor(playlist.id, library, { editing = false }) { visible, ids ->
            viewModel.saveOrder(playlist.id, visible, ids)
            editing = false
        }
    }
    val hasMenu = resolved.playlist != null || resolved.smart != null ||
        (resolved.folderPath != null && resolved.folderPath.isNotEmpty())
    val smart = resolved.smart
    val reducedMotion = rememberLenMusMotionReduced()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostPage()
            .statusBarsPadding(),
    ) {
        BackTopBar(
            title = if (resolved.playableTracks.isEmpty()) resolved.title else resolved.kindLabel,
            onBack = onBack,
            actions = {
                if (resolved.playlist != null) {
                    androidx.compose.material3.TextButton(onClick = { editing = true }) {
                        Text(if (resolved.listTracks.isEmpty()) tr("Добавить песни") else tr("Изменить"))
                    }
                }
                if (hasMenu) {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = LenMusIcons.More,
                                contentDescription = tr("Действия"),
                                tint = LenMusText,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        FrostMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            shape = RoundedCornerShape(LenMusRadius.lg),
                        ) {
                            val playlist = resolved.playlist
                            val folderPath = resolved.folderPath
                            if (playlist != null) {
                                DropdownMenuItem(
                                    text = { Text(tr("Переименовать"), color = LenMusText) },
                                    onClick = {
                                        menuExpanded = false
                                        renamePlaylist = playlist
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Экспорт в M3U"), color = LenMusText) },
                                    onClick = {
                                        menuExpanded = false
                                        exportPlaylist = playlist
                                        exportLauncher.launch(m3uFileName(playlist.name))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Удалить плейлист"), color = LenMusDanger) },
                                    onClick = {
                                        menuExpanded = false
                                        deletePlaylist = playlist
                                    },
                                )
                            } else if (smart != null) {
                                DropdownMenuItem(
                                    text = { Text(tr("Изменить подборку"), color = LenMusText) },
                                    onClick = {
                                        menuExpanded = false
                                        onEditSmart(smart.playlist.id)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Удалить подборку"), color = LenMusDanger) },
                                    onClick = {
                                        menuExpanded = false
                                        deleteSmart = smart
                                    },
                                )
                            } else if (!folderPath.isNullOrEmpty()) {
                                DropdownMenuItem(
                                    text = { Text(tr("Скрыть папку"), color = LenMusText) },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.excludeFolder(folderPath)
                                        onBack()
                                    },
                                )
                            }
                        }
                    }
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 20.dp + dockInset),
        ) {
            if (resolved.playableTracks.isNotEmpty()) item(key = "hero") {
                CollectionHero(
                    resolved = resolved,
                    onPlay = { viewModel.playAll(resolved.playableTracks, shuffle = false) },
                    onShuffle = { viewModel.playAll(resolved.playableTracks, shuffle = true) },
                )
            }

            if (smart != null) {
                item(key = "smart_info") {
                    Surface(
                        shape = RoundedCornerShape(LenMusRadius.lgIncreased),
                        color = LenMusBgElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(LenMusPrimaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = LenMusIcons.Sparkle,
                                    contentDescription = null,
                                    tint = LenMusOnPrimaryContainer,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = tr("Подборка пересчитывается автоматически при изменении библиотеки и статистики прослушиваний."),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LenMusTextSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            val editInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = { onEditSmart(smart.playlist.id) },
                                shape = CircleShape,
                                color = LenMusSecondaryContainer,
                                contentColor = LenMusOnSecondaryContainer,
                                interactionSource = editInteraction,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .pressMorph(
                                        interactionSource = editInteraction,
                                        restCorner = 24.dp,
                                        pressedCorner = 16.dp,
                                        pressedScale = 0.97f,
                                    ),
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = tr("Изменить"),
                                        style = LenMusType.labelLargeEmphasized,
                                        color = LenMusOnSecondaryContainer,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (resolved.subfolders.isNotEmpty()) {
                item(key = "subfolders_title") {
                    SectionTitle(
                        title = tr("В папке"),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(resolved.subfolders, key = { "sub-${it.path}" }) { subfolder ->
                    SubfolderRow(
                        subfolder = subfolder,
                        onClick = { onOpenFolder(subfolder.path) },
                        modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                    )
                }
            }

            if (resolved.listTracks.isNotEmpty()) {
                item(key = "tracks_title") {
                    SectionTitle(
                        title = if (resolved.subfolders.isNotEmpty()) tr("Треки здесь") else tr("Треки"),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(resolved.listTracks, key = { "track-${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = playback.currentId == track.id,
                        isPlaying = playback.isPlaying,
                        onClick = { viewModel.playTrack(track, resolved.playableTracks) },
                        onMenu = { onTrackMenu(track, resolved.playlist?.id) },
                        modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                    )
                }
            }

            if (resolved.listTracks.isEmpty() && resolved.subfolders.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        icon = resolved.placeholderIcon,
                        title = resolved.emptyTitle,
                        message = resolved.emptyMessage,
                        modifier = Modifier.padding(top = 40.dp),
                    )
                }
            }
        }
    }

    renamePlaylist?.let { playlist ->
        TextInputDialog(
            title = tr("Переименовать плейлист"),
            initial = playlist.name,
            confirmText = tr("Сохранить"),
            onConfirm = { name ->
                renamePlaylist = null
                viewModel.renamePlaylist(playlist.id, name)
            },
            onDismiss = { renamePlaylist = null },
        )
    }
    deletePlaylist?.let { playlist ->
        ConfirmDialog(
            title = tr("Удалить плейлист?"),
            text = tr("«${playlist.name}» будет удалён. Треки останутся в библиотеке.", "Delete ${playlist.name}? Songs will stay in the library."),
            confirmText = tr("Удалить"),
            danger = true,
            onConfirm = {
                deletePlaylist = null
                viewModel.deletePlaylist(playlist.id)
                onBack()
            },
            onDismiss = { deletePlaylist = null },
        )
    }
    deleteSmart?.let { smartToDelete ->
        ConfirmDialog(
            title = tr("Удалить умную подборку?"),
            text = tr("«${smartToDelete.playlist.name}» будет удалена. Треки и статистика останутся на месте.", "Delete ${smartToDelete.playlist.name}? Songs and statistics will stay intact."),
            confirmText = tr("Удалить"),
            danger = true,
            onConfirm = {
                deleteSmart = null
                viewModel.deleteSmartPlaylist(smartToDelete.playlist.id)
                onBack()
            },
            onDismiss = { deleteSmart = null },
        )
    }
}

private fun m3uFileName(name: String): String {
    val safe = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "playlist" }
    return safe.take(60) + ".m3u"
}

@Composable
private fun rememberCollection(type: String, key: String, library: LibraryUiState): ResolvedCollection? {
    return remember(type, key, library) {
        val visibleById = library.tracks.associateBy { it.id }
        when (type) {
            "genre" -> {
                val songs = library.tracks.filter { it.genreName() == key }
                ResolvedCollection(kindLabel = tr("Жанр"), title = key, subtitle = formatCount(songs.size),
                    emptyTitle = tr("Нет треков"), emptyMessage = "", artworkUri = songs.firstOrNull()?.artworkUri,
                    placeholderIcon = LenMusIcons.MusicNote, playableTracks = songs, listTracks = songs)
            }
            "album" -> {
                val album = library.albums.firstOrNull { it.title == key }
                album?.let {
                    ResolvedCollection(
                        kindLabel = tr("Альбом"),
                        title = it.title,
                        subtitle = "${it.artist} · ${formatCount(it.tracks.size)}",
                        emptyTitle = tr("В альбоме нет треков"),
                        emptyMessage = "",
                        artworkUri = it.artworkTrack?.artworkUri,
                        placeholderIcon = LenMusIcons.MusicNote,
                        playableTracks = it.tracks,
                        listTracks = it.tracks,
                    )
                }
            }

            "artist" -> {
                val artist = library.artists.firstOrNull { it.name == key }
                artist?.let {
                    ResolvedCollection(
                        kindLabel = tr("Исполнитель"),
                        title = it.name,
                        subtitle = "${albumCountLabel(it.albumsCount)} · ${formatCount(it.tracks.size)}",
                        emptyTitle = tr("Нет треков"),
                        emptyMessage = "",
                        artworkUri = it.artworkTrack?.artworkUri,
                        placeholderIcon = LenMusIcons.MusicNote,
                        playableTracks = it.tracks,
                        listTracks = it.tracks,
                    )
                }
            }

            "folder" -> {
                val folderPath = key
                val isRoot = folderPath.isEmpty()
                val direct = library.tracks.filter { it.folderPath == folderPath }
                val allUnder = if (isRoot) {
                    direct
                } else {
                    library.tracks.filter { it.folderPath == folderPath || it.folderPath.startsWith("$folderPath/") }
                }
                val subfolders = if (isRoot) {
                    emptyList()
                } else {
                    val prefix = "$folderPath/"
                    allUnder
                        .filter { it.folderPath != folderPath && it.folderPath.isNotEmpty() }
                        .map { track ->
                            val rest = track.folderPath.removePrefix(prefix)
                            prefix + rest.substringBefore('/')
                        }
                        .distinct()
                        .sortedBy { it.substringAfterLast('/').lowercase() }
                        .map { path ->
                            SubfolderItem(
                                name = path.substringAfterLast('/'),
                                path = path,
                                count = allUnder.count { it.folderPath == path || it.folderPath.startsWith("$path/") },
                            )
                        }
                }
                ResolvedCollection(
                    kindLabel = tr("Папка"),
                    title = if (isRoot) ROOT_FOLDER_LABEL else folderPath.substringAfterLast('/'),
                    subtitle = "${formatCount(allUnder.size)} · ${folderPath.ifEmpty { tr("память устройства") }}",
                    emptyTitle = tr("В папке нет треков"),
                    emptyMessage = tr("Добавьте музыку в эту папку или выберите другую."),
                    artworkUri = null,
                    placeholderIcon = LenMusIcons.FolderOpen,
                    playableTracks = allUnder,
                    listTracks = direct,
                    subfolders = subfolders,
                    folderPath = folderPath,
                )
            }

            "playlist" -> {
                val id = key.toLongOrNull()
                val playlist = library.playlists.firstOrNull { it.id == id }
                playlist?.let {
                    val tracks = library.playlistTrackIds[playlist.id].orEmpty().mapNotNull { trackId -> visibleById[trackId] }
                    ResolvedCollection(
                        kindLabel = tr("Плейлист"),
                        title = playlist.name,
                        subtitle = formatCount(tracks.size),
                        emptyTitle = tr("Плейлист пуст"),
                        emptyMessage = tr("Нажмите «Добавить песни», чтобы выбрать сразу несколько треков."),
                        artworkUri = null,
                        placeholderIcon = LenMusIcons.Playlists,
                        playableTracks = tracks,
                        listTracks = tracks,
                        playlist = playlist,
                    )
                }
            }

            "smart" -> {
                val id = key.toLongOrNull()
                val smartPlaylist = library.smartPlaylists.firstOrNull { it.playlist.id == id }
                smartPlaylist?.let {
                    val tracks = library.smartResults[id].orEmpty()
                    ResolvedCollection(
                        kindLabel = tr("Умная подборка"),
                        title = smartPlaylist.playlist.name,
                        subtitle = tr("${formatCount(tracks.size)} · обновляется автоматически", "${formatCount(tracks.size)} · automatic"),
                        emptyTitle = tr("Пока пусто"),
                        emptyMessage = tr("Ни один трек не подходит под условия. Измените правила подборки."),
                        artworkUri = null,
                        placeholderIcon = LenMusIcons.Sparkle,
                        playableTracks = tracks,
                        listTracks = tracks,
                        smart = smartPlaylist,
                    )
                }
            }

            "mix" -> {
                val kind = MixKind.fromKey(key)
                kind?.let {
                    val tracks = library.mixes[kind].orEmpty()
                    ResolvedCollection(
                        kindLabel = tr("Подборка"),
                        title = kind.title,
                        subtitle = "${formatCount(tracks.size)} · ${kind.subtitle}",
                        emptyTitle = if (kind == MixKind.FAVORITES) tr("Любимых треков пока нет") else tr("Здесь пока пусто"),
                        emptyMessage = when (kind) {
                            MixKind.HISTORY -> tr("Здесь появятся последние прослушанные песни.")
                            MixKind.LYRICS -> tr("Откройте текст песни, чтобы сохранить его для прослушивания без сети.")
                            MixKind.FAVORITES -> tr("Отмечайте любимые треки сердечком — они появятся здесь.")
                            MixKind.MOST_PLAYED -> tr("Трек попадает сюда после 30 секунд прослушивания или половины длительности короткой записи.")
                            MixKind.FORGOTTEN -> tr("Здесь окажутся треки, которые вы слушали хотя бы раз, но не открывали больше 30 дней.")
                            MixKind.RECENTLY_ADDED -> tr("Подборка заполнится, когда в библиотеке появятся треки.")
                        },
                        artworkUri = null,
                        placeholderIcon = mixIcon(kind),
                        playableTracks = tracks,
                        listTracks = tracks,
                        mixKind = kind,
                    )
                }
            }

            else -> null
        }
    }
}

@Composable
private fun CollectionCover(resolved: ResolvedCollection) {
    val artworkUri = resolved.artworkUri ?: resolved.playableTracks.firstNotNullOfOrNull { it.artworkUri?.takeIf(String::isNotBlank) }
    if (!artworkUri.isNullOrBlank()) {
        Artwork(
            artworkUri = artworkUri, seed = resolved.playableTracks.firstOrNull()?.id.hashCode(),
            modifier = Modifier.size(104.dp),
            corner = LenMusRadius.xl,
            iconSize = 40.dp,
        )
    } else {
        val kind = resolved.mixKind
        val containerColor = when (kind) {
            null -> LenMusPrimaryContainer
            MixKind.FAVORITES -> LenMusPrimaryContainer
            MixKind.MOST_PLAYED -> LenMusSecondaryContainer
            MixKind.HISTORY, MixKind.LYRICS, MixKind.FORGOTTEN, MixKind.RECENTLY_ADDED -> LenMusSurfaceHigh
        }
        val iconTint = if (kind != null) mixColor(kind) else LenMusOnPrimaryContainer
        val seatShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
        Box(
            modifier = Modifier
                .size(104.dp)
                .clip(seatShape)
                .background(containerColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (kind != null) mixIcon(kind) else resolved.placeholderIcon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(40.dp),
            )
        }
    }
}

@Composable
private fun CollectionHero(
    resolved: ResolvedCollection,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    val canPlay = resolved.playableTracks.isNotEmpty()
    Surface(
        shape = RoundedCornerShape(LenMusRadius.xl),
        color = LenMusBgElevated,
        modifier = Modifier
            .revealOnEnter()
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CollectionCover(resolved = resolved)
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(resolved.title, style = LenMusType.headlineSmallEmphasized,
                        color = LenMusText, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Text(resolved.subtitle, style = MaterialTheme.typography.bodyMedium,
                        color = LenMusTextSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val playInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = onPlay,
                    enabled = canPlay,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LenMusAccent,
                        contentColor = LenMusOnAccent,
                        disabledContainerColor = LenMusSurfaceHigh,
                        disabledContentColor = LenMusTextTertiary,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    interactionSource = playInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .pressMorph(
                            interactionSource = playInteraction,
                            restCorner = 28.dp,
                            pressedCorner = 16.dp,
                            pressedScale = 0.97f,
                            enabled = canPlay,
                        ),
                ) {
                    Icon(
                        imageVector = LenMusIcons.Play,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tr("Слушать"),
                        style = LenMusType.titleSmallEmphasized,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }
                val shuffleInteraction = remember { MutableInteractionSource() }
                FilledTonalButton(
                    onClick = onShuffle,
                    enabled = canPlay,
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = LenMusSecondaryContainer,
                        contentColor = LenMusOnSecondaryContainer,
                        disabledContainerColor = LenMusSurface,
                        disabledContentColor = LenMusTextTertiary,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    interactionSource = shuffleInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .pressMorph(
                            interactionSource = shuffleInteraction,
                            restCorner = 28.dp,
                            pressedCorner = 16.dp,
                            pressedScale = 0.97f,
                            enabled = canPlay,
                        ),
                ) {
                    Icon(
                        imageVector = LenMusIcons.Shuffle,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tr("Перемешать"),
                        style = LenMusType.titleSmallEmphasized,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

@Composable
private fun SubfolderRow(
    subfolder: SubfolderItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(LenMusRadius.lgIncreased),
        color = LenMusBgElevated,
        contentColor = LenMusText,
        interactionSource = interaction,
        modifier = Modifier
            .then(modifier)
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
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
                .heightIn(min = 64.dp)
                .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(LenMusRadius.lg))
                    .background(LenMusSurfaceHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = LenMusIcons.FolderOpen,
                    contentDescription = null,
                    tint = LenMusAccent,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subfolder.name,
                    style = LenMusType.titleMediumEmphasized,
                    color = LenMusText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatCount(subfolder.count),
                    style = MaterialTheme.typography.bodySmall,
                    color = LenMusTextSecondary,
                    maxLines = 1,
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
