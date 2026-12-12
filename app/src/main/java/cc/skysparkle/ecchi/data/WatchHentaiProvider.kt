package cc.skysparkle.ecchi.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer

/** Эпизод есть, но ни один плеер не отдаёт прямую ссылку на видео. */
class NoVideoSourceException(message: String) : Exception(message)

internal class WatchHentaiProvider(
    private val baseUrl: String = BASE_URL,
) : CatalogProvider {
    override val id = "watchhentai"
    override val label = "Watch Hentai"

    /** Короткий кеш HTML-страниц: повторное открытие тайтла или жанра не ходит в сеть. */
    private val pageCache = object : LinkedHashMap<String, Pair<Long, String>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, String>>) =
            size > PAGE_CACHE_SIZE
    }

    override suspend fun load(): List<Title> = withContext(Dispatchers.IO) {
        parseCatalog(document("$baseUrl/", cache = false)).also { titles ->
            if (titles.isEmpty()) error("$label: no series cards on the home page")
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
            error("Cannot resolve genre URL")
        }
        parseCatalog(document(targetUrl))
    }

    override suspend fun loadTitle(title: Title): Title = withContext(Dispatchers.IO) {
        val url = title.sourceId ?: error("Series URL is missing")
        val doc = document(url)
        val name = doc.selectFirst("#single .tv-single-hero h1, #single h1")
            ?.text()?.trim()?.takeIf(String::isNotBlank) ?: title.title
        val poster = doc.selectFirst(".tv-single-hero img[itemprop=image], .tv-single-hero .poster img")
            ?.let(::imageUrl) ?: title.poster
        val backdrop = doc.selectFirst("meta[property=og:image]")?.attr("content")?.takeIf(String::isNotBlank)
        val description = doc.selectFirst(".tv-single-synopsis__body, [itemprop=description]")
            ?.text()?.trim().orEmpty()
        val genreLinks = doc.select(".dt_mainmeta nav.genres a, .tv-single-hero .genres a")
        val tags = genreLinks
            .map { it.text().trim() }
            .filter(String::isNotBlank)
            .distinct()
        val genreUrls = genreLinks.mapNotNull { link ->
            val genre = link.text().trim()
            val genreUrl = link.absUrl("href")
            if (genre.isNotBlank() && genreUrl.isNotBlank()) genre to genreUrl else null
        }.toMap()
        val episodeLinks = doc.select(
            "#single .tv-single-hero__watch[href*='/videos/'], #single a[href*='/videos/']",
        ).distinctBy { it.absUrl("href") }
        val episodes = episodeLinks.mapIndexedNotNull { index, link ->
            val episodeUrl = link.absUrl("href").takeIf(String::isNotBlank)
                ?: return@mapIndexedNotNull null
            val label = sequenceOf(link.attr("title"), link.text())
                .firstOrNull(String::isNotBlank)
                .orEmpty()
            val number = EPISODE_NUMBER.find(label)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: index + 1
            Episode(number = number, sourceId = episodeUrl, thumb = link.selectFirst("img")?.let(::imageUrl))
        }
            // Кнопка «Watch Now» ведёт на тот же эпизод, что и его карточка; карточка с кадром важнее.
            .groupBy { it.sourceId }.values
            .map { same -> same.firstOrNull { it.thumb != null } ?: same.first() }
            .sortedBy { it.number }

        title.copy(
            title = name,
            poster = poster,
            backdrop = backdrop ?: title.backdrop,
            description = description,
            tags = tags.ifEmpty { title.tags },
            genreUrls = title.genreUrls + genreUrls,
            year = RELEASE_YEAR.find(doc.selectFirst(".tv-single-hero")?.text().orEmpty())
                ?.value?.toIntOrNull() ?: title.year,
            episodes = episodes,
        )
    }

    override suspend fun loadEpisode(title: Title, episode: Episode, exclude: Set<String>): Episode =
        withContext(Dispatchers.IO) {
            val episodeUrl = episode.sourceId ?: error("Episode URL is missing")
            // Файлы лежат по постоянной схеме, поэтому сначала пробуем её — без загрузки страниц:
            // /videos/<slug>-episode-<n>-id-01/ → userfiles.net/files/<S>/<slug>/<slug>-<n>_1080p.mp4
            // Если файла там нет, плеер сообщит об ошибке и мы перейдём к страницам плеера.
            guessedVideo(episodeUrl, episode.number)?.takeIf { it !in exclude }?.let {
                return@withContext episode.copy(video = it)
            }
            // Страницы эпизода и плеера не кешируем: так всегда видна актуальная ссылка.
            val episodeDoc = document(episodeUrl, cache = false)
            val iframe = episodeDoc.selectFirst(
                "#search_iframe, iframe[data-primary-player-url], iframe[src]",
            )
            val playerUrls = buildList {
                iframe?.let {
                    add(it.attr("data-primary-player-url"))
                    add(it.attr("data-alternate-player-url"))
                    add(it.attr("src"))
                }
                addAll(episodeDoc.select("meta[itemprop=contentUrl]").map { it.attr("content") })
            }.map { it.trim() }
                .filter(String::isNotBlank)
                .distinct()

            if (playerUrls.isEmpty()) throw NoVideoSourceException("Episode page has no player URL")

            // Сначала основной плеер, потом запасные; ссылки, которые уже не запустились, пропускаем.
            for (playerUrl in playerUrls) {
                val resolvedPlayerUrl = resolveUrl(playerUrl, episodeUrl)
                if (isSupportedVideo(resolvedPlayerUrl)) {
                    if (resolvedPlayerUrl !in exclude) return@withContext episode.copy(video = resolvedPlayerUrl)
                    continue
                }
                val playerDoc = runCatching {
                    document(resolvedPlayerUrl, referer = episodeUrl, cache = false)
                }.getOrNull() ?: continue
                val videoUrl = findDirectVideos(playerDoc, resolvedPlayerUrl).firstOrNull { it !in exclude }
                if (videoUrl != null) return@withContext episode.copy(video = videoUrl)
            }

            throw NoVideoSourceException("Players expose no playable MP4/HLS/WebM source")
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
            val cardImage = posterAndBackdrop(
                card.selectFirst(".hero-tv-backdrop img, .poster img, .image img")?.let(::imageUrl),
            )
            val genreUrls = card.select("a[href*='/genre/']")
                .mapNotNull { tagLink ->
                    val genre = tagLink.text().trim()
                    val genreUrl = tagLink.absUrl("href")
                    if (genre.isNotBlank() && genreUrl.isNotBlank()) genre to genreUrl else null
                }.toMap()

            Title(
                id = "$id:${slug(url)}",
                title = name,
                year = year,
                rating = rating,
                poster = cardImage.first,
                backdrop = cardImage.second,
                tags = tags,
                genreUrls = genreUrls,
                sourceId = url,
            )
        }.groupBy { it.id }.values.map { same -> same.reduce(::mergeCards) }
    }

    /**
     * В карусели главной сайт даёт не постер, а уменьшенный широкий кадр
     * (/uploads/<год>/<название>/backdrop1_thumb.jpg). Постер лежит рядом: …/poster.jpg.
     * Возвращает (постер, запасной широкий кадр в полном размере).
     */
    private fun posterAndBackdrop(image: String?): Pair<String?, String?> {
        if (image == null) return null to null
        val file = image.substringBefore('?').substringAfterLast('/')
        if (!BACKDROP_FILE.matches(file)) return image to null
        var folder = image.substringBefore('?').substringBeforeLast('/')
        // Иногда кадр лежит в папке эпизода (…/<название>/1/backdrop1_thumb.jpg).
        if (folder.substringAfterLast('/').all(Char::isDigit)) folder = folder.substringBeforeLast('/')
        return "$folder/poster.jpg" to image.replace("_thumb.", ".")
    }

    /** Один тайтл встретился на странице дважды: берём настоящий постер и всё, что известно. */
    private fun mergeCards(a: Title, b: Title): Title = a.copy(
        poster = if (a.backdrop != null && b.backdrop == null) b.poster ?: a.poster else a.poster ?: b.poster,
        backdrop = a.backdrop ?: b.backdrop,
        year = a.year.takeIf { it > 0 } ?: b.year,
        rating = a.rating.takeIf { it > 0 } ?: b.rating,
        tags = (a.tags + b.tags).distinct(),
        genreUrls = b.genreUrls + a.genreUrls,
    )

    private fun guessedVideo(episodeUrl: String, number: Int): String? {
        val path = runCatching { URL(episodeUrl).path.trim('/') }.getOrNull() ?: return null
        val match = EPISODE_SLUG.find(path.substringAfterLast('/')) ?: return null
        val slug = match.groupValues[1]
        val episodeNumber = match.groupValues[2].toIntOrNull() ?: number
        val letter = slug.first().uppercaseChar()
        return "https://userfiles.net/files/$letter/$slug/$slug-${episodeNumber}_1080p.mp4"
    }

    /** Все прямые ссылки на видео со страницы плеера, по порядку и без повторов. */
    private fun findDirectVideos(doc: Document, playerUrl: String): Sequence<String> {
        val elementUrls = doc.select(
            "video[src], video source[src], video[data-src], video source[data-src]",
        ).asSequence().mapNotNull { source ->
            val value = sequenceOf("src", "data-src")
                .mapNotNull { source.attr(it).takeIf(String::isNotBlank) }
                .firstOrNull() ?: return@mapNotNull null
            val mime = source.attr("type").lowercase()
            resolveUrl(value, doc.location()).takeIf {
                isSupportedVideo(it) || mime in SUPPORTED_MIME_TYPES
            }
        }

        // Сначала сама страница и встроенные скрипты; внешние скрипты качаются по одному,
        // только если раньше ссылок не нашлось.
        val inlineSources = sequenceOf(doc.html()) +
            doc.select("script:not([src])").asSequence().map { it.data() + it.html() }
        val externalSources = doc.select("script[src]").asSequence().mapNotNull { script ->
            val src = resolveUrl(script.attr("src"), playerUrl)
            runCatching { readText(src, playerUrl) }.getOrNull()
        }
        val textUrls = (inlineSources + externalSources)
            .map(::normalizePlayerText)
            .flatMap { text ->
                VIDEO_URL.findAll(text).map { it.value } + USERFILES_MP4.findAll(text).map { it.value }
            }
            .map { resolveUrl(it, playerUrl) }
            .filter { isSupportedVideo(it) }

        return (elementUrls + textUrls).distinct()
    }

    private fun normalizePlayerText(text: String): String =
        text
            .replace("\\/", "/")
            .replace("\\u002F", "/")
            .replace("\\u0026", "&")
            .replace("&amp;", "&")

    private fun readText(url: String, referer: String): String =
        fetch(url, accept = "*/*", referer = referer)

    private fun document(url: String, referer: String? = null, cache: Boolean = true): Document {
        val now = System.currentTimeMillis()
        val cached = if (cache) synchronized(pageCache) { pageCache[url] } else null
        val html = cached?.takeIf { now - it.first < PAGE_CACHE_TTL_MS }?.second
            ?: fetch(url, accept = "text/html,application/xhtml+xml", referer = referer).also { fresh ->
                synchronized(pageCache) { pageCache[url] = now to fresh }
            }
        return Jsoup.parse(html, url)
    }

    private fun fetch(url: String, accept: String, referer: String?): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 25_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", USER_AGENT)
            if (referer != null) setRequestProperty("Referer", referer)
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) error("$label: HTTP $status")
            return connection.inputStream.bufferedReader().use { it.readText() }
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

    private fun slug(url: String): String =
        runCatching { URL(url).path.trimEnd('/').substringAfterLast('/') }
            .getOrDefault(url)
            .ifBlank { url }

    companion object {
        private const val BASE_URL = "https://watchhentai.net"
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
        const val REFERER = "$BASE_URL/"
        private const val PAGE_CACHE_SIZE = 48
        private const val PAGE_CACHE_TTL_MS = 10 * 60 * 1000L
        private val RELEASE_YEAR = Regex("\\b(?:19|20)\\d{2}\\b")
        private val RATING = Regex("\\b(\\d+(?:\\.\\d+)?)\\b")
        private val EPISODE_NUMBER = Regex("(?i)episode\\s*(\\d+)")
        private val BACKDROP_FILE = Regex("(?i)backdrop\\d*(?:_thumb)?\\.(?:jpe?g|png|webp)")
        private val EPISODE_SLUG = Regex("^([a-z0-9-]+?)-episode-(\\d+)(?:-id-\\d+)?$")
        private val SUPPORTED_EXTENSIONS = listOf(".mp4", ".m3u8", ".webm")
        private val SUPPORTED_MIME_TYPES = setOf(
            "video/mp4",
            "application/vnd.apple.mpegurl",
            "application/x-mpegurl",
            "video/webm",
        )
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
