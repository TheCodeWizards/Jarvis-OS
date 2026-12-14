package com.jarvisos.assistant.overlay

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jarvisos.assistant.JarvisApplication
import com.jarvisos.assistant.MainActivity
import com.jarvisos.assistant.voice.VoiceAssistantManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingAssistantService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var app: JarvisApplication
    private lateinit var voiceManager: VoiceAssistantManager
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var rootView: LinearLayout? = null
    private var collapsedOrb: TextView? = null
    private var expandedPanel: LinearLayout? = null
    private var statusText: TextView? = null
    private var micButton: Button? = null
    private var inputField: EditText? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var isExpanded = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        app = application as JarvisApplication
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        voiceManager = VoiceAssistantManager(
            context = this,
            onFinalTranscript = { transcript ->
                statusText?.text = "You: $transcript"
                executeOverlayCommand(transcript)
            },
            onRecognitionError = { err ->
                statusText?.text = err
                updateMicButtonLabel(false)
            }
        )

        serviceScope.launch {
            voiceManager.isListening.collect { listening ->
                updateMicButtonLabel(listening)
                if (listening) {
                    statusText?.text = "Listening (${app.settingsRepository.settings.value.recognitionLocale})..."
                }
            }
        }
        serviceScope.launch {
            voiceManager.partialText.collect { partial ->
                if (partial.isNotBlank()) {
                    statusText?.text = partial
                }
            }
        }

        startAsForeground()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        createOverlayView()
        _isOverlayActive.value = true
        app.settingsRepository.updateOverlayEnabled(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        _isOverlayActive.value = false
        app.settingsRepository.updateOverlayEnabled(false)
        rootView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        rootView = null
        voiceManager.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startAsForeground() {
        val channelId = "jarvis_overlay_channel"
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId,
                "Jarvis-OS Floating HUD",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingAssistantService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Jarvis-OS HUD Active")
            .setContentText("Tap the floating orb anywhere to issue voice commands.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openAppIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Hide HUD", stopIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createOverlayView() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val orbSize = dp(56)
        val orb = TextView(this).apply {
            text = "J"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#00E5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#EE0B1320"))
                setStroke(dp(2), Color.parseColor("#00E5FF"))
            }
            layoutParams = LinearLayout.LayoutParams(orbSize, orbSize)
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#F20B1320"))
                setStroke(dp(1), Color.parseColor("#00E5FF"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(270), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleView = TextView(this).apply {
            text = "JARVIS-OS HUD"
            setTextColor(Color.parseColor("#00E5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = android.graphics.Typeface.MONOSPACE
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val minBtn = TextView(this).apply {
            text = "—"
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(dp(8), dp(2), dp(8), dp(2))
            setOnClickListener { setExpanded(false) }
        }
        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#F87171"))
            setPadding(dp(8), dp(2), dp(4), dp(2))
            setOnClickListener { stopSelf() }
        }
        headerRow.addView(titleView)
        headerRow.addView(minBtn)
        headerRow.addView(closeBtn)

        val status = TextView(this).apply {
            text = "Ready for voice or text command."
            setTextColor(Color.parseColor("#E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(8), 0, dp(8))
        }

        val editBox = EditText(this).apply {
            hint = "Command (e.g. Call Mom)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEND
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#162032"))
                setStroke(dp(1), Color.parseColor("#24344D"))
            }
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }

        val micBtn = Button(this).apply {
            text = "Speak"
            setTextColor(Color.parseColor("#070B12"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#00E5FF"))
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { toggleOverlayListening() }
        }

        val sendBtn = Button(this).apply {
            text = "Run"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#10B981"))
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
            setOnClickListener {
                val cmd = editBox.text.toString().trim()
                if (cmd.isNotEmpty()) {
                    editBox.setText("")
                    executeOverlayCommand(cmd)
                }
            }
        }

        editBox.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                val cmd = editBox.text.toString().trim()
                if (cmd.isNotEmpty()) {
                    editBox.setText("")
                    executeOverlayCommand(cmd)
                }
                true
            } else {
                false
            }
        }

        btnRow.addView(micBtn)
        btnRow.addView(sendBtn)

        panel.addView(headerRow)
        panel.addView(status)
        panel.addView(editBox)
        panel.addView(btnRow)

        container.addView(orb)
        container.addView(panel)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(18)
            y = dp(180)
        }

        setupOrbTouchListener(orb, params)

        rootView = container
        collapsedOrb = orb
        expandedPanel = panel
        statusText = status
        micButton = micBtn
        inputField = editBox
        layoutParams = params

        windowManager.addView(container, params)
    }

    private fun setupOrbTouchListener(orb: View, params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        orb.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                    }
                    params.x = initialX + dx
                    params.y = initialY + dy
                    rootView?.let { windowManager.updateViewLayout(it, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        setExpanded(true)
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun setExpanded(expand: Boolean) {
        isExpanded = expand
        collapsedOrb?.visibility = if (expand) View.GONE else View.VISIBLE
        expandedPanel?.visibility = if (expand) View.VISIBLE else View.GONE
        val params = layoutParams ?: return
        params.flags = if (expand) {
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        rootView?.let { windowManager.updateViewLayout(it, params) }
    }

    private fun toggleOverlayListening() {
        val hasAudio = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasAudio) {
            statusText?.text = "Grant Microphone permission in Jarvis-OS first."
            return
        }
        if (voiceManager.isListening.value) {
            voiceManager.stopListening()
        } else {
            voiceManager.startListening(app.settingsRepository.settings.value.recognitionLocale)
        }
    }

    private fun executeOverlayCommand(command: String) {
        statusText?.text = "Processing..."
        serviceScope.launch {
            val reply = app.jarvisBrain.processCommand(command)
            statusText?.text = reply.spokenResponse
            val settings = app.settingsRepository.settings.value
            if (settings.ttsEnabled) {
                voiceManager.speak(reply.spokenResponse, settings.recognitionLocale)
            }
        }
    }

    private fun updateMicButtonLabel(listening: Boolean) {
        micButton?.text = if (listening) "Listening..." else "Speak"
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        private const val NOTIFICATION_ID = 4201
        const val ACTION_STOP = "com.jarvisos.assistant.STOP_OVERLAY"

        private val _isOverlayActive = MutableStateFlow(false)
        val isOverlayActive: StateFlow<Boolean> = _isOverlayActive.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, FloatingAssistantService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingAssistantService::class.java))
        }
    }
}
