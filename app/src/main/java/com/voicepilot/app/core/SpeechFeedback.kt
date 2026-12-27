package com.voicepilot.app.core

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class SpeechFeedback(context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = (status == TextToSpeech.SUCCESS)
            if (ready) {
                tts?.language = Locale("en", "IN")
            }
        }
    }

    fun speak(text: String, languageTag: String) {
        if (!ready || text.isBlank()) return
        val locale = when (languageTag) {
            CommandHistoryStore.LANG_HI_IN -> Locale("hi", "IN")
            CommandHistoryStore.LANG_EN_US -> Locale.US
            else -> Locale("en", "IN")
        }
        tts?.language = locale
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "vp_${System.currentTimeMillis()}")
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
