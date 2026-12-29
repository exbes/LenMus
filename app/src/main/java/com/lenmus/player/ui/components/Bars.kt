package com.lenmus.player.ui.components

import com.lenmus.player.tr

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.lenmus.player.data.AppearanceSettings
import com.lenmus.player.data.MiniStyle
import com.lenmus.player.data.TabStyle
import com.lenmus.player.data.db.Track
import com.lenmus.player.playback.PlaybackUiState
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.*

enum class MainTab(private val russian: String) {
    VIDEO("Видео"), LIBRARY("Песни"), PLAYLISTS("Плейлисты"), FOLDERS("Папки"), ALBUMS("Альбомы"),
    ARTISTS("Исполнители"), GENRES("Жанры"), HOME("Главная");
    val label: String get() = tr(russian)
}

internal val defaultTabs = listOf(MainTab.PLAYLISTS, MainTab.LIBRARY, MainTab.FOLDERS, MainTab.ALBUMS, MainTab.ARTISTS, MainTab.VIDEO)

internal fun AppearanceSettings.orderedTabs(): List<MainTab> =
    visibleTabs.mapNotNull { name -> MainTab.entries.firstOrNull { it.name == name } }
        .distinct().takeIf { MainTab.LIBRARY in it } ?: defaultTabs

@Composable
fun MusicTabs(tabs: List<MainTab>, selected: MainTab, style: TabStyle, onSelect: (MainTab) -> Unit,
              onSearch: () -> Unit, onSettings: () -> Unit, swipeProgress: Float = 0f) {
    val reduced = rememberLenMusMotionReduced()
    val list = rememberLazyListState()
    val selectedIndex = tabs.indexOf(selected).coerceAtLeast(0)
    val swipe = swipeProgress.coerceIn(-1f, 1f)
    val neighborIndex = if (swipe > 0f) selectedIndex + 1 else selectedIndex - 1
    val effectiveSwipe = if (neighborIndex in tabs.indices) swipe else 0f
    val swipeAmount = kotlin.math.abs(effectiveSwipe)
    LaunchedEffect(selected, style, tabs) {
        val index = tabs.indexOf(selected).coerceAtLeast(0)
        androidx.compose.runtime.withFrameNanos { }

        val info = list.layoutInfo
        val visible = info.visibleItemsInfo.find { it.index == index }
        if (visible == null || visible.offset < 0 || visible.offset + visible.size > info.viewportEndOffset) {
            val target = if (visible != null && visible.offset >= 0) {
                val overflow = visible.offset + visible.size - info.viewportEndOffset
                if (reduced) list.dispatchRawDelta(overflow.toFloat())
                else list.animateScrollBy(overflow.toFloat())
                return@LaunchedEffect
            } else index
            if (reduced) list.scrollToItem(target) else list.animateScrollToItem(target)
        }
    }
    val fade = LenMusAccent.copy(alpha = if (LocalFrost.current == com.lenmus.player.data.Frost.OFF) 0f else if (LenMusIsDark) .06f else .03f).compositeOver(LenMusBg)
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp, horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        LazyRow(Modifier.weight(1f).selectableGroup().drawWithCache {
            val edge = Brush.horizontalGradient(listOf(Color.Transparent, fade), startX = size.width - 22.dp.toPx())
            onDrawWithContent { drawContent(); if (list.canScrollForward) drawRect(edge) }
        }, state = list,
            contentPadding = PaddingValues(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(tabs, key = { _, tab -> tab.name }) { index, tab ->
                val active = tab == selected
                val pills = style == TabStyle.PILLS
                // One synchronized progress drives ink, pill tint and the underline indicator.
                // During a horizontal swipe the highlight blends directly into the neighboring tab.
                val targetProgress = when {
                    active -> 1f - swipeAmount
                    index == neighborIndex -> swipeAmount
                    else -> 0f
                }
                val progress by animateFloatAsState(
                    targetProgress,
                    if (reduced || effectiveSwipe != 0f) {
                        snap()
                    } else {
                        tween(180, easing = FastOutSlowInEasing)
                    },
                    label = "tabFocus",
                )
                val ink = lerp(LenMusTextSecondary, LenMusAccent, progress)
                Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(15.dp))
                    .selectable(active, role = Role.Tab, onClick = { onSelect(tab) }),
                    contentAlignment = Alignment.Center) {
                    Text(tab.label, Modifier.background(if (pills) LenMusAccent.copy(alpha = .14f * progress)
                            else Color.Transparent, RoundedCornerShape(15.dp))
                        .padding(horizontal = if (pills) 13.dp else 11.dp, vertical = 10.dp),
                        style = LenMusType.titleMediumEmphasized,
                        color = ink, maxLines = 1)
                    if (!pills) Canvas(Modifier.align(Alignment.BottomCenter).size(28.dp, 2.dp)) {
                        if (progress > 0f) {
                            drawRoundRect(
                                color = ink,
                                size = Size(size.width * progress, size.height),
                                cornerRadius = CornerRadius(size.height / 2f),
                            )
                        }
                    }
                }
            }
        }
        IconButton(onClick = onSearch) { Icon(LenMusIcons.Search, tr("Поиск"), tint = LenMusText) }
        IconButton(onClick = onSettings) { Icon(LenMusIcons.Settings, tr("Настройки"), tint = LenMusText) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniPlayer(
    track: Track,
    playback: PlaybackUiState,
    appearance: AppearanceSettings,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    onRepeat: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ring = appearance.miniStyle == MiniStyle.RING
    val playing = playback.isPlaying
    val reduced = rememberLenMusMotionReduced()
    val progress = (playback.positionMs.toFloat() / playback.durationMs.coerceAtLeast(1)).coerceIn(0f, 1f)
    var dragging by remember { mutableStateOf(false) }
    var dragDx by remember { mutableStateOf(0f) }
    val dragOffset by animateFloatAsState(
        targetValue = if (dragging && !reduced) dragDx * .18f else 0f,
        animationSpec = if (reduced || dragging) snap() else tween(160, easing = FastOutSlowInEasing),
        label = "miniSwipe",
    )
    val dock = RoundedCornerShape(24.dp)
    val inactive = LenMusTextSecondary.copy(alpha = .26f)
    val accent = if (LenMusIsDark) LenMusAccent else MaterialTheme.colorScheme.onPrimaryFixedVariant
    val base = LenMusBg
    Surface(onClick = onOpen, modifier = modifier.drawWithCache {
        val scrim = Brush.verticalGradient(0f to Color.Transparent, .63f to base.copy(alpha = .3f), .89f to base)
        onDrawBehind { drawRect(scrim) }
    }.navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 8.dp, top = 4.dp)
        .fillMaxWidth().frostOverlay(dock).pointerInput(track.id, playback.hasNext, reduced) {
        val threshold = 56.dp.toPx()
        detectHorizontalDragGestures(
            onDragStart = {
                dragging = true
                dragDx = 0f
            },
            onDragCancel = {
                dragging = false
                dragDx = 0f
            },
            onDragEnd = {
                val distance = dragDx
                dragging = false
                dragDx = 0f
                if (distance < -threshold && playback.hasNext) onNext()
                if (distance > threshold) onPrevious()
            },
        ) { change, distance ->
            change.consume()
            dragDx = (dragDx + distance).coerceIn(-threshold * 2, threshold * 2)
        }
    },
        shape = dock, color = Color.Transparent, contentColor = LenMusText) {
        Column(
            Modifier
                .padding(horizontal = 11.dp, vertical = 10.dp)
                .graphicsLayer { translationX = dragOffset },
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(
                    targetState = track,
                    transitionSpec = {
                        if (reduced) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn(tween(170, easing = FastOutSlowInEasing)) togetherWith
                                fadeOut(tween(120, easing = FastOutSlowInEasing))
                        }
                    },
                    contentKey = { it.id },
                    modifier = Modifier.weight(1f),
                    label = "miniTrack",
                ) { shown ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Artwork(shown, Modifier.size(48.dp), corner = 14.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(shown.title, style = LenMusType.titleMediumEmphasized, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            Text(shown.displayArtist, style = MaterialTheme.typography.bodyMedium,
                                color = LenMusTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (appearance.miniRepeat) {
                    val one = playback.repeatMode == Player.REPEAT_MODE_ONE
                    val off = playback.repeatMode == Player.REPEAT_MODE_OFF
                    IconButton(onClick = onRepeat) {
                        Icon(if (one) LenMusIcons.RepeatOne else LenMusIcons.Repeat,
                            if (off) tr("Повтор выключен") else if (one) tr("Повтор трека") else tr("Повтор очереди"),
                            tint = if (off) LenMusText else accent)
                    }
                } else {
                    IconButton(onClick = onNext, enabled = playback.hasNext) {
                        Icon(LenMusIcons.SkipNext, tr("Следующий трек"))
                    }
                }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = onTogglePlay, modifier = Modifier.size(52.dp)) {
                    if (ring) Canvas(Modifier.size(42.dp)) {
                        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(inactive, -90f, 360f, false, style = stroke)
                        drawArc(accent, -90f, progress * 360f, false, style = stroke)
                    }
                    AnimatedContent(
                        targetState = playing,
                        transitionSpec = {
                            if (reduced) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (fadeIn(tween(150, easing = FastOutSlowInEasing)) +
                                    scaleIn(tween(150, easing = FastOutSlowInEasing), initialScale = 0.9f)) togetherWith
                                    (fadeOut(tween(120, easing = FastOutSlowInEasing)) +
                                        scaleOut(tween(150, easing = FastOutSlowInEasing), targetScale = 0.9f))
                            }
                        },
                        modifier = Modifier.size(28.dp),
                        contentAlignment = Alignment.Center,
                        label = "miniPlayPause",
                    ) { isPlaying ->
                        Icon(
                            if (isPlaying) LenMusIcons.Pause else LenMusIcons.Play,
                            if (isPlaying) tr("Пауза") else tr("Играть"),
                            Modifier.size(28.dp),
                            tint = accent,
                        )
                    }
                }
            }
            if (!ring) {
                Spacer(Modifier.height(14.dp))
                val line = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                if (appearance.miniStyle == MiniStyle.LINE) {
                    LinearProgressIndicator(progress = { progress }, modifier = line, color = accent, trackColor = inactive)
                } else {
                    val moving = playing && !reduced
                    LinearWavyProgressIndicator(progress = { progress }, modifier = line, color = accent,
                        trackColor = inactive, amplitude = { if (moving) 1f else 0f },
                        waveSpeed = if (moving) 14.dp else 0.dp)
                }
            }
        }
    }
}
