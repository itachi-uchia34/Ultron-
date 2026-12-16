package com.ultron.ai

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var matrixRainView: MatrixRainView
    private lateinit var ultronVoice: UltronVoice
    private lateinit var ultronFreeVoice: UltronFreeVoice
    private lateinit var statusBadge: TextView
    private lateinit var apiKeyInput: EditText
    private lateinit var hubUrlInput: EditText
    private lateinit var commandInput: EditText
    private lateinit var outputView: TextView

    private val bgBase = Color.parseColor("#07070A")
    private val cardTranslucent = Color.argb(215, 14, 14, 20)
    private val crimsonAccent = Color.parseColor("#E11D48")
    private val crimsonBright = Color.parseColor("#FF2A55")
    private val textLight = Color.parseColor("#F8FAFC")
    private val textMuted = Color.parseColor("#94A3B8")

    private val prefs by lazy {
        getSharedPreferences("ultron_prefs", Context.MODE_PRIVATE)
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchOverlayOrb()
        } else {
            outputView.text = "Microphone permission required for floating voice commands."
        }
    }

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            commandInput.setText(spoken)
            runUltron(spoken)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ultronVoice = UltronVoice(this) {
            ultronFreeVoice.speakInstant("Ultron online. Loyal to your command.")
        }
        ultronFreeVoice = UltronFreeVoice(this, ultronVoice)

        val container = FrameLayout(this).apply {
            setBackgroundColor(bgBase)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        matrixRainView = MatrixRainView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 64, 36, 36)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val headerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardDrawable(strokeColor = crimsonBright)
            setPadding(28, 22, 28, 22)
        }

        val title = TextView(this).apply {
            text = "⚔️ ULTRON // MATRIX CORE"
            setTextColor(crimsonBright)
            textSize = 22f
            typeface = Typeface.MONOSPACE
        }

        statusBadge = TextView(this).apply {
            text = "SYS: INITIALIZING..."
            setTextColor(textMuted)
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(0, 8, 0, 0)
        }

        headerCard.addView(title)
        headerCard.addView(statusBadge)

        apiKeyInput = EditText(this).apply {
            hint = "OpenRouter API Key (sk-or-v1-...)"
            setTextColor(textLight)
            setHintTextColor(textMuted)
            typeface = Typeface.MONOSPACE
            background = cardDrawable(strokeColor = Color.parseColor("#334155"))
            setPadding(24, 16, 24, 16)
            setText(prefs.getString("openrouter_key", "") ?: "")
            layoutParams = marginParams(top = 14)
        }

        hubUrlInput = EditText(this).apply {
            hint = "Optional Ultron Hub URL ([https://your-hub.example.com](https://your-hub.example.com))"
            setTextColor(textLight)
            setHintTextColor(textMuted)
            typeface = Typeface.MONOSPACE
            background = cardDrawable(strokeColor = Color.parseColor("#334155"))
            setPadding(24, 16, 24, 16)
            setText(prefs.getString("ultron_hub_url", "") ?: "")
            layoutParams = marginParams(top = 10)
        }

        val btnSaveConfig = styledButton("LOCK CORE CONFIG", crimsonAccent).apply {
            layoutParams = marginParams(top = 10)
            setOnClickListener {
                prefs.edit()
                    .putString("openrouter_key", apiKeyInput.text.toString().trim())
                    .putString("ultron_hub_url", hubUrlInput.text.toString().trim())
                    .apply()
                outputView.text = "Core key & Hub URL locked in memory."
                ultronFreeVoice.speakInstant("Configuration saved.")
                refreshStatus()
            }
        }

        val serviceRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = marginParams(top = 10)
        }

        val btnAccessibility = styledButton("SCREEN LINK", Color.parseColor("#1A131C")).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 8
            }
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnOverlay = styledButton("🛸 FLOATING ORB", Color.parseColor("#251226")).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 8
            }
            setOnClickListener {
                checkAndLaunchOverlay()
            }
        }

        serviceRow.addView(btnAccessibility)
        serviceRow.addView(btnOverlay)

        commandInput = EditText(this).apply {
            hint = "Command: coding, math, religion, TikTok/YouTube niche..."
            setTextColor(textLight)
            setHintTextColor(textMuted)
            background = cardDrawable(strokeColor = crimsonAccent)
            setPadding(24, 16, 24, 16)
            layoutParams = marginParams(top = 14)
        }

        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = marginParams(top = 10)
        }

        val btnMic = styledButton("🎙️ VOICE", Color.parseColor("#141420")).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 8
            }
            setOnClickListener { startVoiceInput() }
        }

        val btnSend = styledButton("⚡ EXECUTE", crimsonBright).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 8
            }
            setOnClickListener {
                val cmd = commandInput.text.toString().trim()
                if (cmd.isNotEmpty()) runUltron(cmd)
            }
        }

        actionRow.addView(btnMic)
        actionRow.addView(btnSend)

        outputView = TextView(this).apply {
            text = "Matrix stream active. Launch Floating Orb to control other apps."
            setTextColor(textLight)
            textSize = 15f
        }

        val outputCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardDrawable(strokeColor = Color.parseColor("#334155"))
            setPadding(24, 20, 24, 20)
            addView(outputView)
        }

        val scroll = ScrollView(this).apply {
            layoutParams = marginParams(top = 14)
            addView(outputCard)
        }

        root.addView(headerCard)
        root.addView(apiKeyInput)
        root.addView(hubUrlInput)
        root.addView(btnSaveConfig)
        root.addView(serviceRow)
        root.addView(commandInput)
        root.addView(actionRow)
        root.addView(scroll)

        container.addView(matrixRainView)
        container.addView(root)
        setContentView(container)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun checkAndLaunchOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            outputView.text = "Grant 'Display over other apps' permission, then tap Floating Orb again."
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMic) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            launchOverlayOrb()
        }
    }

    private fun launchOverlayOrb() {
        val serviceIntent = Intent(this, UltronOverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        outputView.text = "Floating Orb deployed. Switch to TikTok, YouTube, or Instagram and tap ⚔️."
        ultronFreeVoice.speakInstant("Floating orb deployed.")
    }

    private fun refreshStatus() {
        val screenActive = UltronAccessibilityService.instance != null
        val hubConfigured = !(prefs.getString("ultron_hub_url", "") ?: "").isBlank()
        val linkPart = if (screenActive) "SCREEN: ACTIVE" else "SCREEN: STANDBY"
        val hubPart = if (hubConfigured) "HUB: LINKED" else "HUB: LOCAL"
        statusBadge.text = "$linkPart // $hubPart"
        statusBadge.setTextColor(if (screenActive) Color.parseColor("#34D399") else crimsonBright)
    }

    private fun cardDrawable(strokeColor: Int): GradientDrawable = GradientDrawable().apply {
        setColor(cardTranslucent)
        cornerRadius = 24f
        setStroke(3, strokeColor)
    }

    private fun styledButton(label: String, bgColor: Int): Button = Button(this).apply {
        text = label
        setTextColor(textLight)
        typeface = Typeface.MONOSPACE
        background = GradientDrawable().apply {
            setColor(bgColor)
            cornerRadius = 20f
        }
    }

    private fun marginParams(top: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = top
        }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        }
        speechLauncher.launch(intent)
    }

    private fun runUltron(command: String) {
        val key = apiKeyInput.text.toString().trim().ifEmpty {
            prefs.getString("openrouter_key", "") ?: ""
        }
        val hubUrl = hubUrlInput.text.toString().trim().ifEmpty {
            prefs.getString("ultron_hub_url", "") ?: ""
        }

        prefs.edit()
            .putString("openrouter_key", key)
            .putString("ultron_hub_url", hubUrl)
            .apply()

        val screenText = UltronAccessibilityService.instance?.readScreenText()?.take(1500)
            ?: "Accessibility service inactive"

        outputView.text = if (hubUrl.isNotEmpty()) {
            "Syncing with Ultron Hub & scanning screen..."
        } else {
            "Decoding command & scanning screen..."
        }

        lifecycleScope.launch {
            val result = UltronBrain.think(
                apiKey = key,
                userCommand = command,
                screenContext = screenText,
                hubBaseUrl = hubUrl
            )

            outputView.text = result.reply
            ultronFreeVoice.speakWithFreeVoice(result.reply)

            UltronActionExecutor.runActions(this@MainActivity, result.actions)
        }
    }

    override fun onDestroy() {
        ultronFreeVoice.release()
        ultronVoice.shutdown()
        super.onDestroy()
    }
}
