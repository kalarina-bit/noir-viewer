package com.noir.viewer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noir.viewer.data.Episode
import com.noir.viewer.data.Title
import com.noir.viewer.ui.components.CountTabs
import com.noir.viewer.ui.components.GlassIconButton
import com.noir.viewer.ui.components.MonoImage
import com.noir.viewer.ui.components.PillButton
import com.noir.viewer.ui.components.StatRow
import com.noir.viewer.ui.theme.Noir
import java.util.Locale

@Composable
fun DetailsScreen(
    title: Title,
    isFavorite: Boolean,
    isLoading: Boolean,
    loadError: String?,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onGenre: (String, String?) -> Unit,
    onPlay: (episodeIndex: Int) -> Unit,
    onOpenGallery: (imageIndex: Int) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(Noir.Ink)
    ) {
        // Обложка с кнопкой воспроизведения и крупным заголовком
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(440.dp)
            ) {
                MonoImage(title.backdrop ?: title.poster, title.id + "-wide", Modifier.matchParentSize())
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.55f),
                                0.25f to Color.Transparent,
                                0.6f to Color.Transparent,
                                1f to Noir.Ink,
                            )
                        )
                )
                Row(
                    Modifier
                        .statusBarsPadding()
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Назад", onBack)
                    Spacer(Modifier.weight(1f))
                    GlassIconButton(
                        if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        "Избранное",
                        onToggleFavorite,
                    )
                }
                if (title.episodes.isNotEmpty()) {
                    GlassIconButton(
                        Icons.Filled.PlayArrow,
                        "Смотреть",
                        { onPlay(0) },
                        modifier = Modifier.align(Alignment.Center),
                        size = 64.dp,
                    )
                }
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp)
                ) {
                    Text(
                        listOf(title.category, title.genre).filter { it.isNotBlank() }.joinToString("  ·  ").uppercase(),
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        color = Noir.Muted,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        title.title.uppercase(),
                        style = androidx.compose.material3.MaterialTheme.typography.displayLarge,
                        color = Noir.Paper,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Статистика
        item {
            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = Noir.Line, modifier = Modifier.padding(horizontal = 20.dp))
            StatRow(
                listOf(
                    (if (title.year > 0) title.year.toString() else "—") to "год",
                    (if (title.rating > 0) String.format(Locale.US, "%.1f", title.rating) else "—") to "рейтинг",
                    title.duration.ifBlank { "—" } to "время",
                ),
                Modifier.padding(vertical = 16.dp),
            )
            HorizontalDivider(color = Noir.Line, modifier = Modifier.padding(horizontal = 20.dp))
        }

        // Действия
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PillButton(
                    if (title.episodes.isEmpty() && isLoading) "Загрузка…" else "Смотреть",
                    { if (title.episodes.isNotEmpty()) onPlay(0) },
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.PlayArrow,
                )
                PillButton(
                    if (isFavorite) "В избранном" else "В избранное",
                    onToggleFavorite,
                    modifier = Modifier.weight(1f),
                    primary = false,
                    icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                )
            }
        }

        // Описание и теги
        item {
            if (title.description.isNotBlank()) {
                Text(
                    title.description,
                    color = Noir.Muted,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    maxLines = if (expanded) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .clickable { expanded = !expanded },
                )
            }
            val tags = (title.tags + title.genre)
                .flatMap { it.split(",").map(String::trim) }
                .filter(String::isNotBlank)
                .distinct()
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(tags) { tag ->
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Noir.Surface)
                                .clickable { onGenre(tag, title.genreUrls[tag]) }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                        ) {
                            Text("#$tag", color = Noir.Muted, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
            CountTabs(
                listOf("Эпизоды" to title.episodes.size, "Галерея" to title.gallery.size),
                selected = tab,
                onSelect = { tab = it },
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(12.dp))
        }

        if (tab == 0) {
            if (title.episodes.isEmpty()) {
                item {
                    EmptyNote(
                        when {
                            isLoading -> "Загружаем эпизоды…"
                            loadError != null -> loadError
                            else -> "Эпизодов пока нет"
                        }
                    )
                }
            }
            itemsIndexed(title.episodes) { index, ep ->
                EpisodeRow(title, ep) { onPlay(index) }
            }
        } else {
            if (title.gallery.isEmpty()) item { EmptyNote("Изображений пока нет") }
            val rows = title.gallery.withIndex().chunked(3)
            itemsIndexed(rows) { _, row ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { (i, url) ->
                        MonoImage(
                            url,
                            "${title.id}-g$i",
                            Modifier
                                .weight(1f)
                                .aspectRatio(0.75f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenGallery(i) },
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        item { Spacer(Modifier.navigationBarsPadding().height(32.dp)) }
    }
}

@Composable
private fun EpisodeRow(title: Title, ep: Episode, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Эпизод ${ep.number}", color = Noir.Muted, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                ep.title,
                color = Noir.Paper,
                fontSize = 17.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (ep.date.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(ep.date, color = Noir.Dim, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(16.dp))
        Box(
            Modifier
                .size(112.dp)
                .clip(RoundedCornerShape(16.dp))
        ) {
            MonoImage(ep.thumb, "${title.id}-e${ep.number}", Modifier.matchParentSize())
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Noir.Scrim),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    Icons.Filled.PlayArrow,
                    null,
                    tint = Noir.Paper,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun EmptyNote(text: String) {
    Text(
        text,
        color = Noir.Dim,
        fontSize = 14.sp,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
    )
}
