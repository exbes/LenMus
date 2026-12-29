package com.lenmus.player.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.lenmus.player.data.db.Track
import java.io.File

/** Reads audio metadata from MediaStore. Runs on a background thread. */
class LibraryScanner(private val context: Context) {

    fun scan(): List<Track> {
        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add("genre")
        }

        // Include recordings and downloads even when Android doesn't mark them as music.
        val selection = "(${MediaStore.Audio.Media.IS_MUSIC} != 0 OR (" +
            "${MediaStore.Audio.Media.IS_RINGTONE} = 0 AND ${MediaStore.Audio.Media.IS_ALARM} = 0 AND " +
            "${MediaStore.Audio.Media.IS_NOTIFICATION} = 0 AND ${MediaStore.Audio.Media.DURATION} > 0))"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val result = mutableListOf<Track>()
        resolver.query(collection, projection.toTypedArray(), selection, null, sortOrder)?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val titleIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dataIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val dateAddedIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val dateModifiedIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val trackIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val yearIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val relativeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            val genreIdx = cursor.getColumnIndex("genre")

            val externalRoot = Environment.getExternalStorageDirectory().absolutePath

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                if (id <= 0L) continue
                val fileName = cursor.getString(nameIdx)?.trim().orEmpty().ifEmpty { "audio_$id" }
                val rawTitle = cursor.getString(titleIdx).cleanUnknown()
                val title = rawTitle ?: fileName.substringBeforeLast('.', fileName)
                val relativePath = if (relativeIdx >= 0) cursor.getString(relativeIdx) else null
                val dataPath = if (dataIdx >= 0) cursor.getString(dataIdx) else null
                val path = dataPath?.takeIf { it.isNotBlank() } ?: buildFallbackPath(relativePath, fileName)
                val folderPath = when {
                    !relativePath.isNullOrBlank() -> relativePath.trim('/')
                    path.isNotBlank() -> path.removePrefix("$externalRoot/").substringBeforeLast('/', "")
                    else -> ""
                }
                val dateAddedSec = cursor.getLong(dateAddedIdx).coerceAtLeast(0L)
                val dateModifiedSec = cursor.getLong(dateModifiedIdx).coerceAtLeast(0L)
                val albumId = cursor.getLong(albumIdIdx)
                val artworkUri = if (albumId > 0L) {
                    ContentUris.withAppendedId(ALBUM_ART_URI, albumId).toString()
                } else {
                    null
                }
                val duration = cursor.getLong(durationIdx).coerceAtLeast(0L)
                val size = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                val trackRaw = cursor.getInt(trackIdx)
                val yearRaw = cursor.getInt(yearIdx)

                result.add(
                    Track(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id).toString(),
                        path = path,
                        folderPath = folderPath,
                        fileName = fileName,
                        title = title,
                        artist = cursor.getString(artistIdx).cleanUnknown(),
                        album = cursor.getString(albumIdx).cleanUnknown(),
                        albumArtist = null,
                        genre = if (genreIdx >= 0) cursor.getString(genreIdx).cleanUnknown() else null,
                        year = yearRaw.takeIf { it > 0 },
                        trackNumber = trackRaw.takeIf { it > 0 },
                        durationMs = duration,
                        sizeBytes = size,
                        dateAddedSec = dateAddedSec,
                        dateModifiedSec = dateModifiedSec,
                        mimeType = cursor.getString(mimeIdx),
                        artworkUri = artworkUri,
                        addedAt = if (dateAddedSec > 0L) dateAddedSec * 1000L else System.currentTimeMillis(),
                    ),
                )
            }
        }
        return result
    }

    private fun buildFallbackPath(relativePath: String?, fileName: String): String {
        if (relativePath.isNullOrBlank()) return ""
        return File(Environment.getExternalStorageDirectory(), relativePath + fileName).absolutePath
    }

    private fun String?.cleanUnknown(): String? {
        val trimmed = this?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (trimmed.equals("<unknown>", ignoreCase = true)) return null
        return trimmed
    }

    private companion object {
        val ALBUM_ART_URI: Uri = Uri.parse("content://media/external/audio/albumart")
    }
}
