package com.noir.viewer.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer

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

    override suspend fun browseGenre(genre: String, genreUrl: String?): List<Title> = withContext(Dispatchers.IO) {
        val verifiedUrl = genreUrl?.let(::verifiedGenreUrl)
        val slug = Normalizer.normalize(genre.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        val targetUrl = verifiedUrl ?: if (slug.isNotBlank()) "$baseUrl/genre/$slug/" else {
            error("Не удалось определить адрес жанра")
        }
        parseCatalog(document(targetUrl))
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
        val genreLinks = doc.select(".dt_mainmeta nav.genres a, .tv-single-hero .genres a")
        val tags = genreLinks
            .map { it.text().trim() }
            .filter(String::isNotBlank)
            .distinct()
        val genreUrls = genreLinks.mapNotNull { link ->
            val name = link.text().trim()
            val url = link.absUrl("href")
            if (name.isNotBlank() && url.isNotBlank()) name to url else null
        }.toMap()
        val episodeLinks = buildList {
            addAll(doc.select("#single .tv-single-hero__watch[href*='/videos/']"))
            addAll(
                doc.select(
                    "#single .episodios a[href*='/videos/'], " +
                        "#single .episodes a[href*='/videos/'], " +
                        "#single #episodes a[href*='/videos/'], " +
                        "#single .tv-single-episodes a[href*='/videos/'], " +
                        "#single a[href*='/videos/']",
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
            genreUrls = genreUrls,
            year = RELEASE_YEAR.find(doc.selectFirst(".tv-single-hero")?.text().orEmpty())
                ?.value?.toIntOrNull() ?: title.year,
            episodes = episodes,
        )
    }

    override suspend fun loadEpisode(title: Title, episode: Episode): Episode =
        withContext(Dispatchers.IO) {
            val episodeUrl = episode.sourceId ?: error("Не найден адрес эпизода")
            val episodeDoc = document(episodeUrl)
            val iframe = episodeDoc.selectFirst(
                "#search_iframe, iframe[data-primary-player-url], iframe[src]",
            )
            val playerUrls = buildList {
                iframe?.let {
                    add(it.attr("data-primary-player-url"))
                    add(it.attr("data-alternate-player-url"))
                    add(it.attr("src"))
                }
                addAll(
                    episodeDoc.select("meta[itemprop=contentUrl]")
                        .map { it.attr("content") },
                )
            }.map { it.trim() }
                .filter(String::isNotBlank)
                .distinct()

            if (playerUrls.isEmpty()) error("Страница эпизода не содержит адрес плеера")

            playerUrls.forEach { playerUrl ->
                val resolvedPlayerUrl = resolveUrl(playerUrl, episodeUrl)
                val playerDoc = runCatching {
                    document(resolvedPlayerUrl, referer = episodeUrl)
                }.getOrNull() ?: return@forEach
                val videoUrl = findDirectVideo(playerDoc, resolvedPlayerUrl)
                if (videoUrl != null) return@withContext episode.copy(video = videoUrl)
            }

            error("Плееры эпизода не публикуют прямой MP4/HLS/WebM-источник")
        }

    private fun parseCatalog(doc: Document): List<Title> {
        val cards = doc.select(
            "article.item.tvshows, " +
                "article.w_item_b, " +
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
            val image = card.selectFirst(".hero-tv-backdrop img, .poster img, .image img")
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
            val genreUrls = card.select("a[href*='/genre/']")
                .mapNotNull { tagLink ->
                    val name = tagLink.text().trim()
                    val genreUrl = tagLink.absUrl("href")
                    if (name.isNotBlank() && genreUrl.isNotBlank()) name to genreUrl else null
                }.toMap()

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
                genreUrls = genreUrls,
                providerId = id,
                sourceId = url,
            )
        }.distinctBy { it.id }
    }

    private fun findDirectVideo(doc: Document, playerUrl: String): String? {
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

        val inlineSources = buildList {
            add(doc.html())
            addAll(doc.select("script:not([src])").map { it.data() + it.html() })
            addAll(
                doc.select("script[src]").mapNotNull { script ->
                    val src = resolveUrl(script.attr("src"), playerUrl)
                    runCatching { readText(src, playerUrl) }.getOrNull()
                },
            )
        }

        return inlineSources.asSequence()
            .map(::normalizePlayerText)
            .flatMap { text ->
                VIDEO_URL.findAll(text).map { it.value }
                    .plus(USERFILES_MP4.findAll(text).map { it.value })
            }
            .map { resolveUrl(it, playerUrl) }
            .firstOrNull { isSupportedVideo(it) }
    }

    private fun normalizePlayerText(text: String): String =
        text
            .replace("\\/", "/")
            .replace("\\u002F", "/")
            .replace("\\u0026", "&")
            .replace("&amp;", "&")

    private fun readText(url: String, referer: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 18_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "*/*")
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Referer", referer)
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) error("HTTP $status")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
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

    private fun verifiedGenreUrl(value: String): String? {
        val url = runCatching { URL(resolveUrl(value, baseUrl)) }.getOrNull() ?: return null
        val baseHost = runCatching { URL(baseUrl).host }.getOrNull() ?: return null
        return url.toString().takeIf {
            url.protocol == "https" &&
                url.host.equals(baseHost, ignoreCase = true) &&
                url.path.startsWith("/genre/")
        }
    }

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
        private val VIDEO_URL = Regex(
            """https?://[A-Za-z0-9._~:/?#\[\]@!$&'()*+,;%=-]+?\.(?:mp4|m3u8|webm)(?:\?[A-Za-z0-9._~:/?#\[\]@!$&'()*+,;%=-]*)?""",
            RegexOption.IGNORE_CASE,
        )
    }
}
