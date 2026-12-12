package cc.skysparkle.ecchi.data

import kotlinx.coroutines.CancellationException

class CatalogSource {
    private val provider: CatalogProvider = WatchHentaiProvider()

    suspend fun load(): CatalogResult = request(provider.label) { provider.load() }

    suspend fun search(query: String): CatalogResult =
        request(provider.label) { provider.search(query) }

    suspend fun browseGenre(genre: String, genreUrl: String? = null): CatalogResult =
        request(provider.label) { provider.browseGenre(genre, genreUrl) }

    suspend fun loadTitle(title: Title): Title =
        provider.loadTitle(title)

    suspend fun loadEpisode(title: Title, episode: Episode, exclude: Set<String> = emptySet()): Episode =
        provider.loadEpisode(title, episode, exclude)

    private suspend fun request(
        label: String,
        request: suspend () -> List<Title>,
    ): CatalogResult = try {
        CatalogResult(titles = request().distinctBy { it.id })
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        CatalogResult(
            titles = emptyList(),
            errors = listOf("$label: ${error.message ?: error.javaClass.simpleName}"),
        )
    }
}
