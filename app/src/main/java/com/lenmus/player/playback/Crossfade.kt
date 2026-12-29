package com.lenmus.player.playback

import android.content.Context
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import com.lenmus.player.LenMusApplication
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.math.cos
import kotlin.math.sin

/** The media session keeps the authoritative queue, repeat and shuffle order. */
internal class Crossfade(context: Context, private val main: ExoPlayer) : Player.Listener {
    private val app = context.applicationContext as LenMusApplication
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var intro: ExoPlayer? = null
    private var seconds = 0
    private var nextIndex = C.INDEX_UNSET
    private var failed = false
    private var active = false

    init {
        main.addListener(this)
        scope.launch {
            app.container.settings.appearance.map { it.mixAudio to it.gapless }.distinctUntilChanged().collect { (mix, skip) ->
                main.setAudioAttributes(main.audioAttributes, !mix)
                main.skipSilenceEnabled = skip
            }
        }
        scope.launch {
            app.container.settings.appearance.map { it.crossfade }.distinctUntilChanged().collect {
                stop()
                seconds = it
                failed = false
            }
        }
        scope.launch {
            while (isActive) {
                if (seconds > 0 && main.isPlaying && !failed) {
                    runCatching { tick() }.onFailure { failed = true; stop() }
                } else if (intro != null) stop()
                delay(if (intro != null) 32L else 240L)
            }
        }
    }

    private fun tick() {
        val window = seconds * 1000L
        val left = main.duration - main.currentPosition
        val next = main.nextMediaItemIndex
        // Hand over before the decoder reaches EOS. Some devices report zero remaining
        // for several ticks before delivering the automatic transition callback.
        if (active && left <= 120 && next == nextIndex && next != C.INDEX_UNSET &&
            app.container.playback.sleepTimer.value == SleepTimerState.Off &&
            main.getMediaItemAt(next).mediaId == intro?.currentMediaItem?.mediaId) {
            val resume = intro?.currentPosition ?: 0L
            main.seekTo(next, resume)
            stop()
            return
        }
        if (main.duration < window * 2 || left !in 1..(window + 1000L) ||
            main.repeatMode == Player.REPEAT_MODE_ONE || next == C.INDEX_UNSET ||
            next == main.currentMediaItemIndex || app.container.playback.sleepTimer.value != SleepTimerState.Off) {
            stop()
            return
        }
        val item = main.getMediaItemAt(next)
        if (intro != null && (next != nextIndex || intro?.currentMediaItem?.mediaId != item.mediaId)) stop()
        if (intro == null) {
            if (left < 500) return
            nextIndex = next
            val preview = ExoPlayer.Builder(app, MusicRenderers(app)).build()
            intro = preview
            preview.volume = 0f
            preview.setAudioAttributes(main.audioAttributes, false)
            preview.trackSelectionParameters = main.trackSelectionParameters
            preview.playbackParameters = main.playbackParameters
            preview.setMediaItem(item)
            preview.prepare()
        }
        val preview = intro ?: return
        if (preview.playerError != null || preview.playbackState == Player.STATE_ENDED ||
            (preview.duration != C.TIME_UNSET && preview.duration < window * 2)) {
            failed = true
            stop()
            return
        }
        if (left <= window && preview.playbackState == Player.STATE_READY) {
            if (!preview.playWhenReady) preview.play()
            if (preview.isPlaying) {
                active = true
                val phase = (1.0 - left.toDouble() / window) * Math.PI / 2
                main.volume = cos(phase).toFloat()
                preview.volume = sin(phase).toFloat()
            }
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        val resume = if (active && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
            main.currentMediaItemIndex == nextIndex && mediaItem?.mediaId == intro?.currentMediaItem?.mediaId)
            intro?.currentPosition ?: 0L else 0L
        failed = false
        stop()
        if (resume > 0) main.seekTo(resume)
    }

    override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
        if (reason != Player.DISCONTINUITY_REASON_AUTO_TRANSITION) stop()
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (!isPlaying) stop()
    }

    private fun stop() {
        if (active) main.volume = 1f
        active = false
        intro?.release()
        intro = null
    }

    fun close() {
        scope.cancel()
        main.removeListener(this)
        stop()
    }
}
