package com.lenmus.player.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lenmus.player.data.LyricsCandidate
import com.lenmus.player.data.LyricsSearchOutcome
import com.lenmus.player.tr
import com.lenmus.player.ui.components.EmptyState
import com.lenmus.player.ui.components.LenMusTextField
import com.lenmus.player.ui.components.formatDuration
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusDanger
import com.lenmus.player.ui.theme.LenMusOnPrimaryContainer
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSurfaceHigh
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusTextTertiary
import com.lenmus.player.ui.theme.LenMusType
import kotlinx.coroutines.launch

internal fun readClipboardText(context: Context): String? {
    return runCatching {
        val manager = context.getSystemService(android.content.ClipboardManager::class.java) ?: return null
        val clip = manager.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }.getOrNull()
}

@Composable
internal fun LyricsEditorDialog(
    trackTitle: String,
    initialText: String,
    canReset: Boolean,
    onPickFile: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onReset: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var text by remember(initialText) { mutableStateOf(initialText) }
    var message by remember { mutableStateOf<String?>(null) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = LenMusBg, contentColor = LenMusText) {
            Column(
                modifier = Modifier
                    .safeDrawingPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(LenMusIcons.Close, tr("Отмена"), tint = LenMusText)
                    }
                    Text(
                        text = tr("Текст песни"),
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                        style = LenMusType.titleMediumEmphasized,
                        color = LenMusText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(
                        onClick = { onSave(text) },
                        enabled = text.isNotBlank(),
                    ) {
                        Text(
                            text = tr("Сохранить"),
                            color = if (text.isNotBlank()) LenMusAccent else LenMusTextTertiary,
                        )
                    }
                }
                Text(
                    text = trackTitle,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = LenMusTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            val pasted = readClipboardText(context)
                            if (pasted.isNullOrBlank()) {
                                message = tr("Буфер обмена пуст")
                            } else {
                                text = pasted
                                message = null
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(tr("Вставить из буфера"))
                    }
                    FilledTonalButton(
                        onClick = onPickFile,
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(tr("Выбрать файл"))
                    }
                }
                message?.let { error ->
                    Text(
                        text = error,
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = LenMusDanger,
                    )
                }
                LenMusTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        message = null
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = 4.dp),
                    placeholder = tr("Вставьте текст или LRC с таймкодами [00:12.50]"),
                    singleLine = false,
                    maxLines = Int.MAX_VALUE,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (canReset) {
                        TextButton(onClick = onReset) {
                            Text(tr("Сбросить к исходному"), color = LenMusDanger)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = tr("Можно вставить обычный текст или LRC"),
                        style = MaterialTheme.typography.bodySmall,
                        color = LenMusTextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun CandidateRow(
    candidate: LyricsCandidate,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LenMusRadius.lg),
        color = LenMusBgElevated,
        contentColor = LenMusText,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = candidate.title.ifBlank { tr("Без названия") },
                    style = MaterialTheme.typography.titleMedium,
                    color = LenMusText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    candidate.artist.takeIf { it.isNotBlank() },
                    candidate.album?.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = LenMusTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    shape = CircleShape,
                    color = if (candidate.synced) LenMusPrimaryContainer else LenMusSurfaceHigh,
                ) {
                    Text(
                        text = if (candidate.synced) "LRC" else tr("Текст"),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (candidate.synced) LenMusOnPrimaryContainer else LenMusTextSecondary,
                    )
                }
                if (candidate.durationMs > 0L) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatDuration(candidate.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = LenMusTextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
internal fun LyricsSearchDialog(
    trackTitle: String,
    initialQuery: String,
    search: suspend (String) -> LyricsSearchOutcome,
    onDismiss: () -> Unit,
    onSelect: (LyricsCandidate) -> Unit,
    onPasteInstead: () -> Unit,
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var outcome by remember { mutableStateOf<LyricsSearchOutcome?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun runSearch() {
        val text = query.trim()
        if (text.isEmpty() || loading) return
        loading = true
        scope.launch {
            outcome = search(text)
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        val text = query.trim()
        if (text.isNotEmpty()) {
            loading = true
            outcome = search(text)
            loading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = LenMusBg, contentColor = LenMusText) {
            Column(
                modifier = Modifier
                    .safeDrawingPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(LenMusIcons.Back, tr("Назад"), tint = LenMusText)
                    }
                    Text(
                        text = tr("Поиск текста"),
                        modifier = Modifier.padding(start = 4.dp),
                        style = LenMusType.titleMediumEmphasized,
                        color = LenMusText,
                    )
                }
                Text(
                    text = trackTitle,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = LenMusTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LenMusTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        placeholder = tr("Исполнитель и название"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                    )
                    FilledTonalButton(
                        onClick = { runSearch() },
                        enabled = !loading && query.isNotBlank(),
                        modifier = Modifier.heightIn(min = 56.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(tr("Найти"))
                    }
                }
                Text(
                    text = tr("Отправляются только название и исполнитель. Без аккаунта и рекламы."),
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = LenMusTextSecondary,
                )
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        loading -> CircularProgressIndicator(color = LenMusAccent)
                        outcome == null -> Text(
                            text = tr("Введите запрос и нажмите «Найти»"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LenMusTextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        outcome is LyricsSearchOutcome.Disabled -> EmptyState(
                            icon = LenMusIcons.Lyrics,
                            title = tr("Онлайн-поиск выключен"),
                            message = tr("Включите «Поиск текста в интернете» в настройках LenMus или вставьте текст вручную."),
                            actionText = tr("Вставить текст"),
                            onAction = onPasteInstead,
                        )
                        outcome is LyricsSearchOutcome.Failure -> EmptyState(
                            icon = LenMusIcons.Search,
                            title = tr("Не удалось выполнить поиск"),
                            message = tr("Проверьте подключение к интернету и попробуйте ещё раз."),
                            actionText = tr("Повторить"),
                            onAction = { runSearch() },
                            secondaryContent = {
                                TextButton(onClick = onPasteInstead) { Text(tr("Вставить текст")) }
                            },
                        )
                        outcome is LyricsSearchOutcome.Results &&
                            (outcome as LyricsSearchOutcome.Results).candidates.isEmpty() -> EmptyState(
                            icon = LenMusIcons.Lyrics,
                            title = tr("Текст не найден"),
                            message = tr("Попробуйте изменить запрос или вставьте текст вручную — файл не обязателен."),
                            actionText = tr("Повторить"),
                            onAction = { runSearch() },
                            secondaryContent = {
                                TextButton(onClick = onPasteInstead) { Text(tr("Вставить текст")) }
                            },
                        )
                        outcome is LyricsSearchOutcome.Results -> {
                            val candidates = (outcome as LyricsSearchOutcome.Results).candidates
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                itemsIndexed(
                                    items = candidates,
                                    key = { index, candidate ->
                                        "${candidate.source}-${candidate.id}-$index-${candidate.title.hashCode()}"
                                    },
                                ) { _, candidate ->
                                    CandidateRow(candidate = candidate, onClick = { onSelect(candidate) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
