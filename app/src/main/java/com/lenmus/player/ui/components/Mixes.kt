package com.lenmus.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lenmus.player.data.MixKind
import com.lenmus.player.ui.icons.LenMusIcons
import com.lenmus.player.ui.theme.LenMusAccent
import com.lenmus.player.ui.theme.LenMusBgElevated
import com.lenmus.player.ui.theme.LenMusOnPrimaryContainer
import com.lenmus.player.ui.theme.LenMusOnSecondaryContainer
import com.lenmus.player.ui.theme.LenMusPrimaryContainer
import com.lenmus.player.ui.theme.LenMusRadius
import com.lenmus.player.ui.theme.LenMusSecondaryContainer
import com.lenmus.player.ui.theme.LenMusSurfaceHigh
import com.lenmus.player.ui.theme.LenMusText
import com.lenmus.player.ui.theme.LenMusTextSecondary
import com.lenmus.player.ui.theme.LenMusType
import com.lenmus.player.ui.theme.pressMorph

/**
 * Custom LenMus icon for each built-in mix. The same icon is used on [MixCard] and as the
 * collection artwork placeholder.
 */
fun mixIcon(kind: MixKind): ImageVector = when (kind) {
    MixKind.FAVORITES -> LenMusIcons.Favorite
    MixKind.MOST_PLAYED -> LenMusIcons.Equalizer
    MixKind.FORGOTTEN -> LenMusIcons.History
    MixKind.HISTORY -> LenMusIcons.History
    MixKind.LYRICS -> LenMusIcons.Lyrics
    MixKind.RECENTLY_ADDED -> LenMusIcons.MusicNote
}

/**
 * Icon tone paired with the blue-family fill of [MixCard]: [LenMusOnPrimaryContainer] for
 * favourites, [LenMusOnSecondaryContainer] for most played, [LenMusText] for forgotten and
 * [LenMusAccent] for the recently-added music note. Screens that build their own placeholder art
 * from [mixIcon] can tint it with the same colour; every value reads on its own card surface.
 */
@Composable
fun mixColor(kind: MixKind): Color = when (kind) {
    MixKind.FAVORITES -> LenMusOnPrimaryContainer
    MixKind.MOST_PLAYED -> LenMusOnSecondaryContainer
    MixKind.FORGOTTEN -> LenMusText
    MixKind.HISTORY, MixKind.LYRICS, MixKind.RECENTLY_ADDED -> LenMusAccent
}

/**
 * Flat blue-family container paired with [mixColor]: primary container for favourites, secondary
 * container for most played and the neutral [LenMusSurfaceHigh] step for forgotten and recently
 * added. No tertiary, cyan or multi-hue fills remain.
 */
@Composable
private fun mixContainerColor(kind: MixKind): Color = when (kind) {
    MixKind.FAVORITES -> LenMusPrimaryContainer
    MixKind.MOST_PLAYED -> LenMusSecondaryContainer
    MixKind.FORGOTTEN -> LenMusSurfaceHigh
    MixKind.HISTORY, MixKind.LYRICS, MixKind.RECENTLY_ADDED -> LenMusSurfaceHigh
}

/** Title ink on [mixContainerColor]; secondary and neutral cards use [LenMusText]. */
@Composable
private fun mixTitleColor(kind: MixKind): Color = when (kind) {
    MixKind.FAVORITES -> LenMusOnPrimaryContainer
    MixKind.MOST_PLAYED -> LenMusOnSecondaryContainer
    MixKind.FORGOTTEN -> LenMusText
    MixKind.HISTORY, MixKind.LYRICS, MixKind.RECENTLY_ADDED -> LenMusText
}

/**
 * Flat tonal mix card in one blue family: a solid [mixContainerColor] surface with an expressive
 * [MaterialShapes.Cookie9Sided] icon seat in [LenMusBgElevated], the mix icon in [mixColor], the
 * factual track count as secondary text on the right and a two-line wrapping title. No gradients,
 * badges, borders, shadows or fixed height — the card grows with long Russian titles. Pressing
 * morphs the corners through [pressMorph] (honours reduced motion).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MixCard(
    kind: MixKind,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = mixContainerColor(kind)
    val titleColor = mixTitleColor(kind)
    val iconColor = mixColor(kind)
    val neutral = kind == MixKind.FORGOTTEN || kind == MixKind.RECENTLY_ADDED
    val countColor = if (neutral) LenMusTextSecondary else titleColor
    val interaction = remember { MutableInteractionSource() }
    val seatShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(LenMusRadius.lgIncreased),
        color = containerColor,
        contentColor = titleColor,
        interactionSource = interaction,
        modifier = modifier.pressMorph(
            interactionSource = interaction,
            restCorner = LenMusRadius.lgIncreased,
            pressedCorner = LenMusRadius.md,
            pressedScale = 0.97f,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 104.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(seatShape)
                        .background(LenMusBgElevated),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = mixIcon(kind),
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatCount(count),
                    style = MaterialTheme.typography.labelMedium,
                    color = countColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = kind.title,
                style = LenMusType.titleMediumEmphasized,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
