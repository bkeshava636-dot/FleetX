package com.college.bustracker.update.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.update.AppUpdateManager
import com.college.bustracker.update.model.AppReleaseInfo
import com.college.bustracker.update.model.DownloadState
import com.college.bustracker.update.service.AppUpdateInstaller
import java.io.File
import java.util.Locale

@Composable
fun UpdateDialog(
    releaseInfo: AppReleaseInfo,
    installedVersionName: String,
    installedVersionCode: Long,
    onDismiss: () -> Unit
) {
    val palette = FleetXTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateManager = remember { AppUpdateManager.instance }
    val downloadState by updateManager.downloadState.collectAsState()

    var showPermissionGuidance by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = {
            if (downloadState !is DownloadState.Downloading) {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceCard,
            border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 620.dp)
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Header Row (Pinned at top)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(palette.primaryTint, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = if (palette.isDark) palette.onPrimaryTint else palette.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Update Available",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurfaceCard
                            )
                            Text(
                                text = "FleetX v${releaseInfo.versionName}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textMuted
                            )
                        }
                    }

                    if (downloadState !is DownloadState.Downloading) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = palette.textMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Scrollable Middle Content Area (Adapts to any screen height and font scale)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Version Comparison Badge Box
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CURRENT VERSION",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "v$installedVersionName ($installedVersionCode)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 8.dp)
                                    .size(28.dp)
                                    .background(palette.surfaceSubtle, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowForward,
                                    contentDescription = null,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "NEW VERSION",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (palette.isDark) palette.onPrimaryTint else palette.primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "v${releaseInfo.versionName} (${releaseInfo.versionCode})",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Metadata Details (Size + Checksum status)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sizeMb = if (releaseInfo.apkAsset.sizeBytes > 0) {
                            String.format(Locale.US, "%.1f MB", releaseInfo.apkAsset.sizeBytes / (1024.0 * 1024.0))
                        } else {
                            "Standard APK"
                        }
                        Text(
                            text = "Download size: $sizeMb",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.textMuted,
                            maxLines = 1
                        )

                        if (!releaseInfo.sha256Checksum.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = if (palette.isDark) palette.onSuccessTint else palette.success,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Verified SHA-256",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (palette.isDark) palette.onSuccessTint else palette.success,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Release Notes
                    Text(
                        text = "Release Notes",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurfaceCard
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    val cleanedNotes = remember(releaseInfo.releaseNotes) {
                        val raw = releaseInfo.releaseNotes
                        if (raw.isBlank()) {
                            "• Performance improvements and stability enhancements."
                        } else {
                            val lines = raw.lines().map { it.trim() }
                            val filtered = mutableListOf<String>()
                            var hasSeenWhatsNewHeader = false

                            for (line in lines) {
                                val lower = line.lowercase()
                                // Stop parsing if we hit technical/metadata sections
                                if (lower.startsWith("### recent commits") ||
                                    lower.startsWith("## recent commits") ||
                                    lower.startsWith("### release information") ||
                                    lower.startsWith("## release information") ||
                                    lower.startsWith("### verification") ||
                                    lower.startsWith("## verification") ||
                                    lower.startsWith("**full changelog**") ||
                                    lower.startsWith("full changelog:")
                                ) {
                                    break
                                }

                                // Detect What's New header
                                if (lower.startsWith("### what's new") || lower.startsWith("## what's new") || lower.startsWith("what's new")) {
                                    hasSeenWhatsNewHeader = true
                                    continue
                                }

                                // If we haven't hit What's New yet, skip intro titles
                                if (!hasSeenWhatsNewHeader && (line.startsWith("## ") || line.startsWith("### "))) {
                                    continue
                                }

                                // Skip technical artifacts, code blocks, hashes
                                if (line.startsWith("```") || line.startsWith("versionCode:") || line.startsWith("SHA-256:")) continue
                                if (line.matches(Regex("^[0-9a-fA-F]{7,40}\\s+.*"))) continue // Git commit hashes e.g. "4feef4b feat: ..."
                                if (line.matches(Regex("^[0-9a-fA-F]{64}$"))) continue // Raw sha256 checksum
                                if (line.isBlank()) continue

                                val cleanLine = when {
                                    line.startsWith("- ") -> "• " + line.removePrefix("- ").trim()
                                    line.startsWith("* ") -> "• " + line.removePrefix("* ").trim()
                                    line.startsWith("• ") -> line
                                    else -> "• $line"
                                }
                                filtered.add(cleanLine)
                            }

                            if (filtered.isEmpty()) {
                                "• Performance improvements and stability enhancements."
                            } else {
                                filtered.take(4).joinToString("\n")
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surface, RoundedCornerShape(12.dp))
                            .border(1.dp, palette.outline, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = cleanedNotes,
                            fontSize = 12.sp,
                            color = palette.onSurfaceCard,
                            lineHeight = 16.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Download & Verification Status / Controls (Pinned at bottom, always visible)
                when (val state = downloadState) {
                    is DownloadState.Idle -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    updateManager.dismissVersion(context, releaseInfo.versionCode)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                Text("Later", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textMuted, maxLines = 1, softWrap = false)
                            }

                            Button(
                                onClick = {
                                    updateManager.startDownload(context, releaseInfo, scope)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Update Now", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    is DownloadState.Downloading -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (state.progressPercent >= 0) "Downloading update (${state.progressPercent}%)" else "Downloading update...",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary
                                )
                                if (state.totalBytes > 0) {
                                    val downloadedMb = state.bytesDownloaded / (1024.0 * 1024.0)
                                    val totalMb = state.totalBytes / (1024.0 * 1024.0)
                                    Text(
                                        text = String.format(Locale.US, "%.1f / %.1f MB", downloadedMb, totalMb),
                                        fontSize = 11.sp,
                                        color = palette.textMuted
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            if (state.progressPercent >= 0) {
                                LinearProgressIndicator(
                                    progress = { state.progressPercent / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                    color = palette.primary,
                                    trackColor = palette.outline
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                    color = palette.primary,
                                    trackColor = palette.outline
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedButton(
                                onClick = { updateManager.cancelDownload() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text("Cancel", fontSize = 12.sp, color = palette.textMuted)
                            }
                        }
                    }

                    is DownloadState.Verifying -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.primaryTint, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = palette.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = state.message,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.onPrimaryTint
                            )
                        }
                    }

                    is DownloadState.ReadyToInstall -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.successTint, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.success,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Update verified and ready to install.",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onSuccessTint
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    if (!AppUpdateInstaller.canInstallPackages(context)) {
                                        showPermissionGuidance = true
                                    } else {
                                        updateManager.installUpdate(context, state.apkFile)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.success),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                Text("Install Update", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }

                    is DownloadState.Error -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.errorTint, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = palette.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = state.message,
                                    fontSize = 12.sp,
                                    color = palette.onErrorTint,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        updateManager.resetDownloadState()
                                        onDismiss()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text("Dismiss", fontSize = 12.sp)
                                }

                                Button(
                                    onClick = {
                                        updateManager.resetDownloadState()
                                        updateManager.startDownload(context, releaseInfo, scope)
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                                ) {
                                    Text("Retry", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Permission Guidance Dialog if user needs to enable "Install unknown apps"
    if (showPermissionGuidance) {
        AlertDialog(
            onDismissRequest = { showPermissionGuidance = false },
            containerColor = palette.surfaceCard,
            shape = RoundedCornerShape(20.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = palette.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Permission Required", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = palette.onSurfaceCard)
                }
            },
            text = {
                Text(
                    text = "To install the update, Android requires you to allow FleetX to install apps. Please toggle 'Allow from this source' on the settings screen that opens next.",
                    fontSize = 13.sp,
                    color = palette.textMuted,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionGuidance = false
                        com.college.bustracker.util.SettingsOpener.openInstallUnknownApps(context)
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text("Open Settings", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionGuidance = false }) {
                    Text("Cancel", color = palette.textMuted)
                }
            }
        )
    }
}
