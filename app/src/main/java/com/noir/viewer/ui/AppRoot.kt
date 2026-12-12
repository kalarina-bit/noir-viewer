package com.noir.viewer.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.noir.viewer.ui.components.NavItem
import com.noir.viewer.ui.components.PillNavBar
import com.noir.viewer.ui.screens.DetailsScreen
import com.noir.viewer.ui.screens.FavoritesScreen
import com.noir.viewer.ui.screens.GalleryScreen
import com.noir.viewer.ui.screens.GateScreen
import com.noir.viewer.ui.screens.HomeScreen
import com.noir.viewer.ui.screens.PlayerScreen
import com.noir.viewer.ui.screens.SearchScreen
import com.noir.viewer.ui.theme.Noir

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val FAVORITES = "favorites"
    const val TITLE = "title/{id}"
    const val PLAY = "play/{id}/{ep}"
    const val GALLERY = "gallery/{id}/{index}"

    fun title(id: String) = "title/${Uri.encode(id)}"
    fun play(id: String, ep: Int) = "play/${Uri.encode(id)}/$ep"
    fun gallery(id: String, index: Int) = "gallery/${Uri.encode(id)}/$index"
}

private val tabs = listOf(
    NavItem(Routes.HOME, Icons.Filled.Home, "Главная"),
    NavItem(Routes.SEARCH, Icons.Filled.Search, "Поиск"),
    NavItem(Routes.FAVORITES, Icons.Filled.Favorite, "Избранное"),
)

@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    if (!state.adultConfirmed) {
        GateScreen(onConfirm = vm::confirmAdult, onExit = { context.findActivity()?.finish() })
        return
    }

    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    Box(
        Modifier
            .fillMaxSize()
            .background(Noir.Ink)
    ) {
        NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.fillMaxSize()) {
            composable(Routes.HOME) {
                HomeScreen(
                    state = state,
                    onOpen = {
                        vm.loadTitle(it.id)
                        nav.navigate(Routes.title(it.id))
                    },
                    onSearch = { nav.switchTab(Routes.SEARCH) },
                    onGenre = { genre, url ->
                        vm.setGenreFilter(genre, url)
                        nav.switchTab(Routes.SEARCH)
                    },
                    onRetry = vm::reload,
                )
            }
            composable(Routes.SEARCH) {
                SearchScreen(
                    state = state,
                    onSearch = vm::search,
                    onGenreSelected = { genre, url -> vm.setGenreFilter(genre, url) },
                    onOpen = {
                        vm.loadTitle(it.id)
                        nav.navigate(Routes.title(it.id))
                    },
                )
            }
            composable(Routes.FAVORITES) {
                FavoritesScreen(
                    state = state,
                    onOpen = {
                        vm.loadTitle(it.id)
                        nav.navigate(Routes.title(it.id))
                    },
                    onCreatePlaylist = vm::createPlaylist,
                    onUpdatePlaylist = vm::updatePlaylist,
                    onDeletePlaylist = vm::deletePlaylist,
                )
            }
            composable(Routes.TITLE) { entry ->
                val t = (state.titles + state.searchResults + state.genreResults)
                    .firstOrNull { it.id == entry.arguments?.getString("id") }
                if (t == null) {
                    if (state.detailsLoadingId == entry.arguments?.getString("id")) {
                        LoadingTitle()
                    } else {
                        NotFound(state.detailsError)
                    }
                } else {
                    DetailsScreen(
                        title = t,
                        isFavorite = t.id in state.favorites,
                        isLoading = state.detailsLoadingId == t.id,
                        loadError = state.detailsError,
                        onBack = { nav.popBackStack() },
                        onToggleFavorite = { vm.toggleFavorite(t.id) },
                        onGenre = { genre, url ->
                            vm.setGenreFilter(genre, url)
                            nav.switchTab(Routes.SEARCH)
                        },
                        onPlay = { ep ->
                            vm.loadEpisode(t.id, ep)
                            nav.navigate(Routes.play(t.id, ep))
                        },
                        onOpenGallery = { i -> nav.navigate(Routes.gallery(t.id, i)) },
                    )
                }
            }
            composable(
                Routes.PLAY,
                arguments = listOf(navArgument("ep") { type = NavType.IntType }),
            ) { entry ->
                val t = (state.titles + state.searchResults + state.genreResults)
                    .firstOrNull { it.id == entry.arguments?.getString("id") }
                val ep = entry.arguments?.getInt("ep") ?: 0
                if (t == null) NotFound()
                else PlayerScreen(
                    title = t,
                    episode = t.episodes.getOrNull(ep),
                    isLoading = state.episodeLoadingKey == "${t.id}:$ep",
                    error = state.episodeError,
                    relatedTitles = state.titles,
                    onOpenTitle = { related ->
                        vm.loadTitle(related.id)
                        nav.navigate(Routes.title(related.id))
                    },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(
                Routes.GALLERY,
                arguments = listOf(navArgument("index") { type = NavType.IntType }),
            ) { entry ->
                val t = (state.titles + state.searchResults + state.genreResults)
                    .firstOrNull { it.id == entry.arguments?.getString("id") }
                val index = entry.arguments?.getInt("index") ?: 0
                if (t == null) NotFound()
                else GalleryScreen(t, index) { nav.popBackStack() }
            }
        }

        if (route != null && tabs.any { it.route == route }) {
            PillNavBar(
                items = tabs,
                selected = route,
                onSelect = { nav.switchTab(it.route) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp),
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
private fun NotFound(message: String? = null) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Noir.Ink),
        contentAlignment = Alignment.Center,
    ) { Text(message ?: "Тайтл не найден", color = Noir.Muted) }
}

@Composable
private fun LoadingTitle() {
    Box(
        Modifier.fillMaxSize().background(Noir.Ink),
        contentAlignment = Alignment.Center,
    ) { Text("Загрузка тайтла…", color = Noir.Muted) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
