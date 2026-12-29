package com.lenmus.player.playback

import android.content.Context
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/** Read amplitudes only from the audio being decoded by LenMus. No microphone or system capture. */
internal object AudioLevels : TeeAudioProcessor.AudioBufferSink {
    val waveform = MutableStateFlow(FloatArray(36))
    private var pcm = false
    private var last = 0L

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        pcm = encoding == C.ENCODING_PCM_16BIT
        last = 0L
        waveform.value = FloatArray(36)
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (!pcm || waveform.subscriptionCount.value == 0) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - last < 33) return
        val samples = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val block = samples.remaining() / 36
        if (block == 0) return
        last = now
        val previous = waveform.value
        waveform.value = FloatArray(36) { bin ->
            var peak = 0
            repeat(block) { peak = maxOf(peak, abs(samples.get().toInt())) }
            maxOf(previous[bin] * .76f, sqrt(peak / 32768f))
        }
    }
}

internal class MusicRenderers(context: Context) : DefaultRenderersFactory(context) {
    init { setExtensionRendererMode(EXTENSION_RENDERER_MODE_ON) }

    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean): AudioSink =
        DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
            .setAudioProcessors(arrayOf(ToneProcessor(), TeeAudioProcessor(AudioLevels)))
            .build()
}
