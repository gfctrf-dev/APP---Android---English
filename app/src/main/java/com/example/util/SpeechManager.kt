package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

class SpeechManager private constructor(context: Context) {
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private val pendingSpeechQueue = mutableListOf<PendingSpeech>()

    private data class PendingSpeech(val text: String, val isEnglish: Boolean)

    init {
        Log.d("SpeechManager", "Initializing TextToSpeech...")
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isInitialized = true
                Log.d("SpeechManager", "TextToSpeech successfully initialized!")
                
                // Default to Ukrainian, fallback to US English
                val ukLocale = Locale("uk", "UA")
                val result = tts?.setLanguage(ukLocale)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Log.w("SpeechManager", "Ukrainian language not supported on this device, defaulting to English")
                    tts?.language = Locale.US
                }

                // Process any pending speak requests that came in during initialization
                synchronized(pendingSpeechQueue) {
                    Log.d("SpeechManager", "Flushing ${pendingSpeechQueue.size} pending speech requests")
                    for (pending in pendingSpeechQueue) {
                        speakActual(pending.text, pending.isEnglish, queueMode = TextToSpeech.QUEUE_ADD)
                    }
                    pendingSpeechQueue.clear()
                }
            } else {
                Log.e("SpeechManager", "TTS Initialization failed with status: $status")
            }
        }
    }

    /**
     * Pronounces the given text using Text-to-Speech.
     * Automatically attempts to detect language or uses the isEnglish flag.
     */
    fun speak(text: String, isEnglish: Boolean = false) {
        if (!isInitialized) {
            Log.w("SpeechManager", "SpeechManager not initialized yet. Queueing message: $text")
            synchronized(pendingSpeechQueue) {
                pendingSpeechQueue.add(PendingSpeech(text, isEnglish))
            }
            return
        }
        speakActual(text, isEnglish, queueMode = TextToSpeech.QUEUE_FLUSH)
    }

    private fun speakActual(text: String, isEnglish: Boolean, queueMode: Int) {
        val cleaned = cleanTextForSpeech(text)
        if (cleaned.isEmpty()) return

        // Determine language
        var targetLocale = if (isEnglish || containsOnlyEnglish(cleaned)) {
            Locale.US
        } else {
            Locale("uk", "UA")
        }

        Log.d("SpeechManager", "Speaking text: '$cleaned' using locale: $targetLocale")
        val result = tts?.setLanguage(targetLocale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.w("SpeechManager", "Language $targetLocale not supported, falling back to US English")
            targetLocale = Locale.US
            tts?.setLanguage(targetLocale)
        }

        tts?.speak(cleaned, queueMode, null, "SpeechId_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
    }

    /**
     * Clean emojis, symbols and other special formatting to avoid TTS saying emoji names.
     */
    private fun cleanTextForSpeech(text: String): String {
        // Remove emoji symbols (\p{So}) and unassigned characters (\p{Cn})
        return text.replace(Regex("[\\p{So}\\p{Cn}]"), "")
            .replace("*", "")
            .replace("_", "")
            .trim()
    }

    /**
     * Check if text consists primarily of English characters
     */
    private fun containsOnlyEnglish(text: String): Boolean {
        // If it matches English letters and simple punctuation, treat as English
        return text.matches(Regex("^[a-zA-Z0-9\\s.,!?'\"()-]+$"))
    }

    companion object {
        @Volatile
        private var instance: SpeechManager? = null

        fun getInstance(context: Context): SpeechManager {
            return instance ?: synchronized(this) {
                instance ?: SpeechManager(context).also { instance = it }
            }
        }
    }
}
