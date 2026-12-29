package com.lenmus.player.data.tag

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.Locale

/**
 * WAV metadata editor. Common fields are written twice:
 *  - RIFF LIST/INFO for broad player compatibility;
 *  - an embedded ID3v2.3 chunk for album artist, cover art and extended tags.
 */
internal object WavCodec {
    private const val MAX_TAG_CHUNK = 32 * 1024 * 1024

    private data class WavChunk(val id: String, val dataOffset: Long, val size: Long)

    private class CountingOutputStream(out: OutputStream) : FilterOutputStream(out) {
        var count: Long = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            count += len
        }
    }

    fun read(file: File): AudioTagData? = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            val chunks = readLayout(raf)
            val info = chunks
                .firstOrNull { it.id.equals("LIST", ignoreCase = true) && isInfoChunk(raf, it) }
                ?.let { readInfoChunk(raf, it) }
            val id3Bytes = chunks
                .firstOrNull { it.id.trim().equals("id3", ignoreCase = true) }
                ?.let { readChunkData(raf, it) }
            val id3 = id3Bytes?.let { Id3Codec.dataFromTag(Id3Codec.parse(it)) }

            when {
                id3 == null -> info
                info == null -> id3
                else -> id3.copy(
                    title = id3.title ?: info.title,
                    artist = id3.artist ?: info.artist,
                    album = id3.album ?: info.album,
                    genre = id3.genre ?: info.genre,
                    year = id3.year ?: info.year,
                    trackNumber = id3.trackNumber ?: info.trackNumber,
                )
            }
        }
    }.getOrNull()

    fun write(file: File, edit: TagEditRequest) {
        val layout = RandomAccessFile(file, "r").use { raf -> readLayout(raf) }
        val oldTagBytes = layout
            .firstOrNull { it.id.trim().equals("id3", ignoreCase = true) }
            ?.let { chunk ->
                RandomAccessFile(file, "r").use { raf -> readChunkData(raf, chunk) }
            }
        val oldTag = oldTagBytes?.let { Id3Codec.parse(it) }
        val updatedTag = Id3Codec.applyEdit(oldTag, edit)
        val tagData = Id3Codec.dataFromTag(updatedTag)
        val id3Bytes = Id3Codec.serialize(updatedTag)
        val infoBytes = buildInfo(tagData)

        val keep = layout.filterNot { chunk ->
            chunk.id.equals("LIST", ignoreCase = true) && isInfoChunk(file, chunk) ||
                chunk.id.trim().equals("id3", ignoreCase = true)
        }

        FileRewrite.run(file) { temp ->
            var totalBytes = 0L
            FileOutputStream(temp).use { fos ->
                val out = CountingOutputStream(fos)
                out.write("RIFF".toByteArray(Charsets.ISO_8859_1))
                TagBytes.writeLE32(out, 0)
                out.write("WAVE".toByteArray(Charsets.ISO_8859_1))
                RandomAccessFile(file, "r").use { source ->
                    for (chunk in keep) {
                        out.write(chunk.id.toByteArray(Charsets.ISO_8859_1))
                        TagBytes.writeLE32(out, chunk.size.toInt())
                        FileRewrite.copyRange(source, chunk.dataOffset, chunk.dataOffset + chunk.size, out)
                        if (chunk.size and 1L != 0L) out.write(0)
                    }
                }
                if (infoBytes != null) writeWholeChunk(out, "LIST", infoBytes)
                writeWholeChunk(out, "id3 ", id3Bytes)
                totalBytes = out.count
                out.flush()
                fos.fd.sync()
            }
            RandomAccessFile(temp, "rw").use { raf ->
                raf.seek(4)
                raf.write(le32((totalBytes - 8L).toInt()))
            }
        }
    }

    private fun le32(value: Int): ByteArray = byteArrayOf(
        (value and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 24) and 0xFF).toByte(),
    )

    private fun writeWholeChunk(out: OutputStream, id: String, data: ByteArray) {
        out.write(id.toByteArray(Charsets.ISO_8859_1))
        TagBytes.writeLE32(out, data.size)
        out.write(data)
        if (data.size and 1 != 0) out.write(0)
    }

    private fun readLayout(raf: RandomAccessFile): List<WavChunk> {
        require(raf.length() >= 12) { "Файл слишком мал для WAV" }
        val header = ByteArray(12)
        raf.seek(0)
        raf.readFully(header)
        require(String(header, 0, 4, Charsets.ISO_8859_1) == "RIFF") { "Это не RIFF/WAV-файл" }
        require(String(header, 8, 4, Charsets.ISO_8859_1) == "WAVE") { "Это не WAVE-файл" }

        val chunks = mutableListOf<WavChunk>()
        var pos = 12L
        val length = raf.length()
        var guard = 0
        while (pos + 8L <= length) {
            require(++guard <= 1_000_000) { "Слишком много чанков WAV" }
            raf.seek(pos)
            val head = ByteArray(8)
            raf.readFully(head)
            val id = String(head, 0, 4, Charsets.ISO_8859_1)
            val size = TagBytes.readLE32Long(head, 4)
            val dataOffset = pos + 8L
            if (size > length - dataOffset) {
                // Truncated trailing chunk: keep everything before it, ignore the broken tail.
                break
            }
            chunks.add(WavChunk(id, dataOffset, size))
            val next = dataOffset + size + (size and 1L)
            if (next <= pos) break
            pos = next
        }
        return chunks
    }

    private fun readChunkData(raf: RandomAccessFile, chunk: WavChunk, maxSize: Int = MAX_TAG_CHUNK): ByteArray? {
        if (chunk.size < 0 || chunk.size > maxSize) return null
        val bytes = ByteArray(chunk.size.toInt())
        raf.seek(chunk.dataOffset)
        raf.readFully(bytes)
        return bytes
    }

    private fun isInfoChunk(file: File, chunk: WavChunk): Boolean {
        if (!chunk.id.equals("LIST", ignoreCase = true) || chunk.size < 4) return false
        return RandomAccessFile(file, "r").use { isInfoChunk(it, chunk) }
    }

    private fun isInfoChunk(raf: RandomAccessFile, chunk: WavChunk): Boolean {
        if (!chunk.id.equals("LIST", ignoreCase = true) || chunk.size < 4) return false
        val marker = ByteArray(4)
        raf.seek(chunk.dataOffset)
        raf.readFully(marker)
        return String(marker, Charsets.ISO_8859_1) == "INFO"
    }

    private fun readInfoChunk(raf: RandomAccessFile, chunk: WavChunk): AudioTagData? {
        val data = readChunkData(raf, chunk) ?: return null
        if (data.size < 4) return null
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var genre: String? = null
        var year: Int? = null
        var track: Int? = null

        var pos = 4
        while (pos + 8 <= data.size) {
            val id = String(data, pos, 4, Charsets.ISO_8859_1).uppercase(Locale.ROOT)
            val length = TagBytes.readLE32(data, pos + 4)
            pos += 8
            if (length < 0 || length > data.size - pos) break
            val value = decodeInfoText(data, pos, length)
            pos += length + (length and 1)
            if (value.isNullOrBlank()) continue
            when (id) {
                "INAM" -> title = value
                "IART" -> artist = value
                "IPRD" -> album = value
                "IGNR" -> genre = value
                "ICRD" -> year = parseYear(value)
                "ITRK", "IPRT" -> track = parseLeadingInt(value)
            }
        }
        val result = AudioTagData(
            title = cleanTag(title),
            artist = cleanTag(artist),
            album = cleanTag(album),
            genre = cleanTag(genre),
            year = year,
            trackNumber = track,
        )
        return result.takeIf {
            it.title != null || it.artist != null || it.album != null || it.genre != null ||
                it.year != null || it.trackNumber != null
        }
    }

    private fun decodeInfoText(data: ByteArray, start: Int, length: Int): String? {
        var end = start + length
        while (end > start && data[end - 1] == 0.toByte()) end--
        if (end <= start) return null
        val utf8 = String(data, start, end - start, Charsets.UTF_8).trim()
        if ('\uFFFD' !in utf8) return utf8
        return String(data, start, end - start, Charsets.ISO_8859_1).trim()
    }

    private fun buildInfo(data: AudioTagData): ByteArray? {
        val entries = mutableListOf<Pair<String, String>>()
        cleanTag(data.title)?.let { entries.add("INAM" to it) }
        cleanTag(data.artist)?.let { entries.add("IART" to it) }
        cleanTag(data.album)?.let { entries.add("IPRD" to it) }
        cleanTag(data.genre)?.let { entries.add("IGNR" to it) }
        data.year?.let { entries.add("ICRD" to it.toString()) }
        data.trackNumber?.let { entries.add("ITRK" to it.toString()) }
        if (entries.isEmpty()) return null

        val out = ByteArrayOutputStream()
        out.write("INFO".toByteArray(Charsets.ISO_8859_1))
        for ((id, value) in entries) {
            val bytes = (value + "\u0000").toByteArray(Charsets.UTF_8)
            out.write(id.toByteArray(Charsets.ISO_8859_1))
            TagBytes.writeLE32(out, bytes.size)
            out.write(bytes)
            if (bytes.size and 1 != 0) out.write(0)
        }
        return out.toByteArray()
    }
}
