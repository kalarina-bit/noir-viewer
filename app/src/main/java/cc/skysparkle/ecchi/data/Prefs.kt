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

    var playlists: List<Playlist>
        get() {
            val raw = sp.getString(KEY_PLAYLISTS, "[]") ?: "[]"
            val result = mutableListOf<Playlist>()
            runCatching {
                val array = JSONArray(raw)
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    val ids = item.optJSONArray("titleIds") ?: JSONArray()
                    val titleIds = buildSet {
                        for (idIndex in 0 until ids.length()) add(ids.getString(idIndex))
                    }
                    result += Playlist(
                        id = item.getString("id"),
                        name = item.getString("name"),
                        titleIds = titleIds,
                    )
                }
            }
            return result
        }
        set(value) {
            val array = JSONArray()
            value.forEach { playlist ->
                val ids = JSONArray()
                playlist.titleIds.forEach { ids.put(it) }
                array.put(
                    JSONObject()
                        .put("id", playlist.id)
                        .put("name", playlist.name)
                        .put("titleIds", ids),
                )
            }
            sp.edit().putString(KEY_PLAYLISTS, array.toString()).apply()
        }

    private companion object {
        const val KEY_ADULT = "adult_confirmed"
        const val KEY_FAV = "favorites"
        const val KEY_PLAYLISTS = "playlists"
    }
}
