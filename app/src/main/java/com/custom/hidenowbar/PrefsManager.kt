package com.custom.hidenowbar

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences

object PrefsManager {
    const val PREFS_NAME = "nowbar_module_prefs"
    const val KEY_HIDE_NOWBAR = "hide_lockscreen_nowbar"
    const val DEFAULT_HIDE_NOWBAR = true

    @SuppressLint("WorldReadableFiles")
    @Suppress("DEPRECATION")
    fun getPrefs(context: Context): SharedPreferences {
        return try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE)
        } catch (e: SecurityException) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }
}
