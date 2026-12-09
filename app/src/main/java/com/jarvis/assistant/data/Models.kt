package com.jarvis.assistant.data

/** All user settings, stored locally on the phone. */
data class AppSettings(
    val provider: String = "gemini",
    val apiKey: String = "",
    val model: String = "",
    val userName: String = ""
)

/** One message in the chat. "text" is what the user sees, "raw" is what the model sent. */
data class ChatMessage(
    val text: String,
    val fromUser: Boolean,
    val raw: String = text
)
