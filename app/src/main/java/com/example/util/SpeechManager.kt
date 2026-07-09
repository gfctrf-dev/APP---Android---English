package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

class SpeechManager private constructor(context: Context) {
    private var tts: TextToSpeech? = null
    private var isInitialized = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isInitialized = true
                // Default to Ukrainian, fallback to US English
                val ukLocale = Locale("uk", "UA")
                val result = tts?.setLanguage(ukLocale)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Log.w("SpeechManager", "Ukrainian language not supported, defaulting to English")
                    tts?.language = Locale.US
                }
            } else {
                Log.e("SpeechManager", "TTS Initialization failed")
            }
        }
    }

    /**
     * Pronounces the given text using Text-to-Speech.
     * Automatically attempts to detect language or uses the isEnglish flag.
     */
    fun speak(text: String, isEnglish: Boolean = false) {
        if (!isInitialized) {
            Log.w("SpeechManager", "SpeechManager not initialized yet")
            return
        }

        val cleaned = cleanTextForSpeech(text)
        if (cleaned.isEmpty()) return

        // Determine language
        val targetLocale = if (isEnglish || containsOnlyEnglish(cleaned)) {
            Locale.US
        } else {
            Locale("uk", "UA")
        }

        tts?.setLanguage(targetLocale)
        tts?.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "SpeechId_${System.currentTimeMillis()}")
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
