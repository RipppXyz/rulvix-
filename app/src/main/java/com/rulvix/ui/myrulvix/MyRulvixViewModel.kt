package com.rulvix.ui.myrulvix

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rulvix.data.local.PlaybackHistoryEntity
import com.rulvix.data.local.WatchlistEntity
import com.rulvix.data.repository.LibraryRepository
import com.rulvix.download.DownloadRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Poster-sized entry shown in the simple shelves of My Rulvix-. */
data class ShelfItem(val id: String, val title: String, val posterUrl: String?, val type: String)

/** Data for the My Rulvix- page: continue watching, my list, recently watched and download count. */
class MyRulvixViewModel(application: Application) : AndroidViewModel(application) {
    private val library = LibraryRepository.getInstance(application)
    private val downloadsRepo = DownloadRepository.getInstance(application)

    val continueWatching: StateFlow<List<PlaybackHistoryEntity>> = library.continueWatching
        .map { list -> list.distinctBy { it.mediaId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myList: StateFlow<List<WatchlistEntity>> = library.watchlist
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyWatched: StateFlow<List<PlaybackHistoryEntity>> = library.history
        .map { list -> list.distinctBy { it.mediaId }.take(20) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadCount: StateFlow<Int> = downloadsRepo.downloads
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val prefs = com.rulvix.data.preferences.PreferencesRepository.getInstance(application)

    /** Titles the user reacted to with like or love. Posters are resolved from the library and cached catalog. */
    val liked: StateFlow<List<ShelfItem>> = combine(prefs.mediaReactions, library.watchlist, library.history) { reactions, watch, hist ->
        val ids = reactions.filterValues { it.equals("like", true) || it.equals("love", true) }.keys
        if (ids.isEmpty()) {
            emptyList()
        } else {
            val known = LinkedHashMap<String, ShelfItem>()
            watch.forEach { known.putIfAbsent(it.mediaId, ShelfItem(it.mediaId, it.title, it.posterUrl, it.mediaType)) }
            hist.forEach { known.putIfAbsent(it.mediaId, ShelfItem(it.mediaId, it.title, it.posterUrl, it.mediaType ?: "MOVIE")) }
            try {
                com.rulvix.core.util.TmdbBridge.allLocalCachedItems().forEach {
                    known.putIfAbsent(it.id, ShelfItem(it.id, it.title, it.posterUrl, it.type.name))
                }
            } catch (_: Exception) {
            }
            ids.mapNotNull { known[it] }.filter { !it.posterUrl.isNullOrBlank() }.take(30)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _trailers = MutableStateFlow<List<ShelfItem>>(emptyList())
    val trailers: StateFlow<List<ShelfItem>> = _trailers

    private val _behindScenes = MutableStateFlow<List<ShelfItem>>(emptyList())
    /** "Go Behind the Scenes": trending titles to discover more about. */
    val behindScenes: StateFlow<List<ShelfItem>> = _behindScenes

    fun refreshTrailers() {
        _trailers.value = TrailerHistory.read(getApplication()).map { ShelfItem(it.id, it.title, it.posterUrl, it.type) }
    }

    init {
        refreshTrailers()
        viewModelScope.launch {
            try {
                _behindScenes.value = com.rulvix.core.util.TmdbBridge.fetchTrendingAll()
                    .filter { !it.posterUrl.isNullOrBlank() }
                    .take(12)
                    .map { ShelfItem(it.id, it.title, it.posterUrl, it.type.name) }
            } catch (_: Exception) {
            }
        }
    }
}
