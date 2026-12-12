package com.noir.viewer.data

data class Episode(
    val number: Int,
    val title: String,
    val date: String = "",
    val thumb: String? = null,
    val video: String? = null,
    val sourceId: String? = null,
)

data class Title(
    val id: String,
    val title: String,
    val genre: String,
    val category: String,
    val year: Int,
    val rating: Double,
    val duration: String,
    val description: String,
    val poster: String? = null,
    val backdrop: String? = null,
    val tags: List<String> = emptyList(),
    val genreUrls: Map<String, String> = emptyMap(),
    val episodes: List<Episode> = emptyList(),
    val gallery: List<String> = emptyList(),
    val providerId: String = "watchhentai",
    val sourceId: String? = null,
)

data class Playlist(
    val id: String,
    val name: String,
    val titleIds: Set<String> = emptySet(),
)
