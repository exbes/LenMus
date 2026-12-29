package com.lenmus.player.data

import com.lenmus.player.data.db.Track
import org.junit.Assert.*
import org.junit.Test

class VisibilityTest {
    @Test fun voices() {
        val music = Track(12, folderPath = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Audio", fileName = "song.mp3")
        assertFalse(isVoice(music))
        assertTrue(isVoice(music.copy(fileName = "PTT-20260101-WA0001.opus")))
        val voice = music.copy(folderPath = "WhatsApp/Media/WhatsApp Voice Notes/202612")
        assertTrue(Visibility().excludes(voice))
        assertFalse(Visibility(voices = true).excludes(voice))
        assertTrue(Visibility(setOf(12L), voices = true).excludes(music))
    }
    @Test fun playlistKeepsHiddenAndDeduplicates() {
        assertEquals(listOf(3L, 2L, 4L), mergeOrder(listOf(1,2,3), setOf(1,3), listOf(3,4,4)))
        assertEquals(listOf(2L), mergeOrder(listOf(1,2,3), setOf(1,3), emptyList()))
    }
}
