package com.lenmus.player.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.lenmus.player.MainActivity

/** Process-local flag used by the sleep timer to pause exactly at the end of the current track. */
internal object PlaybackSleepBridge {
    @Volatile
    var pauseAtTrackEnd: Boolean = false
}

class PlaybackService : MediaSessionService() {
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var started = 0L
    private val clock by lazy { getSharedPreferences("listening", MODE_PRIVATE) }
    private val tick = object : Runnable {
        override fun run() {
            if (started == 0L) return
            val now = android.os.SystemClock.elapsedRealtime()
            clock.edit().putLong("played", clock.getLong("played", 0) + now - started).apply()
            started = now
            handler.postDelayed(this, 15000)
        }
    }

    private fun timing(playing: Boolean) {
        if (started != 0L) tick.run()
        handler.removeCallbacks(tick)
        started = if (playing) android.os.SystemClock.elapsedRealtime() else 0L
        if (playing) handler.postDelayed(tick, 15000)
    }

    private var crossfade: Crossfade? = null
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this, MusicRenderers(this)).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            setHandleAudioBecomingNoisy(true)
        }
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true).build()
        crossfade = Crossfade(this, player)
        SoundControls.connect(this, player, player.audioSessionId)
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = timing(isPlaying)

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                SoundControls.connect(this@PlaybackService, player, audioSessionId)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // AUTO covers normal advancement; REPEAT covers repeat-one loops (and repeat-all wraps)
                // so an end-of-track sleep timer still pauses instead of looping forever.
                val reachedTrackEnd = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
                if (reachedTrackEnd && PlaybackSleepBridge.pauseAtTrackEnd) {
                    PlaybackSleepBridge.pauseAtTrackEnd = false
                    player.pause()
                }
            }
        })

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        timing(false)
        crossfade?.close()
        SoundControls.close()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
