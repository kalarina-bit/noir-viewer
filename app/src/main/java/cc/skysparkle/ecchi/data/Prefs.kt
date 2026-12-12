package cc.skysparkle.ecchi.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("ecchi", Context.MODE_PRIVATE)

    init {
        if (sp.contains("source_url")) sp.edit().remove("source_url").apply()
    }

    var adultConfirmed: Boolean
        get() = sp.getBoolean(KEY_ADULT, false)
        set(value) = sp.edit().putBoolean(KEY_ADULT, value).apply()

    var favorites: Set<String>
        get() = sp.getStringSet(KEY_FAV, emptySet())?.toSet() ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY_FAV, value).apply()

    /** Ключи избранных эпизодов (см. [episodeKey]). */
    var favoriteEpisodes: Set<String>
        get() = sp.getStringSet(KEY_FAV_EPISODES, emptySet())?.toSet() ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY_FAV_EPISODES, value).apply()

    var playlists: List<Playlist>
        get() = readArray(KEY_PLAYLISTS) { item ->
            Playlist(
                id = item.getString("id"),
                name = item.getString("name"),
                titleIds = item.optJSONArray("titleIds").strings(),
                episodeKeys = item.optJSONArray("episodeKeys").strings(),
            )
        }
        set(value) = writeArray(KEY_PLAYLISTS, value) { playlist ->
            JSONObject()
                .put("id", playlist.id)
                .put("name", playlist.name)
                .put("titleIds", JSONArray(playlist.titleIds.toList()))
                .put("episodeKeys", JSONArray(playlist.episodeKeys.toList()))
        }

    /** Копии сохранённых тайтлов — чтобы избранное и плейлисты не зависели от главной. */
    var savedTitles: Map<String, Title>
        get() = readArray(KEY_SAVED_TITLES) { item ->
            Title(
                id = item.getString("id"),
                title = item.getString("title"),
                year = item.optInt("year"),
                rating = item.optDouble("rating", 0.0),
                poster = item.optStringOrNull("poster"),
                backdrop = item.optStringOrNull("backdrop"),
                tags = item.optJSONArray("tags").strings().toList(),
                sourceId = item.optStringOrNull("sourceId"),
            )
        }.associateBy { it.id }
        set(value) = writeArray(KEY_SAVED_TITLES, value.values.toList()) { title ->
            JSONObject()
                .put("id", title.id)
                .put("title", title.title)
                .put("year", title.year)
                .put("rating", title.rating)
                .put("poster", title.poster)
                .put("backdrop", title.backdrop)
                .put("tags", JSONArray(title.tags))
                .put("sourceId", title.sourceId)
        }

    var savedEpisodes: Map<String, SavedEpisode>
        get() = readArray(KEY_SAVED_EPISODES) { item ->
            SavedEpisode(
                titleId = item.getString("titleId"),
                titleName = item.getString("titleName"),
                number = item.getInt("number"),
                sourceId = item.optStringOrNull("sourceId"),
                thumb = item.optStringOrNull("thumb"),
                poster = item.optStringOrNull("poster"),
            )
        }.associateBy { it.key }
        set(value) = writeArray(KEY_SAVED_EPISODES, value.values.toList()) { episode ->
            JSONObject()
                .put("titleId", episode.titleId)
                .put("titleName", episode.titleName)
                .put("number", episode.number)
                .put("sourceId", episode.sourceId)
                .put("thumb", episode.thumb)
                .put("poster", episode.poster)
        }

    private fun <T> readArray(key: String, read: (JSONObject) -> T): List<T> {
        val raw = sp.getString(key, "[]") ?: "[]"
        val result = mutableListOf<T>()
        runCatching {
            val array = JSONArray(raw)
            for (index in 0 until array.length()) {
                runCatching { result += read(array.getJSONObject(index)) }
            }
        }
        return result
    }

    private fun <T> writeArray(key: String, items: List<T>, write: (T) -> JSONObject) {
        val array = JSONArray()
        items.forEach { array.put(write(it)) }
        sp.edit().putString(key, array.toString()).apply()
    }

    private fun JSONArray?.strings(): Set<String> = buildSet {
        if (this@strings == null) return@buildSet
        for (index in 0 until this@strings.length()) add(this@strings.getString(index))
    }

    private fun JSONObject.optStringOrNull(name: String): String? =
        if (isNull(name)) null else optString(name).takeIf(String::isNotBlank)

    private companion object {
        const val KEY_ADULT = "adult_confirmed"
        const val KEY_FAV = "favorites"
        const val KEY_FAV_EPISODES = "favorite_episodes"
        const val KEY_PLAYLISTS = "playlists"
        const val KEY_SAVED_TITLES = "saved_titles"
        const val KEY_SAVED_EPISODES = "saved_episodes"
    }
}
