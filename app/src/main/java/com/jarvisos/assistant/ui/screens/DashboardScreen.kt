package com.jarvisos.assistant.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvisos.assistant.config.JarvisSettings
import com.jarvisos.assistant.config.SettingsRepository
import com.jarvisos.assistant.model.CommandLogEntry
import com.jarvisos.assistant.model.LogEntryType
import com.jarvisos.assistant.ui.theme.JarvisColors

@Composable
fun DashboardScreen(
    settings: JarvisSettings,
    logs: List<CommandLogEntry>,
    isListening: Boolean,
    isProcessing: Boolean,
    partialTranscript: String,
    rmsLevel: Float,
    accessibilityRunning: Boolean,
    overlayActive: Boolean,
    onToggleListening: () -> Unit,
    onSubmitCommand: (String) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onCycleLocale: () -> Unit,
    onClearLogs: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisColors.Background)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Status telemetry header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "JARVIS-OS",
                    color = JarvisColors.Cyan,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = 1.5.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        label = if (settings.hasValidApiKey) "GEMINI 2.5 FLASH" else "OFFLINE ROUTER",
                        active = settings.hasValidApiKey
                    )
                    StatusPill(
                        label = if (accessibilityRunning) "UI CONTROL ON" else "UI CONTROL OFF",
                        active = accessibilityRunning
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = JarvisColors.SurfaceElevated,
                    border = BorderStroke(1.dp, JarvisColors.Border),
                    modifier = Modifier.clickable { onCycleLocale() }
                ) {
                    Text(
                        text = when (settings.recognitionLocale) {
                            SettingsRepository.LOCALE_HI_IN -> "HI-IN"
                            SettingsRepository.LOCALE_EN_US -> "EN-US"
                            else -> "EN-IN"
                        },
                        color = JarvisColors.Cyan,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = { onToggleOverlay(!overlayActive) },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (overlayActive) JarvisColors.Cyan.copy(alpha = 0.18f)
                            else JarvisColors.SurfaceElevated
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = "Toggle Floating Overlay",
                        tint = if (overlayActive) JarvisColors.Cyan else JarvisColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onClearLogs) {
                    Icon(
                        imageVector = Icons.Default.ClearAll,
                        contentDescription = "Clear Log",
                        tint = JarvisColors.TextMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Always-On Floating HUD + "Hey Jarvis" Wake Word Quick Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = if (overlayActive && settings.wakeWordEnabled) {
                Color(0xFF0B2228)
            } else {
                JarvisColors.Surface
            },
            border = BorderStroke(
                1.dp,
                if (overlayActive) JarvisColors.Cyan.copy(alpha = 0.55f) else JarvisColors.Border
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (overlayActive) "Floating HUD Active Over Apps" else "Display Over All Apps + \"Hey Jarvis\"",
                        color = if (overlayActive) JarvisColors.Cyan else JarvisColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = when {
                            overlayActive && settings.wakeWordEnabled -> "Listening hands-free for \"Hey Jarvis ...\""
                            overlayActive -> "Overlay visible (Hey Jarvis paused)"
                            else -> "Tap to float Jarvis orb & listen everywhere"
                        },
                        color = JarvisColors.TextMuted,
                        fontSize = 11.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (overlayActive) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (settings.wakeWordEnabled) JarvisColors.Emerald else JarvisColors.SurfaceElevated,
                            modifier = Modifier.clickable { onToggleWakeWord(!settings.wakeWordEnabled) }
                        ) {
                            Text(
                                text = if (settings.wakeWordEnabled) "HEY ON" else "HEY OFF",
                                color = if (settings.wakeWordEnabled) JarvisColors.Background else JarvisColors.TextMuted,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (overlayActive) JarvisColors.Coral.copy(alpha = 0.2f) else JarvisColors.Cyan,
                        modifier = Modifier.clickable { onToggleOverlay(!overlayActive) }
                    ) {
                        Text(
                            text = if (overlayActive) "STOP HUD" else "START HUD",
                            color = if (overlayActive) JarvisColors.Coral else JarvisColors.Background,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Interactive Voice Orb Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = JarvisColors.Surface,
            border = BorderStroke(1.dp, JarvisColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                VoiceOrbButton(
                    isListening = isListening,
                    isProcessing = isProcessing,
                    rmsLevel = rmsLevel,
                    onClick = onToggleListening
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = when {
                        isProcessing -> "Executing via Gemini Brain..."
                        isListening && partialTranscript.isNotBlank() -> partialTranscript
                        isListening -> "Listening (${settings.recognitionLocale})... Speak now"
                        else -> "Tap orb to speak (English / Hindi / Hinglish)"
                    },
                    color = if (isListening) JarvisColors.Cyan else JarvisColors.TextMuted,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick command chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val quickCommands = listOf(
                "Read screen",
                "Play Arijit Singh on YouTube",
                "Open WhatsApp",
                "Set timer for 5 minutes",
                "Open Wi-Fi settings",
                "Install Spotify from Play Store"
            )
            quickCommands.forEach { cmd ->
                AssistChip(
                    onClick = { onSubmitCommand(cmd) },
                    label = {
                        Text(
                            text = cmd,
                            fontSize = 12.sp,
                            color = JarvisColors.TextPrimary
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = JarvisColors.SurfaceElevated
                    ),
                    border = BorderStroke(1.dp, JarvisColors.Border)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Telemetry Log Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(logs, key = { it.id }) { entry ->
                CommandLogCard(entry)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bottom Text Command Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = "Type a command (e.g. Mummy ko call karo)...",
                        color = JarvisColors.TextMuted,
                        fontSize = 13.sp
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (inputText.isNotBlank()) {
                            onSubmitCommand(inputText)
                            inputText = ""
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JarvisColors.Cyan,
                    unfocusedBorderColor = JarvisColors.Border,
                    focusedContainerColor = JarvisColors.Surface,
                    unfocusedContainerColor = JarvisColors.Surface,
                    focusedTextColor = JarvisColors.TextPrimary,
                    unfocusedTextColor = JarvisColors.TextPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (inputText.isNotBlank()) {
                        onSubmitCommand(inputText)
                        inputText = ""
                    }
                },
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(JarvisColors.Cyan)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send Command",
                    tint = JarvisColors.Background
                )
            }
        }
    }
}

@Composable
private fun StatusPill(label: String, active: Boolean) {
    val dotColor = if (active) JarvisColors.Emerald else JarvisColors.Amber
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(JarvisColors.SurfaceElevated)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            color = JarvisColors.TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun VoiceOrbButton(
    isListening: Boolean,
    isProcessing: Boolean,
    rmsLevel: Float,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orbPulse")
    val idlePulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idlePulse"
    )
    val rmsScale by animateFloatAsState(
        targetValue = if (isListening) 1.05f + (rmsLevel * 0.25f) else idlePulse,
        animationSpec = tween(120),
        label = "rmsScale"
    )

    val ringColor = when {
        isProcessing -> JarvisColors.Emerald
        isListening -> JarvisColors.Cyan
        else -> JarvisColors.CyanDim
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(104.dp)
            .scale(rmsScale)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = 0.30f),
                        JarvisColors.SurfaceElevated
                    )
                )
            )
            .border(width = 2.dp, color = ringColor, shape = CircleShape)
            .clickable { onClick() }
    ) {
        when {
            isProcessing -> CircularProgressIndicator(
                color = JarvisColors.Emerald,
                strokeWidth = 3.dp,
                modifier = Modifier.size(34.dp)
            )
            isListening -> Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = "Listening",
                tint = JarvisColors.Cyan,
                modifier = Modifier.size(38.dp)
            )
            else -> Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = "Tap to speak",
                tint = JarvisColors.Cyan,
                modifier = Modifier.size(36.dp)
            )
        }
    }
}

@Composable
private fun CommandLogCard(entry: CommandLogEntry) {
    val accent = when (entry.type) {
        LogEntryType.USER -> JarvisColors.Cyan
        LogEntryType.TOOL_CALL -> JarvisColors.Emerald
        LogEntryType.ASSISTANT -> Color(0xFF38BDF8)
        LogEntryType.SYSTEM_ERROR -> JarvisColors.Coral
    }
    val bg = when (entry.type) {
        LogEntryType.USER -> JarvisColors.SurfaceElevated
        LogEntryType.TOOL_CALL -> Color(0xFF0C1D1A)
        LogEntryType.ASSISTANT -> JarvisColors.Surface
        LogEntryType.SYSTEM_ERROR -> Color(0xFF241016)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = entry.title,
                color = accent,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = entry.body,
                color = JarvisColors.TextPrimary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}
