package com.ultron.ai

import android.content.Context
import android.media.MediaPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class UltronFreeVoice(
    private val context: Context,
    private val fallbackVoice: UltronVoice
) {
    private var mediaPlayer: MediaPlayer? = null

    private val defaultVoices = listOf(
        "en-US-GuyNeural",
        "en-US-ChristopherNeural",
        "en-GB-RyanNeural"
    )

    fun speakInstant(text: String) {
        if (text.isBlank()) return
        val cleanText = text.replace("*", "").replace("#", "").trim()
        fallbackVoice.speak(cleanText)
    }

    suspend fun speakWithFreeVoice(
        text: String,
        preferredVoice: String = defaultVoices.first()
    ) {
        if (text.isBlank()) return
        val cleanText = text.replace("*", "").replace("#", "").trim()

        val audioFile = withContext(Dispatchers.IO) {
            for (voice in listOf(preferredVoice) + defaultVoices.filter { it != preferredVoice }) {
                val file = fetchFromFreeTtsGateway(voice, cleanText)
                if (file != null && file.exists() && file.length() > 0) {
                    return@withContext file
                }
            }
            null
        }

        if (audioFile != null) {
            playAudioFile(audioFile)
        } else {
            fallbackVoice.speak(cleanText)
        }
    }

    private fun fetchFromFreeTtsGateway(voice: String, text: String): File? {
        return try {
            val encodedText = URLEncoder.encode(text, "UTF-8")
            val encodedVoice = URLEncoder.encode(voice, "UTF-8")
            val endpoint = URL("https://api.streamelements.com/kappa/v2/speech?voice=$voice&text=$encodedText")
            val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 8000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }

            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return null
            }

            val outFile = File(context.cacheDir, "ultron_${encodedVoice.hashCode()}.mp3")
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            conn.disconnect()
            outFile
        } catch (_: Exception) {
            null
        }
    }

    private fun playAudioFile(file: File) {
        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            prepare()
            start()
            setOnCompletionListener {
                it.release()
                if (mediaPlayer === it) {
                    mediaPlayer = null
                }
            }
        }
    }

    fun release() {
        mediaPlayer?.release()
        mediaPlayer = null
    }
}
