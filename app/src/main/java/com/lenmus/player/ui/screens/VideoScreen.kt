package com.lenmus.player.ui.screens

import com.lenmus.player.tr

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import com.lenmus.player.ui.theme.dockInset
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lenmus.player.MediaWindow
import com.lenmus.player.ui.components.formatDuration
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.*
import com.lenmus.player.ui.theme.revealOnEnter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class Clip(val uri: Uri, val name: String, val duration: Long)

private fun videos(context: Context): List<Clip> {
    val root = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val columns = arrayOf(MediaStore.Video.Media._ID, OpenableColumns.DISPLAY_NAME, MediaStore.Video.Media.DURATION)
    return buildList {
        context.contentResolver.query(root, columns, null, null, "date_added DESC")?.use { cursor ->
            while (cursor.moveToNext()) {
                add(Clip(ContentUris.withAppendedId(root, cursor.getLong(0)),
                    cursor.getString(1) ?: tr("Видео"), cursor.getLong(2)))
            }
        }
    }
}

@Composable
internal fun VideoScreen() {
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO
        else Manifest.permission.READ_EXTERNAL_STORAGE
    var reload by remember { mutableIntStateOf(0) }
    var allowed by remember { mutableStateOf(false) }
    var clips by remember { mutableStateOf<List<Clip>?>(null) }
    var error by remember { mutableStateOf(false) }
    fun open(uri: Uri, name: String?) {
        context.startActivity(Intent(context, MediaWindow::class.java).setData(uri)
            .putExtra("name", name).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
    val choose = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) open(uri, null)
    }
    val grant = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { reload++ }
    LifecycleResumeEffect(Unit) {
        reload++
        onPauseOrDispose { }
    }
    LaunchedEffect(reload) {
        allowed = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED ||
            (Build.VERSION.SDK_INT >= 34 && context.checkSelfPermission(
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED)
        error = false
        if (allowed) {
            val result = withContext(Dispatchers.IO) { runCatching { videos(context) } }
            error = result.isFailure
            clips = result.getOrDefault(emptyList())
        } else clips = null
    }
    val reducedMotion = rememberLenMusMotionReduced()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp + dockInset)) {
        item {
            Surface(
                modifier = Modifier.revealOnEnter(),
                shape = RoundedCornerShape(26.dp),
                color = LenMusBgElevated,
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text(tr("Видео"), style = LenMusType.headlineSmallEmphasized, color = LenMusText)
                    Spacer(Modifier.height(6.dp))
                    Text(tr("Откройте файл для просмотра в окне или сохраните его звук в MP3."),
                        style = MaterialTheme.typography.bodyMedium, color = LenMusTextSecondary)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { choose.launch(arrayOf("video/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(LenMusIcons.FileImport, null)
                        Spacer(Modifier.width(10.dp))
                        Text(tr("Открыть файл"))
                    }
                    if (!allowed || (Build.VERSION.SDK_INT >= 34 &&
                            context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED)) {
                        TextButton(onClick = { grant.launch(permission) }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (allowed) tr("Изменить выбор видео") else tr("Показать видео с устройства"), color = LenMusText)
                        }
                    }
                }
            }
        }
        if (allowed) {
            item {
                Text(when {
                    error -> tr("Не удалось прочитать список видео")
                    clips == null -> tr("Ищем видео…")
                    clips.isNullOrEmpty() -> tr("Нет доступных видео")
                    else -> tr("На устройстве · ${clips?.size}", "On device · ${clips?.size}")
                }, Modifier.padding(vertical = 18.dp), color = LenMusTextSecondary)
            }
            items(clips.orEmpty(), key = { it.uri.toString() }) { clip ->
                Surface(
                    onClick = { open(clip.uri, clip.name) },
                    color = LenMusBg,
                    modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                ) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(14.dp), color = LenMusSurfaceHigh) {
                            Box(Modifier.size(72.dp, 52.dp), contentAlignment = Alignment.Center) {
                                Icon(LenMusIcons.Play, null, tint = LenMusText)
                            }
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(clip.name, style = LenMusType.titleMediumEmphasized, color = LenMusText,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(formatDuration(clip.duration), style = MaterialTheme.typography.bodySmall, color = LenMusTextSecondary)
                        }
                    }
                }
            }
        }
    }
}
