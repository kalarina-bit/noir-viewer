package cc.skysparkle.ecchi.ui

import android.app.Application
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cc.skysparkle.ecchi.R
import cc.skysparkle.ecchi.data.CatalogResult
import cc.skysparkle.ecchi.data.CatalogSource
import cc.skysparkle.ecchi.data.NoVideoSourceException
import cc.skysparkle.ecchi.data.Playlist
import cc.skysparkle.ecchi.data.Prefs
import cc.skysparkle.ecchi.data.Title
import kotlinx.coroutines.CancellationException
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
) {
    /** Все известные тайтлы по id; каталог в приоритете — там догруженные эпизоды и ссылки на видео. */
    val byId: Map<String, Title> by lazy {
        (genreResults + searchResults + titles).associateBy { it.id }
    }
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private var loadJob: Job? = null
    private var searchJob: Job? = null
    private var genreJob: Job? = null
    private val source = CatalogSource()
    private val loadingEpisodeKeys = mutableSetOf<String>()
    private val failedVideos = mutableMapOf<String, MutableSet<String>>()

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

    private fun text(@StringRes id: Int): String = getApplication<Application>().getString(id)

    /** Ошибки источника пишем в лог, а пользователю показываем короткий текст на его языке. */
    private fun failure(@StringRes id: Int, error: Throwable?): String {
        if (error != null) Log.w(TAG, error.message ?: error.javaClass.simpleName, error)
        return text(id)
    }

    private fun CatalogResult.failure(@StringRes id: Int): String? =
        errors.takeIf { it.isNotEmpty() }?.let { messages ->
            Log.w(TAG, messages.joinToString("; "))
            text(id)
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
            val result = source.load()
            _state.update {
                it.copy(
                    loading = false,
                    titles = if (result.titles.isEmpty()) it.titles else result.titles,
                    error = result.failure(R.string.error_catalog),
                )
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
            val result = source.search(clean)
            _state.update {
                if (it.searchQuery != clean) it
                else it.copy(
                    searchResults = result.titles,
                    searchLoading = false,
                    searchError = result.failure(R.string.error_search),
                )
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
            val result = source.browseGenre(clean, genreUrl)
            _state.update { current ->
                if (current.genreFilter != clean) current
                else current.copy(
                    genreResults = result.titles,
                    genreResultsFor = clean,
                    genreLoading = false,
                    genreError = result.failure(R.string.error_genre),
                )
            }
        }
    }

    fun loadTitle(id: String) {
        val title = _state.value.byId[id] ?: return
        if (title.episodes.isNotEmpty()) {
            _state.update { current ->
                if (current.titles.any { it.id == id }) current
                else current.copy(titles = current.titles + title)
            }
            return
        }
        _state.update { it.copy(detailsLoadingId = id, detailsError = null) }
        viewModelScope.launch {
            try {
                val loaded = source.loadTitle(title)
                _state.update { current ->
                    val existing = current.titles.any { it.id == id }
                    current.copy(
                        titles = if (existing) current.titles.map { if (it.id == id) loaded else it }
                        else current.titles + loaded,
                        detailsLoadingId = null,
                    )
                }
                // Готовим ссылку на первый эпизод заранее — кнопка «Смотреть» стартует без ожидания.
                if (loaded.episodes.isNotEmpty()) loadEpisode(id, 0, silent = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update {
                    it.copy(detailsLoadingId = null, detailsError = failure(R.string.error_title, error))
                }
            }
        }
    }

    fun loadEpisode(titleId: String, episodeIndex: Int, silent: Boolean = false) {
        val title = _state.value.byId[titleId] ?: return
        val episode = title.episodes.getOrNull(episodeIndex) ?: return
        if (!episode.video.isNullOrBlank()) return
        val key = "$titleId:$episodeIndex"
        if (!loadingEpisodeKeys.add(key)) {
            // Ссылка уже грузится в фоне — просто показываем загрузку в плеере.
            if (!silent) _state.update { it.copy(episodeLoadingKey = key, episodeError = null) }
            return
        }
        if (!silent) _state.update { it.copy(episodeLoadingKey = key, episodeError = null) }
        val exclude = failedVideos[key].orEmpty().toSet()
        viewModelScope.launch {
            try {
                val loaded = source.loadEpisode(title, episode, exclude)
                setEpisodeVideo(titleId, episodeIndex, loaded.video)
                _state.update { it.copy(episodeLoadingKey = it.episodeLoadingKey.takeUnless { k -> k == key }) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val message = failure(
                    when {
                        error is NoVideoSourceException && exclude.isNotEmpty() -> R.string.error_playback
                        error is NoVideoSourceException -> R.string.error_no_video
                        else -> R.string.error_episode
                    },
                    error,
                )
                _state.update {
                    if (it.episodeLoadingKey == key) it.copy(episodeLoadingKey = null, episodeError = message)
                    else it.copy(episodeError = message)
                }
            } finally {
                loadingEpisodeKeys.remove(key)
            }
        }
    }

    /** Плеер не смог открыть ссылку: запоминаем её и ищем следующую (запасной плеер или прямую ссылку). */
    fun playbackFailed(titleId: String, episodeIndex: Int, url: String) {
        val key = "$titleId:$episodeIndex"
        failedVideos.getOrPut(key) { mutableSetOf() }.add(url)
        Log.w(TAG, "Playback failed: $url")
        setEpisodeVideo(titleId, episodeIndex, null)
        loadEpisode(titleId, episodeIndex)
    }

    /** «Повторить» в плеере: забываем неудачные ссылки и ищем видео заново. */
    fun retryEpisode(titleId: String, episodeIndex: Int) {
        failedVideos.remove("$titleId:$episodeIndex")
        setEpisodeVideo(titleId, episodeIndex, null)
        loadEpisode(titleId, episodeIndex)
    }

    private fun setEpisodeVideo(titleId: String, episodeIndex: Int, video: String?) {
        _state.update { current ->
            current.copy(
                titles = current.titles.map { item ->
                    if (item.id != titleId) item
                    else item.copy(
                        episodes = item.episodes.mapIndexed { index, ep ->
                            if (index == episodeIndex) ep.copy(video = video) else ep
                        }
                    )
                },
            )
        }
    }

    fun toggleFavorite(id: String) {
        val next = _state.value.favorites.let { if (id in it) it - id else it + id }
        prefs.favorites = next
        _state.update { it.copy(favorites = next) }
    }

    fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        val next = _state.value.playlists + Playlist(id = UUID.randomUUID().toString(), name = clean)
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

    private companion object {
        const val TAG = "Ecchi"
    }
}
