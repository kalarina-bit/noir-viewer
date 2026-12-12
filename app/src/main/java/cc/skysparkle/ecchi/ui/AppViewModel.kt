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
import cc.skysparkle.ecchi.data.SavedEpisode
import cc.skysparkle.ecchi.data.Title
import cc.skysparkle.ecchi.data.snapshot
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
    val favoriteEpisodes: Set<String> = emptySet(),
    val savedTitles: Map<String, Title> = emptyMap(),
    val savedEpisodes: Map<String, SavedEpisode> = emptyMap(),
) {
    /** Все известные тайтлы по id; каталог в приоритете — там догруженные эпизоды и ссылки на видео. */
    val byId: Map<String, Title> by lazy {
        (genreResults + searchResults + titles).associateBy { it.id }
    }

    /** Тайтл из каталога, а если его там нет — сохранённая копия. */
    fun titleOrSaved(id: String?): Title? = byId[id] ?: savedTitles[id]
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
            favoriteEpisodes = prefs.favoriteEpisodes,
            savedTitles = prefs.savedTitles,
            savedEpisodes = prefs.savedEpisodes,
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
        val title = _state.value.titleOrSaved(id) ?: return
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
        val adding = id !in _state.value.favorites
        if (adding) _state.value.titleOrSaved(id)?.let(::keepTitle)
        val next = _state.value.favorites.let { if (adding) it + id else it - id }
        prefs.favorites = next
        _state.update { it.copy(favorites = next) }
    }

    fun toggleEpisodeFavorite(saved: SavedEpisode) {
        val adding = saved.key !in _state.value.favoriteEpisodes
        if (adding) keepEpisode(saved)
        val next = _state.value.favoriteEpisodes.let { if (adding) it + saved.key else it - saved.key }
        prefs.favoriteEpisodes = next
        _state.update { it.copy(favoriteEpisodes = next) }
    }

    /** Отметка в окне «Сохранить»: тайтл в плейлисте или нет. */
    fun setTitleInPlaylist(playlistId: String, titleId: String, include: Boolean) {
        if (include) _state.value.titleOrSaved(titleId)?.let(::keepTitle)
        editPlaylist(playlistId) {
            it.copy(titleIds = if (include) it.titleIds + titleId else it.titleIds - titleId)
        }
    }

    /** Отметка в окне «Сохранить»: эпизод в плейлисте или нет. */
    fun setEpisodeInPlaylist(playlistId: String, saved: SavedEpisode, include: Boolean) {
        if (include) keepEpisode(saved)
        editPlaylist(playlistId) {
            it.copy(episodeKeys = if (include) it.episodeKeys + saved.key else it.episodeKeys - saved.key)
        }
    }

    /** Новый плейлист; возвращает его id, чтобы сразу положить туда то, что сохраняют. */
    fun createPlaylist(name: String): String? {
        val clean = name.trim()
        if (clean.isBlank()) return null
        val playlist = Playlist(id = UUID.randomUUID().toString(), name = clean)
        val next = _state.value.playlists + playlist
        prefs.playlists = next
        _state.update { it.copy(playlists = next) }
        return playlist.id
    }

    fun deletePlaylist(playlistId: String) {
        val next = _state.value.playlists.filterNot { it.id == playlistId }
        prefs.playlists = next
        _state.update { it.copy(playlists = next) }
    }

    private fun editPlaylist(playlistId: String, change: (Playlist) -> Playlist) {
        val next = _state.value.playlists.map { if (it.id == playlistId) change(it) else it }
        prefs.playlists = next
        _state.update { it.copy(playlists = next) }
    }

    /** Запоминаем копию тайтла, чтобы он остался в избранном, даже если пропадёт с главной. */
    private fun keepTitle(title: Title) {
        val next = _state.value.savedTitles + (title.id to title.snapshot())
        prefs.savedTitles = next
        _state.update { it.copy(savedTitles = next) }
    }

    private fun keepEpisode(episode: SavedEpisode) {
        _state.value.titleOrSaved(episode.titleId)?.let(::keepTitle)
        val next = _state.value.savedEpisodes + (episode.key to episode)
        prefs.savedEpisodes = next
        _state.update { it.copy(savedEpisodes = next) }
    }

    fun confirmAdult() {
        prefs.adultConfirmed = true
        _state.update { it.copy(adultConfirmed = true) }
    }

    private companion object {
        const val TAG = "Ecchi"
    }
}
