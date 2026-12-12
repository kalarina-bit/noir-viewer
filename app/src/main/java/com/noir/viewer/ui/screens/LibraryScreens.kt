package com.noir.viewer.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noir.viewer.data.Title
import com.noir.viewer.ui.UiState
import com.noir.viewer.ui.components.PosterCard
import com.noir.viewer.ui.theme.Noir
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    state: UiState,
    onSearch: (String) -> Unit,
    onGenreSelected: (String?, String?) -> Unit,
    onOpen: (Title) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val selectedGenre = state.genreFilter.orEmpty()
    LaunchedEffect(selectedGenre) {
        query = ""
    }
    LaunchedEffect(query) {
        delay(300)
        onSearch(query)
    }
    val results = remember(state.titles, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) state.titles
        else state.titles.filter { t ->
            t.title.lowercase().contains(q) ||
                t.genre.lowercase().contains(q) ||
                t.category.lowercase().contains(q) ||
                t.tags.any { it.lowercase().contains(q) }
        }
    }
    val searchedResults = when {
        selectedGenre.isNotEmpty() ->
            if (state.genreResultsFor == selectedGenre) state.genreResults else emptyList()
        query.isBlank() -> results
        state.searchQuery == query.trim() -> state.searchResults
        else -> results
    }
    val genres = remember(state.titles) {
        state.titles.flatMap { title ->
            (title.tags + title.genre).flatMap { it.split(",").map(String::trim) }
        }.filter(String::isNotBlank).distinct().sorted()
    }
    val visibleResults = if (
        selectedGenre.isNotEmpty() &&
        state.genreResultsFor == selectedGenre
    ) {
        searchedResults
    } else {
        searchedResults.filter { title ->
            selectedGenre.isEmpty() ||
                title.genre.contains(selectedGenre, ignoreCase = true) ||
                title.tags.any { it.contains(selectedGenre, ignoreCase = true) }
        }
    }

    TitleGrid(
        header = {
            ScreenTitle("ПОИСК")
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Noir.Surface)
                    .border(1.dp, Noir.Line, RoundedCornerShape(50))
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, null, tint = Noir.Muted, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Название, жанр, тег", color = Noir.Dim, fontSize = 15.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Noir.Paper, fontSize = 15.sp),
                        cursorBrush = SolidColor(Noir.Paper),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Filled.Close,
                        "Очистить",
                        tint = Noir.Muted,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { query = "" },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (genres.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                ) {
                    item {
                        CompactChip(
                            selected = selectedGenre.isEmpty(),
                            onClick = { onGenreSelected(null, null) },
                            label = "Все",
                        )
                    }
                    lazyItems(genres) { genre ->
                        CompactChip(
                            selected = selectedGenre == genre,
                            onClick = {
                                val genreUrl = state.titles.firstNotNullOfOrNull { it.genreUrls[genre] }
                                onGenreSelected(
                                    if (selectedGenre == genre) null else genre,
                                    if (selectedGenre == genre) null else genreUrl,
                                )
                            },
                            label = genre,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Text(
                when {
                    selectedGenre.isNotEmpty() && state.genreLoading -> "Загружаем жанр…"
                    selectedGenre.isNotEmpty() && state.genreError != null -> state.genreError
                    state.searchQuery == query.trim() && state.searchLoading -> "Поиск…"
                    state.searchQuery == query.trim() && state.searchError != null -> state.searchError
                    else -> "Найдено: ${visibleResults.size}"
                },
                color = Noir.Dim,
                fontSize = 12.sp,
            )
        },
        titles = visibleResults,
        emptyText = "Ничего не найдено",
        onOpen = onOpen,
    )
}

@Composable
private fun CompactChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) Noir.Paper else Noir.Surface)
            .border(1.dp, if (selected) Noir.Paper else Noir.Line, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = if (selected) Noir.Ink else Noir.Muted,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun FavoritesScreen(
    state: UiState,
    onOpen: (Title) -> Unit,
    onCreatePlaylist: (String, Set<String>) -> Unit,
    onUpdatePlaylist: (String, Set<String>) -> Unit,
    onDeletePlaylist: (String) -> Unit,
) {
    val favs = remember(state.titles, state.favorites) {
        state.titles.filter { it.id in state.favorites }
    }
    var createDialog by rememberSaveable { mutableStateOf(false) }
    var playlistName by rememberSaveable { mutableStateOf("") }
    var editPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var editDialog by rememberSaveable { mutableStateOf(false) }
    var selectedIds by rememberSaveable { mutableStateOf(setOf<String>()) }
    val activePlaylist = state.playlists.firstOrNull { it.id == editPlaylistId }
    val visibleTitles = when {
        activePlaylist != null -> favs.filter { it.id in activePlaylist.titleIds }
        else -> favs
    }

    TitleGrid(
        header = {
            ScreenTitle("ИЗБРАННОЕ")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                androidx.compose.material3.Button(
                    onClick = { createDialog = true },
                ) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Плейлист")
                }
                if (activePlaylist != null) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            onDeletePlaylist(activePlaylist.id)
                            editPlaylistId = null
                        },
                    ) {
                        Icon(Icons.Filled.Delete, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Удалить")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    CompactChip(
                        selected = activePlaylist == null,
                        onClick = { editPlaylistId = null },
                        label = "Все",
                    )
                }
                lazyItems(state.playlists) { playlist ->
                    CompactChip(
                        selected = activePlaylist?.id == playlist.id,
                        onClick = { editPlaylistId = playlist.id },
                        label = playlist.name,
                    )
                }
            }
            if (activePlaylist != null) {
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        selectedIds = activePlaylist.titleIds
                        editDialog = true
                    },
                ) {
                    Text("Изменить список")
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("${visibleTitles.size} тайтлов", color = Noir.Dim, fontSize = 11.sp)
        },
        titles = visibleTitles,
        emptyText = if (activePlaylist != null) {
            "Плейлист пуст — нажмите «Изменить список», чтобы добавить тайтлы"
        } else {
            "Нажмите ♡ на странице тайтла, чтобы добавить его сюда"
        },
        onOpen = onOpen,
    )

    if (createDialog) {
        AlertDialog(
            onDismissRequest = { createDialog = false },
            title = { Text("Новый плейлист") },
            text = {
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    singleLine = true,
                    label = { Text("Название") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreatePlaylist(playlistName, emptySet())
                        playlistName = ""
                        createDialog = false
                    },
                ) { Text("Создать") }
            },
            dismissButton = {
                TextButton(onClick = { createDialog = false }) { Text("Отмена") }
            },
        )
    }

    if (editDialog && activePlaylist != null) {
        AlertDialog(
            onDismissRequest = { editDialog = false },
            title = { Text(activePlaylist.name) },
            text = {
                if (favs.isEmpty()) {
                    Text("Сначала добавьте тайтлы в избранное")
                } else {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    ) {
                        favs.forEach { title ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedIds = if (title.id in selectedIds) {
                                            selectedIds - title.id
                                        } else {
                                            selectedIds + title.id
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = title.id in selectedIds,
                                    onCheckedChange = { checked ->
                                        selectedIds = if (checked) selectedIds + title.id
                                        else selectedIds - title.id
                                    },
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(title.title, color = Noir.Paper, maxLines = 2)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdatePlaylist(activePlaylist.id, selectedIds)
                        editDialog = false
                    },
                ) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { editDialog = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun TitleGrid(
    header: @Composable () -> Unit,
    titles: List<Title>,
    emptyText: String,
    onOpen: (Title) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .background(Noir.Ink),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 128.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.statusBarsPadding()) {
                header()
                Spacer(Modifier.height(8.dp))
            }
        }
        if (titles.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(emptyText, color = Noir.Muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 40.dp))
            }
        }
        items(titles, key = { it.id }) { t ->
            PosterCard(t, onClick = { onOpen(t) }, modifier = Modifier.aspectRatio(0.7f))
        }
    }
}

@Composable
fun ScreenTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.displayLarge,
        color = Noir.Paper,
        modifier = Modifier.padding(top = 16.dp, bottom = 16.dp),
    )
}
