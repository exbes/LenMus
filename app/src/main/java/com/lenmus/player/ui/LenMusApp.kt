package com.lenmus.player.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lenmus.player.LenMusApplication
import com.lenmus.player.SharedTextInbox
import com.lenmus.player.tr
import com.lenmus.player.data.AppearanceSettings
import com.lenmus.player.data.db.Track
import com.lenmus.player.ui.components.AddToPlaylistSheet
import com.lenmus.player.ui.components.MainTab
import com.lenmus.player.ui.components.orderedTabs
import com.lenmus.player.ui.components.MiniPlayer
import com.lenmus.player.ui.components.SleepTimerSheet
import com.lenmus.player.ui.components.TrackMenuSheet
import com.lenmus.player.ui.screens.CollectionScreen
import com.lenmus.player.ui.screens.LyricsScreen
import com.lenmus.player.ui.screens.MainScreen
import com.lenmus.player.ui.screens.PermissionScreen
import com.lenmus.player.ui.screens.PlayerScreen
import com.lenmus.player.ui.screens.QueueScreen
import com.lenmus.player.ui.screens.SearchScreen
import com.lenmus.player.ui.screens.SettingsScreen
import com.lenmus.player.ui.screens.SmartPlaylistEditorScreen
import com.lenmus.player.ui.screens.TagEditorScreen
import com.lenmus.player.ui.theme.LocalDockInsets
import com.lenmus.player.ui.theme.sceneSource
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusInverseOnSurface
import com.lenmus.player.ui.theme.LenMusInversePrimary
import com.lenmus.player.ui.theme.LenMusInverseSurface
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusTheme
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced
import com.lenmus.player.util.hasAudioPermission
import com.lenmus.player.util.requiredAudioPermissions
import kotlinx.coroutines.flow.map

private const val ROUTE_MAIN = "main"
private const val ROUTE_PLAYER = "player"
private const val ROUTE_QUEUE = "queue"
private const val ROUTE_SEARCH = "search"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_COLLECTION = "collection/{type}/{key}"
private const val ROUTE_LYRICS = "lyrics/{trackId}"
private const val ROUTE_TAG_EDITOR = "tagEditor/{trackId}"
private const val ROUTE_SMART_EDITOR = "smartEditor/{playlistId}"

private const val NAV_APPEAR_MS = 240
private const val NAV_DISAPPEAR_MS = 180

private data class TrackMenuTarget(
    val trackId: Long,
    val playlistContextId: Long?,
)

private fun encodeArg(raw: String): String {
    if (raw.isEmpty()) return "~"
    return Base64.encodeToString(
        raw.toByteArray(Charsets.UTF_8),
        Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
    )
}

private fun decodeArg(encoded: String): String {
    if (encoded == "~") return ""
    return runCatching {
        String(
            Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING),
            Charsets.UTF_8,
        )
    }.getOrDefault("")
}

private fun collectionRoute(type: String, key: String): String = "collection/$type/${encodeArg(key)}"
private fun lyricsRoute(trackId: Long): String = "lyrics/$trackId"
private fun tagEditorRoute(trackId: Long): String = "tagEditor/$trackId"
private fun smartEditorRoute(playlistId: Long): String = "smartEditor/$playlistId"

@Composable
fun LenMusApp() {
    val context = LocalContext.current
    val viewModel: LenMusViewModel = viewModel()
    val settings = remember(context) {
        (context.applicationContext as LenMusApplication).container.settings
    }
    // Null until DataStore emits: lets us apply the saved start tab without a Home flash.
    val appearanceFlow = remember(settings) {
        settings.appearance.map<AppearanceSettings, AppearanceSettings?> { it }
    }
    val loadedAppearance by appearanceFlow.collectAsStateWithLifecycle(initialValue = null)
    val appearance = loadedAppearance ?: AppearanceSettings()
    var hasPermission by remember { mutableStateOf(hasAudioPermission(context)) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        permissionRequested = true
        hasPermission = hasAudioPermission(context)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = hasAudioPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LenMusTheme(
        accent = appearance.accent,
        frost = appearance.frost,
        themeMode = appearance.themeMode,
        amoledBlack = appearance.amoledBlack,
        deepGray = appearance.deepGray,
        motion = appearance.motion,
        coverStyle = appearance.coverStyle,
        listDensity = appearance.listDensity,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LenMusBg),
        ) {
            // Wait for the stored appearance before drawing content: otherwise the first frames
            // would flash the default SYSTEM theme before DataStore emits the saved theme mode.
            val loaded = loadedAppearance
            if (loaded != null) {
                LenMusGateContent(
                    hasPermission = hasPermission,
                    permissionRequested = permissionRequested,
                    viewModel = viewModel,
                    loadedAppearance = loaded,
                    onRequest = { permissionLauncher.launch(requiredAudioPermissions()) },
                    onOpenSettings = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        )
                        runCatching { context.startActivity(intent) }
                    },
                )
            }
        }
    }
}

@Composable
private fun LenMusGateContent(
    hasPermission: Boolean,
    permissionRequested: Boolean,
    viewModel: LenMusViewModel,
    loadedAppearance: AppearanceSettings,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    AnimatedContent(
        targetState = hasPermission,
        transitionSpec = {
            val appear = if (reducedMotion) 180 else NAV_APPEAR_MS
            // Keep the outgoing screen opaque until the incoming fade covers it: no dark dip.
            fadeIn(tween(appear, easing = FastOutSlowInEasing)) togetherWith
                fadeOut(tween(1, delayMillis = appear - 1))
        },
        label = "permissionGate",
    ) { granted ->
        if (granted) {
            LaunchedEffect(Unit) { viewModel.onPermissionGranted() }
            LenMusNavigation(viewModel, loadedAppearance)
        } else {
            PermissionScreen(
                denied = permissionRequested,
                onRequest = onRequest,
                onOpenSettings = onOpenSettings,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LenMusNavigation(
    viewModel: LenMusViewModel,
    loadedAppearance: AppearanceSettings,
) {
    val navController = rememberNavController()
    val library by viewModel.library.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()

    val tabs = remember(loadedAppearance.visibleTabs) { loadedAppearance.orderedTabs() }
    val startTab = tabs.firstOrNull { it.name == loadedAppearance.startTab } ?: tabs.first()
    var selectedTabName by rememberSaveable { mutableStateOf(startTab.name) }
    val selectedTab = tabs.firstOrNull { it.name == selectedTabName } ?: startTab
    val reducedMotion = rememberLenMusMotionReduced()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route ?: ROUTE_MAIN
    val currentTrack = playback.currentId?.let { library.allTracksById[it] }
    val showRootBottomBar = route == ROUTE_MAIN || route == ROUTE_COLLECTION

    var miniTrack by remember { mutableStateOf<Track?>(null) }
    LaunchedEffect(currentTrack) {
        if (currentTrack != null) miniTrack = currentTrack
    }

    val pendingSharedText by SharedTextInbox.pending.collectAsStateWithLifecycle()
    LaunchedEffect(pendingSharedText, currentTrack?.id, library.tracks.size) {
        val text = pendingSharedText ?: return@LaunchedEffect
        val target = currentTrack ?: library.lastTrackId?.let { library.allTracksById[it] }
        if (target != null) {
            SharedTextInbox.consume()
            val saved = viewModel.saveLyricsOverride(target, text, tr("Поделились"))
            if (saved) {
                navController.navigate(lyricsRoute(target.id)) { launchSingleTop = true }
            }
        } else if (library.tracks.isNotEmpty()) {
            SharedTextInbox.consume()
            viewModel.showMessage(tr("Включите трек, чтобы привязать текст песни"))
        }
    }

    var menuTarget by remember { mutableStateOf<TrackMenuTarget?>(null) }
    var addToPlaylistTrackId by remember { mutableStateOf<Long?>(null) }
    var showSleepSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    val openCollection: (String, String) -> Unit = { type, key ->
        navController.navigate(collectionRoute(type, key))
    }
    val trackMenuHandler: (Track, Long?) -> Unit = { track, playlistId ->
        menuTarget = TrackMenuTarget(track.id, playlistId)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = LenMusBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(LenMusRadius.md),
                    containerColor = LenMusInverseSurface,
                    contentColor = LenMusInverseOnSurface,
                    actionColor = LenMusInversePrimary,
                )
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = showRootBottomBar,
                enter = if (reducedMotion) {
                    fadeIn(tween(180, easing = FastOutSlowInEasing))
                } else {
                    slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = tween(NAV_APPEAR_MS, easing = FastOutSlowInEasing),
                    ) + fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing))
                },
                exit = if (reducedMotion) {
                    fadeOut(tween(140, easing = FastOutSlowInEasing))
                } else {
                    slideOutVertically(
                        animationSpec = tween(NAV_DISAPPEAR_MS, easing = FastOutSlowInEasing),
                    ) + fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing))
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (currentTrack == null) Modifier.navigationBarsPadding() else Modifier),
                ) {
                    AnimatedVisibility(
                        visible = currentTrack != null,
                        enter = if (reducedMotion) {
                            fadeIn(tween(180, easing = FastOutSlowInEasing))
                        } else {
                            expandVertically(
                                animationSpec = tween(NAV_APPEAR_MS, easing = FastOutSlowInEasing),
                            ) + fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing))
                        },
                        exit = if (reducedMotion) {
                            fadeOut(tween(140, easing = FastOutSlowInEasing))
                        } else {
                            shrinkVertically(
                                animationSpec = tween(NAV_DISAPPEAR_MS, easing = FastOutSlowInEasing),
                            ) + fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing))
                        },
                    ) {
                        val track = currentTrack ?: miniTrack
                        if (track != null) {
                            MiniPlayer(
                                track = track,
                                playback = playback,
                                onOpen = { navController.navigate(ROUTE_PLAYER) { launchSingleTop = true } },
                                onTogglePlay = viewModel::togglePlayPause,
                                onNext = viewModel::next,
                                onPrevious = viewModel::previous,
                                appearance = loadedAppearance,
                                onRepeat = viewModel::cycleRepeatMode,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        androidx.compose.runtime.CompositionLocalProvider(LocalDockInsets provides innerPadding) {
        NavHost(
            navController = navController,
            startDestination = ROUTE_MAIN,
            modifier = Modifier
                .fillMaxSize()
                .sceneSource(),
            enterTransition = {
                if (reducedMotion) {
                    fadeIn(tween(NAV_APPEAR_MS, easing = FastOutSlowInEasing))
                } else {
                    val target = targetState.destination.route.orEmpty()
                    val direction = if (target == ROUTE_PLAYER) {
                        AnimatedContentTransitionScope.SlideDirection.Up
                    } else {
                        AnimatedContentTransitionScope.SlideDirection.Start
                    }
                    slideIntoContainer(
                        towards = direction,
                        animationSpec = tween(NAV_APPEAR_MS, easing = FastOutSlowInEasing),
                    )
                }
            },
            exitTransition = {
                if (reducedMotion) {
                    // Hold the outgoing screen under the fade so the page background never shows.
                    fadeOut(tween(1, delayMillis = NAV_APPEAR_MS - 1))
                } else {
                    val target = targetState.destination.route.orEmpty()
                    if (target == ROUTE_PLAYER) {
                        // Keep the outgoing screen opaque beneath the rising player: no empty-bg flash.
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Up,
                            animationSpec = tween(NAV_APPEAR_MS, easing = FastOutSlowInEasing),
                            targetOffset = { (it * 0.12f).toInt() },
                        )
                    } else {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(NAV_DISAPPEAR_MS, easing = FastOutSlowInEasing),
                            targetOffset = { (it * 0.22f).toInt() },
                        )
                    }
                }
            },
            popEnterTransition = {
                if (reducedMotion) {
                    fadeIn(tween(NAV_APPEAR_MS, easing = FastOutSlowInEasing))
                } else {
                    val initial = initialState.destination.route.orEmpty()
                    if (initial == ROUTE_PLAYER) {
                        // The main screen is already opaque underneath the player sliding away.
                        EnterTransition.None
                    } else {
                        slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(NAV_APPEAR_MS, easing = FastOutSlowInEasing),
                        )
                    }
                }
            },
            popExitTransition = {
                if (reducedMotion) {
                    fadeOut(tween(1, delayMillis = NAV_APPEAR_MS - 1))
                } else {
                    val initial = initialState.destination.route.orEmpty()
                    if (initial == ROUTE_PLAYER) {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Down,
                            animationSpec = tween(NAV_DISAPPEAR_MS, easing = FastOutSlowInEasing),
                        )
                    } else {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(NAV_DISAPPEAR_MS, easing = FastOutSlowInEasing),
                            targetOffset = { (it * 0.22f).toInt() },
                        )
                    }
                }
            },
        ) {
            composable(ROUTE_MAIN) {
                MainScreen(
                    viewModel = viewModel,
                    library = library,
                    playback = playback,
                    scanState = scanState,
                    appearance = loadedAppearance,
                    tabs = tabs,
                    startTab = startTab,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTabName = it.name },
                    onOpenSearch = { navController.navigate(ROUTE_SEARCH) { launchSingleTop = true } },
                    onOpenSettings = { navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true } },
                    onOpenMix = { kind -> openCollection("mix", kind.key) },
                    onOpenCollection = openCollection,
                    onNewSmart = { navController.navigate(smartEditorRoute(-1L)) },
                    onEditSmart = { navController.navigate(smartEditorRoute(it)) },
                    onTrackMenu = trackMenuHandler,
                )
            }

            composable(ROUTE_PLAYER) {
                val sleepTimer by viewModel.sleepTimer.collectAsStateWithLifecycle()
                com.lenmus.player.ui.theme.CoverAccent(currentTrack?.artworkUri?.takeIf { loadedAppearance.coverColors }) {
                    PlayerScreen(
                        appearance = loadedAppearance,
                        viewModel = viewModel,
                        track = currentTrack,
                        playback = playback,
                        sleepTimer = sleepTimer,
                        onBack = { navController.popBackStack() },
                        onOpenLyrics = {
                            currentTrack?.let { navController.navigate(lyricsRoute(Long.MAX_VALUE)) }
                        },
                        onOpenQueue = { navController.navigate(ROUTE_QUEUE) { launchSingleTop = true } },
                        onOpenSleepSheet = { showSleepSheet = true },
                        onAddToPlaylist = { currentTrack?.let { addToPlaylistTrackId = it.id } },
                        onEditTags = {
                            currentTrack?.let { navController.navigate(tagEditorRoute(it.id)) }
                        },
                    )
                }
            }

            composable(ROUTE_QUEUE) {
                QueueScreen(
                    viewModel = viewModel,
                    library = library,
                    playback = playback,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(ROUTE_SEARCH) {
                SearchScreen(
                    viewModel = viewModel,
                    library = library,
                    playback = playback,
                    onBack = { navController.popBackStack() },
                    onOpenAlbum = { openCollection("album", it) },
                    onOpenArtist = { openCollection("artist", it) },
                    onOpenFolder = { openCollection("folder", it) },
                    onTrackMenu = trackMenuHandler,
                )
            }

            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    onTimer = { showSleepSheet = true },
                    viewModel = viewModel,
                    library = library,
                    scanState = scanState,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = ROUTE_COLLECTION,
                arguments = listOf(
                    navArgument("type") { type = NavType.StringType },
                    navArgument("key") { type = NavType.StringType },
                ),
            ) { entry ->
                val type = entry.arguments?.getString("type").orEmpty()
                val key = decodeArg(entry.arguments?.getString("key").orEmpty())
                CollectionScreen(
                    viewModel = viewModel,
                    library = library,
                    playback = playback,
                    type = type,
                    key = key,
                    onBack = { navController.popBackStack() },
                    onOpenFolder = { openCollection("folder", it) },
                    onEditSmart = { navController.navigate(smartEditorRoute(it)) },
                    onTrackMenu = trackMenuHandler,
                )
            }

            composable(
                route = ROUTE_LYRICS,
                arguments = listOf(navArgument("trackId") { type = NavType.LongType }),
            ) { entry ->
                val trackId = entry.arguments?.getLong("trackId") ?: -1L
                val track = if (trackId == Long.MAX_VALUE) currentTrack else library.allTracksById[trackId]
                LyricsScreen(
                    viewModel = viewModel,
                    track = track,
                    playback = playback,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = ROUTE_TAG_EDITOR,
                arguments = listOf(navArgument("trackId") { type = NavType.LongType }),
            ) { entry ->
                val trackId = entry.arguments?.getLong("trackId") ?: -1L
                val track = library.allTracksById[trackId]
                TagEditorScreen(
                    viewModel = viewModel,
                    track = track,
                    onBack = { navController.popBackStack() },
                    onSaved = { message ->
                        if (navController.currentBackStackEntry?.destination?.route == ROUTE_TAG_EDITOR) {
                            navController.popBackStack()
                        }
                        viewModel.showMessage(message)
                    },
                )
            }

            composable(
                route = ROUTE_SMART_EDITOR,
                arguments = listOf(navArgument("playlistId") { type = NavType.LongType }),
            ) { entry ->
                val playlistId = entry.arguments?.getLong("playlistId") ?: -1L
                val existing = if (playlistId > 0L) {
                    library.smartPlaylists.firstOrNull { it.playlist.id == playlistId }
                } else {
                    null
                }
                SmartPlaylistEditorScreen(
                    viewModel = viewModel,
                    playlistId = playlistId,
                    existing = existing,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        if (navController.currentBackStackEntry?.destination?.route == ROUTE_SMART_EDITOR) {
                            navController.popBackStack()
                        }
                    },
                )
            }
        }
        }
    }

    val target = menuTarget
    val menuTrack = target?.let { library.allTracksById[it.trackId] }
    if (target != null && menuTrack != null) {
        val contextPlaylist = target.playlistContextId?.let { id ->
            library.playlists.firstOrNull { it.id == id }
        }
        val playlistIds = target.playlistContextId?.let { library.playlistTrackIds[it] }.orEmpty()
        val visibleIndices = playlistIds.indices.filter { playlistIds[it] in library.visibleTrackIds }
        val playlistIndex = visibleIndices.indexOf(playlistIds.indexOf(menuTrack.id))
        val contextPlaylistId = target.playlistContextId
        TrackMenuSheet(
            onDeleted = { menuTarget = null; viewModel.onFileDeleted(menuTrack.id, it) },
            track = menuTrack,
            isFavorite = menuTrack.favorite,
            playlistContextId = target.playlistContextId,
            playlistContextName = contextPlaylist?.name,
            onDismiss = { menuTarget = null },
            onPlay = {
                menuTarget = null
                val playlistQueue = target.playlistContextId
                    ?.let { library.visiblePlaylistTracks(it) }
                    .orEmpty()
                val activeQueue = playback.queue.mapNotNull { library.allTracksById[it.id] }
                when {
                    playlistQueue.any { it.id == menuTrack.id } -> {
                        viewModel.playTrack(menuTrack, playlistQueue)
                    }

                    activeQueue.any { it.id == menuTrack.id } -> {
                        viewModel.jumpToQueueItem(activeQueue.indexOfFirst { it.id == menuTrack.id })
                    }

                    library.tracks.isNotEmpty() -> viewModel.playTrack(menuTrack, library.tracks)
                    else -> viewModel.playTrack(menuTrack)
                }
            },
            onPlayNext = {
                menuTarget = null
                viewModel.playNext(menuTrack)
            },
            onAddToQueue = {
                menuTarget = null
                viewModel.addToQueue(menuTrack)
            },
            onToggleFavorite = {
                menuTarget = null
                viewModel.toggleFavorite(menuTrack.id)
            },
            onAddToPlaylist = {
                menuTarget = null
                addToPlaylistTrackId = menuTrack.id
            },
            onHide = { menuTarget = null; viewModel.hideSong(menuTrack.id, true) },
            onLyrics = {
                menuTarget = null
                navController.navigate(lyricsRoute(menuTrack.id))
            },
            onEditTags = {
                menuTarget = null
                navController.navigate(tagEditorRoute(menuTrack.id))
            },
            onRemoveFromPlaylist = target.playlistContextId?.let { playlistId ->
                {
                    menuTarget = null
                    viewModel.removeTrackFromPlaylist(playlistId, menuTrack.id)
                }
            },
            onMoveUp = if (contextPlaylistId != null && playlistIndex > 0) {
                {
                    menuTarget = null
                    viewModel.movePlaylistTrack(contextPlaylistId, visibleIndices[playlistIndex], visibleIndices[playlistIndex - 1])
                }
            } else {
                null
            },
            onMoveDown = if (contextPlaylistId != null && playlistIndex in 0 until visibleIndices.lastIndex) {
                {
                    menuTarget = null
                    viewModel.movePlaylistTrack(contextPlaylistId, visibleIndices[playlistIndex], visibleIndices[playlistIndex + 1])
                }
            } else {
                null
            },
        )
    }

    val addTrack = addToPlaylistTrackId?.let { library.allTracksById[it] }
    if (addTrack != null) {
        AddToPlaylistSheet(
            track = addTrack,
            playlists = library.playlists,
            trackCount = { id -> library.visiblePlaylistTracks(id).size },
            onDismiss = { addToPlaylistTrackId = null },
            onAdd = { playlistId ->
                addToPlaylistTrackId = null
                viewModel.addTrackToPlaylist(playlistId, addTrack.id)
            },
            onCreate = { name ->
                addToPlaylistTrackId = null
                viewModel.createPlaylistWithTrack(name, addTrack.id)
            },
        )
    }

    if (showSleepSheet) {
        val sleepTimer by viewModel.sleepTimer.collectAsStateWithLifecycle()
        SleepTimerSheet(
            timer = sleepTimer,
            onDismiss = { showSleepSheet = false },
            onMinutes = { minutes ->
                showSleepSheet = false
                viewModel.setSleepAfterMinutes(minutes)
            },
            onEndOfTrack = {
                showSleepSheet = false
                viewModel.sleepAtEndOfTrack()
            },
            onCancel = {
                showSleepSheet = false
                viewModel.cancelSleepTimer()
            },
        )
    }
}
