package com.lenmus.player.ui.screens

import com.lenmus.player.ui.components.FrostMenu
import com.lenmus.player.tr

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lenmus.player.ui.theme.frostPage
import com.lenmus.player.ui.components.FrostChip
import com.lenmus.player.ui.components.FrostSlider
import com.lenmus.player.ui.components.FrostSwitch
import com.lenmus.player.ui.theme.panelStroke
import kotlinx.coroutines.launch
import com.lenmus.player.data.Accent
import com.lenmus.player.data.Frost
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lenmus.player.BuildConfig
import com.lenmus.player.data.AppCoverStyle
import com.lenmus.player.data.AppListDensity
import com.lenmus.player.data.AppMotion
import com.lenmus.player.data.AppThemeMode
import com.lenmus.player.data.AppearanceSettings
import com.lenmus.player.data.MiniStyle
import com.lenmus.player.data.TabStyle
import com.lenmus.player.data.PlayerArt
import com.lenmus.player.ui.components.MainTab
import com.lenmus.player.ui.components.orderedTabs
import com.lenmus.player.ui.LibraryUiState
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.ScanUiState
import com.lenmus.player.ui.components.BackTopBar
import com.lenmus.player.ui.components.ConfirmDialog
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusEasing
import com.lenmus.player.ui.theme.rememberLenMusMotionSpecs
import com.lenmus.player.ui.theme.revealOnEnter
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusDanger
import com.lenmus.player.ui.theme.LenMusDangerDim
import com.lenmus.player.ui.theme.LenMusIsDark
import com.lenmus.player.ui.theme.LenMusMotion
import com.lenmus.player.ui.theme.LenMusOnAccent
import com.lenmus.player.ui.theme.LenMusOnDangerDim
import com.lenmus.player.ui.theme.LenMusOnPrimaryContainer
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusOutlineVariant
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusSurfaceHigh
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusTextTertiary
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced

@Composable
fun SettingsScreen(
    viewModel: LenMusViewModel,
    library: LibraryUiState,
    scanState: ScanUiState,
    onTimer: () -> Unit,
    onBack: () -> Unit,
) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val pickPhoto = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { if (it != null) viewModel.setPhoto(it) }
    val saveCopy = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { if (it != null) viewModel.backup(it, false) }
    val loadCopy = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { if (it != null) viewModel.backup(it, true) }
    val contextForAlerts = androidx.compose.ui.platform.LocalContext.current
    var pending by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val grantAlerts = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pending.isNotEmpty()) viewModel.setOption(pending, true)
        else viewModel.showMessage(tr("Уведомления отключены в Android"))
        pending = ""
    }
    fun alerts(name: String, on: Boolean) {
        if (on && android.os.Build.VERSION.SDK_INT >= 33 &&
            contextForAlerts.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) {
            pending = name
            grantAlerts.launch("android.permission.POST_NOTIFICATIONS")
        } else viewModel.setOption(name, on)
    }
    var sound by remember { mutableStateOf(false) }
    if (sound) SoundSheet { sound = false }
    var editTabs by remember { mutableStateOf(false) }
    if (editTabs) TabEditor(appearance.orderedTabs(), onDismiss = { editTabs = false }) {
        viewModel.setTabOrder(it.map { tab -> tab.name })
        editTabs = false
    }
    var confirmReset by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostPage()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val scroll = androidx.compose.foundation.lazy.rememberLazyListState()
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        var sections by remember { mutableStateOf(false) }
        BackTopBar(title = tr("Настройки"), onBack = onBack, actions = {
            Box {
                androidx.compose.material3.IconButton(onClick = { sections = true }) {
                    Icon(LenMusIcons.Queue, tr("К разделу", "Jump to section"), tint = LenMusText)
                }
                FrostMenu(expanded = sections, onDismissRequest = { sections = false }) {
                    listOf("Оформление", "Интерфейс", "Экран плеера", "Воспроизведение", "Библиотека",
                        "Уведомления", "Резервная копия", "Статистика", "О приложении").forEachIndexed { index, name ->
                        androidx.compose.material3.DropdownMenuItem(text = { Text(tr(name)) }, onClick = {
                            sections = false
                            scope.launch { scroll.scrollToItem(index) }
                        })
                    }
                }
            }
        })

        LazyColumn(
            state = scroll,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item(key = "appearance") {
                SettingsSection(title = tr("Оформление")) {
                    androidx.compose.foundation.lazy.LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp)) {
                        items(Accent.entries.size) { i ->
                            val accent = Accent.entries[i]
                            val selected = appearance.accent == accent
                            val reduced = rememberLenMusMotionReduced()
                            val check by animateFloatAsState(
                                targetValue = if (selected) 1f else 0f,
                                animationSpec = if (reduced) {
                                    snap<Float>()
                                } else {
                                    tween(150, easing = LenMusEasing)
                                },
                                label = "accentCheck",
                            )
                            androidx.compose.material3.IconButton(onClick = { viewModel.setAccent(accent) }) {
                                Box(Modifier.size(34.dp).background(androidx.compose.ui.graphics.Color(accent.rgb), CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    Icon(
                                        LenMusIcons.Check,
                                        accent.label,
                                        tint = androidx.compose.ui.graphics.Color.Black,
                                        modifier = Modifier.graphicsLayer {
                                            alpha = check
                                            scaleX = .75f + .25f * check
                                            scaleY = .75f + .25f * check
                                        },
                                    )
                                }
                            }
                        }
                    }
                    SettingsDropdown("Язык / Language", LenMusIcons.Library,
                        if (com.lenmus.player.Language.english) "English" else "Русский",
                        listOf(false to "Русский", true to "English"), { english ->
                            if (english != com.lenmus.player.Language.english) {
                                contextForAlerts.getSharedPreferences("interface", 0).edit().putBoolean("english", english).apply()
                                com.lenmus.player.Language.english = english
                                (contextForAlerts as? android.app.Activity)?.recreate()
                            }
                        })
                    SettingsDropdown(tr("Матовое стекло"), LenMusIcons.Palette, appearance.frost.label,
                        Frost.entries.map { it to it.label }, viewModel::setFrost)
                    AppearanceGroup(
                        appearance = appearance,
                        onThemeMode = viewModel::setThemeMode,
                        onDarkTone = viewModel::setDarkTone,
                        onMotion = viewModel::setMotion,
                        onCoverStyle = viewModel::setCoverStyle,
                        onListDensity = viewModel::setListDensity,
                    )
                }
            }
            item(key = "layout") {
                SettingsSection(title = tr("Интерфейс")) {
                    SettingsSwitchRow(LenMusIcons.Playlists, tr("Только мои плейлисты"), appearance.compactHome,
                        { viewModel.setOption("compactHome", it) }, supporting = tr("Скрыть автоматические подборки"))
                    SettingsActionRow(LenMusIcons.Library, tr("Порядок и видимость вкладок"), onClick = { editTabs = true })
                    SettingsDropdown(tr("Вкладки"), LenMusIcons.StartTab, appearance.tabStyle.label,
                        TabStyle.entries.map { it to it.label }, viewModel::setTabs)
                    SettingsDropdown(tr("Мини-плеер"), LenMusIcons.Play, appearance.miniStyle.label,
                        MiniStyle.entries.map { it to it.label }, viewModel::setMini)
                    SettingsSwitchRow(icon = LenMusIcons.Repeat, title = tr("Повтор в мини-плеере"),
                        supporting = tr("Если выключить, появится кнопка следующего трека"),
                        checked = appearance.miniRepeat, onCheckedChange = viewModel::setMiniRepeat)
                    SettingsSwitchRow(icon = LenMusIcons.Favorite, title = tr("Сердечки в списке песен"),
                        supporting = null, checked = appearance.showHearts, onCheckedChange = viewModel::setHearts)
                    SettingsSwitchRow(icon = LenMusIcons.Sort, title = tr("Разделители по буквам"),
                        supporting = tr("При сортировке по названию"), checked = appearance.showLetters,
                        onCheckedChange = viewModel::setLetters)
                }
            }
            item(key = "player_style") {
                SettingsSection(title = tr("Экран плеера")) {
                    SettingsDropdown(tr("Оформление"), LenMusIcons.Waveform, appearance.playerArt.label,
                        PlayerArt.entries.map { it to it.label }, viewModel::setArt)
                    SettingsSwitchRow(icon = LenMusIcons.Palette, title = tr("Цвета обложки"),
                        supporting = tr("Менять цвет кнопок при смене трека"), checked = appearance.coverColors,
                        onCheckedChange = viewModel::setColors)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.TextButton(onClick = { pickPhoto.launch(arrayOf("image/*")) }) {
                            Text(if (appearance.playerPhoto == null) tr("Выбрать фото для фона") else tr("Заменить фото"), color = LenMusText)
                        }
                        if (appearance.playerPhoto != null) {
                            androidx.compose.material3.TextButton(onClick = { viewModel.setPhoto(null) }) {
                                Text(tr("Убрать"), color = LenMusText)
                            }
                        }
                    }
                }
            }
            item(key = "playback") {
                SettingsSection(title = tr("Воспроизведение")) {
                    SettingsActionRow(LenMusIcons.Sleep, tr("Таймер сна"), onClick = onTimer)
                    SettingsActionRow(LenMusIcons.Equalizer, tr("Эквалайзер и звук"), onClick = { sound = true })
                    SettingsSwitchRow(LenMusIcons.Play, tr("Вместе с другими приложениями"), appearance.mixAudio,
                        { viewModel.setOption("mixAudio", it) }, supporting = tr("Не запрашивать приоритет звука"))
                    SettingsSwitchRow(LenMusIcons.SkipNext, tr("Пропускать тишину"), appearance.gapless,
                        { viewModel.setOption("gapless", it) }, supporting = tr("В том числе внутри песни. Выключает кроссфейд"))
                    val durations = (0..8).map { it to if (it == 0) tr("Выкл.") else tr("$it с", "$it s") }
                    SettingsDropdown(tr("Кроссфейд"), LenMusIcons.Waveform,
                        durations.firstOrNull { it.first == appearance.crossfade }?.second ?: tr("Выкл."),
                        durations, viewModel::setCrossfade)
                    PlaybackGroup(
                        appearance = appearance,
                        onStartTab = viewModel::setStartTab,
                        onResumeQueue = viewModel::setResumeQueue,
                    )
                }
            }
            item(key = "library") {
                SettingsSection(title = tr("Библиотека")) {
                    SettingsSwitchRow(LenMusIcons.Lyrics, tr("Поиск текста в интернете"), library.visibility.online,
                        viewModel::setOnline, supporting = tr("Если локального текста нет, при открытии отправим название и исполнителя в сервисы поиска текстов."))
                    SettingsSwitchRow(LenMusIcons.FolderOff, tr("Голосовые WhatsApp"), library.visibility.voices,
                        viewModel::setVoices, supporting = tr("Показывать голосовые сообщения в песнях"))
                    if (android.os.Build.VERSION.SDK_INT >= 30) {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        val restore = androidx.activity.compose.rememberLauncherForActivityResult(
                            androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()
                        ) { if (it.resultCode == android.app.Activity.RESULT_OK) viewModel.scanLibrary() }
                        var showTrash by remember { mutableStateOf(false) }
                        val bin = library.trashed.mapNotNull { library.allTracksById[it] }
                        SettingsActionRow(icon = LenMusIcons.Delete, title = tr("Недавно удалённые · ${bin.size}", "Recently deleted · ${bin.size}"),
                            onClick = { showTrash = !showTrash }, enabled = bin.isNotEmpty())
                        val reduced = rememberLenMusMotionReduced()
                        AnimatedVisibility(
                            visible = showTrash,
                            enter = if (reduced) {
                                fadeIn(tween(120, easing = LenMusEasing))
                            } else {
                                expandVertically(tween(180, easing = LenMusEasing)) +
                                    fadeIn(tween(140, easing = LenMusEasing))
                            },
                            exit = if (reduced) {
                                fadeOut(tween(80, easing = LenMusEasing))
                            } else {
                                shrinkVertically(tween(160, easing = LenMusEasing)) +
                                    fadeOut(tween(100, easing = LenMusEasing))
                            },
                        ) {
                            Column {
                                bin.forEach { track ->
                                    SettingsActionRow(icon = LenMusIcons.History, title = tr("Вернуть · ${track.title}", "Restore · ${track.title}"), onClick = {
                                        runCatching {
                                            val request = android.provider.MediaStore.createTrashRequest(context.contentResolver,
                                                listOf(android.net.Uri.parse(track.uri)), false)
                                            restore.launch(androidx.activity.result.IntentSenderRequest.Builder(request.intentSender).build())
                                        }.onFailure { viewModel.showMessage(tr("Android не разрешил восстановить файл")) }
                                    })
                                }
                            }
                        }
                    }
                    val hidden = (library.visibility.hidden - library.trashed).mapNotNull { library.allTracksById[it] }
                    var expanded by remember { mutableStateOf(false) }
                    if (hidden.isNotEmpty()) {
                        SettingsActionRow(icon = LenMusIcons.FolderOff, title = tr("Скрытые песни · ${hidden.size}", "Hidden songs · ${hidden.size}"),
                            onClick = { expanded = !expanded })
                        val reduced = rememberLenMusMotionReduced()
                        AnimatedVisibility(
                            visible = expanded,
                            enter = if (reduced) {
                                fadeIn(tween(120, easing = LenMusEasing))
                            } else {
                                expandVertically(tween(180, easing = LenMusEasing)) +
                                    fadeIn(tween(140, easing = LenMusEasing))
                            },
                            exit = if (reduced) {
                                fadeOut(tween(80, easing = LenMusEasing))
                            } else {
                                shrinkVertically(tween(160, easing = LenMusEasing)) +
                                    fadeOut(tween(100, easing = LenMusEasing))
                            },
                        ) {
                            Column {
                                hidden.forEach { track ->
                                    SettingsActionRow(icon = LenMusIcons.Add, title = tr("Вернуть · ${track.title} — ${track.displayArtist}", "Restore · ${track.title} — ${track.displayArtist}"),
                                        onClick = { viewModel.hideSong(track.id, false) })
                                }
                            }
                        }
                    }
                    LibraryGroup(
                        library = library,
                        scanning = scanState.scanning,
                        onRescan = { viewModel.scanLibrary(notify = true) },
                        onRestoreFolders = { viewModel.restoreAllFolders() },
                    )
                }
            }
            item(key = "alerts") {
                SettingsSection(title = tr("Уведомления")) {
                    SettingsSwitchRow(LenMusIcons.MusicNote, tr("Новые песни"), appearance.notifyNew,
                        { alerts("notifyNew", it) }, supporting = tr("При обновлении библиотеки"))
                    SettingsSwitchRow(LenMusIcons.Sparkle, tr("Песня дня"), appearance.suggest,
                        { alerts("suggest", it) }, supporting = tr("Из вашей музыки, не чаще раза в день при сканировании"))
                }
            }
            item(key = "backup") {
                SettingsSection(title = tr("Резервная копия")) {
                    Text(tr("Любимые песни и плейлисты без аудиофайлов. При восстановлении списки объединяются."),
                        Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.bodyMedium, color = LenMusTextSecondary)
                    SettingsActionRow(LenMusIcons.ArrowUp, tr("Сохранить копию"), onClick = { saveCopy.launch("LenMus.json") })
                    SettingsActionRow(LenMusIcons.FileImport, tr("Восстановить из файла"), onClick = { loadCopy.launch(arrayOf("*/*")) })
                }
            }
            item(key = "statistics") {
                SettingsSection(title = tr("Статистика")) {
                    val clock = contextForAlerts.getSharedPreferences("listening", 0)
                    val elapsed by androidx.compose.runtime.produceState(0L, clock) {
                        while (true) {
                            value = clock.getLong("played", 0)
                            kotlinx.coroutines.delay(2000)
                        }
                    }
                    SettingsValueRow(icon = LenMusIcons.Timer, label = tr("Время прослушивания"),
                        value = com.lenmus.player.ui.components.formatListeningTime(elapsed),
                        supporting = tr("С версии 1.3 · всего запусков: ${library.tracks.sumOf { it.playCount }}", "Since 1.3 · total plays: ${library.tracks.sumOf { it.playCount }}"))
                    StatisticsGroup(onReset = { confirmReset = true })
                }
            }
            item(key = "about") {
                SettingsSection(title = tr("О приложении")) {
                    AboutGroup()
                }
            }
        }
    }

    if (confirmReset) {
        ConfirmDialog(
            title = tr("Сбросить статистику?"),
            text = tr("Счётчики прослушиваний и пропусков, а также даты последнего запуска будут обнулены. Отменить действие нельзя.", "Play counts, skips and dates will be cleared. This cannot be undone."),
            confirmText = tr("Сбросить"),
            danger = true,
            onConfirm = {
                confirmReset = false
                viewModel.resetStatistics()
            },
            onDismiss = { confirmReset = false },
        )
    }
}

// ---- Sections ----

/**
 * Clean settings section: a sentence-case emphasized title on the page background and one grouped
 * [LenMusBgElevated] surface with the [LenMusRadius.xl] shape holding the rows. No borders,
 * shadows, dividers or nested cards.
 */
@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
    ) {
        Text(
            text = title,
            style = LenMusType.titleMediumEmphasized,
            color = LenMusText,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 8.dp),
        )
        Surface(
            border = androidx.compose.foundation.BorderStroke(.75.dp, panelStroke),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(LenMusRadius.xl),
            color = LenMusBgElevated.copy(alpha = .82f),
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun AppearanceGroup(
    appearance: AppearanceSettings,
    onThemeMode: (AppThemeMode) -> Unit,
    onDarkTone: (Int) -> Unit,
    onMotion: (AppMotion) -> Unit,
    onCoverStyle: (AppCoverStyle) -> Unit,
    onListDensity: (AppListDensity) -> Unit,
) {
    ThemeModeSelector(
        selected = appearance.themeMode,
        onSelect = onThemeMode,
    )
    val tones = listOf(0 to tr("Графит"), 1 to tr("Тёмно-серый"), 2 to "AMOLED")
    val tone = if (appearance.amoledBlack) 2 else if (appearance.deepGray) 1 else 0
    SettingsDropdown(
        title = tr("Тёмный фон"),
        icon = LenMusIcons.Contrast,
        selectedText = tones[tone].second,
        options = tones,
        onSelect = onDarkTone,
    )
    SettingsDropdown(
        title = tr("Режим движения"),
        icon = LenMusIcons.Motion,
        selectedText = appearance.motion.label,
        options = AppMotion.entries.map { it to it.label },
        onSelect = onMotion,
    )
    SettingsDropdown(
        title = tr("Форма обложек"),
        icon = LenMusIcons.CoverShape,
        selectedText = appearance.coverStyle.label,
        options = AppCoverStyle.entries.map { it to it.label },
        onSelect = onCoverStyle,
    )
    SettingsDropdown(
        title = tr("Плотность списков"),
        icon = LenMusIcons.Density,
        selectedText = appearance.listDensity.label,
        options = AppListDensity.entries.map { it to it.label },
        onSelect = onListDensity,
    )
}

/**
 * Theme mode selector: three borderless segments with icon above label. The active segment is the
 * one loud [LenMusAccent] fill on the page with [LenMusOnAccent] content; inactive segments sit on
 * [LenMusSurfaceHigh] with [LenMusTextSecondary] content.
 */
@Composable
private fun ThemeModeSelector(
    selected: AppThemeMode,
    onSelect: (AppThemeMode) -> Unit,
) {
    val modes = AppThemeMode.entries
    val motion = rememberLenMusMotionSpecs<Color>()
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        modes.forEach { mode ->
            val active = selected == mode
            val ink by animateColorAsState(
                targetValue = if (active) LenMusAccent else LenMusTextSecondary,
                animationSpec = motion.fastEffects,
                label = "themeModeInk",
            )
            val container by animateColorAsState(
                targetValue = if (active) LenMusAccent.copy(alpha = .13f) else LenMusSurfaceHigh.copy(alpha = .34f),
                animationSpec = motion.fastEffects,
                label = "themeModeContainer",
            )
            Surface(onClick = { onSelect(mode) }, modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                color = container) {
                Column(Modifier.padding(vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(themeModeIcon(mode), null, Modifier.size(20.dp), tint = ink)
                    Spacer(Modifier.height(5.dp))
                    Text(mode.label, color = ink, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private fun themeModeIcon(mode: AppThemeMode): ImageVector = when (mode) {
    AppThemeMode.SYSTEM -> LenMusIcons.ThemeSystem
    AppThemeMode.LIGHT -> LenMusIcons.ThemeLight
    AppThemeMode.DARK -> LenMusIcons.ThemeDark
}

@Composable
private fun PlaybackGroup(
    appearance: AppearanceSettings,
    onStartTab: (String) -> Unit,
    onResumeQueue: (Boolean) -> Unit,
) {
    val options = appearance.orderedTabs().map { it.name to it.label }
    SettingsDropdown(
        title = tr("Вкладка при запуске"),
        icon = LenMusIcons.StartTab,
        selectedText = options.firstOrNull { it.first == appearance.startTab }?.second
            ?: options.first().second,
        options = options,
        onSelect = onStartTab,
    )
    SettingsSwitchRow(
        icon = LenMusIcons.Queue,
        title = tr("Помнить очередь и позицию"),
        supporting = tr("При запуске трек останется на паузе. Если отключить, сохранённая очередь сбросится."),
        checked = appearance.resumeQueue,
        onCheckedChange = onResumeQueue,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryGroup(
    library: LibraryUiState,
    scanning: Boolean,
    onRescan: () -> Unit,
    onRestoreFolders: () -> Unit,
) {
    SettingsValueRow(
        icon = LenMusIcons.Library,
        label = tr("Треков в библиотеке"),
        value = library.tracks.size.toString(),
        supporting = tr("Альбомов: ${library.albums.size} · скрыто треков: ${library.hiddenTracksCount}", "Albums: ${library.albums.size} · hidden songs: ${library.hiddenTracksCount}"),
    )
    SettingsValueRow(
        icon = LenMusIcons.FolderOff,
        label = tr("Скрыто папок"),
        value = library.excludedFolders.size.toString(),
    )
    SettingsActionRow(
        icon = LenMusIcons.Refresh,
        title = if (scanning) tr("Сканируем библиотеку…") else tr("Пересканировать библиотеку"),
        onClick = onRescan,
    )
    if (scanning) {
        LinearWavyProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
            color = LenMusAccent,
            trackColor = LenMusOutlineVariant,
        )
    }
    if (library.excludedFolders.isNotEmpty()) {
        FilledTonalButton(
            onClick = onRestoreFolders,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
                .heightIn(min = 48.dp),
            shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = LenMusSecondaryContainer,
                contentColor = LenMusOnSecondaryContainer,
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = LenMusIcons.FolderOpen,
                contentDescription = null,
                tint = LenMusOnSecondaryContainer,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = tr("Вернуть скрытые папки (${library.excludedFolders.size})", "Restore hidden folders (${library.excludedFolders.size})"),
                style = LenMusType.labelLargeEmphasized,
                color = LenMusOnSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatisticsGroup(onReset: () -> Unit) {
    Text(
        text = tr("Обнулятся счётчики прослушиваний, пропусков и даты последнего запуска. Плейлисты, избранное и теги останутся на месте."),
        style = MaterialTheme.typography.bodyMedium,
        color = LenMusTextSecondary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
    )
    SettingsActionRow(
        icon = LenMusIcons.Delete,
        title = tr("Сбросить статистику"),
        onClick = onReset,
        tint = LenMusDanger,
        iconContainer = LenMusDangerDim,
        iconTint = LenMusOnDangerDim,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AboutGroup() {
    val seatShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(56.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(seatShape)
                    .background(LenMusPrimaryContainer),
            )
            Icon(
                imageVector = LenMusIcons.Waveform,
                contentDescription = null,
                tint = LenMusOnPrimaryContainer,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "LenMus",
                style = LenMusType.titleLargeEmphasized,
                color = LenMusText,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = tr("Версия ${BuildConfig.VERSION_NAME} · офлайн-плеер", "Version ${BuildConfig.VERSION_NAME} · offline player"),
                style = MaterialTheme.typography.bodyMedium,
                color = LenMusTextSecondary,
            )
        }
    }
    InfoRow(
        icon = LenMusIcons.WifiOff,
        title = tr("Локальная музыка"),
        text = tr("Онлайн-поиск отправляет запрос, название трека и исполнителя в LRCLIB или lyrics.ovh. Автопоиск можно отключить.", "Online search sends the query or song and artist names to LRCLIB or lyrics.ovh. Automatic search can be disabled."),
    )
    InfoRow(
        icon = LenMusIcons.Storage,
        title = tr("Форматы"),
        text = tr("Локальная музыка и видео. Экспорт MP3 через Jump3r 1.0.5 (LGPL 2.1+). Теги MP3, FLAC и WAV.", "Local music and video. MP3 export via Jump3r 1.0.5 (LGPL 2.1+). MP3, FLAC and WAV tags."),
    )
    InfoRow(
        icon = LenMusIcons.Lock,
        title = tr("Данные остаются у вас"),
        text = tr("Библиотека, плейлисты и статистика хранятся на устройстве.", "Your library, playlists and statistics are stored on this device."),
    )
    val context = androidx.compose.ui.platform.LocalContext.current
    fun openLink(url: String) {
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
        try {
            context.startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            android.widget.Toast.makeText(context, url, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    SettingsActionRow(LenMusIcons.FolderOpen, "GitHub · exbes/LenMus",
        onClick = { openLink("https://github.com/exbes/LenMus") })
    SettingsActionRow(LenMusIcons.StartTab, "Telegram · @notzem",
        onClick = { openLink("https://t.me/notzem") })
}

// ---- Rows & controls ----

/**
 * Tonal 40dp icon seat shared by every settings row: a [LenMusSecondaryContainer] squircle with
 * the glyph in [LenMusOnSecondaryContainer]. Destructive rows pass [LenMusDangerDim] /
 * [LenMusOnDangerDim] instead.
 */
@Composable
private fun SettingsIconSeat(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    container: Color = LenMusSecondaryContainer,
    tint: Color = LenMusOnSecondaryContainer,
) {
    Box(
        modifier = modifier
            .size(30.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (container == LenMusDangerDim) LenMusDanger else LenMusAccent,
            modifier = Modifier.size(21.dp),
        )
    }
}

/**
 * Single-row dropdown selector: tonal icon seat, row title and a compact tonal value pill with a
 * rotating chevron. Tapping anywhere on the row opens an expressive [DropdownMenu] anchored below
 * it (selected item on an inset [LenMusSecondaryContainer] pill with a check mark). The options,
 * selection logic and callback are identical to the previous field-based selector, without the
 * outlined field or a duplicated floating label.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> SettingsDropdown(
    title: String,
    icon: ImageVector,
    selectedText: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val reducedMotion = rememberLenMusMotionReduced()
    val motion = rememberLenMusMotionSpecs<Color>()
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) {
            snap<Float>()
        } else {
            tween(160, easing = LenMusEasing)
        },
        label = "SettingsDropdownChevron",
    )
    val pillContainer by animateColorAsState(
        targetValue = if (expanded) LenMusSecondaryContainer else Color.Transparent,
        animationSpec = motion.fastEffects,
        label = "SettingsDropdownPillContainer",
    )
    val pillContent by animateColorAsState(
        targetValue = if (expanded) LenMusOnSecondaryContainer else LenMusAccent,
        animationSpec = motion.fastEffects,
        label = "SettingsDropdownPillContent",
    )
    val chevronTint by animateColorAsState(
        targetValue = if (expanded) LenMusOnSecondaryContainer else LenMusTextSecondary,
        animationSpec = motion.fastEffects,
        label = "SettingsDropdownChevronTint",
    )
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(LenMusRadius.lg))
                .clickable(role = Role.DropdownList) { expanded = true }
                .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsIconSeat(icon = icon)
            Spacer(Modifier.width(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = LenMusText,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            Surface(
                shape = CircleShape,
                color = pillContainer,
                contentColor = pillContent,
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedText,
                        style = LenMusType.labelLargeEmphasized,
                        color = pillContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = LenMusIcons.ChevronDown,
                        contentDescription = null,
                        tint = chevronTint,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation),
                    )
                }
            }
        }
        FrostMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(LenMusRadius.xl),
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            options.forEach { (value, text) ->
                val selected = text == selectedText
                DropdownMenuItem(
                    // Material3 1.5 renamed the trailing slot to `trailingContent`; `shape` is the
                    // rounded item container (clips the ripple and highlight).
                    shape = RoundedCornerShape(LenMusRadius.lg),
                    text = {
                        Text(
                            text = text,
                            style = if (selected) {
                                LenMusType.bodyMediumEmphasized
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            color = if (selected) LenMusOnSecondaryContainer else LenMusText,
                        )
                    },
                    trailingContent = if (selected) {
                        {
                            Icon(
                                imageVector = LenMusIcons.Check,
                                contentDescription = tr("Выбрано"),
                                tint = LenMusOnSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                    modifier = Modifier
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .then(
                            if (selected) {
                                Modifier.background(
                                    color = LenMusSecondaryContainer,
                                    shape = RoundedCornerShape(LenMusRadius.lg),
                                )
                            } else {
                                Modifier
                            }
                        ),
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(LenMusRadius.lg))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconSeat(
            icon = icon,
            container = if (enabled) LenMusSecondaryContainer else LenMusSurfaceHigh,
            tint = if (enabled) LenMusOnSecondaryContainer else LenMusTextTertiary,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) LenMusText else LenMusTextTertiary,
            )
            if (supporting != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) LenMusTextSecondary else LenMusTextTertiary,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        FrostSwitch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = LenMusText,
    iconContainer: Color = LenMusSecondaryContainer,
    iconTint: Color = LenMusOnSecondaryContainer,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(LenMusRadius.lg))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconSeat(
            icon = icon,
            container = if (enabled) iconContainer else LenMusSurfaceHigh,
            tint = if (enabled) iconTint else LenMusTextTertiary,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) tint else LenMusTextTertiary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SettingsValueRow(
    icon: ImageVector,
    label: String,
    value: String,
    supporting: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconSeat(icon = icon)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = LenMusText,
            )
            if (supporting != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = LenMusTextSecondary,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Surface(
            shape = CircleShape,
            color = LenMusSurfaceHigh,
            contentColor = LenMusText,
        ) {
            Text(
                text = value,
                style = LenMusType.titleMediumEmphasized,
                color = LenMusText,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    text: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconSeat(icon = icon)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = LenMusType.titleSmallEmphasized,
                color = LenMusText,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = LenMusTextSecondary,
            )
        }
    }
}
