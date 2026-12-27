package com.voicepilot.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.voicepilot.app.accessibility.VoiceAccessibilityService
import com.voicepilot.app.core.CommandHistoryStore
import com.voicepilot.app.core.CommandRouter
import com.voicepilot.app.core.SpeechFeedback
import com.voicepilot.app.databinding.ActivityMainBinding
import com.voicepilot.app.service.FloatingMicService
import com.voicepilot.app.ui.CommandHistoryAdapter

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var router: CommandRouter
    private lateinit var store: CommandHistoryStore
    private lateinit var tts: SpeechFeedback
    private lateinit var historyAdapter: CommandHistoryAdapter
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        updateSetupStatuses()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        router = CommandRouter(this)
        store = CommandHistoryStore(this)
        tts = SpeechFeedback(this)

        setupHistoryList()
        setupControls()
        initSpeechRecognizer()
        requestCorePermissionsIfNeeded()
        updateSetupStatuses()
        refreshHistory()

        if (intent?.action == ACTION_LISTEN) {
            binding.root.post { startListening() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_LISTEN) {
            binding.root.post { startListening() }
        }
    }

    override fun onResume() {
        super.onResume()
        updateSetupStatuses()
        refreshHistory()
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts.shutdown()
        super.onDestroy()
    }

    private fun setupHistoryList() {
        historyAdapter = CommandHistoryAdapter()
        binding.rvHistory.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = historyAdapter
            isNestedScrollingEnabled = false
        }
    }

    private fun setupControls() {
        binding.btnMic.setOnClickListener {
            if (!hasMicPermission()) {
                requestCorePermissionsIfNeeded()
                return@setOnClickListener
            }
            if (isListening) stopListening() else startListening()
        }

        // Quick command input box so users can also test commands without speaking
        binding.btnRunTyped.setOnClickListener {
            val text = binding.etCommand.text?.toString()?.trim().orEmpty()
            if (text.isNotEmpty()) {
                executeCommand(text)
                binding.etCommand.setText("")
            }
        }

        // Language selector
        when (store.languageMode) {
            CommandHistoryStore.LANG_HI_IN -> binding.chipLangHi.isChecked = true
            CommandHistoryStore.LANG_EN_US -> binding.chipLangEnUs.isChecked = true
            else -> binding.chipLangEnIn.isChecked = true
        }
        binding.chipGroupLang.setOnCheckedStateChangeListener { _, checkedIds ->
            store.languageMode = when (checkedIds.firstOrNull()) {
                R.id.chipLangHi -> CommandHistoryStore.LANG_HI_IN
                R.id.chipLangEnUs -> CommandHistoryStore.LANG_EN_US
                else -> CommandHistoryStore.LANG_EN_IN
            }
            Toast.makeText(this, "Language set to ${store.languageMode}", Toast.LENGTH_SHORT).show()
        }

        binding.switchSpeakReplies.isChecked = store.speakReplies
        binding.switchSpeakReplies.setOnCheckedChangeListener { _, isChecked ->
            store.speakReplies = isChecked
        }

        // Permission & Service Buttons
        binding.btnEnableAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        binding.btnEnableOverlay.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                startFloatingMicService()
            }
        }
        binding.btnToggleFloating.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Grant 'Display over other apps' first.", Toast.LENGTH_SHORT).show()
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } else {
                startFloatingMicService()
            }
        }
        binding.btnEnableWriteSettings.setOnClickListener {
            if (!Settings.System.canWrite(this)) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                )
            } else {
                Toast.makeText(this, "Brightness control permission already granted.", Toast.LENGTH_SHORT).show()
            }
        }
        binding.btnClearHistory.setOnClickListener {
            store.clear()
            refreshHistory()
        }
    }

    private fun startFloatingMicService() {
        val intent = Intent(this, FloatingMicService::class.java)
        ContextCompat.startForegroundService(this, intent)
        Toast.makeText(this, "Floating mic started!", Toast.LENGTH_SHORT).show()
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun requestCorePermissionsIfNeeded() {
        val wanted = buildList {
            if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.READ_CONTACTS)
            }
            if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.CALL_PHONE)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (wanted.isNotEmpty()) {
            permissionsLauncher.launch(wanted.toTypedArray())
        }
    }

    private fun updateSetupStatuses() {
        val micOk = hasMicPermission()
        val accOk = VoiceAccessibilityService.instance != null
        val overlayOk = Settings.canDrawOverlays(this)
        val writeOk = Settings.System.canWrite(this)

        binding.tvStatusMic.text = if (micOk) "Microphone: Ready" else "Microphone: Needed"
        binding.tvStatusAccessibility.text = if (accOk) "Screen Control: ON" else "Screen Control: OFF"
        binding.tvStatusOverlay.text = if (overlayOk) "Floating Mic: Ready" else "Floating Mic: Needed"
        binding.tvStatusWrite.text = if (writeOk) "Brightness: Ready" else "Brightness: Needed"

        val okColor = ContextCompat.getColor(this, R.color.status_ok)
        val warnColor = ContextCompat.getColor(this, R.color.status_warn)
        binding.tvStatusMic.setTextColor(if (micOk) okColor else warnColor)
        binding.tvStatusAccessibility.setTextColor(if (accOk) okColor else warnColor)
        binding.tvStatusOverlay.setTextColor(if (overlayOk) okColor else warnColor)
        binding.tvStatusWrite.setTextColor(if (writeOk) okColor else warnColor)
    }

    private fun initSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            binding.tvTranscript.text = "Speech recognition service not available on this device."
            return
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    binding.btnMic.setBackgroundResource(R.drawable.bg_mic_button_active)
                    binding.tvTranscript.text = "Listening..."
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                    binding.btnMic.setBackgroundResource(R.drawable.bg_mic_button)
                }

                override fun onError(error: Int) {
                    isListening = false
                    binding.btnMic.setBackgroundResource(R.drawable.bg_mic_button)
                    binding.tvTranscript.text = "Tap the mic and try again."
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!partial.isNullOrBlank()) {
                        binding.tvTranscript.text = "\"$partial\""
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    binding.btnMic.setBackgroundResource(R.drawable.bg_mic_button)
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (spoken.isNotBlank()) {
                        executeCommand(spoken)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
    }

    private fun startListening() {
        val recognizer = speechRecognizer ?: run {
            initSpeechRecognizer()
            speechRecognizer
        } ?: return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, store.languageMode)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { recognizer.startListening(intent) }
    }

    private fun stopListening() {
        speechRecognizer?.stopListening()
        isListening = false
        binding.btnMic.setBackgroundResource(R.drawable.bg_mic_button)
    }

    private fun executeCommand(spokenText: String) {
        binding.tvTranscript.text = "\"$spokenText\""
        val result = router.route(this, spokenText)
        binding.tvLastResult.text = "[${result.skillName}] ${result.message}"
        if (store.speakReplies) {
            tts.speak(result.message, store.languageMode)
        }
        refreshHistory()
    }

    private fun refreshHistory() {
        val entries = store.getEntries()
        historyAdapter.submitList(entries)
        binding.tvEmptyHistory.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
    }

    companion object {
        const val ACTION_LISTEN = "com.voicepilot.app.ACTION_LISTEN"
    }
}
