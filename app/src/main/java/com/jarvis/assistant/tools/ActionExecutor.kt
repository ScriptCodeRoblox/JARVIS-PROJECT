package com.jarvis.assistant.tools

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings as AndroidSettings
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jarvis.assistant.ai.Http
import com.jarvis.assistant.ai.JarvisAction
import com.jarvis.assistant.data.Memory
import com.jarvis.assistant.notifications.NotificationStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Runs the actions that JARVIS asks for on the phone. */
class ActionExecutor(private val context: Context) {

    suspend fun run(action: JarvisAction): String = withContext(Dispatchers.IO) {
        try {
            when (action.name) {
                "open_app" -> openApp(action.args["query"].orEmpty())
                "list_apps" -> listApps()
                "open_url" -> openUrl(action.args["url"].orEmpty())
                "web_search" -> webSearch(action.args["query"].orEmpty())
                "weather" -> weather(action.args["city"].orEmpty())
                "remember" -> {
                    Memory.add(context, action.args["note"].orEmpty())
                    "Dato guardado en memoria."
                }
                "recall" -> Memory.list(context).joinToString("\n")
                    .ifBlank { "La memoria esta vacia." }
                "forget" -> {
                    Memory.clear(context)
                    "Memoria borrada."
                }
                "time" -> time()
                "battery" -> battery()
                "flashlight" -> flashlight(isTruthy(action.args["on"]))
                "dial" -> dial(action.args["number"].orEmpty())
                "send_sms" -> sendSms(action.args["number"].orEmpty(), action.args["text"].orEmpty())
                "call_contact" -> callContact(action.args["name"].orEmpty())
                "send_whatsapp" -> sendWhatsapp(
                    action.args["contact"].orEmpty(),
                    action.args["text"].orEmpty()
                )
                "read_calendar" -> readCalendar()
                "read_notifications" -> readNotifications()
                "alarm" -> alarm(
                    action.args["hour"]?.toIntOrNull() ?: 8,
                    action.args["minute"]?.toIntOrNull() ?: 0,
                    action.args["label"].orEmpty()
                )
                "timer" -> timer(action.args["seconds"]?.toIntOrNull() ?: 60)
                "volume" -> volume(action.args["level"]?.toIntOrNull() ?: 8)
                "media" -> media(action.args["command"].orEmpty())
                "settings" -> {
                    context.startActivity(
                        Intent(AndroidSettings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    "Abri los ajustes de Android."
                }
                else -> "Accion desconocida: ${action.name}"
            }
        } catch (e: Exception) {
            "No pude completar ${action.name}: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    private fun isTruthy(value: String?): Boolean {
        val text = value?.trim()?.lowercase() ?: return true
        return text == "true" || text == "1" || text == "on" || text == "si" || text == "encender"
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun openApp(query: String): String {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
        val q = query.lowercase().trim()
        if (q.isBlank()) return "Necesito el nombre de la app."
        val match = apps.firstOrNull { it.loadLabel(pm).toString().lowercase() == q }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase().contains(q) }
            ?: apps.firstOrNull { it.activityInfo.packageName.lowercase().contains(q) }
            ?: return "No encontre una app llamada \"$query\". Prueba con list_apps."
        val label = match.loadLabel(pm).toString()
        val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?: return "Encontre $label pero no pude abrirla."
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return "Abri $label."
    }

    private fun listApps(): String {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val names = pm.queryIntentActivities(intent, 0)
            .map { it.loadLabel(pm).toString() }
            .distinct()
            .sorted()
        return if (names.isEmpty()) "No pude leer la lista de apps."
        else "Apps instaladas: " + names.joinToString(", ")
    }

    private fun openUrl(url: String): String {
        if (url.isBlank()) return "Necesito una direccion web."
        val fixed = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(fixed)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return "Abri $fixed."
    }

    private fun webSearch(query: String): String {
        if (query.isBlank()) return "Necesito una busqueda."
        val encoded = URLEncoder.encode(query, "UTF-8")

        val html = runCatching {
            Http.get("https://lite.duckduckgo.com/lite/?q=$encoded")
        }.getOrDefault("")

        val titles = Regex("""result-link["']?[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(html).map { stripHtml(it.groupValues[1]) }.filter { it.isNotBlank() }.toList()
        val snippets = Regex("""result-snippet["']?[^>]*>(.*?)</td>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(html).map { stripHtml(it.groupValues[1]) }.filter { it.isNotBlank() }.toList()

        if (titles.size >= 2) {
            val out = StringBuilder("Resultados de busqueda para \"$query\":\n")
            for (i in 0 until minOf(5, titles.size)) {
                out.append("- ").append(titles[i])
                if (i < snippets.size) out.append(": ").append(snippets[i].take(260))
                out.append("\n")
            }
            return out.toString()
        }

        val fallback = runCatching {
            Http.get("https://r.jina.ai/https://duckduckgo.com/html/?q=$encoded")
        }.getOrDefault("")

        return if (fallback.isNotBlank()) {
            "Resultados para \"$query\":\n" + fallback.take(2400)
        } else {
            "No pude leer resultados de internet en este momento."
        }
    }

    private fun weather(city: String): String {
        val encoded = URLEncoder.encode(city, "UTF-8").replace("+", "%20")
        val url = "https://wttr.in/$encoded?format=j1"
        val body = Http.get(url)
        val json = JSONObject(body)
        val current = json.getJSONArray("current_condition").getJSONObject(0)
        val desc = current.getJSONArray("weatherDesc").getJSONObject(0).optString("value")
        val area = json.optJSONArray("nearest_area")?.optJSONObject(0)
            ?.optJSONArray("areaName")?.optJSONObject(0)?.optString("value")
            .orEmpty()
        val where = area.ifBlank { city.ifBlank { "tu zona" } }
        return "Clima en $where: $desc, ${current.optString("temp_C")} grados (sensacion ${current.optString("FeelsLikeC")}), " +
            "humedad ${current.optString("humidity")} por ciento, viento ${current.optString("windspeedKmph")} km/h."
    }

    private fun time(): String =
        "Son las " + SimpleDateFormat("HH:mm", Locale("es", "ES")).format(Date()) +
            " del " + SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy", Locale("es", "ES")).format(Date()) + "."

    private fun battery(): String {
        val manager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val charging = manager.isCharging
        return "Bateria al $level por ciento" + if (charging) ", cargando." else "."
    }

    private fun flashlight(on: Boolean): String {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = manager.cameraIdList.firstOrNull {
            manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "Este telefono no tiene linterna disponible."
        manager.setTorchMode(id, on)
        return if (on) "Linterna encendida." else "Linterna apagada."
    }

    private fun dial(number: String): String {
        if (number.isBlank()) return "Necesito un numero."
        context.startActivity(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${number.trim()}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return "Abri el marcador con el numero $number."
    }

    private fun sendSms(number: String, text: String): String {
        val uri = if (number.isBlank()) Uri.parse("smsto:") else Uri.parse("smsto:${number.trim()}")
        context.startActivity(
            Intent(Intent.ACTION_SENDTO, uri)
                .putExtra("sms_body", text)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return "Abri la app de mensajes con el texto listo."
    }

    private fun findContactNumber(name: String): Pair<String, String>? {
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) return null
        val uri = Uri.withAppendedPath(
            ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI,
            Uri.encode(name)
        )
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        var number: String? = null
        var label = name
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                label = cursor.getString(0) ?: name
                number = cursor.getString(1)
            }
        }
        val found = number ?: return null
        return label to found
    }

    private fun callContact(name: String): String {
        if (name.isBlank()) return "Necesito el nombre del contacto."
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
            return "Necesito permiso de contactos. Activalo en Ajustes > Permisos del telefono."
        }
        val found = findContactNumber(name) ?: return "No encontre el contacto \"$name\"."
        context.startActivity(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(found.second)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return "Te preparo la llamada a ${found.first}."
    }

    private fun sendWhatsapp(contact: String, text: String): String {
        if (contact.isBlank()) return "Necesito el nombre o el numero del contacto."
        val digits = contact.filter { it.isDigit() }
        val number = if (digits.length >= 7) digits else findContactNumber(contact)?.second?.filter { it.isDigit() }
        if (number.isNullOrBlank()) {
            if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
                return "Necesito permiso de contactos para buscar a \"$contact\"."
            }
            return "No encontre un numero para \"$contact\"."
        }
        val encoded = if (text.isBlank()) "" else "?text=" + URLEncoder.encode(text, "UTF-8")
        val url = "https://wa.me/$number$encoded"
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return "Abri WhatsApp con el mensaje listo para $contact."
    }

    private fun readCalendar(): String {
        if (!hasPermission(Manifest.permission.READ_CALENDAR)) {
            return "Necesito permiso de calendario. Activalo en Ajustes > Permisos del telefono."
        }
        val now = System.currentTimeMillis()
        val until = now + 7L * 24 * 60 * 60 * 1000
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(now.toString())
            .appendPath(until.toString())
            .build()
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN
        )
        val format = SimpleDateFormat("EEE d MMM, HH:mm", Locale("es", "ES"))
        val events = mutableListOf<String>()
        try {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                CalendarContract.Instances.BEGIN + " ASC"
            )?.use { cursor ->
                while (cursor.moveToNext() && events.size < 8) {
                    val title = cursor.getString(0) ?: "(sin titulo)"
                    events.add(format.format(Date(cursor.getLong(1))) + ": " + title)
                }
            }
        } catch (e: Exception) {
            return "No pude leer el calendario: ${e.message}"
        }
        return if (events.isEmpty()) "No hay eventos en los proximos 7 dias."
        else "Proximos eventos:\n" + events.joinToString("\n")
    }

    private fun readNotifications(): String {
        val enabled = NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
        if (!enabled) {
            return "Necesito acceso a las notificaciones. Activalo en Ajustes > Permisos del telefono > Notificaciones."
        }
        val items = NotificationStore.recent()
        return if (items.isEmpty()) "No hay notificaciones recientes."
        else "Notificaciones recientes:\n" + items.joinToString("\n")
    }

    private fun alarm(hour: Int, minute: Int, label: String): String {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (label.isNotBlank()) intent.putExtra(AlarmClock.EXTRA_MESSAGE, label)
        context.startActivity(intent)
        return "Alarma puesta a las ${"%02d:%02d".format(hour, minute)}."
    }

    private fun timer(seconds: Int): String {
        val safe = seconds.coerceIn(1, 24 * 3600)
        context.startActivity(
            Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, safe)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return "Temporizador de $safe segundos iniciado."
    }

    private fun volume(level: Int): String {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val value = level.coerceIn(0, max)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0)
        return "Volumen multimedia en $value de $max."
    }

    private fun media(command: String): String {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val code = when (command.lowercase().trim()) {
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous", "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        return "Listo, envie la orden de musica."
    }

    private fun stripHtml(text: String): String =
        text.replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#x27;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
