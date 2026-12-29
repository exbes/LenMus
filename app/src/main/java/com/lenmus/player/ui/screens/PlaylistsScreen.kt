package com.lenmus.player.ui.screens

import com.lenmus.player.ui.components.FrostMenu
import com.lenmus.player.tr

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
import com.lenmus.player.ui.theme.dockInset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import com.lenmus.player.ui.theme.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.ui.draw.scale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lenmus.player.data.MixKind
import com.lenmus.player.data.db.Playlist
import com.lenmus.player.data.db.SmartPlaylistWithRules
import com.lenmus.player.data.db.Track
import com.lenmus.player.ui.LibraryUiState
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.components.AccentButton
import com.lenmus.player.ui.components.Artwork
import com.lenmus.player.ui.components.ConfirmDialog
import com.lenmus.player.ui.components.mixIcon
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.rotate
import com.lenmus.player.ui.components.SectionTitle
import com.lenmus.player.ui.components.TextInputDialog
import com.lenmus.player.ui.components.formatCount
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
import com.lenmus.player.ui.theme.LenMusSurfaceHigh
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.pressMorph
import com.lenmus.player.ui.theme.pressScale
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced
import com.lenmus.player.ui.theme.revealOnEnter

@Composable
fun PlaylistsScreen(
    viewModel: LenMusViewModel,
    library: LibraryUiState,
    onOpenMix: (MixKind) -> Unit,
    onOpenSmart: (Long) -> Unit,
    onOpenLibrary: () -> Unit,
    onNewSmart: () -> Unit,
    onEditSmart: (Long) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
) {
    val context = LocalContext.current
    val reducedMotion = rememberLenMusMotionReduced()
    var newId by remember { mutableStateOf<Long?>(null) }
    newId?.let { id ->
        PlaylistEditor(id, library, { newId = null }) { visible, ids ->
            viewModel.saveOrder(id, visible, ids)
            newId = null
        }
    }
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var deletePlaylistTarget by remember { mutableStateOf<Playlist?>(null) }
    var deleteSmartTarget by remember { mutableStateOf<SmartPlaylistWithRules?>(null) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importPlaylistM3u(uri, displayNameFromUri(context, uri))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Transparent),
        contentPadding = PaddingValues(bottom = 20.dp + dockInset),
    ) {
        item(key = "favorites") {
            val favorites = library.mixes[MixKind.FAVORITES].orEmpty()
            FavoritesBanner(
                songs = favorites,
                frost = appearance.frost.strength,
                onShuffle = { viewModel.playAll(favorites, shuffle = true) },
                onOpen = { onOpenMix(MixKind.FAVORITES) },
                onAction = { if (favorites.isEmpty()) onOpenLibrary() else viewModel.playAll(favorites) },
            )
        }

        item(key = "my_title") {
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Мои плейлисты"), Modifier.weight(1f), style = LenMusType.titleLargeEmphasized, color = LenMusText)
                IconButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                    Icon(LenMusIcons.FileImport, tr("Импорт M3U"), tint = LenMusTextSecondary)
                }
                IconButton(onClick = { showCreatePlaylist = true }) {
                    Icon(LenMusIcons.Add, tr("Создать плейлист"), tint = LenMusAccent)
                }
            }
        }

        if (library.playlists.isEmpty()) {
            item(key = "playlists_hint") {
                EmptyPlaylistsCard(
                    onCreate = { showCreatePlaylist = true },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        } else {
            items(library.playlists, key = { "playlist-${it.id}" }) { playlist ->
                val tracks = library.visiblePlaylistTracks(playlist.id)
                PlaylistRow(
                    playlist = playlist,
                    tracks = tracks,
                    onPlay = { viewModel.playAll(tracks) },
                    onOpen = { onOpenPlaylist(playlist.id) },
                    onRename = { renameTarget = playlist },
                    onDelete = { deletePlaylistTarget = playlist },
                    modifier = Modifier
                        .then(if (reducedMotion) Modifier else Modifier.animateItem())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }

        item(key = "smart_title") {
            SectionTitle(
                title = if (appearance.compactHome) tr("Умные плейлисты") else tr("Подборки"),
                actionText = tr("Создать умную"),
                onAction = onNewSmart,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        if (library.smartPlaylists.isNotEmpty()) {
            items(library.smartPlaylists, key = { "smart-${it.playlist.id}" }) { smart ->
                SmartPlaylistRow(
                    smart = smart,
                    tracks = library.smartResults[smart.playlist.id].orEmpty(),
                    count = library.smartResults[smart.playlist.id].orEmpty().size,
                    onOpen = { onOpenSmart(smart.playlist.id) },
                    onEdit = { onEditSmart(smart.playlist.id) },
                    onDelete = { deleteSmartTarget = smart },
                    modifier = Modifier
                        .then(if (reducedMotion) Modifier else Modifier.animateItem())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }

        if (!appearance.compactHome) items(listOf(MixKind.HISTORY, MixKind.MOST_PLAYED, MixKind.LYRICS,
            MixKind.RECENTLY_ADDED, MixKind.FORGOTTEN).filter { it != MixKind.FORGOTTEN || !library.mixes[it].isNullOrEmpty() },
            key = { "mix-$it" }) { kind ->
            val tracks = library.mixes[kind].orEmpty()
            Surface(
                onClick = { onOpenMix(kind) },
                color = Color.Transparent,
                modifier = Modifier
                    .then(if (reducedMotion) Modifier else Modifier.animateItem())
                    .fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp),
                        contentAlignment = Alignment.Center) {
                        Icon(mixIcon(kind), null, Modifier.size(21.dp), tint = LenMusAccent)
                    }
                    Text(kind.title, Modifier.weight(1f).padding(horizontal = 12.dp),
                        style = MaterialTheme.typography.titleMedium, color = LenMusText)
                    Text(tracks.size.toString(), style = MaterialTheme.typography.bodyMedium,
                        color = LenMusTextSecondary)
                }
            }
        }
    }

    if (showCreatePlaylist) {
        TextInputDialog(
            title = tr("Новый плейлист"),
            initial = "",
            confirmText = tr("Создать"),
            onConfirm = { name ->
                showCreatePlaylist = false
                viewModel.createPlaylist(name) { newId = it }
            },
            onDismiss = { showCreatePlaylist = false },
        )
    }
    renameTarget?.let { playlist ->
        TextInputDialog(
            title = tr("Переименовать плейлист"),
            initial = playlist.name,
            confirmText = tr("Сохранить"),
            onConfirm = { name ->
                renameTarget = null
                viewModel.renamePlaylist(playlist.id, name)
            },
            onDismiss = { renameTarget = null },
        )
    }
    deletePlaylistTarget?.let { playlist ->
        ConfirmDialog(
            title = tr("Удалить плейлист?"),
            text = tr("«${playlist.name}» будет удалён. Треки останутся в библиотеке.", "Delete ${playlist.name}? Songs will stay in the library."),
            confirmText = tr("Удалить"),
            danger = true,
            onConfirm = {
                deletePlaylistTarget = null
                viewModel.deletePlaylist(playlist.id)
            },
            onDismiss = { deletePlaylistTarget = null },
        )
    }
    deleteSmartTarget?.let { smart ->
        ConfirmDialog(
            title = tr("Удалить умную подборку?"),
            text = tr("«${smart.playlist.name}» будет удалена. Треки и статистика останутся на месте.", "Delete ${smart.playlist.name}? Songs and statistics will stay intact."),
            confirmText = tr("Удалить"),
            danger = true,
            onConfirm = {
                deleteSmartTarget = null
                viewModel.deleteSmartPlaylist(smart.playlist.id)
            },
            onDismiss = { deleteSmartTarget = null },
        )
    }
}

private fun displayNameFromUri(context: Context, uri: Uri): String {
    var name = tr("Импорт")
    runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    cursor.getString(index)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
            }
        }
    }
    return name
}

// ---------------------------------------------------------------------------------------------
// Header / promo / hint blocks
// ---------------------------------------------------------------------------------------------

@Composable
private fun FavoritesBanner(songs: List<com.lenmus.player.data.db.Track>, frost: Float, onShuffle: () -> Unit, onOpen: () -> Unit, onAction: () -> Unit) {
    val reduced = rememberLenMusMotionReduced()
    val count = songs.size
    val shape = RoundedCornerShape(23.dp)
    val wash = androidx.compose.ui.graphics.lerp(LenMusSurface, LenMusAccent, if (LenMusIsDark) .16f else .10f)
    Surface(
        onClick = onOpen, color = Color.Transparent, contentColor = LenMusText,
        shape = shape,
        modifier = Modifier.revealOnEnter().fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(shape).background(Brush.horizontalGradient(listOf(wash, LenMusSurface)))
            .border(.75.dp, panelStroke, shape),
    ) {
        Box {
            if (glassEnabled && songs.isNotEmpty()) {
                Artwork(songs.first(), Modifier.matchParentSize().alpha(frost * .74f).scale(1.3f).softFocus(24.dp))
            }
            Row(Modifier.padding(start = 20.dp, end = 14.dp, top = 22.dp, bottom = 22.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(LenMusIcons.Favorite, null, Modifier.size(30.dp), tint = LenMusAccent)
                Column(Modifier.weight(1f).padding(start = 14.dp, end = 4.dp)) {
                    Text(tr("Любимые"), style = LenMusType.titleLargeEmphasized, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Text(formatCount(count), style = MaterialTheme.typography.bodyMedium, color = LenMusTextSecondary)
                }
                if (count > 1) IconButton(onClick = onShuffle) {
                    Icon(LenMusIcons.Shuffle, tr("Перемешать любимые"), tint = LenMusTextSecondary)
                }
                androidx.compose.material3.FilledIconButton(onClick = onAction, modifier = Modifier.size(48.dp)) {
                    AnimatedContent(
                        targetState = count == 0,
                        transitionSpec = {
                            if (reduced) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                            }
                        },
                        label = "favoritesActionIcon",
                    ) { empty ->
                        Icon(
                            if (empty) LenMusIcons.Add else LenMusIcons.Play,
                            if (empty) tr("К песням") else tr("Играть"),
                        )
                    }
                }
            }
        }
    }
}

/** Tonal hint shown while the user has no playlists yet. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyPlaylistsCard(
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val seatShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LenMusRadius.xl),
        color = LenMusBgElevated.copy(alpha = .78f),
        border = androidx.compose.foundation.BorderStroke(.75.dp, panelStroke),
        contentColor = LenMusText,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(seatShape)
                        .background(LenMusSecondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = LenMusIcons.Playlists,
                        contentDescription = null,
                        tint = LenMusOnSecondaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Соберите первый плейлист"),
                        style = LenMusType.titleMediumEmphasized,
                        color = LenMusText,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tr("Выберите сразу несколько песен и расставьте их по порядку."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LenMusTextSecondary,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            TonalActionButton(
                text = tr("Создать плейлист"),
                onClick = onCreate,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Tonal pill action: [LenMusSecondaryContainer] fill, [LenMusOnSecondaryContainer] content. */
@Composable
private fun TonalActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = LenMusSecondaryContainer,
        contentColor = LenMusOnSecondaryContainer,
        interactionSource = interaction,
        modifier = modifier
            .heightIn(min = 52.dp)
            .pressScale(interactionSource = interaction, pressedScale = 0.97f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = LenMusIcons.Add,
                contentDescription = null,
                tint = LenMusOnSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = LenMusType.labelLargeEmphasized,
                color = LenMusOnSecondaryContainer,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Rows
// ---------------------------------------------------------------------------------------------

/**
 * 48dp row artwork: real cover via [Artwork] when available, otherwise a tonal
 * [LenMusPrimaryContainer] seat carrying the row's semantic icon.
 */
@Composable
private fun RowArtwork(
    seed: Int,
    artworkUri: String?,
    fallbackIcon: ImageVector,
) {
    if (!artworkUri.isNullOrBlank()) {
        Artwork(
            artworkUri = artworkUri, seed = seed,
            modifier = Modifier.size(48.dp),
            corner = LenMusRadius.md,
            iconSize = 20.dp,
        )
    } else {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(LenMusRadius.md))
                .background(LenMusPrimaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = LenMusOnPrimaryContainer,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun SmartPlaylistRow(
    smart: SmartPlaylistWithRules,
    tracks: List<Track>,
    count: Int,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val preview = tracks.firstOrNull { !it.artworkUri.isNullOrBlank() }
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onOpen,
        modifier = modifier
            .fillMaxWidth()
            .pressMorph(
                interactionSource = interaction,
                restCorner = LenMusRadius.lgIncreased,
                pressedCorner = LenMusRadius.lg,
                pressedScale = 0.98f,
            ),
        shape = RoundedCornerShape(LenMusRadius.lgIncreased),
        color = LenMusBgElevated.copy(alpha = .78f),
        border = androidx.compose.foundation.BorderStroke(.75.dp, panelStroke),
        contentColor = LenMusText,
        interactionSource = interaction,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 68.dp)
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowArtwork(seed = preview?.id.hashCode(), artworkUri = preview?.artworkUri, fallbackIcon = LenMusIcons.Sparkle)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = smart.playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = LenMusText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${formatCount(count)} · ${ruleCountLabel(smart.rules.size)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = LenMusTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = CircleShape,
                    color = LenMusSecondaryContainer,
                    contentColor = LenMusOnSecondaryContainer,
                ) {
                    Text(
                        text = tr("сама обновляется"),
                        style = MaterialTheme.typography.labelSmall,
                        color = LenMusOnSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = LenMusIcons.More,
                        contentDescription = tr("Действия с подборкой"),
                        tint = LenMusTextSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                FrostMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    shape = RoundedCornerShape(LenMusRadius.lg),
                ) {
                    DropdownMenuItem(
                        text = { Text(tr("Изменить"), color = LenMusText) },
                        leadingIcon = {
                            Icon(
                                imageVector = LenMusIcons.Edit,
                                contentDescription = null,
                                tint = LenMusTextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("Удалить"), color = LenMusDanger) },
                        leadingIcon = {
                            Icon(
                                imageVector = LenMusIcons.Delete,
                                contentDescription = null,
                                tint = LenMusDanger,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    tracks: List<Track>,
    onPlay: () -> Unit,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val preview = tracks.firstOrNull { !it.artworkUri.isNullOrBlank() }
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onOpen,
        modifier = modifier
            .fillMaxWidth()
            .pressMorph(
                interactionSource = interaction,
                restCorner = LenMusRadius.lgIncreased,
                pressedCorner = LenMusRadius.lg,
                pressedScale = 0.98f,
            ),
        shape = RoundedCornerShape(LenMusRadius.lgIncreased),
        color = LenMusBgElevated.copy(alpha = .78f),
        border = androidx.compose.foundation.BorderStroke(.75.dp, panelStroke),
        contentColor = LenMusText,
        interactionSource = interaction,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 68.dp)
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowArtwork(seed = preview?.id.hashCode(), artworkUri = preview?.artworkUri, fallbackIcon = LenMusIcons.Playlists)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = LenMusText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatCount(tracks.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = LenMusTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(4.dp))
            if (tracks.isNotEmpty()) {
                FilledTonalIconButton(onClick = onPlay) {
                    Icon(LenMusIcons.Play, tr("Включить ${playlist.name}", "Play ${playlist.name}"))
                }
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = LenMusIcons.More,
                        contentDescription = tr("Действия с плейлистом"),
                        tint = LenMusTextSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                FrostMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    shape = RoundedCornerShape(LenMusRadius.lg),
                ) {
                    DropdownMenuItem(
                        text = { Text(tr("Переименовать"), color = LenMusText) },
                        leadingIcon = {
                            Icon(
                                imageVector = LenMusIcons.Edit,
                                contentDescription = null,
                                tint = LenMusTextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("Удалить"), color = LenMusDanger) },
                        leadingIcon = {
                            Icon(
                                imageVector = LenMusIcons.Delete,
                                contentDescription = null,
                                tint = LenMusDanger,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

private fun playlistCountLabel(count: Int): String =
    "$count ${pluralRu(count, tr("плейлист"), tr("плейлиста"), tr("плейлистов"))}"

private fun smartCountLabel(count: Int): String =
    "$count ${pluralRu(count, tr("умная подборка"), tr("умные подборки"), tr("умных подборок"))}"

private fun ruleCountLabel(count: Int): String =
    "$count ${pluralRu(count, tr("условие"), tr("условия"), tr("условий"))}"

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
