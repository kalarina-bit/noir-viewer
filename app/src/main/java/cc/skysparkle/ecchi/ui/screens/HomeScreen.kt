package cc.skysparkle.ecchi.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.skysparkle.ecchi.R
import cc.skysparkle.ecchi.data.Title
import cc.skysparkle.ecchi.ui.components.BrandMark
import cc.skysparkle.ecchi.ui.components.Dots
import cc.skysparkle.ecchi.ui.components.PillButton
import cc.skysparkle.ecchi.ui.components.PosterShelf
import cc.skysparkle.ecchi.ui.components.RatingBadge
import cc.skysparkle.ecchi.ui.components.RemoteImage
import cc.skysparkle.ecchi.ui.components.SectionHeader
import cc.skysparkle.ecchi.ui.components.SkeletonBox
import cc.skysparkle.ecchi.ui.components.mix
import cc.skysparkle.ecchi.ui.theme.Ecchi
import kotlin.math.absoluteValue

@Composable
fun HomeScreen(
    titles: List<Title>,
    loading: Boolean,
    error: String?,
    onOpen: (Title) -> Unit,
    onGenre: (String, String?) -> Unit,
    onRetry: () -> Unit,
    onSave: (Title) -> Unit,
) {
    val featured = remember(titles) { titles.take(6) }
    val genreSections = remember(titles) {
        titles.flatMap { it.genres }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)
            .map { (genre, _) -> genre to titles.filter { genre in it.genres }.take(12) }
            .filter { it.second.size > 1 }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(Ecchi.Ink),
        contentPadding = PaddingValues(bottom = 128.dp),
    ) {
        item(key = "header", contentType = "header") {
            Row(
                Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandMark(Modifier.weight(1f))
            }
        }
        if (error != null) {
            item(key = "error", contentType = "error") { ErrorBlock(error, onRetry, compact = titles.isNotEmpty()) }
        }

        when {
            loading && titles.isEmpty() -> item(key = "loading", contentType = "loading") { HomeSkeleton() }

            titles.isEmpty() && error == null -> item(key = "empty", contentType = "empty") {
                Text(
                    stringResource(R.string.catalog_empty),
                    color = Ecchi.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                )
            }

            else -> {
                item(key = "featured", contentType = "featured") {
                    // Ключ по id, а не по всему списку: догрузка эпизодов не сбрасывает карусель.
                    key(featured.map { it.id }) { FeaturedCarousel(featured, onOpen, onSave) }
                    Spacer(Modifier.height(24.dp))
                }
                item(key = "new", contentType = "shelf") {
                    Column(Modifier.animateItem()) {
                    SectionHeader(stringResource(R.string.section_new))
                    Spacer(Modifier.height(10.dp))
                    PosterShelf(titles, onOpen, onLongPress = onSave)
                    }
                }
                genreSections.forEach { (genre, genreTitles) ->
                    item(key = "genre:$genre", contentType = "shelf") {
                      Column(Modifier.animateItem()) {
                        Spacer(Modifier.height(20.dp))
                        SectionHeader(
                            genre,
                            action = stringResource(R.string.action_all),
                            onAction = { onGenre(genre, genreTitles.firstNotNullOfOrNull { it.genreUrls[genre] }) },
                        )
                        Spacer(Modifier.height(10.dp))
                        PosterShelf(genreTitles, onOpen, onLongPress = onSave)
                      }
                    }
                }
            }
        }
    }
}

/** Карусель с увеличенной центральной карточкой; название и жанры — под ней, как в референсе. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeaturedCarousel(items: List<Title>, onOpen: (Title) -> Unit, onSave: (Title) -> Unit) {
    if (items.isEmpty()) return
    val pager = rememberPagerState { items.size }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 64.dp),
            pageSpacing = 4.dp,
            beyondViewportPageCount = 1,
            key = { items[it].id },
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp),
        ) { page ->
            val t = items[page]
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction)
                            .absoluteValue
                            .coerceIn(0f, 1f)
                        val s = mix(1f, 0.86f, offset)
                        scaleX = s
                        scaleY = s
                        alpha = mix(1f, 0.5f, offset)
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .combinedClickable(onLongClick = { onSave(t) }) { onOpen(t) }
            ) {
                RemoteImage(t.poster, t.id, Modifier.matchParentSize(), fallbackUrl = t.backdrop)
                Box(
                    Modifier
                        .matchParentSize()
                        .background(Brush.verticalGradient(0.7f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f)))
                )
                if (t.rating > 0) RatingBadge(t.rating, Modifier.align(Alignment.TopEnd).padding(14.dp))
            }
        }
        val current = items.getOrNull(pager.currentPage)
        if (current != null) {
            Spacer(Modifier.height(18.dp))
            // Название и жанры плавно сменяются вместе с карточкой.
            AnimatedContent(
                targetState = current,
                transitionSpec = {
                    (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 4 }) togetherWith fadeOut(tween(160))
                },
                contentKey = { it.id },
                label = "featuredTitle",
            ) { title ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        title.title,
                        color = Ecchi.Paper,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    val subtitle = listOfNotNull(
                        title.year.takeIf { it > 0 }?.toString(),
                        title.genres.take(3).joinToString(", ").ifBlank { null },
                    ).joinToString("  ·  ")
                    if (subtitle.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(subtitle, color = Ecchi.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Dots(items.size, pager.currentPage)
        }
    }
}

/** Скелет главной, пока каталог грузится: карусель, подпись и две полки. */
@Composable
private fun HomeSkeleton() {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        SkeletonBox(
            Modifier
                .padding(horizontal = 64.dp)
                .fillMaxWidth()
                .height(340.dp),
            radius = 28.dp,
        )
        Spacer(Modifier.height(18.dp))
        SkeletonBox(Modifier.width(180.dp).height(22.dp), radius = 8.dp)
        Spacer(Modifier.height(8.dp))
        SkeletonBox(Modifier.width(140.dp).height(12.dp), radius = 6.dp)
        repeat(2) {
            Spacer(Modifier.height(28.dp))
            SkeletonBox(
                Modifier
                    .padding(horizontal = 20.dp)
                    .align(Alignment.Start)
                    .width(110.dp)
                    .height(16.dp),
                radius = 6.dp,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(4) { SkeletonBox(Modifier.width(124.dp).height(180.dp)) }
            }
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
        Text(message, color = Ecchi.Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        PillButton(stringResource(R.string.action_retry), onRetry, primary = false, height = 40.dp)
    }
}
