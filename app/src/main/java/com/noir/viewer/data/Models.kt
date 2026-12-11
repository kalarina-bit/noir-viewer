package com.noir.viewer.data

data class Episode(
    val number: Int,
    val title: String,
    val date: String = "",
    val thumb: String? = null,
    val video: String? = null,
    val sourceId: String? = null,
    val webUrl: String? = null,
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
    val episodes: List<Episode> = emptyList(),
    val gallery: List<String> = emptyList(),
    val providerId: String = "hentaihaven",
    val sourceId: String? = null,
)
