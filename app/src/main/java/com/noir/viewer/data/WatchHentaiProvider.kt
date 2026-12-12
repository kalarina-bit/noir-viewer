package com.noir.viewer.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal class WatchHentaiProvider(
    private val baseUrl: String = BASE_URL,
) : CatalogProvider {
    override val id = "watchhentai"
    override val label = "Watch Hentai"

    override suspend fun load(): List<Title> = withContext(Dispatchers.IO) {
        parseCatalog(document("$baseUrl/")).also { titles ->
            if (titles.isEmpty()) error("$label: на главной странице не найдены карточки серий")
        }
    }

    override suspend fun search(query: String): List<Title> = withContext(Dispatchers.IO) {
        val term = URLEncoder.encode(query.trim(), Charsets.UTF_8.name())
        parseCatalog(document("$baseUrl/?s=$term"))
    }

    override suspend fun loadTitle(title: Title): Title = withContext(Dispatchers.IO) {
        val url = title.sourceId ?: error("Не найден адрес серии")
        val doc = document(url)
        val name = doc.selectFirst("#single .tv-single-hero h1, #single h1")
            ?.text()?.trim()?.takeIf(String::isNotBlank) ?: title.title
        val poster = doc.selectFirst(".tv-single-hero img[itemprop=image], .tv-single-hero .poster img")
            ?.let(::imageUrl) ?: title.poster
        val description = doc.selectFirst(".tv-single-synopsis__body, [itemprop=description]")
            ?.text()?.trim().orEmpty()
        val tags = doc.select(".dt_mainmeta nav.genres a, .tv-single-hero .genres a")
            .map { it.text().trim() }
            .filter(String::isNotBlank)
            .distinct()
        val episodeLinks = buildList {
            addAll(doc.select("#single .tv-single-hero__watch[href*='/videos/']"))
            addAll(
                doc.select(
                    "#single .episodios a[href*='/videos/'], " +
                        "#single .episodes a[href*='/videos/'], " +
                        "#single #episodes a[href*='/videos/'], " +
                        "#single .tv-single-episodes a[href*='/videos/']",
                )
            )
        }.distinctBy { it.absUrl("href") }
        val episodes = episodeLinks.mapIndexedNotNull { index, link ->
            val episodeUrl = link.absUrl("href").takeIf(String::isNotBlank)
                ?: return@mapIndexedNotNull null
            val label = sequenceOf(link.attr("title"), link.text())
                .firstOrNull(String::isNotBlank)
                .orEmpty()
            val number = EPISODE_NUMBER.find(label)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: index + 1
            Episode(
                number = number,
                title = label.takeIf { EPISODE_NUMBER.containsMatchIn(it) } ?: "Episode $number",
                thumb = doc.selectFirst("meta[property=og:image]")?.attr("content")
                    ?.takeIf(String::isNotBlank) ?: poster,
                sourceId = episodeUrl,
            )
        }.distinctBy { it.sourceId }.sortedBy { it.number }

        title.copy(
            title = name,
            poster = poster,
            backdrop = poster,
            description = description,
            genre = tags.joinToString(", "),
            tags = tags,
            year = RELEASE_YEAR.find(doc.selectFirst(".tv-single-hero")?.text().orEmpty())
                ?.value?.toIntOrNull() ?: title.year,
            episodes = episodes,
        )
    }

    override suspend fun loadEpisode(title: Title, episode: Episode): Episode =
        withContext(Dispatchers.IO) {
            val episodeUrl = episode.sourceId ?: error("Не найден адрес эпизода")
            val episodeDoc = document(episodeUrl)
            val playerUrl = episodeDoc.selectFirst("#search_iframe")
                ?.let { it.attr("data-primary-player-url").ifBlank { it.attr("src") } }
                ?.takeIf(String::isNotBlank)
                ?: episodeDoc.selectFirst("meta[itemprop=contentUrl]")?.attr("content")
                    ?.takeIf(String::isNotBlank)
                ?: error("Страница эпизода не содержит адрес плеера")
            val playerDoc = document(resolveUrl(playerUrl, episodeUrl), referer = episodeUrl)
            val videoUrl = findDirectVideo(playerDoc)
                ?: error("Плеер не публикует прямой MP4/HLS/WebM-источник для нативного проигрывателя")
            episode.copy(video = videoUrl)
        }

    private fun parseCatalog(doc: Document): List<Title> {
        val cards = doc.select(
            "article.item.tvshows, " +
                "#home-featured-tvshows article.hero-tv-slide",
        )
        return cards.mapNotNull { card ->
            val link = card.selectFirst(
                ".hero-tv-title a[href*='/series/'], " +
                    ".hero-tv-button[href*='/series/'], " +
                    ".data h3 a[href*='/series/'], " +
                    "a[href*='/series/']",
            ) ?: return@mapNotNull null
            val url = link.absUrl("href").takeIf(String::isNotBlank)
                ?: return@mapNotNull null
            val image = card.selectFirst(".hero-tv-backdrop img, .poster img")
                ?.let(::imageUrl)
            val name = sequenceOf(
                link.attr("title"),
                card.selectFirst(".hero-tv-title, .data h3")?.text().orEmpty(),
                card.selectFirst("img[alt]")?.attr("alt").orEmpty(),
            ).firstOrNull(String::isNotBlank)?.trim() ?: return@mapNotNull null
            val year = RELEASE_YEAR.find(card.selectFirst(".hero-tv-meta, .buttonyear")
                ?.text().orEmpty())?.value?.toIntOrNull() ?: 0
            val rating = RATING.find(card.selectFirst(".hero-tv-rating, .rating")
                ?.text().orEmpty())?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 0.0
            val tags = card.select(".hero-tv-genres, .buttoncensured")
                .map { it.text().trim() }
                .filter(String::isNotBlank)

            Title(
                id = "$id:${slug(url)}",
                title = name,
                genre = tags.joinToString(", "),
                category = label,
                year = year,
                rating = rating,
                duration = "",
                description = "",
                poster = image,
                backdrop = image,
                tags = tags,
                providerId = id,
                sourceId = url,
            )
        }.distinctBy { it.id }
    }

    private fun findDirectVideo(doc: Document): String? {
        val elementUrl = doc.select(
            "video[src], video source[src], video[data-src], video source[data-src]",
        )
            .firstNotNullOfOrNull { source ->
                val value = sequenceOf("src", "data-src")
                    .mapNotNull { source.attr(it).takeIf(String::isNotBlank) }
                    .firstOrNull() ?: return@firstNotNullOfOrNull null
                val mime = source.attr("type").lowercase()
                val url = resolveUrl(value, doc.location())
                url.takeIf {
                    isSupportedVideo(it) || mime in SUPPORTED_MIME_TYPES
                }
            }
        if (elementUrl != null) return elementUrl

        return doc.select("script:not([src])")
            .asSequence()
            .flatMap {
                USERFILES_MP4.findAll((it.data() + it.html()).replace("\\/", "/"))
            }
            .firstOrNull { isUserFilesVideo(it) }
    }

    private fun document(url: String, referer: String? = null): Document {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 18_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
            setRequestProperty("User-Agent", USER_AGENT)
            if (referer != null) setRequestProperty("Referer", referer)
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

    private fun imageUrl(image: Element): String? =
        sequenceOf("data-src", "data-lazy-src", "src")
            .mapNotNull { key -> image.attr(key).takeIf(String::isNotBlank) }
            .firstOrNull { !it.startsWith("data:") }
            ?.let { resolveUrl(it, image.baseUri()) }

    private fun resolveUrl(value: String, base: String): String =
        runCatching { URL(URL(base), value).toString() }.getOrDefault("")

    private fun isSupportedVideo(value: String): Boolean {
        val url = runCatching { URL(value) }.getOrNull() ?: return false
        if (url.protocol !in setOf("http", "https")) return false
        return SUPPORTED_EXTENSIONS.any(url.path.lowercase()::endsWith)
    }

    private fun isUserFilesVideo(value: String): Boolean {
        val url = runCatching { URL(value) }.getOrNull() ?: return false
        return url.protocol == "https" &&
            url.host.equals(USERFILES_HOST, ignoreCase = true) &&
            url.path.lowercase().endsWith(".mp4")
    }

    private fun slug(url: String): String =
        runCatching { URL(url).path.trimEnd('/').substringAfterLast('/') }
            .getOrDefault(url)
            .ifBlank { url }

    companion object {
        private const val BASE_URL = "https://watchhentai.net"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
        private val RELEASE_YEAR = Regex("\\b(?:19|20)\\d{2}\\b")
        private val RATING = Regex("\\b(\\d+(?:\\.\\d+)?)\\b")
        private val EPISODE_NUMBER = Regex("(?i)episode\\s*(\\d+)")
        private val SUPPORTED_EXTENSIONS = listOf(".mp4", ".m3u8", ".webm")
        private val SUPPORTED_MIME_TYPES = setOf(
            "video/mp4",
            "application/vnd.apple.mpegurl",
            "application/x-mpegurl",
            "video/webm",
        )
        private const val USERFILES_HOST = "userfiles.net"
        private val USERFILES_MP4 = Regex(
            """https://userfiles\.net/files/[A-Za-z0-9._~%/-]+?\.mp4(?:\?[^"'<>\\\s]*)?""",
            RegexOption.IGNORE_CASE,
        )
    }
}
