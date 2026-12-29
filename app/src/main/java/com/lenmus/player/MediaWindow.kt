package com.lenmus.player

import com.lenmus.player.tr

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Rational
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.lenmus.player.data.AppThemeMode
import com.lenmus.player.playback.VideoExport
import com.lenmus.player.ui.components.Artwork
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaWindow : ComponentActivity() {
    private val export by viewModels<VideoExport>()
    private var video: ExoPlayer? = null
    private var pip by mutableStateOf(false)
    private var failure by mutableStateOf(false)
    private val music get() = (application as LenMusApplication).container.playback
    private val canFloat get() = packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val uri = intent.data
        if (uri != null) {
            video = ExoPlayer.Builder(this).build().apply {
                setAudioAttributes(AudioAttributes.DEFAULT, true)
                setHandleAudioBecomingNoisy(true)
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) { failure = true }
                })
                setMediaItem(MediaItem.fromUri(uri))
                seekTo(savedInstanceState?.getLong("position") ?: 0L)
                prepare()
                playWhenReady = savedInstanceState?.getBoolean("playing") ?: true
            }
        }
        setContent {
            val appearance by (application as LenMusApplication).container.settings.appearance
                .collectAsStateWithLifecycle(initialValue = com.lenmus.player.data.AppearanceSettings())
            LenMusTheme(accent = appearance.accent, themeMode = AppThemeMode.DARK, amoledBlack = true) {
                val player = video
                if (uri == null || player == null) {
                    MusicWindow()
                } else {
                    var name by remember { mutableStateOf(intent.getStringExtra("name") ?: tr("Видео")) }
                    LaunchedEffect(uri) {
                        if (name == tr("Видео")) name = withContext(Dispatchers.IO) {
                            runCatching {
                                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                                    ?.use { if (it.moveToFirst()) it.getString(0) else null }
                            }.getOrNull() ?: tr("Видео")
                        }
                    }
                    Column(Modifier.fillMaxSize().background(LenMusBg)
                        .then(if (pip) Modifier else Modifier.safeDrawingPadding())) {
                        if (!pip) WindowBar(name, true)
                        if (failure) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(tr("Не удалось воспроизвести это видео"), color = LenMusText)
                            }
                        } else {
                            AndroidView(factory = { context ->
                                PlayerView(context).also { it.player = player }
                            }, modifier = Modifier.fillMaxSize(), update = {
                                it.useController = !pip
                                it.keepScreenOn = true
                            })
                        }
                    }
                    if (!pip) ExportDialog(name)
                }
            }
        }
        if (uri == null && savedInstanceState == null) window.decorView.post { floatWindow() }
    }

    @Composable
    private fun MusicWindow() {
        val state by music.state.collectAsStateWithLifecycle()
        val item = state.queue.getOrNull(state.currentIndex)
        Column(Modifier.fillMaxSize().background(LenMusBg)
            .then(if (pip) Modifier else Modifier.safeDrawingPadding()),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (!pip) WindowBar(tr("Музыка"), false)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Artwork(item?.artworkUri, Modifier.aspectRatio(1f), seed = item?.id.hashCode(), corner = if (pip) 0.dp else 24.dp, iconSize = 42.dp)
            }
            Text(item?.title ?: "LenMus", Modifier.padding(6.dp), color = LenMusText, maxLines = 1,
                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
            if (!pip) Row {
                IconButton(onClick = music::previous) { Icon(LenMusIcons.SkipPrevious, tr("Назад")) }
                IconButton(onClick = music::togglePlayPause) {
                    Icon(if (state.isPlaying) LenMusIcons.Pause else LenMusIcons.Play, if (state.isPlaying) tr("Пауза") else tr("Играть"))
                }
                IconButton(onClick = music::next, enabled = state.hasNext) { Icon(LenMusIcons.SkipNext, tr("Далее")) }
            }
        }
    }

    @Composable
    private fun WindowBar(name: String, hasVideo: Boolean) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { finish() }) { Icon(LenMusIcons.Back, tr("Назад"), tint = LenMusText) }
            Text(name, Modifier.weight(1f), color = LenMusText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (hasVideo) TextButton(onClick = { video?.pause(); export.encode(requireNotNull(intent.data)) }) {
                Text(tr("В MP3"))
            }
            if (canFloat) TextButton(onClick = ::floatWindow) { Text(tr("В окно")) }
        }
    }

    @Composable
    private fun ExportDialog(name: String) {
        val result by export.state.collectAsStateWithLifecycle()
        val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mpeg")) {
            if (it != null) export.save(it) else export.dismiss()
        }
        val value = result ?: return
        val saving = value.message == tr("Сохранение…")
        AlertDialog(onDismissRequest = { if (!saving) export.dismiss() },
            title = { Text(tr("Аудиодорожка MP3")) },
            text = {
                Column {
                    Text(value.message ?: if (value.ready) tr("Выберите папку для сохранения") else tr("Обработка · ${value.progress}%", "Processing · ${value.progress}%"))
                    if (!value.ready && value.message == null) {
                        Spacer(Modifier.height(16.dp))
                        LinearProgressIndicator(progress = { value.progress / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                if (value.ready) TextButton(onClick = { save.launch(name.substringBeforeLast('.') + ".mp3") }) {
                    Text(tr("Сохранить"))
                }
            },
            dismissButton = {
                if (!saving) TextButton(onClick = export::dismiss) {
                    Text(if (value.message == null) tr("Отмена") else tr("Закрыть"))
                }
            })
    }

    private fun floatWindow() {
        val size = video?.videoSize
        val ratio = if (video == null) 1f else if (size == null || size.height == 0) 16f / 9
            else (size.width.toFloat() / size.height).coerceIn(.45f, 2.2f)
        val success = canFloat && runCatching {
            enterPictureInPictureMode(PictureInPictureParams.Builder()
                .setAspectRatio(Rational((ratio * 1000).toInt(), 1000)).build())
        }.getOrDefault(false)
        if (!success) Toast.makeText(this, tr("Android не разрешил режим «Картинка в картинке»"), Toast.LENGTH_LONG).show()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pip = isInPictureInPictureMode
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("position", video?.currentPosition ?: 0)
        outState.putBoolean("playing", video?.playWhenReady == true)
        super.onSaveInstanceState(outState)
    }

    override fun onStop() {
        video?.pause()
        super.onStop()
    }

    override fun onDestroy() {
        video?.release()
        video = null
        super.onDestroy()
    }
}
