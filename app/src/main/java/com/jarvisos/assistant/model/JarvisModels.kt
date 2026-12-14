package com.jarvisos.assistant.model

enum class LogEntryType {
    USER,
    TOOL_CALL,
    ASSISTANT,
    SYSTEM_ERROR
}

data class CommandLogEntry(
    val id: Long = System.nanoTime(),
    val timestamp: Long = System.currentTimeMillis(),
    val type: LogEntryType,
    val title: String,
    val body: String,
    val isOfflineFallback: Boolean = false
)

data class ActionExecutionResult(
    val success: Boolean,
    val summary: String,
    val data: Map<String, String> = emptyMap()
)

data class PermissionStatusSnapshot(
    val recordAudio: Boolean,
    val callPhone: Boolean,
    val readContacts: Boolean,
    val postNotifications: Boolean,
    val overlayWindow: Boolean,
    val accessibilityEnabled: Boolean
) {
    val allCoreGranted: Boolean
        get() = recordAudio && callPhone && readContacts && overlayWindow && accessibilityEnabled

    val grantedCount: Int
        get() = listOf(
            recordAudio,
            callPhone,
            readContacts,
            postNotifications,
            overlayWindow,
            accessibilityEnabled
        ).count { it }

    val totalCount: Int = 6
}
