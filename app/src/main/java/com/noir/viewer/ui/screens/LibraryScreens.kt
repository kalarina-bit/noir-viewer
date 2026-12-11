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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
fun SearchScreen(state: UiState, onSearch: (String) -> Unit, onOpen: (Title) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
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
    val visibleResults = if (state.searchQuery == query.trim()) state.searchResults else results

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
            Text(
                when {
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
fun FavoritesScreen(state: UiState, onOpen: (Title) -> Unit) {
    val favs = remember(state.titles, state.favorites) { state.titles.filter { it.id in state.favorites } }
    TitleGrid(
        header = {
            ScreenTitle("ИЗБРАННОЕ")
            Text("${favs.size} тайтлов", color = Noir.Dim, fontSize = 12.sp)
        },
        titles = favs,
        emptyText = "Нажмите ♡ на странице тайтла, чтобы добавить его сюда",
        onOpen = onOpen,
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
