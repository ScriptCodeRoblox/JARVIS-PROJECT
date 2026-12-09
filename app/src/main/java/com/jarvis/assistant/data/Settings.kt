package com.jarvis.assistant.data

import android.content.Context

object Settings {
    private const val PREFS = "jarvis_prefs"

    fun defaultModel(provider: String): String =
        if (provider == "openrouter") "meta-llama/llama-3.3-70b-instruct:free"
        else "gemini-2.5-flash"

    fun read(context: Context): AppSettings {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val provider = p.getString("provider", "gemini") ?: "gemini"
        return AppSettings(
            provider = provider,
            apiKey = p.getString("api_key", "") ?: "",
            model = p.getString("model", defaultModel(provider)) ?: defaultModel(provider),
            userName = p.getString("user_name", "") ?: ""
        )
    }

    fun save(context: Context, settings: AppSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("provider", settings.provider)
            .putString("api_key", settings.apiKey.trim())
            .putString("model", settings.model.trim())
            .putString("user_name", settings.userName.trim())
            .apply()
    }

    fun isConfigured(context: Context): Boolean = read(context).apiKey.isNotBlank()
}
