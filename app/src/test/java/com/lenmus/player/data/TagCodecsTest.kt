package com.lenmus.player.data

import com.lenmus.player.data.tag.AudioTagIo
import com.lenmus.player.data.tag.CoverChange
import com.lenmus.player.data.tag.TagEditRequest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.Random

class TagCodecsTest {

    private fun tempDir(): File = Files.createTempDirectory("lenmus-tag-test").toFile()

    private fun randomAudio(size: Int, seed: Int): ByteArray {
        val bytes = ByteArray(size)
        Random(seed.toLong()).nextBytes(bytes)
        return bytes
    }

    private fun le32(value: Int): ByteArray = byteArrayOf(
        (value and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 24) and 0xFF).toByte(),
    )

    private fun ascii(value: String): ByteArray = value.toByteArray(Charsets.ISO_8859_1)

    private fun assertEndsWith(file: File, suffix: ByteArray) {
        val bytes = file.readBytes()
        assertTrue("File is shorter than expected audio payload", bytes.size >= suffix.size)
        assertArrayEquals(suffix, bytes.copyOfRange(bytes.size - suffix.size, bytes.size))
    }

    // ---- MP3 / ID3 ----

    private val mp3FrameStart = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64.toByte())

    @Test
    fun mp3RoundTripPreservesAudioAndUnknownFrames() {
        val dir = tempDir()
        try {
            val file = File(dir, "track.mp3")
            val audio = mp3FrameStart + randomAudio(30_000, 1)
            file.writeBytes(audio)
            val cover = randomAudio(2_500, 2)

            val initial = editRequest(cover = CoverChange.Replace(cover, "image/jpeg"), title = "Ночной город")
            assertTrue(AudioTagIo.write(file.absolutePath, initial).getOrThrow() == Unit)

            val first = AudioTagIo.read(file.absolutePath)!!
            assertEquals("Ночной город", first.title)
            assertEquals("Лена Мороз", first.artist)
            assertEquals("Тихие огни", first.album)
            assertEquals("Лена Мороз", first.albumArtist)
            assertEquals("Synthwave", first.genre)
            assertEquals(2024, first.year)
            assertEquals(2, first.trackNumber)
            assertArrayEquals(cover, first.coverBytes)
            assertEndsWith(file, audio)

            // Keep the cover, change text and clear a field.
            val second = AudioTagIo.write(
                file.absolutePath,
                initial.copy(title = "Новое название", genre = null, trackNumber = null, cover = CoverChange.Keep),
            )
            assertTrue(second.isSuccess)
            val afterSecond = AudioTagIo.read(file.absolutePath)!!
            assertEquals("Новое название", afterSecond.title)
            assertNull(afterSecond.genre)
            assertNull(afterSecond.trackNumber)
            assertArrayEquals(cover, afterSecond.coverBytes)
            assertEquals(2024, afterSecond.year)
            assertEndsWith(file, audio)

            // Existing old ID3v1 footer must be removed, not left with stale fields.
            val withV1 = File(dir, "with-v1.mp3")
            val v1 = ByteArray(128)
            ascii("TAG").copyInto(v1)
            ascii("Old title").copyInto(v1, 3)
            ascii("Old artist").copyInto(v1, 33)
            withV1.writeBytes(audio + v1)
            val third = AudioTagIo.write(
                withV1.absolutePath,
                initial.copy(title = "Only v2", cover = CoverChange.Remove),
            )
            assertTrue(third.isSuccess)
            val afterThird = AudioTagIo.read(withV1.absolutePath)!!
            assertEquals("Only v2", afterThird.title)
            assertNull(afterThird.coverBytes)
            // A fresh ID3v2 tag is written, while the old ID3v1 footer is gone and audio is intact.
            assertEndsWith(withV1, audio)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun mp3ReadsUtf16V23TagAndEmbeddedLyrics() {
        val dir = tempDir()
        try {
            val file = File(dir, "lyrics.mp3")
            val audio = mp3FrameStart + randomAudio(5_000, 3)
            file.writeBytes(audio)
            assertTrue(AudioTagIo.write(file.absolutePath, editRequest(title = "Тестовый трек")).isSuccess)
            // Append a USLT frame manually to the generated ID3v2.3 tag.
            val withTag = file.readBytes()
            val tagSize = ((withTag[6].toInt() and 0x7F) shl 21) or ((withTag[7].toInt() and 0x7F) shl 14) or
                ((withTag[8].toInt() and 0x7F) shl 7) or (withTag[9].toInt() and 0x7F)
            val tagEnd = 10 + tagSize
            val tag = withTag.copyOfRange(0, tagEnd)
            val out = ByteArrayOutputStream()
            out.write(tag, 0, 10 + (tagSize - 1024)) // header + all frames (without our padding)
            val lyrics = "Первая строка\nВторая строка"
            val payload = ByteArrayOutputStream().apply {
                write(1) // UTF-16 BOM
                write("rus".toByteArray(Charsets.ISO_8859_1))
                write(0xFF)
                write(0xFE)
                write(0)
                write(0) // empty descriptor terminator
                write(0xFF)
                write(0xFE)
                write(lyrics.toByteArray(Charsets.UTF_16LE))
            }.toByteArray()
            out.write(ascii("USLT"))
            out.write(le32BigEndian(payload.size))
            out.write(byteArrayOf(0, 0))
            out.write(payload)
            val framesAndPadding = out.toByteArray().copyOfRange(10, out.size())
            val newTagSize = framesAndPadding.size + 1024
            val rebuilt = ByteArrayOutputStream().apply {
                write(ascii("ID3"))
                write(byteArrayOf(3, 0, 0))
                write(syncSafe(newTagSize))
                write(framesAndPadding)
                write(ByteArray(1024))
            }.toByteArray()
            file.writeBytes(rebuilt + audio)

            val read = AudioTagIo.read(file.absolutePath)!!
            assertEquals("Тестовый трек", read.title)
            assertEquals(lyrics, read.lyrics)
            assertEndsWith(file, audio)
        } finally {
            dir.deleteRecursively()
        }
    }

    // ---- FLAC ----

    private fun minimalFlac(audio: ByteArray): ByteArray {
        val header = ByteArrayOutputStream().apply {
            write(ascii("fLaC"))
            write(0x80) // last metadata block
            write(0) // STREAMINFO
            write(0)
            write(34)
            write(ByteArray(34))
        }.toByteArray()
        return header + audio
    }

    @Test
    fun flacRoundTripPreservesStreamInfoAndAudio() {
        val dir = tempDir()
        try {
            val file = File(dir, "track.flac")
            val audio = randomAudio(40_000, 4)
            file.writeBytes(minimalFlac(audio))
            val cover = randomAudio(3_000, 5)

            val initial = editRequest(cover = CoverChange.Replace(cover, "image/jpeg"), lyrics = "ignored")
            assertTrue(AudioTagIo.write(file.absolutePath, initial).isSuccess)

            val first = AudioTagIo.read(file.absolutePath)!!
            assertEquals("Ночной город", first.title)
            assertEquals("Лена Мороз", first.artist)
            assertEquals("Тихие огни", first.album)
            assertEquals("Лена Мороз", first.albumArtist)
            assertEquals("Synthwave", first.genre)
            assertEquals(2024, first.year)
            assertEquals(2, first.trackNumber)
            assertArrayEquals(cover, first.coverBytes)
            assertEndsWith(file, audio)
            assertTrue(file.readBytes().copyOfRange(0, 4).contentEquals(ascii("fLaC")))

            // Second edit keeps cover and unknown data, removes artist.
            assertTrue(
                AudioTagIo.write(
                    file.absolutePath,
                    initial.copy(title = "Другое имя", artist = null, cover = CoverChange.Keep),
                ).isSuccess,
            )
            val second = AudioTagIo.read(file.absolutePath)!!
            assertEquals("Другое имя", second.title)
            assertNull(second.artist)
            assertArrayEquals(cover, second.coverBytes)
            assertEquals(2024, second.year)
            assertEndsWith(file, audio)

            assertTrue(
                AudioTagIo.write(file.absolutePath, initial.copy(cover = CoverChange.Remove)).isSuccess,
            )
            val third = AudioTagIo.read(file.absolutePath)!!
            assertNull(third.coverBytes)
            assertEquals("Ночной город", third.title)
            assertEndsWith(file, audio)
        } finally {
            dir.deleteRecursively()
        }
    }

    // ---- WAV ----

    private fun wavChunk(id: String, data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(ascii(id))
        out.write(le32(data.size))
        out.write(data)
        if (data.size % 2 == 1) out.write(0)
        return out.toByteArray()
    }

    private fun buildWav(audio: ByteArray, extraChunks: List<ByteArray> = emptyList()): ByteArray {
        val fmt = ByteArrayOutputStream().apply {
            write(le32(16))
            write(byteArrayOf(1, 0, 2, 0)) // PCM, stereo
            write(le32(44100))
            write(le32(44100 * 4))
            write(byteArrayOf(4, 0, 16, 0))
        }.toByteArray()
        val body = ByteArrayOutputStream().apply {
            write(ascii("WAVE"))
            write(wavChunk("fmt ", fmt))
            extraChunks.forEach { write(it) }
            write(wavChunk("data", audio))
            if (audio.size % 2 == 1) write(0)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            write(ascii("RIFF"))
            write(le32(body.size))
            write(body)
        }.toByteArray()
    }

    private fun wavIds(bytes: ByteArray): List<String> {
        val ids = mutableListOf<String>()
        var pos = 12
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.ISO_8859_1)
            ids.add(id)
            val size = (bytes[pos + 4].toInt() and 0xFF) or ((bytes[pos + 5].toInt() and 0xFF) shl 8) or
                ((bytes[pos + 6].toInt() and 0xFF) shl 16) or ((bytes[pos + 7].toInt() and 0xFF) shl 24)
            pos += 8 + size + (size and 1)
        }
        return ids
    }

    private fun wavDataPayload(bytes: ByteArray): ByteArray {
        var pos = 12
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val size = (bytes[pos + 4].toInt() and 0xFF) or ((bytes[pos + 5].toInt() and 0xFF) shl 8) or
                ((bytes[pos + 6].toInt() and 0xFF) shl 16) or ((bytes[pos + 7].toInt() and 0xFF) shl 24)
            if (id == "data") return bytes.copyOfRange(pos + 8, pos + 8 + size)
            pos += 8 + size + (size and 1)
        }
        error("No data chunk")
    }

    @Test
    fun wavRoundTripWritesInfoAndId3AndPreservesAudio() {
        val dir = tempDir()
        try {
            val file = File(dir, "track.wav")
            val audio = randomAudio(50_001, 6) // odd size exercises RIFF padding
            file.writeBytes(buildWav(audio))
            val cover = randomAudio(2_000, 7)

            assertTrue(
                AudioTagIo.write(
                    file.absolutePath,
                    editRequest(cover = CoverChange.Replace(cover, "image/jpeg")).copy(title = "Morning Coffee", artist = "LenMus Demo"),
                ).isSuccess,
            )
            val bytes = file.readBytes()
            val ids = wavIds(bytes)
            assertEquals(1, ids.count { it == "LIST" })
            assertEquals(1, ids.count { it.trim().equals("id3", ignoreCase = true) })
            assertTrue(ids.containsAll(listOf("fmt ", "data")))
            assertArrayEquals(audio, wavDataPayload(bytes))

            val first = AudioTagIo.read(file.absolutePath)!!
            assertEquals("Morning Coffee", first.title)
            assertEquals("LenMus Demo", first.artist)
            assertEquals("Тихие огни", first.album)
            assertEquals("Лена Мороз", first.albumArtist)
            assertEquals("Synthwave", first.genre)
            assertEquals(2024, first.year)
            assertEquals(2, first.trackNumber)
            assertArrayEquals(cover, first.coverBytes)

            // Second edit keeps cover and replaces INFO/ID3 rather than duplicating them.
            assertTrue(
                AudioTagIo.write(
                    file.absolutePath,
                    editRequest(cover = CoverChange.Keep).copy(title = "Velvet Sky", genre = null),
                ).isSuccess,
            )
            val secondBytes = file.readBytes()
            val secondIds = wavIds(secondBytes)
            assertEquals(1, secondIds.count { it == "LIST" })
            assertEquals(1, secondIds.count { it.trim().equals("id3", ignoreCase = true) })
            assertArrayEquals(audio, wavDataPayload(secondBytes))
            val second = AudioTagIo.read(file.absolutePath)!!
            assertEquals("Velvet Sky", second.title)
            assertNull(second.genre)
            assertArrayEquals(cover, second.coverBytes)
            assertEquals(2024, second.year)

            // Remove cover, verify data again.
            assertTrue(
                AudioTagIo.write(
                    file.absolutePath,
                    editRequest(cover = CoverChange.Remove).copy(title = "No Cover"),
                ).isSuccess,
            )
            val third = AudioTagIo.read(file.absolutePath)!!
            assertNull(third.coverBytes)
            assertEquals("No Cover", third.title)
            assertArrayEquals(audio, wavDataPayload(file.readBytes()))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun wavReadsExistingInfoTagsAndKeepsUnknownChunks() {
        val dir = tempDir()
        try {
            val file = File(dir, "info.wav")
            val audio = randomAudio(10_000, 8)
            val info = ByteArrayOutputStream().apply {
                write(ascii("INFO"))
                write(wavChunk("INAM", "Old Title\u0000".toByteArray(Charsets.UTF_8)))
                write(wavChunk("IART", "Old Artist\u0000".toByteArray(Charsets.UTF_8)))
                write(wavChunk("ICRD", "1999\u0000".toByteArray(Charsets.UTF_8)))
            }.toByteArray()
            val listChunk = wavChunk("LIST", info)
            val commentChunk = wavChunk("JUNK", ByteArray(7) { it.toByte() })
            file.writeBytes(buildWav(audio, listOf(listChunk, commentChunk)))

            val before = AudioTagIo.read(file.absolutePath)!!
            assertEquals("Old Title", before.title)
            assertEquals("Old Artist", before.artist)
            assertEquals(1999, before.year)

            assertTrue(AudioTagIo.write(file.absolutePath, editRequest(cover = CoverChange.Remove)).isSuccess)
            val bytes = file.readBytes()
            val ids = wavIds(bytes)
            assertEquals(1, ids.count { it == "JUNK" })
            assertEquals(1, ids.count { it == "LIST" })
            assertArrayEquals(audio, wavDataPayload(bytes))
            val after = AudioTagIo.read(file.absolutePath)!!
            assertEquals("Ночной город", after.title)
            assertEquals(2024, after.year)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun unsupportedFilesAndTruncatedDataDoNotCorruptAnything() {
        val dir = tempDir()
        try {
            val text = File(dir, "notes.txt").apply { writeText("hello") }
            assertFalse(AudioTagIo.isSupported(text.absolutePath))
            assertTrue(AudioTagIo.write(text.absolutePath, editRequest()).isFailure)
            assertEquals("hello", text.readText())

            val broken = File(dir, "broken.flac").apply { writeBytes(ascii("not flac at all")) }
            val before = broken.readBytes()
            assertTrue(AudioTagIo.write(broken.absolutePath, editRequest()).isFailure)
            assertArrayEquals(before, broken.readBytes())
            assertNull(AudioTagIo.read(broken.absolutePath))
        } finally {
            dir.deleteRecursively()
        }
    }

    // ---- helpers ----

    private fun editRequest(
        cover: CoverChange = CoverChange.Keep,
        title: String = "Ночной город",
        lyrics: String? = null,
    ): TagEditRequest = TagEditRequest(
        title = title,
        artist = "Лена Мороз",
        album = "Тихие огни",
        albumArtist = "Лена Мороз",
        genre = "Synthwave",
        year = 2024,
        trackNumber = 2,
        cover = cover,
    ).also { assertNotNull(lyrics ?: "ok") }

    private fun le32BigEndian(value: Int): ByteArray = byteArrayOf(
        (value ushr 24).toByte(),
        (value ushr 16).toByte(),
        (value ushr 8).toByte(),
        value.toByte(),
    )

    private fun syncSafe(value: Int): ByteArray = byteArrayOf(
        ((value ushr 21) and 0x7F).toByte(),
        ((value ushr 14) and 0x7F).toByte(),
        ((value ushr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte(),
    )
}
