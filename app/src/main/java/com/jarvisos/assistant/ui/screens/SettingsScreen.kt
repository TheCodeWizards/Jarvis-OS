package com.jarvisos.assistant.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvisos.assistant.config.JarvisSettings
import com.jarvisos.assistant.config.Secrets
import com.jarvisos.assistant.config.SettingsRepository
import com.jarvisos.assistant.ui.theme.JarvisColors

@Composable
fun SettingsScreen(
    settings: JarvisSettings,
    onSaveApiKey: (String) -> Unit,
    onSaveModelName: (String) -> Unit,
    onUpdateLocale: (String) -> Unit,
    onUpdateTts: (Boolean) -> Unit
) {
    var apiKeyDraft by remember(settings.apiKey) {
        mutableStateOf(
            if (settings.apiKey == Secrets.PLACEHOLDER_API_KEY) "" else settings.apiKey
        )
    }
    var modelDraft by remember(settings.modelName) { mutableStateOf(settings.modelName) }
    var showKey by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "AI & VOICE SETTINGS",
            color = JarvisColors.Cyan,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )

        // Gemini Free Tier Configuration Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = JarvisColors.Surface,
            border = BorderStroke(1.dp, JarvisColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Google AI Studio Free Key",
                    color = JarvisColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                Text(
                    text = "Paste your free Gemini API key from aistudio.google.com/apikey. Stored locally on your device — no recompiling needed. Without a key, Jarvis automatically uses its offline regex parser.",
                    color = JarvisColors.TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = {
                        apiKeyDraft = it
                        savedBanner = false
                    },
                    label = { Text("Gemini API Key (AIza...)", color = JarvisColors.TextMuted) },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle key visibility",
                                tint = JarvisColors.TextMuted
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisColors.Cyan,
                        unfocusedBorderColor = JarvisColors.Border,
                        focusedTextColor = JarvisColors.TextPrimary,
                        unfocusedTextColor = JarvisColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = modelDraft,
                    onValueChange = {
                        modelDraft = it
                        savedBanner = false
                    },
                    label = { Text("Gemini Model ID", color = JarvisColors.TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisColors.Cyan,
                        unfocusedBorderColor = JarvisColors.Border,
                        focusedTextColor = JarvisColors.TextPrimary,
                        unfocusedTextColor = JarvisColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        onSaveApiKey(apiKeyDraft)
                        onSaveModelName(modelDraft)
                        savedBanner = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisColors.Cyan,
                        contentColor = JarvisColors.Background
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save Configuration", fontWeight = FontWeight.Bold)
                }

                if (savedBanner) {
                    Text(
                        text = "✓ Saved to device preferences.",
                        color = JarvisColors.Emerald,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Speech Recognition & TTS Settings
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = JarvisColors.Surface,
            border = BorderStroke(1.dp, JarvisColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Speech & Voice Feedback",
                    color = JarvisColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                Text(
                    text = "Speech Recognition Language",
                    color = JarvisColors.TextMuted,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val locales = listOf(
                        SettingsRepository.LOCALE_EN_IN to "English (India)",
                        SettingsRepository.LOCALE_HI_IN to "Hindi / Hinglish",
                        SettingsRepository.LOCALE_EN_US to "English (US)"
                    )
                    locales.forEach { (code, label) ->
                        FilterChip(
                            selected = settings.recognitionLocale == code,
                            onClick = { onUpdateLocale(code) },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = JarvisColors.Cyan.copy(alpha = 0.22f),
                                selectedLabelColor = JarvisColors.Cyan,
                                labelColor = JarvisColors.TextMuted
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Spoken TTS Confirmations",
                            color = JarvisColors.TextPrimary,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Jarvis verbally confirms executed actions",
                            color = JarvisColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = settings.ttsEnabled,
                        onCheckedChange = onUpdateTts,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = JarvisColors.Background,
                            checkedTrackColor = JarvisColors.Cyan
                        )
                    )
                }
            }
        }

        // Registered Function Tools Reference
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = JarvisColors.Surface,
            border = BorderStroke(1.dp, JarvisColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Active Gemini Function Tools (14)",
                    color = JarvisColors.Emerald,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                val toolsSummary = listOf(
                    "make_phone_call — ContactsContract lookup + ACTION_CALL",
                    "search_youtube — YouTube search + Accessibility auto-play",
                    "web_search — Google Search intent",
                    "open_app — Launch any installed package/app",
                    "set_alarm / set_timer — Native AlarmClock actions",
                    "open_system_panel — Wi-Fi, Bluetooth, Volume, Display",
                    "install_app_from_play_store — Open + auto-tap Install",
                    "send_whatsapp_message — Pre-fill + auto-tap Send",
                    "ui_read_screen / ui_click_node / ui_type_text / ui_scroll / ui_global_action"
                )
                toolsSummary.forEach { item ->
                    Text(
                        text = "• $item",
                        color = JarvisColors.TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
