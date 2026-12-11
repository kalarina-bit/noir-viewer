package com.noir.viewer.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Парсер каталога. Формат описан в README.md и в app/src/main/assets/catalog.json.
 */
object CatalogParser {

    fun parse(json: String): List<Title> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("titles") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            runCatching { parseTitle(arr.getJSONObject(i)) }.getOrNull()
        }.distinctBy { it.id }
    }

    private fun parseTitle(o: JSONObject): Title {
        val name = o.getString("title")
        return Title(
            id = o.str("id") ?: name,
            title = name,
            genre = o.str("genre") ?: "",
            category = o.str("category") ?: "",
            year = o.optInt("year", 0),
            rating = o.optDouble("rating", 0.0).takeIf { !it.isNaN() } ?: 0.0,
            duration = o.str("duration") ?: "",
            description = o.str("description") ?: "",
            poster = o.str("poster"),
            backdrop = o.str("backdrop"),
            tags = o.optJSONArray("tags").strings(),
            episodes = o.optJSONArray("episodes").objects().mapIndexed { idx, e ->
                Episode(
                    number = e.optInt("number", idx + 1),
                    title = e.str("title") ?: "Эпизод ${idx + 1}",
                    date = e.str("date") ?: "",
                    thumb = e.str("thumb"),
                    video = e.str("video"),
                )
            },
            gallery = o.optJSONArray("gallery").strings(),
        )
    }

    private fun JSONObject.str(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else (0 until length()).map { getString(it) }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
}
