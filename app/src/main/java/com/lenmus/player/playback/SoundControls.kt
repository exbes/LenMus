@file:Suppress("DEPRECATION")
package com.lenmus.player.playback

import com.lenmus.player.tr

import android.content.Context
import android.media.audiofx.*
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.roundToInt

internal data class SoundState(
    val frequencies: List<Int> = bands,
    val levels: List<Int> = bands.map { 0 },
    val balance: Int = 0,
    val mono: Boolean = false,
    val custom: List<Int>? = null,
    val limit: Int = 12,
    val enabled: Boolean = false,
    val bass: Int? = null,
    val space: Int? = null,
    val gain: Int? = null,
    val reverb: Int? = null,
    val speed: Float = 1f,
    val pitch: Float = 1f,
    val error: String? = null,
)

// The service owns the effects. UI controls only touch them on the player's main thread.
internal object SoundControls {
    val state = MutableStateFlow(SoundState())
    private var player: ExoPlayer? = null
    private var bass: BassBoost? = null
    private var spatial: Virtualizer? = null
    private var gain: LoudnessEnhancer? = null
    private var room: PresetReverb? = null
    private var preferences: android.content.SharedPreferences? = null
    private var session = 0

    fun connect(context: Context, source: ExoPlayer, id: Int) {
        if (player === source && id == session) return
        close()
        preferences = context.getSharedPreferences("audio_fx", Context.MODE_PRIVATE)
        val prefs = preferences ?: return
        player = source
        session = id
        if (id > 0) {
            bass = runCatching { BassBoost(0, id) }.getOrNull()
            spatial = runCatching { Virtualizer(0, id) }.getOrNull()
            gain = runCatching { LoudnessEnhancer(id) }.getOrNull()
            room = runCatching { PresetReverb(0, 0) }.getOrNull()
        }
        update(SoundState(
            levels = bands.map { prefs.getInt("hz$it", 0).coerceIn(-12, 12) },
            mono = prefs.getBoolean("mono", false),
            balance = prefs.getInt("balance", 0),
            custom = if (prefs.contains("preset31")) bands.map { prefs.getInt("preset$it", 0) } else null,
            enabled = prefs.getBoolean("eq", false),
            bass = bass?.let { prefs.getInt("bass", 0) },
            space = spatial?.let { prefs.getInt("space", 0) },
            reverb = room?.let { prefs.getInt("room", 0) },
            gain = gain?.let { prefs.getInt("gain", 0) },
            speed = prefs.getFloat("speed", 1f), pitch = prefs.getFloat("pitch", 1f)))
    }

    fun update(next: SoundState) {
        val old = state.value
        var error: String? = null
        fun applyEffect(block: () -> Unit) {
            runCatching(block).onFailure { error = tr("Устройство не поддерживает выбранный эффект или вывод звука") }
        }
        applyEffect {
            player?.playbackParameters = PlaybackParameters(next.speed, next.pitch)
        }
        applyEffect {
            next.bass?.let {
                if (it > 0) bass?.setStrength((it * 10).toShort())
                bass?.enabled = it > 0
            }
        }
        applyEffect {
            next.space?.let {
                if (it > 0) spatial?.setStrength((it * 10).toShort())
                spatial?.enabled = it > 0
            }
        }
        applyEffect {
            next.gain?.let {
                if (it > 0) gain?.setTargetGain(it * 100)
                gain?.enabled = it > 0
            }
        }
        applyEffect {
            next.reverb?.let {
                if (it > 0) room?.preset = it.toShort()
                room?.enabled = it > 0
                if (it > 0 || (old.reverb ?: 0) > 0) room?.let { effect ->
                    player?.setAuxEffectInfo(androidx.media3.common.AuxEffectInfo(effect.id, if (it > 0) .35f else 0f))
                }
            }
        }
        state.value = next.copy(error = error)
        if (old != next) preferences?.edit()?.apply {
            putBoolean("eq", next.enabled)
            putInt("balance", next.balance)
            putBoolean("mono", next.mono)
            next.custom?.forEachIndexed { i, db -> putInt("preset${bands[i]}", db) }
            next.frequencies.forEachIndexed { i, hz -> putInt("hz$hz", next.levels[i]) }
            next.bass?.let { putInt("bass", it) }
            next.space?.let { putInt("space", it) }
            next.reverb?.let { putInt("room", it) }
            next.gain?.let { putInt("gain", it) }
            putFloat("speed", next.speed)
            putFloat("pitch", next.pitch)
        }?.apply()
    }

    fun close() {
        listOfNotNull(bass, spatial, gain, room).forEach { runCatching { it.release() } }
        bass = null
        spatial = null
        gain = null
        room = null
        player = null
        session = 0
        state.value = SoundState()
    }
}
