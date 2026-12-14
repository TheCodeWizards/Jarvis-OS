package com.jarvisos.assistant.actions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.jarvisos.assistant.accessibility.DeviceControlAccessibilityService
import com.jarvisos.assistant.model.ActionExecutionResult
import java.net.URLEncoder

class PhoneActionEngine(private val context: Context) {

    data class ContactMatch(
        val displayName: String,
        val phoneNumber: String
    )

    fun makePhoneCall(contactNameOrNumber: String): ActionExecutionResult {
        val raw = contactNameOrNumber.trim()
        if (raw.isEmpty()) {
            return ActionExecutionResult(false, "No contact name or phone number provided.")
        }

        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val digitsOnly = raw.filter { it.isDigit() || it == '+' }
        val isDirectNumber = digitsOnly.length >= 3 && raw.count { it.isLetter() } == 0

        val resolvedContact: ContactMatch? = if (isDirectNumber) {
            ContactMatch(raw, digitsOnly)
        } else {
            findBestContact(raw)
        }

        if (resolvedContact == null) {
            return ActionExecutionResult(
                success = false,
                summary = "Could not find a contact matching \"$raw\". Check Contacts permission or exact name."
            )
        }

        val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:${Uri.encode(resolvedContact.phoneNumber)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return try {
            context.startActivity(intent)
            if (hasCallPerm) {
                ActionExecutionResult(
                    success = true,
                    summary = "Calling ${resolvedContact.displayName} (${resolvedContact.phoneNumber}).",
                    data = mapOf(
                        "contact" to resolvedContact.displayName,
                        "number" to resolvedContact.phoneNumber
                    )
                )
            } else {
                ActionExecutionResult(
                    success = true,
                    summary = "Opened dialer for ${resolvedContact.displayName} (grant CALL_PHONE for direct calling)."
                )
            }
        } catch (e: Exception) {
            ActionExecutionResult(false, "Failed to start call: ${e.message}")
        }
    }

    fun findBestContact(query: String): ContactMatch? {
        val hasContactsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasContactsPerm) return null

        val needle = query.trim().lowercase()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        var exactMatch: ContactMatch? = null
        var prefixMatch: ContactMatch? = null
        var containsMatch: ContactMatch? = null

        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx)?.trim().orEmpty()
                val number = cursor.getString(numIdx)?.trim().orEmpty()
                if (name.isEmpty() || number.isEmpty()) continue

                val lower = name.lowercase()
                when {
                    lower == needle -> {
                        exactMatch = ContactMatch(name, number)
                        break
                    }
                    lower.startsWith(needle) && prefixMatch == null -> {
                        prefixMatch = ContactMatch(name, number)
                    }
                    lower.contains(needle) && containsMatch == null -> {
                        containsMatch = ContactMatch(name, number)
                    }
                    else -> {
                        // Also match individual words (e.g., "mom" vs "Mom Home" or "Rahul Sharma")
                        val tokens = lower.split(" ", "-", "_")
                        if (tokens.any { it == needle || it.startsWith(needle) } && containsMatch == null) {
                            containsMatch = ContactMatch(name, number)
                        }
                    }
                }
            }
        }
        return exactMatch ?: prefixMatch ?: containsMatch
    }

    fun searchYouTube(query: String, autoPlayFirst: Boolean = true): ActionExecutionResult {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            return ActionExecutionResult(false, "YouTube search query cannot be empty.")
        }

        val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
        val ytInstalled = isPackageInstalled("com.google.android.youtube")

        val intent = if (ytInstalled) {
            Intent(Intent.ACTION_SEARCH).apply {
                setPackage("com.google.android.youtube")
                putExtra("query", cleanQuery)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=$encoded")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            if (autoPlayFirst && ytInstalled) {
                DeviceControlAccessibilityService.getInstance()?.scheduleYouTubeTopVideoClick()
            }
            val autoMsg = if (autoPlayFirst && ytInstalled && DeviceControlAccessibilityService.getInstance() != null) {
                " and auto-playing the top result"
            } else {
                ""
            }
            ActionExecutionResult(
                success = true,
                summary = "Searching YouTube for \"$cleanQuery\"$autoMsg."
            )
        } catch (e: Exception) {
            // Fallback to browser URL if YouTube ACTION_SEARCH fails on some builds
            try {
                val webIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=$encoded")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(webIntent)
                ActionExecutionResult(true, "Opened YouTube search in browser for \"$cleanQuery\".")
            } catch (ex: Exception) {
                ActionExecutionResult(false, "Failed to launch YouTube: ${ex.message}")
            }
        }
    }

    fun webSearch(query: String): ActionExecutionResult {
        val clean = query.trim()
        if (clean.isEmpty()) {
            return ActionExecutionResult(false, "Search query cannot be empty.")
        }
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val webSearchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra("query", clean)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(webSearchIntent)
            ActionExecutionResult(true, "Searching the web for \"$clean\".")
        } catch (_: Exception) {
            try {
                val browserIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=$encoded")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(browserIntent)
                ActionExecutionResult(true, "Opened Google search for \"$clean\".")
            } catch (e: Exception) {
                ActionExecutionResult(false, "Failed to open web search: ${e.message}")
            }
        }
    }

    fun openApp(appNameOrPackage: String): ActionExecutionResult {
        val raw = appNameOrPackage.trim()
        if (raw.isEmpty()) {
            return ActionExecutionResult(false, "No app name specified.")
        }

        val pm = context.packageManager

        // Check direct package name first
        if (raw.contains(".")) {
            pm.getLaunchIntentForPackage(raw)?.let { launch ->
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return ActionExecutionResult(true, "Launched $raw.")
            }
        }

        val aliasPackage = APP_ALIASES[raw.lowercase()]
        if (aliasPackage != null) {
            pm.getLaunchIntentForPackage(aliasPackage)?.let { launch ->
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return ActionExecutionResult(true, "Opened $raw.")
            }
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = pm.queryIntentActivities(launcherIntent, 0)
        val needle = raw.lowercase()

        val exact = activities.firstOrNull {
            it.loadLabel(pm).toString().trim().lowercase() == needle
        }
        val startsWith = activities.firstOrNull {
            it.loadLabel(pm).toString().trim().lowercase().startsWith(needle)
        }
        val contains = activities.firstOrNull {
            it.loadLabel(pm).toString().trim().lowercase().contains(needle)
        }

        val match = exact ?: startsWith ?: contains
            ?: return ActionExecutionResult(false, "App \"$raw\" is not installed on this device.")

        val pkg = match.activityInfo.packageName
        val label = match.loadLabel(pm).toString()
        val launchIntent = pm.getLaunchIntentForPackage(pkg)
            ?: return ActionExecutionResult(false, "Cannot launch $label ($pkg).")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return ActionExecutionResult(true, "Opened $label.")
    }

    fun setAlarm(hour: Int, minute: Int, label: String = "Jarvis Alarm"): ActionExecutionResult {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, h)
            putExtra(AlarmClock.EXTRA_MINUTES, m)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Jarvis Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            ActionExecutionResult(
                true,
                String.format("Alarm set for %02d:%02d (%s).", h, m, label.ifBlank { "Jarvis Alarm" })
            )
        } catch (e: Exception) {
            ActionExecutionResult(false, "Failed to set alarm: ${e.message}")
        }
    }

    fun setTimer(seconds: Int, label: String = "Jarvis Timer"): ActionExecutionResult {
        val secs = seconds.coerceAtLeast(1)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, secs)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Jarvis Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            val mins = secs / 60
            val rem = secs % 60
            val readable = if (mins > 0 && rem == 0) "$mins minute(s)" else "$secs second(s)"
            ActionExecutionResult(true, "Timer started for $readable.")
        } catch (e: Exception) {
            ActionExecutionResult(false, "Failed to set timer: ${e.message}")
        }
    }

    fun openSystemPanel(panel: String): ActionExecutionResult {
        val key = panel.trim().lowercase()
        val intent = when (key) {
            "wifi", "wi-fi" -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_WIFI)
            } else {
                Intent(Settings.ACTION_WIFI_SETTINGS)
            }
            "internet", "network", "data" -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            } else {
                Intent(Settings.ACTION_WIRELESS_SETTINGS)
            }
            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "volume", "sound" -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_VOLUME)
            } else {
                Intent(Settings.ACTION_SOUND_SETTINGS)
            }
            "display", "brightness" -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            "location", "gps" -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return try {
            context.startActivity(intent)
            ActionExecutionResult(true, "Opened $key settings panel.")
        } catch (e: Exception) {
            ActionExecutionResult(false, "Could not open $key settings: ${e.message}")
        }
    }

    fun installAppFromPlayStore(appName: String): ActionExecutionResult {
        val clean = appName.trim()
        if (clean.isEmpty()) {
            return ActionExecutionResult(false, "App name to install cannot be empty.")
        }
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://search?q=$encoded&c=apps")
        ).apply {
            setPackage("com.android.vending")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            val service = DeviceControlAccessibilityService.getInstance()
            service?.scheduleAutoClick(
                targetPackages = setOf("com.android.vending"),
                labelCandidates = listOf("Install"),
                initialDelayMs = 1800L,
                timeoutMs = 9000L
            )
            val note = if (service != null) {
                " Accessibility will auto-tap Install when visible."
            } else {
                " Enable Accessibility for auto-install."
            }
            ActionExecutionResult(true, "Opened Play Store for \"$clean\".$note")
        } catch (e: Exception) {
            ActionExecutionResult(false, "Failed to open Play Store: ${e.message}")
        }
    }

    fun sendWhatsAppMessage(contactNameOrNumber: String, message: String): ActionExecutionResult {
        val rawContact = contactNameOrNumber.trim()
        val cleanMsg = message.trim()
        if (rawContact.isEmpty() || cleanMsg.isEmpty()) {
            return ActionExecutionResult(false, "Both contact and message are required for WhatsApp.")
        }

        val digits = rawContact.filter { it.isDigit() }
        val resolvedNumber = if (digits.length >= 8 && rawContact.count { it.isLetter() } == 0) {
            digits
        } else {
            findBestContact(rawContact)?.phoneNumber?.filter { it.isDigit() }
        }

        if (resolvedNumber.isNullOrBlank()) {
            return ActionExecutionResult(
                false,
                "Could not resolve a phone number for \"$rawContact\" to open WhatsApp chat."
            )
        }

        // Normalize 10-digit Indian local numbers if no country code provided
        val formattedNumber = if (resolvedNumber.length == 10) "91$resolvedNumber" else resolvedNumber
        val encodedText = URLEncoder.encode(cleanMsg, "UTF-8")
        val waUri = Uri.parse("https://api.whatsapp.com/send?phone=$formattedNumber&text=$encodedText")
        val intent = Intent(Intent.ACTION_VIEW, waUri).apply {
            if (isPackageInstalled("com.whatsapp")) {
                setPackage("com.whatsapp")
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            val service = DeviceControlAccessibilityService.getInstance()
            service?.scheduleAutoClick(
                targetPackages = setOf("com.whatsapp", "com.whatsapp.w4b"),
                labelCandidates = listOf("Send"),
                viewIdCandidates = listOf("com.whatsapp:id/send", "send"),
                initialDelayMs = 1500L,
                timeoutMs = 7000L
            )
            val suffix = if (service != null) {
                " Auto-clicking Send."
            } else {
                " Tap Send in WhatsApp (enable Accessibility for auto-send)."
            }
            ActionExecutionResult(true, "Prepared WhatsApp message to $rawContact.$suffix")
        } catch (e: Exception) {
            ActionExecutionResult(false, "Failed to open WhatsApp: ${e.message}")
        }
    }

    fun uiReadScreen(): ActionExecutionResult {
        val service = DeviceControlAccessibilityService.getInstance()
            ?: return ActionExecutionResult(
                false,
                "Accessibility Service is not active. Enable Jarvis-OS in Accessibility settings first."
            )
        val dump = service.dumpScreenSummary()
        return ActionExecutionResult(true, dump, mapOf("screen_tree" to dump))
    }

    fun uiClickNode(targetTextOrDesc: String?, viewId: String?): ActionExecutionResult {
        val service = DeviceControlAccessibilityService.getInstance()
            ?: return ActionExecutionResult(false, "Accessibility Service is not active.")
        val ok = service.findAndClick(targetTextOrDesc, viewId)
        val target = targetTextOrDesc?.takeIf { it.isNotBlank() } ?: viewId.orEmpty()
        return if (ok) {
            ActionExecutionResult(true, "Clicked \"$target\".")
        } else {
            ActionExecutionResult(false, "Could not find clickable node matching \"$target\" on current screen.")
        }
    }

    fun uiTypeText(fieldHint: String?, text: String): ActionExecutionResult {
        val service = DeviceControlAccessibilityService.getInstance()
            ?: return ActionExecutionResult(false, "Accessibility Service is not active.")
        val ok = service.findAndType(fieldHint, text)
        return if (ok) {
            ActionExecutionResult(true, "Typed \"$text\" into active input field.")
        } else {
            ActionExecutionResult(false, "No editable input field found on the current screen.")
        }
    }

    fun uiScroll(direction: String): ActionExecutionResult {
        val service = DeviceControlAccessibilityService.getInstance()
            ?: return ActionExecutionResult(false, "Accessibility Service is not active.")
        val ok = service.scroll(direction)
        return if (ok) {
            ActionExecutionResult(true, "Scrolled $direction.")
        } else {
            ActionExecutionResult(false, "Could not scroll $direction on this screen.")
        }
    }

    fun uiGlobalAction(action: String): ActionExecutionResult {
        val service = DeviceControlAccessibilityService.getInstance()
            ?: return ActionExecutionResult(false, "Accessibility Service is not active.")
        val ok = service.performGlobal(action)
        return if (ok) {
            ActionExecutionResult(true, "Executed global action: $action.")
        } else {
            ActionExecutionResult(false, "Unknown or failed global action: $action.")
        }
    }

    private fun isPackageInstalled(pkg: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private val APP_ALIASES = mapOf(
            "whatsapp" to "com.whatsapp",
            "youtube" to "com.google.android.youtube",
            "play store" to "com.android.vending",
            "playstore" to "com.android.vending",
            "chrome" to "com.android.chrome",
            "maps" to "com.google.android.apps.maps",
            "google maps" to "com.google.android.apps.maps",
            "gmail" to "com.google.android.gm",
            "instagram" to "com.instagram.android",
            "spotify" to "com.spotify.music",
            "settings" to "com.android.settings",
            "telegram" to "org.telegram.messenger"
        )
    }
}
