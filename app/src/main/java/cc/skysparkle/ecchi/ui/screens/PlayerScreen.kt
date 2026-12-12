package cc.skysparkle.ecchi.ui.screens

import android.content.Context
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import cc.skysparkle.ecchi.R
import cc.skysparkle.ecchi.data.Title
import cc.skysparkle.ecchi.data.WatchHentaiProvider
import cc.skysparkle.ecchi.ui.components.Chip
import cc.skysparkle.ecchi.ui.components.GlassIconButton
import cc.skysparkle.ecchi.ui.components.NAV_BAR_SPACE
import cc.skysparkle.ecchi.ui.components.PillButton
import cc.skysparkle.ecchi.ui.components.PosterShelf
import cc.skysparkle.ecchi.ui.components.RemoteImage
import cc.skysparkle.ecchi.ui.components.formatRating
import cc.skysparkle.ecchi.ui.findActivity
import cc.skysparkle.ecchi.ui.theme.Ecchi

/** Видеоплеер Media3: переключение эпизодов, автопереход к следующему, полноэкранный режим в альбомной ориентации. */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    title: Title,
    episodeIndex: Int,
    isLoading: Boolean,
    error: String?,
    catalog: List<Title>,
    onEpisode: (Int) -> Unit,
    onOpenTitle: (Title) -> Unit,
    onPlaybackError: (url: String) -> Unit,
    onRetry: () -> Unit,
    onFullscreenChange: (Boolean) -> Unit,
    isEpisodeFavorite: Boolean,
    onToggleEpisodeFavorite: () -> Unit,
    onSaveEpisode: () -> Unit,
    onSaveTitle: (Title) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val url = title.episodes.getOrNull(episodeIndex)?.video

    // Плеер живёт на уровне экрана, поэтому поворот и смена раскладки не перезапускают видео.
    val player = remember(url) { url?.let { buildPlayer(context, it) } }
    DisposableEffect(player) { onDispose { player?.release() } }

    val thumb = title.episodes.getOrNull(episodeIndex)?.thumb ?: title.backdrop
    // Пока видео не показало первый кадр, вместо чёрного экрана виден кадр эпизода.
    var firstFrame by remember(player) { mutableStateOf(false) }

    val hasNext = episodeIndex + 1 < title.episodes.size
    val playNext by rememberUpdatedState(newValue = { if (hasNext) onEpisode(episodeIndex + 1) })
    val reportError by rememberUpdatedState(onPlaybackError)
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) playNext()
            }

            override fun onRenderedFirstFrame() {
                firstFrame = true
            }

            // Ссылка не открылась (404, неверный формат, обрыв) — просим модель найти другую.
            override fun onPlayerError(error: PlaybackException) {
                if (url != null) reportError(url)
            }
        }
        player?.addListener(listener)
        onDispose { player?.removeListener(listener) }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player?.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(activity) {
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    val related = remember(catalog, title.id) { relatedTitles(title, catalog) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Ecchi.Ink),
    ) {
        val landscape = maxWidth > maxHeight
        val tablet = minOf(maxWidth, maxHeight) >= 600.dp
        // Полный экран включается кнопкой плеера на любом устройстве,
        // а на телефоне ещё и сам при повороте в альбомную ориентацию.
        var fullscreenRequested by rememberSaveable { mutableStateOf(false) }
        val fullscreen = fullscreenRequested || (landscape && !tablet)
        val toggleFullscreen: () -> Unit = {
            if (fullscreen) {
                fullscreenRequested = false
                activity?.requestedOrientation = if (tablet) {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
                }
            } else {
                fullscreenRequested = true
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
        ImmersiveMode(enabled = fullscreen)
        val reportFullscreen by rememberUpdatedState(onFullscreenChange)
        LaunchedEffect(fullscreen) { reportFullscreen(fullscreen) }
        DisposableEffect(Unit) { onDispose { reportFullscreen(false) } }
        // «Назад» в полноэкранном режиме сначала сворачивает видео.
        BackHandler(enabled = fullscreen, onBack = toggleFullscreen)
        val surface: @Composable (Modifier) -> Unit = { modifier ->
            VideoSurface(player, thumb, !firstFrame, fullscreen, isLoading, error, toggleFullscreen, onRetry, modifier)
        }

        when {
            fullscreen -> surface(Modifier.fillMaxSize())

            maxWidth >= 840.dp -> Row(Modifier.fillMaxSize().statusBarsPadding()) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                ) {
                    PlayerHeader(title, episodeIndex, isEpisodeFavorite, onToggleEpisodeFavorite, onSaveEpisode, onBack)
                    surface(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                    EpisodeSwitcher(title, episodeIndex, onEpisode)
                    PlayerInfo(title)
                    Spacer(Modifier.navigationBarsPadding().height(NAV_BAR_SPACE))
                }
                RelatedSidebar(related, onOpenTitle, Modifier.width(320.dp).fillMaxHeight())
            }

            else -> Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState()),
            ) {
                PlayerHeader(title, episodeIndex, isEpisodeFavorite, onToggleEpisodeFavorite, onSaveEpisode, onBack)
                surface(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                EpisodeSwitcher(title, episodeIndex, onEpisode)
                PlayerInfo(title)
                if (related.isNotEmpty()) {
                    Text(
                        stringResource(R.string.section_related),
                        color = Ecchi.Paper,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 10.dp),
                    )
                    PosterShelf(related, onOpenTitle, onLongPress = onSaveTitle)
                }
                Spacer(Modifier.navigationBarsPadding().height(NAV_BAR_SPACE))
            }
        }
    }
}

@OptIn(UnstableApi::class)
private fun buildPlayer(context: Context, url: String): ExoPlayer {
    val http = DefaultHttpDataSource.Factory()
        .setUserAgent(WatchHentaiProvider.USER_AGENT)
        .setDefaultRequestProperties(mapOf("Referer" to WatchHentaiProvider.REFERER))
        .setAllowCrossProtocolRedirects(true)
    // Старт после ~1 с буфера вместо 2,5 с по умолчанию — видео начинается заметно быстрее.
    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(15_000, 50_000, 1_000, 2_000)
        .build()
    return ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http)))
        .setLoadControl(loadControl)
        .setHandleAudioBecomingNoisy(true)
        .build()
        .apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
}

/** Прячет системные панели, пока видео развёрнуто на весь экран. */
@Composable
private fun ImmersiveMode(enabled: Boolean) {
    val view = LocalView.current
    val window = remember(view) { view.context.findActivity()?.window }
    DisposableEffect(enabled, window) {
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (enabled && controller != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { if (enabled) controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(
    player: ExoPlayer?,
    thumb: String?,
    showThumb: Boolean,
    fullscreen: Boolean,
    isLoading: Boolean,
    error: String?,
    onToggleFullscreen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val toggle by rememberUpdatedState(onToggleFullscreen)
    // setFullscreenButtonState() в Media3 тоже вызывает слушатель кнопки. Без этого флага
    // синхронизация иконки выглядела бы как второе нажатие и сразу выключала полный экран.
    val syncing = remember { BooleanArray(1) }
    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        when {
            player != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        setBackgroundColor(android.graphics.Color.BLACK)
                        keepScreenOn = true
                        setFullscreenButtonClickListener { if (!syncing[0]) toggle() }
                    }
                },
                update = {
                    it.player = player
                    syncing[0] = true
                    it.setFullscreenButtonState(fullscreen)
                    syncing[0] = false
                },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize(),
              )
              if (showThumb) VideoPlaceholder(thumb)
            }

            isLoading -> VideoPlaceholder(thumb)

            else -> Column(
                Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    error ?: stringResource(R.string.error_no_video),
                    color = Ecchi.Muted,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                PillButton(
                    stringResource(R.string.action_retry),
                    onClick = onRetry,
                    primary = false,
                    icon = R.drawable.ri_refresh_line,
                    height = 40.dp,
                )
            }
        }
    }
}

/** Кадр эпизода с индикатором загрузки поверх. */
@Composable
private fun VideoPlaceholder(thumb: String?) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (thumb != null) {
            RemoteImage(thumb, thumb, Modifier.matchParentSize())
            Box(
                Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.45f))
            )
        }
        CircularProgressIndicator(color = Ecchi.Accent, strokeWidth = 2.dp)
    }
}

@Composable
private fun PlayerHeader(
    title: Title,
    episodeIndex: Int,
    isEpisodeFavorite: Boolean,
    onToggleEpisodeFavorite: () -> Unit,
    onSaveEpisode: () -> Unit,
    onBack: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(R.drawable.ri_arrow_left_s_line, stringResource(R.string.action_back), onBack)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title.title,
                color = Ecchi.Paper,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            title.episodes.getOrNull(episodeIndex)?.let { ep ->
                Text(
                    stringResource(R.string.episode_n_of, ep.number, title.episodes.size),
                    color = Ecchi.Muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }
        }
        // Этот эпизод — в избранное или в плейлист, не выходя из плеера.
        if (title.episodes.getOrNull(episodeIndex) != null) {
            Spacer(Modifier.width(8.dp))
            GlassIconButton(
                if (isEpisodeFavorite) R.drawable.ri_heart_3_fill else R.drawable.ri_heart_3_line,
                stringResource(if (isEpisodeFavorite) R.string.favorite_episode_remove else R.string.favorite_episode_add),
                onToggleEpisodeFavorite,
                tint = if (isEpisodeFavorite) Ecchi.Accent else Ecchi.Paper,
            )
            Spacer(Modifier.width(8.dp))
            GlassIconButton(R.drawable.ri_play_list_add_line, stringResource(R.string.playlist_add), onSaveEpisode)
        }
    }
}

/** Номера эпизодов под видео — переключение одним касанием, без возврата на страницу тайтла. */
@Composable
private fun EpisodeSwitcher(title: Title, current: Int, onEpisode: (Int) -> Unit) {
    if (title.episodes.size < 2) return
    LazyRow(
        Modifier.padding(top = 14.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(title.episodes, key = { index, ep -> ep.sourceId ?: index }) { index, ep ->
            Chip(
                stringResource(R.string.episode_n, ep.number),
                selected = index == current,
                onClick = { if (index != current) onEpisode(index) },
            )
        }
    }
}

@Composable
private fun PlayerInfo(title: Title) {
    var expanded by rememberSaveable(title.id) { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Ecchi.Surface)
            .clickable { expanded = !expanded }
            .padding(18.dp)
            .animateContentSize(),
    ) {
        val metadata = listOfNotNull(
            title.rating.takeIf { it > 0 }?.let { "★ ${formatRating(it)}" },
            title.year.takeIf { it > 0 }?.toString(),
            title.genres.joinToString(", ").ifBlank { null },
        )
        if (metadata.isNotEmpty()) {
            Text(
                metadata.joinToString("  ·  "),
                color = Ecchi.Muted,
                fontSize = 13.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (title.description.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                title.description,
                color = Ecchi.Paper.copy(alpha = 0.8f),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RelatedSidebar(titles: List<Title>, onOpenTitle: (Title) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.background(Ecchi.Surface).padding(horizontal = 12.dp)) {
        Text(
            stringResource(R.string.section_related),
            color = Ecchi.Paper,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(vertical = 16.dp),
        )
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = NAV_BAR_SPACE),
        ) {
            items(titles, key = { it.id }) { related ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenTitle(related) }
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RemoteImage(
                        related.poster,
                        related.id,
                        Modifier.size(width = 64.dp, height = 88.dp).clip(RoundedCornerShape(10.dp)),
                        fallbackUrl = related.backdrop,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(related.title, color = Ecchi.Paper, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        val meta = listOfNotNull(
                            related.rating.takeIf { it > 0 }?.let { "★ ${formatRating(it)}" },
                            related.year.takeIf { it > 0 }?.toString(),
                        )
                        if (meta.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(meta.joinToString("  ·  "), color = Ecchi.Muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

/** Похожие тайтлы: сначала с наибольшим числом общих жанров. */
private fun relatedTitles(title: Title, catalog: List<Title>): List<Title> {
    val genres = title.genres.toSet()
    return catalog.asSequence()
        .filter { it.id != title.id }
        .sortedByDescending { other -> other.genres.count { it in genres } }
        .take(12)
        .toList()
}
