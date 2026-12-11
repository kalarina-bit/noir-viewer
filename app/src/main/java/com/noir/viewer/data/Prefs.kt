package com.noir.viewer.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("noir", Context.MODE_PRIVATE)

    init {
        if (sp.contains("source_url")) sp.edit().remove("source_url").apply()
    }

    var adultConfirmed: Boolean
        get() = sp.getBoolean(KEY_ADULT, false)
        set(value) = sp.edit().putBoolean(KEY_ADULT, value).apply()

    var favorites: Set<String>
        get() = sp.getStringSet(KEY_FAV, emptySet())?.toSet() ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY_FAV, value).apply()

    private companion object {
        const val KEY_ADULT = "adult_confirmed"
        const val KEY_FAV = "favorites"
    }
}
