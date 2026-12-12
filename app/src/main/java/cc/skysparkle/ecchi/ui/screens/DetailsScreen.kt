package cc.skysparkle.ecchi.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.skysparkle.ecchi.R
import cc.skysparkle.ecchi.data.Episode
import cc.skysparkle.ecchi.data.Title
import cc.skysparkle.ecchi.ui.components.ChipRow
import cc.skysparkle.ecchi.ui.components.GlassIconButton
import cc.skysparkle.ecchi.ui.components.NAV_BAR_SPACE
import cc.skysparkle.ecchi.ui.components.PillButton
import cc.skysparkle.ecchi.ui.components.RemoteImage
import cc.skysparkle.ecchi.ui.components.StatRow
import cc.skysparkle.ecchi.ui.components.formatRating
import cc.skysparkle.ecchi.ui.theme.Ecchi

@Composable
fun DetailsScreen(
    title: Title,
    isFavorite: Boolean,
    isLoading: Boolean,
    loadError: String?,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSave: () -> Unit,
    onGenre: (String, String?) -> Unit,
    onPlay: (episodeIndex: Int) -> Unit,
) {
    var expanded by rememberSaveable(title.id) { mutableStateOf(false) }
    val hasEpisodes = title.episodes.isNotEmpty()
    val listState = rememberLazyListState()

    // Сердце «подпрыгивает», когда тайтл добавляют в избранное или убирают из него.
    val heartScale = remember { Animatable(1f) }
    var favoriteSeen by remember { mutableStateOf(isFavorite) }
    LaunchedEffect(isFavorite) {
        if (favoriteSeen != isFavorite) {
            favoriteSeen = isFavorite
            heartScale.animateTo(1.35f, tween(110))
            heartScale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
        }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(Ecchi.Ink),
        state = listState,
    ) {
        // Обложка: назад и избранное сверху, крупное название снизу.
        item(key = "hero") {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .clipToBounds()
            ) {
                // Обложка уезжает медленнее списка — лёгкий параллакс.
                RemoteImage(
                    title.poster,
                    title.id,
                    Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            if (listState.firstVisibleItemIndex == 0) {
                                translationY = listState.firstVisibleItemScrollOffset * 0.45f
                            }
                        },
                    fallbackUrl = title.backdrop,
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.5f),
                                0.25f to Color.Transparent,
                                0.55f to Color.Transparent,
                                1f to Ecchi.Ink,
                            )
                        )
                )
                Row(
                    Modifier
                        .statusBarsPadding()
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    GlassIconButton(R.drawable.ri_arrow_left_s_line, stringResource(R.string.action_back), onBack)
                    Spacer(Modifier.weight(1f))
                    GlassIconButton(
                        if (isFavorite) R.drawable.ri_heart_3_fill else R.drawable.ri_heart_3_line,
                        stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
                        onToggleFavorite,
                        tint = if (isFavorite) Ecchi.Accent else Ecchi.Paper,
                        iconScale = { heartScale.value },
                    )
                    Spacer(Modifier.width(8.dp))
                    GlassIconButton(
                        R.drawable.ri_play_list_add_line,
                        stringResource(R.string.playlist_add),
                        onSave,
                    )
                }
                Text(
                    title.title.uppercase(),
                    style = MaterialTheme.typography.displayLarge,
                    color = Ecchi.Paper,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp),
                )
            }
        }

        // Только те показатели, которые реально есть у тайтла.
        item(key = "stats") {
            val stats = listOfNotNull(
                title.year.takeIf { it > 0 }?.let { it.toString() to stringResource(R.string.stat_year) },
                title.rating.takeIf { it > 0 }?.let { formatRating(it) to stringResource(R.string.stat_rating) },
                title.episodes.size.takeIf { it > 0 }?.let { it.toString() to stringResource(R.string.stat_episodes) },
            )
            if (stats.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = Ecchi.Line, modifier = Modifier.padding(horizontal = 20.dp))
                StatRow(stats, Modifier.padding(vertical = 14.dp))
                HorizontalDivider(color = Ecchi.Line, modifier = Modifier.padding(horizontal = 20.dp))
            }
        }

        item(key = "play") {
            PillButton(
                text = when {
                    hasEpisodes -> stringResource(R.string.action_watch)
                    isLoading -> stringResource(R.string.loading)
                    else -> stringResource(R.string.no_episodes)
                },
                onClick = { if (hasEpisodes) onPlay(0) },
                enabled = hasEpisodes,
                icon = R.drawable.ri_play_fill,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            )
        }

        item(key = "about") {
            if (title.description.isNotBlank()) {
                Text(
                    title.description,
                    color = Ecchi.Muted,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    maxLines = if (expanded) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .animateContentSize()
                        .clickable { expanded = !expanded },
                )
            }
            if (title.genres.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                ChipRow(
                    options = title.genres,
                    selected = { false },
                    onSelect = { onGenre(it, title.genreUrls[it]) },
                )
            }
            Spacer(Modifier.height(28.dp))
            Text(
                stringResource(R.string.section_episodes),
                color = Ecchi.Paper,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(8.dp))
        }

        if (!hasEpisodes) {
            item(key = "empty") {
                EmptyNote(
                    when {
                        isLoading -> stringResource(R.string.loading_episodes)
                        loadError != null -> loadError
                        else -> stringResource(R.string.no_episodes)
                    }
                )
            }
        }
        itemsIndexed(title.episodes, key = { _, ep -> ep.sourceId ?: ep.number }) { index, ep ->
            Box(Modifier.animateItem()) { EpisodeRow(ep, title.id) { onPlay(index) } }
        }

        item(key = "bottom") { Spacer(Modifier.navigationBarsPadding().height(NAV_BAR_SPACE)) }
    }
}

/** Строка эпизода: кадр, подпись и кнопка запуска. */
@Composable
private fun EpisodeRow(ep: Episode, seed: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Ecchi.Surface)
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RemoteImage(
            ep.thumb,
            "$seed:${ep.number}",
            Modifier
                .size(width = 104.dp, height = 58.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(14.dp))
        Text(
            stringResource(R.string.episode_n, ep.number),
            color = Ecchi.Paper,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(50))
                .background(Ecchi.Accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ri_play_fill), null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun EmptyNote(text: String) {
    Text(
        text,
        color = Ecchi.Dim,
        fontSize = 14.sp,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
    )
}
