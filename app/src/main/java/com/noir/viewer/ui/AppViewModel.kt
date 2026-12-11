package com.noir.viewer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.noir.viewer.data.AssetSource
import com.noir.viewer.data.ContentSource
import com.noir.viewer.data.Prefs
import com.noir.viewer.data.RemoteJsonSource
import com.noir.viewer.data.Title
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiState(
    val loading: Boolean = true,
    val error: String? = null,
    val titles: List<Title> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val adultConfirmed: Boolean = false,
    val sourceUrl: String = "",
    val sourceName: String = "",
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val appContext: Application = app
    private val prefs = Prefs(app)
    private var loadJob: Job? = null

    private val _state = MutableStateFlow(
        UiState(
            favorites = prefs.favorites,
            adultConfirmed = prefs.adultConfirmed,
            sourceUrl = prefs.sourceUrl,
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        val url = prefs.sourceUrl
        val source: ContentSource =
            if (url.isBlank()) AssetSource(appContext) else RemoteJsonSource(url)
        _state.update { it.copy(loading = true, error = null, sourceName = source.name) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            runCatching { source.load() }
                .onSuccess { list -> _state.update { it.copy(loading = false, titles = list) } }
                .onFailure { e ->
                    _state.update { it.copy(loading = false, error = e.message ?: "Ошибка загрузки") }
                }
        }
    }

    fun title(id: String?): Title? = _state.value.titles.firstOrNull { it.id == id }

    fun toggleFavorite(id: String) {
        val next = _state.value.favorites.let { if (id in it) it - id else it + id }
        prefs.favorites = next
        _state.update { it.copy(favorites = next) }
    }

    fun clearFavorites() {
        prefs.favorites = emptySet()
        _state.update { it.copy(favorites = emptySet()) }
    }

    fun confirmAdult() {
        prefs.adultConfirmed = true
        _state.update { it.copy(adultConfirmed = true) }
    }

    fun resetAdultGate() {
        prefs.adultConfirmed = false
        _state.update { it.copy(adultConfirmed = false) }
    }

    fun setSourceUrl(url: String) {
        val clean = url.trim()
        prefs.sourceUrl = clean
        _state.update { it.copy(sourceUrl = clean) }
        reload()
    }
}
