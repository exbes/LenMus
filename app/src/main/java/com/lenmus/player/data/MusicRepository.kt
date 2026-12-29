package com.lenmus.player.data

import com.lenmus.player.tr

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import androidx.room.withTransaction
import com.lenmus.player.data.db.ExcludedFolder
import com.lenmus.player.data.db.LenMusDatabase
import com.lenmus.player.data.db.Playlist
import com.lenmus.player.data.db.PlaylistTrack
import com.lenmus.player.data.db.SmartPlaylist
import com.lenmus.player.data.db.SmartPlaylistWithRules
import com.lenmus.player.data.db.SmartRule
import com.lenmus.player.data.db.Track
import com.lenmus.player.data.tag.AudioTagIo
import com.lenmus.player.data.tag.CoverChange
import com.lenmus.player.data.tag.TagEditRequest
import com.lenmus.player.data.tag.cleanTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset

data class ScanResult(
    val total: Int,
    val added: Int,
    val removed: Int,
)

data class TagFormInput(
    val title: String,
    val artist: String?,
    val album: String?,
    val albumArtist: String?,
    val genre: String?,
    val year: Int?,
    val trackNumber: Int?,
)

data class TagSaveOutcome(
    val success: Boolean,
    val message: String,
    val writtenToFile: Boolean,
)

data class M3uImportResult(
    val playlistId: Long?,
    val playlistName: String,
    val matched: Int,
    val total: Int,
)

class MusicRepository(
    private val context: Context,
    private val db: LenMusDatabase,
) {
    private val libraryDao = db.libraryDao()
    private val playlistDao = db.playlistDao()
    private val smartDao = db.smartPlaylistDao()
    private val excludedDao = db.excludedFolderDao()
    private val scanner = LibraryScanner(context)

    val trash = kotlinx.coroutines.flow.MutableStateFlow<Set<Long>>(emptySet())

    private fun readTrash(): Set<Long> {
        if (android.os.Build.VERSION.SDK_INT < 30) return emptySet()
        val media = android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val args = android.os.Bundle().apply {
            putInt(android.provider.MediaStore.QUERY_ARG_MATCH_TRASHED, android.provider.MediaStore.MATCH_ONLY)
        }
        return context.contentResolver.query(media, arrayOf("_id"), args, null)?.use { cursor ->
            buildSet { while (cursor.moveToNext()) add(cursor.getLong(0)) }
        } ?: trash.value
    }

    val lyricIds = kotlinx.coroutines.flow.MutableStateFlow<Set<Long>>(emptySet())
    val tracksFlow: Flow<List<Track>> = libraryDao.observeAll()
    val playlistsFlow: Flow<List<Playlist>> = playlistDao.observePlaylists()
    val playlistEntriesFlow: Flow<List<PlaylistTrack>> = playlistDao.observeEntries()
    val smartPlaylistsFlow: Flow<List<SmartPlaylistWithRules>> = smartDao.observeWithRules()
    val excludedFoldersFlow: Flow<List<ExcludedFolder>> = excludedDao.observeAll()

    suspend fun addDocuments(uris: List<Uri>): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val records = libraryDao.getAll()
        val known = records.mapTo(mutableSetOf()) { it.uri }
        val occupied = records.mapTo(mutableSetOf()) { it.id }
        var added = 0
        var failed = 0
        for (uri in uris.distinct()) {
            if (uri.toString() in known) continue
            val linked = runCatching { context.linkMedia(uri, occupied) }.getOrNull()
            if (linked == null) {
                failed++
                continue
            }
            libraryDao.upsertAll(listOf(linked))
            occupied += linked.id
            added++
        }
        added to failed
    }

    suspend fun forgetDeletedTrack(id: Long) = withContext(Dispatchers.IO) {
        val track = libraryDao.getById(id)
        if (track != null && track.isLinkedDocument) runCatching {
            context.contentResolver.releasePersistableUriPermission(Uri.parse(track.uri), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        libraryDao.deleteByIds(listOf(id))
        CoverStorage.delete(context, id)
        if (track != null) clearLyricsOverride(context, track)
    }

    suspend fun scanLibrary(): ScanResult = withContext(Dispatchers.IO) {
        trash.value = runCatching { readTrash() }.getOrDefault(trash.value)
        val existingSnapshot = libraryDao.getAll().associateBy { it.id }
        val index = hashSetOf<Long>()
        val scanned = scanner.scan().map { raw ->
            val t = enrichWithEmbeddedTags(raw, existingSnapshot[raw.id], index)
            if (hasLyricsOverride(context, t) || lyricsCache(context, t).isFile || (t.path.isNotBlank() &&
                listOf(".lrc", ".LRC").any { File(t.path.substringBeforeLast('.') + it).isFile })) index.add(t.id)
            t
        }
        lyricIds.value = index
        var added = 0
        var removed = 0
        var missingCandidates: List<Long> = emptyList()
        db.withTransaction {
            val existing = existingSnapshot
            val presentIds = scanned.mapTo(HashSet()) { it.id }

            val merged = scanned.map { fresh ->
                val old = existing[fresh.id]
                if (old == null) {
                    added++
                    fresh.copy(addedAt = fresh.addedAt.takeIf { it > 0L } ?: System.currentTimeMillis())
                } else {
                    // Keep a user/tag-editor cover only while its cached file still exists.
                    // A previously broken override falls back to the freshly extracted one.
                    val keepArtwork = old.artworkOverride && !isArtworkFileMissing(old.artworkUri)
                    if (old.metadataOverride) {
                        fresh.copy(
                            title = old.title,
                            artist = old.artist,
                            album = old.album,
                            albumArtist = old.albumArtist,
                            genre = old.genre,
                            year = old.year,
                            trackNumber = old.trackNumber,
                            metadataOverride = true,
                            artworkUri = if (keepArtwork) old.artworkUri else fresh.artworkUri,
                            artworkOverride = if (keepArtwork) old.artworkOverride else fresh.artworkOverride,
                            favorite = old.favorite,
                            playCount = old.playCount,
                            skipCount = old.skipCount,
                            lastPlayedAt = old.lastPlayedAt,
                            addedAt = old.addedAt,
                        )
                    } else {
                        fresh.copy(
                            // Tags are the primary source for album artist; keep the old value
                            // when the file has no readable tag for it.
                            albumArtist = fresh.albumArtist ?: old.albumArtist,
                            artworkUri = if (keepArtwork) old.artworkUri else fresh.artworkUri,
                            artworkOverride = if (keepArtwork) old.artworkOverride else fresh.artworkOverride,
                            favorite = old.favorite,
                            playCount = old.playCount,
                            skipCount = old.skipCount,
                            lastPlayedAt = old.lastPlayedAt,
                            addedAt = old.addedAt,
                        )
                    }
                }
            }
            if (merged.isNotEmpty()) libraryDao.upsertAll(merged)

            // Deletions are confirmed by a second query below. Never wipe the library if
            // the provider transiently returns nothing or a partial result.
            if (scanned.isNotEmpty()) {
                missingCandidates = existing.values.filter { !it.isLinkedDocument && it.id !in presentIds && it.id !in trash.value }.map { it.id }
            }
        }

        if (missingCandidates.isNotEmpty()) {
            // MediaStore can briefly return an incomplete list while indexing. Deleting a
            // track cascades to playlist entries and stats, so confirm the disappearance
            // with a second scan before removing anything.
            delay(1_200L)
            val secondPass = runCatching { scanner.scan() }.getOrNull()
            if (!secondPass.isNullOrEmpty()) {
                val presentNow = secondPass.mapTo(HashSet()) { it.id }
                trash.value = runCatching { readTrash() }.getOrDefault(trash.value)
                val confirmedMissing = missingCandidates.filter { it !in presentNow && it !in trash.value }
                if (confirmedMissing.isNotEmpty()) {
                    db.withTransaction {
                        confirmedMissing.chunked(500).forEach { ids -> libraryDao.deleteByIds(ids) }
                    }
                    removed = confirmedMissing.size
                    confirmedMissing.forEach { CoverStorage.delete(context, it) }
                }
            }
        }
        ScanResult(total = scanned.size, added = added, removed = removed)
    }

    /**
     * MediaStore does not expose every field (album artist, year and track number are often
     * missing or stale). For MP3/FLAC/WAV we read embedded tags and use them as the primary
     * source, falling back to MediaStore values when a tag is absent. If MediaStore has no
     * album art but the file embeds a cover, the cover is extracted into the app cache.
     */
    private fun enrichWithEmbeddedTags(track: Track, existing: Track?, index: MutableSet<Long>? = null): Track {
        if (!track.tagsWritable) return track
        val tags = runCatching { AudioTagIo.read(track.path) }.getOrNull() ?: return track
        if (!tags.lyrics.isNullOrBlank()) index?.add(track.id)
        var enriched = track.copy(
            title = cleanTag(tags.title) ?: track.title,
            artist = cleanTag(tags.artist) ?: track.artist,
            album = cleanTag(tags.album) ?: track.album,
            albumArtist = cleanTag(tags.albumArtist) ?: track.albumArtist,
            genre = cleanTag(tags.genre) ?: track.genre,
            year = tags.year ?: track.year,
            trackNumber = tags.trackNumber ?: track.trackNumber,
        )
        // Do not re-extract covers the user removed or replaced in LenMus. Extract when
        // there was no override yet, or when a previous cached override file vanished.
        val mayExtractArtwork = existing == null || !existing.artworkOverride ||
            isArtworkFileMissing(existing.artworkUri)
        if (mayExtractArtwork && enriched.artworkUri.isNullOrBlank() && tags.coverBytes != null) {
            val cachedArtwork = runCatching { CoverStorage.save(context, track.id, tags.coverBytes) }.getOrNull()
            if (cachedArtwork != null) {
                enriched = enriched.copy(artworkUri = cachedArtwork, artworkOverride = true)
            }
        }
        return enriched
    }

    private fun isArtworkFileMissing(uri: String?): Boolean {
        if (uri.isNullOrBlank()) return false
        return runCatching {
            val parsed = Uri.parse(uri)
            parsed.scheme == "file" && !File(parsed.path.orEmpty()).exists()
        }.getOrDefault(false)
    }

    /** Returns tracks in the requested order, skipping ids that no longer exist in the library. */
    suspend fun getTracksByIds(ids: List<Long>): List<Track> {
        if (ids.isEmpty()) return emptyList()
        val trashed = withContext(Dispatchers.IO) { runCatching { readTrash() }.getOrDefault(trash.value) }
        val byId = libraryDao.getAll().associateBy { it.id }
        return ids.filterNot { it in trashed }.mapNotNull { byId[it] }
    }

    suspend fun setFavorite(trackId: Long, favorite: Boolean) = libraryDao.setFavorite(trackId, favorite)

    suspend fun recordPlay(trackId: Long) = libraryDao.recordPlay(trackId, System.currentTimeMillis())

    suspend fun recordSkip(trackId: Long) = libraryDao.recordSkip(trackId)

    suspend fun resetStatistics() = libraryDao.resetStatistics()

    suspend fun saveTags(
        track: Track,
        input: TagFormInput,
        newCoverUri: Uri?,
        removeCover: Boolean,
    ): TagSaveOutcome = withContext(Dispatchers.IO) {
        val coverChange: CoverChange = when {
            removeCover -> CoverChange.Remove
            newCoverUri != null -> {
                val prepared = CoverStorage.prepareCover(context, newCoverUri)
                    ?: return@withContext TagSaveOutcome(false, tr("Не удалось прочитать изображение"), false)
                CoverChange.Replace(prepared.bytes, prepared.mime)
            }
            else -> CoverChange.Keep
        }

        val title = cleanTag(input.title)
        val request = TagEditRequest(
            title = title,
            artist = cleanTag(input.artist),
            album = cleanTag(input.album),
            albumArtist = cleanTag(input.albumArtist),
            genre = cleanTag(input.genre),
            year = input.year,
            trackNumber = input.trackNumber,
            cover = coverChange,
        )

        if (track.tagsWritable && track.uri.isNotBlank() && File(track.path).isFile) {
            val writeResult = TagFileWriter.editAndCommit(
                context = context,
                uriString = track.uri,
                fallbackPath = track.path,
                extension = track.extension,
                edit = request,
            )
            if (writeResult.isFailure) {
                android.util.Log.w("LenMus", "Could not write tags to ${track.fileName}", writeResult.exceptionOrNull())
            }
            if (writeResult.isSuccess) {
                val written = runCatching { AudioTagIo.read(track.path) }.getOrNull()
                var updated = track.copy(
                    title = cleanTag(written?.title) ?: title ?: track.baseName,
                    artist = cleanTag(written?.artist) ?: cleanTag(input.artist),
                    album = cleanTag(written?.album) ?: cleanTag(input.album),
                    albumArtist = cleanTag(written?.albumArtist) ?: cleanTag(input.albumArtist),
                    genre = cleanTag(written?.genre) ?: cleanTag(input.genre),
                    year = written?.year ?: input.year,
                    trackNumber = written?.trackNumber ?: input.trackNumber,
                    // The bytes are in the file now. MediaStore may keep stale values for
                    // edited WAV/FLAC files, so LenMus stays authoritative for this track
                    // until the file disappears from the library.
                    metadataOverride = true,
                )
                updated = applyCoverChange(updated, coverChange)
                libraryDao.update(updated)
                runCatching {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(updated.path),
                        arrayOf(updated.mimeType),
                        null,
                    )
                }
                return@withContext TagSaveOutcome(true, tr("Теги сохранены в файл"), true)
            }
        }

        // The file is read-only for us or the format is not supported: keep the edit in LenMus.
        var updated = track.copy(
            title = title ?: track.baseName,
            artist = cleanTag(input.artist),
            album = cleanTag(input.album),
            albumArtist = cleanTag(input.albumArtist),
            genre = cleanTag(input.genre),
            year = input.year,
            trackNumber = input.trackNumber,
            metadataOverride = true,
        )
        updated = applyCoverChange(updated, coverChange)
        libraryDao.update(updated)
        val message = if (!track.tagsWritable) {
            tr("Формат не поддерживает запись тегов — изменения сохранены в плеере")
        } else {
            tr("Не удалось изменить файл — изменения сохранены в плеере")
        }
        TagSaveOutcome(true, message, false)
    }

    private fun applyCoverChange(track: Track, change: CoverChange): Track = when (change) {
        CoverChange.Keep -> track
        CoverChange.Remove -> {
            CoverStorage.delete(context, track.id)
            track.copy(artworkUri = null, artworkOverride = true)
        }
        is CoverChange.Replace -> {
            val uri = CoverStorage.save(context, track.id, change.bytes)
            track.copy(artworkUri = uri, artworkOverride = true)
        }
    }

    suspend fun loadLyrics(track: Track, online: Boolean = false): LyricsDocument? = withContext(Dispatchers.IO) {
        readLyricsOverride(context, track)?.let { return@withContext it }
        if (track.path.isNotBlank()) {
            val audioFile = File(track.path)
            val dir = audioFile.parentFile
            val base = audioFile.nameWithoutExtension
            if (dir != null) {
                val expected = "$base.lrc"
                val sidecar = dir.listFiles()?.firstOrNull { it.isFile && it.name.equals(expected, ignoreCase = true) }
                    ?: listOf(File(dir, "$base.lrc"), File(dir, "$base.LRC")).firstOrNull { it.isFile }
                if (sidecar != null) {
                    val text = runCatching { readTextAuto(sidecar) }.getOrNull()
                    if (!text.isNullOrBlank()) {
                        return@withContext LyricsDocument(text, tr("Файл ${sidecar.name}", "File ${sidecar.name}"))
                    }
                }
            }
        }
        val tag = if (track.path.isNotBlank()) runCatching { AudioTagIo.read(track.path) }.getOrNull() else null
        val embedded = tag?.lyrics?.trim()
        if (!embedded.isNullOrEmpty()) {
            LyricsDocument(embedded, tr("Встроенный текст"))
        } else {
            lookupLyrics(context, track, online)
        }
    }

    suspend fun searchLyrics(track: Track?, query: String): List<LyricsCandidate> = withContext(Dispatchers.IO) {
        searchOnlineLyrics(track, query)
    }

    suspend fun saveLyricsOverride(track: Track, raw: String, sourceLabel: String): Boolean = withContext(Dispatchers.IO) {
        saveLyricsOverride(context, track, raw, sourceLabel)
    }

    suspend fun clearLyricsOverride(track: Track): Boolean = withContext(Dispatchers.IO) {
        clearLyricsOverride(context, track)
    }

    suspend fun readLyricsUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { readLyricsStream(it) }
        }.getOrNull() ?: return@withContext null
        if (bytes.isEmpty()) return@withContext null
        decodeLyricsBytes(bytes).trim().takeIf { it.isNotEmpty() }
    }

    fun markLyrics(trackId: Long, present: Boolean) {
        lyricIds.value = if (present) lyricIds.value + trackId else lyricIds.value - trackId
    }

    private fun readTextAuto(file: File): String = decodeTextBytes(file.readBytes())

    private fun decodeTextBytes(bytes: ByteArray): String = decodeLyricsBytes(bytes)

    // ---- Playlists ----

    suspend fun createPlaylist(name: String): Long {
        val clean = name.trim()
        require(clean.isNotEmpty()) { tr("Введите название плейлиста") }
        return playlistDao.insertPlaylist(Playlist(name = clean))
    }

    suspend fun createPlaylistWithTrack(name: String, trackId: Long): Long {
        val id = createPlaylist(name)
        addTrackToPlaylist(id, trackId)
        return id
    }

    suspend fun renamePlaylist(id: Long, name: String) {
        val clean = name.trim()
        if (clean.isNotEmpty()) playlistDao.renamePlaylist(id, clean)
    }

    suspend fun deletePlaylist(id: Long) = playlistDao.deletePlaylist(id)

    suspend fun saveOrder(id: Long, visible: Set<Long>, order: List<Long>) = db.withTransaction {
        val old = playlistDao.getEntries(id).sortedBy { it.position }.associateBy { it.trackId }
        val ids = mergeOrder(old.keys.toList(), visible, order)
        val now = System.currentTimeMillis()
        playlistDao.deleteEntries(id)
        playlistDao.insertEntries(ids.mapIndexed { i, song ->
            PlaylistTrack(playlistId = id, trackId = song, position = i, addedAt = old[song]?.addedAt ?: now)
        })
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long): Boolean = db.withTransaction {
        val entries = playlistDao.getEntries(playlistId)
        if (entries.any { it.trackId == trackId }) return@withTransaction false
        val position = (entries.maxOfOrNull { it.position } ?: -1) + 1
        val rowId = playlistDao.insertEntry(
            PlaylistTrack(
                playlistId = playlistId,
                trackId = trackId,
                position = position,
                addedAt = System.currentTimeMillis(),
            ),
        )
        rowId != -1L
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        db.withTransaction {
            val entries = playlistDao.getEntries(playlistId)
            playlistDao.deleteEntries(playlistId)
            playlistDao.insertEntries(
                entries.filter { it.trackId != trackId }
                    .mapIndexed { index, entry -> entry.copy(position = index) },
            )
        }
    }

    suspend fun movePlaylistTrack(playlistId: Long, fromIndex: Int, toIndex: Int) {
        db.withTransaction {
            val entries = playlistDao.getEntries(playlistId).sortedBy { it.position }.toMutableList()
            if (fromIndex !in entries.indices || toIndex !in entries.indices || fromIndex == toIndex) {
                return@withTransaction
            }
            val moved = entries.removeAt(fromIndex)
            entries.add(toIndex, moved)
            playlistDao.deleteEntries(playlistId)
            playlistDao.insertEntries(entries.mapIndexed { index, entry -> entry.copy(position = index) })
        }
    }

    suspend fun exportPlaylistM3u(playlistId: Long, playlistName: String, uri: Uri): Int =
        withContext(Dispatchers.IO) {
            val tracksById = libraryDao.getAll().associateBy { it.id }
            val tracks = playlistDao.getEntries(playlistId)
                .sortedBy { it.position }
                .mapNotNull { tracksById[it.trackId] }
            val text = M3uCodec.encode(
                playlistName = playlistName,
                tracks = tracks.map { track ->
                    M3uTrack(
                        path = track.path,
                        title = track.title,
                        artist = track.displayArtist,
                        durationMs = track.durationMs,
                    )
                },
            )
            val stream = context.contentResolver.openOutputStream(uri, "w")
                ?: error(tr("Не удалось открыть файл для записи"))
            stream.use { output -> output.write(text.toByteArray(Charsets.UTF_8)) }
            tracks.size
        }

    suspend fun importPlaylistM3u(uri: Uri, fallbackName: String): M3uImportResult =
        withContext(Dispatchers.IO) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes()
            } ?: error(tr("Не удалось прочитать файл"))
            require(bytes.size <= 2 * 1024 * 1024) { tr("Файл M3U слишком большой") }
            val text = decodeTextBytes(bytes)
            val entries = M3uCodec.parse(text)
            val allTracks = libraryDao.getAll()
            val byPath = allTracks.associateBy { it.path.replace('\\', '/') }
            val byName = allTracks.groupBy { it.fileName.lowercase() }
            val matchedIds = LinkedHashSet<Long>()

            for (entry in entries) {
                val location = M3uCodec.toPath(entry.location)
                if (location.isBlank()) continue
                val byExactPath = byPath[location]
                val track = byExactPath ?: byName[location.substringAfterLast('/').lowercase()]?.singleOrNull()
                if (track != null) matchedIds.add(track.id)
            }

            val rawName = M3uCodec.playlistName(text)
                ?: fallbackName.replace(Regex("(?i)\\.m3u8?$"), "")
            val name = rawName.trim().take(80).ifBlank { tr("Импорт") }
            if (matchedIds.isEmpty()) {
                return@withContext M3uImportResult(null, name, 0, entries.size)
            }
            val playlistId = db.withTransaction {
                val id = playlistDao.insertPlaylist(Playlist(name = name))
                playlistDao.insertEntries(
                    matchedIds.mapIndexed { index, trackId ->
                        PlaylistTrack(
                            playlistId = id,
                            trackId = trackId,
                            position = index,
                        )
                    },
                )
                id
            }
            M3uImportResult(playlistId, name, matchedIds.size, entries.size)
        }

    // ---- Smart playlists ----

    suspend fun saveSmartPlaylist(playlist: SmartPlaylist, rules: List<SmartRule>): Long = db.withTransaction {
        val id = if (playlist.id == 0L) {
            smartDao.insertSmartPlaylist(playlist)
        } else {
            smartDao.insertSmartPlaylist(playlist)
            playlist.id
        }
        smartDao.deleteRules(id)
        if (rules.isNotEmpty()) {
            smartDao.insertRules(
                rules.mapIndexed { index, rule ->
                    rule.copy(id = 0L, playlistId = id, position = index)
                },
            )
        }
        id
    }

    suspend fun deleteSmartPlaylist(id: Long) = smartDao.deleteSmartPlaylist(id)

    // ---- Folders ----

    suspend fun excludeFolder(path: String) {
        if (path.isNotBlank()) excludedDao.insert(ExcludedFolder(path = path))
    }

    suspend fun restoreFolder(path: String) = excludedDao.delete(path)

    suspend fun restoreAllFolders() = excludedDao.clear()
}
