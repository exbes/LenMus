package com.lenmus.player.data

import com.lenmus.player.tr

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.lenmus.player.data.db.Track
import kotlin.random.Random

// Keep manually linked documents in a separate positive ID range from MediaStore.
private const val LINK_START = 1L shl 61
val Track.isLinkedDocument: Boolean get() = id >= LINK_START

internal fun Context.linkMedia(uri: Uri, occupied: Set<Long>): Track {
    val type = contentResolver.getType(uri).orEmpty()
    require(type.startsWith("audio/") || type.startsWith("video/"))
    val (name, size) = checkNotNull(contentResolver.query(uri, arrayOf(
        OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
        if (it.moveToFirst()) (it.getString(0) ?: tr("Запись")) to it.getLong(1) else null
    })
    val metadata = MediaMetadataRetriever()
    try {
        metadata.setDataSource(this, uri)
        check(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes")
        val id = generateSequence { Random.nextLong(LINK_START, Long.MAX_VALUE) }.first { it !in occupied }
        val record = Track(
            id = id, uri = uri.toString(), fileName = name,
            title = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() } ?: name.substringBeforeLast('.'),
            artist = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
            album = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
            genre = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE),
            durationMs = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0,
            sizeBytes = size, mimeType = type, addedAt = System.currentTimeMillis(),
            folderPath = if (type.startsWith("video/")) tr("Музыка из видео") else tr("Добавлено вручную"),
        )
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return record
    } finally { metadata.release() }
}
