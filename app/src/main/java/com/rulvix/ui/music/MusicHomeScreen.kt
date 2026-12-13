package com.rulvix.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rulvix.music.MusicPlayer
import com.rulvix.music.MusicTrack
import com.rulvix.music.YtMusicApi
import com.rulvix.ui.components.AppAsyncImage
import com.rulvix.ui.theme.pressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SpotifyGreen = Color(0xFF1DB954)
private val Surface1 = Color(0xFF181818)
private val Muted = Color(0xFFB3B3B3)

private val SHELVES = listOf(
    "Top hits" to "top songs this week",
    "Indonesian hits" to "lagu indonesia terpopuler",
    "Chill vibes" to "chill lofi songs",
    "Workout" to "workout gym songs",
    "Throwback" to "throwback hits 2000s"
)

/** Music tab: search, shelves of songs, mini player and a full-screen now playing view. */
@Composable
fun MusicHomeScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playerState by MusicPlayer.state.collectAsState()
    val shelves = remember { mutableStateMapOf<String, List<MusicTrack>>() }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MusicTrack>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var showNowPlaying by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (shelves.isNotEmpty()) return@LaunchedEffect
        loading = true
        val loaded = withContext(Dispatchers.IO) {
            SHELVES.map { (title, q) ->
                async { title to runCatching { YtMusicApi.search(q) }.getOrDefault(emptyList()) }
            }.awaitAll()
        }
        loaded.forEach { (t, l) -> if (l.isNotEmpty()) shelves[t] = l }
        failed = shelves.isEmpty()
        loading = false
    }

    fun runSearch() {
        val q = query.trim()
        if (q.isEmpty()) { results = null; return }
        scope.launch {
            loading = true
            failed = false
            val r = withContext(Dispatchers.IO) { runCatching { YtMusicApi.search(q) } }
            results = r.getOrDefault(emptyList())
            failed = r.isFailure
            loading = false
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = if (playerState.track != null) 170.dp else 110.dp)
        ) {
            item {
                Text(
                    "Music", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 12.dp)
                )
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(48.dp)
                        .clip(RoundedCornerShape(24.dp)).background(Color(0xFF2A2A2A)).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Search, null, tint = Muted, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Songs, artists…", color = Muted, fontSize = 15.sp)
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it; if (it.isEmpty()) results = null },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp),
                            cursorBrush = SolidColor(SpotifyGreen),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            if (loading) item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SpotifyGreen, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                }
            }

            val res = results
            if (res != null) {
                if (res.isEmpty() && !loading) item {
                    Text(
                        if (failed) "Couldn't reach the music service. Check your connection." else "No results.",
                        color = Muted, modifier = Modifier.padding(16.dp)
                    )
                }
                itemsIndexed(res) { i, t ->
                    TrackRow(t, playing = playerState.track?.id == t.id) { MusicPlayer.play(context, res, i) }
                }
            } else {
                if (failed && !loading) item {
                    Text("Couldn't reach the music service. Check your connection.", color = Muted, modifier = Modifier.padding(16.dp))
                }
                SHELVES.forEach { (title, _) ->
                    val list = shelves[title] ?: return@forEach
                    item(key = title) {
                        Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 10.dp))
                        LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(list.take(15)) { i, t ->
                                Column(
                                    Modifier.width(140.dp).pressable(scaleDown = 0.96f) { MusicPlayer.play(context, list, i) }
                                ) {
                                    AppAsyncImage(
                                        model = t.artworkUrl, contentDescription = t.title, titleForFallback = t.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(140.dp).clip(RoundedCornerShape(8.dp)).background(Surface1)
                                    )
                                    Text(t.title, color = Color.White, fontSize = 14.sp, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                                    Text(t.artist, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        val track = playerState.track
        if (track != null) {
            MiniPlayer(
                modifier = Modifier.align(Alignment.BottomCenter).padding(start = 8.dp, end = 8.dp, bottom = 96.dp),
                onOpen = { showNowPlaying = true }
            )
        }
        if (showNowPlaying && track != null) NowPlaying(onClose = { showNowPlaying = false })
    }
}

@Composable
private fun TrackRow(t: MusicTrack, playing: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().pressable(scaleDown = 0.98f) { onClick() }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppAsyncImage(
            model = t.artworkUrl, contentDescription = t.title, titleForFallback = t.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(6.dp)).background(Surface1)
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(t.title, color = if (playing) SpotifyGreen else Color.White, fontSize = 15.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.artist, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MiniPlayer(modifier: Modifier, onOpen: () -> Unit) {
    val context = LocalContext.current
    val st by MusicPlayer.state.collectAsState()
    val t = st.track ?: return
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF2B2B2B))
            .clickable { onOpen() }
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AppAsyncImage(
                model = t.artworkUrl, contentDescription = null, titleForFallback = t.title,
                contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp))
            )
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(t.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(st.error ?: t.artist, color = if (st.error != null) Color(0xFFFF6B6B) else Muted,
                    fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(
                if (st.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play/Pause", tint = Color.White,
                modifier = Modifier.size(44.dp).clip(CircleShape).pressable(scaleDown = 0.88f) { MusicPlayer.toggle(context) }.padding(8.dp)
            )
        }
        val frac = if (st.durationMs > 0) (st.positionMs.toFloat() / st.durationMs).coerceIn(0f, 1f) else 0f
        Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0x33FFFFFF))) {
            Box(Modifier.fillMaxWidth(frac).height(2.dp).background(Color.White))
        }
    }
}

private fun fmt(ms: Long): String {
    val s = (ms / 1000).toInt()
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
private fun NowPlaying(onClose: () -> Unit) {
    val context = LocalContext.current
    val st by MusicPlayer.state.collectAsState()
    val t = st.track ?: return
    var dragging by remember { mutableStateOf<Float?>(null) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF3A2A2A), Color.Black)))
                .statusBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.KeyboardArrowDown, "Close", tint = Color.White,
                    modifier = Modifier.size(40.dp).clip(CircleShape).pressable(scaleDown = 0.88f) { onClose() }.padding(4.dp))
                Text("Now playing", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.size(40.dp))
            }
            Spacer(Modifier.height(28.dp))
            AppAsyncImage(
                model = t.artworkUrl, contentDescription = t.title, titleForFallback = t.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectSquare().clip(RoundedCornerShape(10.dp)).background(Surface1)
            )
            Spacer(Modifier.height(28.dp))
            Text(t.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
            Text(t.artist, color = Muted, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            val dur = st.durationMs.coerceAtLeast(1L)
            val value = dragging ?: (st.positionMs.toFloat() / dur).coerceIn(0f, 1f)
            Slider(
                value = value,
                onValueChange = { dragging = it },
                onValueChangeFinished = {
                    dragging?.let { MusicPlayer.seekTo(context, (it * dur).toLong()) }
                    dragging = null
                },
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White,
                    inactiveTrackColor = Color(0x44FFFFFF)),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )
            Row(Modifier.fillMaxWidth()) {
                Text(fmt((value * dur).toLong()), color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(fmt(st.durationMs), color = Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.SkipPrevious, "Previous", tint = Color.White,
                    modifier = Modifier.size(56.dp).clip(CircleShape).pressable(scaleDown = 0.88f) { MusicPlayer.previous(context) }.padding(10.dp))
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(Color.White)
                        .pressable(scaleDown = 0.92f) { MusicPlayer.toggle(context) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(if (st.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play/Pause",
                        tint = Color.Black, modifier = Modifier.size(40.dp))
                }
                Icon(Icons.Filled.SkipNext, "Next", tint = Color.White,
                    modifier = Modifier.size(56.dp).clip(CircleShape).pressable(scaleDown = 0.88f) { MusicPlayer.next(context) }.padding(10.dp))
            }
            st.error?.let { Text(it, color = Color(0xFFFF6B6B), fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
        }
    }
}

private fun Modifier.aspectSquare(): Modifier = this.then(Modifier.aspectRatio(1f))
