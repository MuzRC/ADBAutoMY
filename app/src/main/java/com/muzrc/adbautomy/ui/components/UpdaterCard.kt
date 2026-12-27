package com.muzrc.adbautomy.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muzrc.adbautomy.ui.theme.LocalAdbPalette
import com.muzrc.adbautomy.updater.DownloadState
import com.muzrc.adbautomy.updater.DownloadStatus
import com.muzrc.adbautomy.updater.UpdateCheckState
import com.muzrc.adbautomy.updater.UpdateCheckStatus

@Composable
fun UpdaterCard(
    currentVersionName: String,
    currentVersionCode: Int,
    checkState: UpdateCheckState,
    downloadState: DownloadState,
    savedApkName: String?,
    canInstallPackages: Boolean,
    onCheckUpdate: () -> Unit,
    onStartDownload: (url: String, version: String) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallSavedApk: () -> Unit,
    onOpenInstallPermission: () -> Unit
) {
    val palette = LocalAdbPalette.current
    val isChecking = checkState.status == UpdateCheckStatus.CHECKING
    val isDownloading = downloadState.status == DownloadStatus.PREPARING ||
        downloadState.status == DownloadStatus.DOWNLOADING
    val hasUpdate = checkState.status == UpdateCheckStatus.UPDATE_AVAILABLE && checkState.info != null

    GlassCard(
        borderColor = if (hasUpdate) palette.accent.copy(alpha = 0.6f) else palette.cardBorder
    ) {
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
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(19.dp)
                )
                Column {
                    Text(
                        text = "Kemas Kini Aplikasi",
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Semasa: v$currentVersionName (Build $currentVersionCode)",
                        color = palette.textMuted,
                        fontSize = 11.sp
                    )
                }
            }

            OutlinedButton(
                onClick = onCheckUpdate,
                enabled = !isChecking && !isDownloading,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp)
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (isChecking) "Menyemak..." else "Semak Kemaskini",
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (checkState.message.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            val msgColor = when (checkState.status) {
                UpdateCheckStatus.UPDATE_AVAILABLE -> palette.accent
                UpdateCheckStatus.UP_TO_DATE -> palette.success
                UpdateCheckStatus.ERROR -> palette.warn
                else -> palette.textSecondary
            }
            Text(
                text = checkState.message,
                color = msgColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (hasUpdate) {
            val info = checkState.info!!
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.codeBoxBg)
                    .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Nota Keluaran v${info.latestVersion}",
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = info.releaseNotes,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }

            if (!isDownloading) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onStartDownload(info.downloadUrl, info.latestVersion) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = if (palette.isDark) Color(0xFF04131E) else Color.White
                    ),
                    contentPadding = PaddingValues(vertical = 11.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Muat Turun & Pasang v${info.latestVersion}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (isDownloading) {
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.accentSoft)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = downloadState.message.ifBlank { "Memuat turun kemas kini..." },
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (downloadState.totalBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { (downloadState.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = palette.accent,
                        trackColor = palette.cardBg
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = palette.accent,
                        trackColor = palette.cardBg
                    )
                }

                OutlinedButton(
                    onClick = onCancelDownload,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cancel,
                        contentDescription = null,
                        tint = palette.danger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Batal Muat Turun",
                        color = palette.danger,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else if (downloadState.message.isNotBlank() &&
            (downloadState.status == DownloadStatus.COMPLETED ||
                downloadState.status == DownloadStatus.FAILED ||
                downloadState.status == DownloadStatus.CANCELLED)
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            val statusColor = when (downloadState.status) {
                DownloadStatus.COMPLETED -> palette.success
                DownloadStatus.FAILED -> palette.danger
                else -> palette.textMuted
            }
            Text(
                text = downloadState.message,
                color = statusColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        if (!canInstallPackages && (hasUpdate || savedApkName != null || downloadState.needsInstallPermission)) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.warnSoft)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Benarkan 'Pasang app tidak diketahui' untuk auto-pasang.",
                        color = palette.warn,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    OutlinedButton(
                        onClick = onOpenInstallPermission,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, palette.warn.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = palette.warn,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Benarkan",
                            color = palette.warn,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (!isDownloading && !savedApkName.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onInstallSavedApk,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.success.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.InstallMobile,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Pasang APK Tersimpan ($savedApkName)",
                    color = palette.success,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
