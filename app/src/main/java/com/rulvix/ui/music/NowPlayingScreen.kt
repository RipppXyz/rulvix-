package com.rulvix.ui.music

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.rulvix.music.LyricLine
import com.rulvix.music.LyricsRepository
import com.rulvix.music.MusicPlayer
import com.rulvix.music.MusicTrack
import com.rulvix.music.sizedThumb

private enum class NpMode { COVER, LYRICS, QUEUE }

private data class LyricsUi(
    val loading: Boolean = true,
    val lines: List<LyricLine> = emptyList(),
    val synced: Boolean = true,
    val translations: List<String>? = null
)

private val Dim = Color.White.copy(alpha = 0.38f)

private fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun NowPlayingScreen(onClose: () -> Unit) {
    val ui by MusicPlayer.ui.collectAsState()
    val track = ui.track ?: return
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf(NpMode.COVER) }
    var showTranslation by remember { mutableStateOf(true) }
    val lyrics by rememberLyrics(track)
    val posState = MusicPlayer.position.collectAsState()

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        // Cover-based backdrop: tiny thumbnail scaled up = soft blur without a blur shader.
        AsyncImage(
            model = sizedThumb(track.thumb, 48),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(0.30f), Color.Black.copy(0.62f), Color.Black.copy(0.88f))
                    )
                )
        )

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            // drag handle (swipe down to close)
            var dragged by remember { mutableStateOf(0f) }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = { if (dragged > 90f) onClose(); dragged = 0f },
                            onDragCancel = { dragged = 0f }
                        ) { _, dy -> dragged += dy }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .width(40.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.45f))
                )
            }

            if (mode == NpMode.COVER) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    BoxWithConstraints(contentAlignment = Alignment.Center) {
                        val side = if (maxWidth < maxHeight) maxWidth else maxHeight
                        val scale by animateFloatAsState(
                            targetValue = if (ui.isPlaying) 1f else 0.84f,
                            animationSpec = spring(dampingRatio = 0.62f, stiffness = 260f),
                            label = "coverScale"
                        )
                        AsyncImage(
                            model = track.thumb,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(side)
                                .graphicsLayer { scaleX = scale; scaleY = scale }
                                .shadow(28.dp * scale, RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF222222))
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                TitleRow(track)
                Spacer(Modifier.height(4.dp))
                val activeIdx by remember(lyrics.lines) {
                    derivedStateOf { lyrics.lines.indexOfLast { it.startMs <= posState.value } }
                }
                Text(
                    text = if (lyrics.synced) lyrics.lines.getOrNull(activeIdx)?.text.orEmpty() else "",
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.height(20.dp)
                )
            } else {
                CompactHeader(track)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Crossfade(targetState = mode, label = "npMode") { m ->
                        when (m) {
                            NpMode.LYRICS -> LyricsPane(
                                data = lyrics,
                                showTranslation = showTranslation,
                                pos = posState,
                                modifier = Modifier.fillMaxSize()
                            )
                            NpMode.QUEUE -> QueuePane(ui.queue, ui.index, Modifier.fillMaxSize())
                            else -> {}
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            ProgressBlock(posState)
            Spacer(Modifier.height(6.dp))
            TransportRow(ui.isPlaying, ui.isBuffering, ui.shuffle, ui.repeat)
            if (mode == NpMode.COVER) {
                Spacer(Modifier.height(10.dp))
                VolumeRow(ctx)
            }
            Spacer(Modifier.height(10.dp))
            BottomIcons(
                track = track,
                mode = mode,
                showTranslation = showTranslation,
                hasTranslation = lyrics.translations != null,
                onLyrics = { mode = if (mode == NpMode.LYRICS) NpMode.COVER else NpMode.LYRICS },
                onQueue = { mode = if (mode == NpMode.QUEUE) NpMode.COVER else NpMode.QUEUE },
                onTranslate = { showTranslation = !showTranslation }
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun rememberLyrics(track: MusicTrack): State<LyricsUi> =
    produceState(initialValue = LyricsUi(), key1 = track.id) {
        value = LyricsUi(loading = true)
        val res = LyricsRepository.load(track)
        if (res == null) {
            value = LyricsUi(loading = false)
            return@produceState
        }
        value = LyricsUi(loading = false, lines = res.lines, synced = res.synced)
        val tr = LyricsRepository.translate(res.lines.map { it.text }, LyricsRepository.targetLanguage())
        if (tr != null && tr.size == res.lines.size) value = value.copy(translations = tr)
    }

@Composable
private fun TitleRow(track: MusicTrack) {
    val ctx = LocalContext.current
    val liked by MusicPlayer.liked.collectAsState()
    val isLiked = track.id in liked
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(track.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = Color.White.copy(alpha = 0.65f), fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        val s by animateFloatAsState(if (isLiked) 1.12f else 1f, spring(0.35f, 400f), label = "heart")
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.16f))
                .tapScale { MusicPlayer.toggleLike(ctx, track.id) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = null,
                tint = if (isLiked) Color(0xFFFF3B5C) else Color.White,
                modifier = Modifier.size(20.dp).graphicsLayer { scaleX = s; scaleY = s }
            )
        }
    }
}

@Composable
private fun CompactHeader(track: MusicTrack) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(
            model = sizedThumb(track.thumb, 192),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF222222))
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = Color.White.copy(alpha = 0.65f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ProgressBlock(pos: State<Long>) {
    val dur by MusicPlayer.duration.collectAsState()
    val p = pos.value
    Column {
        ThinSeekBar(
            fraction = if (dur > 0) p.toFloat() / dur else 0f,
            onSeek = { MusicPlayer.seekTo((it * dur).toLong()) }
        )
        Row(Modifier.fillMaxWidth()) {
            Text(fmt(p), color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Text("-" + fmt((dur - p).coerceAtLeast(0)), color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun TransportRow(playing: Boolean, buffering: Boolean, shuffle: Boolean, repeat: Int) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Shuffle, null,
            tint = if (shuffle) Color.White else Color.White.copy(alpha = 0.45f),
            modifier = Modifier.size(26.dp).tapScale { MusicPlayer.toggleShuffle() }
        )
        Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(46.dp).tapScale(0.8f) { MusicPlayer.previous() })
        Box(Modifier.size(64.dp).tapScale(0.88f) { MusicPlayer.toggle() }, contentAlignment = Alignment.Center) {
            Crossfade(targetState = playing, label = "playPause") { p ->
                Icon(
                    if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null,
                    tint = Color.White, modifier = Modifier.size(58.dp)
                )
            }
        }
        Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(46.dp).tapScale(0.8f) { MusicPlayer.next() })
        Icon(
            if (repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, null,
            tint = if (repeat == Player.REPEAT_MODE_OFF) Color.White.copy(alpha = 0.45f) else Color.White,
            modifier = Modifier.size(26.dp).tapScale { MusicPlayer.cycleRepeat() }
        )
    }
}

@Composable
private fun VolumeRow(ctx: Context) {
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val max = remember { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var vol by remember { mutableIntStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.VolumeDown, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            ThinSeekBar(
                fraction = vol.toFloat() / max,
                onSeek = {
                    vol = (it * max).toInt().coerceIn(0, max)
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, vol, 0)
                }
            )
        }
        Icon(Icons.Rounded.VolumeUp, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun BottomIcons(
    track: MusicTrack,
    mode: NpMode,
    showTranslation: Boolean,
    hasTranslation: Boolean,
    onLyrics: () -> Unit,
    onQueue: () -> Unit,
    onTranslate: () -> Unit
) {
    val ctx = LocalContext.current
    val sleep by MusicPlayer.sleepMinutes.collectAsState()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Rounded.ChatBubbleOutline, null,
            tint = if (mode == NpMode.LYRICS) Color.White else Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(26.dp).tapScale(onClick = onLyrics)
        )
        if (mode == NpMode.LYRICS && hasTranslation) {
            Icon(
                Icons.Rounded.Translate, null,
                tint = if (showTranslation) Color.White else Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(26.dp).tapScale(onClick = onTranslate)
            )
        }
        Icon(
            Icons.Rounded.QueueMusic, null,
            tint = if (mode == NpMode.QUEUE) Color.White else Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(26.dp).tapScale(onClick = onQueue)
        )
        Icon(
            Icons.Rounded.Share, null, tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(24.dp).tapScale {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "${track.title} - ${track.artist}\nhttps://music.youtube.com/watch?v=${track.id}")
                }
                ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        )
        Box(Modifier.tapScale { MusicPlayer.cycleSleepTimer() }, contentAlignment = Alignment.Center) {
            Icon(
                Icons.Rounded.Bedtime, null,
                tint = if (sleep > 0) Color.White else Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(24.dp)
            )
            if (sleep > 0) {
                Text("${sleep}m", color = Color.White, fontSize = 9.sp, modifier = Modifier.align(Alignment.BottomEnd))
            }
        }
    }
}

@Composable
private fun QueuePane(queue: List<MusicTrack>, index: Int, modifier: Modifier) {
    val state = rememberLazyListState()
    LaunchedEffect(index) { if (index >= 0) state.animateScrollToItem(index) }
    LazyColumn(state = state, modifier = modifier, contentPadding = PaddingValues(vertical = 8.dp)) {
        itemsIndexed(queue, key = { i, t -> "${t.id}-$i" }) { i, t ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { MusicPlayer.playAt(i) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = sizedThumb(t.thumb, 192), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF222222))
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.title, color = if (i == index) Color.White else Color.White.copy(0.85f), fontWeight = if (i == index) FontWeight.Bold else FontWeight.Normal, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(t.artist, color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun LyricsPane(data: LyricsUi, showTranslation: Boolean, pos: State<Long>, modifier: Modifier) {
    when {
        data.loading -> Box(modifier, contentAlignment = Alignment.Center) {
            Text("Memuat lirik…", color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp)
        }
        data.lines.isEmpty() -> Box(modifier, contentAlignment = Alignment.Center) {
            Text("Lirik belum tersedia untuk lagu ini", color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp)
        }
        else -> {
            val listState = rememberLazyListState()
            var viewportH by remember { mutableIntStateOf(0) }
            val active by remember(data.lines) {
                derivedStateOf { if (data.synced) data.lines.indexOfLast { it.startMs <= pos.value } else -1 }
            }
            LaunchedEffect(active) {
                if (active >= 0) listState.animateScrollToItem(active, -(viewportH * 0.18f).toInt())
            }
            LazyColumn(
                state = listState,
                modifier = modifier.onSizeChanged { viewportH = it.height },
                contentPadding = PaddingValues(top = 16.dp, bottom = 220.dp)
            ) {
                itemsIndexed(data.lines) { i, line ->
                    LyricRow(
                        line = line,
                        isActive = i == active,
                        synced = data.synced,
                        pos = pos,
                        translation = if (showTranslation) data.translations?.getOrNull(i) else null
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricRow(line: LyricLine, isActive: Boolean, synced: Boolean, pos: State<Long>, translation: String?) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = synced) { MusicPlayer.seekTo(line.startMs) }
            .padding(vertical = 10.dp)
    ) {
        if (!synced) {
            Text(line.text, color = Color.White.copy(alpha = 0.9f), fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
        } else if (isActive) {
            KaraokeText(line, pos)
        } else {
            Text(line.text, color = Dim, fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp)
        }
        if (translation != null && translation.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                translation,
                color = if (isActive || !synced) Color.White.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.28f),
                fontSize = 17.sp,
                lineHeight = 23.sp
            )
        }
    }
}

/** Active line: every character fades from dim to white in time with the singing. */
@Composable
private fun KaraokeText(line: LyricLine, pos: State<Long>) {
    val text = line.text
    val n = text.length.coerceAtLeast(1)
    // per-character [start, end] windows
    val starts = remember(line) { LongArray(n) }
    val ends = remember(line) { LongArray(n) }
    remember(line) {
        val dur = (line.endMs - line.startMs).coerceAtLeast(1L)
        if (line.words.isNotEmpty()) {
            var c = 0
            for ((wi, w) in line.words.withIndex()) {
                val wEnd = line.words.getOrNull(wi + 1)?.startMs ?: line.endMs
                val len = w.text.length
                for (k in 0 until len) {
                    if (c < n) {
                        starts[c] = w.startMs + (wEnd - w.startMs) * k / len
                        ends[c] = w.startMs + (wEnd - w.startMs) * (k + 1) / len
                        c++
                    }
                }
            }
            while (c < n) { starts[c] = line.endMs - 1; ends[c] = line.endMs; c++ }
        } else {
            val sing = minOf(dur, maxOf(1000L, n * 95L))
            for (i in 0 until n) {
                starts[i] = line.startMs + sing * i / n
                ends[i] = starts[i] + maxOf(120L, sing * 3 / n)
            }
        }
        true
    }
    val now = pos.value
    val annotated = buildAnnotatedString {
        for (i in 0 until text.length.coerceAtMost(n)) {
            val span = (ends[i] - starts[i]).coerceAtLeast(1L)
            val p = ((now - starts[i]).toFloat() / span).coerceIn(0f, 1f)
            withStyle(SpanStyle(color = lerp(Dim, Color.White, p))) { append(text[i]) }
        }
    }
    Text(annotated, fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp)
}
