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
data class LlmReply(val text: String, val calls: List<JarvisAction>)

/** The model answered but refused the tools. We retry without them. */
private class ToolsRejected(message: String) : Exception(message)

private class LlmHttpException(val code: Int, message: String) : Exception(message)

object Http {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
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

/** Talks to Google Gemini, OpenRouter or Groq, with real tools and live text. */
class LlmClient {

    private companion object {
        const val DEFAULT_GEMINI = "gemini-2.5-flash"
        const val FALLBACK_GEMINI = "gemini-2.5-flash"
        const val DEFAULT_OPENROUTER = "meta-llama/llama-3.3-70b-instruct:free"
        const val DEFAULT_GROQ = "llama-3.3-70b-versatile"
        const val OPENROUTER_URL = "https://openrouter.ai/api/v1/chat/completions"
        const val GROQ_URL = "https://api.groq.com/openai/v1/chat/completions"
    }

    suspend fun complete(
        settings: AppSettings,
        system: String,
        turns: List<Turn>,
        useTools: Boolean = true,
        onText: (String) -> Unit = {}
    ): LlmReply = withContext(Dispatchers.IO) {
        if (settings.apiKey.isBlank()) {
            throw IllegalStateException("Falta la clave API. Abre los ajustes y pegala.")
        }
        val cleanTurns = turns.filter { it.text.isNotBlank() }.takeLast(30)
        val withTools = useTools && settings.useTools
        try {
            call(settings, system, cleanTurns, withTools, onText)
        } catch (e: ToolsRejected) {
            call(settings, system, cleanTurns, false, onText)
        }
    }

    /** Small check used by the setup screen. */
    suspend fun test(settings: AppSettings): String = withContext(Dispatchers.IO) {
        val reply = complete(
            settings = settings,
            system = "Responde solo con la palabra OK.",
            turns = listOf(Turn("user", "Hola")),
            useTools = false
        )
        reply.text.trim().ifBlank { "Conexion correcta." }
    }

    private fun call(
        settings: AppSettings,
        system: String,
        turns: List<Turn>,
        withTools: Boolean,
        onText: (String) -> Unit
    ): LlmReply = when (settings.provider) {
        "openrouter" -> openRouter(settings, system, turns, withTools, onText)
        "groq" -> groq(settings, system, turns, withTools, onText)
        else -> gemini(settings, system, turns, withTools, onText)
    }

    private fun gemini(
        settings: AppSettings,
        system: String,
        turns: List<Turn>,
        withTools: Boolean,
        onText: (String) -> Unit
    ): LlmReply {
        val model = settings.model.ifBlank { DEFAULT_GEMINI }
        return try {
            geminiStream(settings, system, turns, withTools, model, onText)
        } catch (e: LlmHttpException) {
            if (e.code == 404 && model != FALLBACK_GEMINI) {
                geminiStream(settings, system, turns, withTools, FALLBACK_GEMINI, onText)
            } else {
                throw e
            }
        }
    }

    private fun geminiStream(
        settings: AppSettings,
        system: String,
        turns: List<Turn>,
        withTools: Boolean,
        model: String,
        onText: (String) -> Unit
    ): LlmReply {
        val body = JSONObject()
            .put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system)))
            )
            .put("contents", geminiContents(turns))
            .put(
                "generationConfig",
                JSONObject().put("temperature", 0.85).put("maxOutputTokens", 2048)
            )
        if (withTools) {
            body.put(
                "tools",
                JSONArray().put(JSONObject().put("function_declarations", ToolCatalog.geminiDeclarations()))
            )
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:streamGenerateContent?alt=sse&key=${settings.apiKey}"
        val request = Request.Builder().url(url).post(body.toString().toRequestBody(Http.JSON)).build()

        Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw fromError(response.body?.string().orEmpty(), response.code, withTools)
            }
            val source = response.body?.source()
                ?: throw IllegalStateException("Respuesta vacia del modelo.")
            val text = StringBuilder()
            val calls = mutableListOf<JarvisAction>()

            while (true) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val payload = line.substring(5).trim()
                if (payload.isEmpty() || payload == "[DONE]") continue
                val json = runCatching { JSONObject(payload) }.getOrNull() ?: continue
                val parts = json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts") ?: continue
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val piece = part.optString("text")
                    if (piece.isNotEmpty()) {
                        text.append(piece)
                        onText(text.toString())
                    }
                    val functionCall = part.optJSONObject("functionCall")
                    if (functionCall != null) {
                        val name = functionCall.optString("name")
                        if (name.isNotBlank()) {
                            calls.add(
                                JarvisAction(
                                    name.lowercase(),
                                    argsToMap(functionCall.optJSONObject("args"))
                                )
                            )
                        }
                    }
                }
            }

            if (text.isBlank() && calls.isEmpty()) {
                throw IllegalStateException("El modelo no devolvio texto. Revisa el modelo o la cuota.")
            }
            return LlmReply(text.toString(), calls)
        }
    }

    private fun openRouter(
        settings: AppSettings,
        system: String,
        turns: List<Turn>,
        withTools: Boolean,
        onText: (String) -> Unit
    ): LlmReply = openAi(
        settings, system, turns, withTools, onText,
        url = OPENROUTER_URL,
        defaultModel = DEFAULT_OPENROUTER,
        headers = mapOf("HTTP-Referer" to "https://jarvis.app", "X-Title" to "JARVIS")
    )

    /** Groq speaks the same format as OpenRouter, so it reuses the same code. */
    private fun groq(
        settings: AppSettings,
        system: String,
        turns: List<Turn>,
        withTools: Boolean,
        onText: (String) -> Unit
    ): LlmReply = openAi(
        settings, system, turns, withTools, onText,
        url = GROQ_URL,
        defaultModel = DEFAULT_GROQ,
        headers = emptyMap()
    )

    private fun openAi(
        settings: AppSettings,
        system: String,
        turns: List<Turn>,
        withTools: Boolean,
        onText: (String) -> Unit,
        url: String,
        defaultModel: String,
        headers: Map<String, String>
    ): LlmReply {
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", system))
        turns.forEach {
            messages.put(JSONObject().put("role", it.role).put("content", it.text))
        }

        val body = JSONObject()
            .put("model", settings.model.ifBlank { defaultModel })
            .put("messages", messages)
            .put("temperature", 0.85)
            .put("max_tokens", 2048)
            .put("stream", true)
        if (withTools) {
            body.put("tools", ToolCatalog.openAiTools())
            body.put("tool_choice", "auto")
        }

        val builder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${settings.apiKey}")
        headers.forEach { (name, value) -> builder.header(name, value) }
        val request = builder.post(body.toString().toRequestBody(Http.JSON)).build()

        Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw fromError(response.body?.string().orEmpty(), response.code, withTools)
            }
            val source = response.body?.source()
                ?: throw IllegalStateException("Respuesta vacia del modelo.")
            val text = StringBuilder()
            val names = mutableMapOf<Int, String>()
            val arguments = mutableMapOf<Int, StringBuilder>()

            while (true) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val payload = line.substring(5).trim()
                if (payload.isEmpty() || payload == "[DONE]") continue
                val json = runCatching { JSONObject(payload) }.getOrNull() ?: continue
                json.optJSONObject("error")?.let { throw IllegalStateException(it.optString("message")) }
                val delta = json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("delta") ?: continue

                val content = delta.optString("content")
                if (content.isNotEmpty()) {
                    text.append(content)
                    onText(text.toString())
                }

                val toolCalls = delta.optJSONArray("tool_calls")
                if (toolCalls != null) {
                    for (i in 0 until toolCalls.length()) {
                        val call = toolCalls.optJSONObject(i) ?: continue
                        val index = call.optInt("index", i)
                        val function = call.optJSONObject("function") ?: continue
                        val name = function.optString("name")
                        if (name.isNotBlank()) names[index] = name
                        val argumentsPart = function.optString("arguments")
                        if (argumentsPart.isNotEmpty()) {
                            arguments.getOrPut(index) { StringBuilder() }.append(argumentsPart)
                        }
                    }
                }
            }

            val calls = names.mapNotNull { (index, name) ->
                val raw = arguments[index]?.toString().orEmpty()
                val args = runCatching {
                    if (raw.isBlank()) JSONObject() else JSONObject(raw)
                }.getOrNull() ?: JSONObject()
                JarvisAction(name.lowercase(), argsToMap(args))
            }

            if (text.isBlank() && calls.isEmpty()) {
                throw IllegalStateException("El modelo no devolvio respuesta. Prueba otro modelo en los ajustes.")
            }
            return LlmReply(text.toString(), calls)
        }
    }

    private fun geminiContents(turns: List<Turn>): JSONArray {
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
        return contents
    }

    private fun argsToMap(args: JSONObject?): Map<String, String> {
        val map = mutableMapOf<String, String>()
        if (args == null) return map
        val keys = args.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            map[key] = args.optString(key)
        }
        return map
    }

    private fun fromError(body: String, code: Int, withTools: Boolean): Exception {
        val detail = try {
            val json = JSONObject(body)
            json.optJSONObject("error")?.optString("message")
                ?: json.optJSONArray("error")?.optJSONObject(0)?.optString("message")
                ?: ""
        } catch (e: Exception) {
            ""
        }

        if (withTools && (code == 400 || (code == 404 && detail.contains("tool", true)))) {
            return ToolsRejected("El modelo no acepta herramientas.")
        }

        val hint = when (code) {
            400 -> "La peticion fue rechazada. Revisa el modelo en los ajustes."
            401, 403 -> "La clave API no es valida o no tiene permiso."
            404 -> "El modelo no existe. Escribe otro nombre en los ajustes."
            429 -> "Demasiadas peticiones o cuota agotada. Espera un momento."
            500, 502, 503, 504 -> "El proveedor de IA no responde ahora. Intenta en un minuto."
            else -> "Error del proveedor (codigo $code)."
        }
        return LlmHttpException(code, if (detail.isBlank()) hint else "$hint\n$detail")
    }
}
