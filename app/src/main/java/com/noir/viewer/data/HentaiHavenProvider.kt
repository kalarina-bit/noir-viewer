package com.noir.viewer.data

import android.os.Build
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

        val body = JSONObject().apply {
            put("sdkInt", Build.VERSION.SDK_INT)
            put("board", Build.BOARD)
            put("brand", Build.BRAND)
            put("device", Build.DEVICE)
            put("display", Build.DISPLAY)
            put("fingerprint", Build.FINGERPRINT)
            put("hardware", Build.HARDWARE)
            put("host", Build.HOST)
            put("id", Build.ID)
            put("manufacturer", Build.MANUFACTURER)
            put("model", Build.MODEL)
            put("product", Build.PRODUCT)
            put("tags", Build.TAGS)
            put("type", Build.TYPE)
        }
        val connection = (URL(baseUrl.trimEnd('/') + "/warden").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body.toString()) }
            val status = connection.responseCode
            val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val envelope = try {
                JSONObject(response)
            } catch (_: Exception) {
                val detail = response.take(240).replace(Regex("\\s+"), " ")
                error("Ответ токена не является JSON (HTTP $status): $detail")
            }
            val message = sequenceOf("message", "error", "detail")
                .mapNotNull { envelope.optString(it).takeIf(String::isNotBlank) }
                .firstOrNull()
            if (status !in 200..299) {
                error("Не удалось получить токен каталога: HTTP $status${message?.let { " — $it" } ?: ""}")
            }
            if (envelope.has("success") && !envelope.optBoolean("success")) {
                error(message ?: "Сервис отклонил запрос токена")
            }
            val tokenData = envelope.optJSONObject("data") ?: envelope
            val token = sequenceOf("token", "warden", "wardenToken", "access_token")
                .mapNotNull { tokenData.optString(it).takeIf(String::isNotBlank) }
                .firstOrNull()
                ?: error(
                    buildString {
                        append("Ответ сервиса не содержит токен (поля: ")
                        append(tokenData.keys().asSequence().joinToString().ifBlank { "нет" })
                        append(')')
                        message?.let { append(": $it") }
                    }
                )
            wardenToken = token
            tokenExpiresAt = tokenData.optLong(
                "expiration",
                envelope.optLong("expiration", now + 3600),
            )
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

    private fun stripHtml(value: String): String =
        value.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()

    companion object {
        const val DEFAULT_BASE_URL = "https://api.hentaihaven.app/v1"
    }
}
