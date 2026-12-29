@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.lenmus.player.ui.screens

import com.lenmus.player.tr

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.chrisbanes.haze.hazeSource
import com.lenmus.player.ui.theme.frostOverlay
import com.lenmus.player.ui.theme.glassEnabled
import com.lenmus.player.ui.theme.frostPage
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lenmus.player.data.LrcParser
import com.lenmus.player.data.LyricsDocument
import com.lenmus.player.data.ParsedLyrics
import com.lenmus.player.data.db.Track
import com.lenmus.player.data.initialLyricsQuery
import com.lenmus.player.playback.PlaybackUiState
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.components.Artwork
import com.lenmus.player.ui.components.BackTopBar
import com.lenmus.player.ui.components.EmptyState
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusEasing
import com.lenmus.player.ui.theme.LenMusOnPrimaryContainer
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSurface
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

private sealed interface LyricsUiState {
    data object Loading : LyricsUiState
    data object NoTrack : LyricsUiState
    data object Offline : LyricsUiState
    data object Empty : LyricsUiState
    data class Ready(val document: LyricsDocument, val parsed: ParsedLyrics) : LyricsUiState
}

@Composable
fun LyricsScreen(
    viewModel: LenMusViewModel,
    track: Track?,
    playback: PlaybackUiState,
    onBack: () -> Unit,
) {
    var reloadKey by remember { mutableStateOf(0) }
    var offsetMs by rememberSaveable(track?.id) { mutableStateOf(0L) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editorOpen by remember(track?.id) { mutableStateOf(false) }
    var editorInitial by remember(track?.id) { mutableStateOf("") }
    var searchOpen by remember(track?.id) { mutableStateOf(false) }
    val pickLyricsFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val selectedTrack = track
        if (uri != null && selectedTrack != null) {
            scope.launch {
                val text = viewModel.readLyricsFile(uri)
                if (text.isNullOrBlank()) {
                    viewModel.showMessage(tr("Не удалось прочитать файл"))
                } else if (editorOpen) {
                    editorInitial = text
                } else {
                    viewModel.saveLyricsOverride(selectedTrack, text, tr("Файл"))
                    reloadKey++
                }
            }
        }
    }
    fun openEditor(initial: String) {
        editorInitial = initial
        editorOpen = true
    }

    val state by produceState<LyricsUiState>(
        initialValue = LyricsUiState.Loading,
        track?.id,
        track?.path,
        reloadKey,
    ) {
        value = LyricsUiState.Loading
        value = if (track == null) {
            LyricsUiState.NoTrack
        } else {
            val document = runCatching { viewModel.loadLyrics(track) }.getOrElse {
                if (it is kotlinx.coroutines.CancellationException) throw it
                value = LyricsUiState.Offline
                return@produceState
            }
            if (document == null) {
                LyricsUiState.Empty
            } else {
                val parsed = LrcParser.parse(document.raw)
                if (parsed.lines.isEmpty()) LyricsUiState.Empty else LyricsUiState.Ready(document, parsed)
            }
        }
    }

    val isCurrent = track != null && playback.currentId == track.id
    val reducedMotion = rememberLenMusMotionReduced()
    val currentDocument = (state as? LyricsUiState.Ready)?.document

    Box(
        modifier = Modifier
            .fillMaxSize()
            .frostPage(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            BackTopBar(
                title = tr("Текст песни"),
                onBack = onBack,
                actions = {
                    if (track != null) {
                        IconButton(
                            onClick = { openEditor(currentDocument?.raw.orEmpty()) },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = LenMusIcons.Edit,
                                contentDescription = tr("Редактировать текст"),
                                tint = LenMusTextSecondary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        IconButton(
                            onClick = { searchOpen = true },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = LenMusIcons.Search,
                                contentDescription = tr("Найти текст"),
                                tint = LenMusTextSecondary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = { reloadKey++ },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = LenMusIcons.Refresh,
                            contentDescription = tr("Обновить текст"),
                            tint = LenMusTextSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                },
            )

            if (track != null) {
                val ready = state as? LyricsUiState.Ready
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Top,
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
                            style = LenMusType.titleLargeEmphasized,
                            color = LenMusText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.displayArtist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LenMusTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (ready != null) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = CircleShape,
                                color = LenMusSurface,
                            ) {
                                Text(
                                    text = ready.document.sourceLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LenMusTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = state,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    fadeIn(tween(if (reducedMotion) 120 else 200, easing = LenMusEasing)) togetherWith
                        fadeOut(tween(if (reducedMotion) 80 else 140, easing = LenMusEasing))
                },
                label = "lyricsState",
            ) { current ->
                Box(Modifier.fillMaxSize()) {
                    when (current) {
                        LyricsUiState.Loading -> LoadingIndicator(
                            color = LenMusAccent,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(48.dp),
                        )

                        LyricsUiState.NoTrack -> EmptyState(
                            icon = LenMusIcons.Lyrics,
                            title = tr("Трек не найден"),
                            message = tr("Возможно, он был удалён из библиотеки."),
                            actionText = tr("Назад"),
                            onAction = onBack,
                            modifier = Modifier.align(Alignment.Center),
                        )

                        LyricsUiState.Offline, LyricsUiState.Empty -> {
                            val offline = current == LyricsUiState.Offline
                            EmptyState(
                                icon = LenMusIcons.Lyrics,
                                title = if (offline) tr("Поиск временно недоступен") else tr("Текст не найден"),
                                message = if (offline) {
                                    tr("Проверьте подключение к интернету или добавьте текст вручную.")
                                } else {
                                    tr("Можно найти текст в интернете или вставить свой — файл не обязателен.", "Search online or paste lyrics directly — no file needed.")
                                },
                                actionText = if (offline) tr("Повторить поиск") else tr("Найти в интернете"),
                                onAction = { searchOpen = true },
                                secondaryContent = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilledTonalButton(
                                            onClick = { openEditor(readClipboardText(context).orEmpty()) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text(tr("Вставить текст"))
                                        }
                                        FilledTonalButton(
                                            onClick = { pickLyricsFile.launch(arrayOf("*/*")) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text(tr("Выбрать файл"))
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 8.dp),
                            )
                        }

                        is LyricsUiState.Ready -> LyricsContent(
                            parsed = current.parsed,
                            isCurrent = isCurrent,
                            playback = playback,
                            offsetMs = offsetMs,
                            onOffsetChange = { delta -> offsetMs = (offsetMs + delta).coerceIn(-30_000L, 30_000L) },
                            onSeek = { lineTime -> viewModel.seekTo((lineTime + offsetMs).coerceAtLeast(0L)) },
                        )
                    }
                }
            }
        }
    }

    if (editorOpen && track != null) {
        val target = track
        LyricsEditorDialog(
            trackTitle = target.title,
            initialText = editorInitial,
            canReset = currentDocument?.userOverride == true,
            onPickFile = { pickLyricsFile.launch(arrayOf("*/*")) },
            onDismiss = { editorOpen = false },
            onSave = { text ->
                scope.launch {
                    val saved = viewModel.saveLyricsOverride(target, text, tr("Мой текст"))
                    if (saved) {
                        editorOpen = false
                        reloadKey++
                    } else {
                        viewModel.showMessage(tr("Не удалось сохранить текст"))
                    }
                }
            },
            onReset = {
                scope.launch {
                    viewModel.clearLyricsOverride(target)
                    editorOpen = false
                    reloadKey++
                }
            },
        )
    }

    if (searchOpen && track != null) {
        val target = track
        LyricsSearchDialog(
            trackTitle = target.title,
            initialQuery = initialLyricsQuery(target),
            search = { query -> viewModel.searchLyrics(target, query) },
            onDismiss = { searchOpen = false },
            onSelect = { candidate ->
                scope.launch {
                    val saved = viewModel.saveLyricsOverride(target, candidate.raw, candidate.source)
                    if (saved) {
                        searchOpen = false
                        reloadKey++
                    } else {
                        viewModel.showMessage(tr("Не удалось сохранить текст"))
                    }
                }
            },
            onPasteInstead = {
                searchOpen = false
                openEditor(readClipboardText(context).orEmpty())
            },
        )
    }
}

@Composable
private fun LyricsContent(
    parsed: ParsedLyrics,
    isCurrent: Boolean,
    playback: PlaybackUiState,
    offsetMs: Long,
    onOffsetChange: (Long) -> Unit,
    onSeek: (Long) -> Unit,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    val activeIndex = if (parsed.synced && isCurrent) {
        LrcParser.activeLineIndex(parsed.lines, playback.positionMs, offsetMs)
    } else {
        -1
    }
    val listState = rememberLazyListState()
    val lines = dev.chrisbanes.haze.rememberHazeState()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val topPadding = if (parsed.synced && isCurrent) maxHeight * 0.32f else 12.dp
        // Bottom room for the offset dock when this is the playing track, or for the explanatory
        // card when it is not; unsynced text simply gets a comfortable end margin.
        val bottomPadding = when {
            parsed.synced && isCurrent -> maxHeight * 0.60f
            parsed.synced -> 156.dp
            else -> 92.dp
        }
        LaunchedEffect(activeIndex, parsed.synced, isCurrent, parsed.lines.size, reducedMotion) {
            if (parsed.synced && isCurrent && activeIndex >= 0) {
                if (reducedMotion) {
                    // Reduced motion: jump straight to the line instead of animating the scroll.
                    listState.scrollToItem(activeIndex, scrollOffset = 0)
                } else {
                    listState.animateScrollToItem(activeIndex, scrollOffset = 0)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = if (glassEnabled && parsed.synced && isCurrent) Modifier.fillMaxSize().hazeSource(lines) else Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = topPadding, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(parsed.lines) { index, line ->
                if (line.text.isBlank()) {
                    Spacer(Modifier.height(10.dp))
                } else {
                    val isActive = parsed.synced && index == activeIndex
                    LyricLine(
                        text = line.text,
                        isActive = isActive,
                        synced = parsed.synced,
                        canSeek = parsed.synced && isCurrent && line.timeMs != null,
                        onClick = { line.timeMs?.let(onSeek) },
                    )
                }
            }
        }

        if (parsed.synced) {
            if (isCurrent) {
                OffsetDock(
                    scene = lines,
                    offsetMs = offsetMs,
                    onOffsetChange = onOffsetChange,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            } else {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    shape = RoundedCornerShape(LenMusRadius.lgIncreased),
                    color = LenMusBgElevated,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = LenMusIcons.Info,
                            contentDescription = null,
                            tint = LenMusAccent,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = tr("Включите этот трек, чтобы текст листался синхронно. Нажмите на строку, чтобы перейти к нужному моменту."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LenMusTextSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricLine(
    text: String,
    isActive: Boolean,
    synced: Boolean,
    canSeek: Boolean,
    onClick: () -> Unit,
) {
    if (synced) {
        SyncedLyricLine(text = text, isActive = isActive, canSeek = canSeek, onClick = onClick)
    } else {
        PlainLyricLine(text = text)
    }
}

@Composable
private fun SyncedLyricLine(
    text: String,
    isActive: Boolean,
    canSeek: Boolean,
    onClick: () -> Unit,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    val emphasisSpec = remember(reducedMotion) {
        if (reducedMotion) snap<Float>() else tween(160, easing = FastOutSlowInEasing)
    }
    val scale by animateFloatAsState(
        if (isActive) 1f else 0.89f,
        animationSpec = emphasisSpec,
        label = "lyricEmphasis",
    )
    val color by animateColorAsState(
        targetValue = if (isActive) LenMusAccent else LenMusTextSecondary.copy(alpha = .74f),
        animationSpec = if (reducedMotion) snap<Color>() else tween(160, easing = FastOutSlowInEasing),
        label = "lyricLineColor",
    )
    val shape = RoundedCornerShape(LenMusRadius.lgIncreased)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, .5f)
            }
            .then(if (canSeek) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            text = text,
            style = LenMusType.titleLargeEmphasized,
            color = color,
        )
    }
}

@Composable
private fun PlainLyricLine(text: String) {
    val shape = RoundedCornerShape(LenMusRadius.lgIncreased)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp),
            color = LenMusText,
        )
    }
}

@Composable
private fun OffsetDock(
    scene: dev.chrisbanes.haze.HazeState,
    offsetMs: Long,
    onOffsetChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .fillMaxWidth().frostOverlay(RoundedCornerShape(LenMusRadius.xl), scene = scene),
        shape = RoundedCornerShape(LenMusRadius.xl),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { onOffsetChange(-500L) },
                modifier = Modifier.size(48.dp),
            ) {
                Text(
                    text = "−",
                    style = MaterialTheme.typography.titleLarge,
                    color = LenMusText,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = tr("Уменьшить сдвиг на 0,5 секунды")
                    },
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = tr("Сдвиг"),
                    style = MaterialTheme.typography.labelMedium,
                    color = LenMusTextSecondary,
                    maxLines = 1,
                )
                Text(
                    text = formatOffset(offsetMs),
                    style = LenMusType.titleSmallEmphasized.copy(fontFeatureSettings = "tnum"),
                    color = LenMusText,
                    maxLines = 1,
                )
            }
            IconButton(
                onClick = { onOffsetChange(500L) },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = LenMusIcons.Add,
                    contentDescription = tr("Увеличить сдвиг на 0,5 секунды"),
                    tint = LenMusText,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

private fun formatOffset(offsetMs: Long): String {
    val sign = if (offsetMs >= 0L) "+" else "−"
    val seconds = String.format(Locale.US, "%.1f", abs(offsetMs) / 1000.0)
    return tr("$sign$seconds с", "$sign$seconds s")
}
