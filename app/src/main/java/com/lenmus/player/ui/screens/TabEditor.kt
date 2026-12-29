package com.lenmus.player.ui.screens

import com.lenmus.player.ui.components.FrostDialog
import com.lenmus.player.tr

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lenmus.player.ui.components.MainTab
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary

@Composable
internal fun TabEditor(initial: List<MainTab>, onDismiss: () -> Unit, onSave: (List<MainTab>) -> Unit) {
    var order by remember { mutableStateOf(initial + MainTab.entries.filterNot { it in initial }) }
    var visible by remember { mutableStateOf(initial.toSet()) }
    fun move(index: Int, by: Int) {
        order = order.toMutableList().apply { add(index + by, removeAt(index)) }
    }
    FrostDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Вкладки")) },
        text = {
            Column {
                Text(tr("«Песни» всегда доступны. Если скрыть стартовую вкладку, первой откроется верхняя в списке.", "Songs is always available. If you hide the start tab, the first visible tab opens instead."),
                    color = LenMusTextSecondary, style = MaterialTheme.typography.bodySmall)
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    itemsIndexed(order, key = { _, tab -> tab.name }) { index, tab ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = tab in visible, enabled = tab != MainTab.LIBRARY,
                                onCheckedChange = { visible = if (it) visible + tab else visible - tab })
                            Text(tab.label, Modifier.weight(1f), color = LenMusText)
                            IconButton(enabled = index > 0, onClick = { move(index, -1) }) {
                                Icon(LenMusIcons.ArrowUp, tr("Поднять ${tab.label}", "Move ${tab.label} up"))
                            }
                            IconButton(enabled = index < order.lastIndex, onClick = { move(index, 1) }) {
                                Icon(LenMusIcons.ArrowDown, tr("Опустить ${tab.label}", "Move ${tab.label} down"))
                            }
                        }
                    }
                }
                TextButton(onClick = { visible = com.lenmus.player.ui.components.defaultTabs.toSet(); order = visible.toList() + MainTab.entries.filterNot { it in visible } }) {
                    Text(tr("По умолчанию"), color = LenMusText)
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(order.filter { it in visible }) }) { Text(tr("Сохранить")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена"), color = LenMusText) } },
    )
}
