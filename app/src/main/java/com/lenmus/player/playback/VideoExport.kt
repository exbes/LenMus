package com.lenmus.player.playback

import com.lenmus.player.tr

import android.app.Application
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.io.OutputStream

internal data class ExportState(val progress: Int = 0, val ready: Boolean = false, val message: String? = null)

/** Keep work across rotation. Only ask for a destination once a complete MP3 exists. */
internal class VideoExport(private val app: Application) : AndroidViewModel(app) {
    val state = MutableStateFlow<ExportState?>(null)
    private var pending: File? = null
    private var job: Job? = null

    fun encode(uri: Uri) {
        if (job?.isActive == true || pending != null) return
        state.value = ExportState()
        job = viewModelScope.launch(Dispatchers.IO) {
            var temp: File? = null
            try {
                temp = File.createTempFile("lenmus-", ".mp3", app.cacheDir)
                temp.outputStream().buffered().use { decode(uri, it) }
                ensureActive()
                pending = temp
                temp = null
                state.value = ExportState(100, ready = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.value = ExportState(message = if (e is NoSuchElementException) tr("В видео нет звуковой дорожки")
                    else tr("Не удалось извлечь звук. Проверьте формат и свободное место."))
            } finally {
                temp?.delete()
            }
        }
    }

    fun save(uri: Uri) {
        val file = pending ?: return
        pending = null
        state.value = ExportState(100, message = tr("Сохранение…"))
        job = viewModelScope.launch(Dispatchers.IO) {
            try {
                checkNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                }
                state.value = ExportState(message = tr("MP3 сохранён"))
            } catch (_: Exception) {
                state.value = ExportState(message = tr("Не удалось сохранить файл"))
            } finally {
                file.delete()
            }
        }
    }

    fun dismiss() {
        job?.cancel()
        pending?.delete()
        pending = null
        state.value = null
    }

    override fun onCleared() = dismiss()

    private suspend fun decode(uri: Uri, output: OutputStream) {
        val source = MediaExtractor()
        var decoder: MediaCodec? = null
        var writer: Mp3Writer? = null
        try {
            source.setDataSource(app, uri, null)
            val index = (0 until source.trackCount).first {
                source.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            }
            source.selectTrack(index)
            val format = source.getTrackFormat(index)
            val duration = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0
            val codec = MediaCodec.createDecoderByType(requireNotNull(format.getString(MediaFormat.KEY_MIME)))
            decoder = codec
            codec.configure(format, null, null, 0)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var ended = false
            var idle = 0
            while (true) {
                currentCoroutineContext().ensureActive()
                if (!ended) {
                    val input = codec.dequeueInputBuffer(10000)
                    if (input >= 0) {
                        val bytes = source.readSampleData(checkNotNull(codec.getInputBuffer(input)), 0)
                        ended = bytes < 0
                        if (ended) codec.queueInputBuffer(input, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        else {
                            codec.queueInputBuffer(input, 0, bytes, source.sampleTime, 0)
                            source.advance()
                        }
                        idle = 0
                    }
                }
                val id = codec.dequeueOutputBuffer(info, 10000)
                if (id < 0) {
                    check(++idle < 1000)
                    continue
                }
                idle = 0
                try {
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        if (writer == null) {
                            val pcm = codec.outputFormat
                            check(!pcm.containsKey(MediaFormat.KEY_PCM_ENCODING) ||
                                pcm.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_16BIT)
                            writer = Mp3Writer(pcm.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                                pcm.getInteger(MediaFormat.KEY_CHANNEL_COUNT), output)
                        }
                        writer.write(checkNotNull(codec.getOutputBuffer(id)))
                        if (duration > 0) state.value = ExportState((100L * info.presentationTimeUs / duration).toInt().coerceIn(0, 99))
                    }
                } finally {
                    codec.releaseOutputBuffer(id, false)
                }
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
            checkNotNull(writer)
        } finally {
            source.release()
            decoder?.release()
            writer?.close()
        }
    }
}
