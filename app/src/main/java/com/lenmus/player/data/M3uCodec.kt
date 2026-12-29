package com.lenmus.player.data

import java.net.URI
import kotlin.math.roundToInt

data class M3uTrack(
    val path: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
)

data class M3uEntry(
    val location: String,
    val title: String? = null,
    val artist: String? = null,
    val durationSec: Int = -1,
)

/**
 * Small pure-Kotlin M3U/M3U8 reader and writer. LenMus exports absolute local paths
 * and imports by exact path first, then by unique file name (relative M3U entries).
 */
object M3uCodec {
    fun encode(playlistName: String, tracks: List<M3uTrack>): String {
        val out = StringBuilder()
        out.append("#EXTM3U\n")
        if (playlistName.isNotBlank()) {
            out.append("#PLAYLIST:").append(oneLine(playlistName)).append('\n')
        }
        for (track in tracks) {
            if (track.path.isBlank()) continue
            val title = oneLine(track.title)
            val artist = oneLine(track.artist)
            val seconds = (track.durationMs / 1000.0).roundToInt().coerceAtLeast(0)
            out.append("#EXTINF:").append(seconds).append(',')
            if (artist.isNotBlank()) out.append(artist).append(" - ")
            out.append(title).append('\n')
            out.append(track.path).append('\n')
        }
        return out.toString()
    }

    fun parse(text: String): List<M3uEntry> {
        val normalized = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val entries = mutableListOf<M3uEntry>()
        var pendingTitle: String? = null
        var pendingArtist: String? = null
        var pendingDuration = -1

        for (rawLine in normalized.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val body = line.substringAfter(':')
                val comma = body.indexOf(',')
                pendingDuration = (if (comma >= 0) body.substring(0, comma) else body)
                    .trim()
                    .toIntOrNull() ?: -1
                val display = if (comma >= 0) body.substring(comma + 1).trim() else ""
                val separator = display.indexOf(" - ")
                if (separator > 0) {
                    pendingArtist = display.substring(0, separator).trim().takeIf { it.isNotEmpty() }
                    pendingTitle = display.substring(separator + 3).trim().takeIf { it.isNotEmpty() }
                } else {
                    pendingArtist = null
                    pendingTitle = display.takeIf { it.isNotEmpty() }
                }
                continue
            }
            if (line.startsWith("#")) continue
            entries.add(
                M3uEntry(
                    location = line,
                    title = pendingTitle,
                    artist = pendingArtist,
                    durationSec = pendingDuration,
                ),
            )
            pendingTitle = null
            pendingArtist = null
            pendingDuration = -1
        }
        return entries
    }

    fun playlistName(text: String): String? {
        val match = Regex("(?im)^#PLAYLIST:\\s*(.+?)\\s*$").find(text.removePrefix("\uFEFF")) ?: return null
        return match.groupValues[1].trim().takeIf { it.isNotEmpty() }
    }

    /** Converts file:// URIs and plain paths from an M3U entry into a filesystem path. */
    fun toPath(location: String): String {
        val raw = location.trim().trim('"')
        if (raw.isEmpty()) return ""
        val path = if (raw.startsWith("file:", ignoreCase = true)) {
            runCatching { URI(raw).path }.getOrNull() ?: raw.removePrefix("file://")
        } else {
            raw
        }
        return path.replace('\\', '/')
    }

    private fun oneLine(value: String): String = value.replace('\n', ' ').replace('\r', ' ').trim()
}
