package com.jarvis.assistant.ai

import com.jarvis.assistant.data.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class Turn(val role: String, val text: String)

object Http {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    val JSON = "application/json; charset=utf-8".toMediaType()

    fun get(url: String, userAgent: String = "Mozilla/5.0 (Linux; Android 13) JARVIS/1.0"): String {
        val request = Request.Builder().url(url).header("User-Agent", userAgent).get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
            return body
        }
    }
}

/** Talks to Google Gemini or OpenRouter. */
class LlmClient {

    private companion object {
        const val FALLBACK_GEMINI = "gemini-2.5-flash"
    }

    suspend fun complete(settings: AppSettings, system: String, turns: List<Turn>): String =
        withContext(Dispatchers.IO) {
            if (settings.apiKey.isBlank()) {
                throw IllegalStateException("Falta la clave API. Abre los ajustes y pégala.")
            }
            val cleanTurns = turns.filter { it.text.isNotBlank() }.takeLast(30)
            if (settings.provider == "openrouter") openRouter(settings, system, cleanTurns)
            else gemini(settings, system, cleanTurns)
        }

    private fun gemini(settings: AppSettings, system: String, turns: List<Turn>): String {
        val model = settings.model.ifBlank { "gemini-2.5-flash" }
        return try {
            geminiCall(settings, system, turns, model)
        } catch (e: Exception) {
            val text = e.message.orEmpty()
            if (model != FALLBACK_GEMINI && (text.contains("404") || text.contains("no existe"))) {
                geminiCall(settings, system, turns, FALLBACK_GEMINI)
            } else {
                throw e
            }
        }
    }

    private fun geminiCall(settings: AppSettings, system: String, turns: List<Turn>, model: String): String {
        val contents = JSONArray()
        var lastRole = ""
        for (turn in turns) {
            val role = if (turn.role == "assistant") "model" else "user"
            if (role == lastRole && contents.length() > 0) {
                contents.getJSONObject(contents.length() - 1)
                    .getJSONArray("parts")
                    .put(JSONObject().put("text", turn.text))
            } else {
                contents.put(
                    JSONObject().put("role", role)
                        .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
                )
                lastRole = role
            }
        }

        val body = JSONObject()
            .put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system)))
            )
            .put("contents", contents)
            .put(
                "generationConfig",
                JSONObject().put("temperature", 0.85).put("maxOutputTokens", 1600)
            )

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${settings.apiKey}"
        val request = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(Http.JSON))
            .build()

        Http.client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException(friendlyError(text, response.code))
            val json = JSONObject(text)
            val candidates = json.optJSONArray("candidates")
                ?: throw IllegalStateException(friendlyError(text, 200))
            val first = candidates.optJSONObject(0)
                ?: throw IllegalStateException("El modelo no respondió. Revisa la clave, el modelo o la cuota.")
            val parts = first.optJSONObject("content")?.optJSONArray("parts")
                ?: throw IllegalStateException("Respuesta vacía del modelo.")
            val builder = StringBuilder()
            for (i in 0 until parts.length()) {
                builder.append(parts.getJSONObject(i).optString("text"))
            }
            if (builder.isBlank()) {
                val reason = first.optString("finishReason")
                throw IllegalStateException("El modelo devolvió una respuesta vacía ($reason).")
            }
            return builder.toString()
        }
    }

    private fun openRouter(settings: AppSettings, system: String, turns: List<Turn>): String {
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", system))
        turns.forEach {
            messages.put(JSONObject().put("role", it.role).put("content", it.text))
        }

        val body = JSONObject()
            .put("model", settings.model.ifBlank { "meta-llama/llama-3.3-70b-instruct:free" })
            .put("messages", messages)
            .put("temperature", 0.85)
            .put("max_tokens", 1600)

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .header("Authorization", "Bearer ${settings.apiKey}")
            .header("HTTP-Referer", "https://jarvis.app")
            .header("X-Title", "JARVIS")
            .post(body.toString().toRequestBody(Http.JSON))
            .build()

        Http.client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException(friendlyError(text, response.code))
            val json = JSONObject(text)
            val choices = json.optJSONArray("choices")
                ?: throw IllegalStateException(friendlyError(text, 200))
            val message = choices.optJSONObject(0)?.optJSONObject("message")
                ?: throw IllegalStateException("El modelo no respondió.")
            val content = message.optString("content")
            if (content.isBlank()) throw IllegalStateException("El modelo devolvió una respuesta vacía.")
            return content
        }
    }

    private fun friendlyError(body: String, code: Int): String {
        val detail = try {
            val json = JSONObject(body)
            json.optJSONObject("error")?.optString("message")
                ?: json.optJSONArray("error")?.optJSONObject(0)?.optString("message")
                ?: ""
        } catch (e: Exception) {
            ""
        }
        val hint = when (code) {
            401, 403 -> "La clave API no es válida o no tiene permiso."
            404 -> "El modelo no existe. Prueba con otro nombre en los ajustes."
            429 -> "Demasiadas peticiones. Espera un momento e intenta de nuevo."
            400 -> "La petición fue rechazada por el proveedor."
            else -> "Error del proveedor (código $code)."
        }
        return if (detail.isBlank()) hint else "$hint\n$detail"
    }
}
