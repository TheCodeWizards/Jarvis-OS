package com.jarvisos.assistant.ai

import com.google.gson.JsonObject
import com.jarvisos.assistant.actions.PhoneActionEngine
import com.jarvisos.assistant.model.ActionExecutionResult

class ToolRegistry(private val actionEngine: PhoneActionEngine) {

    fun declarations(): List<GeminiFunctionDeclaration> = listOf(
        GeminiFunctionDeclaration(
            name = "make_phone_call",
            description = "Look up a contact by name or dial a phone number directly.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "contact_name_or_number" to GeminiSchema(
                        type = "STRING",
                        description = "Contact name (e.g., 'Mom', 'Rahul') or phone number."
                    )
                ),
                required = listOf("contact_name_or_number")
            )
        ),
        GeminiFunctionDeclaration(
            name = "search_youtube",
            description = "Search YouTube for a video or song and optionally auto-play the top result.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "query" to GeminiSchema(
                        type = "STRING",
                        description = "Video or song search query."
                    ),
                    "auto_play_first" to GeminiSchema(
                        type = "BOOLEAN",
                        description = "True to automatically tap the top video result via Accessibility."
                    )
                ),
                required = listOf("query")
            )
        ),
        GeminiFunctionDeclaration(
            name = "web_search",
            description = "Run a Google web search query on the device.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "query" to GeminiSchema(
                        type = "STRING",
                        description = "Web search query."
                    )
                ),
                required = listOf("query")
            )
        ),
        GeminiFunctionDeclaration(
            name = "open_app",
            description = "Launch an installed Android application by name or package name.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "app_name" to GeminiSchema(
                        type = "STRING",
                        description = "App name (e.g., 'WhatsApp', 'Spotify', 'Camera', 'Settings')."
                    )
                ),
                required = listOf("app_name")
            )
        ),
        GeminiFunctionDeclaration(
            name = "set_alarm",
            description = "Set an alarm on the device clock.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "hour" to GeminiSchema(
                        type = "INTEGER",
                        description = "Hour in 24-hour format (0-23)."
                    ),
                    "minute" to GeminiSchema(
                        type = "INTEGER",
                        description = "Minute (0-59)."
                    ),
                    "label" to GeminiSchema(
                        type = "STRING",
                        description = "Optional alarm label."
                    )
                ),
                required = listOf("hour", "minute")
            )
        ),
        GeminiFunctionDeclaration(
            name = "set_timer",
            description = "Start a countdown timer in seconds.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "seconds" to GeminiSchema(
                        type = "INTEGER",
                        description = "Duration in seconds."
                    ),
                    "label" to GeminiSchema(
                        type = "STRING",
                        description = "Optional timer label."
                    )
                ),
                required = listOf("seconds")
            )
        ),
        GeminiFunctionDeclaration(
            name = "open_system_panel",
            description = "Open quick system settings panels like Wi-Fi, Bluetooth, Internet, Volume, Display, or Settings.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "panel" to GeminiSchema(
                        type = "STRING",
                        enum = listOf("wifi", "bluetooth", "internet", "volume", "display", "location", "settings"),
                        description = "Target system settings panel."
                    )
                ),
                required = listOf("panel")
            )
        ),
        GeminiFunctionDeclaration(
            name = "install_app_from_play_store",
            description = "Open Play Store for an app and auto-click Install if Accessibility is enabled.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "app_name" to GeminiSchema(
                        type = "STRING",
                        description = "Name of the app to search and install on Play Store."
                    )
                ),
                required = listOf("app_name")
            )
        ),
        GeminiFunctionDeclaration(
            name = "send_whatsapp_message",
            description = "Open WhatsApp chat for a contact with a pre-filled message and auto-click Send.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "contact_name" to GeminiSchema(
                        type = "STRING",
                        description = "Contact name or phone number."
                    ),
                    "message" to GeminiSchema(
                        type = "STRING",
                        description = "Message body to send."
                    )
                ),
                required = listOf("contact_name", "message")
            )
        ),
        GeminiFunctionDeclaration(
            name = "ui_read_screen",
            description = "Read the active screen UI hierarchy (text, descriptions, clickable/editable nodes) via Accessibility.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = emptyMap()
            )
        ),
        GeminiFunctionDeclaration(
            name = "ui_click_node",
            description = "Click a button or UI element on the current screen by visible text, content description, or view ID.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "target_text_or_desc" to GeminiSchema(
                        type = "STRING",
                        description = "Visible text or content description of the node to click."
                    ),
                    "view_id" to GeminiSchema(
                        type = "STRING",
                        description = "Optional view ID resource name."
                    )
                )
            )
        ),
        GeminiFunctionDeclaration(
            name = "ui_type_text",
            description = "Type text into an editable input field on the current screen.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "text_to_type" to GeminiSchema(
                        type = "STRING",
                        description = "Text to enter into the input box."
                    ),
                    "target_field_hint" to GeminiSchema(
                        type = "STRING",
                        description = "Optional hint, label, or view ID of the target input box."
                    )
                ),
                required = listOf("text_to_type")
            )
        ),
        GeminiFunctionDeclaration(
            name = "ui_scroll",
            description = "Scroll the current screen in a direction.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "direction" to GeminiSchema(
                        type = "STRING",
                        enum = listOf("down", "up", "left", "right"),
                        description = "Scroll direction."
                    )
                ),
                required = listOf("direction")
            )
        ),
        GeminiFunctionDeclaration(
            name = "ui_global_action",
            description = "Perform a system navigation action such as Back, Home, Recents, Notifications, or Quick Settings.",
            parameters = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "action" to GeminiSchema(
                        type = "STRING",
                        enum = listOf("back", "home", "recents", "notifications", "quick_settings"),
                        description = "Global navigation action."
                    )
                ),
                required = listOf("action")
            )
        )
    )

    fun execute(call: GeminiFunctionCall): ActionExecutionResult {
        val args = call.args ?: JsonObject()
        return when (call.name) {
            "make_phone_call" -> {
                val target = args.stringArg("contact_name_or_number")
                actionEngine.makePhoneCall(target)
            }
            "search_youtube" -> {
                val query = args.stringArg("query")
                val autoPlay = args.boolArg("auto_play_first", default = true)
                actionEngine.searchYouTube(query, autoPlay)
            }
            "web_search" -> {
                actionEngine.webSearch(args.stringArg("query"))
            }
            "open_app" -> {
                actionEngine.openApp(args.stringArg("app_name"))
            }
            "set_alarm" -> {
                val hour = args.intArg("hour", 7)
                val minute = args.intArg("minute", 0)
                val label = args.stringArg("label")
                actionEngine.setAlarm(hour, minute, label)
            }
            "set_timer" -> {
                val seconds = args.intArg("seconds", 60)
                val label = args.stringArg("label")
                actionEngine.setTimer(seconds, label)
            }
            "open_system_panel" -> {
                actionEngine.openSystemPanel(args.stringArg("panel"))
            }
            "install_app_from_play_store" -> {
                actionEngine.installAppFromPlayStore(args.stringArg("app_name"))
            }
            "send_whatsapp_message" -> {
                actionEngine.sendWhatsAppMessage(
                    contactNameOrNumber = args.stringArg("contact_name"),
                    message = args.stringArg("message")
                )
            }
            "ui_read_screen" -> actionEngine.uiReadScreen()
            "ui_click_node" -> actionEngine.uiClickNode(
                targetTextOrDesc = args.stringArg("target_text_or_desc").ifBlank { null },
                viewId = args.stringArg("view_id").ifBlank { null }
            )
            "ui_type_text" -> actionEngine.uiTypeText(
                fieldHint = args.stringArg("target_field_hint").ifBlank { null },
                text = args.stringArg("text_to_type")
            )
            "ui_scroll" -> actionEngine.uiScroll(args.stringArg("direction").ifBlank { "down" })
            "ui_global_action" -> actionEngine.uiGlobalAction(args.stringArg("action"))
            else -> ActionExecutionResult(false, "Unknown tool: ${call.name}")
        }
    }

    private fun JsonObject.stringArg(key: String): String {
        val el = get(key) ?: return ""
        return if (el.isJsonNull) "" else el.asString.orEmpty()
    }

    private fun JsonObject.boolArg(key: String, default: Boolean): Boolean {
        val el = get(key) ?: return default
        return if (el.isJsonNull) default else runCatching { el.asBoolean }.getOrDefault(default)
    }

    private fun JsonObject.intArg(key: String, default: Int): Int {
        val el = get(key) ?: return default
        return if (el.isJsonNull) default else runCatching { el.asInt }.getOrDefault(default)
    }
}
