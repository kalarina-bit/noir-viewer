package com.noir.viewer.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal class HanimeProvider : HtmlCatalogProvider(
    id = "hanime",
    label = "Hanime.tv",
    baseUrl = "https://hanime.tv",
) {
    override suspend fun load(): List<Title> = withContext(Dispatchers.IO) {
        parseCards(document("$baseUrl/browse/trending"))
    }

    override suspend fun search(query: String): List<Title> = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("blacklist", emptyList<String>())
            .put("brands", emptyList<String>())
            .put("order_by", "created_at_unix")
            .put("page", 0)
            .put("tags", emptyList<String>())
            .put("search_text", query.trim())
            .put("tags_mode", "AND")
            .toString()
        val response = requestJson(
            "https://search.htv-services.com",
            method = "POST",
            body = body,
        )
        val hits = response.optJSONArray("hits") ?: return@withContext emptyList()
        (0 until hits.length()).mapNotNull { index ->
            hits.optJSONObject(index)?.let { item ->
                val slug = item.optString("slug").takeIf(String::isNotBlank) ?: return@mapNotNull null
                val url = "$baseUrl/videos/hentai/$slug"
                title(
                    sourceId = url,
                    name = item.optString("name"),
                    image = item.optString("cover_url").ifBlank { item.optString("poster_url") },
                    description = item.optString("description"),
                    tags = item.stringArray("tags"),
                )
            }
        }
    }

    override suspend fun loadTitle(title: Title): Title = withContext(Dispatchers.IO) {
        val url = title.sourceId ?: error("Не найден адрес тайтла")
        val doc = document(url)
        val name = doc.selectFirst("h1")?.text()?.trim().takeUnless { it.isNullOrBlank() } ?: title.title
        val image = doc.selectFirst("meta[property=og:image]")?.attr("content")
            .takeUnless { it.isNullOrBlank() } ?: title.poster
        val description = doc.selectFirst("meta[name=description]")?.attr("content")
            .takeUnless { it.isNullOrBlank() } ?: title.description
        val tags = doc.select("a[href^='/browse/tags/']").map { it.text().trim() }.filter(String::isNotBlank)
        title.copy(
            title = name,
            poster = image,
            backdrop = image,
            description = description.orEmpty(),
            genre = tags.joinToString(", ").ifBlank { title.genre },
            tags = tags.ifEmpty { title.tags },
            episodes = listOf(
                Episode(number = 1, title = name, thumb = image, sourceId = url, webUrl = url)
            ),
        )
    }

    override fun parseCards(doc: Document): List<Title> =
        doc.select("a[href^='/videos/hentai/']").mapNotNull { link ->
            val url = link.absUrl("href").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val image = link.selectFirst("img")
            title(
                sourceId = url,
                name = image?.attr("alt").orEmpty().ifBlank { link.attr("title") },
                image = image?.absUrl("src"),
            )
        }.distinctBy { it.id }
}

internal class HentaiStreamProvider : HtmlCatalogProvider(
    id = "hentaistream",
    label = "HentaiStream",
    baseUrl = "https://tube.hentaistream.com",
) {
    override suspend fun load(): List<Title> = withContext(Dispatchers.IO) {
        parseCards(document("$baseUrl/"))
    }

    override suspend fun search(query: String): List<Title> = withContext(Dispatchers.IO) {
        parseCards(document("$baseUrl/?s=${encode(query)}"))
    }

    override suspend fun loadTitle(title: Title): Title = withContext(Dispatchers.IO) {
        val url = title.sourceId ?: error("Не найден адрес тайтла")
        val doc = document(url)
        val name = doc.selectFirst(".videotitle")?.text()?.trim()?.removePrefix("¤")?.trim()
            .takeUnless { it.isNullOrBlank() }
            ?: doc.selectFirst("meta[property=og:title]")?.attr("content")?.removePrefix("Watch ")?.trim()
            ?: title.title
        val image = doc.selectFirst("meta[property=og:image]")?.attr("content")
            .takeUnless { it.isNullOrBlank() } ?: title.poster
        val tags = doc.select("a[rel=tag]").map { it.text().trim() }.filter(String::isNotBlank).distinct()
        title.copy(
            title = name,
            poster = image,
            backdrop = image,
            genre = tags.joinToString(", "),
            tags = tags,
            description = doc.selectFirst("meta[property=og:description]")?.attr("content").orEmpty(),
            episodes = listOf(Episode(number = 1, title = name, thumb = image, webUrl = url, sourceId = url)),
        )
    }

    override fun parseCards(doc: Document): List<Title> =
        doc.select(".content .post, div.post").mapNotNull { card ->
            val link = card.selectFirst("p.posttitle a[href], div.postimg a[href]")
                ?: return@mapNotNull null
            val url = link.absUrl("href").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val image = card.selectFirst("img")
            title(
                sourceId = url,
                name = link.attr("title").ifBlank { link.text() },
                image = image?.absUrl("data-src").orEmpty().ifBlank { image?.absUrl("src").orEmpty() },
            )
        }.distinctBy { it.id }
}

internal class HentaiFreakProvider : HtmlCatalogProvider(
    id = "hentaifreak",
    label = "HentaiFreak",
    baseUrl = "https://hentaifreak.org",
) {
    override suspend fun load(): List<Title> = withContext(Dispatchers.IO) {
        parseCards(document("$baseUrl/"))
    }

    override suspend fun search(query: String): List<Title> = withContext(Dispatchers.IO) {
        parseCards(document("$baseUrl/?s=${encode(query)}"))
    }

    override suspend fun loadTitle(title: Title): Title = withContext(Dispatchers.IO) {
        val url = title.sourceId ?: error("Не найден адрес тайтла")
        val doc = document(url)
        val name = doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
            .orEmpty().removeSuffix(" - Hentai Stream and Download").trim().ifBlank { title.title }
        val image = doc.selectFirst("meta[property=og:image]")?.attr("content")
            .takeUnless { it.isNullOrBlank() } ?: title.poster
        val tags = doc.select("div.hentaitags a[rel=tag]")
            .map { it.text().trim() }.filter(String::isNotBlank).distinct()
        val description = doc.selectFirst("meta[name=description]")?.attr("content").orEmpty()
        title.copy(
            title = name,
            poster = image,
            backdrop = image,
            description = description,
            genre = tags.joinToString(", "),
            tags = tags,
            episodes = listOf(Episode(number = 1, title = name, thumb = image, webUrl = url, sourceId = url)),
        )
    }

    override fun parseCards(doc: Document): List<Title> =
        doc.select("div#content-masonry article.hentry").mapNotNull { card ->
            val link = card.selectFirst("h2.entry-title > a[href]") ?: return@mapNotNull null
            val url = link.absUrl("href").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val image = card.selectFirst("img.post-featured-image")
            title(
                sourceId = url,
                name = link.text().trim(),
                image = image?.absUrl("data-src").orEmpty().ifBlank { image?.absUrl("src").orEmpty() },
            )
        }.distinctBy { it.id }
}

internal class HentaiMamaProvider : HtmlCatalogProvider(
    id = "hentaimama",
    label = "Hentaimama",
    baseUrl = "https://hentaimama.io",
) {
    override suspend fun load(): List<Title> = withContext(Dispatchers.IO) {
        parseCards(document("$baseUrl/hentai-series/"))
    }

    override suspend fun search(query: String): List<Title> = withContext(Dispatchers.IO) {
        parseCards(document("$baseUrl/search/${encode(query).replace("+", "%20")}/"))
    }

    override suspend fun loadTitle(title: Title): Title = withContext(Dispatchers.IO) {
        val url = title.sourceId ?: error("Не найден адрес тайтла")
        val doc = document(url)
        val name = doc.selectFirst("h1")?.text()?.trim().takeUnless { it.isNullOrBlank() } ?: title.title
        val image = doc.selectFirst("meta[property=og:image]")?.attr("content")
            .takeUnless { it.isNullOrBlank() } ?: title.poster
        val tags = doc.select(".dt_mainmeta nav.genres a, .sgeneros a")
            .map { it.text().trim() }.filter(String::isNotBlank).distinct()
        val episodes = doc.select("a[href*='/episodes/']").mapIndexedNotNull { index, link ->
            val episodeUrl = link.absUrl("href").takeIf(String::isNotBlank) ?: return@mapIndexedNotNull null
            val episodeName = link.selectFirst("h3")?.text()?.trim().takeUnless { it.isNullOrBlank() }
                ?: link.text().trim().ifBlank { "Episode ${index + 1}" }
            val number = Regex("/episode-(\\d+)/").find(episodeUrl)?.groupValues?.get(1)?.toIntOrNull()
                ?: index + 1
            Episode(
                number = number,
                title = episodeName,
                thumb = link.selectFirst("img")?.absUrl("src"),
                sourceId = episodeUrl,
                webUrl = episodeUrl,
            )
        }.distinctBy { it.webUrl }
        title.copy(
            title = name,
            poster = image,
            backdrop = image,
            description = doc.selectFirst("meta[name=description]")?.attr("content").orEmpty(),
            genre = tags.joinToString(", "),
            tags = tags,
            episodes = episodes.ifEmpty {
                listOf(Episode(number = 1, title = name, thumb = image, webUrl = url, sourceId = url))
            },
        )
    }

    override fun parseCards(doc: Document): List<Title> =
        doc.select("article.series-card").mapNotNull { card ->
            val link = card.selectFirst("a.sc-poster[href]") ?: return@mapNotNull null
            val url = link.absUrl("href").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val image = card.selectFirst("img")
            val name = card.selectFirst("h3.sc-title a")?.text()?.trim()
                .takeUnless { it.isNullOrBlank() }
                ?: card.selectFirst("h3.sc-title")?.text()?.trim()
                ?: image?.attr("alt").orEmpty()
            title(
                sourceId = url,
                name = name,
                image = image?.absUrl("src"),
            )
        }.distinctBy { it.id }
}

internal abstract class HtmlCatalogProvider(
    final override val id: String,
    final override val label: String,
    protected val baseUrl: String,
) : CatalogProvider {
    protected abstract fun parseCards(doc: Document): List<Title>

    protected fun document(url: String): Document {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 18_000
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) error("$label ответил HTTP $status")
            return connection.inputStream.bufferedReader().use { Jsoup.parse(it.readText(), url) }
        } finally {
            connection.disconnect()
        }
    }

    protected fun requestJson(url: String, method: String = "GET", body: String? = null): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 18_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", USER_AGENT)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body) }
            val status = connection.responseCode
            if (status !in 200..299) error("$label ответил HTTP $status")
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(response)
        } finally {
            connection.disconnect()
        }
    }

    protected fun title(
        sourceId: String,
        name: String,
        image: String?,
        description: String = "",
        tags: List<String> = emptyList(),
    ): Title {
        val cleanName = name.trim().ifBlank { "Без названия" }
        val key = sourceId.substringAfterLast('/').ifBlank { sourceId }
        return Title(
            id = "$id:$key",
            title = cleanName,
            genre = tags.joinToString(", "),
            category = label,
            year = 0,
            rating = 0.0,
            duration = "",
            description = description,
            poster = image?.takeIf(String::isNotBlank),
            backdrop = image?.takeIf(String::isNotBlank),
            tags = tags,
            providerId = id,
            sourceId = sourceId,
        )
    }

    protected fun encode(value: String): String = URLEncoder.encode(value.trim(), Charsets.UTF_8.name())

    protected fun JSONObject.stringArray(key: String): List<String> {
        val array = optJSONArray(key) ?: run {
            val raw = optString(key).takeIf(String::isNotBlank) ?: return emptyList()
            runCatching { org.json.JSONArray(raw) }.getOrNull() ?: return emptyList()
        }
        return (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
    }

    override suspend fun loadTitle(title: Title): Title = withContext(Dispatchers.IO) {
        val url = title.sourceId ?: error("Не найден адрес тайтла")
        val doc = document(url)
        val name = doc.selectFirst("h1")?.text()?.trim().takeUnless { it.isNullOrBlank() } ?: title.title
        val image = doc.selectFirst("meta[property=og:image]")?.attr("content")
            .takeUnless { it.isNullOrBlank() } ?: title.poster
        title.copy(
            title = name,
            poster = image,
            backdrop = image,
            description = doc.selectFirst("meta[name=description]")?.attr("content").orEmpty(),
            episodes = listOf(
                Episode(number = 1, title = name, thumb = image, sourceId = url, webUrl = url)
            ),
        )
    }

    override suspend fun loadEpisode(title: Title, episode: Episode): Episode =
        episode.takeIf { !it.webUrl.isNullOrBlank() }
            ?: error("Для эпизода не задан адрес просмотра")

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
    }
}
