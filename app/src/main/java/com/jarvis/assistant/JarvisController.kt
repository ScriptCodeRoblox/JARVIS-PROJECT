package com.jarvis.assistant

import android.content.Context
import android.content.Intent
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jarvis.assistant.ai.ActionParser
import com.jarvis.assistant.ai.LlmClient
import com.jarvis.assistant.ai.SystemPrompt
import com.jarvis.assistant.ai.Turn
import com.jarvis.assistant.data.ChatMessage
import com.jarvis.assistant.data.MessageStore
import com.jarvis.assistant.data.Settings
import com.jarvis.assistant.tools.ActionExecutor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

/** Holds the chat, the voice and the connection with the brain. */
class JarvisController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val client = LlmClient()
    private val executor = ActionExecutor(context)
    private val store = MessageStore(context)

    val messages = mutableStateListOf<ChatMessage>()
    var status by mutableStateOf("")
    var busy by mutableStateOf(false)
    var listening by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var speakReplies by mutableStateOf(true)
    var handsFree by mutableStateOf(false)

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        messages.addAll(store.load())
        val engine = TextToSpeech(context) { code ->
            if (code == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        if (handsFree && !busy) scope.launch { startListening() }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {}
                })
                ttsReady = true
            }
        }
        tts = engine
    }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || busy) return
        error = null
        messages.add(ChatMessage(clean, true))
        store.save(messages)
        scope.launch { think() }
    }

    private suspend fun think() {
        busy = true
        status = "Conectando..."
        try {
            val settings = Settings.read(context)
            if (settings.apiKey.isBlank()) {
                throw IllegalStateException("Falta la clave API. Abre los ajustes (el engranaje) y pegala.")
            }
            val system = SystemPrompt.build(context, settings)
            var turns = messages.takeLast(24).map {
                Turn(if (it.fromUser) "user" else "assistant", it.raw)
            }
            var reply = ""
            var guard = 0
            while (guard < 3) {
                status = if (guard == 0) "Pensando..." else "Ejecutando accion..."
                val answer = client.complete(settings, system, turns)
                val actions = ActionParser.parse(answer)
                if (actions.isEmpty()) {
                    reply = ActionParser.clean(answer)
                    break
                }
                turns = turns + Turn("assistant", answer)
                val results = actions.take(3).map { action ->
                    status = "Accion: ${action.name}"
                    executor.run(action)
                }
                turns = turns + Turn(
                    "user",
                    "[RESULTADOS DE ACCIONES]\n" + results.joinToString("\n") +
                        "\nResponde ahora al usuario de forma breve y natural."
                )
                reply = ActionParser.clean(answer).ifBlank { "Listo." }
                guard++
            }

            val finalText = reply.trim().ifBlank { "No obtuve una respuesta clara. Intenta de nuevo." }
            messages.add(ChatMessage(finalText, false, finalText))
            store.save(messages)
            status = ""
            busy = false
            speak(finalText)
        } catch (e: Exception) {
            busy = false
            status = ""
            error = e.message ?: "No pude conectar. Revisa tu internet."
        }
    }

    fun speak(text: String) {
        if (!speakReplies || text.isBlank()) return
        if (!ttsReady) {
            ttsReady = runCatching { tts?.setLanguage(Locale.getDefault()) != TextToSpeech.LANG_MISSING_DATA }.getOrDefault(true)
        }
        if (!ttsReady) return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis-utterance")
    }

    fun startListening() {
        if (listening || busy) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            error = "Este telefono no tiene reconocimiento de voz. Escribe tu mensaje."
            return
        }
        error = null
        stopSpeaking()
        recognizer?.destroy()
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = sr
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) {
                listening = true
                status = "Escuchando..."
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                listening = false
                status = "Procesando..."
            }

            override fun onError(errorCode: Int) {
                listening = false
                status = ""
                when (errorCode) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> status = "No te escuche bien. Toca el micro otra vez."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> error = "Necesito el permiso de microfono."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> error = "El reconocimiento de voz necesita internet."
                }
            }

            override fun onResults(results: android.os.Bundle?) {
                listening = false
                status = ""
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) send(text)
            }

            override fun onPartialResults(partialResults: android.os.Bundle?) {}
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        })
        try {
            sr.startListening(intent)
        } catch (e: Exception) {
            listening = false
            error = "No pude activar el microfono: ${e.message}"
        }
    }

    fun stopListening() {
        listening = false
        status = ""
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    fun clearChat() {
        messages.clear()
        store.clear()
    }

    fun destroy() {
        stopListening()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
