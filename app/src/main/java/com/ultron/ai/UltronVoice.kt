package com.ultron.ai

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class UltronVoice(
    context: Context,
    private val onReady: (() -> Unit)? = null
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isReady = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            val result = engine.setLanguage(Locale("en", "US"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.language = Locale.getDefault()
            }

            engine.setPitch(0.80f)
            engine.setSpeechRate(1.15f)

            val selectedVoice = engine.voices?.firstOrNull { voice ->
                !voice.isNetworkConnectionRequired &&
                    (voice.name.contains("male", ignoreCase = true) ||
                        voice.name.contains("en-us", ignoreCase = true))
            }
            if (selectedVoice != null) {
                engine.voice = selectedVoice
            }

            isReady = true
            onReady?.invoke()
        }
    }

    fun speak(text: String, queueMode: Int = TextToSpeech.QUEUE_FLUSH) {
        if (!isReady || text.isBlank()) return
        val cleanText = text.replace("*", "").replace("#", "").trim()
        tts?.speak(cleanText, queueMode, null, "ultron_utterance")
    }

    fun setOnDoneListener(action: () -> Unit) {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId == "ultron_utterance") {
                    action()
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {}
        })
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
