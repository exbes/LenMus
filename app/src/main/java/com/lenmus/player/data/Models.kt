package com.lenmus.player.data

import com.lenmus.player.tr

import com.lenmus.player.data.db.Playlist
import com.lenmus.player.data.db.Track

val UNKNOWN_ARTIST: String get() = tr("Неизвестный исполнитель")
val UNKNOWN_ALBUM: String get() = tr("Без альбома")
val ROOT_FOLDER_LABEL: String get() = tr("Корень хранилища")

enum class LibrarySort(private val russian: String) {
    TITLE("По названию"),
    ARTIST("По исполнителю"),
    ADDED("Сначала новые"),
    DURATION("По длительности"),;
    val label: String get() = tr(russian)
}

enum class MixKind(
    val key: String,
    private val ruTitle: String,
    private val ruSubtitle: String,
) {
    FAVORITES("favorites", "Любимые", "Всегда под рукой"),
    MOST_PLAYED("most_played", "Часто слушаю", "По числу прослушиваний"),
    FORGOTTEN("forgotten", "Давно не слушал", "30+ дней без внимания"),
    HISTORY("history", "Недавно слушал", "Последние прослушивания"),
    LYRICS("lyrics", "С текстами", "На устройстве и в кэше"),
    RECENTLY_ADDED("recently_added", "Недавно добавленные", "Последние в библиотеке");

    val title: String get() = tr(ruTitle)
    val subtitle: String get() = tr(ruSubtitle)

    companion object {
        fun fromKey(key: String): MixKind? = entries.firstOrNull { it.key == key }
    }
}

data class AlbumGroup(
    val title: String,
    val artist: String,
    val tracks: List<Track>,
    val artworkTrack: Track?,
)

data class ArtistGroup(
    val name: String,
    val tracks: List<Track>,
    val albumsCount: Int,
    val artworkTrack: Track?,
)

data class PlaylistTrackItem(
    val playlist: Playlist,
    val trackIds: List<Long>,
)

data class LyricsDocument(
    val raw: String,
    val sourceLabel: String,
    val userOverride: Boolean = false,
)
