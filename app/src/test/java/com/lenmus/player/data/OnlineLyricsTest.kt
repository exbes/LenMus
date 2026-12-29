package com.lenmus.player.data

import com.lenmus.player.data.db.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineLyricsTest {
    private fun track(
        title: String,
        artist: String? = null,
        fileName: String = "$title.mp3",
        durationMs: Long = 0L,
    ) = Track(
        id = 1L,
        fileName = fileName,
        title = title,
        artist = artist,
        durationMs = durationMs,
    )

    private fun candidate(
        title: String,
        artist: String,
        durationMs: Long = 0L,
        synced: Boolean = false,
        raw: String = "[00:01.00]line",
    ) = LyricsCandidate(
        id = title.hashCode().toLong(),
        title = title,
        artist = artist,
        durationMs = durationMs,
        synced = synced,
        raw = raw,
    )

    @Test
    fun normalizeKeyStripsMetadataAndDiacritics() {
        assertEquals("morning coffee", normalizeLyricsKey("03 - Morning Coffee (Official Video)"))
        assertEquals("beyonce halo", normalizeLyricsKey("Beyoncé — Halo [Remastered 2011]"))
        assertEquals("елка", normalizeLyricsKey("Ёлка feat. X"))
    }

    @Test
    fun queryUsesFilenameWhenArtistIsMissing() {
        val withArtistInFile = buildLyricsQuery(
            track(
                title = "Focus Lab - Paper Planes",
                artist = null,
                fileName = "Focus Lab - Paper Planes.mp3",
            ),
        )
        assertEquals("Paper Planes", withArtistInFile.title)
        assertEquals("Focus Lab", withArtistInFile.artist)

        val numberedTrack = buildLyricsQuery(
            track(title = "03 - Morning Coffee", artist = null, fileName = "03 - Morning Coffee.mp3"),
        )
        assertEquals("Morning Coffee", numberedTrack.title)
        assertEquals(null, numberedTrack.artist)
    }

    @Test
    fun queryCleansTitleForKnownArtist() {
        val query = buildLyricsQuery(
            track(
                title = "Paper Planes (Live)",
                artist = "Focus Lab",
                fileName = "Paper Planes.mp3",
            ),
        )
        assertEquals("Paper Planes", query.title)
        assertEquals("Focus Lab", query.artist)
    }

    @Test
    fun rankingPrefersExactSyncedMatchWithCloseDuration() {
        val best = candidate("Paper Planes", "Focus Lab", 46000L, synced = true)
        val plain = candidate("Paper Planes", "Focus Lab", 47000L, synced = false)
        val far = candidate("Paper Planes", "Focus Lab", 90000L, synced = true)
        val cover = candidate("Paper Planes", "Other Artist", 46000L, synced = true)
        val wrong = candidate("Other Song", "Focus Lab", 46000L, synced = true)

        val ranked = rankLyricsCandidates(
            candidates = listOf(wrong, cover, far, plain, best),
            query = LyricsQuery("Paper Planes", "Focus Lab"),
            durationMs = 46000L,
        )

        assertEquals(best, ranked.first())
        assertTrue(ranked.contains(plain))
        assertTrue(ranked.contains(far))
        assertTrue(!ranked.contains(cover))
        assertTrue(!ranked.contains(wrong))
    }

    @Test
    fun rankingAllowsTitleOnlyWhenArtistIsUnknown() {
        val first = candidate("Aqua", "Some Artist", 64000L, synced = true)
        val second = candidate("Aqua", "Another Artist", 64000L, synced = false)
        val ranked = rankLyricsCandidates(
            candidates = listOf(second, first),
            query = LyricsQuery("Aqua", null),
            durationMs = 64000L,
        )
        assertEquals(listOf(first, second), ranked)
    }

    @Test
    fun decodeLyricsHandlesBomAndLegacyEncoding() {
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "Привет".toByteArray(Charsets.UTF_8)
        assertEquals("Привет", decodeLyricsBytes(utf8Bom))

        val utf16Le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            "Текст".toByteArray(Charsets.UTF_16LE)
        assertEquals("Текст", decodeLyricsBytes(utf16Le))

        val cp1251 = runCatching { java.nio.charset.Charset.forName("windows-1251") }.getOrNull()
        if (cp1251 != null) {
            assertEquals("Привет", decodeLyricsBytes("Привет".toByteArray(cp1251)))
        }
        assertNotNull(decodeLyricsBytes("plain".toByteArray()))
    }
}
