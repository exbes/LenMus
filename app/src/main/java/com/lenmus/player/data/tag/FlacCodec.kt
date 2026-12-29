package com.lenmus.player.data.tag

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.Locale

/**
 * FLAC metadata editor. Keeps STREAMINFO, SEEKTABLE, CUESHEET, APPLICATION and
 * non-front pictures; rebuilds VORBIS_COMMENT and PICTURE blocks when tags change.
 */
internal object FlacCodec {
    private const val BLOCK_STREAMINFO = 0
    private const val BLOCK_PADDING = 1
    private const val BLOCK_VORBIS_COMMENT = 4
    private const val BLOCK_PICTURE = 6
    private const val MAX_BLOCK_SIZE = 64 * 1024 * 1024

    private val managedKeys = setOf(
        "TITLE", "ARTIST", "ALBUM", "ALBUMARTIST", "ALBUM_ARTIST",
        "GENRE", "DATE", "YEAR", "TRACKNUMBER",
    )

    private data class FlacBlock(val type: Int, val data: ByteArray)
    private data class FlacStructure(val blocks: List<FlacBlock>, val audioOffset: Long)
    private data class CommentEntry(val key: String, val value: String)
    private data class ParsedPicture(val type: Int, val mime: String, val data: ByteArray)

    fun read(file: File): AudioTagData? {
        val structure = runCatching { readStructure(file) }.getOrNull() ?: return null
        return dataFromStructure(structure)
    }

    fun write(file: File, edit: TagEditRequest) {
        val structure = readStructure(file)

        val existingComments = structure.blocks
            .firstOrNull { it.type == BLOCK_VORBIS_COMMENT }
            ?.let { runCatching { parseComments(it.data).second }.getOrNull() }
            .orEmpty()

        val newComments = existingComments
            .filter { it.key.uppercase(Locale.ROOT) !in managedKeys }
            .toMutableList()
        cleanTag(edit.title)?.let { newComments.add(CommentEntry("TITLE", it)) }
        cleanTag(edit.artist)?.let { newComments.add(CommentEntry("ARTIST", it)) }
        cleanTag(edit.album)?.let { newComments.add(CommentEntry("ALBUM", it)) }
        cleanTag(edit.albumArtist)?.let { newComments.add(CommentEntry("ALBUMARTIST", it)) }
        cleanTag(edit.genre)?.let { newComments.add(CommentEntry("GENRE", it)) }
        edit.year?.let { newComments.add(CommentEntry("DATE", it.toString())) }
        edit.trackNumber?.let { newComments.add(CommentEntry("TRACKNUMBER", it.toString())) }

        val existingPictures = structure.blocks.filter { it.type == BLOCK_PICTURE }
        val pictures = when (val cover = edit.cover) {
            CoverChange.Keep -> existingPictures
            CoverChange.Remove -> emptyList()
            is CoverChange.Replace -> listOf(FlacBlock(BLOCK_PICTURE, buildPicture(cover.bytes, cover.mime)))
        }

        val resultBlocks = mutableListOf<FlacBlock>()
        structure.blocks.filter { it.type == BLOCK_STREAMINFO }.forEach { resultBlocks.add(it) }
        structure.blocks
            .filter { it.type !in setOf(BLOCK_STREAMINFO, BLOCK_PADDING, BLOCK_VORBIS_COMMENT, BLOCK_PICTURE) }
            .forEach { resultBlocks.add(it) }
        resultBlocks.add(FlacBlock(BLOCK_VORBIS_COMMENT, buildComments(newComments)))
        resultBlocks.addAll(pictures)
        resultBlocks.add(FlacBlock(BLOCK_PADDING, ByteArray(1024)))

        FileRewrite.run(file) { temp ->
            FileOutputStream(temp).use { out ->
                out.write("fLaC".toByteArray(Charsets.ISO_8859_1))
                resultBlocks.forEachIndexed { index, block ->
                    require(block.data.size <= 0xFFFFFF) { "Слишком большой блок метаданных FLAC" }
                    val first = (if (index == resultBlocks.lastIndex) 0x80 else 0) or (block.type and 0x7F)
                    out.write(first)
                    out.write(TagBytes.be24(block.data.size))
                    out.write(block.data)
                }
                RandomAccessFile(file, "r").use { source ->
                    FileRewrite.copyRange(source, structure.audioOffset, source.length(), out)
                }
                out.flush()
                out.fd.sync()
            }
        }
    }

    private fun readStructure(file: File): FlacStructure {
        require(file.isFile) { "Файл не найден" }
        RandomAccessFile(file, "r").use { raf ->
            require(raf.length() >= 4) { "Файл слишком мал для FLAC" }
            val magic = ByteArray(4)
            raf.readFully(magic)
            require(String(magic, Charsets.ISO_8859_1) == "fLaC") { "Это не FLAC-файл" }

            val blocks = mutableListOf<FlacBlock>()
            var last = false
            var guard = 0
            while (!last) {
                require(++guard <= 10_000) { "Слишком много блоков FLAC" }
                val header = ByteArray(4)
                raf.readFully(header)
                last = (header[0].toInt() and 0x80) != 0
                val type = header[0].toInt() and 0x7F
                val length = ((header[1].toInt() and 0xFF) shl 16) or
                    ((header[2].toInt() and 0xFF) shl 8) or
                    (header[3].toInt() and 0xFF)
                require(length >= 0 && length <= MAX_BLOCK_SIZE && length <= raf.length() - raf.filePointer) {
                    "Повреждённый блок метаданных FLAC"
                }
                val data = ByteArray(length)
                raf.readFully(data)
                blocks.add(FlacBlock(type, data))
            }
            require(blocks.isNotEmpty() && blocks[0].type == BLOCK_STREAMINFO) { "Повреждённый FLAC: нет STREAMINFO" }
            return FlacStructure(blocks, raf.filePointer)
        }
    }

    private fun dataFromStructure(structure: FlacStructure): AudioTagData {
        val comments = structure.blocks
            .firstOrNull { it.type == BLOCK_VORBIS_COMMENT }
            ?.let { runCatching { parseComments(it.data).second }.getOrNull() }
            .orEmpty()
        val values = LinkedHashMap<String, String>()
        comments.forEach { values[it.key.uppercase(Locale.ROOT)] = it.value }

        val pictures = structure.blocks
            .filter { it.type == BLOCK_PICTURE }
            .mapNotNull { runCatching { parsePicture(it.data) }.getOrNull() }
        val cover = pictures.firstOrNull { it.type == 3 } ?: pictures.firstOrNull()

        return AudioTagData(
            title = cleanTag(values["TITLE"]),
            artist = cleanTag(values["ARTIST"]),
            album = cleanTag(values["ALBUM"]),
            albumArtist = cleanTag(values["ALBUMARTIST"] ?: values["ALBUM_ARTIST"]),
            genre = cleanTag(values["GENRE"]),
            year = parseYear(values["DATE"] ?: values["YEAR"]),
            trackNumber = parseLeadingInt(values["TRACKNUMBER"]),
            lyrics = cleanTag(values["LYRICS"] ?: values["UNSYNCEDLYRICS"] ?: values["UNSYNCED LYRICS"]),
            coverBytes = cover?.data,
            coverMime = cover?.mime,
        )
    }

    private fun parseComments(data: ByteArray): Pair<String, List<CommentEntry>> {
        var pos = 0
        fun requireBytes(count: Int) {
            require(count >= 0 && count <= data.size - pos) { "Повреждён Vorbis comment" }
        }
        requireBytes(4)
        val vendorLength = TagBytes.readLE32Long(data, pos)
        pos += 4
        require(vendorLength <= Int.MAX_VALUE && vendorLength <= data.size - pos) { "Повреждён Vorbis comment" }
        val vendor = String(data, pos, vendorLength.toInt(), Charsets.UTF_8)
        pos += vendorLength.toInt()
        requireBytes(4)
        val count = TagBytes.readLE32Long(data, pos)
        pos += 4
        require(count in 0..100_000L) { "Повреждён Vorbis comment" }
        val entries = mutableListOf<CommentEntry>()
        repeat(count.toInt()) {
            requireBytes(4)
            val length = TagBytes.readLE32Long(data, pos)
            pos += 4
            require(length <= Int.MAX_VALUE && length <= data.size - pos) { "Повреждён Vorbis comment" }
            val raw = String(data, pos, length.toInt(), Charsets.UTF_8)
            pos += length.toInt()
            val eq = raw.indexOf('=')
            if (eq > 0) {
                entries.add(CommentEntry(raw.substring(0, eq), raw.substring(eq + 1)))
            } else if (raw.isNotBlank()) {
                entries.add(CommentEntry(raw.trim(), ""))
            }
        }
        return vendor to entries
    }

    private fun buildComments(entries: List<CommentEntry>): ByteArray {
        val out = ByteArrayOutputStream()
        val vendor = "LenMus 1.0".toByteArray(Charsets.UTF_8)
        TagBytes.writeLE32(out, vendor.size)
        out.write(vendor)
        TagBytes.writeLE32(out, entries.size)
        for (entry in entries) {
            val bytes = "${entry.key}=${entry.value}".toByteArray(Charsets.UTF_8)
            TagBytes.writeLE32(out, bytes.size)
            out.write(bytes)
        }
        return out.toByteArray()
    }

    private fun parsePicture(data: ByteArray): ParsedPicture? {
        var pos = 0
        fun readLength(): Int? {
            if (pos + 4 > data.size) return null
            val value = TagBytes.readBE32(data, pos)
            pos += 4
            if (value < 0 || value > data.size - pos) return null
            return value
        }
        val type = readLength() ?: return null
        val mimeLength = readLength() ?: return null
        val mime = String(data, pos, mimeLength, Charsets.ISO_8859_1)
        pos += mimeLength
        val descriptionLength = readLength() ?: return null
        pos += descriptionLength
        if (pos + 16 > data.size) return null
        pos += 16 // width, height, depth, colors
        val dataLength = readLength() ?: return null
        val bytes = data.copyOfRange(pos, pos + dataLength)
        if (bytes.isEmpty()) return null
        return ParsedPicture(type, mime.ifBlank { "image/jpeg" }, bytes)
    }

    private fun buildPicture(bytes: ByteArray, mime: String): ByteArray {
        val normalizedMime = if (mime.startsWith("image/")) mime.lowercase(Locale.ROOT) else "image/jpeg"
        val mimeBytes = normalizedMime.toByteArray(Charsets.ISO_8859_1)
        val (width, height) = ImageDimensions.read(bytes)
        val out = ByteArrayOutputStream(bytes.size + mimeBytes.size + 40)
        TagBytes.writeBE32(out, 3) // front cover
        TagBytes.writeBE32(out, mimeBytes.size)
        out.write(mimeBytes)
        TagBytes.writeBE32(out, 0) // empty description
        TagBytes.writeBE32(out, width)
        TagBytes.writeBE32(out, height)
        TagBytes.writeBE32(out, 24)
        TagBytes.writeBE32(out, 0)
        TagBytes.writeBE32(out, bytes.size)
        out.write(bytes)
        return out.toByteArray()
    }
}
