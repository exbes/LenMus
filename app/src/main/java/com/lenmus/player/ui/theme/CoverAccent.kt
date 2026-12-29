package com.lenmus.player.ui.theme

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sample a thumbnail only on a cover change. Keep foreground and fill at opposite lightness. */
@Composable
internal fun CoverAccent(art: String?, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val base = LocalLenMusColors.current
    val hue by produceState<Float?>(null, art) {
        value = null
        if (!art.isNullOrBlank()) value = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(art)
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                fun decode() = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                decode()
                options.inJustDecodeBounds = false
                options.inSampleSize = (maxOf(options.outWidth, options.outHeight) / 40).coerceAtLeast(1)
                val bitmap = decode() ?: return@runCatching null
                try {
                    val hsv = FloatArray(3)
                    val histogram = FloatArray(36)
                    for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
                        val pixel = bitmap.getPixel(x,y)
                        if (android.graphics.Color.alpha(pixel) < 128) continue
                        android.graphics.Color.colorToHSV(pixel, hsv)
                        if (hsv[1] > .2f && hsv[2] > .18f)
                            histogram[(hsv[0] / 10).toInt() % 36] += hsv[1] * hsv[2]
                    }
                    histogram.indices.maxByOrNull { histogram[it] }?.takeIf { histogram[it] > 0 }?.let { it * 10f + 5f }
                } finally { bitmap.recycle() }
            }.getOrNull()
        }
    }
    val colors = remember(hue, base) {
        val h = hue ?: return@remember base
        val dark = base.isDark
        val scheme = base.scheme.copy(
            primary = Color.hsl(h, .36f, if (dark) .81f else .24f),
            onPrimary = if (dark) Color.hsl(h, .8f, .10f) else Color.White,
            primaryContainer = Color.hsl(h, .29f, if (dark) .22f else .89f),
            onPrimaryContainer = Color.hsl(h, .36f, if (dark) .91f else .12f),
        )
        base.copy(scheme = scheme)
    }
    CompositionLocalProvider(LocalLenMusColors provides colors) {
        MaterialTheme(colorScheme = colors.scheme, content = content)
    }
}
