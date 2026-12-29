package com.lenmus.player.playback

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class ToneFilterTest {
    @Test fun flatCurvePreservesInput() {
        val tone = ToneFilter(44100, 2, List(10) { 0 })
        for (x in listOf(-32768, 0, 1000, 32767)) assertEquals(x.toDouble(), tone.sample(x, 0), 0.0001)
    }
    @Test fun cutIsSelectiveAndChannelsStayIndependent() {
        fun amplitude(hz: Int): Double {
            val tone = ToneFilter(48000, 2, bands.map { if (it == 1000) -12 else 0 })
            var sum = 0.0
            repeat(4800) { i ->
                val x = (10000 * sin(2 * PI * i * hz / 48000)).toInt()
                val y = tone.sample(x, 0)
                if (i > 2400) sum += y * y
                assertEquals(0.0, tone.sample(0, 1), 0.0)
            }
            return sqrt(sum/2400)
        }
        assertTrue(amplitude(1000) < amplitude(100) * .3)
    }
}
