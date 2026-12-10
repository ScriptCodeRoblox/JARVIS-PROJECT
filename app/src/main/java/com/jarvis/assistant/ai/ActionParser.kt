package com.jarvis.assistant.ai

import org.json.JSONObject

data class JarvisAction(val name: String, val args: Map<String, String>)

/**
 * Reads tool calls written as text, for models that do not support real tools.
 * Accepts [[ACTION:{...}]], ACTION: {...} and a JSON object with an "action" key.
 */
object ActionParser {
    private val patterns = listOf(
        Regex("""\[\[\s*ACTION\s*:\s*(\{.*?\})\s*\]\]""", RegexOption.DOT_MATCHES_ALL),
        Regex("""ACTION\s*:\s*(\{[^\n]*?\})"""),
        Regex("""```json\s*(\{[^`]*?"action"[^`]*?\})\s*```""", RegexOption.DOT_MATCHES_ALL)
    )

    fun parse(text: String): List<JarvisAction> {
        val found = mutableListOf<JarvisAction>()
        for (pattern in patterns) {
            for (match in pattern.findAll(text)) {
                val action = toAction(match.groupValues[1]) ?: continue
                val already = found.any { it.name == action.name && it.args == action.args }
                if (!already) found.add(action)
            }
        }
        return found
    }

    private fun toAction(json: String): JarvisAction? = try {
        val obj = JSONObject(json)
        val name = obj.optString("action")
        if (name.isBlank()) null else {
            val args = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key != "action") args[key] = obj.optString(key)
            }
            JarvisAction(name.lowercase().trim(), args)
        }
    } catch (e: Exception) {
        null
    }

    fun clean(text: String): String {
        var result = text
        patterns.forEach { result = it.replace(result, "") }
        return result.trim()
    }
}
