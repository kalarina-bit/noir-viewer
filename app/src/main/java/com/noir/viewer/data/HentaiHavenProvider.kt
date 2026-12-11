package com.noir.viewer.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal class HentaiHavenProvider(
    private val baseUrl: String = DEFAULT_BASE_URL,
) : CatalogProvider {
    override val id = "hentaihaven"
    override val label = "HentaiHaven"

    @Volatile
    private var wardenToken: String? = null
    @Volatile
    private var tokenExpiresAt = 0L

    override suspend fun load(): List<Title> = withContext(Dispatchers.IO) {
        val data = request("/hentai/home").getJSONObject("data")
        val titles = mutableListOf<Title>()
        val keys = data.keys()
        while (keys.hasNext()) {
            val section = data.optJSONArray(keys.next()) ?: continue
            titles += section.toTitles()
        }
        titles.distinctBy { it.id }
    }

    override suspend fun search(query: String): List<Title> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query.trim(), Charsets.UTF_8.name())
        val response = request("/search?q=$encoded&offset=0&page=1")
        response.optJSONArray("data")?.toTitles() ?: emptyList()
    }

    override suspend fun loadTitle(title: Title): Title = withContext(Dispatchers.IO) {
        val sourceId = title.sourceId ?: error("Не найден идентификатор тайтла")
        val response = request("/hentai/${pathSegment(sourceId)}")
        val data = response.optJSONObject("data")
            ?: error(response.optString("data").takeIf { it.isNotBlank() } ?: "Тайтл не найден")
        data.toTitle()
    }

    override suspend fun loadEpisode(title: Title, episode: Episode): Episode =
        withContext(Dispatchers.IO) {
            val seriesId = title.sourceId ?: error("Не найден идентификатор тайтла")
            val episodeId = episode.sourceId ?: error("Не найден идентификатор эпизода")
            val response = request(
                "/hentai/${pathSegment(seriesId)}/episode/${pathSegment(episodeId)}"
            )
            val data = response.optJSONObject("data")
                ?: error(response.optString("data").takeIf { it.isNotBlank() } ?: "Эпизод не найден")
            data.toEpisode(0)
        }

    private fun request(path: String, retryUnauthorized: Boolean = true): JSONObject {
        val token = getToken(force = false)
        val connection = (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            if (token != null) setRequestProperty("warden", token)
        }
        try {
            val status = connection.responseCode
            if (status == HttpURLConnection.HTTP_UNAUTHORIZED ||
                status == HttpURLConnection.HTTP_FORBIDDEN
            ) {
                if (retryUnauthorized) {
                    connection.disconnect()
                    getToken(force = true)
                    return request(path, retryUnauthorized = false)
                }
            }
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) error("Сервис каталога ответил HTTP $status")
            val envelope = JSONObject(body)
            if (envelope.has("success") && !envelope.optBoolean("success")) {
                error(envelope.optString("message").ifBlank { "Ошибка сервиса каталога" })
            }
            return envelope
        } finally {
            connection.disconnect()
        }
    }

    @Synchronized
    private fun getToken(force: Boolean): String? {
        val now = System.currentTimeMillis() / 1000
        if (!force && !wardenToken.isNullOrBlank() && now < tokenExpiresAt - 60) {
            return wardenToken
        }

        val fields = linkedMapOf(
            "sdkInt" to "33",
            "board" to "goldfish_x86_64",
            "brand" to "google",
            "display" to "sdk_gphone_x86_64-userdebug 13 TE1A.220922.028 10190541 dev-keys",
            "fingerprint" to "google/sdk_gphone_x86_64/emu64xa:13/TE1A.220922.028/10190541:userdebug/dev-keys",
            "manufacturer" to "Google",
            "model" to "sdk_gphone_x86_64",
        )
        val body = fields.entries.joinToString("&") { (key, value) ->
            "${formEncode(key)}=${formEncode(value)}"
        }
        val connection = (URL(baseUrl.trimEnd('/') + "/warden").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
        }
        try {
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body) }
            val status = connection.responseCode
            val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) error("Не удалось получить токен каталога: HTTP $status")
            val tokenData = JSONObject(response).optJSONObject("data")
                ?: error("Сервис каталога не вернул данные токена")
            val token = tokenData.optString("token").takeIf { it.isNotBlank() }
                ?: error("Сервис каталога не вернул токен")
            wardenToken = token
            tokenExpiresAt = tokenData.optLong("expiration", now + 3600)
            return token
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONArray.toTitles(): List<Title> =
        (0 until length()).map { index ->
            (optJSONObject(index) ?: error("Некорректный элемент каталога API: $index")).toTitle()
        }

    private fun JSONObject.toTitle(): Title {
        val name = optString("post_title").ifBlank { optString("title") }
        val id = optStringOrNull("post_ID") ?: optStringOrNull("id") ?: name
        require(name.isNotBlank() && id.isNotBlank()) { "В ответе API отсутствует id или название" }
        val tags = optJSONArray("taxonomies").toStringList("name")
        val episodes = (optJSONArray("post_episodes") ?: optJSONArray("episodes"))
            .toEpisodes()
        val rating = optString("post_rate").toDoubleOrNull() ?: 0.0
        val year = optString("post_date").take(4).toIntOrNull() ?: 0
        val count = optString("post_episodes_count").toIntOrNull() ?: episodes.size
        return Title(
            id = "${this@HentaiHavenProvider.id}:$id",
            title = name,
            genre = tags.joinToString(", "),
            category = label,
            year = year,
            rating = rating,
            duration = if (count > 0) "$count эп." else "",
            description = stripHtml(optString("post_content")),
            poster = optStringOrNull("post_thumbnail") ?: optStringOrNull("thumbnail"),
            backdrop = optStringOrNull("post_thumbnail") ?: optStringOrNull("thumbnail"),
            tags = tags,
            episodes = episodes,
            providerId = this@HentaiHavenProvider.id,
            sourceId = id,
        )
    }

    private fun JSONArray?.toEpisodes(): List<Episode> =
        if (this == null) emptyList() else (0 until length()).map { index ->
            (optJSONObject(index) ?: error("Некорректный эпизод API: $index")).toEpisode(index)
        }

    private fun JSONObject.toEpisode(index: Int): Episode {
        return Episode(
            number = index + 1,
            title = optString("chapter_name").ifBlank { optString("title") }
                .ifBlank { "Эпизод ${index + 1}" },
            date = optString("chapter_date"),
            thumb = optStringOrNull("chapter_thumbnail") ?: optStringOrNull("thumbnail"),
            video = optStringOrNull("chapter_content") ?: optStringOrNull("video"),
            sourceId = optStringOrNull("chapter_id") ?: optStringOrNull("id"),
        )
    }

    private fun JSONArray?.toStringList(key: String): List<String> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { index ->
            optJSONObject(index)?.optString(key)?.takeIf { it.isNotBlank() }
        }

    private fun JSONObject.optStringOrNull(key: String): String? =
        optString(key).takeIf { it.isNotBlank() && it != "null" }

    private fun pathSegment(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun formEncode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun stripHtml(value: String): String =
        value.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()

    companion object {
        const val DEFAULT_BASE_URL = "https://api.hentaihaven.app/v1"
    }
}
