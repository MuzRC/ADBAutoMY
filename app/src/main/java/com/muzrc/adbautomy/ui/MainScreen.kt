package com.muzrc.adbautomy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.muzrc.adbautomy.ui.components.ActivityLogCard
import com.muzrc.adbautomy.ui.components.AutomationControlCard
import com.muzrc.adbautomy.ui.components.DevGuardCoopCard
import com.muzrc.adbautomy.ui.components.HeroConnectionCard
import com.muzrc.adbautomy.ui.components.PermissionHealthCard
import com.muzrc.adbautomy.ui.components.TopHeaderBar
import com.muzrc.adbautomy.ui.theme.LocalAdbPalette

@Composable
fun MainScreen(
    state: MainUiState,
    snackbarHostState: SnackbarHostState,
    onToggleService: () -> Unit,
    onToggleTheme: () -> Unit,
    onCopyConnect: (String) -> Unit,
    onRescanPort: () -> Unit,
    onManualToggleAdb: () -> Unit,
    onAutoEnableChanged: (Boolean) -> Unit,
    onAutoStartBootChanged: (Boolean) -> Unit,
    onAutoStartShizukuChanged: (Boolean) -> Unit,
    onSaveShizukuToken: (String) -> Unit,
    onPasteShizukuToken: () -> String,
    onTestShizukuStart: () -> Unit,
    onStartBankPause: () -> Unit,
    onResumeNow: () -> Unit,
    onOpenDevGuard: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onCopyGrantCommand: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRequestNotifications: () -> Unit,
    onClearLogs: () -> Unit,
    updaterSlot: (@Composable () -> Unit)? = null
) {
    val palette = LocalAdbPalette.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isWideTablet = screenWidthDp >= 720

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = palette.bgTop,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = palette.cardElevated,
                    contentColor = palette.textPrimary,
                    actionColor = palette.accent
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.bgTop, palette.bgBottom)
                    )
                )
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "header") {
                    TopHeaderBar(
                        versionName = state.versionName,
                        isServiceRunning = state.isServiceRunning,
                        isDarkTheme = state.isDarkTheme,
                        onToggleService = onToggleService,
                        onToggleTheme = onToggleTheme
                    )
                }

                if (isWideTablet) {
                    item(key = "tablet_columns") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1.05f),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                HeroConnectionCard(
                                    state = state,
                                    onCopyConnect = onCopyConnect,
                                    onRescanPort = onRescanPort,
                                    onManualToggleAdb = onManualToggleAdb
                                )
                                DevGuardCoopCard(
                                    state = state,
                                    onStartBankPause = onStartBankPause,
                                    onResumeNow = onResumeNow,
                                    onOpenDevGuard = onOpenDevGuard,
                                    onOpenDeveloperOptions = onOpenDeveloperOptions
                                )
                                updaterSlot?.invoke()
                            }

                            Column(
                                modifier = Modifier.weight(0.95f),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                AutomationControlCard(
                                    state = state,
                                    onAutoEnableChanged = onAutoEnableChanged,
                                    onAutoStartBootChanged = onAutoStartBootChanged,
                                    onAutoStartShizukuChanged = onAutoStartShizukuChanged,
                                    onSaveShizukuToken = onSaveShizukuToken,
                                    onPasteShizukuToken = onPasteShizukuToken,
                                    onTestShizukuStart = onTestShizukuStart
                                )
                                PermissionHealthCard(
                                    state = state,
                                    onCopyGrantCommand = onCopyGrantCommand,
                                    onOpenBatterySettings = onOpenBatterySettings,
                                    onRequestNotifications = onRequestNotifications
                                )
                                ActivityLogCard(
                                    logs = state.logs,
                                    onClearLogs = onClearLogs
                                )
                            }
                        }
                    }
                } else {
                    item(key = "hero") {
                        HeroConnectionCard(
                            state = state,
                            onCopyConnect = onCopyConnect,
                            onRescanPort = onRescanPort,
                            onManualToggleAdb = onManualToggleAdb
                        )
                    }
                    item(key = "automation") {
                        AutomationControlCard(
                            state = state,
                            onAutoEnableChanged = onAutoEnableChanged,
                            onAutoStartBootChanged = onAutoStartBootChanged,
                            onAutoStartShizukuChanged = onAutoStartShizukuChanged,
                            onSaveShizukuToken = onSaveShizukuToken,
                            onPasteShizukuToken = onPasteShizukuToken,
                            onTestShizukuStart = onTestShizukuStart
                        )
                    }
                    item(key = "devguard") {
                        DevGuardCoopCard(
                            state = state,
                            onStartBankPause = onStartBankPause,
                            onResumeNow = onResumeNow,
                            onOpenDevGuard = onOpenDevGuard,
                            onOpenDeveloperOptions = onOpenDeveloperOptions
                        )
                    }
                    if (updaterSlot != null) {
                        item(key = "updater") {
                            updaterSlot()
                        }
                    }
                    item(key = "permissions") {
                        PermissionHealthCard(
                            state = state,
                            onCopyGrantCommand = onCopyGrantCommand,
                            onOpenBatterySettings = onOpenBatterySettings,
                            onRequestNotifications = onRequestNotifications
                        )
                    }
                    item(key = "logs") {
                        ActivityLogCard(
                            logs = state.logs,
                            onClearLogs = onClearLogs
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}
