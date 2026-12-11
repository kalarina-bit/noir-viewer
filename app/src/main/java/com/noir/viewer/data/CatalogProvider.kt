package com.noir.viewer.data

internal interface CatalogProvider {
    val id: String
    val label: String

    suspend fun load(): List<Title>
    suspend fun search(query: String): List<Title>
    suspend fun loadTitle(title: Title): Title
    suspend fun loadEpisode(title: Title, episode: Episode): Episode
}

data class CatalogResult(
    val titles: List<Title>,
    val errors: List<String> = emptyList(),
)
