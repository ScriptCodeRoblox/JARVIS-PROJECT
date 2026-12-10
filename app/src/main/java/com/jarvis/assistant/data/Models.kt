package com.jarvis.assistant.data

/** All user settings, stored on the phone (the API key is encrypted). */
data class AppSettings(
    val provider: String = "gemini",
    val apiKey: String = "",
    val model: String = "",
    val userName: String = "",
    val handsFree: Boolean = false,
    val speakReplies: Boolean = true,
    val speechRate: Float = 1f,
    val voiceName: String = "",
    val useTools: Boolean = true
)

/** One message in the chat. "text" is what the user sees, "raw" is what the model sent. */
data class ChatMessage(
    val text: String,
    val fromUser: Boolean,
    val raw: String = text,
    val time: Long = System.currentTimeMillis()
)
