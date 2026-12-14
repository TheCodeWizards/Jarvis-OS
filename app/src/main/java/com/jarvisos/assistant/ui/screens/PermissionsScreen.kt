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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvisos.assistant.model.PermissionStatusSnapshot
import com.jarvisos.assistant.ui.theme.JarvisColors

@Composable
fun PermissionsScreen(
    snapshot: PermissionStatusSnapshot,
    onRequestRuntimePermissions: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRefreshStatus: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "SYSTEM PERMISSIONS",
                    color = JarvisColors.Cyan,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "${snapshot.grantedCount}/${snapshot.totalCount} capabilities active",
                    color = JarvisColors.TextMuted,
                    fontSize = 13.sp
                )
            }
            OutlinedButton(
                onClick = onRefreshStatus,
                border = BorderStroke(1.dp, JarvisColors.Border)
            ) {
                Text("Refresh", color = JarvisColors.Cyan, fontSize = 12.sp)
            }
        }

        // Runtime Permissions Bundle
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = JarvisColors.Surface,
            border = BorderStroke(1.dp, JarvisColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "1. Core Android Permissions",
                    color = JarvisColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                PermissionRow("Microphone (RECORD_AUDIO)", "Speech recognition for English & Hindi", snapshot.recordAudio)
                PermissionRow("Direct Calls (CALL_PHONE)", "Place phone calls without dialer confirmation", snapshot.callPhone)
                PermissionRow("Contacts (READ_CONTACTS)", "Match spoken contact names & WhatsApp numbers", snapshot.readContacts)
                PermissionRow("Notifications (POST_NOTIFICATIONS)", "Keep Floating HUD foreground service alive", snapshot.postNotifications)

                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onRequestRuntimePermissions,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisColors.Cyan,
                        contentColor = JarvisColors.Background
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Grant Runtime Permissions", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Floating Overlay Permission
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = JarvisColors.Surface,
            border = BorderStroke(1.dp, JarvisColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PermissionRow(
                    title = "2. Floating HUD Overlay",
                    subtitle = "Allows Jarvis orb to float over YouTube, WhatsApp & Play Store",
                    granted = snapshot.overlayWindow
                )
                OutlinedButton(
                    onClick = onOpenOverlaySettings,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, JarvisColors.Cyan)
                ) {
                    Text(
                        text = if (snapshot.overlayWindow) "Overlay Enabled (Manage)" else "Enable Display Over Other Apps",
                        color = JarvisColors.Cyan
                    )
                }
            }
        }

        // Android 13+ Sideload Restricted Settings Helper
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = JarvisColors.SurfaceElevated,
            border = BorderStroke(1.dp, JarvisColors.Amber.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = JarvisColors.Amber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "3. Android 13+ Sideload Helper",
                        color = JarvisColors.Amber,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                Text(
                    text = "Because Jarvis-OS is sideloaded, Android 13+ locks Accessibility until you allow restricted settings:\n" +
                        "1. Tap 'Open App Info' below.\n" +
                        "2. Tap the 3-dot menu (⋮) in the top-right corner.\n" +
                        "3. Select 'Allow restricted settings', then return and enable Accessibility.",
                    color = JarvisColors.TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Button(
                    onClick = onOpenAppInfoSettings,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisColors.Amber,
                        contentColor = JarvisColors.Background
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Open App Info (Allow Restricted Settings)", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Accessibility Service
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = JarvisColors.Surface,
            border = BorderStroke(1.dp, JarvisColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PermissionRow(
                    title = "4. Device Control Accessibility Service",
                    subtitle = "Reads active screens, taps Install/Send/Play, scrolls & types text",
                    granted = snapshot.accessibilityEnabled
                )
                Button(
                    onClick = onOpenAccessibilitySettings,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (snapshot.accessibilityEnabled) JarvisColors.Emerald else JarvisColors.Cyan,
                        contentColor = JarvisColors.Background
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (snapshot.accessibilityEnabled) {
                            "Accessibility Active (Open Settings)"
                        } else {
                            "Enable Jarvis-OS Accessibility"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, subtitle: String, granted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (granted) JarvisColors.Emerald else JarvisColors.Amber,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = JarvisColors.TextPrimary,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp
            )
            Text(
                text = subtitle,
                color = JarvisColors.TextMuted,
                fontSize = 11.sp
            )
        }
    }
}
