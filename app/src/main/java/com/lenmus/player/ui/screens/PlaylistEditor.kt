package com.lenmus.player.ui.screens

import com.lenmus.player.tr

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lenmus.player.ui.components.FrostChip
import com.lenmus.player.ui.components.FrostSlider
import com.lenmus.player.ui.components.FrostSwitch
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lenmus.player.ui.LibraryUiState
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.*

@Composable
internal fun PlaylistEditor(id: Long, library: LibraryUiState, close: () -> Unit, save: (Set<Long>, List<Long>) -> Unit) {
    val initial = remember(id) { library.visiblePlaylistTracks(id).map { it.id } }
    var order by rememberSaveable(id) { mutableStateOf(ArrayList(initial)) }
    var adding by rememberSaveable(id) { mutableStateOf(initial.isEmpty()) }
    var query by rememberSaveable { mutableStateOf("") }
    val reducedMotion = rememberLenMusMotionReduced()
    val selected = remember(order) { order.toHashSet() }
    val results = remember(query, library.tracks) {
        library.tracks.filter { it.title.contains(query.trim(), true) || it.displayArtist.contains(query.trim(), true) ||
            it.displayAlbum.contains(query.trim(), true) }
    }
    fun move(from: Int, to: Int) {
        if (from in order.indices && to in order.indices && from != to)
            order = ArrayList(order).apply { add(to, removeAt(from)) }
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = LenMusBg, contentColor = LenMusText, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = close) { Icon(LenMusIcons.Close, tr("Отмена")) }
                    Text(tr("Плейлист · ${order.size}", "Playlist · ${order.size}"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { save(initial.toSet(), order) }) { Text(tr("Сохранить")) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FrostChip(!adding, { adding = false }, { Text(tr("Порядок")) })
                    FrostChip(adding, { adding = true }, { Text(tr("Добавить песни")) })
                }
                if (adding) {
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                        placeholder = { Text(tr("Песня, исполнитель или альбом")) }, shape = MaterialTheme.shapes.large)
                    val remaining = remember(results, selected) { results.map { it.id }.filterNot(selected::contains) }
                    TextButton(onClick = { order = ArrayList(order + remaining) }, enabled = remaining.isNotEmpty()) {
                        Text(if (remaining.isEmpty()) tr("Новых песен нет") else tr("Добавить все · ${remaining.size}", "Add all · ${remaining.size}"))
                    }
                } else {
                    Text(tr("Удерживайте песню и перетащите её"), color = LenMusTextSecondary,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 8.dp))
                }
                key(adding) {
                    val rows = if (adding) results else order.mapNotNull { library.allTracksById[it] }
                    LazyColumn(Modifier.weight(1f)) {
                        itemsIndexed(rows, key = { _, t -> t.id }) { index, track ->
                            val checked = track.id in selected
                            fun toggle() {
                                order = ArrayList(if (checked) order - track.id else order + track.id)
                            }
                            Row(Modifier.then(if (reducedMotion) Modifier else Modifier.animateItem())
                                .fillMaxWidth().height(64.dp).then(if (adding) Modifier.clickable { toggle() }
                                else Modifier.pointerInput(track.id) {
                                    var distance = 0f
                                    detectDragGesturesAfterLongPress(onDragStart = { distance = 0f }) { change, delta ->
                                        change.consume()
                                        distance += delta.y
                                        val step = (distance / 64.dp.toPx()).toInt()
                                        if (step != 0) {
                                            val from = order.indexOf(track.id)
                                            move(from, (from + step).coerceIn(0, order.lastIndex))
                                            distance -= step * 64.dp.toPx()
                                        }
                                    }
                                }), verticalAlignment = Alignment.CenterVertically) {
                                if (adding) Checkbox(checked, null, Modifier.padding(horizontal = 12.dp))
                                com.lenmus.player.ui.components.Artwork(track, Modifier.size(36.dp), corner = 10.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.displayArtist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        color = LenMusTextSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                                if (!adding) {
                                    IconButton({ move(index, index - 1) }, enabled = index > 0) { Icon(LenMusIcons.ArrowUp, tr("Выше")) }
                                    IconButton({ move(index, index + 1) }, enabled = index < order.lastIndex) { Icon(LenMusIcons.ArrowDown, tr("Ниже")) }
                                    IconButton({ toggle() }) { Icon(LenMusIcons.Close, tr("Убрать из плейлиста")) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
