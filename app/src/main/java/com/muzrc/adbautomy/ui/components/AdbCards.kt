package com.muzrc.adbautomy.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muzrc.adbautomy.data.ActivityLogEntry
import com.muzrc.adbautomy.data.LogLevel
import com.muzrc.adbautomy.ui.MainUiState
import com.muzrc.adbautomy.ui.theme.LocalAdbPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalAdbPalette.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .border(1.dp, borderColor ?: palette.cardBorder, shape)
            .padding(18.dp),
        content = content
    )
}

@Composable
fun TopHeaderBar(
    versionName: String,
    isServiceRunning: Boolean,
    isDarkTheme: Boolean,
    onToggleService: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val palette = LocalAdbPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "ADBAutoMY",
                    color = palette.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.3.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "v$versionName",
                        color = palette.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Text(
                text = "Auto Wireless Debugging • MuzRC",
                color = palette.textMuted,
                fontSize = 12.sp
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val statusColor = if (isServiceRunning) palette.success else palette.textMuted
            val statusBg = if (isServiceRunning) palette.successSoft else palette.cardElevated
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(statusBg)
                    .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleService)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Text(
                    text = if (isServiceRunning) "Servis Aktif" else "Servis Mati",
                    color = statusColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(palette.cardBg)
                    .border(1.dp, palette.cardBorder, CircleShape)
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Tukar Tema",
                    tint = palette.accent,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
fun HeroConnectionCard(
    state: MainUiState,
    onCopyConnect: (String) -> Unit,
    onRescanPort: () -> Unit,
    onManualToggleAdb: () -> Unit
) {
    val palette = LocalAdbPalette.current

    val statusText: String
    val statusColor: Color
    val statusSoft: Color
    when {
        !state.isWirelessSupported -> {
            statusText = "ANDROID < 11"
            statusColor = palette.warn
            statusSoft = palette.warnSoft
        }
        state.isPaused -> {
            statusText = "DIJEDA"
            statusColor = palette.devGuard
            statusSoft = palette.devGuardSoft
        }
        state.isAdbWifiEnabled && state.isWifiConnected -> {
            statusText = "AKTIF"
            statusColor = palette.success
            statusSoft = palette.successSoft
        }
        else -> {
            statusText = "MATI"
            statusColor = palette.textMuted
            statusSoft = palette.cardElevated
        }
    }

    val endpointDisplay = when {
        !state.isWifiConnected -> "Tiada sambungan Wi-Fi"
        !state.isAdbWifiEnabled -> "Wireless Debugging tidak aktif"
        state.discoveredEndpoint.isNotBlank() -> state.discoveredEndpoint
        state.isScanningPort -> "Mengimbas port mDNS..."
        state.localIpv4.isNotBlank() -> "${state.localIpv4}:(tekan Imbas)"
        else -> "Port belum ditemui"
    }

    val canCopy = state.isWifiConnected &&
        state.isAdbWifiEnabled &&
        state.discoveredEndpoint.isNotBlank()

    GlassCard(
        borderColor = if (state.isAdbWifiEnabled && state.isWifiConnected) {
            palette.success.copy(alpha = 0.45f)
        } else {
            palette.cardBorder
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "WIRELESS DEBUGGING",
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(statusSoft)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (state.isWifiConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = if (state.isWifiConnected) palette.accent else palette.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (state.isWifiConnected) {
                                    state.localIpv4.ifBlank { "Wi-Fi Aktif" }
                                } else {
                                    "Tiada Wi-Fi"
                                },
                                color = if (state.isWifiConnected) palette.textPrimary else palette.textMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onManualToggleAdb,
                enabled = state.isWirelessSupported && state.hasWriteSecureSettings,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (state.isAdbWifiEnabled) palette.danger.copy(alpha = 0.6f)
                    else palette.accent.copy(alpha = 0.6f)
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = null,
                    tint = if (state.isAdbWifiEnabled) palette.danger else palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.isAdbWifiEnabled) "Matikan" else "Hidupkan",
                    color = if (state.isAdbWifiEnabled) palette.danger else palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Kotak monospace alamat IP:Port
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.codeBoxBg)
                .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ARAHAN SAMBUNGAN PC / TERMUX",
                    color = palette.textMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                if (state.isScanningPort) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (canCopy) "adb connect $endpointDisplay" else endpointDisplay,
                color = if (canCopy) palette.accent else palette.textSecondary,
                fontSize = if (canCopy) 17.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onCopyConnect("adb connect ${state.discoveredEndpoint}") },
                enabled = canCopy,
                modifier = Modifier.weight(1.35f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = if (palette.isDark) Color(0xFF04131E) else Color.White
                ),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Salin adb connect",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = onRescanPort,
                enabled = state.isWifiConnected && state.isAdbWifiEnabled && !state.isScanningPort,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.cardBorder),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.isScanningPort) "Mengimbas..." else "Imbas Port",
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun AutomationControlCard(
    state: MainUiState,
    onAutoEnableChanged: (Boolean) -> Unit,
    onAutoStartBootChanged: (Boolean) -> Unit,
    onAutoStartShizukuChanged: (Boolean) -> Unit,
    onSaveShizukuToken: (String) -> Unit,
    onPasteShizukuToken: () -> String,
    onTestShizukuStart: () -> Unit
) {
    val palette = LocalAdbPalette.current
    var tokenInput by remember(state.shizukuAuthToken) {
        mutableStateOf(state.shizukuAuthToken)
    }

    GlassCard {
        CardSectionHeader(
            icon = Icons.Rounded.Terminal,
            title = "Kawalan Automasi",
            tint = palette.accent
        )
        Spacer(modifier = Modifier.height(10.dp))

        ToggleSettingRow(
            title = "Auto-On Bila Wi-Fi Bersambung",
            subtitle = "Hidupkan Wireless Debugging automatik sebaik masuk Wi-Fi.",
            checked = state.autoEnableOnWifi,
            onCheckedChange = onAutoEnableChanged
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 10.dp),
            color = palette.divider
        )

        ToggleSettingRow(
            title = "Auto-Mula Selepas Boot",
            subtitle = "Hidupkan semula pemantauan ringan selepas tablet di-restart.",
            checked = state.autoStartOnBoot,
            onCheckedChange = onAutoStartBootChanged
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 10.dp),
            color = palette.divider
        )

        ToggleSettingRow(
            title = "Auto-Start Shizuku",
            subtitle = "Hantar isyarat broadcast START ke Shizuku (sokong Wi-Fi ADB & Mod TCP/Offline tanpa Wi-Fi). Dilangkau semasa Mod Jeda DevGuard.",
            checked = state.autoStartShizuku,
            onCheckedChange = onAutoStartShizukuChanged
        )

        if (state.autoStartShizuku) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.codeBoxBg)
                    .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TOKEN AUTH SHIZUKU",
                        color = palette.textMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = if (state.isShizukuInstalled) "Shizuku Dikesan" else "Shizuku Tiada",
                        color = if (state.isShizukuInstalled) palette.success else palette.warn,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "Salin auth dari Shizuku → Intents → Start",
                            color = palette.textMuted,
                            fontSize = 12.sp
                        )
                    },
                    textStyle = TextStyle(
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace
                    ),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.cardBorder,
                        focusedContainerColor = palette.cardBg,
                        unfocusedContainerColor = palette.cardBg
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val pasted = onPasteShizukuToken()
                            if (pasted.isNotBlank()) {
                                tokenInput = pasted
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        Text(
                            text = "Tampal",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Button(
                        onClick = { onSaveShizukuToken(tokenInput) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = if (palette.isDark) Color(0xFF04131E) else Color.White
                        ),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        Text(
                            text = "Simpan",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (tokenInput.trim() != state.shizukuAuthToken.trim()) {
                            onSaveShizukuToken(tokenInput)
                        }
                        onTestShizukuStart()
                    },
                    enabled = state.isShizukuInstalled && tokenInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (state.isShizukuInstalled && tokenInput.isNotBlank()) {
                            palette.accent.copy(alpha = 0.55f)
                        } else {
                            palette.cardBorder
                        }
                    ),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = if (state.isShizukuInstalled && tokenInput.isNotBlank()) palette.accent else palette.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Uji Hantar Start",
                        color = if (state.isShizukuInstalled && tokenInput.isNotBlank()) palette.accent else palette.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun DevGuardCoopCard(
    state: MainUiState,
    onStartBankPause: () -> Unit,
    onResumeNow: () -> Unit,
    onOpenDevGuard: () -> Unit,
    onOpenDeveloperOptions: () -> Unit
) {
    val palette = LocalAdbPalette.current

    GlassCard(
        borderColor = if (state.isPaused) palette.devGuard.copy(alpha = 0.6f) else palette.cardBorder
    ) {
        CardSectionHeader(
            icon = Icons.Rounded.Shield,
            title = "Kerjasama DevGuard & Pintasan",
            tint = palette.devGuard
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (state.isPaused) {
            val formattedCountdown = formatCountdown(state.remainingPauseSeconds)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.devGuardSoft)
                    .border(1.dp, palette.devGuard.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.pauseReason.ifBlank { "Mod Jeda Aktif" },
                            color = palette.devGuard,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Auto-On digantung sementara untuk keselamatan app bank.",
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = formattedCountdown,
                        color = palette.devGuard,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Button(
                    onClick = onResumeNow,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.devGuard,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Sambung Semula Sekarang",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            Text(
                text = "Penerima isyarat DevGuard sedia (ACTION_PAUSE / ACTION_RESUME). Guna Mod Jeda Bank jika ingin mematikan debugging selama 15 minit.",
                color = palette.textMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onStartBankPause,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.devGuardSoft,
                    contentColor = palette.devGuard
                ),
                border = BorderStroke(1.dp, palette.devGuard.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(vertical = 11.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PauseCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Mod Jeda Bank (15 Minit + Matikan ADB)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onOpenDevGuard,
                enabled = state.isDevGuardInstalled,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.cardBorder),
                contentPadding = PaddingValues(vertical = 10.dp, horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = if (state.isDevGuardInstalled) palette.devGuard else palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.isDevGuardInstalled) "Buka DevGuard" else "DevGuard Tiada",
                    color = if (state.isDevGuardInstalled) palette.textPrimary else palette.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onOpenDeveloperOptions,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.cardBorder),
                contentPadding = PaddingValues(vertical = 10.dp, horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Developer Options",
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun PermissionHealthCard(
    state: MainUiState,
    onCopyGrantCommand: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRequestNotifications: () -> Unit
) {
    val palette = LocalAdbPalette.current

    GlassCard {
        CardSectionHeader(
            icon = Icons.Rounded.CheckCircle,
            title = "Kesihatan Izin & Sistem",
            tint = if (state.hasWriteSecureSettings && state.isBatteryUnrestricted) {
                palette.success
            } else {
                palette.warn
            }
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (!state.isWirelessSupported) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.warnSoft)
                    .padding(10.dp)
            ) {
                Text(
                    text = "Peranti ini di bawah Android 11. Wireless Debugging tanpa kabel hanya disokong oleh Android 11 ke atas.",
                    color = palette.warn,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        HealthItemRow(
            icon = Icons.Rounded.Terminal,
            title = "WRITE_SECURE_SETTINGS",
            statusText = if (state.hasWriteSecureSettings) "Diberi (Sedia)" else "Belum Diberi — Perlu Grant ADB",
            isOk = state.hasWriteSecureSettings,
            actionLabel = if (state.hasWriteSecureSettings) null else "Salin Grant",
            onAction = onCopyGrantCommand
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 9.dp),
            color = palette.divider
        )

        HealthItemRow(
            icon = Icons.Rounded.BatteryChargingFull,
            title = "Pengoptimuman Bateri",
            statusText = if (state.isBatteryUnrestricted) "Unrestricted (Stabil)" else "Terhad — Disyorkan Tanpa Had",
            isOk = state.isBatteryUnrestricted,
            actionLabel = if (state.isBatteryUnrestricted) null else "Tetapkan",
            onAction = onOpenBatterySettings
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 9.dp),
            color = palette.divider
        )

        HealthItemRow(
            icon = Icons.Rounded.Notifications,
            title = "Izin Notifikasi Servis",
            statusText = if (state.hasNotificationPermission) "Dibenarkan" else "Belum Dibenarkan",
            isOk = state.hasNotificationPermission,
            actionLabel = if (state.hasNotificationPermission) null else "Benarkan",
            onAction = onRequestNotifications
        )
    }
}

@Composable
fun ActivityLogCard(
    logs: List<ActivityLogEntry>,
    onClearLogs: () -> Unit
) {
    val palette = LocalAdbPalette.current

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = "Log Aktiviti Terkini",
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.accentSoft)
                        .padding(horizontal = 7.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "${logs.size}",
                        color = palette.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (logs.isNotEmpty()) {
                TextButton(
                    onClick = onClearLogs,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Padam",
                        color = palette.textMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.codeBoxBg)
                    .padding(14.dp)
            ) {
                Text(
                    text = "Belum ada catatan aktiviti. Peristiwa Wi-Fi, port mDNS, isyarat Shizuku, dan DevGuard akan dipaparkan di sini.",
                    color = palette.textMuted,
                    fontSize = 12.sp
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.codeBoxBg)
                    .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                logs.take(15).forEach { entry ->
                    val dotColor = when (entry.level) {
                        LogLevel.SUCCESS -> palette.success
                        LogLevel.WARN -> palette.warn
                        LogLevel.DEVGUARD -> palette.devGuard
                        LogLevel.INFO -> palette.accent
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 5.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = formatLogTime(entry.timestampMs),
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = entry.message,
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CardSectionHeader(
    icon: ImageVector,
    title: String,
    tint: Color
) {
    val palette = LocalAdbPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAdbPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = palette.textMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textMuted,
                uncheckedTrackColor = palette.cardElevated
            )
        )
    }
}

@Composable
private fun HealthItemRow(
    icon: ImageVector,
    title: String,
    statusText: String,
    isOk: Boolean,
    actionLabel: String?,
    onAction: () -> Unit
) {
    val palette = LocalAdbPalette.current
    val statusColor = if (isOk) palette.success else palette.warn

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isOk) palette.successSoft else palette.warnSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isOk) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (actionLabel != null) {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.warn.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = actionLabel,
                    color = palette.warn,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun formatLogTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return "[--:--:--]"
    val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    return "[${sdf.format(Date(timestampMs))}]"
}

private fun formatCountdown(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
