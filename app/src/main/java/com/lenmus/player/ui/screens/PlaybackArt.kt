package com.lenmus.player.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lenmus.player.data.PlayerArt
import com.lenmus.player.playback.AudioLevels
import com.lenmus.player.ui.components.Artwork
import com.lenmus.player.ui.theme.*

@Composable
internal fun PlaybackArt(art: PlayerArt, uri: String?, playing: Boolean, seed: Int) {
    val reduced = rememberLenMusMotionReduced()
    val motion = !reduced
    val accent = LenMusAccent
    Box(Modifier.fillMaxSize()) {
        Artwork(uri, Modifier.fillMaxSize(), seed = seed, corner = LenMusRadius.xl, iconSize = 64.dp)
        AnimatedVisibility(
            visible = art == PlayerArt.WAVEFORM,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (reduced) EnterTransition.None else fadeIn(tween(180, easing = LenMusEasing)),
            exit = if (reduced) ExitTransition.None else fadeOut(tween(140, easing = LenMusEasing)),
        ) {
            val values = if (motion && playing) AudioLevels.waveform.collectAsStateWithLifecycle().value else null
            val ink = if (LenMusIsDark) accent else LenMusText
            Canvas(Modifier.fillMaxWidth(.7f).padding(bottom = 20.dp).height(54.dp)
                .background(LenMusBg.copy(alpha = .9f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 7.dp)) {
                val spacing = size.width / 36f
                repeat(36) { i ->
                    val half = (values?.get(i) ?: 0f) * size.height * .45f + 1f
                    val x = (i + .5f) * spacing
                    drawLine(ink, Offset(x, center.y - half), Offset(x, center.y + half),
                        strokeWidth = spacing * .52f, cap = StrokeCap.Round)
                }
            }
        }
    }
}
