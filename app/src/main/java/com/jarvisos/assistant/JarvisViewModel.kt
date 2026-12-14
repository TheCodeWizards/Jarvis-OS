package com.jarvisos.assistant

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisos.assistant.accessibility.DeviceControlAccessibilityService
import com.jarvisos.assistant.config.JarvisSettings
import com.jarvisos.assistant.model.CommandLogEntry
import com.jarvisos.assistant.model.LogEntryType
import com.jarvisos.assistant.model.PermissionStatusSnapshot
import com.jarvisos.assistant.overlay.FloatingAssistantService
import com.jarvisos.assistant.permissions.PermissionHelper
import com.jarvisos.assistant.voice.VoiceAssistantManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as JarvisApplication
    val settings: StateFlow<JarvisSettings> = app.settingsRepository.settings
    val accessibilityRunning: StateFlow<Boolean> = DeviceControlAccessibilityService.isRunning
    val overlayActive: StateFlow<Boolean> = FloatingAssistantService.isOverlayActive

    private val _permissions = MutableStateFlow(PermissionHelper.captureSnapshot(app))
    val permissions: StateFlow<PermissionStatusSnapshot> = _permissions.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _logs = MutableStateFlow(
        listOf(
            CommandLogEntry(
                type = LogEntryType.ASSISTANT,
                title = "JARVIS-OS ONLINE",
                body = "Enable 'Overlay + Hey Jarvis' above to float Jarvis over all apps and trigger hands-free with \"Hey Jarvis ...\", or tap the orb below."
            )
        )
    )
    val logs: StateFlow<List<CommandLogEntry>> = _logs.asStateFlow()

    private val voiceManager = VoiceAssistantManager(
        context = app,
        onFinalTranscript = { transcript ->
            submitCommand(transcript)
        },
        onRecognitionError = { message ->
            appendLog(
                CommandLogEntry(
                    type = LogEntryType.SYSTEM_ERROR,
                    title = "Voice Input",
                    body = message
                )
            )
        }
    )

    val isListening: StateFlow<Boolean> = voiceManager.isListening
    val isSpeaking: StateFlow<Boolean> = voiceManager.isSpeaking
    val partialTranscript: StateFlow<String> = voiceManager.partialText
    val rmsLevel: StateFlow<Float> = voiceManager.rmsLevel

    init {
        viewModelScope.launch {
            app.externalLogs.collect { entry ->
                appendLog(entry)
            }
        }
    }

    fun refreshPermissions() {
        _permissions.value = PermissionHelper.captureSnapshot(app)
    }

    fun toggleListening() {
        refreshPermissions()
        if (!_permissions.value.recordAudio) {
            appendLog(
                CommandLogEntry(
                    type = LogEntryType.SYSTEM_ERROR,
                    title = "Microphone Required",
                    body = "Grant Microphone permission in the Setup tab to use voice commands."
                )
            )
            return
        }
        if (voiceManager.isListening.value) {
            voiceManager.stopListening()
        } else {
            voiceManager.startListening(settings.value.recognitionLocale)
        }
    }

    fun submitCommand(rawInput: String) {
        val text = rawInput.trim()
        if (text.isEmpty() || _isProcessing.value) return

        appendLog(
            CommandLogEntry(
                type = LogEntryType.USER,
                title = "YOU",
                body = text
            )
        )

        _isProcessing.value = true
        viewModelScope.launch {
            try {
                val reply = app.jarvisBrain.processCommand(text) { step ->
                    appendLog(
                        CommandLogEntry(
                            type = LogEntryType.TOOL_CALL,
                            title = "TOOL • ${step.toolName}",
                            body = "${if (step.result.success) "✓" else "✗"} ${step.result.summary}",
                            isOfflineFallback = false
                        )
                    )
                }

                appendLog(
                    CommandLogEntry(
                        type = LogEntryType.ASSISTANT,
                        title = if (reply.usedOfflineFallback) "JARVIS (OFFLINE ROUTER)" else "JARVIS-OS",
                        body = reply.spokenResponse,
                        isOfflineFallback = reply.usedOfflineFallback
                    )
                )

                val current = settings.value
                if (current.ttsEnabled) {
                    voiceManager.speak(reply.spokenResponse, current.recognitionLocale)
                }
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun toggleOverlay(enable: Boolean) {
        refreshPermissions()
        if (enable) {
            if (!PermissionHelper.isOverlayGranted(app)) {
                PermissionHelper.openOverlaySettings(app)
                return
            }
            // Stop local mic if active so FloatingAssistantService gets clean mic ownership
            if (voiceManager.isListening.value) {
                voiceManager.stopListening()
            }
            FloatingAssistantService.start(app)
        } else {
            FloatingAssistantService.stop(app)
        }
    }

    fun toggleWakeWord(enable: Boolean) {
        app.settingsRepository.updateWakeWordEnabled(enable)
        if (enable && !overlayActive.value && PermissionHelper.isOverlayGranted(app)) {
            FloatingAssistantService.start(app)
        }
    }

    fun updateApiKey(key: String) = app.settingsRepository.updateApiKey(key)
    fun updateModelName(model: String) = app.settingsRepository.updateModelName(model)
    fun updateLocale(locale: String) = app.settingsRepository.updateRecognitionLocale(locale)
    fun updateTtsEnabled(enabled: Boolean) {
        app.settingsRepository.updateTtsEnabled(enabled)
        if (!enabled) voiceManager.stopSpeaking()
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun openOverlaySettings() = PermissionHelper.openOverlaySettings(app)
    fun openAccessibilitySettings() = PermissionHelper.openAccessibilitySettings(app)
    fun openAppInfoSettings() = PermissionHelper.openAppInfoSettings(app)

    fun startActivityIntent(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(intent)
    }

    private fun appendLog(entry: CommandLogEntry) {
        _logs.value = (_logs.value + entry).takeLast(80)
    }

    override fun onCleared() {
        voiceManager.release()
        super.onCleared()
    }
}
