package com.rulvix.music

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class MusicPlayerState(
    val track: MusicTrack? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: String? = null
)

/** App-wide handle to the playback service (via a MediaController). */
object MusicPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var controller: MediaController? = null
    private var queue: List<MusicTrack> = emptyList()
    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) { refresh() }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { refresh() }
        override fun onPlaybackStateChanged(playbackState: Int) { refresh() }
        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            _state.value = _state.value.copy(error = "Can't play this track right now")
        }
    }

    private fun refresh() {
        val c = controller ?: return
        val id = c.currentMediaItem?.mediaId
        val track = queue.firstOrNull { it.id == id } ?: _state.value.track
        _state.value = _state.value.copy(
            track = track,
            isPlaying = c.isPlaying,
            positionMs = c.currentPosition.coerceAtLeast(0L),
            durationMs = c.duration.takeIf { it > 0 } ?: 0L,
            error = if (c.playerError == null) null else _state.value.error
        )
    }

    private fun withController(context: Context, block: (MediaController) -> Unit) {
        controller?.let { block(it); return }
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, MusicService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                c.addListener(listener)
                controller = c
                startTicker()
                block(c)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = "Music service unavailable")
            }
        }, ContextCompat.getMainExecutor(app))
    }

    private var ticker = false
    private fun startTicker() {
        if (ticker) return
        ticker = true
        scope.launch {
            while (true) {
                delay(500)
                if (controller?.isPlaying == true) refresh()
            }
        }
    }

    fun play(context: Context, tracks: List<MusicTrack>, index: Int) {
        if (tracks.isEmpty()) return
        queue = tracks
        _state.value = MusicPlayerState(track = tracks[index], isPlaying = true)
        withController(context) { c ->
            c.setMediaItems(tracks.map { MusicService.mediaItem(it) }, index, 0L)
            c.prepare()
            c.play()
        }
    }

    fun toggle(context: Context) = withController(context) { if (it.isPlaying) it.pause() else it.play() }
    fun next(context: Context) = withController(context) { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
    fun previous(context: Context) = withController(context) {
        if (it.currentPosition > 3000 || !it.hasPreviousMediaItem()) it.seekTo(0) else it.seekToPreviousMediaItem()
    }
    fun seekTo(context: Context, ms: Long) = withController(context) { it.seekTo(ms); refresh() }
}
