package com.lenmus.player.data

import android.content.Context
import com.lenmus.player.data.db.Track
import com.lenmus.player.tr
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset

internal const val MAX_LYRICS_BYTES = 2_000_000

internal fun decodeLyricsBytes(bytes: ByteArray): String {
    if (bytes.isEmpty()) return ""
    if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
        return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
    }
    val utf8 = String(bytes, Charsets.UTF_8)
    if ('\uFFFD' !in utf8) return utf8.removePrefix("\uFEFF")
    val cp1251 = runCatching { Charset.forName("windows-1251") }.getOrNull()
    return if (cp1251 != null) String(bytes, cp1251) else utf8
}

internal fun readLyricsStream(input: InputStream, maxBytes: Int = MAX_LYRICS_BYTES): ByteArray? {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        if (total > maxBytes) return null
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

private fun overrideDir(context: Context): File = File(context.filesDir, "lyrics").apply { mkdirs() }
private fun overrideTextFile(context: Context, track: Track): File = File(overrideDir(context), "${track.id}.txt")
private fun overrideSourceFile(context: Context, track: Track): File = File(overrideDir(context), "${track.id}.source")

internal fun hasLyricsOverride(context: Context, track: Track): Boolean {
    val file = overrideTextFile(context, track)
    return file.isFile && file.length() > 0L
}

internal fun readLyricsOverride(context: Context, track: Track): LyricsDocument? {
    val file = overrideTextFile(context, track)
    if (!file.isFile) return null
    val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()?.trim().orEmpty()
    if (raw.isEmpty()) return null
    val source = runCatching { overrideSourceFile(context, track).readText(Charsets.UTF_8) }
        .getOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: tr("Мой текст")
    return LyricsDocument(raw = raw, sourceLabel = source, userOverride = true)
}

internal fun saveLyricsOverride(context: Context, track: Track, raw: String, sourceLabel: String): Boolean {
    val clean = raw.trim()
    if (clean.isEmpty()) return false
    return runCatching {
        val textFile = overrideTextFile(context, track)
        val temp = File(textFile.parentFile, "${textFile.name}.tmp")
        temp.writeText(clean, Charsets.UTF_8)
        if (!temp.renameTo(textFile)) {
            textFile.writeText(clean, Charsets.UTF_8)
            temp.delete()
        }
        overrideSourceFile(context, track).writeText(sourceLabel.trim().ifEmpty { tr("Мой текст") }, Charsets.UTF_8)
        true
    }.getOrDefault(false)
}

internal fun clearLyricsOverride(context: Context, track: Track): Boolean = runCatching {
    val textDeleted = overrideTextFile(context, track).delete()
    val sourceDeleted = overrideSourceFile(context, track).delete()
    textDeleted || sourceDeleted || !overrideTextFile(context, track).exists()
}.getOrDefault(false)
