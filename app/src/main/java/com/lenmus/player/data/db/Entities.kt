package com.lenmus.player.data.db

import com.lenmus.player.tr

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.lenmus.player.data.ROOT_FOLDER_LABEL
import com.lenmus.player.data.UNKNOWN_ALBUM
import com.lenmus.player.data.UNKNOWN_ARTIST

@Entity(
    tableName = "tracks",
    indices = [
        Index("folderPath"),
        Index("title"),
        Index("artist"),
        Index("album"),
    ],
)
data class Track(
    @PrimaryKey val id: Long,
    val uri: String = "",
    val path: String = "",
    val folderPath: String = "",
    val fileName: String = "",
    val title: String = "",
    val artist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val genre: String? = null,
    val year: Int? = null,
    val trackNumber: Int? = null,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val dateAddedSec: Long = 0L,
    val dateModifiedSec: Long = 0L,
    val mimeType: String? = null,
    val artworkUri: String? = null,
    /** The artwork was changed in LenMus; library rescans must keep this value. */
    val artworkOverride: Boolean = false,
    /** Metadata was saved only in the app database because the file could not be edited. */
    val metadataOverride: Boolean = false,
    val favorite: Boolean = false,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val addedAt: Long = 0L,
) {
    val displayArtist: String
        get() = artist?.trim()?.takeIf { it.isNotEmpty() } ?: UNKNOWN_ARTIST

    val displayAlbum: String
        get() = album?.trim()?.takeIf { it.isNotEmpty() } ?: UNKNOWN_ALBUM

    val displayAlbumArtist: String
        get() = albumArtist?.trim()?.takeIf { it.isNotEmpty() } ?: displayArtist

    val displayFolder: String
        get() = folderPath.ifBlank { ROOT_FOLDER_LABEL }

    val folderLabel: String
        get() = folderPath.substringAfterLast('/').ifBlank { ROOT_FOLDER_LABEL }

    val baseName: String
        get() = fileName.substringBeforeLast('.', fileName)

    val extension: String
        get() = fileName.substringAfterLast('.', "").lowercase()

    val tagsWritable: Boolean
        get() = path.isNotBlank() && extension in WRITABLE_TAG_EXTENSIONS

    val sizeLabel: String
        get() = when {
            sizeBytes >= 1_048_576L -> tr("%.1f МБ").format(sizeBytes / 1_048_576.0)
            else -> tr("%d КБ").format((sizeBytes / 1024L).coerceAtLeast(1L))
        }

    companion object {
        val WRITABLE_TAG_EXTENSIONS = setOf("mp3", "flac", "wav")
    }
}

@Entity(tableName = "playlists")
data class Playlist(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = Playlist::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Track::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId"), Index("trackId")],
)
data class PlaylistTrack(
    val playlistId: Long,
    val trackId: Long,
    val position: Int,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "smart_playlists")
data class SmartPlaylist(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val matchAll: Boolean = true,
    val sortBy: String = "title",
    val limit: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "smart_rules",
    foreignKeys = [
        ForeignKey(
            entity = SmartPlaylist::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId")],
)
data class SmartRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long,
    val field: String,
    val op: String,
    val value: String = "",
    val position: Int = 0,
)

data class SmartPlaylistWithRules(
    @Embedded val playlist: SmartPlaylist,
    @Relation(parentColumn = "id", entityColumn = "playlistId")
    val rules: List<SmartRule>,
)

@Entity(tableName = "excluded_folders")
data class ExcludedFolder(
    @PrimaryKey val path: String,
    val createdAt: Long = System.currentTimeMillis(),
)
