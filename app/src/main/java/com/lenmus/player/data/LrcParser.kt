package com.lenmus.player.data

data class LyricLine(
    val timeMs: Long?,
    val text: String,
)

data class ParsedLyrics(
    val lines: List<LyricLine>,
    val synced: Boolean,
)

/**
 * Parser for .lrc and plain lyrics. Supports multiple timestamps per line,
 * [mm:ss.xx] / [mm:ss:xx] / [mm:ss] timestamps, enhanced <mm:ss.xx> word tags
 * (tags are removed, line timing is kept) and the [offset:ms] header.
 */
object LrcParser {
    private val metaTag = Regex("^\\[([a-zA-Z#]+):(.*)]$")
    private val timeTag = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]")
    private val wordTag = Regex("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>")

    fun parse(raw: String): ParsedLyrics {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n').removePrefix("\uFEFF")
        var offsetMs = 0L
        val timed = mutableListOf<LyricLine>()
        val plain = mutableListOf<LyricLine>()

        for (line in normalized.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                if (plain.isNotEmpty() && plain.last().text.isNotEmpty()) plain.add(LyricLine(null, ""))
                continue
            }

            val matches = timeTag.findAll(line).toList()
            val meta = metaTag.matchEntire(trimmed)
            if (matches.isEmpty()) {
                if (meta != null) {
                    if (meta.groupValues[1].equals("offset", ignoreCase = true)) {
                        offsetMs = meta.groupValues[2].trim().toLongOrNull() ?: 0L
                    }
                    continue
                }
                plain.add(LyricLine(null, trimmed))
            } else {
                val text = line.replace(timeTag, "").replace(wordTag, "").trim()
                if (text.isEmpty()) continue
                for (match in matches) {
                    val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                    val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                    val fraction = match.groupValues[3]
                    val millis = when {
                        fraction.isNullOrEmpty() -> 0L
                        fraction.length == 1 -> fraction.toLong() * 100L
                        fraction.length == 2 -> fraction.toLong() * 10L
                        else -> fraction.take(3).toLong()
                    }
                    val time = (minutes * 60_000L + seconds * 1_000L + millis - offsetMs).coerceAtLeast(0L)
                    timed.add(LyricLine(time, text))
                }
            }
        }

        if (timed.isNotEmpty()) {
            return ParsedLyrics(timed.sortedBy { it.timeMs ?: Long.MAX_VALUE }, synced = true)
        }
        val cleaned = plain.dropWhile { it.text.isEmpty() }.dropLastWhile { it.text.isEmpty() }
        return ParsedLyrics(cleaned, synced = false)
    }

    /**
     * Returns the index of the last timed line that should already be highlighted,
     * or -1 when playback is before the first line.
     * [userOffsetMs] delays lyrics when positive and rushes them when negative.
     */
    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long, userOffsetMs: Long = 0L): Int {
        var low = 0
        var high = lines.lastIndex
        var answer = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val time = lines[mid].timeMs
            if (time != null && time + userOffsetMs <= positionMs) {
                answer = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return answer
    }
}
