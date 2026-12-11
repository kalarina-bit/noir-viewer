package com.noir.viewer.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("noir", Context.MODE_PRIVATE)

    var adultConfirmed: Boolean
        get() = sp.getBoolean(KEY_ADULT, false)
        set(value) = sp.edit().putBoolean(KEY_ADULT, value).apply()

    var sourceUrl: String
        get() = sp.getString(KEY_SOURCE, "").orEmpty()
        set(value) = sp.edit().putString(KEY_SOURCE, value).apply()

    var favorites: Set<String>
        get() = sp.getStringSet(KEY_FAV, emptySet())?.toSet() ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY_FAV, value).apply()

    private companion object {
        const val KEY_ADULT = "adult_confirmed"
        const val KEY_SOURCE = "source_url"
        const val KEY_FAV = "favorites"
    }
}
