package com.lenmus.player.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lenmus_settings")

class SettingsStore(private val context: Context) {
    private val hidden = androidx.datastore.preferences.core.stringSetPreferencesKey("hidden_songs")
    private val voices = booleanPreferencesKey("show_wa_voice")
    private val online = booleanPreferencesKey("lookup_lyrics")
    val visibility = context.dataStore.data.map { prefs ->
        Visibility(prefs[hidden].orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
            prefs[voices] ?: false, prefs[online] ?: true)
    }
    suspend fun hide(id: Long, enabled: Boolean) {
        context.dataStore.edit {
            val ids = it[hidden].orEmpty()
            it[hidden] = if (enabled) ids + id.toString() else ids - id.toString()
        }
    }
    suspend fun voices(enabled: Boolean) { context.dataStore.edit { it[voices] = enabled } }
    suspend fun online(enabled: Boolean) { context.dataStore.edit { it[online] = enabled } }

    private val lastTrackKey = longPreferencesKey("last_track_id")
    private val librarySortKey = stringPreferencesKey("library_sort")

    private val accentKey = stringPreferencesKey("frost_accent")
    private val frostKey = stringPreferencesKey("frost")
    suspend fun setAccent(value: Accent) { context.dataStore.edit { it[accentKey] = value.name } }
    suspend fun setFrost(value: Frost) { context.dataStore.edit { it[frostKey] = value.name } }
    suspend fun setOption(key: String, value: Boolean) {
        context.dataStore.edit {
            it[booleanPreferencesKey(key)] = value
            if (key == "gapless" && value) it[crossfadeKey] = 0
        }
    }

    private val themeModeKey = stringPreferencesKey("frost_theme_mode")
    private val amoledBlackKey = booleanPreferencesKey("frost_amoled")
    private val deepKey = booleanPreferencesKey("frost_deep_gray")
    private val artKey = stringPreferencesKey("player_art")
    private val colorKey = booleanPreferencesKey("frost_cover_colors")
    private val photoKey = stringPreferencesKey("player_photo")
    private val miniKey = stringPreferencesKey("mini_style")
    private val orderKey = stringPreferencesKey("tab_order")
    private val tabsKey = stringPreferencesKey("tabs_style")
    private val heartsKey = booleanPreferencesKey("song_hearts")
    private val lettersKey = booleanPreferencesKey("song_letters")
    private val repeatKey = booleanPreferencesKey("mini_repeat")
    private val motionKey = stringPreferencesKey("motion")
    private val coverStyleKey = stringPreferencesKey("cover_style")
    private val listDensityKey = stringPreferencesKey("list_density")
    private val startTabKey = stringPreferencesKey("start_tab")
    private val crossfadeKey = intPreferencesKey("crossfade")
    private val resumeQueueKey = booleanPreferencesKey("resume_queue")

    private val savedQueueIdsKey = stringPreferencesKey("saved_queue_ids")
    private val savedQueueIndexKey = intPreferencesKey("saved_queue_index")
    private val savedQueuePositionKey = longPreferencesKey("saved_queue_position")
    private val savedQueueShuffleKey = booleanPreferencesKey("saved_queue_shuffle")
    private val savedQueueRepeatKey = intPreferencesKey("saved_queue_repeat")

    val lastTrackId: Flow<Long?> = context.dataStore.data.map { preferences ->
        preferences[lastTrackKey]?.takeIf { it > 0L }
    }

    val librarySort: Flow<LibrarySort> = context.dataStore.data.map { preferences ->
        LibrarySort.entries.firstOrNull { it.name == preferences[librarySortKey] } ?: LibrarySort.TITLE
    }

    val appearance: Flow<AppearanceSettings> = context.dataStore.data.map { preferences ->
        AppearanceSettings(
            accent = Accent.entries.find { it.name == preferences[accentKey] } ?: Accent.ICE,
            frost = Frost.entries.find { it.name == preferences[frostKey] } ?: Frost.SOFT,
            mixAudio = preferences[booleanPreferencesKey("mixAudio")] ?: false,
            gapless = preferences[booleanPreferencesKey("gapless")] ?: false,
            compactHome = preferences[booleanPreferencesKey("compactHome")] ?: false,
            notifyNew = preferences[booleanPreferencesKey("notifyNew")] ?: false,
            suggest = preferences[booleanPreferencesKey("suggest")] ?: false,
            themeMode = preferences[themeModeKey]?.let(AppThemeMode::fromName) ?: AppThemeMode.DARK,
            amoledBlack = preferences[amoledBlackKey] ?: true,
            deepGray = preferences[deepKey] ?: false,
            playerArt = PlayerArt.entries.firstOrNull { it.name == preferences[artKey] } ?: PlayerArt.COVER,
            coverColors = preferences[colorKey] ?: false,
            playerPhoto = preferences[photoKey],
            miniStyle = MiniStyle.entries.firstOrNull { it.name == preferences[miniKey] } ?: MiniStyle.RING,
            visibleTabs = preferences[orderKey]?.split(",")?.filter { it in VALID_START_TABS }?.distinct().orEmpty(),
            tabStyle = TabStyle.entries.firstOrNull { it.name == preferences[tabsKey] } ?: TabStyle.TEXT,
            showHearts = preferences[heartsKey] ?: false,
            showLetters = preferences[lettersKey] ?: false,
            miniRepeat = preferences[repeatKey] ?: true,
            motion = AppMotion.fromName(preferences[motionKey]),
            coverStyle = AppCoverStyle.fromName(preferences[coverStyleKey]),
            listDensity = AppListDensity.fromName(preferences[listDensityKey]),
            startTab = preferences[startTabKey]?.takeIf { it in VALID_START_TABS } ?: DEFAULT_START_TAB,
            crossfade = preferences[crossfadeKey]?.coerceIn(0, 8) ?: 0,
            resumeQueue = preferences[resumeQueueKey] ?: true,
        )
    }

    /** Kept separate so playback can cheaply gate queue persistence and restore without collecting appearance. */
    val resumeQueue: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[resumeQueueKey] ?: true
    }

    val savedQueue: Flow<SavedQueueState> = context.dataStore.data.map { preferences ->
        parseSavedQueue(preferences)
    }

    suspend fun setLastTrackId(id: Long?) {
        context.dataStore.edit { preferences ->
            if (id == null || id <= 0L) preferences.remove(lastTrackKey) else preferences[lastTrackKey] = id
        }
    }

    suspend fun setLibrarySort(sort: LibrarySort) {
        context.dataStore.edit { preferences ->
            preferences[librarySortKey] = sort.name
        }
    }

    // ---- Appearance ----

    suspend fun setThemeMode(value: AppThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[themeModeKey] = value.name
        }
    }

    suspend fun setDarkTone(tone: Int) {
        context.dataStore.edit {
            it[amoledBlackKey] = tone == 2
            it[deepKey] = tone == 1
            it[themeModeKey] = AppThemeMode.DARK.name
        }
    }

    suspend fun setArt(value: PlayerArt) { context.dataStore.edit { it[artKey] = value.name } }
    suspend fun setColors(value: Boolean) { context.dataStore.edit { it[colorKey] = value } }
    suspend fun setPhoto(value: String?) {
        context.dataStore.edit { if (value == null) it.remove(photoKey) else it[photoKey] = value }
    }

    suspend fun setMini(value: MiniStyle) { context.dataStore.edit { it[miniKey] = value.name } }
    suspend fun setTabOrder(order: List<String>) {
        val valid = order.distinct().filter { it in VALID_START_TABS }
        if ("LIBRARY" !in valid) return
        context.dataStore.edit { prefs ->
            prefs[orderKey] = valid.joinToString(",")
            if ((prefs[startTabKey] ?: DEFAULT_START_TAB) !in valid) prefs[startTabKey] = valid.first()
        }
    }

    suspend fun setTabs(value: TabStyle) { context.dataStore.edit { it[tabsKey] = value.name } }
    suspend fun setHearts(value: Boolean) { context.dataStore.edit { it[heartsKey] = value } }
    suspend fun setLetters(value: Boolean) { context.dataStore.edit { it[lettersKey] = value } }
    suspend fun setMiniRepeat(value: Boolean) { context.dataStore.edit { it[repeatKey] = value } }

    suspend fun setMotion(value: AppMotion) {
        context.dataStore.edit { preferences ->
            preferences[motionKey] = value.name
        }
    }

    suspend fun setCoverStyle(value: AppCoverStyle) {
        context.dataStore.edit { preferences ->
            preferences[coverStyleKey] = value.name
        }
    }

    suspend fun setListDensity(value: AppListDensity) {
        context.dataStore.edit { preferences ->
            preferences[listDensityKey] = value.name
        }
    }

    suspend fun setStartTab(value: String) {
        val safe = value.takeIf { it in VALID_START_TABS } ?: DEFAULT_START_TAB
        context.dataStore.edit { preferences ->
            preferences[startTabKey] = safe
        }
    }

    suspend fun setCrossfade(seconds: Int) { context.dataStore.edit { it[crossfadeKey] = seconds.coerceIn(0, 8); if (seconds > 0) it[booleanPreferencesKey("gapless")] = false } }

    suspend fun setResumeQueue(value: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[resumeQueueKey] = value
        }
    }

    // ---- Saved queue ----

    /** Persists the current queue snapshot. An empty [state] clears all saved queue keys. */
    suspend fun saveQueueState(state: SavedQueueState) {
        context.dataStore.edit { preferences ->
            val ids = state.trackIds.filter { it > 0L }
            if (ids.isEmpty()) {
                preferences.remove(savedQueueIdsKey)
                preferences.remove(savedQueueIndexKey)
                preferences.remove(savedQueuePositionKey)
                preferences.remove(savedQueueShuffleKey)
                preferences.remove(savedQueueRepeatKey)
            } else {
                preferences[savedQueueIdsKey] = ids.joinToString(",")
                preferences[savedQueueIndexKey] = state.index.coerceIn(0, ids.lastIndex)
                preferences[savedQueuePositionKey] = state.positionMs.coerceAtLeast(0L)
                preferences[savedQueueShuffleKey] = state.shuffle
                preferences[savedQueueRepeatKey] = state.repeatMode.coerceIn(0, 2)
            }
        }
    }

    suspend fun clearSavedQueueState() = saveQueueState(SavedQueueState())

    private fun parseSavedQueue(preferences: Preferences): SavedQueueState {
        val rawIds = preferences[savedQueueIdsKey].orEmpty()
        if (rawIds.isBlank()) return SavedQueueState()
        val ids = rawIds.split(',')
            .mapNotNull { token -> token.trim().toLongOrNull()?.takeIf { it > 0L } }
        if (ids.isEmpty()) return SavedQueueState()
        val index = (preferences[savedQueueIndexKey] ?: 0).coerceIn(0, ids.lastIndex)
        val position = (preferences[savedQueuePositionKey] ?: 0L).coerceAtLeast(0L)
        val shuffle = preferences[savedQueueShuffleKey] ?: false
        val repeat = (preferences[savedQueueRepeatKey] ?: 0).coerceIn(0, 2)
        return SavedQueueState(
            trackIds = ids,
            index = index,
            positionMs = position,
            shuffle = shuffle,
            repeatMode = repeat,
        )
    }

    companion object {
        private const val DEFAULT_START_TAB = "PLAYLISTS"
        private val VALID_START_TABS = setOf("VIDEO", "HOME", "LIBRARY", "FOLDERS", "PLAYLISTS", "ARTISTS", "ALBUMS", "GENRES")
    }
}
