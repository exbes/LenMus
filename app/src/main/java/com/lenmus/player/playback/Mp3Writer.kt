package com.lenmus.player.playback

import com.lenmus.player.tr

import de.sciss.jump3r.mp3.*
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib
import java.io.Closeable
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Stream interleaved PCM16 into LAME in bounded blocks. */
internal class Mp3Writer(rate: Int, private val channels: Int, private val output: OutputStream) : Closeable {
    private val engine = Lame()
    private val flags: LameGlobalFlags
    private val left = IntArray(4096)
    private val right = IntArray(left.size)
    private val encoded = ByteArray(16384)
    private var frames = 0L

    init {
        require(rate in 8000..192000 && channels in 1..8)
        val bs = BitStream()
        val quant = Quantize()
        val privateQuant = QuantizePVT()
        val reservoir = Reservoir()
        val tables = Takehiro()
        val tags = ID3Tag()
        val gain = GainAnalysis()
        val presets = Presets()
        val version = Version()
        val vbr = VBRTag()
        val decoder = MPGLib()
        val bridge = Interface()
        val common = Common()
        engine.setModules(gain, bs, presets, privateQuant, quant, vbr, version, tags, decoder)
        bs.setModules(gain, decoder, version, vbr)
        tags.setModules(bs, version)
        presets.setModules(engine)
        quant.setModules(bs, reservoir, privateQuant, tables)
        privateQuant.setModules(tables, reservoir, engine.enc.psy)
        reservoir.setModules(bs)
        tables.setModules(privateQuant)
        vbr.setModules(engine, bs, version)
        decoder.setModules(bridge, common)
        bridge.setModules(vbr, common)
        flags = engine.lame_init().apply {
            num_channels = minOf(channels, 2)
            in_samplerate = rate
            out_samplerate = if (rate % 44100 == 0) 44100 else 48000
            mode = if (channels == 1) MPEGMode.MONO else MPEGMode.JOINT_STEREO
            brate = if (channels == 1) 128 else 192
            quality = 4
            bWriteVbrTag = false
            write_id3tag_automatic = false
        }
        check(engine.lame_init_params(flags) == 0)
    }

    fun write(data: ByteBuffer) {
        data.order(ByteOrder.LITTLE_ENDIAN)
        while (data.remaining() >= channels * 2) {
            val count = minOf(left.size, data.remaining() / (channels * 2))
            repeat(count) { i ->
                var a = data.short.toInt()
                var b = if (channels == 1) a else data.short.toInt()
                if (channels > 2) {
                    val center = data.short.toInt()
                    a = (a * 2 + center) / 3
                    b = (b * 2 + center) / 3
                    data.position(data.position() + (channels - 3) * 2)
                }
                left[i] = a shl 16
                right[i] = b shl 16
            }
            emit(engine.lame_encode_buffer_int(flags, left, right, count, encoded, 0, encoded.size))
            frames += count
        }
    }

    private fun emit(count: Int) {
        check(count >= 0)
        output.write(encoded, 0, count)
    }

    override fun close() {
        try {
            check(frames > 0) { tr("В дорожке нет звука") }
            emit(engine.lame_encode_flush(flags, encoded, 0, encoded.size))
        } finally {
            engine.lame_close(flags)
        }
    }
}
