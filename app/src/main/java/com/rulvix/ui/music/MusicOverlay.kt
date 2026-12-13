package com.rulvix.ui.music

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rulvix.music.MusicPlayer
import com.rulvix.ui.longpress.frostedGlassSurface
import com.rulvix.ui.navigation.LocalNavbarHazeState

/**
 * Floating liquid-glass mini player (spinning CD) above the nav bar, plus the full-screen player.
 * Place it inside the app's root Box, after the nav bar.
 */
@Composable
fun MusicOverlayHost(showMini: Boolean, navbarShown: Boolean) {
    val ui by MusicPlayer.ui.collectAsState()
    var expanded by remember { mutableStateOf(false) }
    val hasTrack = ui.track != null
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BackHandler(enabled = expanded && hasTrack) { expanded = false }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = hasTrack && showMini && !expanded,
            enter = slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(160)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navInset + if (navbarShown) 88.dp else 12.dp)
        ) {
            MiniPlayer(onOpen = { expanded = true })
        }
        AnimatedVisibility(
            visible = expanded && hasTrack,
            enter = slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(320, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(200))
        ) {
            NowPlayingScreen(onClose = { expanded = false })
        }
    }
}

@Composable
private fun MiniPlayer(onOpen: () -> Unit) {
    val ui by MusicPlayer.ui.collectAsState()
    val track = ui.track ?: return
    val shape = RoundedCornerShape(32.dp)
    Row(
        Modifier
            .padding(horizontal = 14.dp)
            .fillMaxWidth()
            .height(64.dp)
            .frostedGlassSurface(shape = shape, hazeState = LocalNavbarHazeState.current)
            .border(0.7.dp, Color.White.copy(alpha = 0.18f), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onOpen
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SpinningCd(url = track.thumb, playing = ui.isPlaying, size = 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(44.dp).tapScale(0.85f) { MusicPlayer.toggle() }, contentAlignment = Alignment.Center) {
            Icon(
                if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null,
                tint = Color.White, modifier = Modifier.size(30.dp)
            )
        }
        Box(Modifier.size(44.dp).tapScale(0.85f) { MusicPlayer.next() }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(30.dp))
        }
    }
}
