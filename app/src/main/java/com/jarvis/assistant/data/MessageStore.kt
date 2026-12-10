package com.jarvis.assistant.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Saves the chat on the phone so JARVIS remembers the conversation after a restart. */
class MessageStore(private val context: Context) {
    private val file: File get() = File(context.filesDir, "history.json")

    fun load(): List<ChatMessage> = try {
        if (!file.exists()) emptyList()
        else {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                ChatMessage(
                    text = o.optString("text"),
                    fromUser = o.optBoolean("fromUser"),
                    raw = o.optString("raw", o.optString("text")),
                    time = o.optLong("time", System.currentTimeMillis())
                )
            }.filter { it.text.isNotBlank() }
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun save(messages: List<ChatMessage>) {
        try {
            val arr = JSONArray()
            messages.takeLast(60).forEach {
                arr.put(
                    JSONObject()
                        .put("text", it.text)
                        .put("fromUser", it.fromUser)
                        .put("raw", it.raw)
                        .put("time", it.time)
                )
            }
            file.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    fun clear() {
        try {
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
    }
}
