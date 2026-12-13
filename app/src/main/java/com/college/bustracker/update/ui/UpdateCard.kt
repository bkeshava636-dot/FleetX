package com.college.bustracker.update.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.ui.common.SwissCard
import com.college.bustracker.ui.theme.FleetXMonoFamily
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.update.AppUpdateManager
import com.college.bustracker.update.model.AppReleaseInfo
import com.college.bustracker.update.model.UpdateCheckResult
import kotlinx.coroutines.launch

@Composable
fun UpdateCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateManager = remember { AppUpdateManager.instance }
    val updateResult by updateManager.updateCheckResult.collectAsState()

    var isChecking by remember { mutableStateOf(false) }
    var activeReleaseForDialog by remember { mutableStateOf<AppReleaseInfo?>(null) }

    val installedVersionCode = remember { updateManager.getInstalledVersionCode(context) }
    val installedVersionName = remember { updateManager.getInstalledVersionName(context) }

    val palette = FleetXTheme.colors

    SwissCard(
        modifier = modifier,
        cornerRadius = 18.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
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
                            .size(40.dp)
                            .background(palette.primaryTint, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = "FleetX Updates",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = palette.onSurfaceCard,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "v$installedVersionName ($installedVersionCode)",
                            fontFamily = FleetXMonoFamily,
                            fontSize = 11.sp,
                            color = palette.textMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.5.dp,
                        color = palette.primary
                    )
                } else {
                    OutlinedButton(
                        onClick = {
                            isChecking = true
                            scope.launch {
                                val result = updateManager.checkForUpdates(context, isManual = true)
                                isChecking = false
                                if (result is UpdateCheckResult.UpdateAvailable) {
                                    activeReleaseForDialog = result.releaseInfo
                                }
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outlineStrong),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.onSurface)
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Check", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.onSurface, maxLines = 1, softWrap = false)
                    }
                }
            }

            // Status notice if check was run
            when (val res = updateResult) {
                is UpdateCheckResult.UpToDate -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.successTint, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (palette.isDark) palette.onSuccessTint else palette.success,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "You're using the latest version of FleetX.",
                            fontSize = 12.sp,
                            color = palette.onSuccessTint,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                is UpdateCheckResult.UpdateAvailable -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.primaryTint, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "New Version: v${res.releaseInfo.versionName}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onPrimaryTint,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Build ${res.releaseInfo.versionCode} available",
                                fontFamily = FleetXMonoFamily,
                                fontSize = 11.sp,
                                color = palette.onPrimaryTint,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = { activeReleaseForDialog = res.releaseInfo },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("View", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                is UpdateCheckResult.Error -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.errorTint, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = if (palette.isDark) palette.onErrorTint else palette.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = res.message,
                            fontSize = 11.sp,
                            color = palette.onErrorTint
                        )
                    }
                }

                null -> {
                    // Not checked yet
                }
            }
        }
    }

    if (activeReleaseForDialog != null) {
        UpdateDialog(
            releaseInfo = activeReleaseForDialog!!,
            installedVersionName = installedVersionName,
            installedVersionCode = installedVersionCode,
            onDismiss = { activeReleaseForDialog = null }
        )
    }
}
