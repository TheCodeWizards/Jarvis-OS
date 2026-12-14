package com.jarvisos.assistant

import android.app.Application
import com.jarvisos.assistant.actions.PhoneActionEngine
import com.jarvisos.assistant.ai.JarvisBrain
import com.jarvisos.assistant.config.SettingsRepository

class JarvisApplication : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var phoneActionEngine: PhoneActionEngine
        private set

    lateinit var jarvisBrain: JarvisBrain
        private set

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
