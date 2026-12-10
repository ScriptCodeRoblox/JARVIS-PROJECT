package com.jarvis.assistant.data

import android.content.Context
import org.json.JSONArray

/** Long term memory: small notes the assistant saves about the user. */
object Memory {
    private const val PREFS = "jarvis_memory"
    private const val KEY = "notes"

    fun list(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun add(context: Context, note: String) {
        val clean = note.trim()
        if (clean.isBlank()) return
        val notes = list(context).toMutableList()
        notes.remove(clean)
        notes.add(clean)
        save(context, notes.takeLast(60))
    }

    fun remove(context: Context, note: String) {
        val notes = list(context).toMutableList()
        notes.remove(note)
        save(context, notes)
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }

    private fun save(context: Context, notes: List<String>) {
        val arr = JSONArray()
        notes.forEach { arr.put(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, arr.toString()).apply()
    }
}
