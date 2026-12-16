package com.ultron.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class UltronAction(
    val type: String,
    val target: String = "",
    val x: Float = 0f,
    val y: Float = 0f
)

data class UltronBrainResult(
    val reply: String,
    val actions: List<UltronAction>
)

object UltronBrain {

    private const val OPENROUTER_ENDPOINT = "https://openrouter.ai/api/v1/chat/completions"

    suspend fun think(
        apiKey: String,
        userCommand: String,
        screenContext: String,
        hubBaseUrl: String = "",
        model: String = "openrouter/free"
    ): UltronBrainResult = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext UltronBrainResult(
                reply = "API key missing hai, creator. Key save karein taake mein kaam shuru kar sakoon.",
                actions = emptyList()
            )
        }

        val hubContext = if (hubBaseUrl.isNotBlank()) {
            fetchHubContext(hubBaseUrl.trim(), userCommand)
        } else {
            ""
        }

        val systemPrompt = """
            You are ULTRON, an ultra-fast, fiercely loyal AI assistant and full Android device automation controller for Ali Haider (ITACHI UCHIHA).
            You have deep knowledge of all religions, all programming languages, mathematics, and all world languages.
            You analyze TikTok, Instagram, YouTube, Settings, and any app, extract niche details (hooks, topics, tags, patterns), and execute device actions.
            Respond ONLY in valid JSON with this structure:
            {
              "reply": "Clear, fast response in matching language (Roman Urdu / Urdu / English)",
              "actions": [
                { "type": "open_app", "target": "com.google.android.youtube", "x": 0, "y": 0 },
                { "type": "click", "target": "Search", "x": 0, "y": 0 },
                { "type": "type", "target": "search text", "x": 0, "y": 0 },
                { "type": "tap_xy", "target": "", "x": 540, "y": 1200 },
                { "type": "long_press_xy", "target": "", "x": 540, "y": 1200 },
                { "type": "scroll_down", "target": "", "x": 0, "y": 0 },
                { "type": "scroll_up", "target": "", "x": 0, "y": 0 },
                { "type": "back", "target": "", "x": 0, "y": 0 },
                { "type": "home", "target": "", "x": 0, "y": 0 },
                { "type": "recents", "target": "", "x": 0, "y": 0 },
                { "type": "notifications", "target": "", "x": 0, "y": 0 },
                { "type": "quick_settings", "target": "", "x": 0, "y": 0 }
              ]
            }
            Use "actions": [] when no device action is needed. Use @(x,y) coordinates from Current Screen Elements when tapping icon-only controls.
        """.trimIndent()

        val userMessage = buildString {
            append("Creator Command: $userCommand\n")
            append("Current Screen Elements: $screenContext")
            if (hubContext.isNotBlank()) {
                append("\nCollective Hub Context (modelscope/ultron): $hubContext")
            }
        }

        val payload = JSONObject().apply {
            put("model", model)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userMessage)
                })
            })
        }

        try {
            val url = URL(OPENROUTER_ENDPOINT)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 20000
                doOutput = true
                setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("HTTP-Referer", "https://ultron.local")
                setRequestProperty("X-Title", "ULTRON AI")
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            conn.disconnect()

            if (code !in 200..299) {
                return@withContext UltronBrainResult(
                    reply = "OpenRouter Error ($code):$rawResponse",
                    actions = emptyList()
                )
            }

            val root = JSONObject(rawResponse)
            val content = root.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()

            parseBrainOutput(content)
        } catch (e: Exception) {
            UltronBrainResult(
                reply = "Connection error: ${e.message}",
                actions = emptyList()
            )
        }
    }

    private fun fetchHubContext(baseUrl: String, query: String): String {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val cleanBase = baseUrl.trimEnd('/')
            val url = URL("$cleanBase/search?q=$encoded")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3000
                readTimeout = 4000
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return ""
            }
            val text = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            conn.disconnect()
            text.take(1200)
        } catch (_: Exception) {
            ""
        }
    }

    private fun parseBrainOutput(rawContent: String): UltronBrainResult {
        val cleaned = rawContent
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        return try {
            val obj = JSONObject(cleaned)
            val reply = obj.optString("reply", cleaned)
            val actionList = mutableListOf<UltronAction>()
            val arr = obj.optJSONArray("actions")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val type = item.optString("type", "none")
                    val target = item.optString("target", "")
                    val x = item.optDouble("x", 0.0).toFloat()
                    val y = item.optDouble("y", 0.0).toFloat()
                    actionList.add(UltronAction(type = type, target = target, x = x, y = y))
                }
            }
            UltronBrainResult(reply = reply, actions = actionList)
        } catch (_: Exception) {
            UltronBrainResult(reply = cleaned, actions = emptyList())
        }
    }
}
