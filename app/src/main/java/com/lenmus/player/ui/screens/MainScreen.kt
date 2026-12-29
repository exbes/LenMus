package com.lenmus.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lenmus.player.ui.components.MusicTabs
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lenmus.player.ui.theme.frostPage
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.unit.IntOffset
import com.lenmus.player.data.MixKind
import com.lenmus.player.data.db.Track
import com.lenmus.player.playback.PlaybackUiState
import com.lenmus.player.ui.LibraryUiState
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.ScanUiState
import com.lenmus.player.ui.components.MainTab
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusEasing
import com.lenmus.player.ui.theme.LenMusMicroMs
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainScreen(
    viewModel: LenMusViewModel,
    library: LibraryUiState,
    playback: PlaybackUiState,
    scanState: ScanUiState,
    tabs: List<MainTab>,
    appearance: com.lenmus.player.data.AppearanceSettings,
    startTab: MainTab,
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMix: (MixKind) -> Unit,
    onOpenCollection: (type: String, key: String) -> Unit,
    onNewSmart: () -> Unit,
    onEditSmart: (Long) -> Unit,
    onTrackMenu: (Track, Long?) -> Unit,
) {
    BackHandler(enabled = selectedTab != startTab) {
        onSelectTab(startTab)
    }

    val reducedMotion = rememberLenMusMotionReduced()

    // Short, synchronized slide/fade for tab changes. Reduced motion drops the spatial slide and
    // keeps only a brief cross-fade.
    val spatialSpec: FiniteAnimationSpec<IntOffset> = if (reducedMotion) {
        snap()
    } else {
        tween(durationMillis = 220, easing = FastOutSlowInEasing)
    }
    val enterFadeSpec: FiniteAnimationSpec<Float> = if (reducedMotion) {
        tween(durationMillis = 150, easing = FastOutSlowInEasing)
    } else {
        tween(durationMillis = 180, easing = FastOutSlowInEasing)
    }
    val exitFadeSpec: FiniteAnimationSpec<Float> = if (reducedMotion) {
        tween(durationMillis = 100, easing = FastOutSlowInEasing)
    } else {
        tween(durationMillis = 140, easing = FastOutSlowInEasing)
    }

    val tabState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val swipeThresholdPx = with(LocalDensity.current) { 64.dp.toPx() }
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(0f) }
    var switching by remember { mutableStateOf(false) }
    LaunchedEffect(selectedTab) { switching = false }
    // Directly follows the finger while dragging; eases back if the gesture does not switch tabs.
    val swipeFraction by animateFloatAsState(
        targetValue = if (dragging && !reducedMotion) dragFraction else 0f,
        animationSpec = if (reducedMotion || dragging || switching) {
            snap()
        } else {
            tween(LenMusMicroMs, easing = LenMusEasing)
        },
        label = "tabSwipeFraction",
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostPage().statusBarsPadding(),
    ) {
        MusicTabs(
            tabs, selectedTab, appearance.tabStyle, onSelectTab, onOpenSearch, onOpenSettings,
            swipeProgress = swipeFraction,
        )
        AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier
                .weight(1f)
                .graphicsLayer { translationX = swipeFraction * swipeThresholdPx * .25f }
                .pointerInput(tabs, selectedTab, reducedMotion, swipeThresholdPx) {
                val threshold = 64.dp.toPx()
                var shift = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        shift = 0f
                        dragging = true
                        switching = false
                        dragFraction = 0f
                    },
                    onDragCancel = {
                        dragging = false
                        dragFraction = 0f
                        shift = 0f
                    },
                    onDragEnd = {
                        val distance = shift
                        dragging = false
                        dragFraction = 0f
                        shift = 0f
                        val delta = when {
                            distance < -threshold -> 1
                            distance > threshold -> -1
                            else -> 0
                        }
                        if (delta != 0) {
                            tabs.getOrNull(tabs.indexOf(selectedTab) + delta)?.let { target ->
                                switching = true
                                onSelectTab(target)
                            }
                        }
                    },
                ) { change, dx ->
                    change.consume()
                    shift = (shift + dx).coerceIn(-threshold * 2, threshold * 2)
                    dragFraction = (shift / threshold).coerceIn(-1f, 1f)
                }
            },
            transitionSpec = {
                val forward = tabs.indexOf(targetState) > tabs.indexOf(initialState)
                val sizeTransform = SizeTransform(clip = false)
                if (reducedMotion) {
                    (fadeIn(animationSpec = enterFadeSpec) togetherWith
                        fadeOut(animationSpec = exitFadeSpec)) using sizeTransform
                } else {
                    val enter = slideInHorizontally(
                        animationSpec = spatialSpec,
                        initialOffsetX = { width -> ((if (forward) 1 else -1) * width * 0.22f).toInt() },
                    ) + fadeIn(animationSpec = enterFadeSpec)
                    val exit = slideOutHorizontally(
                        animationSpec = spatialSpec,
                        targetOffsetX = { width -> ((if (forward) -1 else 1) * width * 0.16f).toInt() },
                    ) + fadeOut(animationSpec = exitFadeSpec)
                    (enter togetherWith exit) using sizeTransform
                }
            },
            label = "mainTabContent",
        ) { tab ->
            tabState.SaveableStateProvider(tab.name) {
                when (tab) {
                    MainTab.VIDEO -> VideoScreen()
                    MainTab.HOME -> HomeScreen(
                        viewModel = viewModel,
                        library = library,
                        playback = playback,
                        scanState = scanState,
                        onOpenMix = onOpenMix,
                        onTrackMenu = onTrackMenu,
                    )

                    MainTab.LIBRARY, MainTab.ALBUMS, MainTab.ARTISTS, MainTab.GENRES -> LibraryScreen(
                        section = tab,
                        appearance = appearance,
                        onOpenGenre = { onOpenCollection("genre", it) },
                        viewModel = viewModel,
                        library = library,
                        playback = playback,
                        scanState = scanState,
                        onOpenAlbum = { onOpenCollection("album", it) },
                        onOpenArtist = { onOpenCollection("artist", it) },
                        onTrackMenu = onTrackMenu,
                    )

                    MainTab.FOLDERS -> FoldersScreen(
                        viewModel = viewModel,
                        library = library,
                        onOpenFolder = { onOpenCollection("folder", it) },
                    )

                    MainTab.PLAYLISTS -> PlaylistsScreen(
                        viewModel = viewModel,
                        library = library,
                        onOpenMix = onOpenMix,
                        onOpenSmart = { onOpenCollection("smart", it.toString()) },
                        onOpenLibrary = { onSelectTab(MainTab.LIBRARY) },
                        onNewSmart = onNewSmart,
                        onEditSmart = onEditSmart,
                        onOpenPlaylist = { onOpenCollection("playlist", it.toString()) },
                    )
                }
            }
        }
    }
}
