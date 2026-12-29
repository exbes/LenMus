package com.lenmus.player.ui.screens

import com.lenmus.player.tr

import android.app.Activity
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lenmus.player.ui.theme.frostPage
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.lenmus.player.data.TagFormInput
import com.lenmus.player.data.db.Track
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.components.AccentButton
import com.lenmus.player.ui.components.Artwork
import com.lenmus.player.ui.components.BackTopBar
import com.lenmus.player.ui.components.EmptyState
import com.lenmus.player.ui.components.LenMusTextField
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusDangerDim
import com.lenmus.player.ui.theme.LenMusOnDangerDim
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusType
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagEditorScreen(
    viewModel: LenMusViewModel,
    track: Track?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
) {
    if (track == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .frostPage()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            BackTopBar(title = tr("Редактор тегов"), onBack = onBack)
            EmptyState(
                icon = LenMusIcons.MusicNote,
                title = tr("Трек не найден"),
                message = tr("Возможно, он был удалён из библиотеки."),
                actionText = tr("Назад"),
                onAction = onBack,
                modifier = Modifier.padding(top = 64.dp),
            )
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by rememberSaveable(track.id) { mutableStateOf(track.title) }
    var artist by rememberSaveable(track.id) { mutableStateOf(track.artist.orEmpty()) }
    var album by rememberSaveable(track.id) { mutableStateOf(track.album.orEmpty()) }
    var albumArtist by rememberSaveable(track.id) { mutableStateOf(track.albumArtist.orEmpty()) }
    var genre by rememberSaveable(track.id) { mutableStateOf(track.genre.orEmpty()) }
    var year by rememberSaveable(track.id) { mutableStateOf(track.year?.toString().orEmpty()) }
    var trackNumber by rememberSaveable(track.id) { mutableStateOf(track.trackNumber?.toString().orEmpty()) }
    var newCoverUriString by rememberSaveable(track.id) { mutableStateOf<String?>(null) }
    var removeCover by rememberSaveable(track.id) { mutableStateOf(false) }
    var saving by rememberSaveable(track.id) { mutableStateOf(false) }
    var error by rememberSaveable(track.id) { mutableStateOf<String?>(null) }

    fun validate(): Boolean {
        val yearText = year.trim()
        val trackText = trackNumber.trim()
        val yearValid = yearText.isEmpty() || (yearText.toIntOrNull() in 1000..9999)
        val trackValid = trackText.isEmpty() || ((trackText.toIntOrNull() ?: 0) > 0)
        error = when {
            title.isBlank() -> tr("Введите название трека")
            !yearValid -> tr("Год должен состоять из 4 цифр")
            !trackValid -> tr("Номер трека должен быть положительным числом")
            else -> null
        }
        return error == null
    }

    fun performSave() {
        if (!validate()) {
            saving = false
            return
        }
        saving = true
        error = null
        val input = TagFormInput(
            title = title.trim(),
            artist = artist.trim().takeIf { it.isNotEmpty() },
            album = album.trim().takeIf { it.isNotEmpty() },
            albumArtist = albumArtist.trim().takeIf { it.isNotEmpty() },
            genre = genre.trim().takeIf { it.isNotEmpty() },
            year = year.trim().toIntOrNull(),
            trackNumber = trackNumber.trim().toIntOrNull(),
        )
        val coverUri = newCoverUriString?.let(Uri::parse)
        scope.launch {
            val outcome = runCatching {
                viewModel.saveTags(track, input, coverUri, removeCover)
            }.getOrElse { failure ->
                com.lenmus.player.data.TagSaveOutcome(
                    success = false,
                    message = failure.message ?: tr("Не удалось сохранить теги"),
                    writtenToFile = false,
                )
            }
            saving = false
            if (outcome.success) {
                onSaved(outcome.message)
            } else {
                error = outcome.message
            }
        }
    }

    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            newCoverUriString = uri.toString()
            removeCover = false
            error = null
        }
    }

    val writePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            performSave()
        } else {
            saving = false
            error = tr("Без разрешения системы изменить файл нельзя")
        }
    }

    // MediaStore.createWriteRequest exists from Android 11. On Android 10 only legacy
    // storage can write media files directly; other formats stay in the LenMus database.
    val fileWritable = track.tagsWritable && (
        Build.VERSION.SDK_INT != Build.VERSION_CODES.Q || Environment.isExternalStorageLegacy()
        )

    fun requestSave() {
        if (saving) return
        if (!validate()) return
        if (fileWritable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val pendingIntent = MediaStore.createWriteRequest(
                    context.contentResolver,
                    listOf(track.uri.toUri()),
                )
                saving = true
                error = null
                writePermissionLauncher.launch(
                    IntentSenderRequest.Builder(pendingIntent.intentSender).build(),
                )
            } catch (failure: Exception) {
                saving = false
                error = failure.message ?: tr("Не удалось запросить доступ к файлу")
            }
        } else {
            performSave()
        }
    }

    val previewUri = when {
        newCoverUriString != null -> newCoverUriString
        removeCover -> null
        else -> track.artworkUri
    }
    val canRemoveCover = newCoverUriString != null || (!removeCover && !track.artworkUri.isNullOrBlank())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostPage()
            .statusBarsPadding(),
    ) {
        BackTopBar(title = tr("Редактор тегов"), onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // File / write-status status banner.
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LenMusRadius.xl),
                color = LenMusBgElevated,
                contentColor = LenMusText,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(LenMusSecondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = LenMusIcons.MusicNote,
                            contentDescription = null,
                            tint = LenMusOnSecondaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.fileName,
                            style = MaterialTheme.typography.titleSmall,
                            color = LenMusText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = when {
                                fileWritable -> tr("Текст и обложка записываются прямо в файл")
                                !track.tagsWritable ->
                                    tr("Формат ${track.extension.uppercase()} не поддерживается — теги сохранятся только в плеере", "${track.extension.uppercase()} is read-only. Tags will only be saved in LenMus.")

                                else -> tr("На Android 10 запись в файл недоступна — теги сохранятся в плеере")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = LenMusTextSecondary,
                        )
                    }
                }
            }

            // Cover preview + picker group.
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LenMusRadius.xl),
                color = LenMusBgElevated,
                contentColor = LenMusText,
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoverPreview(artworkUri = previewUri)
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Обложка"),
                                style = LenMusType.titleLargeEmphasized,
                                color = LenMusText,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                pickCover.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = LenMusSecondaryContainer,
                                contentColor = LenMusOnSecondaryContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = LenMusIcons.Image,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (previewUri == null) tr("Выбрать обложку") else tr("Заменить обложку"),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        if (canRemoveCover) {
                            TextButton(
                                onClick = {
                                    newCoverUriString = null
                                    removeCover = true
                                    error = null
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.textButtonColors(contentColor = LenMusTextSecondary),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(
                                    imageVector = LenMusIcons.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = tr("Убрать"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LenMusTextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Track identity fields.
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LenMusRadius.xl),
                color = LenMusBgElevated,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TagField(label = tr("Название"), value = title, onValueChange = { title = it; error = null })
                    TagField(label = tr("Исполнитель"), value = artist, onValueChange = { artist = it })
                }
            }

            // Release fields.
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LenMusRadius.xl),
                color = LenMusBgElevated,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TagField(label = tr("Альбом"), value = album, onValueChange = { album = it })
                    TagField(label = tr("Альбомный исполнитель"), value = albumArtist, onValueChange = { albumArtist = it })
                    TagField(label = tr("Жанр"), value = genre, onValueChange = { genre = it })
                }
            }

            // Numbering fields side by side.
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LenMusRadius.xl),
                color = LenMusBgElevated,
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TagField(
                        label = tr("Год"),
                        value = year,
                        onValueChange = { value -> year = value.filter(Char::isDigit).take(4) },
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    TagField(
                        label = tr("Номер трека"),
                        value = trackNumber,
                        onValueChange = { value -> trackNumber = value.filter(Char::isDigit).take(4) },
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Format / empty-field note as a tonal info banner.
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LenMusRadius.lgIncreased),
                color = LenMusBgElevated,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = LenMusIcons.Info,
                        contentDescription = null,
                        tint = LenMusTextSecondary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = tr("Пустое поле удаляет соответствующий тег. Для WAV обложка и расширенные поля хранятся в ID3-блоке файла, основные — в RIFF INFO.", "Empty fields remove tags. WAV cover and extra fields use ID3, basic fields use RIFF INFO."),
                        style = MaterialTheme.typography.bodySmall,
                        color = LenMusTextSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .frostPage()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            if (error != null) {
                ErrorBanner(
                    text = error.orEmpty(),
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
            AccentButton(
                text = if (saving) tr("Сохранение…") else tr("Сохранить теги"),
                onClick = { requestSave() },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Cover preview on a [MaterialShapes.Cookie9Sided] tonal seat: the artwork sits on a
 * [LenMusPrimaryContainer] shape that peeks out around the cover, so the picker area reads as
 * an intentional M3 Expressive object in both light and dark themes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CoverPreview(artworkUri: String?) {
    val seatShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier.size(136.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .clip(seatShape)
                .background(LenMusPrimaryContainer),
        )
        Artwork(
            artworkUri = artworkUri,
            modifier = Modifier.size(108.dp),
            corner = LenMusRadius.xl,
            iconSize = 38.dp,
        )
    }
}

/** Tonal error banner: [LenMusDangerDim] container with [LenMusOnDangerDim] copy and icon. */
@Composable
private fun ErrorBanner(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LenMusRadius.lg),
        color = LenMusDangerDim,
        contentColor = LenMusOnDangerDim,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = LenMusIcons.Info,
                contentDescription = null,
                tint = LenMusOnDangerDim,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = LenMusOnDangerDim,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TagField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
) {
    LenMusTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        isError = isError,
    )
}
