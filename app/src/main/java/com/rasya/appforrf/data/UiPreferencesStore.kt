package com.rasya.appforrf.data

import android.content.Context

class UiPreferencesStore(context: Context) {
    private val preferences = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    var darkMode: Boolean
        get() = preferences.getBoolean(KEY_DARK_MODE, false)
        set(value) {
            preferences.edit().putBoolean(KEY_DARK_MODE, value).apply()
        }

    private companion object {
        const val FILE_NAME = "ui_preferences"
        const val KEY_DARK_MODE = "dark_mode"
    }
}
