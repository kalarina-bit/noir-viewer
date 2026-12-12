package com.noir.viewer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noir.viewer.data.Title
import com.noir.viewer.ui.UiState
import com.noir.viewer.ui.components.Dots
import com.noir.viewer.ui.components.GlassIconButton
import com.noir.viewer.ui.components.MonoImage
import com.noir.viewer.ui.components.PillButton
import com.noir.viewer.ui.components.PosterCard
import com.noir.viewer.ui.components.SectionHeader
import com.noir.viewer.ui.components.mix
import com.noir.viewer.ui.theme.Noir
import kotlin.math.absoluteValue

@Composable
fun HomeScreen(
    state: UiState,
    onOpen: (Title) -> Unit,
    onSearch: () -> Unit,
    onGenre: (String, String?) -> Unit,
    onRetry: () -> Unit,
) {
    val titles = state.titles
    val featured = remember(titles) { titles.take(6) }
    val genreSections = remember(titles) {
        val counts = mutableMapOf<String, Int>()
        titles.forEach { title ->
            val genres = (title.tags + title.genre)
                .flatMap { it.split(",").map(String::trim) }
                .filter(String::isNotBlank)
                .distinct()
            genres.forEach { genre -> counts[genre] = (counts[genre] ?: 0) + 1 }
        }
        counts.entries
            .sortedByDescending { it.value }
            .take(6)
            .map { (genre, _) ->
                genre to titles.filter { title ->
                    title.genre.contains(genre, ignoreCase = true) ||
                        title.tags.any { it.contains(genre, ignoreCase = true) }
                }.take(12)
            }.filter { it.second.isNotEmpty() }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(Noir.Ink),
        contentPadding = PaddingValues(bottom = 128.dp),
    ) {
        item {
            Row(
                Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "NOIR",
                        color = Noir.Paper,
                        fontFamily = Noir.Condensed,
                        fontSize = 30.sp,
                        letterSpacing = 2.sp,
                    )
                    Text(
                        "WATCH HENTAI",
                        color = Noir.Dim,
                        fontSize = 9.sp,
                        letterSpacing = 1.5.sp,
                    )
                }
                Spacer(Modifier.weight(1f))
                GlassIconButton(Icons.Filled.Refresh, "Обновить", onRetry)
                Spacer(Modifier.width(8.dp))
                GlassIconButton(Icons.Filled.Search, "Поиск", onSearch)
            }
        }
        if (state.error != null) {
            item { ErrorBlock(state.error, onRetry, compact = state.titles.isNotEmpty()) }
        }

        when {
            state.loading && state.titles.isEmpty() -> item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator(color = Noir.Paper, strokeWidth = 2.dp) }
            }

            titles.isEmpty() && state.error == null -> item {
                Text(
                    "Каталог временно пуст. Попробуйте обновить позже.",
                    color = Noir.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                )
            }

            titles.isNotEmpty() -> {
                item {
                    key(titles) { FeaturedCarousel(featured, onOpen) }
                    Spacer(Modifier.height(20.dp))
                }
                item {
                    SectionHeader("Каталог", action = "Поиск", onAction = onSearch)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(titles, key = { it.id }) { t ->
                            PosterCard(
                                t,
                                onClick = { onOpen(t) },
                                modifier = Modifier.size(width = 124.dp, height = 176.dp),
                                compact = true,
                            )
                        }
                    }
                }
                genreSections.forEach { (genre, genreTitles) ->
                    item {
                        Spacer(Modifier.height(16.dp))
                        SectionHeader(
                            genre,
                            action = "Все ${genreTitles.size}",
                            onAction = {
                                val genreUrl = genreTitles.firstNotNullOfOrNull { it.genreUrls[genre] }
                                onGenre(genre, genreUrl)
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(genreTitles, key = { it.id }) { title ->
                                PosterCard(
                                    title,
                                    onClick = { onOpen(title) },
                                    modifier = Modifier.size(width = 124.dp, height = 176.dp),
                                    compact = true,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Карусель с увеличенной центральной карточкой и соседями по бокам. */
@Composable
private fun FeaturedCarousel(items: List<Title>, onOpen: (Title) -> Unit) {
    if (items.isEmpty()) return
    val pager = rememberPagerState { items.size }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 64.dp),
            pageSpacing = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
        ) { page ->
            val t = items[page]
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction)
                            .absoluteValue
                            .coerceIn(0f, 1f)
                        val s = mix(1f, 0.84f, offset)
                        scaleX = s
                        scaleY = s
                        alpha = mix(1f, 0.45f, offset)
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .clickable { onOpen(t) }
            ) {
                MonoImage(t.poster, t.id, Modifier.matchParentSize())
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f))
                        )
                )
                Text(
                    t.title.uppercase(),
                    color = Noir.Paper,
                    fontFamily = Noir.Condensed,
                    fontSize = 34.sp,
                    lineHeight = 32.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                )
            }
        }
        val current = items.getOrNull(pager.currentPage)
        if (current != null) {
            Spacer(Modifier.height(18.dp))
            Text(current.title, color = Noir.Paper, fontSize = 26.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(current.genre, color = Noir.Muted, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            Dots(items.size, pager.currentPage)
        }
    }
}

@Composable
fun ErrorBlock(message: String, onRetry: () -> Unit, compact: Boolean = false) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = if (compact) 8.dp else 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Не удалось загрузить каталог: $message",
            color = Noir.Muted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        PillButton("Повторить", onRetry, primary = false)
    }
}
