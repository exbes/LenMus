package com.lenmus.player.ui.screens

import com.lenmus.player.tr

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lenmus.player.ui.theme.frostPage
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lenmus.player.data.SmartField
import com.lenmus.player.data.SmartOp
import com.lenmus.player.data.SmartSort
import com.lenmus.player.data.db.SmartPlaylist
import com.lenmus.player.data.db.SmartPlaylistWithRules
import com.lenmus.player.data.db.SmartRule
import com.lenmus.player.data.defaultOperator
import com.lenmus.player.data.fieldEnum
import com.lenmus.player.data.needsValue
import com.lenmus.player.data.opEnum
import com.lenmus.player.ui.LenMusViewModel
import com.lenmus.player.ui.components.AccentButton
import com.lenmus.player.ui.components.BackTopBar
import com.lenmus.player.ui.components.DropdownField
import com.lenmus.player.ui.components.EmptyState
import com.lenmus.player.ui.components.LenMusTextField
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusEasing
import com.lenmus.player.ui.theme.LenMusDanger
import com.lenmus.player.ui.theme.LenMusDangerDim
import com.lenmus.player.ui.theme.LenMusOnDangerDim
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusSurface
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.pressMorph
import com.lenmus.player.ui.theme.pressScale
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced
import com.lenmus.player.ui.theme.revealOnEnter
import kotlinx.coroutines.delay

private data class EditableRule(
    val key: Long,
    val field: SmartField,
    val op: SmartOp,
    val value: String,
)

private var ruleKeyCounter = 0L
private fun nextRuleKey(): Long {
    ruleKeyCounter += 1L
    return ruleKeyCounter
}

@Composable
fun SmartPlaylistEditorScreen(
    viewModel: LenMusViewModel,
    playlistId: Long,
    existing: SmartPlaylistWithRules?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    if (playlistId > 0L && existing == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .frostPage()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            BackTopBar(title = tr("Умная подборка"), onBack = onBack)
            EmptyState(
                icon = LenMusIcons.Sparkle,
                title = tr("Подборка не найдена"),
                message = tr("Возможно, она была удалена. Вернитесь к списку подборок и попробуйте снова."),
                actionText = tr("Назад"),
                onAction = onBack,
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 72.dp),
            )
        }
        return
    }
    SmartPlaylistEditorContent(
        viewModel = viewModel,
        existing = existing,
        onBack = onBack,
        onSaved = onSaved,
    )
}

@Composable
private fun SmartPlaylistEditorContent(
    viewModel: LenMusViewModel,
    existing: SmartPlaylistWithRules?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val original = existing?.playlist
    var name by remember { mutableStateOf(original?.name.orEmpty()) }
    var matchAll by remember { mutableStateOf(original?.matchAll ?: true) }
    var sortKey by remember { mutableStateOf(original?.sortBy ?: SmartSort.TITLE.key) }
    var limit by remember { mutableStateOf(original?.limit ?: 0) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(saving) {
        if (saving) {
            // The editor is popped on success; if saving failed, allow another attempt.
            delay(2_500L)
            saving = false
        }
    }
    val rules = remember {
        mutableStateListOf<EditableRule>().apply {
            val source = existing?.rules?.sortedBy { it.position }.orEmpty()
            if (source.isEmpty()) {
                add(EditableRule(nextRuleKey(), SmartField.GENRE, SmartOp.CONTAINS, ""))
            } else {
                source.forEach { rule ->
                    val field = rule.fieldEnum ?: SmartField.GENRE
                    val op = rule.opEnum?.takeIf { it in field.operators } ?: field.defaultOperator()
                    add(EditableRule(nextRuleKey(), field, op, rule.value))
                }
            }
        }
    }

    fun updateRule(key: Long, transform: (EditableRule) -> EditableRule) {
        val index = rules.indexOfFirst { it.key == key }
        if (index >= 0) rules[index] = transform(rules[index])
    }

    fun save() {
        if (saving) return
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            error = tr("Введите название подборки")
            return
        }
        if (rules.isEmpty()) {
            error = tr("Добавьте хотя бы одно условие")
            return
        }
        val invalid = rules.firstOrNull { rule ->
            rule.op.needsValue && (rule.value.isBlank() ||
                ((rule.field.isNumeric || rule.op == SmartOp.WITHIN_DAYS || rule.op == SmartOp.MORE_THAN_DAYS_AGO) &&
                    rule.value.toLongOrNull() == null))
        }
        if (invalid != null) {
            error = if (invalid.value.isBlank()) {
                tr("Заполните значение у каждого условия")
            } else {
                tr("В числовых условиях должно быть число")
            }
            return
        }
        error = null
        val playlist = (original ?: SmartPlaylist(name = cleanName)).copy(
            name = cleanName,
            matchAll = matchAll,
            sortBy = sortKey,
            limit = limit,
        )
        val dbRules = rules.mapIndexed { index, rule ->
            SmartRule(
                playlistId = original?.id ?: 0L,
                field = rule.field.name,
                op = rule.op.name,
                value = rule.value.trim(),
                position = index,
            )
        }
        saving = true
        viewModel.saveSmartPlaylist(playlist, dbRules) { onSaved() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostPage()
            .statusBarsPadding(),
    ) {
        BackTopBar(
            title = if (original == null) tr("Новая подборка") else tr("Умная подборка"),
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LenMusTextField(
                value = name,
                onValueChange = { name = it; error = null },
                label = tr("Название"),
                placeholder = tr("Например, «Русский рок 2000-х»"),
                modifier = Modifier.fillMaxWidth(),
            )

            SectionHeading(tr("Когда трек подходит"))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LenMusRadius.xl),
                color = LenMusBgElevated,
                contentColor = LenMusText,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape,
                        color = LenMusSurface,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp)
                                .selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            MatchOption(
                                text = tr("Все условия"),
                                selected = matchAll,
                                onClick = { matchAll = true },
                                modifier = Modifier.weight(1f),
                            )
                            MatchOption(
                                text = tr("Любое условие"),
                                selected = !matchAll,
                                onClick = { matchAll = false },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (matchAll) {
                            tr("Трек попадёт в подборку, если выполнены все условия.")
                        } else {
                            tr("Трек попадёт в подборку, если выполнено хотя бы одно условие.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LenMusTextSecondary,
                    )
                }
            }

            SectionHeading(tr("Правила"))
            rules.forEachIndexed { index, rule ->
                key(rule.key) {
                    RuleCard(
                        index = index,
                        rule = rule,
                        onFieldChange = { newField ->
                            updateRule(rule.key) {
                                it.copy(field = newField, op = newField.defaultOperator(), value = "")
                            }
                            error = null
                        },
                        onOpChange = { newOp ->
                            updateRule(rule.key) {
                                it.copy(op = newOp, value = if (newOp.needsValue) it.value else "")
                            }
                            error = null
                        },
                        onValueChange = { newValue ->
                            updateRule(rule.key) { it.copy(value = newValue) }
                            error = null
                        },
                        onRemove = {
                            rules.removeAll { it.key == rule.key }
                            error = null
                        },
                    )
                }
            }

            AddRuleButton(
                text = tr("Добавить условие"),
                onClick = {
                    rules.add(EditableRule(nextRuleKey(), SmartField.GENRE, SmartOp.CONTAINS, ""))
                    error = null
                },
                modifier = Modifier.fillMaxWidth(),
            )

            SectionHeading(tr("Сортировка"))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LenMusRadius.xl),
                color = LenMusBgElevated,
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    DropdownField(
                        label = tr("Сортировать по"),
                        selectedText = SmartSort.fromKey(sortKey).label,
                        options = SmartSort.entries.map { it.key to it.label },
                        onSelect = { sortKey = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            SectionHeading(tr("Ограничение"))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LenMusRadius.xl),
                color = LenMusBgElevated,
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    DropdownField(
                        label = tr("Сколько треков"),
                        selectedText = limitLabel(limit),
                        options = listOf(
                            0 to tr("Без ограничения"),
                            25 to tr("25 треков"),
                            50 to tr("50 треков"),
                            100 to tr("100 треков"),
                            200 to tr("200 треков"),
                        ),
                        onSelect = { limit = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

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
                        text = tr("Подборка пересчитывается автоматически при изменении библиотеки и статистики прослушиваний."),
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
                text = if (saving) tr("Сохранение…") else tr("Сохранить подборку"),
                onClick = { save() },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SectionHeading(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = LenMusType.titleLargeEmphasized,
        color = LenMusText,
        modifier = modifier.padding(top = 6.dp),
    )
}

/**
 * Pill segment of the "Когда трек подходит" control. The selected segment sits on
 * [LenMusSecondaryContainer] with [LenMusOnSecondaryContainer] text; unselected segments share
 * the [LenMusSurface] track. Colours animate with the theme effects spring and
 * [Modifier.pressMorph] gives the expressive corner morph on press.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MatchOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    val motionScheme = MaterialTheme.motionScheme
    val containerColor by animateColorAsState(
        targetValue = if (selected) LenMusSecondaryContainer else LenMusSurface,
        animationSpec = if (reducedMotion) snap<Color>() else motionScheme.fastEffectsSpec<Color>(),
        label = "matchOptionContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) LenMusOnSecondaryContainer else LenMusTextSecondary,
        animationSpec = if (reducedMotion) snap<Color>() else motionScheme.fastEffectsSpec<Color>(),
        label = "matchOptionContent",
    )
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .pressMorph(
                interactionSource = interaction,
                restCorner = LenMusRadius.xl,
                pressedCorner = LenMusRadius.lg,
                pressedScale = 0.97f,
            )
            .clip(CircleShape)
            .background(containerColor)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Tonal add-rule pill with [LenMusIcons.Add]; matches the tonal actions on the playlists tab. */
@Composable
private fun AddRuleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = LenMusSecondaryContainer,
        contentColor = LenMusOnSecondaryContainer,
        interactionSource = interaction,
        modifier = modifier
            .heightIn(min = 52.dp)
            .pressScale(interactionSource = interaction, pressedScale = 0.97f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = LenMusIcons.Add,
                contentDescription = null,
                tint = LenMusOnSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = LenMusType.labelLargeEmphasized,
                color = LenMusOnSecondaryContainer,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RuleCard(
    index: Int,
    rule: EditableRule,
    onFieldChange: (SmartField) -> Unit,
    onOpChange: (SmartOp) -> Unit,
    onValueChange: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val reducedMotion = rememberLenMusMotionReduced()
    Surface(
        modifier = Modifier.revealOnEnter().fillMaxWidth(),
        shape = RoundedCornerShape(LenMusRadius.xl),
        color = LenMusBgElevated,
        contentColor = LenMusText,
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 14.dp)) {
            Row(
                modifier = Modifier.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = LenMusSecondaryContainer,
                    contentColor = LenMusOnSecondaryContainer,
                ) {
                    Text(
                        text = tr("Условие ${index + 1}", "Rule ${index + 1}"),
                        style = MaterialTheme.typography.labelLarge,
                        color = LenMusOnSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = LenMusIcons.Delete,
                        contentDescription = tr("Удалить условие"),
                        tint = LenMusDanger,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DropdownField(
                    label = tr("Поле"),
                    selectedText = rule.field.label,
                    options = SmartField.entries.map { it to it.label },
                    onSelect = onFieldChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DropdownField(
                    label = tr("Условие"),
                    selectedText = rule.op.label,
                    options = rule.field.operators.map { it to it.label },
                    onSelect = onOpChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                AnimatedVisibility(
                    visible = rule.op.needsValue,
                    enter = if (reducedMotion) {
                        fadeIn(tween(120, easing = LenMusEasing))
                    } else {
                        expandVertically(tween(180, easing = LenMusEasing)) +
                            fadeIn(tween(140, easing = LenMusEasing))
                    },
                    exit = if (reducedMotion) {
                        fadeOut(tween(80, easing = LenMusEasing))
                    } else {
                        shrinkVertically(tween(160, easing = LenMusEasing)) +
                            fadeOut(tween(100, easing = LenMusEasing))
                    },
                ) {
                    val numeric = rule.field.isNumeric || rule.op == SmartOp.WITHIN_DAYS || rule.op == SmartOp.MORE_THAN_DAYS_AGO
                    LenMusTextField(
                        value = rule.value,
                        onValueChange = { value ->
                            onValueChange(if (numeric) value.filter(Char::isDigit).take(9) else value)
                        },
                        label = tr("Значение"),
                        placeholder = rule.field.valueHint.ifBlank { tr("Значение") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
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

private fun limitLabel(limit: Int): String = when (limit) {
    0 -> tr("Без ограничения")
    else -> tr("$limit треков", "$limit songs")
}
