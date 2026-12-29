package com.lenmus.player.data.tag

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.Locale

internal data class Id3Frame(val id: String, val data: ByteArray)
internal data class Id3Tag(val frames: List<Id3Frame>)

/**
 * Small self-contained ID3v2 reader/writer.
 * Reads ID3v2.2/2.3/2.4, always writes a clean ID3v2.3 tag (UTF-16 text).
 * Frames unknown to LenMus (lyrics, comments, replay gain, etc.) are preserved.
 */
internal object Id3Codec {
    private const val PADDING_BYTES = 1024

    private val frameIdRegex = Regex("[A-Z0-9]{4}")

    private val managedTextFrames = setOf(
        "TIT2", "TPE1", "TALB", "TPE2", "TCON", "TYER", "TDRC", "TRCK",
    )

    private val v22Map = mapOf(
        "TT2" to "TIT2", "TP1" to "TPE1", "TAL" to "TALB", "TP2" to "TPE2",
        "TCO" to "TCON", "TYE" to "TYER", "TRK" to "TRCK", "PIC" to "APIC",
        "ULT" to "USLT", "COM" to "COMM", "TXX" to "TXXX", "TCM" to "TCOM",
        "TEN" to "TENC", "TSS" to "TSSE", "TBP" to "TBPM", "TCR" to "TCOP",
        "TPB" to "TPUB", "TLA" to "TLAN", "TMT" to "TMED", "TFT" to "TFLT",
        "TKE" to "TKEY", "TLE" to "TLEN", "TOA" to "TOPE", "TOR" to "TORY",
        "TOT" to "TOAL", "TPA" to "TPOS", "TRC" to "TSRC", "TST" to "TSOT",
        "TSP" to "TSOP", "TS2" to "TSO2", "TSA" to "TSOA", "TSC" to "TSOC",
        "TCP" to "TCMP", "TSI" to "TSIZ", "TEN" to "TENC", "WXX" to "WXXX",
    )

    private val genres = listOf(
        "Blues", "Classic Rock", "Country", "Dance", "Disco", "Funk", "Grunge", "Hip-Hop",
        "Jazz", "Metal", "New Age", "Oldies", "Other", "Pop", "R&B", "Rap", "Reggae", "Rock",
        "Techno", "Industrial", "Alternative", "Ska", "Death Metal", "Pranks", "Soundtrack",
        "Euro-Techno", "Ambient", "Trip-Hop", "Vocal", "Jazz+Funk", "Fusion", "Trance",
        "Classical", "Instrumental", "Acid", "House", "Game", "Sound Clip", "Gospel", "Noise",
        "AlternRock", "Bass", "Soul", "Punk", "Space", "Meditative", "Instrumental Pop",
        "Instrumental Rock", "Ethnic", "Gothic", "Darkwave", "Techno-Industrial", "Electronic",
        "Pop-Folk", "Eurodance", "Dream", "Southern Rock", "Comedy", "Cult", "Gangsta", "Top 40",
        "Christian Rap", "Pop/Funk", "Jungle", "Native American", "Cabaret", "New Wave",
        "Psychedelic", "Rave", "Showtunes", "Trailer", "Lo-Fi", "Tribal", "Acid Punk",
        "Acid Jazz", "Polka", "Retro", "Musical", "Rock & Roll", "Hard Rock",
    )

    fun readMp3(file: File): AudioTagData? {
        if (!file.isFile) return null
        val v2 = runCatching { readFileTag(file)?.let(::dataFromTag) }.getOrNull()
        val v1 = runCatching { readV1(file) }.getOrNull()
        if (v2 == null) return v1
        if (v1 == null) return v2
        return v2.copy(
            title = v2.title ?: v1.title,
            artist = v2.artist ?: v1.artist,
            album = v2.album ?: v1.album,
            genre = v2.genre ?: v1.genre,
            year = v2.year ?: v1.year,
            trackNumber = v2.trackNumber ?: v1.trackNumber,
        )
    }

    fun writeMp3(file: File, edit: TagEditRequest) {
        val existing = readFileTag(file)
        val newTag = serialize(applyEdit(existing, edit))
        FileRewrite.run(file) { temp ->
            RandomAccessFile(file, "r").use { source ->
                val oldTagSpan = tagSpan(source)
                var audioEnd = source.length()
                if (audioEnd - oldTagSpan >= 128L) {
                    val tail = ByteArray(128)
                    source.seek(audioEnd - 128L)
                    source.readFully(tail)
                    if (tail[0] == 'T'.code.toByte() && tail[1] == 'A'.code.toByte() && tail[2] == 'G'.code.toByte()) {
                        audioEnd -= 128L
                    }
                }
                FileOutputStream(temp).use { out ->
                    out.write(newTag)
                    FileRewrite.copyRange(source, oldTagSpan, audioEnd, out)
                    out.flush()
                    out.fd.sync()
                }
            }
        }
    }

    fun parse(bytes: ByteArray): Id3Tag? {
        if (bytes.size < 10) return null
        if (bytes[0] != 'I'.code.toByte() || bytes[1] != 'D'.code.toByte() || bytes[2] != '3'.code.toByte()) return null
        val version = bytes[3].toInt() and 0xFF
        if (version !in 2..4) return null
        val flags = bytes[5].toInt() and 0xFF
        val declaredSize = TagBytes.syncSafeToInt(bytes, 6)
        if (declaredSize <= 0) return Id3Tag(emptyList())
        val tagEnd = minOf(bytes.size, 10 + declaredSize)
        var pos = 10

        if (flags and 0x40 != 0) {
            if (pos + 4 > tagEnd) return Id3Tag(emptyList())
            if (version == 3) {
                val extSize = TagBytes.readBE32(bytes, pos)
                if (extSize < 0) return Id3Tag(emptyList())
                pos += 4 + extSize
            } else if (version == 4) {
                val extSize = TagBytes.syncSafeToInt(bytes, pos)
                if (extSize < 6) return Id3Tag(emptyList())
                pos += extSize
            }
            if (pos < 10 || pos > tagEnd) return Id3Tag(emptyList())
        }

        var area = bytes.copyOfRange(pos, tagEnd)
        if (flags and 0x80 != 0) area = TagBytes.deUnsync(area)

        val frames = mutableListOf<Id3Frame>()
        var p = 0
        while (p < area.size) {
            if ((area[p].toInt() and 0xFF) == 0) break
            if (version == 2) {
                if (p + 6 > area.size) break
                val id = TagBytes.readLatin1(area, p, p + 3)
                val size = ((area[p + 3].toInt() and 0xFF) shl 16) or
                    ((area[p + 4].toInt() and 0xFF) shl 8) or (area[p + 5].toInt() and 0xFF)
                p += 6
                if (size <= 0 || p + size > area.size) break
                val payload = area.copyOfRange(p, p + size)
                p += size
                val mapped = v22Map[id] ?: continue
                val converted = if (mapped == "APIC") convertPicToApic(payload) else payload
                if (converted != null) frames.add(Id3Frame(mapped, converted))
            } else {
                if (p + 10 > area.size) break
                val id = TagBytes.readLatin1(area, p, p + 4)
                if (!frameIdRegex.matches(id)) break
                val size = if (version == 4) {
                    TagBytes.syncSafeToInt(area, p + 4)
                } else {
                    TagBytes.readBE32(area, p + 4)
                }
                val statusFlags = area[p + 8].toInt() and 0xFF
                val formatFlags = area[p + 9].toInt() and 0xFF
                p += 10
                if (size <= 0 || size > area.size - p) break
                var payload = area.copyOfRange(p, p + size)
                p += size

                if (version == 3) {
                    if (formatFlags and 0x80 != 0 || formatFlags and 0x40 != 0) continue
                    if (formatFlags and 0x20 != 0) {
                        if (payload.isEmpty()) continue
                        payload = payload.copyOfRange(1, payload.size)
                    }
                } else {
                    if (formatFlags and 0x08 != 0 || formatFlags and 0x04 != 0) continue
                    if (formatFlags and 0x40 != 0) {
                        if (payload.isEmpty()) continue
                        payload = payload.copyOfRange(1, payload.size)
                    }
                    if (formatFlags and 0x01 != 0) {
                        if (payload.size < 4) continue
                        payload = payload.copyOfRange(4, payload.size)
                    }
                    if (formatFlags and 0x02 != 0) payload = TagBytes.deUnsync(payload)
                }
                if (payload.isNotEmpty()) frames.add(Id3Frame(id, payload))
            }
        }
        return Id3Tag(frames)
    }

    fun serialize(tag: Id3Tag): ByteArray {
        val body = ByteArrayOutputStream()
        for (frame in tag.frames) {
            if (frame.id.length != 4 || !frameIdRegex.matches(frame.id) || frame.data.isEmpty()) continue
            body.write(frame.id.toByteArray(Charsets.ISO_8859_1))
            TagBytes.writeBE32(body, frame.data.size)
            body.write(0)
            body.write(0)
            body.write(frame.data)
        }
        val padding = ByteArray(PADDING_BYTES)
        val size = body.size() + padding.size
        val out = ByteArrayOutputStream(size + 10)
        out.write("ID3".toByteArray(Charsets.ISO_8859_1))
        out.write(3)
        out.write(0)
        out.write(0)
        out.write(TagBytes.intToSyncSafe(size))
        out.write(body.toByteArray())
        out.write(padding)
        return out.toByteArray()
    }

    fun applyEdit(existing: Id3Tag?, edit: TagEditRequest): Id3Tag {
        val frames = mutableListOf<Id3Frame>()

        fun addText(id: String, value: String?) {
            cleanTag(value)?.let { frames.add(Id3Frame(id, encodeTextFrame(it))) }
        }
        addText("TIT2", edit.title)
        addText("TPE1", edit.artist)
        addText("TALB", edit.album)
        addText("TPE2", edit.albumArtist)
        addText("TCON", edit.genre)
        addText("TYER", edit.year?.toString())
        addText("TRCK", edit.trackNumber?.toString())

        existing?.frames?.forEach { frame ->
            if (frame.id in managedTextFrames) return@forEach
            if (frame.id == "APIC") {
                when (edit.cover) {
                    CoverChange.Keep -> if (parseApic(frame.data) != null) frames.add(frame)
                    CoverChange.Remove -> Unit
                    is CoverChange.Replace -> Unit
                }
            } else {
                frames.add(frame)
            }
        }
        val replacement = edit.cover as? CoverChange.Replace
        if (replacement != null) {
            frames.add(Id3Frame("APIC", buildApic(replacement.bytes, replacement.mime)))
        }
        return Id3Tag(frames)
    }

    fun dataFromTag(tag: Id3Tag?): AudioTagData {
        if (tag == null) return AudioTagData()
        val cover = readCover(tag)
        return AudioTagData(
            title = readText(tag, "TIT2"),
            artist = readText(tag, "TPE1"),
            album = readText(tag, "TALB"),
            albumArtist = readText(tag, "TPE2"),
            genre = readText(tag, "TCON")?.let(::normalizeGenre),
            year = parseYear(readText(tag, "TDRC") ?: readText(tag, "TYER")),
            trackNumber = parseLeadingInt(readText(tag, "TRCK")),
            lyrics = readLyrics(tag),
            coverBytes = cover?.bytes,
            coverMime = cover?.mime,
        )
    }

    fun readText(tag: Id3Tag, id: String): String? {
        val payload = tag.frames.firstOrNull { it.id == id }?.data ?: return null
        return decodeTextPayload(payload)
    }

    fun readLyrics(tag: Id3Tag): String? {
        val payload = tag.frames.firstOrNull { it.id == "USLT" }?.data ?: return null
        if (payload.size < 5) return null
        val encoding = payload[0].toInt() and 0xFF
        val textStart = findTerminator(payload, 4, encoding)
        if (textStart >= payload.size) return null
        return decodeText(payload.copyOfRange(textStart, payload.size), encoding)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun readCover(tag: Id3Tag): CoverData? {
        var fallback: CoverData? = null
        for (frame in tag.frames) {
            if (frame.id != "APIC") continue
            val parsed = parseApic(frame.data) ?: continue
            if (parsed.first == 3) return parsed.second
            if (fallback == null) fallback = parsed.second
        }
        return fallback
    }

    private fun readFileTag(file: File): Id3Tag? {
        if (!file.isFile) return null
        return RandomAccessFile(file, "r").use { raf ->
            val span = tagSpan(raf)
            if (span <= 0L) return null
            if (span > 64L * 1024 * 1024) return null
            val bytes = ByteArray(span.toInt())
            raf.seek(0)
            raf.readFully(bytes)
            parse(bytes)
        }
    }

    /** Total length of the leading ID3v2 tag, or 0 when the file has none. */
    fun tagSpan(raf: RandomAccessFile): Long {
        val length = raf.length()
        if (length < 10) return 0L
        val header = ByteArray(10)
        raf.seek(0)
        raf.readFully(header)
        if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) return 0L
        val version = header[3].toInt() and 0xFF
        if (version !in 2..4 || (header[4].toInt() and 0xFF) == 0xFF) return 0L
        val size = TagBytes.syncSafeToInt(header, 6)
        var total = 10L + size.toLong()
        if (version == 4 && (header[5].toInt() and 0x10) != 0) total += 10L
        return total.coerceAtMost(length)
    }

    private fun parseApic(payload: ByteArray): Pair<Int, CoverData>? {
        if (payload.size < 5) return null
        val encoding = payload[0].toInt() and 0xFF
        var mimeEnd = 1
        while (mimeEnd < payload.size && payload[mimeEnd] != 0.toByte()) mimeEnd++
        if (mimeEnd >= payload.size - 1) return null
        val mime = TagBytes.readLatin1(payload, 1, mimeEnd).trim().lowercase(Locale.ROOT)
        val typeIndex = mimeEnd + 1
        val pictureType = payload[typeIndex].toInt() and 0xFF
        val imageStart = findTerminator(payload, typeIndex + 1, encoding)
        if (imageStart >= payload.size) return null
        val image = payload.copyOfRange(imageStart, payload.size)
        if (image.isEmpty()) return null
        val normalizedMime = if (mime.startsWith("image/")) mime else "image/jpeg"
        return pictureType to CoverData(image, normalizedMime)
    }

    private fun convertPicToApic(payload: ByteArray): ByteArray? {
        if (payload.size < 6) return null
        val encoding = payload[0]
        val format = TagBytes.readLatin1(payload, 1, 4).trim().lowercase(Locale.ROOT)
        val mime = when (format) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            else -> "image/$format"
        }
        val out = ByteArrayOutputStream(payload.size + mime.length)
        out.write(encoding.toInt())
        out.write(mime.toByteArray(Charsets.ISO_8859_1))
        out.write(0)
        // PIC[4..] = picture type + description + image, identical to APIC after MIME.
        out.write(payload, 4, payload.size - 4)
        return out.toByteArray()
    }

    private fun buildApic(bytes: ByteArray, mime: String): ByteArray {
        val normalizedMime = when {
            mime.startsWith("image/") -> mime.lowercase(Locale.ROOT)
            else -> "image/jpeg"
        }
        val out = ByteArrayOutputStream(bytes.size + normalizedMime.length + 4)
        out.write(0) // ISO-8859-1: MIME + empty description
        out.write(normalizedMime.toByteArray(Charsets.ISO_8859_1))
        out.write(0)
        out.write(3) // front cover
        out.write(0)
        out.write(bytes)
        return out.toByteArray()
    }

    private fun encodeTextFrame(text: String): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(1) // UTF-16 with BOM
        out.write(0xFF)
        out.write(0xFE)
        out.write(text.toByteArray(Charsets.UTF_16LE))
        out.write(0)
        out.write(0)
        return out.toByteArray()
    }

    private fun decodeTextPayload(payload: ByteArray): String? {
        if (payload.isEmpty()) return null
        val encoding = payload[0].toInt() and 0xFF
        return decodeText(payload.copyOfRange(1, payload.size), encoding)
            ?.split('\u0000')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.joinToString(" / ")
            ?.takeIf { it.isNotEmpty() }
    }

    private fun decodeText(bytes: ByteArray, encoding: Int): String? {
        val charset = when (encoding) {
            0 -> Charsets.ISO_8859_1
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            else -> Charsets.UTF_8
        }
        return runCatching { String(bytes, charset) }.getOrNull()
    }

    private fun findTerminator(data: ByteArray, start: Int, encoding: Int): Int {
        if (encoding == 1 || encoding == 2) {
            var i = start
            while (i + 1 < data.size) {
                if (data[i] == 0.toByte() && data[i + 1] == 0.toByte()) return i + 2
                i += 2
            }
            return data.size
        }
        var i = start
        while (i < data.size) {
            if (data[i] == 0.toByte()) return i + 1
            i++
        }
        return data.size
    }

    private fun normalizeGenre(raw: String): String? {
        val text = raw.trim().takeIf { it.isNotEmpty() } ?: return null
        if (text.startsWith("(")) {
            val close = text.indexOf(')')
            if (close > 1) {
                val number = text.substring(1, close).toIntOrNull()
                val refinement = text.substring(close + 1).trim()
                if (!refinement.isNullOrEmpty()) return refinement
                if (number != null && number in genres.indices) return genres[number]
            }
        }
        val numeric = text.toIntOrNull()
        if (numeric != null && numeric in genres.indices) return genres[numeric]
        return text
    }

    private fun readV1(file: File): AudioTagData? {
        val length = file.length()
        if (length < 128) return null
        val data = ByteArray(128)
        RandomAccessFile(file, "r").use { raf ->
            raf.seek(length - 128)
            raf.readFully(data)
        }
        if (data[0] != 'T'.code.toByte() || data[1] != 'A'.code.toByte() || data[2] != 'G'.code.toByte()) return null
        fun field(start: Int, size: Int): String? = TagBytes.readLatin1(data, start, start + size)
            .trim { it <= ' ' || it == '\u0000' }.takeIf { it.isNotEmpty() }
        var track: Int? = null
        if (data[125] == 0.toByte() && data[126] != 0.toByte()) track = data[126].toInt() and 0xFF
        val genreIndex = data[127].toInt() and 0xFF
        val genre = genres.getOrNull(genreIndex)?.takeIf { genreIndex in genres.indices && genreIndex != 255 }
        return AudioTagData(
            title = field(3, 30),
            artist = field(33, 30),
            album = field(63, 30),
            year = parseYear(field(93, 4)),
            trackNumber = track,
            genre = genre,
        )
    }
}
