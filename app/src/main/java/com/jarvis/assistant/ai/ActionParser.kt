package com.jarvis.assistant.ai

import org.json.JSONObject

data class JarvisAction(val name: String, val args: Map<String, String>)

/**
 * Reads tool calls that the model writes like:
 * [[ACTION:{"action":"open_app","query":"whatsapp"}]]
 */
object ActionParser {
    private val regex = Regex("""\[\[ACTION:(\{.*?\})\]\]""", RegexOption.DOT_MATCHES_ALL)

    fun parse(text: String): List<JarvisAction> =
        regex.findAll(text).mapNotNull { match ->
            try {
                val obj = JSONObject(match.groupValues[1])
                val name = obj.optString("action")
                if (name.isBlank()) return@mapNotNull null
                val args = mutableMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "action") args[key] = obj.optString(key)
                }
                JarvisAction(name.lowercase(), args)
            } catch (e: Exception) {
                null
            }
        }.toList()

    fun clean(text: String): String = regex.replace(text, "").trim()
}
