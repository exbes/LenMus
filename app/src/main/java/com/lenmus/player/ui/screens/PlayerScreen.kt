@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.lenmus.player.ui.screens

import com.lenmus.player.ui.components.FrostDialog
import com.lenmus.player.ui.components.FrostMenu
import com.lenmus.player.tr

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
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
import com.lenmus.player.ui.components.FrostChip
import com.lenmus.player.ui.components.FrostSlider
import com.lenmus.player.ui.components.FrostSwitch
import com.lenmus.player.ui.theme.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.lenmus.player.data.db.Track
import com.lenmus.player.playback.PlaybackUiState
import com.lenmus.player.playback.SleepTimerState
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.components.AccentButton
import com.lenmus.player.ui.components.Artwork
import com.lenmus.player.ui.components.formatDuration
import com.lenmus.player.ui.components.formatSleepRemaining
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusOnAccent
import com.lenmus.player.ui.theme.LenMusOnPrimaryContainer
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusOutlineVariant
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusSurface
import com.lenmus.player.ui.theme.LenMusSurfaceHigh
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusTextTertiary
import com.lenmus.player.ui.theme.LenMusEasing
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.pressScale
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced
import com.lenmus.player.ui.theme.rememberLenMusMotionSpecs

/** Diameter of the circular primary transport button. */
private val PlayButtonSize = 72.dp

@Composable
fun PlayerScreen(
    viewModel: LenMusViewModel,
    appearance: com.lenmus.player.data.AppearanceSettings,
    track: Track?,
    playback: PlaybackUiState,
    sleepTimer: SleepTimerState,
    onBack: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepSheet: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEditTags: () -> Unit,
) {
    val playing = playback.isPlaying
    var stylePicker by remember { mutableStateOf(false) }
    if (stylePicker) {
        FrostDialog(
            onDismissRequest = { stylePicker = false },
            title = { Text(tr("Оформление плеера")) },
            text = {
                Column {
                    com.lenmus.player.data.PlayerArt.entries.forEach { option ->
                        androidx.compose.material3.TextButton(
                            onClick = { viewModel.setArt(option); stylePicker = false },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(option.label, Modifier.weight(1f), color = LenMusText)
                            if (appearance.playerArt == option) Icon(LenMusIcons.Check, null, tint = LenMusAccent)
                        }
                    }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { stylePicker = false }) {
                Text(tr("Закрыть"), color = LenMusText)
            } },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .frostPage(),
    ) {
        val frost = appearance.frost.strength
        val backdrop = appearance.playerPhoto ?: track?.artworkUri
        if (backdrop != null && (glassEnabled || appearance.playerPhoto != null)) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val image = remember(context, backdrop) {
                coil3.request.ImageRequest.Builder(context).data(backdrop).size(420).build()
            }
            coil3.compose.AsyncImage(model = image, contentDescription = null,
                modifier = Modifier.fillMaxSize().alpha(if (glassEnabled) frost + .10f else .12f)
                    .scale(1.14f).softFocus(if (appearance.playerPhoto != null) 18.dp else 42.dp),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            Spacer(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(LenMusBg.copy(alpha = .65f), Color.Transparent, LenMusBg.copy(alpha = .4f)))))
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            PlayerHeader(
                hasTrack = track != null,
                onStyle = { stylePicker = true },
                onBack = onBack,
                onAddToPlaylist = onAddToPlaylist,
                onEditTags = onEditTags,
                modifier = Modifier.padding(horizontal = 12.dp),
            )

            if (track == null) {
                NoTrackState(
                    onBack = onBack,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 72.dp),
                )
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val wide = maxWidth >= 640.dp && maxWidth > maxHeight
                    val artSide = if (wide) {
                        minOf(maxWidth * .42f, maxHeight - 24.dp, 460.dp)
                    } else {
                        minOf(maxWidth - 56.dp, maxHeight - 377.dp, 428.dp)
                    }.coerceAtLeast(144.dp)
                    val cover: @Composable () -> Unit = {
                        ArtworkSwitcher(
                            track = track, artSide = artSide, art = appearance.playerArt, playing = playing,
                            hasNext = playback.hasNext,
                            onNext = viewModel::next, onPrevious = viewModel::previous,
                        )
                    }
                    val controls: @Composable () -> Unit = {
                        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth()
                            .matte(RoundedCornerShape(26.dp)).padding(horizontal = if (wide) 12.dp else 18.dp,
                                vertical = if (wide) 10.dp else 16.dp)) {
                            TrackInfo(
                                compact = wide,
                                track = track,
                                onToggleFavorite = { viewModel.toggleFavorite(track.id) },
                            )

                            Spacer(Modifier.height(if (wide) 0.dp else 8.dp))
                            SeekBlock(
                                trackId = track.id,
                                positionMs = playback.positionMs,
                                durationMs = maxOf(playback.durationMs, track.durationMs),
                                onSeek = viewModel::seekTo,
                            )

                            Spacer(Modifier.height(if (wide) 0.dp else 8.dp))
                            TransportRow(
                                playing = playing,
                                shuffle = playback.shuffle,
                                repeatMode = playback.repeatMode,
                                hasNext = playback.hasNext,
                                onToggleShuffle = viewModel::toggleShuffle,
                                onPrevious = viewModel::previous,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onNext = viewModel::next,
                                onCycleRepeatMode = viewModel::cycleRepeatMode,
                            )

                            Spacer(Modifier.height(if (wide) 8.dp else 16.dp))
                            PlayerActions(
                                sleepTimer = sleepTimer,
                                onOpenLyrics = onOpenLyrics,
                                onOpenQueue = onOpenQueue,
                                onOpenSleepSheet = onOpenSleepSheet,
                            )
                        }
                    }
                    if (wide) {
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            cover()
                            Column(Modifier.widthIn(max = 480.dp).weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                                controls()
                            }
                        }
                    } else {
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically),
                        ) {
                            cover()
                            controls()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtworkSwitcher(
    track: Track,
    artSide: Dp,
    art: com.lenmus.player.data.PlayerArt,
    playing: Boolean,
    hasNext: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    val fadeSpec = remember(reducedMotion) {
        if (reducedMotion) snap<Float>() else tween(170, easing = FastOutSlowInEasing)
    }
    val settleSpec = remember(reducedMotion) {
        if (reducedMotion) snap<Float>() else tween(180, easing = FastOutSlowInEasing)
    }

    var drag by remember(track.id) { mutableStateOf(0f) }
    var dragging by remember(track.id) { mutableStateOf(false) }
    // While dragging, the layer follows the finger with snap specs (no lag); on release it eases
    // back to rest. Reduced motion keeps the cover stationary.
    val displacement by animateFloatAsState(
        targetValue = if (dragging && !reducedMotion) drag * .32f else 0f,
        animationSpec = if (reducedMotion || dragging) {
            snap()
        } else {
            tween(160, easing = FastOutSlowInEasing)
        },
        label = "coverDisplacement",
    )

    // Cross-fade and gently settle the cover art when the track changes, keyed by id + URI so the
    // outgoing cover keeps showing the previous artwork during the transition. Snapped when
    // motion is reduced.
    AnimatedContent(
        targetState = track.id to track.artworkUri,
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                (fadeIn(animationSpec = fadeSpec) +
                    scaleIn(animationSpec = settleSpec, initialScale = 0.97f)) togetherWith
                    (fadeOut(animationSpec = fadeSpec) +
                        scaleOut(animationSpec = settleSpec, targetScale = 0.97f))
            }
        },
        modifier = Modifier
            .width(artSide)
            .aspectRatio(1f)
            .graphicsLayer { translationX = displacement }
            .pointerInput(track.id, hasNext) {
                val threshold = 56.dp.toPx()
                drag = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragging = true
                        drag = 0f
                    },
                    onDragCancel = {
                        dragging = false
                        drag = 0f
                    },
                    onDragEnd = {
                        val distance = drag
                        dragging = false
                        drag = 0f
                        if (distance < -threshold && hasNext) onNext()
                        if (distance > threshold) onPrevious()
                    },
                ) { change, dx ->
                    change.consume()
                    drag = (drag + dx).coerceIn(-threshold * 2, threshold * 2)
                }
            },
        contentAlignment = Alignment.Center,
        label = "playerArtwork",
    ) { artwork ->
        PlaybackArt(art, artwork.second, playing, artwork.first.hashCode())
    }
}

@Composable
private fun TrackInfo(
    compact: Boolean,
    track: Track,
    onToggleFavorite: () -> Unit,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (compact) 0.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = track,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(tween(170, easing = LenMusEasing)) togetherWith
                        fadeOut(tween(120, easing = LenMusEasing))
                }
            },
            contentKey = { it.id },
            modifier = Modifier.weight(1f),
            label = "playerTrackInfo",
        ) { shown ->
            Column {
                Text(
                    text = shown.title,
                    style = if (compact) LenMusType.titleLargeEmphasized else LenMusType.headlineSmallEmphasized,
                    color = LenMusText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = shown.displayArtist,
                    style = MaterialTheme.typography.bodyLarge,
                    color = LenMusTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!shown.album.isNullOrBlank()) Text(
                    text = shown.displayAlbum,
                    style = MaterialTheme.typography.bodySmall,
                    color = LenMusTextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        FavoriteButton(
            favorite = track.favorite,
            onClick = onToggleFavorite,
        )
    }
}

@Composable
private fun TransportRow(
    playing: Boolean,
    shuffle: Boolean,
    repeatMode: Int,
    hasNext: Boolean,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeatMode: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TransportToggle(
            active = shuffle,
            icon = LenMusIcons.Shuffle,
            contentDescription = if (shuffle) tr("Выключить перемешивание") else tr("Перемешивать"),
            onClick = onToggleShuffle,
        )
        IconButton(
            onClick = onPrevious,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = LenMusIcons.SkipPrevious,
                contentDescription = tr("Предыдущий трек"),
                tint = LenMusText,
                modifier = Modifier.size(32.dp),
            )
        }
        PlayPauseButton(
            playing = playing,
            onClick = onTogglePlayPause,
        )
        IconButton(
            onClick = onNext,
            enabled = hasNext,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = LenMusIcons.SkipNext,
                contentDescription = tr("Следующий трек"),
                tint = if (hasNext) LenMusText else LenMusTextTertiary,
                modifier = Modifier.size(32.dp),
            )
        }
        TransportToggle(
            active = repeatMode != Player.REPEAT_MODE_OFF,
            icon = if (repeatMode == Player.REPEAT_MODE_ONE) {
                LenMusIcons.RepeatOne
            } else {
                LenMusIcons.Repeat
            },
            contentDescription = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> tr("Повтор одного трека")
                Player.REPEAT_MODE_ALL -> tr("Повтор очереди")
                else -> tr("Повтор выключен")
            },
            onClick = onCycleRepeatMode,
        )
    }
}

@Composable
private fun PlayerActions(
    sleepTimer: SleepTimerState,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepSheet: () -> Unit,
) {
    val sleepActive = sleepTimer != SleepTimerState.Off
    val sleepLabel = when (sleepTimer) {
        SleepTimerState.Off -> tr("Таймер")
        is SleepTimerState.Timed -> formatSleepRemaining(sleepTimer.remainingMs)
        SleepTimerState.EndOfTrack -> tr("До конца")
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PlayerActionButton(
            icon = LenMusIcons.Lyrics,
            label = tr("Текст"),
            active = false,
            onClick = onOpenLyrics,
            modifier = Modifier.weight(1f),
        )
        PlayerActionButton(
            icon = LenMusIcons.Queue,
            label = tr("Очередь"),
            active = false,
            onClick = onOpenQueue,
            modifier = Modifier.weight(1f),
        )
        PlayerActionButton(
            icon = if (sleepActive) LenMusIcons.Sleep else LenMusIcons.Timer,
            label = sleepLabel,
            active = sleepActive,
            onClick = onOpenSleepSheet,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun NoTrackState(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val heroShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(heroShape)
                .background(LenMusPrimaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = LenMusIcons.MusicNote,
                contentDescription = null,
                tint = LenMusOnPrimaryContainer,
                modifier = Modifier.size(44.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = tr("Ничего не играет"),
            style = LenMusType.headlineSmallEmphasized,
            color = LenMusText,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = tr("Выберите трек в библиотеке — он появится здесь."),
            style = MaterialTheme.typography.bodyMedium,
            color = LenMusTextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        AccentButton(
            text = tr("Назад"),
            onClick = onBack,
        )
    }
}

@Composable
private fun PlayerHeader(
    hasTrack: Boolean,
    onStyle: () -> Unit,
    onBack: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEditTags: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var showSound by remember { mutableStateOf(false) }
    if (showSound) SoundSheet { showSound = false }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(48.dp),
        ) {
            Icon(
                imageVector = LenMusIcons.ChevronDown,
                contentDescription = tr("Свернуть плеер"),
                tint = LenMusTextSecondary,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = tr("Сейчас играет"),
            style = LenMusType.titleMediumEmphasized,
            color = LenMusText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 92.dp),
        )
        if (hasTrack) {
            IconButton(onClick = { showSound = true }, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 46.dp)) {
                Icon(LenMusIcons.Equalizer, tr("Эквалайзер"), tint = LenMusAccent)
            }
            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = LenMusIcons.More,
                        contentDescription = tr("Ещё"),
                        tint = LenMusTextSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                FrostMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = RoundedCornerShape(LenMusRadius.lg),
                ) {
                    DropdownMenuItem(
                        text = { Text(tr("Оформление плеера"), color = LenMusText) },
                        leadingIcon = { Icon(LenMusIcons.Palette, null, tint = LenMusTextSecondary) },
                        onClick = { menuExpanded = false; onStyle() },
                    )
                    if (context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
                        DropdownMenuItem(
                            text = { Text(tr("Плавающее окно"), color = LenMusText) },
                            leadingIcon = { Icon(LenMusIcons.Image, null, tint = LenMusTextSecondary) },
                            onClick = {
                                menuExpanded = false
                                context.startActivity(android.content.Intent(context, com.lenmus.player.MediaWindow::class.java))
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = tr("Добавить в плейлист"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LenMusText,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = LenMusIcons.PlaylistAdd,
                                contentDescription = null,
                                tint = LenMusTextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onAddToPlaylist()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = tr("Изменить теги"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LenMusText,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = LenMusIcons.Edit,
                                contentDescription = null,
                                tint = LenMusTextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onEditTags()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SeekBlock(
    trackId: Long,
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
) {
    var dragValue by remember(trackId) { mutableStateOf<Float?>(null) }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val sliderPosition = (dragValue ?: positionMs.toFloat()).coerceIn(0f, safeDuration.toFloat())
    val timeStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(formatDuration(sliderPosition.toLong()), style = timeStyle, color = LenMusText, maxLines = 1)
        FrostSlider(
            value = sliderPosition,
            onValueChange = { dragValue = it },
            onValueChangeFinished = {
                val target = dragValue
                dragValue = null
                if (target != null) onSeek(target.toLong())
            },
            modifier = Modifier.weight(1f).semantics { contentDescription = tr("Позиция в треке") },
            timeline = true,
            enabled = durationMs > 0L,
            valueRange = 0f..safeDuration.toFloat(),
        )
        Text(formatDuration(durationMs), style = timeStyle, color = LenMusTextSecondary, maxLines = 1)
    }
}

@Composable
private fun PlayPauseButton(
    playing: Boolean,
    onClick: () -> Unit,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberLenMusMotionSpecs<Float>()

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier
            .size(PlayButtonSize)
            .pressScale(interactionSource = interaction, pressedScale = 0.97f),
        shape = CircleShape,
        color = LenMusAccent,
        contentColor = LenMusOnAccent,
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = playing,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (fadeIn(animationSpec = motion.fastEffects) +
                            scaleIn(animationSpec = motion.fastSpatial, initialScale = 0.9f)) togetherWith
                            (fadeOut(animationSpec = motion.fastEffects) +
                                scaleOut(animationSpec = motion.fastSpatial, targetScale = 0.9f))
                    }
                },
                contentAlignment = Alignment.Center,
                label = "playerPlayPause",
            ) { isPlaying ->
                Icon(
                    imageVector = if (isPlaying) LenMusIcons.Pause else LenMusIcons.Play,
                    contentDescription = if (isPlaying) tr("Пауза") else tr("Играть"),
                    tint = LenMusOnAccent,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
    }
}

@Composable
private fun TransportToggle(
    active: Boolean,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    val motion = rememberLenMusMotionSpecs<Color>()
    val container by animateColorAsState(
        targetValue = if (active) LenMusPrimaryContainer else Color.Transparent,
        animationSpec = motion.fastEffects,
        label = "transportToggleContainer",
    )
    val content by animateColorAsState(
        targetValue = if (active) LenMusAccent else LenMusTextSecondary,
        animationSpec = motion.fastEffects,
        label = "transportToggleContent",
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
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (fadeIn(tween(150, easing = LenMusEasing)) +
                        scaleIn(tween(150, easing = LenMusEasing), initialScale = 0.9f)) togetherWith
                        (fadeOut(tween(100, easing = LenMusEasing)) +
                            scaleOut(tween(150, easing = LenMusEasing), targetScale = 0.9f))
                }
            },
            contentAlignment = Alignment.Center,
            label = "transportToggleIcon",
        ) { shownIcon ->
            Icon(
                imageVector = shownIcon,
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun FavoriteButton(
    favorite: Boolean,
    onClick: () -> Unit,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    val colorMotion = rememberLenMusMotionSpecs<Color>()
    val iconMotion = rememberLenMusMotionSpecs<Float>()
    val container by animateColorAsState(
        targetValue = if (favorite) LenMusAccent.copy(alpha = .12f) else Color.Transparent,
        animationSpec = colorMotion.fastEffects,
        label = "favoriteContainer",
    )
    val content by animateColorAsState(
        targetValue = if (favorite) LenMusAccent else LenMusTextSecondary,
        animationSpec = colorMotion.fastEffects,
        label = "favoriteContent",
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
        AnimatedContent(
            targetState = favorite,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (fadeIn(animationSpec = iconMotion.fastEffects) +
                        scaleIn(animationSpec = iconMotion.fastSpatial, initialScale = 0.9f)) togetherWith
                        (fadeOut(animationSpec = iconMotion.fastEffects) +
                            scaleOut(animationSpec = iconMotion.fastSpatial, targetScale = 0.9f))
                }
            },
            contentAlignment = Alignment.Center,
            label = "favoriteIcon",
        ) { isFavorite ->
            Icon(
                imageVector = if (isFavorite) LenMusIcons.Favorite else LenMusIcons.FavoriteBorder,
                contentDescription = if (isFavorite) tr("Убрать из любимых") else tr("В любимые"),
                tint = content,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun PlayerActionButton(
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberLenMusMotionSpecs<Color>()
    val container by animateColorAsState(
        targetValue = if (active) LenMusPrimaryContainer else LenMusText.copy(alpha = .052f),
        animationSpec = motion.fastEffects,
        label = "actionButtonContainer",
    )
    val content by animateColorAsState(
        targetValue = if (active) LenMusOnSecondaryContainer else LenMusText,
        animationSpec = motion.fastEffects,
        label = "actionButtonContent",
    )

    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = shape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = container,
            contentColor = content,
        ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(21.dp))
            Spacer(Modifier.height(3.dp))
            Text(label, style = MaterialTheme.typography.labelMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
