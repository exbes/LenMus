package com.lenmus.player.ui

import com.lenmus.player.tr

import android.app.Application
import com.lenmus.player.data.libraryAlerts
import com.lenmus.player.data.Visibility
import kotlinx.coroutines.flow.first
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lenmus.player.LenMusApplication
import com.lenmus.player.data.AlbumGroup
import com.lenmus.player.data.AppCoverStyle
import com.lenmus.player.data.AppListDensity
import com.lenmus.player.data.AppMotion
import com.lenmus.player.data.AppThemeMode
import com.lenmus.player.data.AppearanceSettings
import com.lenmus.player.data.ArtistGroup
import com.lenmus.player.data.BuiltInMixes
import com.lenmus.player.data.LibrarySort
import com.lenmus.player.data.LyricsDocument
import com.lenmus.player.data.LyricsSearchOutcome
import com.lenmus.player.data.MixKind
import com.lenmus.player.data.ScanResult
import com.lenmus.player.data.SmartPlaylistEvaluator
import com.lenmus.player.data.TagFormInput
import com.lenmus.player.data.TagSaveOutcome
import com.lenmus.player.data.UNKNOWN_ARTIST
import com.lenmus.player.data.db.Playlist
import com.lenmus.player.data.db.PlaylistTrack
import com.lenmus.player.data.db.SmartPlaylist
import com.lenmus.player.data.db.SmartPlaylistWithRules
import com.lenmus.player.data.db.SmartRule
import com.lenmus.player.data.db.Track
import com.lenmus.player.playback.PlaybackUiState
import com.lenmus.player.playback.SleepTimerState
import com.lenmus.player.util.hasAudioPermission
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

data class ScanUiState(
    val scanning: Boolean = false,
    val result: ScanResult? = null,
    val error: String? = null,
)

data class LibraryUiState(
    val allTracksById: Map<Long, Track> = emptyMap(),
    val tracks: List<Track> = emptyList(),
    val visibleTrackIds: Set<Long> = emptySet(),
    val lyricsIds: Set<Long> = emptySet(),
    val trashed: Set<Long> = emptySet(),
    val visibility: Visibility = Visibility(),
    val hiddenTracksCount: Int = 0,
    val playlists: List<Playlist> = emptyList(),
    val playlistTrackIds: Map<Long, List<Long>> = emptyMap(),
    val smartPlaylists: List<SmartPlaylistWithRules> = emptyList(),
    val smartResults: Map<Long, List<Track>> = emptyMap(),
    val excludedFolders: List<String> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val mixes: Map<MixKind, List<Track>> = emptyMap(),
    val lastTrackId: Long? = null,
    val sort: LibrarySort = LibrarySort.TITLE,
) {
    fun playlistTracks(playlistId: Long): List<Track> =
        playlistTrackIds[playlistId].orEmpty().mapNotNull { allTracksById[it] }

    fun visiblePlaylistTracks(playlistId: Long): List<Track> =
        playlistTrackIds[playlistId].orEmpty().mapNotNull { id ->
            if (id in visibleTrackIds) allTracksById[id] else null
        }
}

private data class CoreLibrary(
    val tracks: List<Track>,
    val playlists: List<Playlist>,
    val entries: List<PlaylistTrack>,
    val smart: List<SmartPlaylistWithRules>,
    val excluded: Set<String>,
)

class LenMusViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LenMusApplication
    private val repository = app.container.repository
    private val playbackConnection = app.container.playback
    private val settings = app.container.settings

    val playback: StateFlow<PlaybackUiState> = playbackConnection.state
    val sleepTimer: StateFlow<SleepTimerState> = playbackConnection.sleepTimer

    val appearance: StateFlow<AppearanceSettings> = settings.appearance.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppearanceSettings(),
    )

    private val _scanState = MutableStateFlow(ScanUiState())
    val scanState: StateFlow<ScanUiState> = _scanState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val coreLibrary = combine(
        repository.tracksFlow,
        repository.playlistsFlow,
        repository.playlistEntriesFlow,
        repository.smartPlaylistsFlow,
        repository.excludedFoldersFlow,
    ) { tracks, playlists, entries, smart, excluded ->
        CoreLibrary(
            tracks = tracks,
            playlists = playlists,
            entries = entries,
            smart = smart,
            excluded = excluded.mapTo(LinkedHashSet()) { it.path },
        )
    }

    val library: StateFlow<LibraryUiState> = combine(
        coreLibrary,
        settings.librarySort,
        settings.lastTrackId,
        settings.visibility,
        combine(repository.lyricIds, repository.trash) { ids, trash -> ids to trash },
    ) { core, sort, lastTrackId, visibility, lyrics ->
        buildLibrary(core, sort, lastTrackId, visibility, lyrics.first, lyrics.second)
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(),
    )

    private var permissionHandled = false
    private var pendingScan = false
    private var pendingScanNotify = false
    private var observerJob: Job? = null

    private val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scheduleRescanFromObserver()
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            scheduleRescanFromObserver()
        }
    }

    init {
        playbackConnection.ensureConnected()
        app.contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            mediaObserver,
        )
    }

    override fun onCleared() {
        runCatching { app.contentResolver.unregisterContentObserver(mediaObserver) }
        observerJob?.cancel()
        super.onCleared()
    }

    private fun buildLibrary(core: CoreLibrary, sort: LibrarySort, lastTrackId: Long?, visibility: Visibility, lyrics: Set<Long>, trash: Set<Long>): LibraryUiState {
        val excluded = core.excluded
        fun isHidden(track: Track): Boolean = excluded.any { path ->
            path.isNotEmpty() && (track.folderPath == path || track.folderPath.startsWith("$path/"))
        }

        val visible = core.tracks.filterNot { it.id in trash || visibility.excludes(it) || isHidden(it) }
        val sortedTracks = when (sort) {
            LibrarySort.TITLE -> visible.sortedBy { it.title.lowercase() }
            LibrarySort.ARTIST -> visible.sortedWith(
                compareBy<Track> { it.displayArtist.lowercase() }
                    .thenBy { it.title.lowercase() },
            )
            LibrarySort.ADDED -> visible.sortedWith(
                compareByDescending<Track> { it.addedAt }
                    .thenBy { it.title.lowercase() },
            )
            LibrarySort.DURATION -> visible.sortedBy { it.durationMs }
        }

        val now = System.currentTimeMillis()

        val albums = visible.groupBy { it.displayAlbum }.map { (album, group) ->
            val albumTracks = group.sortedWith(
                compareBy<Track> { it.trackNumber ?: Int.MAX_VALUE }
                    .thenBy { it.title.lowercase() },
            )
            val artist = albumTracks
                .groupingBy { it.displayAlbumArtist }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key ?: UNKNOWN_ARTIST
            AlbumGroup(
                title = album,
                artist = artist,
                tracks = albumTracks,
                artworkTrack = albumTracks.firstOrNull { !it.artworkUri.isNullOrBlank() } ?: albumTracks.firstOrNull(),
            )
        }.sortedBy { it.title.lowercase() }

        val artists = visible.groupBy { it.displayArtist }.map { (artist, group) ->
            val artistTracks = group.sortedWith(
                compareBy<Track> { it.displayAlbum.lowercase() }
                    .thenBy { it.trackNumber ?: Int.MAX_VALUE }
                    .thenBy { it.title.lowercase() },
            )
            ArtistGroup(
                name = artist,
                tracks = artistTracks,
                albumsCount = group.map { it.displayAlbum }.distinct().size,
                artworkTrack = artistTracks.firstOrNull { !it.artworkUri.isNullOrBlank() } ?: artistTracks.firstOrNull(),
            )
        }.sortedBy { it.name.lowercase() }

        val playlistIds = core.entries
            .groupBy { it.playlistId }
            .mapValues { (_, value) -> value.sortedBy { it.position }.map { it.trackId } }

        val smartResults = core.smart.associate { item ->
            item.playlist.id to SmartPlaylistEvaluator.evaluate(visible, item.playlist, item.rules, now)
        }

        val mixes = MixKind.entries.associateWith { kind -> if (kind == MixKind.LYRICS) sortedTracks.filter { it.id in lyrics } else BuiltInMixes.evaluate(kind, visible, now) }

        return LibraryUiState(
            allTracksById = core.tracks.associateBy { it.id },
            tracks = sortedTracks,
            visibleTrackIds = visible.mapTo(HashSet()) { it.id },
            hiddenTracksCount = core.tracks.size - visible.size,
            playlists = core.playlists,
            playlistTrackIds = playlistIds,
            smartPlaylists = core.smart.sortedBy { it.playlist.name.lowercase() },
            smartResults = smartResults,
            excludedFolders = core.excluded.sorted(),
            albums = albums,
            artists = artists,
            mixes = mixes,
            lyricsIds = lyrics,
            trashed = trash,
            visibility = visibility,
            lastTrackId = lastTrackId?.takeIf { id -> visible.any { it.id == id } },
            sort = sort,
        )
    }

    // ---- Permissions and scanning ----

    fun onPermissionGranted() {
        if (!permissionHandled) {
            permissionHandled = true
            scanLibrary()
        }
    }

    private fun scheduleRescanFromObserver() {
        if (!hasAudioPermission(getApplication())) return
        observerJob?.cancel()
        observerJob = viewModelScope.launch {
            delay(1_500L)
            scanLibrary()
        }
    }

    fun addDocuments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val (added, failed) = repository.addDocuments(uris)
            showMessage(when {
                failed > 0 -> tr("Добавлено: $added. Недоступно или без звука: $failed", "Added: $added. Unavailable or silent: $failed")
                added == 0 -> tr("Уже в библиотеке")
                else -> tr("Добавлено в «Песни»: $added", "Added to Songs: $added")
            })
        }
    }

    fun hideSong(id: Long, hide: Boolean) {
        viewModelScope.launch {
            settings.hide(id, hide)
            if (hide) {
                val queue = playback.value.queue
                queue.indices.reversed().filter { queue[it].id == id }.forEach(playbackConnection::removeQueueItem)
                showMessage(tr("Песня скрыта. Вернуть её можно в настройках библиотеки"))
            }
        }
    }

    fun setVoices(on: Boolean) { viewModelScope.launch { settings.voices(on) } }
    fun setOnline(on: Boolean) { viewModelScope.launch { settings.online(on) } }

    fun saveOrder(id: Long, visible: Set<Long>, order: List<Long>) {
        viewModelScope.launch {
            runCatching { repository.saveOrder(id, visible, order) }
                .onFailure { showMessage(tr("Не удалось сохранить плейлист")) }
        }
    }

    fun onFileDeleted(id: Long, trashed: Boolean = false) {
        val queue = playback.value.queue
        queue.indices.filter { queue[it].id == id }
            .asReversed().forEach(playbackConnection::removeQueueItem)
        viewModelScope.launch {
            if (trashed) repository.trash.value = repository.trash.value + id else repository.forgetDeletedTrack(id)
            scanLibrary()
        }
    }

    fun scanLibrary(notify: Boolean = false) {
        if (_scanState.value.scanning) {
            pendingScan = true
            if (notify) pendingScanNotify = true
            return
        }
        viewModelScope.launch {
            _scanState.value = ScanUiState(scanning = true)
            try {
                val before = library.value.allTracksById.keys
                val result = repository.scanLibrary()
                val prefs = settings.appearance.first()
                if (prefs.notifyNew || prefs.suggest) {
                    val flags = settings.visibility.first()
                    val excluded = repository.excludedFoldersFlow.first()
                    val tracks = repository.tracksFlow.first().filter { song ->
                        !flags.excludes(song) && song.id !in repository.trash.value &&
                            excluded.none { song.folderPath == it.path || song.folderPath.startsWith(it.path + "/") }
                    }
                    val count = if (result.added > 0) minOf(result.added, tracks.count { it.id !in before }) else 0
                    runCatching { app.libraryAlerts(prefs, count, tracks) }
                }
                _scanState.value = ScanUiState(scanning = false, result = result)
                if (notify || pendingScanNotify) {
                    showMessage(tr("Библиотека обновлена: ${result.total} треков", "Library updated: ${result.total} songs"))
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: SecurityException) {
                _scanState.value = ScanUiState(scanning = false, error = tr("Нет доступа к музыке"))
                if (notify) showMessage(tr("Нет доступа к музыке"))
            } catch (error: Exception) {
                _scanState.value = ScanUiState(
                    scanning = false,
                    error = error.message ?: tr("Не удалось обновить библиотеку"),
                )
                if (notify) showMessage(tr("Не удалось обновить библиотеку"))
            }
            pendingScanNotify = false
            if (pendingScan) {
                pendingScan = false
                scanLibrary()
            }
        }
    }

    fun showMessage(message: String) {
        _messages.tryEmit(message)
    }

    // ---- Library ----

    fun setLibrarySort(sort: LibrarySort) {
        viewModelScope.launch { settings.setLibrarySort(sort) }
    }

    // ---- Appearance & playback preferences ----

    fun backup(uri: Uri, restore: Boolean) {
        viewModelScope.launch {
            val backup = com.lenmus.player.data.LibraryBackup(app, app.container.database)
            runCatching { if (restore) backup.restore(uri) else backup.export(uri) }
                .onSuccess(::showMessage)
                .onFailure { showMessage(if (restore) tr("Не удалось прочитать копию LenMus") else tr("Ошибка записи копии")) }
        }
    }

    fun setAccent(value: com.lenmus.player.data.Accent) { viewModelScope.launch { settings.setAccent(value) } }
    fun setFrost(value: com.lenmus.player.data.Frost) { viewModelScope.launch { settings.setFrost(value) } }
    fun setOption(key: String, value: Boolean) { viewModelScope.launch { settings.setOption(key, value) } }

    fun setThemeMode(value: AppThemeMode) {
        viewModelScope.launch { settings.setThemeMode(value) }
    }

    fun setDarkTone(value: Int) { viewModelScope.launch { settings.setDarkTone(value) } }
    fun setArt(value: com.lenmus.player.data.PlayerArt) { viewModelScope.launch { settings.setArt(value) } }
    fun setColors(value: Boolean) { viewModelScope.launch { settings.setColors(value) } }
    fun setPhoto(value: android.net.Uri?) {
        val old = appearance.value.playerPhoto
        viewModelScope.launch {
            val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            if (value != null && runCatching { app.contentResolver.takePersistableUriPermission(value, flags) }.isFailure) {
                showMessage(tr("Не удалось сохранить доступ к фотографии"))
                return@launch
            }
            settings.setPhoto(value?.toString())
            if (old != null && old != value?.toString()) runCatching {
                app.contentResolver.releasePersistableUriPermission(android.net.Uri.parse(old), flags)
            }
        }
    }

    fun setCrossfade(seconds: Int) { viewModelScope.launch { settings.setCrossfade(seconds) } }
    fun setMini(value: com.lenmus.player.data.MiniStyle) { viewModelScope.launch { settings.setMini(value) } }
    fun setTabOrder(order: List<String>) { viewModelScope.launch { settings.setTabOrder(order) } }
    fun setTabs(value: com.lenmus.player.data.TabStyle) { viewModelScope.launch { settings.setTabs(value) } }
    fun setHearts(value: Boolean) { viewModelScope.launch { settings.setHearts(value) } }
    fun setLetters(value: Boolean) { viewModelScope.launch { settings.setLetters(value) } }
    fun setMiniRepeat(value: Boolean) { viewModelScope.launch { settings.setMiniRepeat(value) } }

    fun setMotion(value: AppMotion) {
        viewModelScope.launch { settings.setMotion(value) }
    }

    fun setCoverStyle(value: AppCoverStyle) {
        viewModelScope.launch { settings.setCoverStyle(value) }
    }

    fun setListDensity(value: AppListDensity) {
        viewModelScope.launch { settings.setListDensity(value) }
    }

    fun setStartTab(value: String) {
        viewModelScope.launch { settings.setStartTab(value) }
    }

    fun setResumeQueue(value: Boolean) {
        viewModelScope.launch { settings.setResumeQueue(value) }
    }

    fun toggleFavorite(trackId: Long) {
        val track = library.value.allTracksById[trackId] ?: return
        viewModelScope.launch { repository.setFavorite(trackId, !track.favorite) }
    }

    fun resetStatistics() {
        viewModelScope.launch {
            repository.resetStatistics()
            app.getSharedPreferences("listening", 0).edit().remove("played").apply()
            showMessage(tr("Статистика прослушиваний сброшена"))
        }
    }

    fun excludeFolder(path: String) {
        if (path.isBlank()) return
        viewModelScope.launch {
            repository.excludeFolder(path)
            showMessage(tr("Папка скрыта. Вернуть её можно на вкладке «Папки»"))
        }
    }

    fun restoreFolder(path: String) {
        viewModelScope.launch { repository.restoreFolder(path) }
    }

    fun restoreAllFolders() {
        viewModelScope.launch {
            repository.restoreAllFolders()
            showMessage(tr("Скрытые папки возвращены в библиотеку"))
        }
    }

    // ---- Playback ----

    fun playTrack(track: Track, queue: List<Track> = listOf(track)) {
        val index = queue.indexOfFirst { it.id == track.id }.takeIf { it >= 0 } ?: 0
        val actualQueue = if (queue.any { it.id == track.id }) queue else listOf(track)
        playbackConnection.playTracks(actualQueue, index, shuffle = false)
    }

    fun playAll(tracks: List<Track>, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        if (shuffle) {
            playbackConnection.playTracks(tracks, Random.nextInt(tracks.size), shuffle = true)
        } else {
            playbackConnection.playTracks(tracks, 0, shuffle = false)
        }
    }

    fun playNext(track: Track) {
        playbackConnection.addToQueueNext(track)
        showMessage(tr("«${track.title}» заиграет следующим", "${track.title} will play next"))
    }

    fun addToQueue(track: Track) {
        playbackConnection.addToQueue(track)
        showMessage(tr("«${track.title}» добавлен в очередь", "${track.title} added to queue"))
    }

    fun togglePlayPause() = playbackConnection.togglePlayPause()

    /**
     * Home hero action: resumes the current track, jumps to the track if it is already queued,
     * or starts the whole library from that track without wiping the listening context.
     */
    fun continuePlayback(track: Track) {
        val current = playback.value
        if (current.currentId == track.id) {
            playbackConnection.togglePlayPause()
            return
        }
        val queueIndex = current.queue.indexOfFirst { it.id == track.id }
        if (queueIndex >= 0) {
            playbackConnection.jumpToQueueItem(queueIndex)
            return
        }
        playTrack(track, library.value.tracks.ifEmpty { listOf(track) })
    }

    fun next() = playbackConnection.next()
    fun previous() = playbackConnection.previous()
    fun seekTo(positionMs: Long) = playbackConnection.seekTo(positionMs)
    fun toggleShuffle() = playbackConnection.toggleShuffle()
    fun cycleRepeatMode() = playbackConnection.cycleRepeatMode()
    fun jumpToQueueItem(index: Int) = playbackConnection.jumpToQueueItem(index)
    fun removeQueueItem(index: Int) = playbackConnection.removeQueueItem(index)
    fun moveQueueItem(from: Int, to: Int) = playbackConnection.moveQueueItem(from, to)
    fun moveQueueItemAfterCurrent(index: Int) = playbackConnection.moveQueueItemAfterCurrent(index)

    fun setSleepAfterMinutes(minutes: Int) = playbackConnection.setSleepAfterMinutes(minutes)
    fun sleepAtEndOfTrack() = playbackConnection.sleepAtEndOfTrack()
    fun cancelSleepTimer() = playbackConnection.cancelSleepTimer()

    // ---- Playlists ----

    fun createPlaylist(name: String, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.createPlaylist(name) }
                .onSuccess { onCreated(it) }
                .onFailure { showMessage(it.message ?: tr("Не удалось создать плейлист")) }
        }
    }

    fun createPlaylistWithTrack(name: String, trackId: Long) {
        viewModelScope.launch {
            runCatching { repository.createPlaylistWithTrack(name, trackId) }
                .onSuccess { showMessage(tr("Добавлено в новый плейлист «${name.trim()}»", "Added to new playlist ${name.trim()}")) }
                .onFailure { showMessage(it.message ?: tr("Не удалось создать плейлист")) }
        }
    }

    fun renamePlaylist(id: Long, name: String) {
        viewModelScope.launch {
            repository.renamePlaylist(id, name)
            showMessage(tr("Плейлист переименован"))
        }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(id)
            showMessage(tr("Плейлист удалён"))
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            val name = library.value.playlists.firstOrNull { it.id == playlistId }?.name ?: tr("плейлист")
            val added = repository.addTrackToPlaylist(playlistId, trackId)
            showMessage(if (added) tr("Добавлено в «$name»", "Added to $name") else tr("Трек уже есть в «$name»", "Already in $name"))
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId, trackId)
            showMessage(tr("Трек убран из плейлиста"))
        }
    }

    fun movePlaylistTrack(playlistId: Long, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            repository.movePlaylistTrack(playlistId, fromIndex, toIndex)
        }
    }

    fun exportPlaylistM3u(playlistId: Long, playlistName: String, uri: Uri) {
        viewModelScope.launch {
            runCatching { repository.exportPlaylistM3u(playlistId, playlistName, uri) }
                .onSuccess { count ->
                    showMessage(
                        if (count > 0) {
                            tr("В M3U сохранено треков: $count", "Songs saved to M3U: $count")
                        } else {
                            tr("Плейлист пуст — в M3U записан только заголовок")
                        },
                    )
                }
                .onFailure { showMessage(it.message ?: tr("Не удалось сохранить M3U")) }
        }
    }

    fun importPlaylistM3u(uri: Uri, fallbackName: String) {
        viewModelScope.launch {
            runCatching { repository.importPlaylistM3u(uri, fallbackName) }
                .onSuccess { result ->
                    showMessage(
                        when {
                            result.playlistId == null ->
                                tr("В файле не найдено треков из библиотеки")

                            result.matched < result.total ->
                                tr("Импортирован плейлист «${result.playlistName}»: ${result.matched} из ${result.total} треков", "Imported ${result.playlistName}: ${result.matched} of ${result.total} songs")

                            else ->
                                tr("Импортирован плейлист «${result.playlistName}»: ${result.matched} треков", "Imported ${result.playlistName}: ${result.matched} songs")
                        },
                    )
                }
                .onFailure { showMessage(it.message ?: tr("Не удалось прочитать M3U")) }
        }
    }

    // ---- Smart playlists ----

    fun saveSmartPlaylist(playlist: SmartPlaylist, rules: List<SmartRule>, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.saveSmartPlaylist(playlist, rules) }
                .onSuccess { id ->
                    showMessage(tr("Умная подборка сохранена"))
                    onSaved(id)
                }
                .onFailure { showMessage(it.message ?: tr("Не удалось сохранить подборку")) }
        }
    }

    fun deleteSmartPlaylist(id: Long) {
        viewModelScope.launch {
            repository.deleteSmartPlaylist(id)
            showMessage(tr("Умная подборка удалена"))
        }
    }

    // ---- Lyrics and tags ----

    suspend fun loadLyrics(track: Track): LyricsDocument? = repository.loadLyrics(track, settings.visibility.first().online)?.also { repository.lyricIds.value = repository.lyricIds.value + track.id }

    suspend fun searchLyrics(track: Track?, query: String): LyricsSearchOutcome {
        if (!settings.visibility.first().online) return LyricsSearchOutcome.Disabled
        return try {
            LyricsSearchOutcome.Results(repository.searchLyrics(track, query))
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            LyricsSearchOutcome.Failure
        }
    }

    suspend fun saveLyricsOverride(track: Track, raw: String, sourceLabel: String): Boolean {
        val saved = repository.saveLyricsOverride(track, raw, sourceLabel)
        if (saved) {
            repository.markLyrics(track.id, true)
            showMessage(tr("Текст сохранён"))
        }
        return saved
    }

    suspend fun clearLyricsOverride(track: Track): Boolean {
        val cleared = repository.clearLyricsOverride(track)
        if (cleared) {
            val remaining = runCatching { repository.loadLyrics(track, online = false) }.getOrNull()
            repository.markLyrics(track.id, remaining != null)
            showMessage(tr("Текст сброшен"))
        }
        return cleared
    }

    suspend fun readLyricsFile(uri: Uri): String? = repository.readLyricsUri(uri)

    suspend fun saveTags(
        track: Track,
        input: TagFormInput,
        newCoverUri: Uri?,
        removeCover: Boolean,
    ): TagSaveOutcome = repository.saveTags(track, input, newCoverUri, removeCover)
}
