package com.noir.viewer.ui.screens

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.noir.viewer.data.Episode
import com.noir.viewer.data.Title
import com.noir.viewer.ui.components.GlassIconButton
import com.noir.viewer.ui.components.MonoImage
import com.noir.viewer.ui.theme.Noir

/** Видеоплеер Media3. */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    title: Title,
    episode: Episode?,
    isLoading: Boolean = false,
    error: String? = null,
    relatedTitles: List<Title> = emptyList(),
    onOpenTitle: (Title) -> Unit = {},
    onBack: () -> Unit,
) {
    val url = episode?.video
    val recommendations = remember(relatedTitles, title.id) {
        relatedTitles.filterNot { it.id == title.id }.take(12)
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Noir.Ink),
    ) {
        if (maxWidth >= 840.dp) {
            Row(Modifier.fillMaxSize().statusBarsPadding()) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                ) {
                    PlayerHeader(title, episode, onBack)
                    VideoPlayer(url, isLoading, error, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                    PlayerInformation(title, episode)
                    if (recommendations.isNotEmpty()) {
                        RelatedTitlesRow(recommendations, onOpenTitle)
                    }
                }
                RelatedTitlesSidebar(
                    recommendations = recommendations,
                    onOpenTitle = onOpenTitle,
                    modifier = Modifier
                        .width(320.dp)
                        .fillMaxHeight(),
                )
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState()),
            ) {
                PlayerHeader(title, episode, onBack)
                VideoPlayer(url, isLoading, error, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                PlayerInformation(title, episode)
                if (recommendations.isNotEmpty()) {
                    RelatedTitlesRow(recommendations, onOpenTitle)
                }
            }
        }
    }
}

@Composable
private fun PlayerHeader(title: Title, episode: Episode?, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Назад", onBack)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                title.title,
                color = Noir.Paper,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (episode != null) {
                Text(
                    "Эпизод ${episode.number} · ${episode.title}",
                    color = Noir.Muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayer(
    url: String?,
    isLoading: Boolean,
    error: String?,
    modifier: Modifier = Modifier,
) {
    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        if (url.isNullOrBlank()) {
            Text(
                when {
                    isLoading -> "Загружаем ссылку на видео…"
                    error != null -> error
                    else -> "Для этого эпизода нет прямого видеоисточника."
                },
                color = Noir.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(40.dp),
            )
        } else {
            val context = LocalContext.current
            val exo = remember(url) {
                val httpDataSourceFactory = DefaultHttpDataSource.Factory()
                    .setUserAgent(
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                            "(KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
                    )
                    .setDefaultRequestProperties(mapOf("Referer" to "https://watchhentai.net/"))
                val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
                val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
                ExoPlayer.Builder(context)
                    .setMediaSourceFactory(mediaSourceFactory)
                    .build()
                    .apply {
                        setMediaItem(MediaItem.fromUri(url))
                        prepare()
                        playWhenReady = true
                    }
            }
            DisposableEffect(exo) {
                onDispose { exo.release() }
            }
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exo
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        setBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun PlayerInformation(title: Title, episode: Episode?) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Noir.Surface)
            .padding(18.dp),
    ) {
        Text(
            listOfNotNull(title.title, episode?.let { "Episode ${it.number}" }).joinToString(" — "),
            color = Noir.Paper,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        val metadata = listOfNotNull(
            title.rating.takeIf { it > 0 }?.let { "★ ${"%.1f".format(it)}" },
            title.year.takeIf { it > 0 }?.toString(),
            episode?.date?.takeIf(String::isNotBlank),
        )
        if (metadata.isNotEmpty()) {
            Text(metadata.joinToString("  ·  "), color = Noir.Muted, fontSize = 13.sp)
        }
        val tags = (title.tags + title.genre)
            .flatMap { it.split(",").map(String::trim) }
            .filter(String::isNotBlank)
            .distinct()
        if (tags.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            ) {
                tags.forEach { tag ->
                    Text(
                        tag,
                        color = Noir.Muted,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Noir.SurfaceHigh)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
        if (title.description.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(title.description, color = Noir.Muted, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun RelatedTitlesRow(titles: List<Title>, onOpenTitle: (Title) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            "Другие серии",
            color = Noir.Paper,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
        ) {
            items(titles, key = { it.id }) { related ->
                RelatedTitleCard(
                    title = related,
                    onClick = { onOpenTitle(related) },
                    modifier = Modifier.width(132.dp),
                )
            }
        }
    }
}

@Composable
private fun RelatedTitlesSidebar(
    recommendations: List<Title>,
    onOpenTitle: (Title) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.background(Noir.Surface).padding(horizontal = 12.dp)) {
        Text(
            "Другие серии",
            color = Noir.Paper,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(vertical = 16.dp),
        )
        LazyColumn(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            items(recommendations, key = { it.id }) { related ->
                RelatedTitleCard(
                    title = related,
                    onClick = { onOpenTitle(related) },
                    modifier = Modifier.fillMaxWidth(),
                    horizontal = true,
                )
            }
        }
    }
}

@Composable
private fun RelatedTitleCard(
    title: Title,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontal: Boolean = false,
) {
    if (horizontal) {
        Row(
            modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoImage(
                title.poster,
                title.id,
                Modifier.size(width = 72.dp, height = 96.dp).clip(RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title.title, color = Noir.Paper, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(5.dp))
                Text(
                    listOfNotNull(
                        title.rating.takeIf { it > 0 }?.let { "★ ${"%.1f".format(it)}" },
                        title.year.takeIf { it > 0 }?.toString(),
                    ).joinToString("  ·  "),
                    color = Noir.Muted,
                    fontSize = 11.sp,
                )
            }
        }
    } else {
        Column(
            modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick),
        ) {
            MonoImage(
                title.poster,
                title.id,
                Modifier.fillMaxWidth().aspectRatio(0.82f).clip(RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.height(6.dp))
            Text(title.title, color = Noir.Paper, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    title.rating.takeIf { it > 0 }?.let { "★ ${"%.1f".format(it)}" },
                    title.year.takeIf { it > 0 }?.toString(),
                ).joinToString("  ·  "),
                color = Noir.Muted,
                fontSize = 10.sp,
            )
        }
    }
}

/** Полноэкранная галерея: свайп между изображениями, двойной тап — зум, при зуме — перетаскивание. */
@Composable
fun GalleryScreen(title: Title, startIndex: Int, onBack: () -> Unit) {
    val images = title.gallery
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, (images.size - 1).coerceAtLeast(0))) { images.size }
    var zoomedPage by remember { mutableIntStateOf(-1) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        HorizontalPager(
            state = pager,
            userScrollEnabled = zoomedPage < 0,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            ZoomableImage(
                url = images[page],
                seed = "${title.id}-g$page",
                zoomed = zoomedPage == page,
                onToggleZoom = { zoomedPage = if (zoomedPage == page) -1 else page },
            )
        }
        Row(
            Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Назад", onBack)
            Spacer(Modifier.weight(1f))
            if (images.isNotEmpty()) {
                Text("${pager.currentPage + 1} / ${images.size}", color = Noir.Paper, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun ZoomableImage(url: String, seed: String, zoomed: Boolean, onToggleZoom: () -> Unit) {
    var offset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(zoomed) { if (!zoomed) offset = Offset.Zero }
    val scale = if (zoomed) 2.5f else 1f

    MonoImage(
        url = url,
        seed = seed,
        contentScale = ContentScale.Fit,
        showArt = false,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onToggleZoom() })
            }
            .then(
                if (zoomed) {
                    Modifier.pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            offset += drag
                        }
                    }
                } else Modifier
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
    )
}
