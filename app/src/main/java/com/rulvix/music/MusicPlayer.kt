package com.rulvix.music

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

data class PlayerUi(
    val track: MusicTrack? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val shuffle: Boolean = false,
    val repeat: Int = Player.REPEAT_MODE_OFF,
    val queue: List<MusicTrack> = emptyList(),
    val index: Int = -1
)

/** Process-wide music player. The ExoPlayer lives here; [MusicService] only wraps it in a media session. */
object MusicPlayer {
    private var exo: ExoPlayer? = null
    private var queue: List<MusicTrack> = emptyList()
    private var retriedId: String? = null
    private var sleepJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _ui = MutableStateFlow(PlayerUi())
    val ui: StateFlow<PlayerUi> = _ui.asStateFlow()

    private val _position = MutableStateFlow(0L)
    val position: StateFlow<Long> = _position.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _liked = MutableStateFlow<Set<String>>(emptySet())
    val liked: StateFlow<Set<String>> = _liked.asStateFlow()

    private val _sleepMinutes = MutableStateFlow(0)
    val sleepMinutes: StateFlow<Int> = _sleepMinutes.asStateFlow()

    fun player(context: Context): ExoPlayer {
        exo?.let { return it }
        val app = context.applicationContext
        val upstream = OkHttpDataSource.Factory(OkHttpClient.Builder().build()).setUserAgent(YtMusicApi.VR_UA)
        val resolving = ResolvingDataSource.Factory(
            upstream,
            ResolvingDataSource.Resolver { spec -> YtMusicApi.resolveSpec(spec) }
        )
        val p = ExoPlayer.Builder(app)
            .setMediaSourceFactory(DefaultMediaSourceFactory(resolving))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        p.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) = refresh()
            override fun onPlayerError(error: PlaybackException) {
                val id = p.currentMediaItem?.mediaId ?: return
                if (retriedId != id) {
                    // Stream links expire; fetch a fresh one once.
                    retriedId = id
                    YtMusicApi.invalidate(id)
                    p.prepare()
                    p.play()
                }
            }
        })
        exo = p
        val prefs = app.getSharedPreferences("rulvix_music", Context.MODE_PRIVATE)
        _liked.value = prefs.getStringSet("liked", emptySet()).orEmpty().toSet()
        scope.launch {
            while (true) {
                val pl = exo
                if (pl != null && pl.mediaItemCount > 0) {
                    _position.value = pl.currentPosition.coerceAtLeast(0L)
                    val d = pl.duration
                    _duration.value = if (d > 0) d else _ui.value.track?.durationMs ?: 0L
                }
                delay(if (pl?.isPlaying == true) 40L else 300L)
            }
        }
        return p
    }

    private fun refresh() {
        val p = exo ?: return
        val idx = p.currentMediaItemIndex
        _ui.update {
            it.copy(
                track = queue.getOrNull(idx),
                isPlaying = p.isPlaying,
                isBuffering = p.playbackState == Player.STATE_BUFFERING,
                shuffle = p.shuffleModeEnabled,
                repeat = p.repeatMode,
                queue = queue,
                index = idx
            )
        }
    }

    private fun toItem(t: MusicTrack): MediaItem =
        MediaItem.Builder()
            .setMediaId(t.id)
            .setUri("ytm://v/${t.id}")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(t.title)
                    .setArtist(t.artist)
                    .setArtworkUri(Uri.parse(t.thumb))
                    .build()
            )
            .build()

    fun play(context: Context, tracks: List<MusicTrack>, index: Int) {
        if (tracks.isEmpty()) return
        val p = player(context)
        queue = tracks
        retriedId = null
        p.setMediaItems(tracks.map(::toItem), index.coerceIn(0, tracks.lastIndex), 0L)
        p.prepare()
        p.play()
        ContextCompat.startForegroundService(context.applicationContext, Intent(context.applicationContext, MusicService::class.java))
        refresh()
    }

    fun playAt(index: Int) {
        val p = exo ?: return
        retriedId = null
        p.seekTo(index, 0L)
        p.play()
    }

    fun toggle() {
        val p = exo ?: return
        if (p.isPlaying) p.pause() else p.play()
    }

    fun next() {
        exo?.let { if (it.hasNextMediaItem()) it.seekToNextMediaItem() else it.seekTo(0, 0L) }
    }

    fun previous() {
        val p = exo ?: return
        if (p.currentPosition > 3000 || !p.hasPreviousMediaItem()) p.seekTo(0L) else p.seekToPreviousMediaItem()
    }

    fun seekTo(ms: Long) {
        exo?.seekTo(ms.coerceAtLeast(0L))
    }

    fun toggleShuffle() {
        exo?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeat() {
        exo?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun toggleLike(context: Context, id: String) {
        val next = _liked.value.toMutableSet().also { if (!it.add(id)) it.remove(id) }
        _liked.value = next
        context.applicationContext.getSharedPreferences("rulvix_music", Context.MODE_PRIVATE)
            .edit().putStringSet("liked", next).apply()
    }

    /** Off -> 15 -> 30 -> 60 -> off. */
    fun cycleSleepTimer() {
        val next = when (_sleepMinutes.value) {
            0 -> 15
            15 -> 30
            30 -> 60
            else -> 0
        }
        _sleepMinutes.value = next
        sleepJob?.cancel()
        if (next > 0) {
            sleepJob = scope.launch {
                delay(next * 60_000L)
                exo?.pause()
                _sleepMinutes.value = 0
            }
        }
    }
}
