package com.noir.viewer.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope

class CatalogSource {
    private val providers: List<CatalogProvider> = listOf(
        HentaiHavenProvider(),
        HanimeProvider(),
        HentaiStreamProvider(),
        HentaiFreakProvider(),
        HentaiMamaProvider(),
    )

    suspend fun load(): CatalogResult = collect { it.load() }

    suspend fun search(query: String): CatalogResult = collect { it.search(query) }

    suspend fun loadTitle(title: Title): Title =
        provider(title).loadTitle(title)

    suspend fun loadEpisode(title: Title, episode: Episode): Episode =
        provider(title).loadEpisode(title, episode)

    private suspend fun collect(
        request: suspend (CatalogProvider) -> List<Title>,
    ): CatalogResult = supervisorScope {
        val results = providers.map { provider ->
            async {
                try {
                    ProviderResult(provider.label, titles = request(provider))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    ProviderResult(provider.label, error = error)
                }
            }
        }.map { it.await() }

        CatalogResult(
            titles = results.flatMap { it.titles }.distinctBy { it.id },
            errors = results.mapNotNull { result ->
                result.error?.let { "${result.label}: ${it.message ?: "ошибка загрузки"}" }
            },
        )
    }

    private fun provider(title: Title): CatalogProvider =
        providers.firstOrNull { it.id == title.providerId }
            ?: error("Источник тайтла недоступен")

    private data class ProviderResult(
        val label: String,
        val titles: List<Title> = emptyList(),
        val error: Exception? = null,
    )
}
