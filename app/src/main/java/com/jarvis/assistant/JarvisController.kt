package com.jarvis.assistant

import android.content.Context
import android.content.Intent
import android.os.Bundle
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
import com.jarvis.assistant.data.AppSettings
import com.jarvis.assistant.data.ChatMessage
import com.jarvis.assistant.data.MessageStore
import com.jarvis.assistant.data.Settings
import com.jarvis.assistant.tools.ActionExecutor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

data class VoiceInfo(val name: String, val label: String)

/** Holds the chat, the voice and the connection with the brain. */
class JarvisController(private val context: Context) {

    enum class ListeningMode { NONE, WAKE, COMMAND }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val client = LlmClient()
    private val executor = ActionExecutor(context)
    private val store = MessageStore(context)

    private var settings: AppSettings = Settings.read(context)

    val messages = mutableStateListOf<ChatMessage>()
    val voices = mutableStateListOf<VoiceInfo>()

    var status by mutableStateOf("")
    var liveText by mutableStateOf("")
    var busy by mutableStateOf(false)
    var listening by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var canRetry by mutableStateOf(false)
    var handsFree by mutableStateOf(settings.handsFree)
    var ttsReady by mutableStateOf(false)

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var listeningMode = ListeningMode.NONE
    private var wakeLoop = false
    private var wakeScheduled = false
    private var spokenIndex = 0
    private var destroyed = false

    init {
        messages.addAll(store.load())
        initTts()
    }

    // ---------------------------------------------------------------- voice

    private fun initTts() {
        val engine = TextToSpeech(context) { code ->
            if (code == TextToSpeech.SUCCESS) {
                ttsReady = true
                tts?.language = Locale.getDefault()
                tts?.setSpeechRate(settings.speechRate)
                applyVoice()
                loadVoices()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}

                    override fun onDone(utteranceId: String?) {
                        if (handsFree && !busy && tts?.isSpeaking != true) resumeWake()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {}
                })
            }
        }
        tts = engine
    }

    private fun loadVoices() {
        val engine = tts ?: return
        val list = runCatching {
            engine.voices
                ?.filter { it.locale.language == "es" }
                ?.sortedBy { it.name }
                ?.map { VoiceInfo(it.name, it.locale.displayName + " - " + it.name) }
        }.getOrNull() ?: emptyList()
        voices.clear()
        voices.addAll(list)
    }

    private fun applyVoice() {
        val name = settings.voiceName
        if (name.isBlank()) return
        val voice = runCatching { tts?.voices?.firstOrNull { it.name == name } }.getOrNull() ?: return
        runCatching { tts?.voice = voice }
    }

    fun setSpeechRate(rate: Float) {
        settings = settings.copy(speechRate = rate)
        Settings.save(context, settings)
        tts?.setSpeechRate(rate)
    }

    fun setVoice(name: String) {
        settings = settings.copy(voiceName = name)
        Settings.save(context, settings)
        applyVoice()
    }

    fun setSpeakReplies(value: Boolean) {
        settings = settings.copy(speakReplies = value)
        Settings.save(context, settings)
        if (!value) tts?.stop()
    }

    fun refreshSettings() {
        settings = Settings.read(context)
        handsFree = settings.handsFree
        tts?.setSpeechRate(settings.speechRate)
        applyVoice()
    }

    fun speak(text: String, flush: Boolean = true) {
        if (!settings.speakReplies || text.isBlank() || !ttsReady) return
        tts?.speak(
            text,
            if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
            null,
            "jarvis-" + System.nanoTime()
        )
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    private fun feedSpeech(full: String) {
        if (!settings.speakReplies || !settings.useTools || !ttsReady) return
        val text = ActionParser.clean(full)
        synchronized(this) {
            if (spokenIndex >= text.length) return
            var end = -1
            for (i in spokenIndex until text.length) {
                val c = text[i]
                if (c == '.' || c == '!' || c == '?' || c == '\n') {
                    if (i - spokenIndex >= 18) {
                        end = i
                        break
                    }
                }
            }
            if (end < 0) return
            val chunk = text.substring(spokenIndex, end + 1).trim()
            spokenIndex = end + 1
            if (chunk.isNotBlank()) {
                tts?.speak(chunk, TextToSpeech.QUEUE_ADD, null, "jarvis-" + System.nanoTime())
            }
        }
    }

    private fun speakRemainder(full: String) {
        if (!settings.speakReplies || !ttsReady) return
        if (!settings.useTools) {
            speak(full)
            return
        }
        val text = ActionParser.clean(full)
        synchronized(this) {
            val rest = if (spokenIndex < text.length) text.substring(spokenIndex).trim() else ""
            if (rest.isNotBlank()) {
                tts?.speak(rest, TextToSpeech.QUEUE_ADD, null, "jarvis-" + System.nanoTime())
            }
            spokenIndex = 0
        }
    }

    // ---------------------------------------------------------------- chat

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || busy) return
        error = null
        canRetry = false
        messages.add(ChatMessage(clean, true))
        store.save(messages)
        scope.launch { think() }
    }

    fun retry() {
        if (busy) return
        error = null
        canRetry = false
        if (messages.lastOrNull()?.fromUser == false) {
            messages.removeAt(messages.size - 1)
            store.save(messages)
        }
        if (messages.isEmpty()) return
        scope.launch { think() }
    }

    private suspend fun think() {
        busy = true
        liveText = ""
        spokenIndex = 0
        status = "Conectando..."
        stopWake()
        try {
            settings = Settings.read(context)
            if (settings.apiKey.isBlank()) {
                throw IllegalStateException("Falta la clave API. Abre los ajustes y pegala.")
            }
            val system = SystemPrompt.build(context, settings, settings.useTools)
            var turns = messages.takeLast(24).map {
                Turn(if (it.fromUser) "user" else "assistant", it.raw)
            }
            var reply = ""
            var guard = 0
            while (guard < 3) {
                status = if (guard == 0) "Pensando..." else "Ejecutando accion..."
                liveText = ""
                synchronized(this) { spokenIndex = 0 }
                val result = client.complete(settings, system, turns, settings.useTools) { partial ->
                    liveText = partial
                    feedSpeech(partial)
                }
                val calls = (result.calls + ActionParser.parse(result.text))
                    .distinctBy { it.name + it.args.toString() }
                val clean = ActionParser.clean(result.text)
                if (calls.isEmpty()) {
                    reply = clean
                    break
                }
                turns = turns + Turn("assistant", clean.ifBlank { "(usando herramienta)" })
                val results = calls.take(3).map { action ->
                    status = "Accion: ${action.name}"
                    executor.run(action)
                }
                turns = turns + Turn(
                    "user",
                    "[RESULTADOS DE ACCIONES]\n" + results.joinToString("\n") +
                        "\nResponde ahora al usuario de forma breve y natural."
                )
                reply = clean.ifBlank { "Listo." }
                guard++
            }

            val finalText = reply.trim().ifBlank { "No obtuve una respuesta clara. Intenta de nuevo." }
            messages.add(ChatMessage(finalText, false, finalText))
            store.save(messages)
            status = ""
            busy = false
            liveText = ""
            speakRemainder(finalText)
            scheduleWakeFallback()
        } catch (e: Exception) {
            busy = false
            status = ""
            liveText = ""
            error = friendlyError(e)
            canRetry = true
            scheduleWakeFallback()
        }
    }

    private fun friendlyError(e: Exception): String {
        val text = e.message.orEmpty()
        return when {
            e is java.net.UnknownHostException || text.contains("Unable to resolve host", true) ->
                "Sin conexion a internet. Revisa tus datos o el wifi."
            e is java.net.ConnectException || e is java.net.SocketTimeoutException ->
                "La conexion tardo demasiado. Intenta otra vez."
            text.contains("timeout", true) -> "El proveedor tardo demasiado en responder."
            text.isBlank() -> "No pude conectar. Revisa tu internet."
            else -> text
        }
    }

    fun clearChat() {
        messages.clear()
        store.clear()
        error = null
        canRetry = false
    }

    // ---------------------------------------------------------------- ears

    fun startWake() {
        if (!handsFree || busy || destroyed) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            error = "Este telefono no tiene reconocimiento de voz. Escribe tu mensaje."
            return
        }
        wakeLoop = true
        listen(ListeningMode.WAKE)
    }

    fun stopWake() {
        wakeLoop = false
        if (listeningMode == ListeningMode.WAKE) stopRecognition()
    }

    private fun resumeWake() {
        if (!handsFree || busy || destroyed || wakeScheduled) return
        wakeScheduled = true
        scope.launch {
            delay(400)
            wakeScheduled = false
            if (handsFree && !busy && !destroyed && tts?.isSpeaking != true) {
                wakeLoop = true
                listen(ListeningMode.WAKE)
            }
        }
    }

    private fun scheduleWakeFallback() {
        if (!handsFree) return
        scope.launch {
            delay(900)
            if (!busy && handsFree && tts?.isSpeaking != true) resumeWake()
        }
    }

    fun startCommandListening() {
        if (busy) return
        error = null
        wakeLoop = false
        listen(ListeningMode.COMMAND)
    }

    fun stopListening() {
        stopRecognition()
        listeningMode = ListeningMode.NONE
        wakeLoop = false
        listening = false
        status = ""
    }

    private fun stopRecognition() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
        listening = false
    }

    private fun listen(mode: ListeningMode) {
        stopRecognition()
        listeningMode = mode
        val sr = try {
            SpeechRecognizer.createSpeechRecognizer(context)
        } catch (e: Exception) {
            null
        }
        if (sr == null) {
            listeningMode = ListeningMode.NONE
            error = "No pude iniciar el microfono."
            return
        }
        recognizer = sr
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        sr.setRecognitionListener(listenerFor(mode))
        try {
            sr.startListening(intent)
            listening = true
            status = if (mode == ListeningMode.WAKE) "Di \"Jarvis\"" else "Escuchando..."
        } catch (e: Exception) {
            listening = false
            listeningMode = ListeningMode.NONE
            error = "No pude activar el microfono: ${e.message}"
        }
    }

    private fun listenerFor(mode: ListeningMode) = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            listening = true
            status = if (mode == ListeningMode.WAKE) "Di \"Jarvis\"" else "Escuchando..."
        }

        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            listening = false
            if (mode == ListeningMode.WAKE) status = ""
        }

        override fun onError(errorCode: Int) {
            listening = false
            listeningMode = ListeningMode.NONE
            when (errorCode) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    error = "Necesito el permiso de microfono."
                    stopWake()
                }
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    if (mode == ListeningMode.WAKE) restartWake(350)
                    else status = "No te escuche bien. Toca el micro otra vez."
                }
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> error = "El reconocimiento de voz necesita internet."
                else -> if (mode == ListeningMode.WAKE) restartWake(700)
            }
        }

        override fun onResults(results: Bundle?) {
            listening = false
            listeningMode = ListeningMode.NONE
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            when (mode) {
                ListeningMode.WAKE -> handleWakeText(text)
                ListeningMode.COMMAND -> {
                    if (text.isNotBlank()) send(text) else restartWake(400)
                }
                ListeningMode.NONE -> Unit
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun handleWakeText(text: String) {
        val index = text.lowercase().indexOf("jarvis")
        if (index < 0) {
            restartWake(350)
            return
        }
        val rest = text.substring(index + 6).trim().trim(',', '.', '!', '?', ' ')
        if (rest.length >= 3) {
            send(rest)
        } else {
            status = "Te escucho"
            listen(ListeningMode.COMMAND)
        }
    }

    private fun restartWake(delayMs: Long) {
        if (!wakeLoop || busy || destroyed) return
        scope.launch {
            delay(delayMs)
            if (wakeLoop && !busy && !destroyed) listen(ListeningMode.WAKE)
        }
    }

    // ---------------------------------------------------------------- life

    fun onScreenPaused() {
        stopRecognition()
        listeningMode = ListeningMode.NONE
        wakeLoop = false
        tts?.stop()
    }

    fun onScreenResumed() {
        if (handsFree && !busy) startWake()
    }

    fun updateHandsFree(value: Boolean) {
        handsFree = value
        settings = settings.copy(handsFree = value)
        Settings.save(context, settings)
        if (value) startWake() else stopWake()
    }

    fun clearError() {
        error = null
    }

    fun destroy() {
        destroyed = true
        stopWake()
        stopRecognition()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

}
