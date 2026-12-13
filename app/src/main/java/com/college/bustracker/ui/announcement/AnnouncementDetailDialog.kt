package com.college.bustracker.ui.announcement

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.R
import com.college.bustracker.data.model.Announcement
import com.college.bustracker.ui.common.FleetXMotion
import com.college.bustracker.ui.theme.FleetXMonoFamily
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.util.LocaleHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Detailed modal dialog presenting the full announcement content.
 */
@Composable
fun AnnouncementDetailDialog(
    announcement: Announcement,
    onDismiss: () -> Unit,
    onMarkAsRead: () -> Unit
) {
    val isKn = LocaleHelper.isKannada()
    val displayTitle = announcement.getDisplayTitle(isKn)
    val displayMessage = announcement.getDisplayMessage(isKn)
    val palette = FleetXTheme.colors

    val priorityColor = when (announcement.priority) {
        Announcement.PRIORITY_URGENT -> if (palette.isDark) palette.onErrorTint else palette.error
        Announcement.PRIORITY_IMPORTANT -> if (palette.isDark) palette.onWarningTint else palette.warning
        else -> palette.primary
    }

    val priorityBg = when (announcement.priority) {
        Announcement.PRIORITY_URGENT -> palette.errorTint
        Announcement.PRIORITY_IMPORTANT -> palette.warningTint
        else -> palette.primaryTint
    }

    AlertDialog(
        onDismissRequest = {
            onMarkAsRead()
            onDismiss()
        },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = priorityBg
                    ) {
                        Text(
                            text = "${getPriorityLabel(announcement.priority, isKn).uppercase()} · ${getCategoryLabel(announcement.category, isKn).uppercase()}",
                            fontFamily = FleetXMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = priorityColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        onMarkAsRead()
                        onDismiss()
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = palette.textMuted)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp)
            ) {
                // Main Title
                Text(
                    text = displayTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurfaceCard,
                    lineHeight = 24.sp
                )

                // Secondary Language Title (if both languages provided)
                val alternateTitle = if (isKn) announcement.titleEn else announcement.titleKn
                if (alternateTitle.isNotBlank() && alternateTitle != displayTitle) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = alternateTitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.textMuted
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = palette.outline)
                Spacer(modifier = Modifier.height(14.dp))

                // Timing change structured card if present
                if (!announcement.timingBusId.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.success.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                        color = palette.successTint,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = palette.onSuccessTint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isKn) "ಸಮಯ ಬದಲಾವಣೆ ವಿವರಗಳು" else "Schedule Change Details",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onSuccessTint
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Bus: ${announcement.timingBusId} • ${announcement.timingChangeType ?: "Departure"}",
                                fontFamily = FleetXMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onSuccessTint
                            )
                            if (!announcement.previousTime.isNullOrBlank() && !announcement.newTime.isNullOrBlank()) {
                                Text(
                                    text = "${if (isKn) "ಹಿಂದಿನ ಸಮಯ" else "Previous"}: ${announcement.previousTime} ➔ ${if (isKn) "ಹೊಸ ಸಮಯ" else "New"}: ${announcement.newTime}",
                                    fontFamily = FleetXMonoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onSuccessTint
                                )
                            }
                            if (!announcement.effectiveDate.isNullOrBlank()) {
                                Text(
                                    text = "${if (isKn) "ಜಾರಿಗೆ ಬರುವ ದಿನಾಂಕ" else "Effective"}: ${announcement.effectiveDate}",
                                    fontSize = 11.sp,
                                    color = palette.onSuccessTint
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Message Body
                Text(
                    text = displayMessage,
                    fontSize = 14.sp,
                    color = palette.onSurfaceCard,
                    lineHeight = 22.sp
                )

                // Secondary Language Message (if available and different)
                val alternateMessage = if (isKn) announcement.messageEn else announcement.messageKn
                if (alternateMessage.isNotBlank() && alternateMessage != displayMessage) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = alternateMessage,
                        fontSize = 13.sp,
                        color = palette.textMuted,
                        lineHeight = 19.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = palette.outline)
                Spacer(modifier = Modifier.height(12.dp))

                // Metadata Footer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.published_at)}: ${formatDateFull(announcement.createdAt)}",
                        fontFamily = FleetXMonoFamily,
                        style = FleetXMotion.TabularTextStyle,
                        fontSize = 10.sp,
                        color = palette.textMuted
                    )
                    if (announcement.expiresAt != null && announcement.expiresAt > 0) {
                        Text(
                            text = "${stringResource(R.string.expires_at)}: ${formatDateFull(announcement.expiresAt)}",
                            fontFamily = FleetXMonoFamily,
                            style = FleetXMotion.TabularTextStyle,
                            fontSize = 10.sp,
                            color = palette.textMuted
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onMarkAsRead()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(stringResource(R.string.close), fontWeight = FontWeight.Bold)
            }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.surfaceCard
    )
}

private fun formatDateFull(timestamp: Long): String {
    if (timestamp <= 0) return ""
    val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
