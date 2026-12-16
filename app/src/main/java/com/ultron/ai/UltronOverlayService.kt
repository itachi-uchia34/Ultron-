package com.ultron.ai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

class UltronOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var bubbleView: View? = null
    private var panelView: View? = null
    private lateinit var bubbleParams: WindowManager.LayoutParams
    private lateinit var panelParams: WindowManager.LayoutParams

    private lateinit var ultronVoice: UltronVoice
    private lateinit var ultronFreeVoice: UltronFreeVoice
    private var speechRecognizer: SpeechRecognizer? = null

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var isPanelOpen = false

    private val bgObsidian = Color.argb(238, 10, 10, 15)
    private val crimsonBright = Color.parseColor("#FF2A55")
    private val crimsonAccent = Color.parseColor("#E11D48")
    private val textLight = Color.parseColor("#F8FAFC")
    private val textMuted = Color.parseColor("#94A3B8")

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        ultronVoice = UltronVoice(this)
        ultronFreeVoice = UltronFreeVoice(this, ultronVoice)

        setupBubble()
    }

    private fun startForegroundNotification() {
        val channelId = "ultron_overlay_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "ULTRON Overlay Core",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val notification = builder
            .setContentTitle("ULTRON // OVERLAY ACTIVE")
            .setContentText("Tap floating orb to command over any app.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()

        startForeground(1001, notification)
    }

    private fun overlayLayoutType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun setupBubble() {
        val orb = TextView(this).apply {
            text = "⚔️"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(textLight)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#111118"))
                setStroke(4, crimsonBright)
            }
            val size = 136
            width = size
            height = size
        }

        bubbleParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayLayoutType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 320
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        orb.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = bubbleParams.x
                    initialY = bubbleParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    bubbleParams.x = initialX + (event.rawX - initialTouchX).toInt()
                    bubbleParams.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(orb, bubbleParams)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = abs(event.rawX - initialTouchX)
                    val dy = abs(event.rawY - initialTouchY)
                    if (dx < 12f && dy < 12f) {
                        toggleCommandPanel()
                    }
                    true
                }
                else -> false
            }
        }

        bubbleView = orb
        windowManager.addView(orb, bubbleParams)
    }

    private fun toggleCommandPanel() {
        if (isPanelOpen) {
            closeCommandPanel()
            return
        }

        val prefs = getSharedPreferences("ultron_prefs", Context.MODE_PRIVATE)
        val savedHub = prefs.getString("ultron_hub_url", "") ?: ""

        lateinit var statusText: TextView
        lateinit var hubInput: EditText
        lateinit var inputBox: EditText

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 24, 28, 24)
            background = GradientDrawable().apply {
                setColor(bgObsidian)
                cornerRadius = 28f
                setStroke(3, crimsonBright)
            }
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = if (savedHub.isNotBlank()) "⚔️ ULTRON // HUB LINKED" else "⚔️ ULTRON // LOCAL HUD"
            setTextColor(crimsonBright)
            textSize = 14f
            typeface = Typeface.MONOSPACE
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val btnClose = TextView(this).apply {
            text = "✕"
            setTextColor(textMuted)
            textSize = 18f
            setPadding(16, 4, 8, 4)
            setOnClickListener { closeCommandPanel() }
        }

        topBar.addView(title)
        topBar.addView(btnClose)

        statusText = TextView(this).apply {
            text = "Ready to scan active screen."
            setTextColor(textLight)
            textSize = 13f
            maxLines = 5
            setPadding(0, 10, 0, 12)
        }

        hubInput = EditText(this).apply {
            hint = "Hub URL (optional)"
            setTextColor(textLight)
            setHintTextColor(textMuted)
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setText(savedHub)
            setPadding(18, 12, 18, 12)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#14141D"))
                cornerRadius = 14f
                setStroke(2, Color.parseColor("#334155"))
            }
        }

        inputBox = EditText(this).apply {
            hint = "Command over this app..."
            setTextColor(textLight)
            setHintTextColor(textMuted)
            textSize = 14f
            setPadding(20, 16, 20, 16)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181822"))
                cornerRadius = 18f
                setStroke(2, crimsonAccent)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 10
            }
        }

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 14, 0, 0)
        }

        val btnVoice = Button(this).apply {
            text = "🎙️ SPEAK"
            setTextColor(textLight)
            typeface = Typeface.MONOSPACE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E1E2A"))
                cornerRadius = 16f
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 8
            }
            setOnClickListener {
                val updatedHub = hubInput.text.toString().trim()
                prefs.edit().putString("ultron_hub_url", updatedHub).apply()
                startInlineVoice(statusText, inputBox, updatedHub)
            }
        }

        val btnRun = Button(this).apply {
            text = "⚡ RUN"
            setTextColor(textLight)
            typeface = Typeface.MONOSPACE
            background = GradientDrawable().apply {
                setColor(crimsonBright)
                cornerRadius = 16f
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 8
            }
            setOnClickListener {
                val updatedHub = hubInput.text.toString().trim()
                prefs.edit().putString("ultron_hub_url", updatedHub).apply()
                val cmd = inputBox.text.toString().trim()
                if (cmd.isNotEmpty()) {
                    executeOverlayCommand(cmd, updatedHub, statusText)
                }
            }
        }

        btnRow.addView(btnVoice)
        btnRow.addView(btnRun)

        container.addView(topBar)
        container.addView(statusText)
        container.addView(hubInput)
        container.addView(inputBox)
        container.addView(btnRow)

        panelParams = WindowManager.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.88).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayLayoutType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        panelView = container
        windowManager.addView(container, panelParams)
        isPanelOpen = true
    }

    private fun closeCommandPanel() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        panelView?.let {
            if (it.isAttachedToWindow) {
                windowManager.removeView(it)
            }
        }
        panelView = null
        isPanelOpen = false
    }

    private fun startInlineVoice(statusText: TextView, inputBox: EditText, hubUrl: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            statusText.text = "Voice recognition unavailable on device."
            return
        }

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    statusText.text = "Listening..."
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    statusText.text = "Processing voice..."
                }
                override fun onError(error: Int) {
                    statusText.text = "Voice error ($error). Try again."
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!spoken.isNullOrBlank()) {
                        inputBox.setText(spoken)
                        executeOverlayCommand(spoken, hubUrl, statusText)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        }
        speechRecognizer?.startListening(intent)
    }

    private fun executeOverlayCommand(command: String, hubUrl: String, statusText: TextView) {
        val prefs = getSharedPreferences("ultron_prefs", Context.MODE_PRIVATE)
        val key = prefs.getString("openrouter_key", "") ?: ""
        val screenText = UltronAccessibilityService.instance?.readScreenText()?.take(1500)
            ?: "Accessibility service inactive"

        statusText.text = if (hubUrl.isNotBlank()) {
            "Syncing with Ultron Hub & scanning app..."
        } else {
            "Scanning active app & thinking..."
        }

        serviceScope.launch {
            val result = UltronBrain.think(
                apiKey = key,
                userCommand = command,
                screenContext = screenText,
                hubBaseUrl = hubUrl
            )

            statusText.text = result.reply
            ultronFreeVoice.speakWithFreeVoice(result.reply)

            if (result.actions.isNotEmpty()) {
                closeCommandPanel()
                delay(300)
                UltronActionExecutor.runActions(this@UltronOverlayService, result.actions)
            }
        }
    }

    override fun onDestroy() {
        closeCommandPanel()
        bubbleView?.let {
            if (it.isAttachedToWindow) {
                windowManager.removeView(it)
            }
        }
        ultronFreeVoice.release()
        ultronVoice.shutdown()
        serviceScope.cancel()
        super.onDestroy()
    }
}
