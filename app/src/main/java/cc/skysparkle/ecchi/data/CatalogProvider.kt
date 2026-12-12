package cc.skysparkle.ecchi.data

internal interface CatalogProvider {
    val id: String
    val label: String

    suspend fun load(): List<Title>
    suspend fun search(query: String): List<Title>
    suspend fun browseGenre(genre: String, genreUrl: String? = null): List<Title>
    suspend fun loadTitle(title: Title): Title
    /** Находит прямую ссылку на видео; ссылки из [exclude] уже не запустились и пропускаются. */
    suspend fun loadEpisode(title: Title, episode: Episode, exclude: Set<String> = emptySet()): Episode
}

data class CatalogResult(
    val titles: List<Title>,
    val errors: List<String> = emptyList(),
)
