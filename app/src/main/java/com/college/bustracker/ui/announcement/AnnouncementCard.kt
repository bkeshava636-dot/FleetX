package com.college.bustracker.ui.announcement

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
 * Mobile-friendly announcement card displaying category, priority, localized text, and target info.
 */
@Composable
fun AnnouncementCard(
    announcement: Announcement,
    isUnread: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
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

    val categoryLabel = getCategoryLabel(announcement.category, isKn)
    val priorityLabel = getPriorityLabel(announcement.priority, isKn)
    val formattedTime = formatTimestamp(announcement.createdAt)

    val cardBg = when {
        announcement.priority == Announcement.PRIORITY_URGENT -> palette.errorTint.copy(alpha = if (palette.isDark) 0.55f else 0.7f)
        isUnread -> palette.surfaceCard
        else -> palette.surfaceCard
    }
    val cardBorder = when {
        announcement.priority == Announcement.PRIORITY_URGENT -> palette.error.copy(alpha = 0.45f)
        isUnread -> palette.primary.copy(alpha = 0.5f)
        else -> palette.outline
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (isUnread || announcement.priority == Announcement.PRIORITY_URGENT) 1.5.dp else 1.dp,
                    color = cardBorder,
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(14.dp)
        ) {
            // Category, Priority, and Unread Pill Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (announcement.priority != Announcement.PRIORITY_NORMAL) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (announcement.priority == Announcement.PRIORITY_URGENT) palette.error else priorityBg
                        ) {
                            Text(
                                text = priorityLabel.uppercase(),
                                fontFamily = FleetXMonoFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (announcement.priority == Announcement.PRIORITY_URGENT) Color.White else priorityColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.surfaceSubtle
                    ) {
                        Text(
                            text = categoryLabel.uppercase(),
                            fontFamily = FleetXMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurfaceSubtle,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isUnread) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.primary
                        ) {
                            Text(
                                text = stringResource(R.string.unread_badge),
                                fontFamily = FleetXMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = formattedTime,
                        fontFamily = FleetXMonoFamily,
                        fontSize = 10.sp,
                        style = FleetXMotion.TabularTextStyle,
                        color = palette.textMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Announcement Title
            Text(
                text = displayTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (announcement.priority == Announcement.PRIORITY_URGENT) palette.onErrorTint else palette.onSurfaceCard,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Message Body preview
            Text(
                text = displayMessage,
                fontSize = 13.sp,
                color = if (announcement.priority == Announcement.PRIORITY_URGENT) palette.onErrorTint.copy(alpha = 0.9f) else palette.textMuted,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            // Target or timing change metadata footer if present
            if (announcement.targetAudience != Announcement.AUDIENCE_ALL || !announcement.timingBusId.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val targetText = when (announcement.targetAudience) {
                        Announcement.AUDIENCE_STUDENTS_ONLY -> if (isKn) "ವಿದ್ಯಾರ್ಥಿಗಳಿಗೆ" else "Students Only"
                        Announcement.AUDIENCE_DRIVERS_ONLY -> if (isKn) "ಚಾಲಕರಿಗೆ" else "Drivers Only"
                        Announcement.AUDIENCE_SELECTED_BUS -> if (isKn) "ಬಸ್: ${announcement.targetId}" else "Bus: ${announcement.targetId}"
                        Announcement.AUDIENCE_SELECTED_ROUTE -> if (isKn) "ಮಾರ್ಗ: ${announcement.targetId}" else "Route: ${announcement.targetId}"
                        Announcement.AUDIENCE_SELECTED_STOP -> if (isKn) "ನಿಲ್ದಾಣ: ${announcement.targetId}" else "Stop: ${announcement.targetId}"
                        else -> ""
                    }
                    if (targetText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.surfaceSubtle
                        ) {
                            Text(
                                text = targetText,
                                fontFamily = FleetXMonoFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.onSurfaceSubtle,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (announcement.expiresAt != null && announcement.expiresAt > 0) {
                        Text(
                            text = "${if (isKn) "ಮುಕ್ತಾಯ" else "Expires"}: ${formatDateShort(announcement.expiresAt)}",
                            fontFamily = FleetXMonoFamily,
                            fontSize = 10.sp,
                            color = palette.textSubtle
                        )
                    }
                }
            }
        }
    }
}

fun getCategoryLabel(category: String, isKn: Boolean): String {
    return when (category) {
        Announcement.CATEGORY_TIMING_CHANGE -> if (isKn) "ಸಮಯ ಬದಲಾವಣೆ" else "Timing Change"
        Announcement.CATEGORY_BUS_DELAY -> if (isKn) "ವಿಳಂಬ" else "Delay"
        Announcement.CATEGORY_BUS_CANCELLATION -> if (isKn) "ರದ್ದತಿ" else "Cancellation"
        Announcement.CATEGORY_ROUTE_CHANGE -> if (isKn) "ಮಾರ್ಗ ಬದಲಾವಣೆ" else "Route Change"
        Announcement.CATEGORY_BUS_SWAP -> if (isKn) "ಬಸ್ ಬದಲಾವಣೆ" else "Bus Swap"
        Announcement.CATEGORY_HOLIDAY -> if (isKn) "ರಜೆ" else "Holiday"
        Announcement.CATEGORY_EMERGENCY -> if (isKn) "ತುರ್ತು" else "Emergency"
        else -> if (isKn) "ಸಾಮಾನ್ಯ ಪ್ರಕಟಣೆ" else "General"
    }
}

fun getPriorityLabel(priority: String, isKn: Boolean): String {
    return when (priority) {
        Announcement.PRIORITY_URGENT -> if (isKn) "ತುರ್ತು" else "Urgent"
        Announcement.PRIORITY_IMPORTANT -> if (isKn) "ಮುಖ್ಯ" else "Important"
        else -> if (isKn) "ಸಾಮಾನ್ಯ" else "Normal"
    }
}

private fun formatTimestamp(timestamp: Long): String {
    if (timestamp <= 0) return ""
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    if (diff < 60_000) return "Just now"
    if (diff < 3600_000) return "${diff / 60_000}m ago"
    if (diff < 86400_000) return "${diff / 3600_000}h ago"
    val sdf = SimpleDateFormat("dd MMM", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

private fun formatDateShort(timestamp: Long): String {
    if (timestamp <= 0) return ""
    val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
