package com.foodfinder.app.data

import android.content.Context
import com.foodfinder.app.BuildConfig

object ServerConfig {
    private const val PREFS_NAME = "server_prefs"
    private const val KEY_URL = "api_base_url"

    fun getUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_URL, null) ?: BuildConfig.API_BASE_URL
    }

    fun setUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_URL, url).apply()
    }
}
