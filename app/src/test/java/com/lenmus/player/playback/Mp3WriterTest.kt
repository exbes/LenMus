package com.lenmus.player.playback

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import org.junit.Assert.*
import org.junit.Test

class Mp3WriterTest {
    @Test fun monoAndStereoFrames() {
        for ((rate, channels) in listOf(44100 to 1, 48000 to 2, 22050 to 1)) {
            val out = ByteArrayOutputStream()
            Mp3Writer(rate, channels, out).use {
                it.write(ByteBuffer.allocate(rate * channels * 2))
            }
            val mp3 = out.toByteArray()
            assertTrue(mp3.size > 14000)
            assertEquals(255, mp3[0].toInt() and 255)
            assertEquals(224, mp3[1].toInt() and 224)
        }
    }
}
