package com.jarvisos.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvisos.assistant.config.SettingsRepository
import com.jarvisos.assistant.permissions.PermissionHelper
import com.jarvisos.assistant.ui.screens.DashboardScreen
import com.jarvisos.assistant.ui.screens.PermissionsScreen
import com.jarvisos.assistant.ui.screens.SettingsScreen
import com.jarvisos.assistant.ui.theme.JarvisColors
import com.jarvisos.assistant.ui.theme.JarvisOSTheme

class MainActivity : ComponentActivity() {

    private val viewModel: JarvisViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            JarvisOSTheme {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val permissions by viewModel.permissions.collectAsStateWithLifecycle()
                val logs by viewModel.logs.collectAsStateWithLifecycle()
                val isListening by viewModel.isListening.collectAsStateWithLifecycle()
                val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
                val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
                val rmsLevel by viewModel.rmsLevel.collectAsStateWithLifecycle()
                val accessibilityRunning by viewModel.accessibilityRunning.collectAsStateWithLifecycle()
                val overlayActive by viewModel.overlayActive.collectAsStateWithLifecycle()

                var selectedTab by rememberSaveable { mutableIntStateOf(0) }

                val runtimePermissionsLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    viewModel.refreshPermissions()
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshPermissions()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                Scaffold(
                    containerColor = JarvisColors.Background,
                    bottomBar = {
                        NavigationBar(containerColor = JarvisColors.Surface) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = {
                                    Icon(Icons.Default.GraphicEq, contentDescription = "HUD")
                                },
                                label = { Text("HUD") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = JarvisColors.Cyan,
                                    selectedTextColor = JarvisColors.Cyan,
                                    indicatorColor = JarvisColors.Cyan.copy(alpha = 0.14f),
                                    unselectedIconColor = JarvisColors.TextMuted,
                                    unselectedTextColor = JarvisColors.TextMuted
                                )
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (!permissions.allCoreGranted) {
                                                Badge(containerColor = JarvisColors.Amber)
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.Build, contentDescription = "Setup")
                                    }
                                },
                                label = { Text("Setup") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = JarvisColors.Cyan,
                                    selectedTextColor = JarvisColors.Cyan,
                                    indicatorColor = JarvisColors.Cyan.copy(alpha = 0.14f),
                                    unselectedIconColor = JarvisColors.TextMuted,
                                    unselectedTextColor = JarvisColors.TextMuted
                                )
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = {
                                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                                },
                                label = { Text("Settings") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = JarvisColors.Cyan,
                                    selectedTextColor = JarvisColors.Cyan,
                                    indicatorColor = JarvisColors.Cyan.copy(alpha = 0.14f),
                                    unselectedIconColor = JarvisColors.TextMuted,
                                    unselectedTextColor = JarvisColors.TextMuted
                                )
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (selectedTab) {
                            0 -> DashboardScreen(
                                settings = settings,
                                logs = logs,
                                isListening = isListening,
                                isProcessing = isProcessing,
                                partialTranscript = partialTranscript,
                                rmsLevel = rmsLevel,
                                accessibilityRunning = accessibilityRunning,
                                overlayActive = overlayActive,
                                onToggleListening = {
                                    if (!permissions.recordAudio) {
                                        runtimePermissionsLauncher.launch(
                                            PermissionHelper.requiredRuntimePermissions()
                                        )
                                    } else {
                                        viewModel.toggleListening()
                                    }
                                },
                                onSubmitCommand = viewModel::submitCommand,
                                onToggleOverlay = viewModel::toggleOverlay,
                                onToggleWakeWord = viewModel::toggleWakeWord,
                                onCycleLocale = {
                                    val next = when (settings.recognitionLocale) {
                                        SettingsRepository.LOCALE_EN_IN -> SettingsRepository.LOCALE_HI_IN
                                        SettingsRepository.LOCALE_HI_IN -> SettingsRepository.LOCALE_EN_US
                                        else -> SettingsRepository.LOCALE_EN_IN
                                    }
                                    viewModel.updateLocale(next)
                                },
                                onClearLogs = viewModel::clearLogs
                            )

                            1 -> PermissionsScreen(
                                snapshot = permissions,
                                onRequestRuntimePermissions = {
                                    runtimePermissionsLauncher.launch(
                                        PermissionHelper.requiredRuntimePermissions()
                                    )
                                },
                                onOpenOverlaySettings = viewModel::openOverlaySettings,
                                onOpenAppInfoSettings = viewModel::openAppInfoSettings,
                                onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                                onRefreshStatus = viewModel::refreshPermissions
                            )

                            else -> SettingsScreen(
                                settings = settings,
                                onSaveApiKey = viewModel::updateApiKey,
                                onSaveModelName = viewModel::updateModelName,
                                onUpdateLocale = viewModel::updateLocale,
                                onUpdateTts = viewModel::updateTtsEnabled
                            )
                        }
                    }
                }
            }
        }
    }
}
