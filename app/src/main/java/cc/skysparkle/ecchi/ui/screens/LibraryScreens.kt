package cc.skysparkle.ecchi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import cc.skysparkle.ecchi.data.SavedEpisode
import cc.skysparkle.ecchi.ui.components.NAV_BAR_SPACE
import cc.skysparkle.ecchi.ui.components.RemoteImage
import cc.skysparkle.ecchi.ui.components.episodesCount
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.skysparkle.ecchi.R
import cc.skysparkle.ecchi.data.Playlist
import cc.skysparkle.ecchi.data.Title
import cc.skysparkle.ecchi.ui.UiState
import cc.skysparkle.ecchi.ui.components.ChipRow
import cc.skysparkle.ecchi.ui.components.GlassIconButton
import cc.skysparkle.ecchi.ui.components.PillButton
import cc.skysparkle.ecchi.ui.components.PosterCard
import cc.skysparkle.ecchi.ui.components.titlesCount
import cc.skysparkle.ecchi.ui.theme.Ecchi
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    state: UiState,
    onSearch: (String) -> Unit,
    onGenreSelected: (String?, String?) -> Unit,
    onOpen: (Title) -> Unit,
    onSave: (Title) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val selectedGenre = state.genreFilter.orEmpty()
    LaunchedEffect(selectedGenre) {
        if (selectedGenre.isNotEmpty()) query = ""
    }
    LaunchedEffect(query) {
        delay(300)
        onSearch(query)
    }
    val clean = query.trim()
    val localResults = remember(state.titles, clean) {
        val q = clean.lowercase()
        if (q.isEmpty()) state.titles
        else state.titles.filter { t ->
            t.title.lowercase().contains(q) || t.genres.any { it.lowercase().contains(q) }
        }
    }
    val genres = remember(state.titles) { state.titles.flatMap { it.genres }.distinct().sorted() }
    val genreReady = selectedGenre.isNotEmpty() && state.genreResultsFor == selectedGenre
    val results = when {
        genreReady -> state.genreResults
        selectedGenre.isNotEmpty() -> localResults.filter { selectedGenre in it.genres }
        clean.isNotEmpty() && state.searchQuery == clean && !state.searchLoading -> state.searchResults
        else -> localResults
    }
    val status = when {
        selectedGenre.isNotEmpty() && state.genreLoading -> stringResource(R.string.loading_genre)
        selectedGenre.isNotEmpty() && state.genreError != null -> state.genreError
        clean.isNotEmpty() && state.searchQuery == clean && state.searchLoading -> stringResource(R.string.searching)
        clean.isNotEmpty() && state.searchQuery == clean && state.searchError != null -> state.searchError
        else -> titlesCount(results.size)
    }

    TitleGrid(
        header = {
            ScreenTitle(stringResource(R.string.nav_search))
            SearchField(query, onChange = { query = it })
            Spacer(Modifier.height(12.dp))
            if (genres.isNotEmpty()) {
                val all = stringResource(R.string.filter_all)
                ChipRow(
                    options = listOf(all) + genres,
                    selected = { if (it == all) selectedGenre.isEmpty() else it == selectedGenre },
                    onSelect = { genre ->
                        if (genre == all || genre == selectedGenre) onGenreSelected(null, null)
                        else onGenreSelected(genre, state.titles.firstNotNullOfOrNull { it.genreUrls[genre] })
                    },
                    contentPadding = PaddingValues(0.dp),
                )
                Spacer(Modifier.height(10.dp))
            }
            Text(status, color = Ecchi.Dim, fontSize = 12.sp)
        },
        titles = results,
        emptyText = stringResource(R.string.nothing_found),
        onOpen = onOpen,
        onLongPress = onSave,
    )
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(50))
            .background(Ecchi.Surface)
            .border(1.dp, Ecchi.Line, RoundedCornerShape(50))
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ri_search_line), null, tint = Ecchi.Muted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(stringResource(R.string.search_hint), color = Ecchi.Dim, fontSize = 15.sp)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Ecchi.Paper, fontSize = 15.sp),
                cursorBrush = SolidColor(Ecchi.Accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                painterResource(R.drawable.ri_close_line),
                stringResource(R.string.action_clear),
                tint = Ecchi.Muted,
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable { onChange("") }
                    .padding(2.dp),
            )
        }
    }
}

/**
 * Избранное и плейлисты: сверху ряд сохранённых эпизодов (нажатие сразу запускает видео),
 * ниже — сетка тайтлов. Долгое нажатие открывает окно «Сохранить в».
 */
@Composable
fun FavoritesScreen(
    favorites: Set<String>,
    favoriteEpisodes: Set<String>,
    playlists: List<Playlist>,
    savedEpisodes: Map<String, SavedEpisode>,
    resolveTitle: (String) -> Title?,
    onOpen: (Title) -> Unit,
    onPlayEpisode: (SavedEpisode) -> Unit,
    onSave: (Title) -> Unit,
    onSaveEpisode: (SavedEpisode) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
) {
    var activeId by rememberSaveable { mutableStateOf<String?>(null) }
    var createDialog by rememberSaveable { mutableStateOf(false) }
    val active = playlists.firstOrNull { it.id == activeId }
    val titleIds = active?.titleIds ?: favorites
    val episodeKeys = active?.episodeKeys ?: favoriteEpisodes
    val titles = remember(titleIds, resolveTitle) { titleIds.mapNotNull(resolveTitle) }
    val episodes = remember(episodeKeys, savedEpisodes) {
        episodeKeys.mapNotNull { savedEpisodes[it] }.sortedWith(compareBy({ it.titleName }, { it.number }))
    }

    TitleGrid(
        header = {
            ScreenTitle(stringResource(R.string.nav_favorites))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillButton(
                    stringResource(R.string.playlist_new),
                    onClick = { createDialog = true },
                    primary = false,
                    icon = R.drawable.ri_add_line,
                    height = 40.dp,
                )
                Spacer(Modifier.weight(1f))
                if (active != null) {
                    GlassIconButton(
                        R.drawable.ri_delete_bin_line,
                        stringResource(R.string.playlist_delete),
                        {
                            onDeletePlaylist(active.id)
                            activeId = null
                        },
                    )
                }
            }
            if (playlists.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                val all = stringResource(R.string.filter_all)
                val byName = playlists.associateBy { it.name }
                ChipRow(
                    options = listOf(all) + playlists.map { it.name }.distinct(),
                    selected = { if (it == all) active == null else active?.name == it },
                    onSelect = { activeId = byName[it]?.id },
                    contentPadding = PaddingValues(0.dp),
                )
            }
            if (episodes.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text(
                    "${stringResource(R.string.section_episodes)} · ${episodesCount(episodes.size)}",
                    color = Ecchi.Paper,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(episodes, key = { it.key }) { episode ->
                        SavedEpisodeCard(
                            episode,
                            onClick = { onPlayEpisode(episode) },
                            onLongClick = { onSaveEpisode(episode) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
            if (titles.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text(
                    "${stringResource(R.string.section_titles)} · ${titlesCount(titles.size)}",
                    color = Ecchi.Paper,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        titles = titles,
        emptyText = if (episodes.isEmpty()) {
            stringResource(if (active != null) R.string.playlist_empty else R.string.favorites_empty)
        } else {
            null
        },
        onOpen = onOpen,
        onLongPress = onSave,
    )

    if (createDialog) {
        CreatePlaylistDialog(
            onCreate = {
                onCreatePlaylist(it)
                createDialog = false
            },
            onDismiss = { createDialog = false },
        )
    }
}

/** Карточка сохранённого эпизода: кадр 16:9, название тайтла и номер. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SavedEpisodeCard(
    episode: SavedEpisode,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .width(196.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Ecchi.Surface)
            .combinedClickable(onLongClick = onLongClick, onClick = onClick)
    ) {
        Box {
            RemoteImage(
                episode.thumb,
                episode.key,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
                fallbackUrl = episode.poster,
            )
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Ecchi.Accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ri_play_fill), null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                episode.titleName,
                color = Ecchi.Paper,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(stringResource(R.string.episode_n, episode.number), color = Ecchi.Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun CreatePlaylistDialog(onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Ecchi.SurfaceHigh,
        title = { Text(stringResource(R.string.playlist_new)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.playlist_name)) },
            )
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.action_create))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun TitleGrid(
    header: @Composable () -> Unit,
    titles: List<Title>,
    emptyText: String?,
    onOpen: (Title) -> Unit,
    onLongPress: (Title) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(Ecchi.Ink),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = NAV_BAR_SPACE + 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
            Column(Modifier.statusBarsPadding()) {
                header()
                Spacer(Modifier.height(4.dp))
            }
        }
        if (titles.isEmpty() && emptyText != null) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                Text(emptyText, color = Ecchi.Muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 40.dp))
            }
        }
        items(titles, key = { it.id }, contentType = { "poster" }) { t ->
            PosterCard(
                t,
                onClick = { onOpen(t) },
                modifier = Modifier.animateItem().aspectRatio(0.7f),
                onLongClick = { onLongPress(t) },
            )
        }
    }
}

@Composable
fun ScreenTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.headlineMedium,
        color = Ecchi.Paper,
        modifier = Modifier.padding(top = 16.dp, bottom = 14.dp),
    )
}
