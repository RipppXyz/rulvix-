package com.rulvix.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rulvix.core.model.MediaItem
import com.rulvix.core.model.MediaType
import com.rulvix.core.repository.ProviderRepository
import com.rulvix.data.preferences.PreferencesRepository
import com.rulvix.data.profile.ProfileManager
import com.rulvix.ui.util.UserError
import com.rulvix.ui.util.toUserError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class SearchSortOption(val displayName: String) {
    BEST_MATCH("Best match"),
    RATING("Rating"),
    NEWEST("Newest"),
    A_TO_Z("A to Z")
}

sealed interface SearchUiState {
    data class Trending(val items: List<MediaItem>, val isLoading: Boolean = false) : SearchUiState
    object Searching : SearchUiState
    data class Results(val query: String, val items: List<MediaItem>) : SearchUiState
    data class Empty(val query: String) : SearchUiState
    data class Error(
        val error: UserError = UserError.Unknown,
        val message: String = ""
    ) : SearchUiState
}

class SearchViewModel(
    application: Application,
    private val repository: ProviderRepository = ProviderRepository.Default
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, ProviderRepository.Default)

    private val preferencesRepository = PreferencesRepository.getInstance(application)
    private val profileManager = ProfileManager.getInstance(application)

    @OptIn(ExperimentalCoroutinesApi::class)
    val recentSearches: StateFlow<List<String>> = profileManager.activeProfile
        .flatMapLatest { profile ->
            preferencesRepository.recentSearchesForProfile(profile.id)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            emptyList()
        )

    val availableProviders: StateFlow<List<String>> = combine(
        repository.registry.plugins,
        repository.registry.disabledPlugins
    ) { plugins, disabled ->
        plugins
            .filter { plugin ->
                plugin.name.isNotBlank() &&
                plugin.name != "No Provider" &&
                !disabled.any { it.equals(plugin.name, ignoreCase = true) }
            }
            .map { it.name }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _uiState = MutableStateFlow<SearchUiState>(SearchUiState.Trending(items = emptyList(), isLoading = true))
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val currentQuery = MutableStateFlow("")

    // Screen navigation state: whether currently showing the Results screen
    val isResultsActive = MutableStateFlow(false)

    // Background refinement indicator for live debounce without flashing skeletons
    val isRefining = MutableStateFlow(false)

    // Three core filter dropdowns + Sort
    val selectedTypeFilter = MutableStateFlow<MediaType?>(null)
    val selectedGenreFilter = MutableStateFlow<String?>(null)
    val selectedYearFilter = MutableStateFlow<String?>(null)
    val selectedSort = MutableStateFlow(SearchSortOption.BEST_MATCH)

    // Kept for backward compatibility
    val selectedProviderFilter = MutableStateFlow<String?>(null)
    val selectedQualityFilter = MutableStateFlow<String?>(null)

    // Cached trending items for suggestions during No Results
    private val _cachedTrendingItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val cachedTrendingItems: StateFlow<List<MediaItem>> = _cachedTrendingItems.asStateFlow()

    private val _localMatches = MutableStateFlow<List<MediaItem>>(emptyList())
    val localMatches: StateFlow<List<MediaItem>> = _localMatches.asStateFlow()

    private val _submittedQuery = MutableStateFlow("")
    val submittedQuery: StateFlow<String> = _submittedQuery.asStateFlow()

    /** Set when the typed query was auto-corrected: (original, corrected). */
    private val _correction = MutableStateFlow<Pair<String, String>?>(null)
    val correction: StateFlow<Pair<String, String>?> = _correction.asStateFlow()

    private fun fuzzyPool(): List<MediaItem> =
        (_cachedTrendingItems.value + com.rulvix.core.util.TmdbBridge.allLocalCachedItems())
            .distinctBy { it.type to it.id }

    private var searchJob: Job? = null

    private val _countryTop = MutableStateFlow<List<MediaItem>>(emptyList())
    /** Best-rated titles of the past month (shown when a query has no match). */
    val countryTop: StateFlow<List<MediaItem>> = _countryTop.asStateFlow()

    private val _genreRows = MutableStateFlow<List<Pair<String, List<MediaItem>>>>(emptyList())
    /** Netflix-style recommendation rows shown under the search results. */
    val genreRows: StateFlow<List<Pair<String, List<MediaItem>>>> = _genreRows.asStateFlow()
    private var extrasCountry: String? = "__none__"

    fun loadSearchExtras() {
        val country = profileManager.activeProfile.value.countryCode
        if (extrasCountry == country && _genreRows.value.isNotEmpty()) return
        extrasCountry = country
        viewModelScope.launch {
            try {
                _countryTop.value = com.rulvix.core.util.TmdbBridge.discoverTopRatedRecent()
                val defs = listOf("Exciting Movies" to "Action", "Family Movies" to "Family", "Comedy Movies" to "Comedy", "Drama" to "Drama")
                val rows = ArrayList<Pair<String, List<MediaItem>>>()
                for ((label, genre) in defs) {
                    val items = com.rulvix.core.util.TmdbBridge.discoverGenreItems(genre)
                    if (items.isNotEmpty()) {
                        rows.add(label to items.take(20))
                        _genreRows.value = rows.toList()
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.w("SearchViewModel", "Failed to load search extras", e)
            }
        }
    }

    init {
        loadTrending()
        loadSearchExtras()
    }

    fun setTypeFilter(type: MediaType?) {
        selectedTypeFilter.value = type
    }

    fun setGenreFilter(genre: String?) {
        selectedGenreFilter.value = if (genre == "All genres" || genre == "All") null else genre
    }

    fun setYearFilter(year: String?) {
        selectedYearFilter.value = if (year == "Any year" || year == "All") null else year
    }

    fun setSort(sort: SearchSortOption) {
        selectedSort.value = sort
    }

    fun clearFilters() {
        selectedTypeFilter.value = null
        selectedGenreFilter.value = null
        selectedYearFilter.value = null
        selectedProviderFilter.value = null
        selectedQualityFilter.value = null
        // Note: Preserves selectedSort so user preference remains intact
    }

    fun setProviderFilter(provider: String?) {
        selectedProviderFilter.value = provider
    }

    fun setQualityFilter(quality: String?) {
        selectedQualityFilter.value = quality
    }

    fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length >= 2) {
            viewModelScope.launch {
                val profileId = profileManager.activeProfile.value.id
                preferencesRepository.addRecentSearchForProfile(profileId, clean)
            }
        }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch {
            val profileId = profileManager.activeProfile.value.id
            preferencesRepository.removeRecentSearchForProfile(profileId, query)
        }
    }

    fun commitSearch(query: String) {
        val clean = query.trim()
        if (clean.length >= 2) {
            addRecentSearch(clean)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            val profileId = profileManager.activeProfile.value.id
            preferencesRepository.clearRecentSearchesForProfile(profileId)
        }
    }

    fun undoClearRecentSearches(items: List<String>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val profileId = profileManager.activeProfile.value.id
            preferencesRepository.restoreRecentSearchesForProfile(profileId, items)
        }
    }

    fun loadTrending() {
        viewModelScope.launch {
            if (currentQuery.value.isNotBlank() && isResultsActive.value) return@launch
            val cached = _cachedTrendingItems.value
            if (cached.isNotEmpty()) {
                if (currentQuery.value.isBlank() || !isResultsActive.value) {
                    _uiState.value = SearchUiState.Trending(items = cached, isLoading = false)
                }
                return@launch
            }
            _uiState.value = SearchUiState.Trending(
                items = emptyList(),
                isLoading = true
            )
            try {
                val catalog = repository.getHomeCatalog()
                val trendingItems = catalog.firstOrNull()?.items ?: emptyList()
                _cachedTrendingItems.value = trendingItems
                if (currentQuery.value.isBlank() || !isResultsActive.value) {
                    _uiState.value = SearchUiState.Trending(items = trendingItems, isLoading = false)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.w("SearchViewModel", "Failed to load trending items", e)
                if (currentQuery.value.isBlank() || !isResultsActive.value) {
                    val currentItems = _cachedTrendingItems.value
                    if (currentItems.isNotEmpty()) {
                        _uiState.value = SearchUiState.Trending(items = currentItems, isLoading = false)
                    } else {
                        _uiState.value = SearchUiState.Error(
                            error = e.toUserError(),
                            message = ""
                        )
                    }
                }
            }
        }
    }

    private var allowCorrection = true

    fun submitImmediateSearch(query: String, allowCorrection: Boolean = true) {
        this.allowCorrection = allowCorrection
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            clearQueryAndBack()
            return
        }
        _localMatches.value = emptyList()
        _correction.value = null
        _submittedQuery.value = trimmed
        currentQuery.value = trimmed
        isResultsActive.value = true
        searchJob?.cancel()
        commitSearch(trimmed)
        searchJob = launchGlobalSearch(query = trimmed, debounceMs = 0L)
    }

    fun onQueryChange(newQuery: String) {
        currentQuery.value = newQuery
        searchJob?.cancel()

        val clean = newQuery.trim()
        if (clean.isBlank()) {
            isRefining.value = false
            _localMatches.value = emptyList()
            if (isResultsActive.value) {
                _uiState.value = SearchUiState.Results("", emptyList())
            } else {
                loadTrending()
            }
            return
        }

        if (clean.length >= 2 && !isResultsActive.value) {
            val catalogHits = com.rulvix.core.util.TmdbBridge.searchLocalCachedCatalogs(clean, limit = 24)
            val trendingHits = _cachedTrendingItems.value.filter { matchesSearchTokens(it.title, clean) }
            val deduped = (catalogHits + trendingHits).distinctBy { it.type to it.id }
            val exact = rankSearchResultsBestMatch(deduped, clean).take(8)
            _localMatches.value = if (exact.size >= 4) exact else {
                // Typo tolerance: fill remaining slots with fuzzy title matches (instant, in-memory).
                (exact + fuzzyMatchItems(fuzzyPool(), clean, 8)).distinctBy { it.type to it.id }.take(8)
            }
        } else {
            _localMatches.value = emptyList()
        }
    }

    private fun launchGlobalSearch(query: String, debounceMs: Long): Job = viewModelScope.launch {
        val hasExistingResults = _uiState.value is SearchUiState.Results
        if (hasExistingResults) {
            isRefining.value = true
        }
        if (debounceMs > 0L) {
            delay(debounceMs)
        }
        if (!hasExistingResults && _uiState.value !is SearchUiState.Results) {
            _uiState.value = SearchUiState.Searching
        }
        try {
            repository.searchGlobalProgressive(query).collect { snapshot ->
                isRefining.value = snapshot.isRefining
                when {
                    snapshot.items.isNotEmpty() -> {
                        _uiState.value = SearchUiState.Results(query, rankSearchResultsBestMatch(with(com.rulvix.ui.util.CatalogQuality) { snapshot.items.dropGhosts() }, query))
                    }
                    !snapshot.isRefining -> {
                        if (allowCorrection && _correction.value == null) {
                            // Retry with the closest known title and run-together-word variants.
                            val candidates = (listOfNotNull(suggestCorrection(fuzzyPool(), query)) + compoundVariants(query))
                                .distinct()
                            for (candidate in candidates) {
                                val retry = repository.searchGlobalProgressive(candidate)
                                    .firstOrNull { it.items.isNotEmpty() || !it.isRefining }
                                if (retry != null && retry.items.isNotEmpty()) {
                                    _correction.value = query to candidate
                                    _uiState.value = SearchUiState.Results(candidate, rankSearchResultsBestMatch(with(com.rulvix.ui.util.CatalogQuality) { retry.items.dropGhosts() }, candidate))
                                    return@collect
                                }
                            }
                        }
                        _uiState.value = SearchUiState.Empty(query)
                    }
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            isRefining.value = false
            android.util.Log.w("SearchViewModel", "Search failed for query '$query'", e)
            _uiState.value = SearchUiState.Error(
                error = e.toUserError(),
                message = ""
            )
        }
    }

    /** Genre browse from the search landing page (Netflix-style genre chips). */
    fun searchGenre(genre: String) {
        searchJob?.cancel()
        _localMatches.value = emptyList()
        _correction.value = null
        _submittedQuery.value = genre
        currentQuery.value = genre
        isResultsActive.value = true
        _uiState.value = SearchUiState.Searching
        searchJob = viewModelScope.launch {
            val items = try {
                com.rulvix.core.util.TmdbBridge.discoverGenreItems(genre)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                emptyList()
            }
            _uiState.value = if (items.isEmpty()) SearchUiState.Empty(genre) else SearchUiState.Results(genre, items)
        }
    }

    fun backToSearch() {
        searchJob?.cancel()
        isRefining.value = false
        _localMatches.value = emptyList()
        isResultsActive.value = false
        if (currentQuery.value.isBlank()) {
            loadTrending()
        }
    }

    fun clearQueryAndBack() {
        _correction.value = null
        searchJob?.cancel()
        isRefining.value = false
        _localMatches.value = emptyList()
        _submittedQuery.value = ""
        currentQuery.value = ""
        isResultsActive.value = false
        loadTrending()
    }

    fun retrySearch() {
        val q = currentQuery.value.trim()
        if (q.isNotBlank()) {
            submitImmediateSearch(q)
        } else {
            loadTrending()
        }
    }

    fun clearQuery() {
        searchJob?.cancel()
        isRefining.value = false
        _localMatches.value = emptyList()
        _submittedQuery.value = ""
        currentQuery.value = ""
        if (isResultsActive.value) {
            _uiState.value = SearchUiState.Results("", emptyList())
        } else {
            loadTrending()
        }
    }
}
