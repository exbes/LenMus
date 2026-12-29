package com.lenmus.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class M3uCodecTest {

    @Test
    fun encodeThenParseKeepsOrderMetadataAndCyrillicPaths() {
        val tracks = listOf(
            M3uTrack("/storage/emulated/0/Music/Тихие огни/01 - Ночной город.mp3", "Ночной город", "Лена Мороз", 76_400L),
            M3uTrack("/storage/emulated/0/Music/Фокус/04 - Deep Focus.flac", "Deep Focus", "Focus Lab", 62_000L),
            M3uTrack("/storage/emulated/0/Music/Разное/03 - Morning Coffee.wav", "Morning Coffee", "LenMus Demo", 30_000L),
        )

        val encoded = M3uCodec.encode("В дорогу", tracks)
        val parsed = M3uCodec.parse(encoded)

        assertEquals("#EXTM3U", encoded.lineSequence().first())
        assertEquals("В дорогу", M3uCodec.playlistName(encoded))
        assertEquals(3, parsed.size)
        assertEquals(tracks.map { it.path }, parsed.map { it.location })
        assertEquals("Ночной город", parsed[0].title)
        assertEquals("Лена Мороз", parsed[0].artist)
        assertEquals(76, parsed[0].durationSec)
        assertEquals("Focus Lab", parsed[1].artist)
        assertEquals(30, parsed[2].durationSec)
    }

    @Test
    fun parsesStandardM3uWithCommentsAndMissingExtinf() {
        val raw = "\uFEFF#EXTM3U\r\n# a comment\r\n#EXTINF:123,Artist Name - Song Title\r\n/sdcard/Music/song.mp3\r\n#EXTINF:45,Only Title\r\n/sdcard/Music/other.flac\r\n#EXTINF:-1,Group - Unknown length\r\n/sdcard/Music/third.wav\r\n/sdcard/Music/noinfo.mp3\r\n"

        val parsed = M3uCodec.parse(raw)

        assertEquals(4, parsed.size)
        assertEquals("/sdcard/Music/song.mp3", parsed[0].location)
        assertEquals("Song Title", parsed[0].title)
        assertEquals("Artist Name", parsed[0].artist)
        assertEquals(123, parsed[0].durationSec)
        assertEquals("Only Title", parsed[1].title)
        assertNull(parsed[1].artist)
        assertEquals(45, parsed[1].durationSec)
        assertEquals(-1, parsed[2].durationSec)
        assertNull(parsed[3].title)
        assertEquals(-1, parsed[3].durationSec)
    }

    @Test
    fun emptyOrGarbageInputProducesNoEntries() {
        assertEquals(emptyList<M3uEntry>(), M3uCodec.parse(""))
        assertEquals(emptyList<M3uEntry>(), M3uCodec.parse("#EXTM3U\n#PLAYLIST:Пусто\n"))
        assertNull(M3uCodec.playlistName("#EXTM3U\n"))
    }

    @Test
    fun toPathHandlesFileUrisWindowsSeparatorsAndQuotes() {
        assertEquals("/storage/emulated/0/Music/A B.mp3", M3uCodec.toPath("file:///storage/emulated/0/Music/A%20B.mp3"))
        assertEquals("/storage/emulated/0/Music/A B.mp3", M3uCodec.toPath("\"/storage/emulated/0/Music/A B.mp3\""))
        assertEquals("Music/Rock/song.mp3", M3uCodec.toPath("Music\\Rock\\song.mp3"))
        assertEquals("", M3uCodec.toPath("   "))
    }

    @Test
    fun encodeSkipsBlankPathsAndNormalizesNewlinesInMetadata() {
        val text = M3uCodec.encode(
            "Test\nList",
            listOf(
                M3uTrack("/music/one.mp3", "Line 1\nLine 2", "Artist\r\nName", 0L),
                M3uTrack("", "No path", "Artist", 1_000L),
            ),
        )
        val parsed = M3uCodec.parse(text)

        assertEquals(1, parsed.size)
        assertEquals("/music/one.mp3", parsed[0].location)
        assertEquals("Artist  Name", parsed[0].artist)
        assertEquals("Line 1 Line 2", parsed[0].title)
        assertEquals(0, parsed[0].durationSec)
    }
}
