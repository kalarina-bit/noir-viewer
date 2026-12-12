package com.noir.viewer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.noir.viewer.data.CatalogSource
import com.noir.viewer.data.Prefs
import com.noir.viewer.data.Playlist
import com.noir.viewer.data.Title
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class UiState(
    val loading: Boolean = true,
    val error: String? = null,
    val titles: List<Title> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val adultConfirmed: Boolean = false,
    val searchQuery: String? = null,
    val searchResults: List<Title> = emptyList(),
    val searchLoading: Boolean = false,
    val searchError: String? = null,
    val detailsLoadingId: String? = null,
    val detailsError: String? = null,
    val episodeLoadingKey: String? = null,
    val episodeError: String? = null,
    val playlists: List<Playlist> = emptyList(),
    val genreFilter: String? = null,
    val genreResults: List<Title> = emptyList(),
    val genreResultsFor: String? = null,
    val genreLoading: Boolean = false,
    val genreError: String? = null,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private var loadJob: Job? = null
    private var searchJob: Job? = null
    private var genreJob: Job? = null
    private val source = CatalogSource()
    private val loadingEpisodeKeys = mutableSetOf<String>()

    private val _state = MutableStateFlow(
        UiState(
            favorites = prefs.favorites,
            playlists = prefs.playlists,
            adultConfirmed = prefs.adultConfirmed,
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        loadingEpisodeKeys.clear()
        _state.update {
            it.copy(
                loading = true,
                error = null,
                searchQuery = null,
                searchResults = emptyList(),
                searchLoading = false,
                searchError = null,
                detailsLoadingId = null,
                detailsError = null,
                episodeLoadingKey = null,
                episodeError = null,
            )
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            runCatching { source.load() }
                .onSuccess { result ->
                    _state.update {
                        it.copy(
                            loading = false,
                            titles = result.titles,
                            error = result.errors.takeIf { it.isNotEmpty() }?.joinToString("\n"),
                        )
                    }
                }
                .onFailure { e ->
                    _state.update { it.copy(loading = false, error = e.message ?: "Ошибка загрузки") }
                }
        }
    }

    fun search(query: String) {
        searchJob?.cancel()
        val clean = query.trim()
        if (clean.isBlank()) {
            _state.update {
                it.copy(searchQuery = "", searchResults = emptyList(), searchLoading = false, searchError = null)
            }

            return
        }
        _state.update { it.copy(searchQuery = clean, searchLoading = true, searchError = null) }
        searchJob = viewModelScope.launch {
            runCatching { source.search(clean) }
                .onSuccess { result ->
                    _state.update {
                        if (it.searchQuery == clean) {
                            it.copy(
                                searchResults = result.titles,
                                searchLoading = false,
                                searchError = result.errors.takeIf { it.isNotEmpty() }?.joinToString("\n"),
                            )
                        } else it
                    }
                }
                .onFailure { error ->
                    _state.update {
                        if (it.searchQuery == clean) {
                            it.copy(searchResults = emptyList(), searchLoading = false, searchError = error.message)
                        } else it
                    }
                }
        }
    }

    fun setGenreFilter(genre: String?, genreUrl: String? = null) {
        val clean = genre?.trim()?.takeIf(String::isNotBlank)
        genreJob?.cancel()
        _state.update {
            it.copy(
                genreFilter = clean,
                genreResults = emptyList(),
                genreResultsFor = null,
                genreLoading = clean != null,
                genreError = null,
                searchQuery = null,
                searchResults = emptyList(),
                searchLoading = false,
                searchError = null,
            )
        }
        if (clean == null) return

        genreJob = viewModelScope.launch {
            runCatching { source.browseGenre(clean, genreUrl) }
                .onSuccess { result ->
                    _state.update { current ->
                        if (current.genreFilter == clean) {
                            current.copy(
                                genreResults = result.titles,
                                genreResultsFor = clean,
                                genreLoading = false,
                                genreError = result.errors.takeIf { it.isNotEmpty() }?.joinToString("\n"),
                                titles = (current.titles + result.titles).distinctBy { it.id },
                            )
                        } else current
                    }
                }
                .onFailure { error ->
                    _state.update { current ->
                        if (current.genreFilter == clean) {
                            current.copy(
                                genreLoading = false,
                                genreError = error.message ?: "Не удалось загрузить жанр",
                            )
                        } else current
                    }
                }
        }
    }

    fun loadTitle(id: String) {
        val title = (_state.value.titles + _state.value.searchResults + _state.value.genreResults)
            .firstOrNull { it.id == id } ?: return
        if (title.episodes.isNotEmpty()) {
            _state.update { current ->
                if (current.titles.any { it.id == id }) current
                else current.copy(titles = current.titles + title)
            }
            return
        }
        _state.update { it.copy(detailsLoadingId = id, detailsError = null) }
        viewModelScope.launch {
            runCatching { source.loadTitle(title) }
                .onSuccess { loaded ->
                    _state.update { current ->
                        val existing = current.titles.any { it.id == id }
                        current.copy(
                            titles = if (existing) {
                                current.titles.map { if (it.id == id) loaded else it }
                            } else {
                                current.titles + loaded
                            },
                            detailsLoadingId = null,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(detailsLoadingId = null, detailsError = error.message ?: "Не удалось загрузить тайтл")
                    }
                }
        }
    }

    fun loadEpisode(titleId: String, episodeIndex: Int) {
        val title = (_state.value.titles + _state.value.searchResults + _state.value.genreResults)
            .firstOrNull { it.id == titleId } ?: return
        val episode = title.episodes.getOrNull(episodeIndex) ?: return
        if (!episode.video.isNullOrBlank()) return
        val key = "$titleId:$episodeIndex"
        if (!loadingEpisodeKeys.add(key)) return
        _state.update { it.copy(episodeLoadingKey = key, episodeError = null) }
        viewModelScope.launch {
            runCatching { source.loadEpisode(title, episode) }
                .onSuccess { loaded ->
                    _state.update { current ->
                        current.copy(
                            titles = current.titles.map { currentTitle ->
                                if (currentTitle.id != titleId) currentTitle
                                else currentTitle.copy(
                                    episodes = currentTitle.episodes.mapIndexed { index, item ->
                                        if (index == episodeIndex) item.copy(video = loaded.video) else item
                                    }
                                )
                            },
                            episodeLoadingKey = null,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(episodeLoadingKey = null, episodeError = error.message ?: "Не удалось загрузить эпизод")
                    }
                }
            loadingEpisodeKeys.remove(key)
        }
    }

    fun title(id: String?): Title? =
        (_state.value.titles + _state.value.searchResults + _state.value.genreResults)
            .firstOrNull { it.id == id }

    fun toggleFavorite(id: String) {
        val next = _state.value.favorites.let { if (id in it) it - id else it + id }
        prefs.favorites = next
        _state.update { it.copy(favorites = next) }
    }

    fun clearFavorites() {
        prefs.favorites = emptySet()
        _state.update { it.copy(favorites = emptySet()) }
    }

    fun createPlaylist(name: String, titleIds: Set<String> = emptySet()) {
        val clean = name.trim()
        if (clean.isBlank()) return
        val playlists = _state.value.playlists
        val playlist = Playlist(
            id = UUID.randomUUID().toString(),
            name = clean,
            titleIds = titleIds,
        )
        val next = playlists + playlist
        prefs.playlists = next
        _state.update { it.copy(playlists = next) }
    }

    fun updatePlaylist(playlistId: String, titleIds: Set<String>) {
        val next = _state.value.playlists.map {
            if (it.id == playlistId) it.copy(titleIds = titleIds) else it
        }
        prefs.playlists = next
        _state.update { it.copy(playlists = next) }
    }

    fun deletePlaylist(playlistId: String) {
        val next = _state.value.playlists.filterNot { it.id == playlistId }
        prefs.playlists = next
        _state.update { it.copy(playlists = next) }
    }

    fun confirmAdult() {
        prefs.adultConfirmed = true
        _state.update { it.copy(adultConfirmed = true) }
    }

    fun resetAdultGate() {
        prefs.adultConfirmed = false
        _state.update { it.copy(adultConfirmed = false) }
    }

}
