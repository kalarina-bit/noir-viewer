package cc.skysparkle.ecchi.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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

@Composable
fun FavoritesScreen(
    titles: List<Title>,
    favorites: Set<String>,
    playlists: List<Playlist>,
    onOpen: (Title) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onUpdatePlaylist: (String, Set<String>) -> Unit,
    onDeletePlaylist: (String) -> Unit,
) {
    val favs = remember(titles, favorites) { titles.filter { it.id in favorites } }
    var activeId by rememberSaveable { mutableStateOf<String?>(null) }
    var createDialog by rememberSaveable { mutableStateOf(false) }
    var editDialog by rememberSaveable { mutableStateOf(false) }
    val active = playlists.firstOrNull { it.id == activeId }
    val visible = if (active != null) favs.filter { it.id in active.titleIds } else favs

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
                    GlassIconButton(R.drawable.ri_edit_line, stringResource(R.string.playlist_edit), { editDialog = true })
                    Spacer(Modifier.width(8.dp))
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
            Spacer(Modifier.height(10.dp))
            Text(titlesCount(visible.size), color = Ecchi.Dim, fontSize = 12.sp)
        },
        titles = visible,
        emptyText = stringResource(if (active != null) R.string.playlist_empty else R.string.favorites_empty),
        onOpen = onOpen,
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
    if (editDialog && active != null) {
        EditPlaylistDialog(
            playlist = active,
            favorites = favs,
            onSave = {
                onUpdatePlaylist(active.id, it)
                editDialog = false
            },
            onDismiss = { editDialog = false },
        )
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
private fun EditPlaylistDialog(
    playlist: Playlist,
    favorites: List<Title>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by rememberSaveable(playlist.id) { mutableStateOf(playlist.titleIds) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Ecchi.SurfaceHigh,
        title = { Text(playlist.name) },
        text = {
            if (favorites.isEmpty()) {
                Text(stringResource(R.string.playlist_need_favorites))
            } else {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(favorites.size, key = { favorites[it].id }) { index ->
                        val title = favorites[index]
                        val checked = title.id in selected
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { selected = if (checked) selected - title.id else selected + title.id }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { selected = if (it) selected + title.id else selected - title.id },
                                colors = CheckboxDefaults.colors(checkedColor = Ecchi.Accent),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(title.title, color = Ecchi.Paper, maxLines = 2)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selected) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun TitleGrid(
    header: @Composable () -> Unit,
    titles: List<Title>,
    emptyText: String,
    onOpen: (Title) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(Ecchi.Ink),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 128.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
            Column(Modifier.statusBarsPadding()) {
                header()
                Spacer(Modifier.height(4.dp))
            }
        }
        if (titles.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                Text(emptyText, color = Ecchi.Muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 40.dp))
            }
        }
        items(titles, key = { it.id }, contentType = { "poster" }) { t ->
            PosterCard(t, onClick = { onOpen(t) }, modifier = Modifier.animateItem().aspectRatio(0.7f))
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
