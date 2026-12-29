package com.lenmus.player.ui.screens

import com.lenmus.player.tr

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lenmus.player.ui.components.FrostChip
import com.lenmus.player.ui.components.FrostSlider
import com.lenmus.player.ui.components.FrostSwitch
import com.lenmus.player.ui.theme.frostOverlay
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lenmus.player.playback.SoundControls
import com.lenmus.player.ui.theme.*
import kotlin.math.roundToInt

private val curves get() = linkedMapOf(
    tr("Ровно") to listOf(0,0,0,0,0), tr("Рок") to listOf(5,2,-2,2,5),
    tr("Поп") to listOf(-1,2,4,2,-1), tr("Хип-хоп") to listOf(6,4,0,1,2),
    tr("Джаз") to listOf(3,1,-1,2,4), tr("Классика") to listOf(4,2,-2,1,4),
    tr("Танцевальная") to listOf(6,3,-1,1,3), tr("Метал") to listOf(4,1,-3,3,5),
    tr("Фолк") to listOf(1,2,3,2,1), tr("Бас") to listOf(6,4,1,0,0),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SoundSheet(onClose: () -> Unit) {
    val state by SoundControls.state.collectAsStateWithLifecycle()
    com.lenmus.player.ui.components.LenMusSheet(onClose) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Эквалайзер"), Modifier.weight(1f), style = LenMusType.headlineSmallEmphasized)
                TextButton(onClick = {
                    SoundControls.update(state.copy(enabled = false, levels = state.levels.map { 0 },
                        bass = state.bass?.let { 0 }, gain = state.gain?.let { 0 },
                        space = state.space?.let { 0 }, reverb = state.reverb?.let { 0 }, speed = 1f, pitch = 1f, balance = 0, mono = false))
                }) { Text(tr("Сбросить"), color = LenMusText) }
            }
            state.error?.let { Text(it, color = LenMusDanger) }
            if (state.frequencies.isEmpty()) {
                Text(tr("Эквалайзер недоступен. Запустите трек или смените устройство вывода."), color = LenMusTextSecondary)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("10 полос"), Modifier.weight(1f), style = LenMusType.titleMediumEmphasized)
                    FrostSwitch(checked = state.enabled, onCheckedChange = { SoundControls.update(state.copy(enabled = it)) })
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FrostChip(selected = !state.enabled, onClick = { SoundControls.update(state.copy(enabled = false)) },
                            label = { Text(tr("Обычный", "Normal")) })
                    }
                    state.custom?.let { custom ->
                        item { FrostChip(selected = state.enabled && custom == state.levels,
                            onClick = { SoundControls.update(state.copy(enabled = true, levels = custom)) },
                            label = { Text(tr("Мой звук")) }) }
                    }
                    curves.forEach { (name, curve) ->
                        item(key = name) {
                            val levels = state.levels.indices.map { index ->
                                curve[(index * 4f / state.levels.lastIndex.coerceAtLeast(1)).roundToInt()]
                                    .coerceIn(-state.limit, state.limit)
                            }
                            FrostChip(selected = state.enabled && state.levels == levels,
                                onClick = { SoundControls.update(state.copy(enabled = true, levels = levels)) },
                                label = { Text(name) })
                        }
                    }
                }
                val ink = LenMusAccent
                val grid = LenMusTextSecondary.copy(alpha = .24f)
                Canvas(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp).height(78.dp)) {
                    drawLine(grid, Offset(0f, center.y), Offset(size.width, center.y), 1.dp.toPx())
                    var previous: Offset? = null
                    state.levels.forEachIndexed { i, value ->
                        val point = Offset(size.width * i / state.levels.lastIndex,
                            center.y * (1 - .9f * value / state.limit))
                        previous?.let { drawLine(if (state.enabled) ink else grid, it, point, 3.dp.toPx(), StrokeCap.Round) }
                        drawCircle(if (state.enabled) ink else grid, 4.dp.toPx(), point)
                        previous = point
                    }
                }
                var bandsOpen by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { bandsOpen = !bandsOpen }) { Text(if (bandsOpen) tr("Свернуть") else tr("По частотам")) }
                    TextButton(onClick = { SoundControls.update(state.copy(custom = state.levels)) }) {
                        Text(if (state.custom == state.levels) tr("Сохранено") else tr("Запомнить"))
                    }
                }
                if (bandsOpen) state.frequencies.forEachIndexed { i, frequency ->
                    val hz = if (frequency >= 1000) tr("${frequency / 1000f} кГц", "${frequency / 1000f} kHz") else tr("$frequency Гц", "$frequency Hz")
                    SoundSlider(hz, state.levels[i], -state.limit..state.limit, tr("дБ")) { db ->
                        SoundControls.update(state.copy(enabled = true, levels = state.levels.toMutableList().apply { set(i, db) }))
                    }
                }
            }
            Text(tr("Воспроизведение"), Modifier.padding(vertical = 12.dp), style = LenMusType.titleMediumEmphasized)
            SoundSlider(tr("Скорость"), (state.speed * 100).roundToInt(), 50..200, "%") {
                SoundControls.update(state.copy(speed = it / 100f))
            }
            SoundSlider(tr("Тон"), (state.pitch * 100).roundToInt(), 50..150, "%") {
                SoundControls.update(state.copy(pitch = it / 100f))
            }
            SoundSlider(tr("Баланс"), state.balance, -100..100, if (state.balance < 0) tr("Л") else if (state.balance > 0) tr("П") else "") {
                SoundControls.update(state.copy(balance = it))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Моно"), Modifier.weight(1f))
                FrostSwitch(state.mono, { SoundControls.update(state.copy(mono = it)) })
            }
            state.bass?.let { value -> SoundSlider(tr("Бас"), value, 0..100, "%") {
                SoundControls.update(state.copy(bass = it))
            } }
            state.space?.let { value -> SoundSlider(tr("Объём"), value, 0..100, "%") {
                SoundControls.update(state.copy(space = it))
            } }
            state.gain?.let { value -> SoundSlider(tr("Усиление"), value, 0..10, tr("дБ")) {
                SoundControls.update(state.copy(gain = it))
            } }
            state.reverb?.let { value ->
                Text(tr("Реверберация"), style = LenMusType.titleMediumEmphasized)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(tr("Выкл."), tr("Комната"), tr("Студия"), tr("Сцена"), tr("Зал"), tr("Арена"), tr("Пластина")).forEachIndexed { i, name ->
                        item { FrostChip(selected = value == i, onClick = { SoundControls.update(state.copy(reverb = i)) },
                            label = { Text(name) }) }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SoundSlider(title: String, value: Int, range: IntRange, unit: String, change: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.width(88.dp), style = MaterialTheme.typography.bodyMedium)
        FrostSlider(value.toFloat(), { change(it.roundToInt()) },
            Modifier.weight(1f).padding(horizontal = 8.dp), valueRange = range.first.toFloat()..range.last.toFloat())
        Text("$value $unit", Modifier.width(60.dp), style = MaterialTheme.typography.labelLarge)
    }
}
