package com.lenmus.player.data

import android.content.Context
import android.net.Uri
import com.lenmus.player.data.db.Track
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

data class LyricsCandidate(
    val id: Long = 0L,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Long = 0L,
    val synced: Boolean = false,
    val raw: String,
    val source: String = "LRCLIB",
)

internal data class LyricsQuery(
    val title: String,
    val artist: String?,
)

sealed interface LyricsSearchOutcome {
    data class Results(val candidates: List<LyricsCandidate>) : LyricsSearchOutcome
    data object Disabled : LyricsSearchOutcome
    data object Failure : LyricsSearchOutcome
}

private val featureSuffix = Regex(
    """\b(feat|ft|featuring|при\s+уч\.?|official|video|lyrics?|audio|remaster(?:ed)?|hd|hq|mv)\b.*$""",
)
private val leadingTrackNumber = Regex("""^\s*\d{1,3}\s*[.\-–—_]\s*""")
private val bracketedPart = Regex("""\s*[\(\[\{][^\)\]\}]*[\)\]\}]\s*""")
private val whitespace = Regex("""\s+""")
private val artistTitleSplit = Regex("""^(.+?)\s+[-–—]\s+(.+)$""")

internal fun normalizeLyricsKey(value: String): String {
    val decomposed = Normalizer.normalize(value, Normalizer.Form.NFKD)
    val stripped = buildString {
        for (ch in decomposed) {
            if (Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) append(ch)
        }
    }
    var s = stripped.lowercase(Locale.ROOT).replace('ё', 'е')
    s = featureSuffix.replace(s, " ")
    s = leadingTrackNumber.replace(s, "")
    s = Regex("""[^\p{L}\p{N}]+""").replace(s, " ")
    return whitespace.replace(s, " ").trim()
}

internal fun cleanLyricsTitle(value: String): String {
    var s = value.trim()
    s = leadingTrackNumber.replace(s, "")
    s = bracketedPart.replace(s, " ")
    s = Regex("""(?i)\s+(?:feat\.?|ft\.?|featuring)\s+.*$""").replace(s, " ")
    return whitespace.replace(s, " ").trim()
}

private fun isUnknownArtist(value: String): Boolean {
    val v = value.trim().lowercase(Locale.ROOT)
    return v.isEmpty() || v == UNKNOWN_ARTIST.lowercase(Locale.ROOT) ||
        v == "unknown artist" || v == "<unknown>" || v == "unknown" ||
        v == "неизвестный исполнитель"
}

internal fun buildLyricsQuery(track: Track): LyricsQuery {
    val rawArtist = track.artist?.trim()?.takeIf { it.isNotEmpty() && !isUnknownArtist(it) }
    val rawTitle = track.title.trim().ifEmpty { track.baseName }
    if (rawArtist != null) {
        return LyricsQuery(title = cleanLyricsTitle(rawTitle), artist = rawArtist)
    }
    val base = track.baseName.trim()
    val strippedBase = leadingTrackNumber.replace(base, "").trim()
    val split = artistTitleSplit.find(strippedBase)
    if (split != null) {
        val left = split.groupValues[1].trim()
        val right = split.groupValues[2].trim()
        if (left.isNotEmpty() && right.isNotEmpty() && !isUnknownArtist(left) && left.any { !it.isDigit() }) {
            return LyricsQuery(title = cleanLyricsTitle(right), artist = left)
        }
    }
    return LyricsQuery(title = cleanLyricsTitle(rawTitle.ifBlank { strippedBase }), artist = null)
}

internal fun initialLyricsQuery(track: Track): String {
    val query = buildLyricsQuery(track)
    return listOfNotNull(query.artist, query.title)
        .filter { it.isNotBlank() }
        .joinToString(" — ")
}

internal fun parseLyricsQueryText(text: String): LyricsQuery {
    val cleaned = text.trim()
    val split = artistTitleSplit.find(cleaned)
    if (split != null) {
        val left = split.groupValues[1].trim()
        val right = split.groupValues[2].trim()
        if (left.isNotEmpty() && right.isNotEmpty()) {
            return LyricsQuery(title = cleanLyricsTitle(right), artist = left)
        }
    }
    return LyricsQuery(title = cleanLyricsTitle(cleaned), artist = null)
}

private fun tokenOverlap(a: String, b: String): Float {
    val ta = a.split(' ').filter { it.isNotBlank() }.toSet()
    val tb = b.split(' ').filter { it.isNotBlank() }.toSet()
    if (ta.isEmpty() || tb.isEmpty()) return 0f
    return ta.intersect(tb).size.toFloat() / minOf(ta.size, tb.size).coerceAtLeast(1)
}

private fun candidateScore(
    candidate: LyricsCandidate,
    queryTitle: String,
    queryArtist: String?,
    durationMs: Long,
): Int {
    val candidateTitle = normalizeLyricsKey(candidate.title)
    val titleScore = when {
        candidateTitle.isNotEmpty() && candidateTitle == queryTitle -> 100
        candidateTitle.isNotEmpty() && queryTitle.isNotEmpty() &&
            (candidateTitle.contains(queryTitle) || queryTitle.contains(candidateTitle)) -> 60
        else -> (tokenOverlap(queryTitle, candidateTitle) * 45f).toInt()
    }
    if (titleScore < 25) return 0
    val candidateArtist = normalizeLyricsKey(candidate.artist)
    val artistScore = if (queryArtist == null) {
        10
    } else when {
        candidateArtist == queryArtist -> 55
        candidateArtist.isNotEmpty() &&
            (candidateArtist.contains(queryArtist) || queryArtist.contains(candidateArtist)) -> 35
        else -> {
            val overlap = tokenOverlap(queryArtist, candidateArtist)
            if (overlap >= .5f) (overlap * 30f).toInt() else return 0
        }
    }
    val durationScore = if (durationMs > 0L && candidate.durationMs > 0L) {
        val diffSec = abs(candidate.durationMs - durationMs) / 1000.0
        when {
            diffSec <= 2 -> 25
            diffSec <= 5 -> 15
            diffSec <= 10 -> 5
            diffSec <= 15 -> -15
            else -> -80
        }
    } else 0
    return (titleScore + artistScore + durationScore + if (candidate.synced) 4 else 0).coerceAtLeast(0)
}

internal fun rankLyricsCandidates(
    candidates: List<LyricsCandidate>,
    query: LyricsQuery,
    durationMs: Long = 0L,
): List<LyricsCandidate> {
    val queryTitle = normalizeLyricsKey(query.title)
    val queryArtist = query.artist?.let(::normalizeLyricsKey)?.takeIf { it.isNotEmpty() }
    return candidates
        .map { it to candidateScore(it, queryTitle, queryArtist, durationMs) }
        .filter { it.second > 0 }
        .sortedWith(
            compareByDescending<Pair<LyricsCandidate, Int>> { it.second }
                .thenBy {
                    if (durationMs > 0L && it.first.durationMs > 0L) {
                        abs(it.first.durationMs - durationMs)
                    } else {
                        Long.MAX_VALUE
                    }
                }
                .thenByDescending { it.first.synced },
        )
        .map { it.first }
}

private fun autoAcceptable(candidate: LyricsCandidate, query: LyricsQuery, durationMs: Long): Boolean {
    if (durationMs > 0L && candidate.durationMs > 0L &&
        abs(candidate.durationMs - durationMs) > 12_000L) return false
    val queryArtist = query.artist?.let(::normalizeLyricsKey)?.takeIf { it.isNotEmpty() } ?: return true
    val candidateArtist = normalizeLyricsKey(candidate.artist)
    return candidateArtist == queryArtist ||
        candidateArtist.contains(queryArtist) ||
        queryArtist.contains(candidateArtist) ||
        tokenOverlap(queryArtist, candidateArtist) >= .5f
}

internal fun lyricsCache(context: Context, track: Track) =
    File(context.cacheDir, "lyrics-${track.id}-${(track.displayArtist to track.title.trim()).hashCode()}.txt")

private fun lyricsCacheSource(context: Context, track: Track) =
    File(context.cacheDir, "${lyricsCache(context, track).name}.source")

private fun readCachedLyrics(context: Context, track: Track): LyricsDocument? {
    val cache = lyricsCache(context, track)
    val raw = runCatching { cache.readText(Charsets.UTF_8) }.getOrNull()?.trim().orEmpty()
    if (raw.isEmpty()) return null
    val source = runCatching { lyricsCacheSource(context, track).readText(Charsets.UTF_8) }
        .getOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: "LRCLIB"
    return LyricsDocument(raw, source)
}

private fun cacheLyrics(context: Context, track: Track, candidate: LyricsCandidate) {
    runCatching {
        lyricsCache(context, track).writeText(candidate.raw, Charsets.UTF_8)
        lyricsCacheSource(context, track).writeText(candidate.source, Charsets.UTF_8)
    }
}

private fun httpGet(url: String): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = 4500
        connection.readTimeout = 6500
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "LenMus/1.4 (Android)")
        connection.setRequestProperty("Accept", "application/json")
        val code = connection.responseCode
        if (code !in 200..299) throw IOException("HTTP $code")
        connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

private fun fetchLrclib(params: Map<String, String>): List<LyricsCandidate> {
    val builder = Uri.parse("https://lrclib.net/api/search").buildUpon()
    params.forEach { (key, value) -> if (value.isNotBlank()) builder.appendQueryParameter(key, value) }
    val json = httpGet(builder.build().toString())
    val array = JSONArray(json)
    return buildList {
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val synced = item.optString("syncedLyrics").trim()
                .takeUnless { it.isBlank() || it == "null" }
            val plain = item.optString("plainLyrics").trim()
                .takeUnless { it.isBlank() || it == "null" }
            val raw = synced ?: plain ?: continue
            add(
                LyricsCandidate(
                    id = item.optLong("id", 0L),
                    title = item.optString("trackName").trim(),
                    artist = item.optString("artistName").trim(),
                    album = item.optString("albumName").trim()
                        .takeUnless { it.isBlank() || it == "null" },
                    durationMs = (item.optDouble("duration", 0.0) * 1000.0).toLong().coerceAtLeast(0L),
                    synced = synced != null,
                    raw = raw,
                    source = "LRCLIB",
                ),
            )
        }
    }
}

private fun fetchLyricsOvh(artist: String, title: String): LyricsCandidate? {
    if (artist.isBlank() || title.isBlank()) return null
    val url = "https://api.lyrics.ovh/v1/${Uri.encode(artist)}/${Uri.encode(title)}"
    val json = runCatching { httpGet(url) }.getOrNull() ?: return null
    val lyrics = runCatching { JSONObject(json).optString("lyrics") }
        .getOrNull()?.trim()?.takeUnless { it.isEmpty() || it == "null" } ?: return null
    return LyricsCandidate(
        id = "ovh:$artist:$title".hashCode().toLong(),
        title = title,
        artist = artist,
        durationMs = 0L,
        synced = false,
        raw = lyrics,
        source = "Lyrics.ovh",
    )
}

private fun candidateKey(candidate: LyricsCandidate): String =
    if (candidate.id != 0L) "${candidate.source}:${candidate.id}"
    else "${candidate.source}:${candidate.title}:${candidate.artist}:${candidate.synced}:${candidate.raw.hashCode()}"

internal fun lookupLyrics(context: Context, track: Track, online: Boolean): LyricsDocument? {
    if (isVoice(track)) return null
    readCachedLyrics(context, track)?.let { return it }
    if (!online) return null
    val query = buildLyricsQuery(track)
    if (query.title.isBlank() && query.artist.isNullOrBlank()) return null
    val attempts = buildList {
        if (query.title.isNotBlank()) {
            val byName = linkedMapOf("track_name" to query.title)
            if (!query.artist.isNullOrBlank()) byName["artist_name"] = query.artist
            add(byName)
        }
        val q = listOfNotNull(query.title.takeIf { it.isNotBlank() }, query.artist?.takeIf { it.isNotBlank() })
            .joinToString(" ")
        if (q.isNotBlank()) add(linkedMapOf("q" to q))
    }.distinct()
    for (params in attempts) {
        val found = fetchLrclib(params)
        val best = rankLyricsCandidates(found, query, track.durationMs)
            .firstOrNull { autoAcceptable(it, query, track.durationMs) }
        if (best != null) {
            cacheLyrics(context, track, best)
            return LyricsDocument(best.raw, best.source)
        }
    }
    val artist = query.artist ?: return null
    val rawTitle = track.title.trim().ifEmpty { track.baseName }
    val fallback = fetchLyricsOvh(artist, cleanLyricsTitle(rawTitle)) ?: return null
    if (rankLyricsCandidates(listOf(fallback), query, track.durationMs).isNotEmpty()) {
        cacheLyrics(context, track, fallback)
        return LyricsDocument(fallback.raw, fallback.source)
    }
    return null
}

internal fun searchOnlineLyrics(track: Track?, queryText: String): List<LyricsCandidate> {
    val text = queryText.trim()
    if (text.isEmpty()) return emptyList()
    val parsed = parseLyricsQueryText(text)
    val attempts = buildList {
        if (parsed.title.isNotBlank()) {
            val byName = linkedMapOf("track_name" to parsed.title)
            if (!parsed.artist.isNullOrBlank()) byName["artist_name"] = parsed.artist
            add(byName)
        }
        add(linkedMapOf("q" to text))
    }.distinct()
    val seen = LinkedHashMap<String, LyricsCandidate>()
    var lastError: Throwable? = null
    for (params in attempts) {
        val found = try {
            fetchLrclib(params)
        } catch (error: IOException) {
            lastError = error
            emptyList()
        }
        found.forEach { candidate -> seen.putIfAbsent(candidateKey(candidate), candidate) }
        if (seen.isNotEmpty()) break
    }
    if (seen.isEmpty()) {
        val fallback = parsed.artist?.let { fetchLyricsOvh(it, parsed.title) }
        if (fallback != null) return listOf(fallback)
        if (lastError != null) throw lastError
        return emptyList()
    }
    val ranked = rankLyricsCandidates(seen.values.toList(), parsed, track?.durationMs ?: 0L)
    return (if (ranked.isNotEmpty()) ranked else seen.values.toList()).take(30)
}
