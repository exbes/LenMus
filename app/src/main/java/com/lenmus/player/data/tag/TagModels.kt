package com.lenmus.player.data.tag

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class AudioTagData(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val genre: String? = null,
    val year: Int? = null,
    val trackNumber: Int? = null,
    val lyrics: String? = null,
    val coverBytes: ByteArray? = null,
    val coverMime: String? = null,
)

data class CoverData(val bytes: ByteArray, val mime: String)

sealed interface CoverChange {
    data object Keep : CoverChange
    data object Remove : CoverChange
    class Replace(val bytes: ByteArray, val mime: String) : CoverChange
}

data class TagEditRequest(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val genre: String? = null,
    val year: Int? = null,
    val trackNumber: Int? = null,
    val cover: CoverChange = CoverChange.Keep,
)

/**
 * Reads and writes embedded audio metadata for MP3 (ID3v2), FLAC (Vorbis comments)
 * and WAV (RIFF INFO + embedded ID3 chunk). All writes go through a temporary file
 * in the same folder and replace the original only after the new file is complete.
 */
object AudioTagIo {
    fun isSupported(path: String): Boolean = extension(path) in setOf("mp3", "flac", "wav")

    fun read(path: String): AudioTagData? {
        val file = File(path)
        if (!file.isFile) return null
        return runCatching {
            when (extension(path)) {
                "mp3" -> Id3Codec.readMp3(file)
                "flac" -> FlacCodec.read(file)
                "wav" -> WavCodec.read(file)
                else -> null
            }
        }.getOrNull()
    }

    fun write(path: String, edit: TagEditRequest): Result<Unit> = runCatching {
        val file = File(path)
        require(file.isFile && file.canRead()) { "Файл недоступен для чтения" }
        when (extension(path)) {
            "mp3" -> Id3Codec.writeMp3(file, edit)
            "flac" -> FlacCodec.write(file, edit)
            "wav" -> WavCodec.write(file, edit)
            else -> error("Редактирование тегов для этого формата не поддерживается")
        }
    }

    private fun extension(path: String): String = path.substringAfterLast('.', "").lowercase()
}

internal fun cleanTag(value: String?): String? = value?.trim()?.takeIf { it.isNotEmpty() }

internal fun parseLeadingInt(value: String?): Int? {
    val text = value?.trim().orEmpty()
    if (text.isEmpty()) return null
    return text.takeWhile { it.isDigit() }.toIntOrNull()
}

internal fun parseYear(value: String?): Int? {
    val text = value?.trim().orEmpty()
    val match = Regex("(\\d{4})").find(text) ?: return null
    return match.groupValues[1].toIntOrNull()
}

internal object TagBytes {
    fun readBE32(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)

    fun readLE32(data: ByteArray, offset: Int): Int =
        (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8) or
            ((data[offset + 2].toInt() and 0xFF) shl 16) or
            ((data[offset + 3].toInt() and 0xFF) shl 24)

    fun readLE32Long(data: ByteArray, offset: Int): Long = readLE32(data, offset).toLong() and 0xFFFFFFFFL

    fun writeBE32(out: OutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    fun writeLE32(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }

    fun putBE32(data: ByteArray, offset: Int, value: Int) {
        data[offset] = (value ushr 24).toByte()
        data[offset + 1] = (value ushr 16).toByte()
        data[offset + 2] = (value ushr 8).toByte()
        data[offset + 3] = value.toByte()
    }

    fun syncSafeToInt(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0x7F) shl 21) or
            ((data[offset + 1].toInt() and 0x7F) shl 14) or
            ((data[offset + 2].toInt() and 0x7F) shl 7) or
            (data[offset + 3].toInt() and 0x7F)

    fun intToSyncSafe(value: Int): ByteArray = byteArrayOf(
        ((value ushr 21) and 0x7F).toByte(),
        ((value ushr 14) and 0x7F).toByte(),
        ((value ushr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte(),
    )

    fun be24(value: Int): ByteArray = byteArrayOf(
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte(),
    )

    fun le24(value: Int): ByteArray = byteArrayOf(
        (value and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
    )

    fun deUnsync(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(data.size)
        var i = 0
        while (i < data.size) {
            val value = data[i].toInt() and 0xFF
            out.write(value)
            if (value == 0xFF && i + 1 < data.size && (data[i + 1].toInt() and 0xFF) == 0x00) {
                i += 2
            } else {
                i++
            }
        }
        return out.toByteArray()
    }

    fun readLatin1(data: ByteArray, start: Int, endExclusive: Int): String =
        String(data, start, (endExclusive - start).coerceAtLeast(0), Charsets.ISO_8859_1)
}

internal object FileRewrite {
    fun run(target: File, write: (File) -> Unit) {
        val parent = target.absoluteFile.parentFile ?: error("Не удалось определить папку файла")
        val temp = File.createTempFile(".lenmus-", ".tmp", parent)
        try {
            write(temp)
            try {
                Files.move(
                    temp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    fun copyRange(source: RandomAccessFile, start: Long, endExclusive: Long, out: OutputStream) {
        if (endExclusive <= start) return
        source.seek(start)
        val buffer = ByteArray(64 * 1024)
        var remaining = endExclusive - start
        while (remaining > 0) {
            val toRead = minOf(buffer.size.toLong(), remaining).toInt()
            val read = source.read(buffer, 0, toRead)
            if (read < 0) break
            out.write(buffer, 0, read)
            remaining -= read
        }
    }
}

internal object ImageDimensions {
    fun read(bytes: ByteArray): Pair<Int, Int> {
        return runCatching {
            when {
                bytes.size >= 24 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
                    bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte() -> {
                    val width = TagBytes.readBE32(bytes, 16)
                    val height = TagBytes.readBE32(bytes, 20)
                    width to height
                }
                bytes.size >= 4 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> jpegSize(bytes)
                else -> 0 to 0
            }
        }.getOrDefault(0 to 0)
    }

    private fun jpegSize(bytes: ByteArray): Pair<Int, Int> {
        var pos = 2
        while (pos + 9 < bytes.size) {
            if ((bytes[pos].toInt() and 0xFF) != 0xFF) {
                pos++
                continue
            }
            while (pos < bytes.size && (bytes[pos].toInt() and 0xFF) == 0xFF) pos++
            if (pos >= bytes.size) break
            val marker = bytes[pos].toInt() and 0xFF
            pos++
            if (marker == 0xD8 || marker == 0xD9 || marker in 0xD0..0xD7) continue
            if (pos + 1 >= bytes.size) break
            val length = ((bytes[pos].toInt() and 0xFF) shl 8) or (bytes[pos + 1].toInt() and 0xFF)
            if (length < 2) break
            val isSof = marker in 0xC0..0xC3 || marker in 0xC5..0xC7 ||
                marker in 0xC9..0xCB || marker in 0xCD..0xCF
            if (isSof && pos + 7 < bytes.size) {
                val height = ((bytes[pos + 3].toInt() and 0xFF) shl 8) or (bytes[pos + 4].toInt() and 0xFF)
                val width = ((bytes[pos + 5].toInt() and 0xFF) shl 8) or (bytes[pos + 6].toInt() and 0xFF)
                return width to height
            }
            pos += length
        }
        return 0 to 0
    }
}
