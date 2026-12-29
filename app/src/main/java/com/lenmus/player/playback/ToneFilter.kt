package com.lenmus.player.playback

import kotlin.math.*

internal val bands = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

// Peaking biquads, one pair of delay registers per channel.
internal class ToneFilter(rate: Int, channels: Int, levels: List<Int>) {
    private class Peak(hz: Int, rate: Int, db: Int, channels: Int) {
        private val angle = 2 * PI * hz / rate
        private val alpha = sin(angle) / 2.8
        private val a = 10.0.pow(db / 40.0)
        private val norm = 1.0 / (1 + alpha / a)
        private val b0 = (1 + alpha * a) * norm
        private val b1 = -2 * cos(angle) * norm
        private val b2 = (1 - alpha * a) * norm
        private val a2 = (1 - alpha / a) * norm
        private val z1 = DoubleArray(channels)
        private val z2 = DoubleArray(channels)
        fun run(x: Double, ch: Int): Double {
            val y = x * b0 + z1[ch]
            z1[ch] = b1 * (x - y) + z2[ch]
            z2[ch] = b2 * x - a2 * y
            return y
        }
    }
    private val peaks = levels.mapIndexedNotNull { i, db ->
        if (db == 0 || bands[i] >= rate * .48) null else Peak(bands[i], rate, db, channels)
    }.toTypedArray()
    private val headroom = 10.0.pow(-maxOf(0, levels.maxOrNull() ?: 0) / 20.0)
    fun sample(input: Int, channel: Int): Double {
        var value = input * headroom
        for (peak in peaks) value = peak.run(value, channel)
        return value
    }
}
