package com.lenmus.player.ui.screens

import com.lenmus.player.tr

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lenmus.player.ui.theme.frostPage
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lenmus.player.ui.components.AccentButton
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusBg
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusEasing
import com.lenmus.player.ui.theme.LenMusDangerDim
import com.lenmus.player.ui.theme.LenMusOnDangerDim
import com.lenmus.player.ui.theme.LenMusOnPrimaryContainer
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.rememberLenMusMotionReduced
import com.lenmus.player.ui.theme.revealOnEnter

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PermissionScreen(
    denied: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val heroShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    val reducedMotion = rememberLenMusMotionReduced()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .revealOnEnter()
            .frostPage()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 32.dp, bottom = 24.dp),
    ) {
        // Expressive onboarding hero: a tilted cookie seat in the primary container holding the
        // waveform glyph, with a small tonal lock badge that hints "local only".
        Box(
            modifier = Modifier.size(120.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(heroShape)
                    .background(LenMusPrimaryContainer),
            )
            Icon(
                imageVector = LenMusIcons.Waveform,
                contentDescription = null,
                tint = LenMusOnPrimaryContainer,
                modifier = Modifier.size(48.dp),
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(LenMusSecondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = LenMusIcons.Lock,
                    contentDescription = null,
                    tint = LenMusOnSecondaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Text(
            text = tr("Доступ к музыке"),
            style = LenMusType.headlineLargeEmphasized,
            color = LenMusText,
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = tr("Разрешите LenMus найти треки на телефоне. Их можно будет слушать без рекламы и интернета.", "Let LenMus find your music to play it offline and ad-free."),
            style = MaterialTheme.typography.bodyLarge,
            color = LenMusTextSecondary,
        )

        Spacer(Modifier.height(28.dp))

        // Grouped tonal card with three feature rows, each led by a soft cookie icon seat.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(LenMusRadius.xl),
            color = LenMusBgElevated,
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FeatureRow(
                    icon = LenMusIcons.Library,
                    title = tr("Локальная библиотека"),
                    description = tr("Папки, теги и редактор метаданных — всё из памяти устройства"),
                    seatShape = heroShape,
                )
                FeatureRow(
                    icon = LenMusIcons.WifiOff,
                    title = tr("Работает без интернета"),
                    description = tr("Музыка и история прослушиваний остаются на телефоне"),
                    seatShape = heroShape,
                )
                FeatureRow(
                    icon = LenMusIcons.Storage,
                    title = tr("MP3, FLAC и WAV"),
                    description = tr("Тексты песен — встроенные, из файлов и интернета"),
                    seatShape = heroShape,
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        AnimatedVisibility(
            visible = denied,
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
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                shape = RoundedCornerShape(LenMusRadius.xl),
                color = LenMusDangerDim,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = LenMusIcons.Info,
                        contentDescription = null,
                        tint = LenMusOnDangerDim,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = tr("Доступ не выдан. Откройте настройки приложения и разрешите доступ к музыке и аудиофайлам.", "Open system settings and allow access to music and audio."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LenMusOnDangerDim,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        AccentButton(
            text = if (denied) tr("Открыть настройки") else tr("Разрешить доступ"),
            onClick = if (denied) onOpenSettings else onRequest,
            icon = if (denied) LenMusIcons.Settings else LenMusIcons.MusicNote,
            modifier = Modifier.fillMaxWidth(),
        )

    }
}

@Composable
private fun FeatureRow(
    icon: ImageVector,
    title: String,
    description: String,
    seatShape: Shape,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(seatShape)
                .background(LenMusSecondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LenMusOnSecondaryContainer,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = LenMusType.titleMediumEmphasized,
                color = LenMusText,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = LenMusTextSecondary,
            )
        }
    }
}
