package com.lenmus.player.ui.components

import com.lenmus.player.tr

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.lenmus.player.data.AppCoverStyle
import com.lenmus.player.data.AppListDensity
import com.lenmus.player.data.db.Track
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusOnAccent
import com.lenmus.player.ui.theme.LenMusOnPrimaryContainer
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusSurfaceHigh
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusTextTertiary
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.LocalLenMusCoverStyle
import com.lenmus.player.ui.theme.LocalLenMusListDensity
import com.lenmus.player.ui.theme.pressMorph
import com.lenmus.player.ui.theme.revealOnEnter

// ---------------------------------------------------------------------------------------------
// Artwork
// ---------------------------------------------------------------------------------------------

/**
 * Square-ish cover art. When the URI is missing (or while loading / on error) it shows an
 * expressive tonal placeholder: a [LenMusSurfaceHigh] tile with a soft MaterialShapes cookie seat
 * in [LenMusPrimaryContainer] holding a centred music note in [LenMusOnPrimaryContainer].
 *
 * The clip shape follows [LocalLenMusCoverStyle]:
 * - [AppCoverStyle.ROUNDED] (default) — the per-call [corner] radius;
 * - [AppCoverStyle.SOFT] — a generously rounded squircle (34% corner radius);
 * - [AppCoverStyle.CIRCLE] — a circle.
 */
@Composable
fun Artwork(
    artworkUri: String?,
    modifier: Modifier = Modifier,
    corner: Dp = LenMusRadius.lg,
    iconSize: Dp = 24.dp,
    contentDescription: String? = null,
    seed: Int = artworkUri.hashCode(),
) {
    val shape = artworkShape(corner)
    Box(
        modifier = modifier
            .clip(shape)
            .background(LenMusSurfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (artworkUri.isNullOrBlank()) {
            ArtworkFallback()
        } else {
            SubcomposeAsyncImage(
                model = artworkUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                loading = { ArtworkFallback() },
                error = { ArtworkFallback() },
            )
        }
    }
}

@Composable
fun Artwork(
    track: Track,
    modifier: Modifier = Modifier,
    corner: Dp = LenMusRadius.lg,
    iconSize: Dp = 24.dp,
) {
    Artwork(
        artworkUri = track.artworkUri, seed = track.id.hashCode(),
        modifier = modifier,
        corner = corner,
        iconSize = iconSize,
        contentDescription = null,
    )
}

/** Corner radius of cover art in [AppCoverStyle.SOFT] mode, as a percentage of the shorter side. */
private const val SoftCoverCornerPercent = 34

/** Resolves the cover-art clip shape from the active [LocalLenMusCoverStyle]. */
@Composable
private fun artworkShape(corner: Dp): Shape {
    val coverStyle = LocalLenMusCoverStyle.current
    return remember(coverStyle, corner) {
        when (coverStyle) {
            AppCoverStyle.ROUNDED -> RoundedCornerShape(corner)
            AppCoverStyle.SOFT -> RoundedCornerShape(percent = SoftCoverCornerPercent)
            AppCoverStyle.CIRCLE -> CircleShape
        }
    }
}

@Composable
private fun ArtworkFallback() {
    val dark = com.lenmus.player.ui.theme.LenMusIsDark
    val background = androidx.compose.ui.graphics.Color(if (dark) 0xFF1B1B1B else 0xFFEDEDED)
    val note = androidx.compose.ui.graphics.Color(if (dark) 0xFF666666 else 0xFF999999)
    Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.Center) {
        Icon(
            painter = androidx.compose.ui.res.painterResource(com.lenmus.player.R.drawable.ic_empty_cover),
            contentDescription = null,
            tint = note,
            modifier = Modifier.fillMaxSize(.49f),
        )
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

fun formatListeningTime(ms: Long): String {
    val totalMinutes = ms / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    if (com.lenmus.player.Language.english) return "${hours}h ${minutes}m"
    return if (hours > 0L) "$hours ч $minutes мин" else "$minutes мин"
}

fun formatCount(count: Int): String {
    if (com.lenmus.player.Language.english) return if (count == 1) "1 song" else "$count songs"
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> "$count треков"
        mod10 == 1 -> "$count трек"
        mod10 in 2..4 -> "$count трека"
        else -> "$count треков"
    }
}

// ---------------------------------------------------------------------------------------------
// Top bar
// ---------------------------------------------------------------------------------------------

/**
 * Flat detail-screen top bar: a 48dp back icon button, a single-line emphasized [title] and
 * trailing [actions]. No container, border or shadow — the bar sits directly on the page.
 */
@Composable
fun BackTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = LenMusIcons.Back,
                contentDescription = tr("Назад"),
                tint = LenMusText,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = title,
            style = LenMusType.titleLargeEmphasized,
            color = LenMusText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp, end = 8.dp),
        )
        actions()
    }
}

// ---------------------------------------------------------------------------------------------
// Section title
// ---------------------------------------------------------------------------------------------

/**
 * Sentence-case section header in [LenMusType.titleLargeEmphasized]. An optional [actionText]
 * renders as a plain trailing text button in [LenMusAccent] with a 48dp minimum touch target.
 *
 * [eyebrow] is kept only for source compatibility and is intentionally ignored: the redesign
 * has no uppercase kickers.
 */
@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    eyebrow: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = LenMusType.titleLargeEmphasized,
            color = LenMusText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (actionText != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = actionText,
                    style = LenMusType.labelLargeEmphasized,
                    color = if (com.lenmus.player.ui.theme.LenMusIsDark) LenMusAccent else MaterialTheme.colorScheme.onPrimaryFixedVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Empty state
// ---------------------------------------------------------------------------------------------

/**
 * Expressive empty / error state: a softly tilted [MaterialShapes.Cookie9Sided] seat in
 * [LenMusPrimaryContainer] holding the caller's icon in [LenMusOnPrimaryContainer], an emphasized
 * title, a short supporting message and an optional accent pill action.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryContent: (@Composable () -> Unit)? = null,
) {
    val seatShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .revealOnEnter()
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(104.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(seatShape)
                    .background(LenMusPrimaryContainer),
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LenMusOnPrimaryContainer,
                modifier = Modifier.size(40.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            style = LenMusType.titleLargeEmphasized,
            color = LenMusText,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = LenMusTextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp),
        )
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(24.dp))
            AccentButton(text = actionText, onClick = onAction)
        }
        if (secondaryContent != null) {
            Spacer(Modifier.height(12.dp))
            secondaryContent()
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Primary button
// ---------------------------------------------------------------------------------------------

/**
 * The one filled action per screen: a Material 3 pill [Button] (52dp minimum height) in
 * [LenMusAccent] with [LenMusOnAccent] content. Disabled state falls back to
 * [LenMusSurfaceHigh] / [LenMusTextTertiary]. Pressing morphs the pill into a tighter rounded
 * shape via [pressMorph] (honours reduced motion).
 */
@Composable
fun AccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = LenMusAccent,
            contentColor = LenMusOnAccent,
            disabledContainerColor = LenMusSurfaceHigh,
            disabledContentColor = LenMusTextTertiary,
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        interactionSource = interaction,
        modifier = modifier
            .heightIn(min = 52.dp)
            .pressMorph(
                interactionSource = interaction,
                restCorner = 26.dp,
                pressedCorner = 14.dp,
                pressedScale = 0.97f,
                enabled = enabled,
            ),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LocalContentColor.current,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = LenMusType.labelLargeEmphasized,
            textAlign = TextAlign.Center,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Track row
// ---------------------------------------------------------------------------------------------

/**
 * List row for a track. The current track sits on a flat [LenMusSecondaryContainer] fill with
 * [LenMusOnSecondaryContainer] text, an emphasized title and an equalizer indicator; other rows
 * sit directly on the page. Favourites carry a filled [LenMusAccent] heart; no dividers are used.
 * Pressing a row softly shrinks it and morphs its corners through [pressMorph].
 *
 * Density follows [LocalLenMusListDensity]:
 * - [AppListDensity.STANDARD] (default) — 48dp artwork, 56dp minimum row height.
 * - [AppListDensity.COMPACT] — 42dp artwork, tighter padding, 48dp minimum row height and 48dp
 *   menu target.
 */
@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
    showAlbum: Boolean = true,
    songStyle: Boolean = false,
    hasLyrics: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
) {
    val compact = LocalLenMusListDensity.current == AppListDensity.COMPACT
    val rowShape = RoundedCornerShape(LenMusRadius.lg)
    val interaction = remember { MutableInteractionSource() }
    val outerVertical = if (compact) 1.dp else 2.dp
    val innerVertical = if (compact) 3.dp else 4.dp
    val artSize = if (compact) 44.dp else if (songStyle) 64.dp else 48.dp
    val titleStyle = when {
        songStyle && !compact -> LenMusType.titleMediumEmphasized
        compact && isCurrent -> LenMusType.titleSmallEmphasized
        compact -> MaterialTheme.typography.titleSmall
        isCurrent -> LenMusType.titleMediumEmphasized
        else -> MaterialTheme.typography.titleMedium
    }
    val subtitleStyle = if (compact) {
        MaterialTheme.typography.bodySmall
    } else {
        MaterialTheme.typography.bodyMedium
    }
    val titleColor = if (isCurrent && songStyle) {
        if (com.lenmus.player.ui.theme.LenMusIsDark) LenMusAccent else MaterialTheme.colorScheme.onPrimaryFixedVariant
    } else if (isCurrent) LenMusOnSecondaryContainer else LenMusText
    val subtitleColor = if (isCurrent && !songStyle) LenMusOnSecondaryContainer else LenMusTextSecondary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = outerVertical)
            .pressMorph(
                interactionSource = interaction,
                restCorner = LenMusRadius.lg,
                pressedCorner = LenMusRadius.md,
                pressedScale = 0.98f,
            )
            .clip(rowShape)
            .then(if (isCurrent && !songStyle) Modifier.background(LenMusSecondaryContainer) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .heightIn(min = if (compact) 48.dp else 56.dp)
            .padding(start = 8.dp, end = 4.dp, top = innerVertical, bottom = innerVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(
            artworkUri = track.artworkUri, seed = track.id.hashCode(),
            modifier = Modifier.size(artSize),
            corner = LenMusRadius.md,
            iconSize = if (compact) 18.dp else 20.dp,
        )
        Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = titleStyle,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onToggleFavorite != null && isCurrent) {
                    Icon(if (isPlaying) LenMusIcons.Equalizer else LenMusIcons.Pause,
                        if (isPlaying) tr("Играет") else tr("На паузе"),
                        modifier = Modifier.size(16.dp), tint = subtitleColor)
                    Spacer(Modifier.width(4.dp))
                }
                if (hasLyrics) {
                    Icon(LenMusIcons.Lyrics, tr("Текст песни"), Modifier.size(14.dp), tint = subtitleColor)
                    Spacer(Modifier.width(4.dp))
                }
                if (track.favorite && onToggleFavorite == null) {
                    Icon(
                        imageVector = LenMusIcons.Favorite,
                        contentDescription = tr("В избранном"),
                        tint = if (isCurrent) LenMusOnSecondaryContainer else LenMusAccent,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = if (songStyle) track.artist?.takeIf { it.isNotBlank() } ?: track.folderPath.substringAfterLast('/').ifBlank { track.displayArtist } else if (showAlbum) "${track.displayArtist} · ${track.displayAlbum}" else track.displayArtist,
                    style = subtitleStyle,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (onToggleFavorite != null) {
            androidx.compose.material3.IconToggleButton(
                checked = track.favorite,
                onCheckedChange = { onToggleFavorite() },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    if (track.favorite) LenMusIcons.Favorite else LenMusIcons.FavoriteBorder,
                    contentDescription = if (track.favorite) tr("Убрать из любимых") else tr("В любимые"),
                    tint = if (track.favorite) LenMusAccent else subtitleColor,
                )
            }
        } else if (isCurrent) {
            Icon(
                imageVector = LenMusIcons.Equalizer,
                contentDescription = if (isPlaying) tr("Играет") else tr("На паузе"),
                tint = titleColor,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(16.dp),
            )
        } else if (!songStyle) {
            Text(
                text = formatDuration(track.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = LenMusTextTertiary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        IconButton(
            onClick = onMenu,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = LenMusIcons.More,
                contentDescription = tr("Действия с треком"),
                tint = if (isCurrent) LenMusOnSecondaryContainer else LenMusTextSecondary,
                modifier = Modifier.size(if (compact) 20.dp else 24.dp),
            )
        }
    }
}
