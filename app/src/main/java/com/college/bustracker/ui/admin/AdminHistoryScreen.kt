package com.college.bustracker.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.data.model.BusSwapHistory
import com.college.bustracker.data.model.DriverReplacementHistory
import com.college.bustracker.data.model.HistoryAuditLog
import com.college.bustracker.ui.common.SwissMonoPill
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.util.KolkataTimeFormatter

@Composable
fun AdminHistoryScreen(
    viewModel: AdminViewModel
) {
    val palette = FleetXTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) }
    val busSwapHistory by viewModel.busSwapHistory.collectAsState()
    val driverReplacementHistory by viewModel.driverReplacementHistory.collectAsState()
    val auditLogs by viewModel.historyAuditLogs.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    val debouncedQuery = com.college.bustracker.ui.common.rememberDebouncedState(searchQuery)
    var selectedTimeFilter by remember { mutableStateOf("ALL") } // ALL, TODAY, 7D, 30D
    var selectedStatusFilter by remember { mutableStateOf("ALL") }

    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var clearTargetType by remember { mutableStateOf("BUS_SWAP") }
    var clearStage by remember { mutableIntStateOf(1) }
    var isClearing by remember { mutableStateOf(false) }
    var clearResultMsg by remember { mutableStateOf<String?>(null) }

    val now = System.currentTimeMillis()
    val msPerDay = 86_400_000L

    val filteredBusSwaps = remember(busSwapHistory, debouncedQuery, selectedTimeFilter, selectedStatusFilter) {
        busSwapHistory.filter { item ->
            val matchSearch = debouncedQuery.isBlank() ||
                item.originalBusId.contains(debouncedQuery, ignoreCase = true) ||
                item.replacementBusId.contains(debouncedQuery, ignoreCase = true) ||
                item.reason.contains(debouncedQuery, ignoreCase = true) ||
                item.changedByName.contains(debouncedQuery, ignoreCase = true)

            val matchTime = when (selectedTimeFilter) {
                "TODAY" -> (now - item.createdAt) <= msPerDay
                "7D" -> (now - item.createdAt) <= (7 * msPerDay)
                "30D" -> (now - item.createdAt) <= (30 * msPerDay)
                else -> true
            }

            val matchStatus = when (selectedStatusFilter) {
                "ACTIVE" -> item.status.equals("ACTIVE", ignoreCase = true)
                "CANCELLED" -> item.status.equals("CANCELLED", ignoreCase = true)
                "COMPLETED" -> item.status.equals("COMPLETED", ignoreCase = true) || item.status.equals("RESOLVED", ignoreCase = true)
                else -> true
            }

            matchSearch && matchTime && matchStatus
        }
    }

    val filteredDriverReplacements = remember(driverReplacementHistory, debouncedQuery, selectedTimeFilter, selectedStatusFilter) {
        driverReplacementHistory.filter { item ->
            val matchSearch = debouncedQuery.isBlank() ||
                item.previousDriverName.contains(debouncedQuery, ignoreCase = true) ||
                item.replacementDriverName.contains(debouncedQuery, ignoreCase = true) ||
                item.busId.contains(debouncedQuery, ignoreCase = true) ||
                item.reason.contains(debouncedQuery, ignoreCase = true) ||
                item.changedByName.contains(debouncedQuery, ignoreCase = true)

            val matchTime = when (selectedTimeFilter) {
                "TODAY" -> (now - item.createdAt) <= msPerDay
                "7D" -> (now - item.createdAt) <= (7 * msPerDay)
                "30D" -> (now - item.createdAt) <= (30 * msPerDay)
                else -> true
            }

            val matchStatus = when (selectedStatusFilter) {
                "ACTIVE" -> item.status.equals("ACTIVE", ignoreCase = true)
                "CANCELLED" -> item.status.equals("CANCELLED", ignoreCase = true)
                "COMPLETED" -> item.status.equals("COMPLETED", ignoreCase = true) || item.status.equals("EXPIRED", ignoreCase = true)
                else -> true
            }

            matchSearch && matchTime && matchStatus
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
    ) {
        Surface(color = palette.surfaceCard, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Operations History",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurfaceCard
                        )
                        Text(
                            text = "ASIA/KOLKATA SERVER TIME",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textMuted
                        )
                    }

                    if (selectedTab != 2) {
                        OutlinedButton(
                            onClick = {
                                clearTargetType = if (selectedTab == 1) "DRIVER_REPLACEMENT" else "BUS_SWAP"
                                clearStage = 1
                                clearResultMsg = null
                                showClearHistoryDialog = true
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = palette.errorTint,
                                contentColor = palette.onErrorTint
                            ),
                            border = BorderStroke(1.dp, palette.error.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Pill Segmented Tabs
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp)
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val tabs = listOf(
                            Triple(0, "Swaps", busSwapHistory.size),
                            Triple(1, "Replacements", driverReplacementHistory.size),
                            Triple(2, "Audit", auditLogs.size)
                        )
                        tabs.forEach { (idx, label, count) ->
                            val isSelected = selectedTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (isSelected) palette.primary else Color.Transparent)
                                    .selectable(
                                        selected = isSelected,
                                        role = Role.Tab,
                                        onClick = { selectedTab = idx }
                                    )
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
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
            }
        }
        HorizontalDivider(color = palette.outline)

        if (selectedTab != 2) {
            Surface(color = palette.surfaceCard, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search bus, driver, or reason...", fontSize = 12.sp, color = palette.textSubtle) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.textMuted) },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(999.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.outline,
                            focusedContainerColor = palette.surface,
                            unfocusedContainerColor = palette.surface,
                            focusedTextColor = palette.onSurfaceCard,
                            unfocusedTextColor = palette.onSurfaceCard
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "ALL" to "All Time",
                            "TODAY" to "Today",
                            "7D" to "Last 7 Days",
                            "30D" to "Last 30 Days"
                        ).forEach { (key, label) ->
                            val sel = selectedTimeFilter == key
                            FilterChip(
                                selected = sel,
                                onClick = { selectedTimeFilter = key },
                                shape = RoundedCornerShape(999.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primary,
                                    selectedLabelColor = Color.White,
                                    containerColor = palette.surface,
                                    labelColor = palette.textMuted
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = sel,
                                    borderColor = if (sel) palette.primary else palette.outline
                                ),
                                label = { Text(label, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium) }
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        listOf("ALL" to "All Status", "ACTIVE" to "Active", "CANCELLED" to "Cancelled").forEach { (key, label) ->
                            val sel = selectedStatusFilter == key
                            FilterChip(
                                selected = sel,
                                onClick = { selectedStatusFilter = key },
                                shape = RoundedCornerShape(999.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primaryTint,
                                    selectedLabelColor = palette.onPrimaryTint,
                                    containerColor = palette.surface,
                                    labelColor = palette.textMuted
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = sel,
                                    borderColor = if (sel) palette.primary else palette.outline
                                ),
                                label = { Text(label, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium) }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = palette.outline)
        }

        when (selectedTab) {
            0 -> {
                if (filteredBusSwaps.isEmpty()) {
                    EmptyHistoryView(message = "No bus swap history matching criteria.")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredBusSwaps, key = { it.historyId }) { item ->
                            BusSwapHistoryCard(item)
                        }
                    }
                }
            }
            1 -> {
                if (filteredDriverReplacements.isEmpty()) {
                    EmptyHistoryView(message = "No driver replacement history matching criteria.")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredDriverReplacements, key = { it.historyId }) { item ->
                            DriverReplacementHistoryCard(item)
                        }
                    }
                }
            }
            2 -> {
                if (auditLogs.isEmpty()) {
                    EmptyHistoryView(message = "No clear history audit logs recorded.")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(auditLogs, key = { it.auditId }) { log ->
                            AuditLogCard(log)
                        }
                    }
                }
            }
        }
    }

    if (showClearHistoryDialog) {
        val targetName = if (clearTargetType == "BUS_SWAP") "Bus Swap History" else "Driver Replacement History"
        AlertDialog(
            onDismissRequest = { if (!isClearing) showClearHistoryDialog = false },
            containerColor = palette.surfaceCard,
            shape = RoundedCornerShape(20.dp),
            icon = {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = palette.error,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    if (clearStage == 1) "Clear $targetName?" else "Confirm Permanent Archival",
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurfaceCard
                )
            },
            text = {
                Column {
                    if (clearResultMsg != null) {
                        Text(clearResultMsg ?: "", color = palette.primary, fontWeight = FontWeight.Bold)
                    } else if (clearStage == 1) {
                        Text("You are requesting to clear $targetName.", fontSize = 13.sp, color = palette.onSurfaceCard)
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = palette.errorTint,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.error.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Safety Guarantees:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.onErrorTint)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("• Active bus swaps will NEVER be cancelled.", fontSize = 11.sp, color = palette.onErrorTint)
                                Text("• Active driver assignments & GPS tracking will NEVER be modified.", fontSize = 11.sp, color = palette.onErrorTint)
                                Text("• Bus routes, driver accounts, and student data are 100% untouched.", fontSize = 11.sp, color = palette.onErrorTint)
                                Text("• Only archived / completed / cancelled records will be cleared.", fontSize = 11.sp, color = palette.onErrorTint)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Do you want to proceed to the confirmation step?", fontSize = 12.sp, color = palette.textMuted)
                    } else {
                        Text("FINAL CONFIRMATION", fontWeight = FontWeight.Bold, color = palette.error, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "This action will archive historical records and record an unalterable entry in the Admin Audit Log.",
                            fontSize = 12.sp,
                            color = palette.textMuted
                        )
                    }
                }
            },
            confirmButton = {
                if (clearResultMsg != null) {
                    Button(
                        onClick = { showClearHistoryDialog = false },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                    ) {
                        Text("Close")
                    }
                } else if (clearStage == 1) {
                    Button(
                        onClick = { clearStage = 2 },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.error)
                    ) {
                        Text("Proceed")
                    }
                } else {
                    Button(
                        onClick = {
                            isClearing = true
                            if (clearTargetType == "BUS_SWAP") {
                                viewModel.clearBusSwapHistory { res ->
                                    isClearing = false
                                    res.fold(
                                        onSuccess = { count -> clearResultMsg = "Successfully cleared $count bus swap history records." },
                                        onFailure = { err -> clearResultMsg = "Failed: ${err.message}" }
                                    )
                                }
                            } else {
                                viewModel.clearDriverReplacementHistory { res ->
                                    isClearing = false
                                    res.fold(
                                        onSuccess = { count -> clearResultMsg = "Successfully cleared $count driver replacement history records." },
                                        onFailure = { err -> clearResultMsg = "Failed: ${err.message}" }
                                    )
                                }
                            }
                        },
                        enabled = !isClearing,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.error)
                    ) {
                        if (isClearing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Clear Records Now")
                        }
                    }
                }
            },
            dismissButton = {
                if (clearResultMsg == null) {
                    TextButton(onClick = { showClearHistoryDialog = false }, enabled = !isClearing) {
                        Text("Cancel", color = palette.textMuted)
                    }
                }
            }
        )
    }
}

@Composable
private fun BusSwapHistoryCard(item: BusSwapHistory) {
    val palette = FleetXTheme.colors
    Surface(
        color = palette.surfaceCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.originalBusId,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = palette.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = item.replacementBusId,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = palette.success
                    )
                }

                HistoryStatusBadge(status = item.status)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text("Reason: ${item.reason}", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = palette.onSurfaceCard)

            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(12.dp), tint = palette.textMuted)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = KolkataTimeFormatter.formatFullDateTime(item.createdAt),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Changed by: ${item.changedByName}", fontSize = 11.sp, color = palette.textSubtle)
                if (item.effectiveUntil > 0L) {
                    Text(
                        "End: ${KolkataTimeFormatter.formatTimeOnly(item.effectiveUntil)}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textSubtle
                    )
                }
            }
        }
    }
}

@Composable
private fun DriverReplacementHistoryCard(item: DriverReplacementHistory) {
    val palette = FleetXTheme.colors
    Surface(
        color = palette.surfaceCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    SwissMonoPill(
                        text = item.busId,
                        containerColor = palette.primaryTint,
                        contentColor = palette.onPrimaryTint
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "${item.previousDriverName} → ${item.replacementDriverName}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = palette.onSurfaceCard,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                HistoryStatusBadge(status = item.status)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text("Reason: ${item.reason}", fontSize = 13.sp, color = palette.onSurfaceCard)

            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(12.dp), tint = palette.textMuted)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = KolkataTimeFormatter.formatFullDateTime(item.createdAt),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Changed by: ${item.changedByName}", fontSize = 11.sp, color = palette.textSubtle)
                if (item.effectiveUntil > 0L) {
                    Text(
                        "Until: ${KolkataTimeFormatter.formatDateOnly(item.effectiveUntil)}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textSubtle
                    )
                }
            }
        }
    }
}

@Composable
private fun AuditLogCard(log: HistoryAuditLog) {
    val palette = FleetXTheme.colors
    Surface(
        color = palette.surfaceCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(log.action, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.primary)
                SwissMonoPill(
                    text = "${log.clearedCount} CLEARED",
                    containerColor = palette.primaryTint,
                    contentColor = palette.onPrimaryTint
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text("Admin: ${log.adminName} (${log.adminUid})", fontSize = 12.sp, color = palette.onSurfaceCard)
            Text(
                "Date: ${log.dateFormatted} at ${log.timeFormatted} (Asia/Kolkata)",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = palette.textMuted
            )
        }
    }
}

@Composable
private fun HistoryStatusBadge(status: String) {
    val palette = FleetXTheme.colors
    val (bg, fg) = when (status.uppercase()) {
        "ACTIVE", "COMPLETED", "RESOLVED" -> palette.successTint to palette.onSuccessTint
        "CANCELLED" -> palette.errorTint to palette.onErrorTint
        else -> palette.surfaceSubtle to palette.onSurfaceSubtle
    }
    SwissMonoPill(text = status.uppercase(), containerColor = bg, contentColor = fg)
}

@Composable
private fun EmptyHistoryView(message: String) {
    val palette = FleetXTheme.colors
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(palette.primaryTint, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(24.dp), tint = palette.onPrimaryTint)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(message, fontSize = 13.sp, color = palette.textMuted, fontWeight = FontWeight.Medium)
        }
    }
}
