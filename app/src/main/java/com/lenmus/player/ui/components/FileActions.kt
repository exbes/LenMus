package com.lenmus.player.ui.components

import com.lenmus.player.tr

import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.ClipData
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.lenmus.player.data.db.Track
import com.lenmus.player.data.isLinkedDocument
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusDanger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FileActions(track: Track, onDeleted: (Boolean) -> Unit) {
    val context = LocalContext.current
    val uri = remember(track.uri) { Uri.parse(track.uri) }
    val scope = rememberCoroutineScope()
    var ask by remember(track.id) { mutableStateOf("") }
    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    fun ringtone() {
        runCatching {
            RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, uri)
            check(RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE) == uri)
        }.onSuccess { message(tr("Установлен рингтон «${track.title}»", "Ringtone set to ${track.title}")) }
            .onFailure { message(tr("Android не разрешил установить этот файл как рингтон")) }
    }
    val access = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Settings.System.canWrite(context)) ringtone() else message(tr("Разрешение не выдано"))
    }
    val deletion = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            if (Build.VERSION.SDK_INT >= 30) onDeleted(true)
            else scope.launch {
                val removed = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.delete(uri, null, null) > 0 }.getOrDefault(false)
                }
                if (removed) onDeleted(false) else message(tr("Файл не удалён"))
            }
        }
    }
    fun deleteFile() {
        scope.launch {
            try {
                if (Build.VERSION.SDK_INT >= 30) {
                    val request = MediaStore.createTrashRequest(context.contentResolver, listOf(uri), true)
                    deletion.launch(IntentSenderRequest.Builder(request.intentSender).build())
                } else {
                    val count = withContext(Dispatchers.IO) { context.contentResolver.delete(uri, null, null) }
                    if (count > 0) onDeleted(false) else message(tr("Файл не удалён"))
                }
            } catch (e: Exception) {
                if (Build.VERSION.SDK_INT == 29 && e is RecoverableSecurityException) {
                    deletion.launch(IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build())
                } else message(tr("Нет доступа для удаления файла"))
            }
        }
    }
    MenuRow(icon = LenMusIcons.ArrowUp, label = tr("Поделиться файлом"), onClick = {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = track.mimeType ?: "audio/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(track.title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, tr("Поделиться"))) }
            .onFailure { message(tr("Не удалось открыть список приложений")) }
    })
    MenuRow(icon = LenMusIcons.MusicNote, label = tr("Установить на звонок"), onClick = { ask = "ring" })
    MenuRow(icon = LenMusIcons.Info, label = tr("Сведения о файле"), onClick = { ask = "info" })
    MenuRow(icon = LenMusIcons.Delete, label = if (track.isLinkedDocument) tr("Убрать из библиотеки") else if (Build.VERSION.SDK_INT >= 30) tr("В корзину") else tr("Удалить с устройства"), onClick = { ask = "delete" },
        tint = LenMusDanger, iconTint = LenMusDanger)
    when (ask) {
        "info" -> FrostDialog(onDismissRequest = { ask = "" }, title = { Text(track.title) },
            text = { Text(listOf(track.path.ifBlank { track.fileName }, track.mimeType, track.genre,
                formatDuration(track.durationMs), android.text.format.Formatter.formatFileSize(context, track.sizeBytes))
                .filterNotNull().joinToString("\n")) },
            confirmButton = { TextButton(onClick = { ask = "" }) { Text(tr("Закрыть")) } })
        "ring" -> FrostDialog(onDismissRequest = { ask = "" }, title = { Text(tr("Заменить рингтон?")) },
            text = { Text(tr("«${track.title}» станет мелодией входящих вызовов. Android может запросить право менять системные настройки.", "Use ${track.title} for incoming calls. Android may request permission to change system settings.")) },
            confirmButton = { TextButton(onClick = {
                ask = ""
                if (Settings.System.canWrite(context)) ringtone()
                else runCatching {
                    access.launch(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
                }.onFailure { message(tr("Откройте настройки доступа вручную")) }
            }) { Text(tr("Установить")) } },
            dismissButton = { TextButton(onClick = { ask = "" }) { Text(tr("Отмена")) } })
        "delete" -> FrostDialog(onDismissRequest = { ask = "" }, title = { Text(if (track.isLinkedDocument) tr("Убрать из библиотеки?") else if (Build.VERSION.SDK_INT >= 30) tr("Переместить в корзину?") else tr("Удалить файл с устройства?")) },
            text = { Text(if (track.isLinkedDocument) tr("«${track.fileName}» останется на устройстве.", "${track.fileName} will remain on the device.") else if (Build.VERSION.SDK_INT >= 30) tr("Пока Android хранит файл в корзине, его можно вернуть в настройках библиотеки.") else tr("«${track.fileName}» исчезнет из всех плееров. Это действие нельзя отменить.", "${track.fileName} will be deleted from all players. This cannot be undone.")) },
            confirmButton = { TextButton(onClick = { ask = ""; if (track.isLinkedDocument) onDeleted(false) else deleteFile() }) { Text(if (track.isLinkedDocument) tr("Убрать") else if (Build.VERSION.SDK_INT >= 30) tr("В корзину") else tr("Удалить"), color = LenMusDanger) } },
            dismissButton = { TextButton(onClick = { ask = "" }) { Text(tr("Отмена")) } })
    }
}
