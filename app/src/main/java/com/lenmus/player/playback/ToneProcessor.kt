package com.lenmus.player.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import kotlin.math.roundToInt

internal class ToneProcessor : BaseAudioProcessor() {
    private var filter: ToneFilter? = null
    private var curve: List<Int>? = null
    override fun onConfigure(input: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (input.encoding == C.ENCODING_PCM_16BIT) input else AudioProcessor.AudioFormat.NOT_SET

    override fun onFlush() { curve = null; filter = null }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val out = replaceOutputBuffer(inputBuffer.remaining())
        val fx = SoundControls.state.value
        val levels = if (fx.enabled) fx.levels else emptyList()
        val channels = inputAudioFormat.channelCount
        if (levels != curve) {
            curve = levels
            filter = if (levels.all { it == 0 }) null else ToneFilter(inputAudioFormat.sampleRate, channels, levels)
        }
        val eq = filter
        if (eq == null && fx.balance == 0 && !fx.mono) out.put(inputBuffer)
        else {
            val left = 1 - maxOf(0, fx.balance) / 100.0
            val right = 1 + minOf(0, fx.balance) / 100.0
            while (inputBuffer.remaining() >= channels * 2) {
                val mono = if (channels == 2 && fx.mono)
                    (inputBuffer.getShort(inputBuffer.position()).toInt() + inputBuffer.getShort(inputBuffer.position()+2)) / 2 else null
                for (ch in 0 until channels) {
                    val raw = inputBuffer.short.toInt()
                    val value = mono ?: raw
                    val gain = if (channels != 2) 1.0 else if (ch == 0) left else right
                    val sample = (eq?.sample(value, ch) ?: value.toDouble()) * gain
                    out.putShort(sample.roundToInt().coerceIn(-32768, 32767).toShort())
                }
            }
            out.put(inputBuffer)
        }
        out.flip()
    }
}
