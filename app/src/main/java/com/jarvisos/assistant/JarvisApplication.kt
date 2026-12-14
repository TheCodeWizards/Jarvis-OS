package com.jarvisos.assistant

import android.app.Application
import com.jarvisos.assistant.actions.PhoneActionEngine
import com.jarvisos.assistant.ai.JarvisBrain
import com.jarvisos.assistant.config.SettingsRepository
import com.jarvisos.assistant.model.CommandLogEntry
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class JarvisApplication : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var phoneActionEngine: PhoneActionEngine
        private set

    lateinit var jarvisBrain: JarvisBrain
        private set

    private val _externalLogs = MutableSharedFlow<CommandLogEntry>(extraBufferCapacity = 32)
    val externalLogs: SharedFlow<CommandLogEntry> = _externalLogs.asSharedFlow()

    fun emitExternalLog(entry: CommandLogEntry) {
        _externalLogs.tryEmit(entry)
    }

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        phoneActionEngine = PhoneActionEngine(this)
        jarvisBrain = JarvisBrain(
            settingsRepository = settingsRepository,
            actionEngine = phoneActionEngine
        )
    }
}
