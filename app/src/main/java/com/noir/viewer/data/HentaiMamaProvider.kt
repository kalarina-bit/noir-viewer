package com.noir.viewer.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal class HentaiMamaProvider(
    private val baseUrl: String = BASE_URL,
) : CatalogProvider {
    override val id = "hentaimama"
    override val label = "Hentaimama"

    override suspend fun load(): List<Title> = withContext(Dispatchers.IO) {
        parseCards(document("$baseUrl/hentai-series/")).also { titles ->
            if (titles.isEmpty()) error("$label: не удалось разобрать список серий")
        }
    }

    override suspend fun search(query: String): List<Title> = withContext(Dispatchers.IO) {
        val term = URLEncoder.encode(query.trim(), Charsets.UTF_8.name()).replace("+", "%20")
        parseCards(document("$baseUrl/search/$term/"))
    }

    override suspend fun loadTitle(title: Title): Title = withContext(Dispatchers.IO) {
        val url = title.sourceId ?: error("Не найден адрес серии")
        val doc = document(url)
        val name = doc.selectFirst("h1")?.text()?.trim()?.takeIf(String::isNotBlank)
            ?: title.title
        val image = doc.selectFirst("meta[property=og:image]")?.attr("content")
            ?.takeIf(String::isNotBlank) ?: title.poster
        val tags = doc.select(".dt_mainmeta nav.genres a, .sgeneros a, a[rel=tag]")
            .map { it.text().trim() }
            .filter(String::isNotBlank)
            .distinct()
        val episodes = doc.select("a[href*='/episodes/'], .episodios a[href]")
            .mapIndexedNotNull { index, link ->
                val episodeUrl = link.absUrl("href").takeIf(String::isNotBlank)
                    ?: return@mapIndexedNotNull null
                val episodeName = link.selectFirst("h3, .ep-title")?.text()?.trim()
                    ?.takeIf(String::isNotBlank)
                    ?: link.text().trim().ifBlank { "Эпизод ${index + 1}" }
                val number = Regex("/episode-(\\d+)/")
                    .find(episodeUrl)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: index + 1
                Episode(
                    number = number,
                    title = episodeName,
                    thumb = link.selectFirst("img")?.let(::imageUrl),
                    sourceId = episodeUrl,
                )
            }
            .distinctBy { it.sourceId }

        title.copy(
            title = name,
            poster = image,
            backdrop = image,
            description = doc.selectFirst("meta[name=description]")?.attr("content")
                .orEmpty(),
            genre = tags.joinToString(", "),
            tags = tags,
            episodes = episodes,
        )
    }

    override suspend fun loadEpisode(title: Title, episode: Episode): Episode =
        withContext(Dispatchers.IO) {
            val url = episode.sourceId ?: error("Не найден адрес эпизода")
            val doc = document(url)
            val video = findDirectVideo(doc)
                ?: error("На странице эпизода не найден открытый видеофайл для нативного проигрывателя")
            episode.copy(video = video)
        }

    private fun parseCards(doc: Document): List<Title> =
        doc.select("article.series-card, .series-card").mapNotNull { card ->
            val link = card.selectFirst("a.sc-poster[href], a[href]")
                ?: return@mapNotNull null
            val url = link.absUrl("href").takeIf(String::isNotBlank)
                ?: return@mapNotNull null
            val image = card.selectFirst("img")
            val name = card.selectFirst("h3.sc-title a, h3.sc-title, .entry-title")
                ?.text()?.trim()?.takeIf(String::isNotBlank)
                ?: image?.attr("alt")?.takeIf(String::isNotBlank)
                ?: link.attr("title").takeIf(String::isNotBlank)
                ?: link.text().trim()
            if (name.isBlank()) return@mapNotNull null
            val poster = image?.let(::imageUrl)
            title(url, name, poster)
        }.distinctBy { it.id }

    private fun title(sourceId: String, name: String, image: String?): Title {
        val key = sourceId.trimEnd('/').substringAfterLast('/').ifBlank { sourceId }
        return Title(
            id = "$id:$key",
            title = name.trim(),
            genre = "",
            category = label,
            year = 0,
            rating = 0.0,
            duration = "",
            description = "",
            poster = image,
            backdrop = image,
            providerId = id,
            sourceId = sourceId,
        )
    }

    private fun document(url: String): Document {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 18_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) error("$label ответил HTTP $status")
            val html = connection.inputStream.bufferedReader().use { it.readText() }
            return Jsoup.parse(html, url)
        } finally {
            connection.disconnect()
        }
    }

    private fun findDirectVideo(doc: Document): String? {
        val player = doc.selectFirst("#player, .player, .video-player, .responsive-player")
            ?: doc
        val fromElements = player.select(
            "video[src], video source[src], source[src], video[data-src], [data-video]",
        ).mapNotNull { element ->
            sequenceOf("src", "data-src", "data-video")
                .mapNotNull(element::attr)
                .firstOrNull(String::isNotBlank)
                ?.let { player.absUrlFor(it, doc.location()) }
        }
        if (fromElements.isNotEmpty()) return fromElements.firstOrNull(::isDirectVideoUrl)

        val urlPattern = Regex("""https?:\\?/\\?/[^"'<>\\\s]+""")
        val scriptCandidates = player.select("script").map { it.data() + it.html() }
            .filter { it.contains("video", ignoreCase = true) || it.contains("source", ignoreCase = true) }
        return scriptCandidates.asSequence()
            .flatMap { script ->
                urlPattern.findAll(script).map { match ->
                    match.value
                        .replace("\\/", "/")
                        .replace("&amp;", "&")
                        .trimEnd(',', ';', ')', ']', '}')
                }
            }
            .mapNotNull { candidate ->
                runCatching { URL(candidate).toString() }.getOrNull()
            }
            .firstOrNull(::isDirectVideoUrl)
    }

    private fun isDirectVideoUrl(url: String): Boolean {
        val path = runCatching { URL(url).path.lowercase() }.getOrDefault("")
        return VIDEO_EXTENSIONS.any(path::endsWith)
    }

    private fun imageUrl(image: Element): String? =
        sequenceOf("data-src", "data-lazy-src", "src")
            .mapNotNull { key -> image.absUrl(key).takeIf(String::isNotBlank) }
            .firstOrNull()

    private fun Element.absUrlFor(value: String, base: String): String =
        if (value.startsWith("//")) "https:$value"
        else runCatching { URL(URL(base), value).toString() }.getOrDefault("")

    companion object {
        private const val BASE_URL = "https://hentaimama.io"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
        private val VIDEO_EXTENSIONS = listOf(".mp4", ".m3u8", ".webm", ".mpd")
    }
}
