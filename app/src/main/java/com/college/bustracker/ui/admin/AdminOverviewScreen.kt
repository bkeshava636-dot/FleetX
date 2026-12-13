package com.college.bustracker.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.data.model.Bus
import com.college.bustracker.data.model.BusSwap
import com.college.bustracker.data.model.StopRequest
import com.college.bustracker.data.model.TemporaryAssignment
import com.college.bustracker.data.model.UserProfile
import com.college.bustracker.ui.theme.FleetXTheme

@Composable
fun AdminOverviewScreen(
    buses: List<Bus>,
    allDrivers: List<UserProfile>,
    activeDrivers: List<UserProfile>,
    temporaryAssignments: List<TemporaryAssignment>,
    swaps: List<BusSwap>,
    pendingStopRequests: List<StopRequest>,
    onNavigateToOperations: (subTab: String) -> Unit,
    onNavigateToRoutes: (subTab: String) -> Unit,
    onNavigateToCalendar: () -> Unit,
    onNavigateToAnnouncements: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToAnalytics: () -> Unit = {},
    onQuickAddBusClick: (() -> Unit)? = null,
    todaySummarySubtitle: String? = null
) {
    val palette = FleetXTheme.colors
    val now = System.currentTimeMillis()
    val activeReplacements = temporaryAssignments.filter { it.isActive(now) }
    val activeSwaps = swaps.filter { it.status == "ACTIVE" }
    val activeBusesCount = buses.count { it.active }

    val hasAttentionItems = activeReplacements.isNotEmpty() ||
        pendingStopRequests.isNotEmpty() ||
        activeSwaps.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Greeting & Day Rule (matches fleetx_admin_overview_mobile)
        Text(
            text = "Welcome back, Admin",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = palette.onSurface
        )
        if (!todaySummarySubtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = todaySummarySubtitle.uppercase(),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = palette.textMuted
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Quick Action Pills (Add Bus & Write Notice)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onQuickAddBusClick?.invoke() ?: onNavigateToOperations("buses") },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Bus", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
            }

            OutlinedButton(
                onClick = onNavigateToAnnouncements,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, palette.outline),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = palette.surfaceCard),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.onSurface)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Write Notice", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.onSurface, maxLines = 1)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2x2 Fleet KPI Grid
        AdminStatSummary(
            busesCount = buses.size,
            driversCount = allDrivers.size,
            activeBusesCount = activeBusesCount,
            replacementsCount = activeReplacements.size
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Attention Section
        AdminSectionTitle(title = "ATTENTION")

        if (hasAttentionItems) {
            activeReplacements.forEach { replacement ->
                val permName = replacement.permanentDriverName.ifBlank { "Permanent Driver" }
                val tempName = replacement.replacementDriverName.ifBlank { "Temporary Driver" }
                AdminAttentionCard(
                    icon = Icons.Default.Cached,
                    iconTint = palette.primary,
                    containerColor = palette.primaryTint,
                    borderColor = palette.primary.copy(alpha = 0.35f),
                    title = "Active Replacement · ${replacement.busId}",
                    subtitle = "$permName → $tempName",
                    detail = "Temporary route operator active now",
                    onViewClick = { onNavigateToOperations("replacements") }
                )
            }

            if (pendingStopRequests.isNotEmpty()) {
                val count = pendingStopRequests.size
                AdminAttentionCard(
                    icon = Icons.Default.Place,
                    iconTint = palette.warning,
                    containerColor = palette.warningTint,
                    borderColor = palette.warning.copy(alpha = 0.35f),
                    title = "Stop Requests ($count)",
                    subtitle = "$count proposed stop${if (count > 1) "s" else ""} pending review",
                    detail = "Submitted for GPS coordinate approval",
                    onViewClick = { onNavigateToRoutes("stop_requests") }
                )
            }

            activeSwaps.forEach { swap ->
                AdminAttentionCard(
                    icon = Icons.Default.SwapHoriz,
                    iconTint = palette.warning,
                    containerColor = palette.warningTint,
                    borderColor = palette.warning.copy(alpha = 0.35f),
                    title = "Active Bus Swap · ${swap.originalBusId}",
                    subtitle = "${swap.originalBusId} → ${swap.replacementBusId}",
                    detail = swap.message.ifBlank { "Temporary bus swap in progress" },
                    onViewClick = { onNavigateToOperations("swaps") }
                )
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = palette.successTint,
                border = BorderStroke(1.dp, palette.success.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ATTENTION · STOP REQUESTS",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSuccessTint
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.onSuccessTint, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Everything is up to date",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onSuccessTint
                            )
                        }
                    }
                    Text(
                        text = "0",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = palette.onSuccessTint
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Quick Hubs Overview
        AdminSectionTitle(
            title = "MANAGEMENT HUBS",
            action = {
                Text(
                    text = "06 MODULES",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted
                )
            }
        )

        AdminMenuRow(
            icon = Icons.Default.DirectionsBus,
            title = "Operations",
            subtitle = "${buses.size} Buses · ${allDrivers.size} Drivers · ${activeReplacements.size} Replacements",
            badgeCount = activeReplacements.size,
            badgeColor = palette.primary,
            onClick = { onNavigateToOperations("buses") }
        )

        AdminMenuRow(
            icon = Icons.Default.Route,
            title = "Routes & Stops",
            subtitle = "Route pathways, stops, and ${pendingStopRequests.size} stop requests",
            badgeCount = pendingStopRequests.size,
            badgeColor = palette.warning,
            onClick = { onNavigateToRoutes("routes") }
        )

        AdminMenuRow(
            icon = Icons.Default.DateRange,
            title = "Calendar",
            subtitle = "Schedules, PDF timetable & rules",
            onClick = onNavigateToCalendar
        )

        AdminMenuRow(
            icon = Icons.Default.Campaign,
            title = "Announcements",
            subtitle = "Notices & bus timing updates",
            onClick = onNavigateToAnnouncements
        )

        AdminMenuRow(
            icon = Icons.Default.Analytics,
            title = "Student App Analytics",
            subtitle = "DAU, WAU, MAU & feature usage",
            onClick = onNavigateToAnalytics
        )

        AdminMenuRow(
            icon = Icons.Default.History,
            title = "Operations History",
            subtitle = "Audit log & recent actions",
            onClick = onNavigateToHistory
        )

        Spacer(modifier = Modifier.height(16.dp))

        // FleetX Updates & About Section
        com.college.bustracker.update.ui.UpdateCard()

        Spacer(modifier = Modifier.height(20.dp))
    }
}
