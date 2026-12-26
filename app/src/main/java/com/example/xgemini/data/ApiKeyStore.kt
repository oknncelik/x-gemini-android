package com.example.xgemini.data

import android.content.Context
import com.example.xgemini.BuildConfig

interface ApiKeyProvider {
    fun getApiKey(): String
    fun saveApiKey(key: String)
    fun hasApiKey(): Boolean = getApiKey().isNotBlank()
}

class SharedPreferencesApiKeyStore(context: Context) : ApiKeyProvider {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getApiKey(): String {
        val stored = prefs.getString(KEY_GEMINI_API, null)?.trim()
        if (!stored.isNullOrEmpty()) {
            return stored
        }
        return BuildConfig.GEMINI_API_KEY.trim()
    }

    override fun saveApiKey(key: String) {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) {
            prefs.edit().remove(KEY_GEMINI_API).apply()
        } else {
            prefs.edit().putString(KEY_GEMINI_API, trimmed).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "xgemini_prefs"
        private const val KEY_GEMINI_API = "gemini_api_key"
    }
}
