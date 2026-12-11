package com.noir.viewer.ui.screens

import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.RgbFilter
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.noir.viewer.data.Episode
import com.noir.viewer.data.Title
import com.noir.viewer.ui.components.GlassIconButton
import com.noir.viewer.ui.components.MonoImage
import com.noir.viewer.ui.theme.Noir

/** Видеоплеер Media3. Видео тоже выводится в ч/б через RgbFilter. */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    title: Title,
    episode: Episode?,
    isLoading: Boolean = false,
    error: String? = null,
    onBack: () -> Unit,
) {
    val url = episode?.video
    val webUrl = episode?.webUrl
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (url.isNullOrBlank() && webUrl.isNullOrBlank()) {
            Text(
                when {
                    isLoading -> "Загружаем ссылку на видео…"
                    error != null -> error
                    else -> "Для этого эпизода не удалось получить ссылку на видео."
                },
                color = Noir.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(40.dp),
            )
        } else if (url.isNullOrBlank()) {
            val context = LocalContext.current
            val webView = remember(webUrl) {
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = true
                    webChromeClient = WebChromeClient()
                    webViewClient = WebViewClient()
                    loadUrl(webUrl.orEmpty())
                }
            }
            DisposableEffect(webView) {
                onDispose {
                    webView.stopLoading()
                    webView.destroy()
                }
            }
            AndroidView(
                factory = { webView },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val context = LocalContext.current
            val exo = remember(url) {
                ExoPlayer.Builder(context).build().apply {
                    runCatching { setVideoEffects(listOf<Effect>(RgbFilter.createGrayscaleFilter())) }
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
                        this.player = exo
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        setBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                modifier = Modifier.fillMaxSize(),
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
                    Text("Эпизод ${episode.number} · ${episode.title}", color = Noir.Muted, fontSize = 12.sp, maxLines = 1)
                }
            }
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
