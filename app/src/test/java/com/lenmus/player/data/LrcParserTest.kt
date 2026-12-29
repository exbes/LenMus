package com.lenmus.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parsesSyncedLyricsWithMetadataAndMultipleTimestamps() {
        val raw = """
            [ti:Северный ветер]
            [ar:Лена Мороз]
            [00:02.00]Первая строка
            [00:05.5]Вторая <00:05.7>строка
            [00:10.25][00:20.00]Припев
            [00:15]
        """.trimIndent()

        val parsed = LrcParser.parse(raw)

        assertTrue(parsed.synced)
        assertEquals(4, parsed.lines.size)
        assertEquals(LyricLine(2_000L, "Первая строка"), parsed.lines[0])
        assertEquals(LyricLine(5_500L, "Вторая строка"), parsed.lines[1])
        assertEquals(LyricLine(10_250L, "Припев"), parsed.lines[2])
        assertEquals(LyricLine(20_000L, "Припев"), parsed.lines[3])
    }

    @Test
    fun appliesEmbeddedOffsetAndSortsLines() {
        val raw = """
            [offset:500]
            [00:10.00]Позже
            [00:03.00]Раньше
            [00:06.00]Середина
        """.trimIndent()

        val parsed = LrcParser.parse(raw)

        assertTrue(parsed.synced)
        assertEquals(listOf(2_500L, 5_500L, 9_500L), parsed.lines.map { it.timeMs })
        assertEquals(listOf("Раньше", "Середина", "Позже"), parsed.lines.map { it.text })
    }

    @Test
    fun parsesPlainLyricsAndDropsMetadata() {
        val raw = "[ar:Исполнитель]\r\n\r\nПервая строка\r\nВторая строка\r\n\r\nТретья строка\r\n[al:Альбом]\r\n"

        val parsed = LrcParser.parse(raw)

        assertFalse(parsed.synced)
        assertEquals(
            listOf("Первая строка", "Вторая строка", "", "Третья строка"),
            parsed.lines.map { it.text },
        )
        assertTrue(parsed.lines.all { it.timeMs == null })
    }

    @Test
    fun supportsColonFractionsAndMilliseconds() {
        val parsed = LrcParser.parse("[01:02:34]A\n[00:01.234]B\n[00:02.5]C")

        assertTrue(parsed.synced)
        assertEquals(listOf(1_234L, 2_500L, 62_340L), parsed.lines.map { it.timeMs })
        assertEquals(listOf("B", "C", "A"), parsed.lines.map { it.text })
    }

    @Test
    fun findsActiveLineWithUserOffset() {
        val parsed = LrcParser.parse("[00:05.00]A\n[00:10.00]B\n[00:15.00]C")
        val lines = parsed.lines

        assertEquals(-1, LrcParser.activeLineIndex(lines, 4_999L))
        assertEquals(0, LrcParser.activeLineIndex(lines, 5_000L))
        assertEquals(1, LrcParser.activeLineIndex(lines, 12_000L))
        // +500 ms delays lyrics, so at 10.2 s line A is still active.
        assertEquals(0, LrcParser.activeLineIndex(lines, 10_200L, 500L))
        assertEquals(1, LrcParser.activeLineIndex(lines, 10_500L, 500L))
        // Negative offset rushes lyrics.
        assertEquals(2, LrcParser.activeLineIndex(lines, 14_600L, -500L))
    }

    @Test
    fun emptyInputProducesEmptyLyrics() {
        val parsed = LrcParser.parse("  \n\n")
        assertFalse(parsed.synced)
        assertTrue(parsed.lines.isEmpty())
    }
}
