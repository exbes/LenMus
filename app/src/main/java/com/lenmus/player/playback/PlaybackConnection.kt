package com.lenmus.player.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.lenmus.player.data.MusicRepository
import com.lenmus.player.data.SavedQueueState
import com.lenmus.player.data.SettingsStore
import com.lenmus.player.data.db.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class QueueEntry(
    val id: Long,
    val title: String,
    val artist: String?,
    val album: String?,
    val artworkUri: String?,
    val durationMs: Long,
)

data class PlaybackUiState(
    val connected: Boolean = false,
    val currentId: Long? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val queue: List<QueueEntry> = emptyList(),
    val currentIndex: Int = -1,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
)

sealed interface SleepTimerState {
    data object Off : SleepTimerState
    data class Timed(val totalMinutes: Int, val remainingMs: Long) : SleepTimerState
    data object EndOfTrack : SleepTimerState
}

private data class QueuePersistKey(
    val trackIds: List<Long>,
    val index: Int,
    val shuffle: Boolean,
    val repeatMode: Int,
)

/**
 * Single UI <-> MediaSessionService bridge. It also drives the sleep timer and
 * listening statistics, so both keep working when the activity is recreated.
 */
class PlaybackConnection(
    context: Context,
    private val scope: CoroutineScope,
    private val repository: MusicRepository,
    private val settings: SettingsStore,
) : Player.Listener {

    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val _sleepTimer = MutableStateFlow<SleepTimerState>(SleepTimerState.Off)
    val sleepTimer: StateFlow<SleepTimerState> = _sleepTimer.asStateFlow()

    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var connecting = false
    private var pendingPlay: PendingPlay? = null
    private var timerJob: Job? = null

    private var endOfTrackArmed = false

    // Listening statistics for the currently loaded track.
    private var activeId: Long? = null
    private var activeCounted = false
    private var activeListenedMs = 0L
    private var activeDurationMs = 0L
    private var lastPositionMs = 0L
    private var lastTickAt = 0L

    // Queue persistence. While a saved queue is being restored we must not overwrite it with the
    // controller's temporarily empty playlist.
    private var restoringQueue = false
    private var restoreToken = 0
    private var queueCommandEpoch = 0
    private var resumeQueueEnabled: Boolean? = null
    private var lastPersistKey: QueuePersistKey? = null
    private var lastPersistEmpty: Boolean? = null
    private var lastPersistPlaying: Boolean? = null
    private var lastPersistPosition = 0L
    private var lastPersistSaveAt = 0L

    private val controllerListener = object : MediaController.Listener {
        override fun onDisconnected(controller: MediaController) {
            runCatching { persistQueue(controller) }
            this@PlaybackConnection.controller = null
            controllerFuture = null
            connecting = false
            restoreToken++
            restoringQueue = false
            resetActiveStatistics()
            PlaybackSleepBridge.pauseAtTrackEnd = false
            endOfTrackArmed = false
            cancelTimerJob()
            _sleepTimer.value = SleepTimerState.Off
            _state.value = PlaybackUiState(connected = false)
        }
    }

    init {
        ensureConnected()
        scope.launch {
            settings.resumeQueue.collect { enabled ->
                val previous = resumeQueueEnabled
                resumeQueueEnabled = enabled
                if (!enabled && previous != false) {
                    // "Don't remember queue" also forgets any previously saved snapshot.
                    resetPersistCache()
                    lastPersistEmpty = true
                    runCatching { settings.clearSavedQueueState() }
                } else if (enabled && previous == false) {
                    resetPersistCache()
                }
            }
        }
        scope.launch {
            while (isActive) {
                tick()
                delay(TICK_MS)
            }
        }
    }

    /** Reconnects to the playback service when the activity/task starts again. */
    fun ensureConnected() {
        if (controller != null || connecting) return
        connecting = true
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token)
            .setListener(controllerListener)
            .buildAsync()
        controllerFuture = future
        future.addListener(
            {
                connecting = false
                runCatching { future.get() }.onSuccess { newController ->
                    controller = newController
                    newController.addListener(this)
                    _state.update { it.copy(connected = true) }
                    val shouldRestore = newController.mediaItemCount == 0 && pendingPlay == null
                    if (shouldRestore) {
                        val token = ++restoreToken
                        restoringQueue = true
                        sync(newController)
                        scope.launch { restoreSavedQueue(newController, token) }
                    } else {
                        restoreToken++
                        restoringQueue = false
                        sync(newController)
                        applyPending(newController)
                    }
                }.onFailure {
                    _state.update { it.copy(connected = false) }
                }
            },
            mainExecutor,
        )
    }

    /**
     * Restores the last queue after a cold start. Runs only when the service has no playlist yet,
     * never autoplays, keeps the saved track at the saved index (filtering missing tracks), and
     * clears the snapshot if nothing survives.
     */
    private suspend fun restoreSavedQueue(c: MediaController, token: Int) {
        val epoch = queueCommandEpoch
        try {
            val resume = runCatching { settings.resumeQueue.first() }.getOrDefault(false)
            if (!resume) return
            val saved = runCatching { settings.savedQueue.first() }.getOrDefault(SavedQueueState())
            if (saved.trackIds.isEmpty()) return
            if (!canApplyRestore(c, epoch)) return

            val tracks = runCatching { repository.getTracksByIds(saved.trackIds) }
                .getOrDefault(emptyList())
            val visibility = settings.visibility.first()
            val byId = tracks.filterNot(visibility::excludes).associateBy { it.id }
            val survivingIds = ArrayList<Long>(saved.trackIds.size)
            val items = ArrayList<MediaItem>(saved.trackIds.size)
            saved.trackIds.forEach { id ->
                val track = byId[id] ?: return@forEach
                val item = track.toMediaItem() ?: return@forEach
                survivingIds.add(id)
                items.add(item)
            }

            if (items.isEmpty()) {
                runCatching { settings.clearSavedQueueState() }
                resetPersistCache()
                lastPersistEmpty = true
                return
            }
            if (!canApplyRestore(c, epoch)) return

            val savedIndex = saved.index.coerceIn(0, saved.trackIds.lastIndex)
            val savedCurrentId = saved.trackIds.getOrNull(savedIndex)
            val startIndex = savedCurrentId
                ?.let { survivingIds.indexOf(it) }
                ?.takeIf { it >= 0 }
                ?: savedIndex.coerceIn(0, items.lastIndex)

            val applied = runCatching {
                c.setMediaItems(items, startIndex, saved.positionMs.coerceAtLeast(0L))
                c.shuffleModeEnabled = saved.shuffle
                c.repeatMode = saved.repeatMode.coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ONE)
                c.prepare()
            }.isSuccess
            if (applied) sync(c)
        } finally {
            if (restoreToken == token) restoringQueue = false
        }
    }

    private fun canApplyRestore(c: MediaController, epoch: Int): Boolean =
        controller === c &&
            queueCommandEpoch == epoch &&
            pendingPlay == null &&
            resumeQueueEnabled != false &&
            c.mediaItemCount == 0

    override fun onEvents(player: Player, events: Player.Events) {
        (controller ?: player as? MediaController)?.let(::sync)
    }

    private fun sync(c: MediaController) {
        val queue = ArrayList<QueueEntry>(c.mediaItemCount)
        for (index in 0 until c.mediaItemCount) {
            c.getMediaItemAt(index).toQueueEntry()?.let(queue::add)
        }
        val currentIndex = if (c.mediaItemCount == 0) -1 else c.currentMediaItemIndex
        val currentId = c.currentMediaItem?.mediaId?.toLongOrNull()
        val controllerDuration = c.duration.takeIf { it != C.TIME_UNSET && it > 0L }
        val duration = controllerDuration ?: queue.getOrNull(currentIndex)?.durationMs ?: 0L
        val rawPosition = c.currentPosition.coerceAtLeast(0L)
        val positionMs = if (duration > 0L) rawPosition.coerceAtMost(duration) else rawPosition
        _state.update { old ->
            old.copy(
                connected = true,
                currentId = currentId,
                isPlaying = c.isPlaying,
                isBuffering = c.playbackState == Player.STATE_BUFFERING,
                positionMs = positionMs,
                durationMs = duration,
                queue = queue,
                currentIndex = currentIndex,
                shuffle = c.shuffleModeEnabled,
                repeatMode = c.repeatMode,
                hasNext = c.mediaItemCount > 0 && c.hasNextMediaItem(),
                hasPrevious = c.mediaItemCount > 0 && c.hasPreviousMediaItem(),
            )
        }
        persistQueue(c, idsOverride = queue.map { it.id }, positionOverride = positionMs)
    }

    private fun tick() {
        val c = controller ?: return
        val old = _state.value
        val position = c.currentPosition.coerceAtLeast(0L)
        val controllerDuration = c.duration.takeIf { it != C.TIME_UNSET && it > 0L }
        val currentEntry = old.queue.getOrNull(c.currentMediaItemIndex)
        val duration = controllerDuration ?: currentEntry?.durationMs ?: 0L
        val statePosition = if (duration > 0L) position.coerceAtMost(duration) else position
        val now = SystemClock.elapsedRealtime()
        val delta = if (lastTickAt == 0L) 0L else (now - lastTickAt).coerceIn(0L, 2_000L)
        lastTickAt = now

        _state.update { state ->
            state.copy(
                isPlaying = c.isPlaying,
                isBuffering = c.playbackState == Player.STATE_BUFFERING,
                positionMs = statePosition,
                durationMs = duration,
            )
        }

        updateStatistics(c, position, duration, delta)
        updateEndOfTrackTimer(c)
        persistQueue(c, positionOverride = statePosition)
    }

    private fun updateStatistics(c: MediaController, positionMs: Long, durationMs: Long, deltaMs: Long) {
        val id = c.currentMediaItem?.mediaId?.toLongOrNull()

        if (id != activeId) {
            val previous = activeId
            // Only leaving one real track for another real track counts as a skip. Losing the
            // current item (empty queue, disconnect) must not fabricate a skip.
            if (id != null && previous != null && !activeCounted && activeListenedMs >= MIN_LISTEN_FOR_SKIP_MS) {
                scope.launch { repository.recordSkip(previous) }
            }
            activeId = id
            activeCounted = false
            activeListenedMs = 0L
            activeDurationMs = durationMs
            lastPositionMs = positionMs
            if (id != null) scope.launch { settings.setLastTrackId(id) }
        }

        if (id == null) {
            activeListenedMs = 0L
            return
        }

        if (durationMs > 0L) activeDurationMs = durationMs

        // Repeat-one or manual restart: the same item wraps to zero and should count again.
        if (activeCounted && lastPositionMs > activeDurationMs * 2 / 3 && positionMs < RESTART_THRESHOLD_MS) {
            activeCounted = false
            activeListenedMs = 0L
        }

        if (c.isPlaying) {
            activeListenedMs += deltaMs
            val threshold = playThresholdMs(activeDurationMs)
            if (!activeCounted && activeDurationMs > 0L && positionMs >= threshold) {
                activeCounted = true
                scope.launch { repository.recordPlay(id) }
            }
        }
        lastPositionMs = positionMs
    }

    private fun resetActiveStatistics() {
        activeId = null
        activeCounted = false
        activeListenedMs = 0L
        activeDurationMs = 0L
        lastPositionMs = 0L
        lastTickAt = 0L
    }

    // ---- Queue persistence ----

    private fun resetPersistCache() {
        lastPersistKey = null
        lastPersistEmpty = null
        lastPersistPlaying = null
        lastPersistPosition = 0L
        lastPersistSaveAt = 0L
    }

    /**
     * Persists the controller queue snapshot. Structural changes (queue/order/index/shuffle/repeat),
     * play/pause changes and paused seeks are written immediately; position advances during
     * playback are throttled to [POSITION_SAVE_INTERVAL_MS]. Empty queues clear the snapshot.
     */
    private fun persistQueue(
        c: MediaController,
        idsOverride: List<Long>? = null,
        positionOverride: Long? = null,
    ) {
        if (restoringQueue || resumeQueueEnabled != true) return
        val now = SystemClock.elapsedRealtime()
        val count = c.mediaItemCount

        if (count == 0) {
            if (lastPersistEmpty == true) return
            lastPersistKey = null
            lastPersistEmpty = true
            lastPersistPlaying = c.isPlaying
            lastPersistPosition = 0L
            lastPersistSaveAt = now
            scope.launch { runCatching { settings.saveQueueState(SavedQueueState()) } }
            return
        }

        val ids = idsOverride ?: buildList(count) {
            for (index in 0 until count) {
                c.getMediaItemAt(index).mediaId.toLongOrNull()?.let(::add)
            }
        }
        if (ids.isEmpty()) {
            if (lastPersistEmpty == true) return
            lastPersistKey = null
            lastPersistEmpty = true
            lastPersistPlaying = c.isPlaying
            lastPersistPosition = 0L
            lastPersistSaveAt = now
            scope.launch { runCatching { settings.saveQueueState(SavedQueueState()) } }
            return
        }

        val key = QueuePersistKey(
            trackIds = ids,
            index = c.currentMediaItemIndex.coerceIn(0, ids.lastIndex),
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode,
        )
        val playing = c.isPlaying
        val position = (positionOverride ?: c.currentPosition).coerceAtLeast(0L)
        val structuralChanged = lastPersistEmpty != false || key != lastPersistKey
        val playingChanged = lastPersistPlaying != playing
        val pausedPositionChanged = !playing && position != lastPersistPosition
        val playingPositionDue = playing && now - lastPersistSaveAt >= POSITION_SAVE_INTERVAL_MS
        if (!structuralChanged && !playingChanged && !pausedPositionChanged && !playingPositionDue) return

        lastPersistKey = key
        lastPersistEmpty = false
        lastPersistPlaying = playing
        lastPersistPosition = position
        lastPersistSaveAt = now
        val snapshot = SavedQueueState(
            trackIds = ids,
            index = key.index,
            positionMs = position,
            shuffle = key.shuffle,
            repeatMode = key.repeatMode,
        )
        scope.launch { runCatching { settings.saveQueueState(snapshot) } }
    }

    private fun updateEndOfTrackTimer(c: MediaController) {
        if (_sleepTimer.value !is SleepTimerState.EndOfTrack) return
        if (c.isPlaying) {
            endOfTrackArmed = true
        } else if (endOfTrackArmed) {
            endOfTrackArmed = false
            PlaybackSleepBridge.pauseAtTrackEnd = false
            c.volume = 1f
            _sleepTimer.value = SleepTimerState.Off
        }
    }

    private fun applyPending(c: MediaController) {
        val pending = pendingPlay ?: return
        pendingPlay = null
        playTracksNow(c, pending.tracks, pending.startIndex, pending.shuffle)
    }

    // ---- Playback commands ----

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val index = startIndex.coerceIn(0, tracks.lastIndex)
        val c = controller
        if (c == null) {
            pendingPlay = PendingPlay(tracks, index, shuffle)
            ensureConnected()
            return
        }
        playTracksNow(c, tracks, index, shuffle)
    }

    private fun playTracksNow(c: MediaController, tracks: List<Track>, startIndex: Int, shuffle: Boolean) {
        val items = tracks.mapNotNull { it.toMediaItem() }
        if (items.isEmpty()) return
        queueCommandEpoch++
        val safeStart = startIndex.coerceIn(0, items.lastIndex)
        c.setMediaItems(items, safeStart, 0L)
        c.shuffleModeEnabled = shuffle
        c.prepare()
        c.play()
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        when {
            c.playbackState == Player.STATE_ENDED -> {
                c.seekTo(0L)
                c.play()
            }
            c.isPlaying -> c.pause()
            else -> c.play()
        }
    }

    fun next() {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        if (c.hasNextMediaItem()) c.seekToNextMediaItem()
    }

    fun previous() {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        if (c.currentPosition > RESTART_THRESHOLD_MS) {
            c.seekTo(0L)
        } else if (c.hasPreviousMediaItem()) {
            c.seekToPreviousMediaItem()
        } else {
            c.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        c.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun addToQueueNext(track: Track) {
        val c = controller
        if (c == null || c.mediaItemCount == 0) {
            playTracks(listOf(track))
            return
        }
        val item = track.toMediaItem() ?: return
        val current = c.currentMediaItemIndex
        val insertAt = if (current >= 0) (current + 1).coerceAtMost(c.mediaItemCount) else c.mediaItemCount
        c.addMediaItem(insertAt, item)
    }

    fun addToQueue(track: Track) {
        val c = controller
        if (c == null || c.mediaItemCount == 0) {
            playTracks(listOf(track))
            return
        }
        track.toMediaItem()?.let(c::addMediaItem)
    }

    fun jumpToQueueItem(index: Int) {
        val c = controller ?: return
        if (index !in 0 until c.mediaItemCount) return
        c.seekTo(index, 0L)
        c.play()
    }

    fun removeQueueItem(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) c.removeMediaItem(index)
    }

    fun moveQueueItem(from: Int, to: Int) {
        val c = controller ?: return
        if (from !in 0 until c.mediaItemCount || to !in 0 until c.mediaItemCount || from == to) return
        c.moveMediaItem(from, to)
    }

    fun moveQueueItemAfterCurrent(index: Int) {
        val c = controller ?: return
        val count = c.mediaItemCount
        if (count <= 1 || index !in 0 until count) return
        val current = c.currentMediaItemIndex
        if (current < 0 || index == current) return
        // Removing an item before the current one shifts the current index down by one, so the
        // slot "right after current" in the original timeline is the current index itself.
        val target = if (index < current) current else (current + 1).coerceAtMost(count - 1)
        if (index != target) c.moveMediaItem(index, target)
    }

    // ---- Sleep timer ----

    fun setSleepAfterMinutes(minutes: Int) {
        cancelTimerJob()
        PlaybackSleepBridge.pauseAtTrackEnd = false
        endOfTrackArmed = false
        controller?.volume = 1f

        val safeMinutes = minutes.coerceAtLeast(1)
        val totalMs = safeMinutes * 60_000L
        val fadeMs = minOf(FADE_OUT_MS, totalMs)
        val target = SystemClock.elapsedRealtime() + totalMs
        _sleepTimer.value = SleepTimerState.Timed(safeMinutes, totalMs)

        timerJob = scope.launch {
            var lastEmittedSecond = -1L
            while (isActive) {
                val remaining = target - SystemClock.elapsedRealtime()
                if (remaining <= 0L) {
                    PlaybackSleepBridge.pauseAtTrackEnd = false
                    endOfTrackArmed = false
                    val c = controller
                    c?.pause()
                    c?.volume = 1f
                    _sleepTimer.value = SleepTimerState.Off
                    break
                }
                // Volume fade stays smooth at 4 Hz; the state flow only updates when the displayed
                // whole second changes so the UI is not recomposed four times per second.
                controller?.volume = if (remaining < fadeMs) {
                    (remaining.toFloat() / fadeMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    1f
                }
                val remainingSeconds = (remaining + 999L) / 1_000L
                if (remainingSeconds != lastEmittedSecond) {
                    lastEmittedSecond = remainingSeconds
                    _sleepTimer.value = SleepTimerState.Timed(safeMinutes, remaining)
                }
                delay(TIMER_TICK_MS)
            }
        }
    }

    fun sleepAtEndOfTrack() {
        cancelTimerJob()
        controller?.volume = 1f
        endOfTrackArmed = controller?.isPlaying == true
        PlaybackSleepBridge.pauseAtTrackEnd = true
        _sleepTimer.value = SleepTimerState.EndOfTrack
    }

    fun cancelSleepTimer() {
        cancelTimerJob()
        PlaybackSleepBridge.pauseAtTrackEnd = false
        endOfTrackArmed = false
        controller?.volume = 1f
        _sleepTimer.value = SleepTimerState.Off
    }

    private fun cancelTimerJob() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun Track.toMediaItem(): MediaItem? {
        if (uri.isBlank()) return null
        val extras = Bundle().apply { putLong(EXTRA_DURATION_MS, durationMs) }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(displayArtist)
            .setAlbumTitle(displayAlbum)
            .setAlbumArtist(displayAlbumArtist)
            .setArtworkUri(artworkUri?.let(Uri::parse))
            .setExtras(extras)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.toQueueEntry(): QueueEntry? {
        val id = mediaId.toLongOrNull() ?: return null
        val metadata = mediaMetadata
        return QueueEntry(
            id = id,
            title = metadata.title?.toString().orEmpty(),
            artist = metadata.artist?.toString(),
            album = metadata.albumTitle?.toString(),
            artworkUri = metadata.artworkUri?.toString(),
            durationMs = metadata.extras?.getLong(EXTRA_DURATION_MS, 0L) ?: 0L,
        )
    }

    private data class PendingPlay(
        val tracks: List<Track>,
        val startIndex: Int,
        val shuffle: Boolean,
    )

    companion object {
        private const val TICK_MS = 250L
        private const val TIMER_TICK_MS = 250L
        private const val FADE_OUT_MS = 5_000L
        private const val POSITION_SAVE_INTERVAL_MS = 5_000L
        private const val MIN_LISTEN_FOR_SKIP_MS = 3_000L
        private const val RESTART_THRESHOLD_MS = 1_500L
        private const val EXTRA_DURATION_MS = "lenmus.duration_ms"

        /** A play is counted after 30 seconds or half of a shorter track. */
        fun playThresholdMs(durationMs: Long): Long = minOf(30_000L, (durationMs / 2L).coerceAtLeast(1L))
    }
}
