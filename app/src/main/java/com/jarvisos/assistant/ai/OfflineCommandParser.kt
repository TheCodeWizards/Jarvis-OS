package com.jarvisos.assistant.ai

import com.jarvisos.assistant.actions.PhoneActionEngine
import com.jarvisos.assistant.model.ActionExecutionResult

/**
 * Deterministic Regex/Keyword intent router for offline use or when Gemini API is unavailable.
 * Supports both English and Hinglish/Hindi transliterated voice commands.
 */
class OfflineCommandParser(private val actionEngine: PhoneActionEngine) {

    data class OfflineOutcome(
        val handled: Boolean,
        val toolName: String,
        val result: ActionExecutionResult
    )

    fun parseAndExecute(rawInput: String): OfflineOutcome {
        val input = stripWakeWord(rawInput).trim()
        val lower = input.lowercase()

        // 1. Global Navigation Actions
        if (lower in setOf("back", "go back", "piche jao", "peeche jao", "wapas jao")) {
            return OfflineOutcome(true, "ui_global_action", actionEngine.uiGlobalAction("back"))
        }
        if (lower in setOf("home", "go home", "home screen", "ghar jao")) {
            return OfflineOutcome(true, "ui_global_action", actionEngine.uiGlobalAction("home"))
        }
        if (lower.contains("recent apps") || lower == "recents") {
            return OfflineOutcome(true, "ui_global_action", actionEngine.uiGlobalAction("recents"))
        }
        if (lower.contains("open notifications") || lower.contains("show notifications")) {
            return OfflineOutcome(true, "ui_global_action", actionEngine.uiGlobalAction("notifications"))
        }

        // 2. Read Screen
        if (lower.contains("read screen") || lower.contains("what is on screen") ||
            lower.contains("screen padho") || lower.contains("screen dekho")
        ) {
            return OfflineOutcome(true, "ui_read_screen", actionEngine.uiReadScreen())
        }

        // 3. Scroll
        Regex("""^(?:scroll|swipe)\s+(down|up|left|right)$""", RegexOption.IGNORE_CASE)
            .find(lower)?.let { m ->
                return OfflineOutcome(true, "ui_scroll", actionEngine.uiScroll(m.groupValues[1]))
            }
        if (lower.contains("niche scroll") || lower.contains("neeche scroll")) {
            return OfflineOutcome(true, "ui_scroll", actionEngine.uiScroll("down"))
        }
        if (lower.contains("upar scroll")) {
            return OfflineOutcome(true, "ui_scroll", actionEngine.uiScroll("up"))
        }

        // 4. Click / Tap UI node
        Regex("""^(?:click|tap|press|dabao)\s+(?:on\s+)?(.+)$""", RegexOption.IGNORE_CASE)
            .find(input)?.let { m ->
                val target = m.groupValues[1].trim()
                return OfflineOutcome(true, "ui_click_node", actionEngine.uiClickNode(target, null))
            }

        // 5. Type Text
        Regex("""^(?:type|write|likho)\s+(.+)$""", RegexOption.IGNORE_CASE)
            .find(input)?.let { m ->
                val text = m.groupValues[1].trim()
                return OfflineOutcome(true, "ui_type_text", actionEngine.uiTypeText(null, text))
            }

        // 6. Phone Call (English + Hinglish)
        Regex("""^(?:call|dial|phone)\s+(.+)$""", RegexOption.IGNORE_CASE)
            .find(input)?.let { m ->
                val contact = m.groupValues[1].trim()
                return OfflineOutcome(true, "make_phone_call", actionEngine.makePhoneCall(contact))
            }
        Regex("""^(.+?)\s+(?:ko\s+)?(?:call|phone)\s+(?:karo|lagao|milaao|milao)$""", RegexOption.IGNORE_CASE)
            .find(input)?.let { m ->
                val contact = m.groupValues[1].trim()
                return OfflineOutcome(true, "make_phone_call", actionEngine.makePhoneCall(contact))
            }

        // 7. WhatsApp Message
        Regex(
            """^(?:send\s+)?whatsapp(?:\s+message)?\s+(?:to\s+)?(.+?)\s+(?:saying|that|:)\s+(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(input)?.let { m ->
            return OfflineOutcome(
                true,
                "send_whatsapp_message",
                actionEngine.sendWhatsAppMessage(m.groupValues[1], m.groupValues[2])
            )
        }

        // 8. Play Store Install
        Regex(
            """^(?:install|download)\s+(.+?)(?:\s+from\s+play\s*store)?$""",
            RegexOption.IGNORE_CASE
        ).find(input)?.let { m ->
            return OfflineOutcome(
                true,
                "install_app_from_play_store",
                actionEngine.installAppFromPlayStore(m.groupValues[1])
            )
        }

        // 9. YouTube Search / Play
        Regex(
            """^(?:play|search)\s+(.+?)\s+on\s+youtube$""",
            RegexOption.IGNORE_CASE
        ).find(input)?.let { m ->
            return OfflineOutcome(
                true,
                "search_youtube",
                actionEngine.searchYouTube(m.groupValues[1], autoPlayFirst = true)
            )
        }
        Regex(
            """^youtube\s+(?:pe|par|mein)?\s*(.+?)\s*(?:chalao|play karo|search karo|dikhao)?$""",
            RegexOption.IGNORE_CASE
        ).find(input)?.let { m ->
            val q = m.groupValues[1].trim()
            if (q.isNotEmpty()) {
                return OfflineOutcome(true, "search_youtube", actionEngine.searchYouTube(q, autoPlayFirst = true))
            }
        }

        // 10. Web Search (supports "search X on google", "search on google for X", "google X", Hinglish)
        Regex(
            """^(?:search\s+(?:on\s+google\s+(?:for|about)?\s*|google\s+(?:for|about)?\s*)?(.+?)|(.+?)\s+on\s+google)$""",
            RegexOption.IGNORE_CASE
        ).find(input)?.let { m ->
            val q = (m.groupValues[1].ifBlank { m.groupValues[2] })
                .replace(Regex("""\s+on\s+google$""", RegexOption.IGNORE_CASE), "")
                .trim()
            if (q.isNotEmpty() && !lower.contains("youtube")) {
                return OfflineOutcome(true, "web_search", actionEngine.webSearch(q))
            }
        }
        Regex("""^google\s+(?:pe|par|mein)?\s*(.+?)\s*(?:search\s+karo|dhundo|batao)?$""", RegexOption.IGNORE_CASE)
            .find(input)?.let { m ->
                val q = m.groupValues[1].trim()
                if (q.isNotEmpty()) {
                    return OfflineOutcome(true, "web_search", actionEngine.webSearch(q))
                }
            }
        Regex("""^(?:google|search(?:\s+for)?)\s+(.+)$""", RegexOption.IGNORE_CASE)
            .find(input)?.let { m ->
                return OfflineOutcome(true, "web_search", actionEngine.webSearch(m.groupValues[1]))
            }

        // 11. Alarm & Timer
        Regex("""set\s+(?:an\s+)?alarm\s+(?:for\s+)?(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""", RegexOption.IGNORE_CASE)
            .find(lower)?.let { m ->
                var hour = m.groupValues[1].toIntOrNull() ?: 7
                val min = m.groupValues[2].toIntOrNull() ?: 0
                val ampm = m.groupValues[3].lowercase()
                if (ampm == "pm" && hour < 12) hour += 12
                if (ampm == "am" && hour == 12) hour = 0
                return OfflineOutcome(true, "set_alarm", actionEngine.setAlarm(hour, min))
            }
        Regex("""(?:set\s+(?:a\s+)?timer\s+(?:for\s+)?|timer\s+)(\d+)\s*(second|seconds|sec|minute|minutes|min|hour|hours|hr)""", RegexOption.IGNORE_CASE)
            .find(lower)?.let { m ->
                val num = m.groupValues[1].toIntOrNull() ?: 1
                val unit = m.groupValues[2].lowercase()
                val secs = when {
                    unit.startsWith("hour") || unit.startsWith("hr") -> num * 3600
                    unit.startsWith("min") -> num * 60
                    else -> num
                }
                return OfflineOutcome(true, "set_timer", actionEngine.setTimer(secs))
            }

        // 12. System Settings Panels
        if (lower.contains("wi-fi") || lower.contains("wifi")) {
            return OfflineOutcome(true, "open_system_panel", actionEngine.openSystemPanel("wifi"))
        }
        if (lower.contains("bluetooth")) {
            return OfflineOutcome(true, "open_system_panel", actionEngine.openSystemPanel("bluetooth"))
        }
        if (lower.contains("volume") || lower.contains("sound settings")) {
            return OfflineOutcome(true, "open_system_panel", actionEngine.openSystemPanel("volume"))
        }

        // 13. Open App
        Regex("""^(?:open|launch|start)\s+(.+)$""", RegexOption.IGNORE_CASE)
            .find(input)?.let { m ->
                return OfflineOutcome(true, "open_app", actionEngine.openApp(m.groupValues[1]))
            }
        Regex("""^(.+?)\s+(?:kholo|open karo|chalu karo)$""", RegexOption.IGNORE_CASE)
            .find(input)?.let { m ->
                return OfflineOutcome(true, "open_app", actionEngine.openApp(m.groupValues[1]))
            }

        return OfflineOutcome(
            handled = false,
            toolName = "offline_parser",
            result = ActionExecutionResult(
                success = false,
                summary = "Offline mode couldn't match \"$input\". Add a free Gemini API key in Settings for full natural-language AI control, or use commands like 'Call Mom', 'Open WhatsApp', 'Play Arijit on YouTube', 'Set timer for 5 minutes'."
            )
        )
    }

    private fun stripWakeWord(text: String): String {
        return text.trim().replace(
            Regex("""^(?:hey|ok|hi|hello)?\s*jarvis[\s,:\-]*""", RegexOption.IGNORE_CASE),
            ""
        ).trim()
    }
}
