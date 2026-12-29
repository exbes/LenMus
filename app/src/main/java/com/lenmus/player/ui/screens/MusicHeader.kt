package com.lenmus.player.ui.screens

import com.lenmus.player.tr

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.*

@Composable
internal fun MusicHeader(
    title: String,
    subtitle: String,
    onOpenSearch: () -> Unit,
    extraAction: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = LenMusType.headlineLargeEmphasized, color = LenMusText)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LenMusTextSecondary)
        }
        if (extraAction != null) {
            extraAction()
            Spacer(Modifier.width(6.dp))
        }
        HeaderIconButton(LenMusIcons.Search, tr("Поиск"), onOpenSearch)
    }
}

@Composable
internal fun HeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalIconButton(
        onClick = onClick,
        shape = CircleShape,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = LenMusSecondaryContainer,
            contentColor = LenMusOnSecondaryContainer,
        ),
        modifier = modifier.size(48.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = LenMusOnSecondaryContainer,
            modifier = Modifier.size(24.dp),
        )
    }
}

