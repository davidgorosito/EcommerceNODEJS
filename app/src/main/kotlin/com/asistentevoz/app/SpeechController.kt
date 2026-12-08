package com.asistentevoz.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * Reconocimiento de voz. Primero intenta el reconocedor que corre 100% en el teléfono
 * (Android 12+); si no tiene el idioma, usa el reconocedor del sistema pidiendo modo sin conexión.
 * Debe usarse desde el hilo principal.
 */
class SpeechController(private val context: Context, private val listener: Listener) {

    interface Listener {
        fun onReady()
        fun onPartial(text: String)
        fun onLevel(rms: Float)
        fun onFinalResult(text: String)
        fun onError(message: String)
    }

    private var recognizer: SpeechRecognizer? = null
    private var usingOnDevice = false
    private var onDeviceUnavailable = false
    private var languageIndex = 0
    private val languages = listOf(defaultLanguage(), "es-US", "es-ES").distinct()

    fun start() {
        release()
        val onDevice = !onDeviceUnavailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        if (!onDevice && !SpeechRecognizer.isRecognitionAvailable(context)) {
            listener.onError(NO_RECOGNIZER)
            return
        }
        usingOnDevice = onDevice
        val r = if (onDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
        recognizer = r
        r.setRecognitionListener(callbacks)
        r.startListening(buildIntent(languages[languageIndex]))
    }

    /** Deja de escuchar y procesa lo que se dijo hasta ahora. */
    fun stop() {
        recognizer?.stopListening()
    }

    fun release() {
        recognizer?.destroy()
        recognizer = null
    }

    private fun buildIntent(language: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, SILENCE_MILLIS)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, SILENCE_MILLIS)
    }

    private fun handleError(code: Int) {
        release()
        if (usingOnDevice && code in ON_DEVICE_RETRY_ERRORS) {
            // Probar otro idioma en el dispositivo y, si no hay, pasar al reconocedor del sistema.
            languageIndex++
            if (languageIndex >= languages.size) {
                onDeviceUnavailable = true
                languageIndex = 0
            }
            start()
            return
        }
        listener.onError(messageFor(code))
    }

    private fun messageFor(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "No te escuché bien. Tocá el micrófono y probá de nuevo."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
            "Falta descargar el español para usar la voz sin Internet. Mirá la pestaña Ayuda."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Necesito permiso para usar el micrófono."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "El micrófono está ocupado. Probá de nuevo en un segundo."
        SpeechRecognizer.ERROR_AUDIO -> "No pude usar el micrófono."
        else -> "Error del reconocimiento de voz (código $code)."
    }

    private val callbacks = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = listener.onReady()
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = listener.onLevel(rmsdB)
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onError(error: Int) = handleError(error)
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onPartialResults(partialResults: Bundle?) {
            firstResult(partialResults)?.let(listener::onPartial)
        }

        override fun onResults(results: Bundle?) {
            val text = firstResult(results)
            release()
            if (text == null) listener.onError(messageFor(SpeechRecognizer.ERROR_NO_MATCH)) else listener.onFinalResult(text)
        }
    }

    private fun firstResult(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }

    private companion object {
        const val SILENCE_MILLIS = 2000L
        const val NO_RECOGNIZER = "Este teléfono no tiene reconocimiento de voz. Instalá o actualizá la app de Google."

        // ERROR_CLIENT, ERROR_SERVER_DISCONNECTED, ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE
        val ON_DEVICE_RETRY_ERRORS = setOf(5, 11, 12, 13)

        fun defaultLanguage(): String {
            val locale = Locale.getDefault()
            return if (locale.language == "es") locale.toLanguageTag() else "es-AR"
        }
    }
}
