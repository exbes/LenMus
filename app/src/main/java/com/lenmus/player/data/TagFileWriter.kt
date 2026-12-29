package com.lenmus.player.data

import com.lenmus.player.tr

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.ParcelFileDescriptor.AutoCloseOutputStream
import android.system.Os
import android.system.OsConstants
import com.lenmus.player.data.tag.AudioTagIo
import com.lenmus.player.data.tag.TagEditRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Tag edits never write next to the original file: scoped storage forbids creating
 * sibling temporary files in someone else's media folder. Instead we:
 *  1. copy the track to our cache;
 *  2. rewrite the cache copy with the self-contained codecs;
 *  3. copy the finished file back through the granted MediaStore file descriptor.
 * The original cache copy is kept until the commit succeeds, so a failed commit can be rolled back.
 */
object TagFileWriter {
    suspend fun editAndCommit(
        context: Context,
        uriString: String,
        fallbackPath: String,
        extension: String,
        edit: TagEditRequest,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            val directory = File(context.cacheDir, "tag-edit").apply { mkdirs() }
            val originalCopy = File.createTempFile("original-", ".$extension", directory)
            val workingCopy = File.createTempFile("working-", ".$extension", directory)
            try {
                copySource(context, uri, fallbackPath, originalCopy)
                originalCopy.copyTo(workingCopy, overwrite = true)
                AudioTagIo.write(workingCopy.absolutePath, edit).getOrThrow()
                try {
                    commit(context, uri, workingCopy)
                } catch (failure: Throwable) {
                    runCatching { commit(context, uri, originalCopy) }
                    throw failure
                }
            } finally {
                originalCopy.delete()
                workingCopy.delete()
            }
        }
    }

    private fun copySource(context: Context, uri: Uri, fallbackPath: String, destination: File) {
        val input = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
            ?: File(fallbackPath).inputStream()
        input.use { source ->
            destination.outputStream().use { target ->
                source.copyTo(target, DEFAULT_BUFFER_SIZE * 4)
            }
        }
    }

    private fun commit(context: Context, uri: Uri, file: File) {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "rw")
            ?: error(tr("Файл недоступен для записи"))
        try {
            val fd = descriptor.fileDescriptor
            Os.lseek(fd, 0L, OsConstants.SEEK_SET)
            Os.ftruncate(fd, 0L)
            AutoCloseOutputStream(descriptor).use { output ->
                file.inputStream().use { input -> input.copyTo(output, DEFAULT_BUFFER_SIZE * 4) }
                output.flush()
                fd.sync()
            }
        } catch (failure: Throwable) {
            runCatching { descriptor.close() }
            throw failure
        }
    }
}
