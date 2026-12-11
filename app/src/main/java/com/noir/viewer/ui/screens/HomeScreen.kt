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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.noir.viewer.ui.components.ChipRow
import com.noir.viewer.ui.components.Dots
import com.noir.viewer.ui.components.GlassIconButton
import com.noir.viewer.ui.components.MonoImage
import com.noir.viewer.ui.components.PillButton
import com.noir.viewer.ui.components.PosterCard
import com.noir.viewer.ui.components.SectionHeader
import com.noir.viewer.ui.components.mix
import com.noir.viewer.ui.theme.Noir
import kotlin.math.absoluteValue

private const val ALL = "Все"

@Composable
fun HomeScreen(
    state: UiState,
    onOpen: (Title) -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit,
) {
    var category by rememberSaveable { mutableStateOf(ALL) }
    val categories = remember(state.titles) {
        listOf(ALL) + state.titles.map { it.category }.filter { it.isNotBlank() }.distinct()
    }
    val filtered = remember(state.titles, category) {
        if (category == ALL) state.titles else state.titles.filter { it.category == category }
    }
    val featured = remember(filtered) { filtered.sortedByDescending { it.rating }.take(6) }
    val fresh = remember(filtered) { filtered.sortedByDescending { it.year } }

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
                Text(
                    "NOIR",
                    color = Noir.Paper,
                    fontFamily = Noir.Condensed,
                    fontSize = 30.sp,
                    letterSpacing = 2.sp,
                )
                Spacer(Modifier.weight(1f))
                GlassIconButton(Icons.Filled.Refresh, "Обновить", onRetry)
                Spacer(Modifier.width(8.dp))
                GlassIconButton(Icons.Filled.Search, "Поиск", onSearch)
            }
        }
        item {
            ChipRow(categories, category, { category = it })
            Spacer(Modifier.height(20.dp))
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

            filtered.isEmpty() && state.error == null -> item {
                Text(
                    "Каталог пуст. Добавьте тайтлы в catalog.json или укажите источник в профиле.",
                    color = Noir.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                )
            }

            filtered.isNotEmpty() -> {
                item {
                    key(category) { FeaturedCarousel(featured, onOpen) }
                    Spacer(Modifier.height(32.dp))
                }
                item {
                    SectionHeader("Для вас", action = "Все", onAction = onSearch)
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(filtered, key = { it.id }) { t ->
                            PosterCard(
                                t,
                                onClick = { onOpen(t) },
                                modifier = Modifier.size(width = 150.dp, height = 214.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                }
                item {
                    SectionHeader("Новое")
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(fresh, key = { it.id }) { t ->
                            PosterCard(
                                t,
                                onClick = { onOpen(t) },
                                modifier = Modifier.size(width = 264.dp, height = 150.dp),
                                wide = true,
                            )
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
                .height(380.dp),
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
