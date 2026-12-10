package com.jarvis.assistant.ai

import org.json.JSONArray
import org.json.JSONObject

data class ToolParam(val name: String, val description: String)
data class ToolSpec(
    val name: String,
    val description: String,
    val params: List<ToolParam> = emptyList()
)

/** The actions JARVIS can do. They are offered to the model as real tools. */
object ToolCatalog {

    val tools: List<ToolSpec> = listOf(
        ToolSpec("open_app", "Abre una app instalada en el telefono.", listOf(ToolParam("query", "Nombre o parte del nombre de la app."))),
        ToolSpec("list_apps", "Lista las apps instaladas en el telefono."),
        ToolSpec("open_url", "Abre una pagina web en el navegador.", listOf(ToolParam("url", "Direccion web completa."))),
        ToolSpec("web_search", "Busca informacion actual en internet y devuelve resultados.", listOf(ToolParam("query", "Lo que se quiere buscar."))),
        ToolSpec("weather", "Clima actual de una ciudad.", listOf(ToolParam("city", "Ciudad. Vacio para la ubicacion aproximada."))),
        ToolSpec("remember", "Guarda un dato duradero sobre el usuario en la memoria.", listOf(ToolParam("note", "Dato corto y claro, por ejemplo 'Le gusta el cafe sin azucar'."))),
        ToolSpec("recall", "Devuelve todo lo guardado en la memoria."),
        ToolSpec("forget", "Borra toda la memoria."),
        ToolSpec("time", "Fecha y hora actuales."),
        ToolSpec("battery", "Nivel de bateria del telefono."),
        ToolSpec("flashlight", "Enciende o apaga la linterna.", listOf(ToolParam("on", "true para encender, false para apagar."))),
        ToolSpec("dial", "Abre el marcador con un numero.", listOf(ToolParam("number", "Numero de telefono."))),
        ToolSpec("send_sms", "Abre la app de mensajes con el texto preparado.", listOf(ToolParam("number", "Numero de telefono."), ToolParam("text", "Texto del mensaje."))),
        ToolSpec("call_contact", "Llama o marca a un contacto por su nombre.", listOf(ToolParam("name", "Nombre del contacto."))),
        ToolSpec("send_whatsapp", "Abre un chat de WhatsApp con el texto preparado.", listOf(ToolParam("contact", "Nombre del contacto o numero."), ToolParam("text", "Texto del mensaje."))),
        ToolSpec("read_calendar", "Lee los proximos eventos del calendario."),
        ToolSpec("read_notifications", "Lee las notificaciones recientes del telefono."),
        ToolSpec("alarm", "Pone una alarma.", listOf(ToolParam("hour", "Hora en formato 24 horas, de 0 a 23."), ToolParam("minute", "Minutos, de 0 a 59."), ToolParam("label", "Etiqueta de la alarma."))),
        ToolSpec("timer", "Pone un temporizador.", listOf(ToolParam("seconds", "Duracion en segundos."))),
        ToolSpec("volume", "Cambia el volumen multimedia.", listOf(ToolParam("level", "Nivel de 0 a 15."))),
        ToolSpec("media", "Controla la musica.", listOf(ToolParam("command", "play, pause, next o previous."))),
        ToolSpec("settings", "Abre los ajustes de Android.")
    )

    fun geminiDeclarations(): JSONArray = JSONArray().apply {
        tools.forEach { tool ->
            val declaration = JSONObject()
                .put("name", tool.name)
                .put("description", tool.description)
            if (tool.params.isNotEmpty()) {
                val properties = JSONObject()
                val required = JSONArray()
                tool.params.forEach { param ->
                    properties.put(
                        param.name,
                        JSONObject().put("type", "STRING").put("description", param.description)
                    )
                    required.put(param.name)
                }
                declaration.put(
                    "parameters",
                    JSONObject().put("type", "OBJECT")
                        .put("properties", properties)
                        .put("required", required)
                )
            }
            put(declaration)
        }
    }

    fun openAiTools(): JSONArray = JSONArray().apply {
        tools.forEach { tool ->
            val properties = JSONObject()
            val required = JSONArray()
            tool.params.forEach { param ->
                properties.put(
                    param.name,
                    JSONObject().put("type", "string").put("description", param.description)
                )
                required.put(param.name)
            }
            val parameters = JSONObject().put("type", "object").put("properties", properties)
            if (required.length() > 0) parameters.put("required", required)
            put(
                JSONObject().put("type", "function").put(
                    "function",
                    JSONObject()
                        .put("name", tool.name)
                        .put("description", tool.description)
                        .put("parameters", parameters)
                )
            )
        }
    }

    fun promptList(): String = buildString {
        appendLine("Acciones disponibles:")
        tools.forEach { tool ->
            append("- ").append(tool.name)
            if (tool.params.isNotEmpty()) {
                append(" (")
                append(tool.params.joinToString(", ") { it.name })
                append(")")
            }
            append(": ").append(tool.description).append('\n')
        }
    }
}
