package com.jarvis.assistant.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

object Settings {
    private const val PREFS = "jarvis_prefs"
    private const val SECURE_PREFS = "jarvis_secure"

    @Volatile
    private var cached: SharedPreferences? = null

    fun defaultModel(provider: String): String = when (provider) {
        "openrouter" -> "meta-llama/llama-3.3-70b-instruct:free"
        "groq" -> "llama-3.3-70b-versatile"
        else -> "gemini-2.5-flash"
    }

    fun providerLabel(provider: String): String = when (provider) {
        "openrouter" -> "OpenRouter"
        "groq" -> "Groq"
        else -> "Gemini"
    }

    /** Tries encrypted storage first. Falls back to normal storage if the phone refuses. */
    private fun prefs(context: Context): SharedPreferences {
        cached?.let { return it }
        val plain = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val secure = try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                SECURE_PREFS,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            plain
        }

        if (secure !== plain && !secure.getBoolean("migrated", false)) {
            val editor = secure.edit()
            plain.getString("api_key", null)?.let { editor.putString("api_key", it) }
            plain.getString("provider", null)?.let { editor.putString("provider", it) }
            plain.getString("model", null)?.let { editor.putString("model", it) }
            plain.getString("user_name", null)?.let { editor.putString("user_name", it) }
            plain.getString("voice_name", null)?.let { editor.putString("voice_name", it) }
            if (plain.contains("speech_rate")) {
                editor.putFloat("speech_rate", plain.getFloat("speech_rate", 1f))
            }
            listOf("hands_free", "speak_replies", "use_tools").forEach { key ->
                if (plain.contains(key)) editor.putBoolean(key, plain.getBoolean(key, false))
            }
            editor.putBoolean("migrated", true).apply()
            plain.edit().clear().apply()
        }
        cached = secure
        return secure
    }

    fun read(context: Context): AppSettings {
        val p = prefs(context)
        val provider = p.getString("provider", "gemini") ?: "gemini"
        return AppSettings(
            provider = provider,
            apiKey = p.getString("api_key", "") ?: "",
            model = p.getString("model", defaultModel(provider)) ?: defaultModel(provider),
            userName = p.getString("user_name", "") ?: "",
            handsFree = p.getBoolean("hands_free", false),
            speakReplies = p.getBoolean("speak_replies", true),
            speechRate = p.getFloat("speech_rate", 1f),
            voiceName = p.getString("voice_name", "") ?: "",
            useTools = p.getBoolean("use_tools", true)
        )
    }

    fun save(context: Context, settings: AppSettings) {
        prefs(context).edit()
            .putString("provider", settings.provider)
            .putString("api_key", settings.apiKey.trim())
            .putString("model", settings.model.trim())
            .putString("user_name", settings.userName.trim())
            .putBoolean("hands_free", settings.handsFree)
            .putBoolean("speak_replies", settings.speakReplies)
            .putFloat("speech_rate", settings.speechRate)
            .putString("voice_name", settings.voiceName)
            .putBoolean("use_tools", settings.useTools)
            .apply()
    }

    fun update(context: Context, change: (AppSettings) -> AppSettings) {
        save(context, change(read(context)))
    }

    fun isConfigured(context: Context): Boolean = read(context).apiKey.isNotBlank()

    /** Guesses the provider from the shape of the key, so the user does not have to choose. */
    fun detectProvider(key: String): String? {
        val clean = key.trim()
        return when {
            clean.startsWith("AIza") -> "gemini"
            clean.startsWith("gsk_") -> "groq"
            clean.startsWith("sk-or-") -> "openrouter"
            clean.startsWith("sk-") -> "openrouter"
            else -> null
        }
    }
}
