package com.lenmus.player.ui.screens

import com.lenmus.player.tr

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import com.lenmus.player.ui.theme.dockInset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lenmus.player.data.ROOT_FOLDER_LABEL
import com.lenmus.player.ui.LibraryUiState
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.components.EmptyState
import com.lenmus.player.ui.components.SectionTitle
import com.lenmus.player.ui.components.formatCount
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusBgElevated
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

private data class RootFolderSummary(
    val path: String,
    val name: String,
    val count: Int,
)

@Composable
fun FoldersScreen(
    viewModel: LenMusViewModel,
    library: LibraryUiState,
    onOpenFolder: (String) -> Unit,
) {
    val rootFolders = remember(library.tracks) {
        library.tracks
            .groupBy { track -> track.folderPath.substringBefore('/', missingDelimiterValue = "") }
            .map { (topName, group) ->
                RootFolderSummary(
                    path = topName,
                    name = topName.ifEmpty { ROOT_FOLDER_LABEL },
                    count = group.size,
                )
            }
            .sortedBy { it.name.lowercase() }
    }
    val reducedMotion = rememberLenMusMotionReduced()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Transparent),
    ) {
        if (library.tracks.isEmpty() && library.excludedFolders.isEmpty()) {
            EmptyState(
                icon = LenMusIcons.FolderOpen,
                title = tr("Папок пока нет"),
                message = tr("Когда в памяти появятся музыкальные файлы, здесь будет дерево папок."),
                modifier = Modifier.padding(top = 80.dp),
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp + dockInset),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (rootFolders.isNotEmpty()) {
                item(key = "root_title") {
                    SectionTitle(
                        title = tr("Папки в памяти"),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(rootFolders, key = { "root-${it.path}" }) { folder ->
                    FolderRow(
                        folder = folder,
                        onClick = { onOpenFolder(folder.path) },
                        modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                    )
                }
            }

            if (library.hiddenTracksCount > 0) {
                item(key = "hidden_hint") {
                    Surface(
                        shape = RoundedCornerShape(LenMusRadius.lgIncreased),
                        color = LenMusBgElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(LenMusSurfaceHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = LenMusIcons.FolderOff,
                                    contentDescription = null,
                                    tint = LenMusTextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = tr("Скрыто папками: ${formatCount(library.hiddenTracksCount)}. Они не показываются в библиотеке, поиске и умных подборках.", "Hidden: ${formatCount(library.hiddenTracksCount)}. These are excluded from your library, search and mixes."),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LenMusTextSecondary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            if (library.excludedFolders.isNotEmpty()) {
                item(key = "excluded_title") {
                    SectionTitle(
                        title = tr("Скрытые папки"),
                        actionText = tr("Вернуть все"),
                        onAction = { viewModel.restoreAllFolders() },
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                item(key = "excluded_group") {
                    Surface(
                        shape = RoundedCornerShape(LenMusRadius.xl),
                        color = LenMusBgElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            library.excludedFolders.forEach { path ->
                                ExcludedFolderRow(
                                    path = path,
                                    onRestore = { viewModel.restoreFolder(path) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderRow(
    folder: RootFolderSummary,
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
                    text = folder.name,
                    style = LenMusType.titleMediumEmphasized,
                    color = LenMusText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatCount(folder.count),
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

@Composable
private fun ExcludedFolderRow(
    path: String,
    onRestore: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(LenMusSurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = LenMusIcons.FolderOff,
                contentDescription = null,
                tint = LenMusTextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = path,
                style = MaterialTheme.typography.titleSmall,
                color = LenMusText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tr("Скрыта из библиотеки"),
                style = MaterialTheme.typography.bodySmall,
                color = LenMusTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        val interaction = remember { MutableInteractionSource() }
        Surface(
            onClick = onRestore,
            shape = CircleShape,
            color = LenMusSecondaryContainer,
            contentColor = LenMusOnSecondaryContainer,
            interactionSource = interaction,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .pressMorph(
                    interactionSource = interaction,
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
                    text = tr("Вернуть"),
                    style = LenMusType.labelLargeEmphasized,
                    color = LenMusOnSecondaryContainer,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun folderWord(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> tr("папок")
        mod10 == 1 -> tr("папка")
        mod10 in 2..4 -> tr("папки")
        else -> tr("папок")
    }
}
