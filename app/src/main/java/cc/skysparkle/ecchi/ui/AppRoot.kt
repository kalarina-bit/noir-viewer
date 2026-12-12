package cc.skysparkle.ecchi.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cc.skysparkle.ecchi.R
import cc.skysparkle.ecchi.data.SavedEpisode
import cc.skysparkle.ecchi.data.Title
import cc.skysparkle.ecchi.data.episodeKey
import cc.skysparkle.ecchi.data.savedEpisode
import cc.skysparkle.ecchi.ui.components.NavItem
import cc.skysparkle.ecchi.ui.components.PillNavBar
import cc.skysparkle.ecchi.ui.components.SaveSheet
import cc.skysparkle.ecchi.ui.screens.DetailsScreen
import cc.skysparkle.ecchi.ui.screens.FavoritesScreen
import cc.skysparkle.ecchi.ui.screens.GateScreen
import cc.skysparkle.ecchi.ui.screens.HomeScreen
import cc.skysparkle.ecchi.ui.screens.PlayerScreen
import cc.skysparkle.ecchi.ui.screens.SearchScreen
import cc.skysparkle.ecchi.ui.theme.Ecchi

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val FAVORITES = "favorites"
    const val TITLE = "title/{id}"
    const val PLAY = "play/{id}/{ep}"
    const val EPISODE = "episode/{id}/{number}"

    fun title(id: String) = "title/${Uri.encode(id)}"
    fun play(id: String, ep: Int) = "play/${Uri.encode(id)}/$ep"
    fun episode(id: String, number: Int) = "episode/${Uri.encode(id)}/$number"
}

/** Что сохраняют в окне «Сохранить в»: тайтл или отдельный эпизод. */
private sealed interface SaveTarget {
    data class ForTitle(val id: String) : SaveTarget
    data class ForEpisode(val episode: SavedEpisode) : SaveTarget
}

@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    if (!state.adultConfirmed) {
        GateScreen(onConfirm = vm::confirmAdult, onExit = { context.findActivity()?.finish() })
        return
    }

    val nav = rememberNavController()
    var videoFullscreen by remember { mutableStateOf(false) }
    var saveTarget by remember { mutableStateOf<SaveTarget?>(null) }
    val saveTitle: (Title) -> Unit = { saveTarget = SaveTarget.ForTitle(it.id) }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    val tabs = listOf(
        NavItem(Routes.HOME, R.drawable.ri_home_5_line, R.drawable.ri_home_5_fill, stringResource(R.string.nav_home)),
        NavItem(Routes.SEARCH, R.drawable.ri_search_line, R.drawable.ri_search_fill, stringResource(R.string.nav_search)),
        NavItem(Routes.FAVORITES, R.drawable.ri_heart_3_line, R.drawable.ri_heart_3_fill, stringResource(R.string.nav_favorites)),
    )
    val openTitle = remember(nav, vm) {
        { title: Title ->
            vm.loadTitle(title.id)
            nav.navigate(Routes.title(title.id))
        }
    }
    val openGenre = remember(nav, vm) {
        { genre: String, url: String? ->
            vm.setGenreFilter(genre, url)
            nav.switchTab(Routes.SEARCH)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Ecchi.Ink)
    ) {
        NavHost(
            nav,
            startDestination = Routes.HOME,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(tween(220)) },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(180)) },
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    titles = state.titles,
                    loading = state.loading,
                    error = state.error,
                    onOpen = openTitle,
                    onGenre = openGenre,
                    onRetry = vm::reload,
                    onSave = saveTitle,
                )
            }
            composable(Routes.SEARCH) {
                SearchScreen(
                    state = state,
                    onSearch = vm::search,
                    onGenreSelected = vm::setGenreFilter,
                    onOpen = openTitle,
                    onSave = saveTitle,
                )
            }
            composable(Routes.FAVORITES) {
                FavoritesScreen(
                    favorites = state.favorites,
                    favoriteEpisodes = state.favoriteEpisodes,
                    playlists = state.playlists,
                    savedEpisodes = state.savedEpisodes,
                    resolveTitle = state::titleOrSaved,
                    onOpen = openTitle,
                    onPlayEpisode = { nav.navigate(Routes.episode(it.titleId, it.number)) },
                    onSave = saveTitle,
                    onSaveEpisode = { saveTarget = SaveTarget.ForEpisode(it) },
                    onCreatePlaylist = { vm.createPlaylist(it) },
                    onDeletePlaylist = vm::deletePlaylist,
                )
            }
            composable(
                Routes.TITLE,
                enterTransition = { pushIn() },
                exitTransition = { pushOut() },
                popEnterTransition = { popIn() },
                popExitTransition = { popOut() },
            ) { entry ->
                val id = entry.arguments?.getString("id")
                val t = state.titleOrSaved(id)
                when {
                    t != null -> DetailsScreen(
                        title = t,
                        isFavorite = t.id in state.favorites,
                        isLoading = state.detailsLoadingId == t.id,
                        loadError = state.detailsError,
                        onBack = { nav.popBackStack() },
                        onToggleFavorite = { vm.toggleFavorite(t.id) },
                        onSave = { saveTitle(t) },
                        onGenre = openGenre,
                        onPlay = { ep ->
                            vm.loadEpisode(t.id, ep)
                            nav.navigate(Routes.play(t.id, ep))
                        },
                    )
                    state.detailsLoadingId == id -> Loading()
                    else -> Message(state.detailsError ?: stringResource(R.string.title_not_found))
                }
            }
            composable(
                Routes.PLAY,
                arguments = listOf(navArgument("ep") { type = NavType.IntType }),
                enterTransition = { pushIn() },
                exitTransition = { pushOut() },
                popEnterTransition = { popIn() },
                popExitTransition = { popOut() },
            ) { entry ->
                val t = state.byId[entry.arguments?.getString("id")]
                val ep = entry.arguments?.getInt("ep") ?: 0
                if (t == null) {
                    Message(stringResource(R.string.title_not_found))
                } else {
                    PlayerScreen(
                        title = t,
                        episodeIndex = ep,
                        isLoading = state.episodeLoadingKey == "${t.id}:$ep",
                        error = state.episodeError,
                        catalog = state.titles,
                        onEpisode = { next ->
                            vm.loadEpisode(t.id, next)
                            nav.navigate(Routes.play(t.id, next)) {
                                popUpTo(Routes.PLAY) { inclusive = true }
                            }
                        },
                        onOpenTitle = openTitle,
                        onPlaybackError = { failedUrl -> vm.playbackFailed(t.id, ep, failedUrl) },
                        onRetry = { vm.retryEpisode(t.id, ep) },
                        onFullscreenChange = { videoFullscreen = it },
                        isEpisodeFavorite = t.episodes.getOrNull(ep)
                            ?.let { episodeKey(t.id, it.number) in state.favoriteEpisodes } == true,
                        onToggleEpisodeFavorite = {
                            t.episodes.getOrNull(ep)?.let { vm.toggleEpisodeFavorite(t.savedEpisode(it)) }
                        },
                        onSaveEpisode = {
                            t.episodes.getOrNull(ep)?.let { saveTarget = SaveTarget.ForEpisode(t.savedEpisode(it)) }
                        },
                        onSaveTitle = saveTitle,
                        onBack = { nav.popBackStack() },
                    )
                }
            }
            // Запуск сохранённого эпизода: догружаем тайтл, находим эпизод по номеру и открываем плеер.
            composable(Routes.EPISODE, arguments = listOf(navArgument("number") { type = NavType.IntType })) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                val number = entry.arguments?.getInt("number") ?: 1
                val t = state.byId[id]
                val index = t?.episodes?.indexOfFirst { it.number == number } ?: -1
                LaunchedEffect(id) { vm.loadTitle(id) }
                LaunchedEffect(index) {
                    if (index >= 0) {
                        vm.loadEpisode(id, index)
                        nav.navigate(Routes.play(id, index)) {
                            popUpTo(Routes.EPISODE) { inclusive = true }
                        }
                    }
                }
                when {
                    t != null && t.episodes.isNotEmpty() && index < 0 -> Message(stringResource(R.string.title_not_found))
                    state.detailsError != null && state.detailsLoadingId == null && t?.episodes.isNullOrEmpty() ->
                        Message(state.detailsError ?: stringResource(R.string.title_not_found))
                    else -> Loading()
                }
            }
        }

        // Меню видно на всех экранах; прячется только когда видео развёрнуто на весь экран.
        // На страницах тайтла и плеера подсвечена вкладка, с которой их открыли.
        var lastTab by remember { mutableStateOf(Routes.HOME) }
        LaunchedEffect(route) {
            if (route != null && tabs.any { it.route == route }) lastTab = route
        }
        saveTarget?.let { target ->
            SaveSheetFor(target, state, vm, onDismiss = { saveTarget = null })
        }

        AnimatedVisibility(
            visible = !videoFullscreen,
            enter = slideInVertically(tween(280)) { it } + fadeIn(tween(280)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp),
        ) {
            PillNavBar(
                items = tabs,
                selected = lastTab,
                onSelect = { item ->
                    val onInnerScreen = tabs.none { it.route == route }
                    // С тайтла или плеера нажали на подсвеченную вкладку — возвращаемся к её началу.
                    val handled = onInnerScreen && item.route == lastTab &&
                        nav.popBackStack(item.route, inclusive = false)
                    if (!handled) nav.switchTab(item.route)
                },
            )
        }
    }
}

private const val NAV_MS = 300

/** Новый экран выезжает справа, прежний чуть сдвигается влево и гаснет. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.pushIn(): EnterTransition =
    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(NAV_MS)) + fadeIn(tween(NAV_MS))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.pushOut(): ExitTransition =
    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(NAV_MS)) { it / 4 } + fadeOut(tween(NAV_MS))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popIn(): EnterTransition =
    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(NAV_MS)) { it / 4 } + fadeIn(tween(NAV_MS))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popOut(): ExitTransition =
    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(NAV_MS)) + fadeOut(tween(NAV_MS))

@Composable
private fun SaveSheetFor(target: SaveTarget, state: UiState, vm: AppViewModel, onDismiss: () -> Unit) {
    when (target) {
        is SaveTarget.ForTitle -> {
            val title = state.titleOrSaved(target.id) ?: return
            SaveSheet(
                heading = title.title,
                subtitle = title.year.takeIf { it > 0 }?.toString(),
                image = title.poster ?: title.backdrop,
                imageSeed = title.id,
                isFavorite = title.id in state.favorites,
                playlists = state.playlists,
                inPlaylist = { title.id in it.titleIds },
                onToggleFavorite = { vm.toggleFavorite(title.id) },
                onTogglePlaylist = { playlist, include -> vm.setTitleInPlaylist(playlist.id, title.id, include) },
                onCreatePlaylist = { name -> vm.createPlaylist(name)?.let { vm.setTitleInPlaylist(it, title.id, true) } },
                onDismiss = onDismiss,
            )
        }
        is SaveTarget.ForEpisode -> {
            val episode = target.episode
            SaveSheet(
                heading = episode.titleName,
                subtitle = stringResource(R.string.episode_n, episode.number),
                image = episode.thumb ?: episode.poster,
                imageSeed = episode.key,
                isFavorite = episode.key in state.favoriteEpisodes,
                playlists = state.playlists,
                inPlaylist = { episode.key in it.episodeKeys },
                onToggleFavorite = { vm.toggleEpisodeFavorite(episode) },
                onTogglePlaylist = { playlist, include -> vm.setEpisodeInPlaylist(playlist.id, episode, include) },
                onCreatePlaylist = { name -> vm.createPlaylist(name)?.let { vm.setEpisodeInPlaylist(it, episode, true) } },
                onDismiss = onDismiss,
            )
        }
    }
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun Message(text: String) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Ecchi.Ink)
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Ecchi.Muted) }
}

@Composable
private fun Loading() {
    Box(
        Modifier
            .fillMaxSize()
            .background(Ecchi.Ink),
        contentAlignment = Alignment.Center,
    ) { CircularProgressIndicator(color = Ecchi.Accent, strokeWidth = 2.dp) }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
