package com.voicepilot.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.voicepilot.app.MainActivity
import com.voicepilot.app.R
import com.voicepilot.app.core.CommandHistoryStore
import com.voicepilot.app.core.CommandRouter
import com.voicepilot.app.core.SpeechFeedback
import kotlin.math.abs

class FloatingMicService : Service() {

    private var windowManager: WindowManager? = null
    private var floatingView: View? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private lateinit var router: CommandRouter
    private lateinit var store: CommandHistoryStore
    private lateinit var tts: SpeechFeedback
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        router = CommandRouter(this)
        store = CommandHistoryStore(this)
        tts = SpeechFeedback(this)
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Tap Listen or use the floating mic"))

        if (Settings.canDrawOverlays(this)) {
            showFloatingBubble()
        }
        initSpeechRecognizer()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TRIGGER_LISTEN -> {
                mainHandler.post { startListening() }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts.shutdown()
        floatingView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        floatingView = null
        super.onDestroy()
    }

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    private fun showFloatingBubble() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = LayoutInflater.from(this).inflate(R.layout.layout_floating_mic, null)
        floatingView = view

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 320
        }

        val micBtn = view.findViewById<ImageButton>(R.id.btnFloatingMic)
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        micBtn.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    runCatching { windowManager?.updateViewLayout(view, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) startListening()
                    true
                }
                else -> false
            }
        }

        runCatching { windowManager?.addView(view, params) }
    }

    private fun initSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    updateBubbleVisual(true)
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                    updateBubbleVisual(false)
                }

                override fun onError(error: Int) {
                    isListening = false
                    updateBubbleVisual(false)
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    updateBubbleVisual(false)
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?: return
                    val result = router.route(this@FloatingMicService, spoken)
                    Toast.makeText(this@FloatingMicService, result.message, Toast.LENGTH_SHORT).show()
                    if (store.speakReplies) {
                        tts.speak(result.message, store.languageMode)
                    }
                    updateNotification(result.message)
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
    }

    private fun startListening() {
        val recognizer = speechRecognizer ?: run {
            initSpeechRecognizer()
            speechRecognizer
        } ?: return

        if (isListening) {
            recognizer.stopListening()
            isListening = false
            updateBubbleVisual(false)
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, store.languageMode)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { recognizer.startListening(intent) }
    }

    private fun updateBubbleVisual(listening: Boolean) {
        val btn = floatingView?.findViewById<ImageButton>(R.id.btnFloatingMic) ?: return
        btn.alpha = if (listening) 1.0f else 0.9f
        btn.setBackgroundResource(
            if (listening) R.drawable.bg_floating_mic_active else R.drawable.bg_floating_mic
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "VoicePilot Quick Control",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent notification for VoicePilot floating mic"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val listenIntent = PendingIntent.getService(
            this, 1,
            Intent(this, FloatingMicService::class.java).apply { action = ACTION_TRIGGER_LISTEN },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 2,
            Intent(this, FloatingMicService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mic_logo)
            .setContentTitle("VoicePilot Active")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openApp)
            .addAction(0, "Listen", listenIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "voice_pilot_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.voicepilot.app.STOP_FLOATING"
        const val ACTION_TRIGGER_LISTEN = "com.voicepilot.app.TRIGGER_LISTEN"
    }
}
