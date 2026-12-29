package com.lenmus.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import com.lenmus.player.data.tag.CoverData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/** Stores album covers chosen by the user and prepares picked images for embedding. */
object CoverStorage {
    private fun coversDir(context: Context): File =
        File(context.filesDir, "covers").apply { mkdirs() }

    fun save(context: Context, trackId: Long, jpegBytes: ByteArray): String {
        val dir = coversDir(context)
        val prefix = "${trackId}_"
        // Content-addressed name: re-extracting the same embedded cover on a later
        // library scan reuses the existing file instead of deleting the URI the
        // database still points to. A changed cover gets a new file and cache key.
        val fileName = "$prefix${jpegBytes.size}_${Integer.toHexString(jpegBytes.contentHashCode())}.jpg"
        val file = File(dir, fileName)
        if (!file.exists() || file.length() != jpegBytes.size.toLong()) {
            dir.listFiles()?.filter { it.name.startsWith(prefix) && it.name != fileName }?.forEach { it.delete() }
            file.writeBytes(jpegBytes)
        }
        return Uri.fromFile(file).toString()
    }

    fun delete(context: Context, trackId: Long) {
        val dir = coversDir(context)
        dir.listFiles()?.filter { it.name.startsWith("${trackId}_") }?.forEach { it.delete() }
    }

    fun fileForTrack(context: Context, trackId: Long): File? =
        coversDir(context).listFiles()?.firstOrNull { it.name.startsWith("${trackId}_") && it.isFile }

    /** Reads a picked image, scales it down and re-encodes it as a compact JPEG. */
    suspend fun prepareCover(context: Context, uri: Uri): CoverData? = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
            if (raw.isEmpty()) return@runCatching null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sample = 1
            var largest = maxOf(bounds.outWidth, bounds.outHeight)
            while (largest / sample > 1400) sample *= 2

            val decoded = BitmapFactory.decodeByteArray(
                raw,
                0,
                raw.size,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return@runCatching null

            val maxSide = 1000
            val largestDecoded = maxOf(decoded.width, decoded.height)
            val scaled = if (largestDecoded > maxSide) {
                val scale = maxSide.toFloat() / largestDecoded
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true,
                ).also { if (it !== decoded) decoded.recycle() }
            } else {
                decoded
            }

            val rgb = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(rgb)
            canvas.drawColor(Color.rgb(20, 22, 26))
            canvas.drawBitmap(scaled, 0f, 0f, null)
            if (scaled !== rgb) scaled.recycle()

            val out = ByteArrayOutputStream()
            val ok = rgb.compress(Bitmap.CompressFormat.JPEG, 88, out)
            rgb.recycle()
            if (!ok) return@runCatching null
            CoverData(out.toByteArray(), "image/jpeg")
        }.getOrNull()
    }
}
