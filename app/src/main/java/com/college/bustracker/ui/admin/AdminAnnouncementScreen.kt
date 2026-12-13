package com.college.bustracker.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.R
import com.college.bustracker.data.model.Announcement
import com.college.bustracker.ui.announcement.getCategoryLabel
import com.college.bustracker.ui.announcement.getPriorityLabel
import com.college.bustracker.ui.common.EmptyStateCard
import com.college.bustracker.ui.common.SwissMonoPill
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.util.LocaleHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Administrative console screen for managing campus transit announcements.
 */
@Composable
fun AdminAnnouncementScreen(
    published: List<Announcement>,
    drafts: List<Announcement>,
    archived: List<Announcement>,
    onAddAnnouncementClick: () -> Unit,
    onTimingChangeClick: () -> Unit,
    onEditAnnouncementClick: (Announcement) -> Unit,
    onPublishAnnouncementClick: (Announcement) -> Unit,
    onArchiveAnnouncementClick: (Announcement) -> Unit,
    onDeleteAnnouncementClick: (Announcement) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = FleetXTheme.colors
    val isKn = LocaleHelper.isKannada()
    var selectedTab by remember { mutableStateOf(0) } // 0: Published, 1: Drafts, 2: Archived

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Quick Action Pill Buttons (matching fleetx_admin_announcements_mobile)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onAddAnnouncementClick,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Color.White
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_write_announcement),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onTimingChangeClick,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = palette.warningTint),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = palette.onWarningTint
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_timing_change),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onWarningTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Pill Subtabs (Published / Drafts / Archived)
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = palette.surfaceCard,
            border = BorderStroke(1.dp, palette.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tabs = listOf(
                    Triple(0, stringResource(R.string.published_tab), published.size),
                    Triple(1, stringResource(R.string.drafts_tab), drafts.size),
                    Triple(2, stringResource(R.string.archived_tab), archived.size)
                )
                tabs.forEach { (tabIdx, label, count) ->
                    val isSelected = selectedTab == tabIdx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isSelected) palette.primary else Color.Transparent)
                            .clickable { selectedTab = tabIdx }
                            .padding(vertical = 9.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$label ($count)",
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val currentList = when (selectedTab) {
            0 -> published
            1 -> drafts
            else -> archived
        }

        if (currentList.isEmpty()) {
            EmptyStateCard(
                title = stringResource(R.string.no_announcements),
                description = stringResource(R.string.no_announcements_desc),
                icon = Icons.Default.Campaign
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(currentList, key = { it.id }) { item ->
                    AdminAnnouncementItemCard(
                        announcement = item,
                        isKn = isKn,
                        onEdit = { onEditAnnouncementClick(item) },
                        onPublish = { onPublishAnnouncementClick(item) },
                        onArchive = { onArchiveAnnouncementClick(item) },
                        onDelete = { onDeleteAnnouncementClick(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminAnnouncementItemCard(
    announcement: Announcement,
    isKn: Boolean,
    onEdit: () -> Unit,
    onPublish: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = FleetXTheme.colors
    val displayTitle = announcement.getDisplayTitle(isKn)
    val displayMessage = announcement.getDisplayMessage(isKn)

    val (priorityBg, priorityFg) = when (announcement.priority) {
        Announcement.PRIORITY_URGENT -> palette.errorTint to palette.onErrorTint
        Announcement.PRIORITY_IMPORTANT -> palette.warningTint to palette.onWarningTint
        else -> palette.primaryTint to palette.onPrimaryTint
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SwissMonoPill(
                        text = getCategoryLabel(announcement.category, isKn).uppercase(),
                        containerColor = palette.surfaceSubtle,
                        contentColor = palette.onSurfaceSubtle
                    )
                    SwissMonoPill(
                        text = getPriorityLabel(announcement.priority, isKn).uppercase(),
                        containerColor = priorityBg,
                        contentColor = priorityFg
                    )
                }

                Text(
                    text = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(announcement.createdAt)),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textSubtle
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = displayTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = palette.onSurfaceCard,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = displayMessage,
                fontSize = 13.sp,
                color = palette.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val audienceText = when (announcement.targetAudience) {
                    Announcement.AUDIENCE_SELECTED_BUS -> "BUS: ${announcement.targetId}"
                    Announcement.AUDIENCE_SELECTED_ROUTE -> "ROUTE: ${announcement.targetId}"
                    Announcement.AUDIENCE_STUDENTS_ONLY -> "STUDENTS ONLY"
                    Announcement.AUDIENCE_DRIVERS_ONLY -> "DRIVERS ONLY"
                    else -> "ALL STUDENTS & DRIVERS"
                }
                Text(
                    text = audienceText,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted,
                    fontWeight = FontWeight.Medium
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = palette.textMuted, modifier = Modifier.size(16.dp))
                    }

                    if (announcement.status == Announcement.STATUS_DRAFT) {
                        IconButton(onClick = onPublish, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Publish, contentDescription = "Publish", tint = palette.primary, modifier = Modifier.size(16.dp))
                        }
                    }

                    if (announcement.status == Announcement.STATUS_PUBLISHED) {
                        IconButton(onClick = onArchive, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Archive, contentDescription = "Archive", tint = palette.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }

                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = palette.error, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
