package cc.skysparkle.ecchi.data

data class Episode(
    val number: Int,
    val video: String? = null,
    val sourceId: String? = null,
    /** Кадр эпизода с сайта: /uploads/<год>/<название>/<номер>/1_thumb.jpg. */
    val thumb: String? = null,
)

data class Title(
    val id: String,
    val title: String,
    val year: Int = 0,
    val rating: Double = 0.0,
    val description: String = "",
    val poster: String? = null,
    /** Широкий кадр; запасная картинка, если постер не загрузился. */
    val backdrop: String? = null,
    val tags: List<String> = emptyList(),
    val genreUrls: Map<String, String> = emptyMap(),
    val episodes: List<Episode> = emptyList(),
    val sourceId: String? = null,
) {
    /** Жанры без пустых значений и повторов (теги с сайта иногда приходят строкой через запятую). */
    val genres: List<String> by lazy {
        tags.asSequence()
            .flatMap { it.split(',') }
            .map(String::trim)
            .filter(String::isNotBlank)
            .distinct()
            .toList()
    }
}

data class Playlist(
    val id: String,
    val name: String,
    val titleIds: Set<String> = emptySet(),
)
