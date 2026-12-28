package com.oxford3000.daily.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class PronunciationHelper(context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val usResult = engine.setLanguage(Locale.US)
                if (usResult == TextToSpeech.LANG_MISSING_DATA || usResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.UK)
                }
                ready = true
            }
        }
    }

    fun speak(text: String, slow: Boolean = false) {
        val engine = tts ?: return
        if (!ready) return
        engine.setSpeechRate(if (slow) 0.70f else 0.96f)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "oxford_tts_${System.currentTimeMillis()}")
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
