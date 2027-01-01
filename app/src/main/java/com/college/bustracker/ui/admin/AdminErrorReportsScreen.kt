package com.college.bustracker.ui.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.error.AppErrorReport
import com.college.bustracker.error.ErrorReportRepository
import com.college.bustracker.ui.common.EmptyStateCard
import com.college.bustracker.ui.common.SwissCard
import com.college.bustracker.ui.common.SwissMonoPill
import com.college.bustracker.ui.theme.FleetXTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminErrorReportsScreen() {
    val palette = FleetXTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { ErrorReportRepository() }
    val reports by repo.getErrorReportsFlow().collectAsState(initial = emptyList())
    var filterStatus by remember { mutableStateOf("ALL") }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(reports, filterStatus) {
        when (filterStatus) {
            "NEW" -> reports.filter { it.status == AppErrorReport.STATUS_NEW }
            "RESOLVED" -> reports.filter { it.status == AppErrorReport.STATUS_RESOLVED }
            else -> reports
        }
    }

    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL" to "All (${reports.size})", "NEW" to "New (${reports.count { it.status == AppErrorReport.STATUS_NEW }})", "RESOLVED" to "Resolved").forEach { (key, label) ->
                    val selected = filterStatus == key
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) palette.primary else palette.surfaceCard,
                        border = if (selected) null else BorderStroke(1.dp, palette.outline),
                        modifier = Modifier.clickable { filterStatus = key }
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.White else palette.onSurfaceCard,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No error reports",
                    description = "Automatic crash and error reports from Students and Drivers will appear here.",
                    icon = Icons.Default.BugReport
                )
            }
        } else {
            items(filtered, key = { it.errorId }) { report ->
                val isExpanded = expandedId == report.errorId
                val isNew = report.status == AppErrorReport.STATUS_NEW
                SwissCard(cornerRadius = 16.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedId = if (isExpanded) null else report.errorId }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SwissMonoPill(
                                    text = report.source,
                                    containerColor = if (isNew) palette.errorTint else palette.successTint,
                                    contentColor = if (isNew) palette.onErrorTint else palette.onSuccessTint
                                )
                                SwissMonoPill(
                                    text = report.userRole,
                                    containerColor = palette.primaryTint,
                                    contentColor = palette.onPrimaryTint
                                )
                            }
                            Text(
                                text = dateFmt.format(Date(report.timestamp)),
                                fontSize = 11.sp,
                                color = palette.textMuted
                            )
                        }

                        Text(
                            text = report.summary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurfaceCard,
                            maxLines = if (isExpanded) 10 else 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = listOfNotNull(
                                report.screen.takeIf { it.isNotBlank() },
                                report.busId.takeIf { it.isNotBlank() }?.let { "Bus $it" },
                                report.appVersion.takeIf { it.isNotBlank() },
                                report.deviceModel.takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            fontSize = 11.sp,
                            color = palette.textMuted
                        )

                        if (report.userNote.isNotBlank()) {
                            Text(
                                text = "Note: ${report.userNote}",
                                fontSize = 12.sp,
                                color = palette.onSurfaceCard
                            )
                        }

                        if (isExpanded && report.stackTrace.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF0F172A), RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = report.stackTrace,
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("FleetX Error", report.formatForClipboard()))
                                    Toast.makeText(context, "Error details copied", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Error", fontSize = 12.sp)
                            }
                            if (isNew) {
                                Button(
                                    onClick = { scope.launch { repo.markResolved(report.errorId) } },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Resolve", fontSize = 12.sp)
                                }
                            }
                            IconButton(
                                onClick = { scope.launch { repo.deleteErrorReport(report.errorId) } }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = palette.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
