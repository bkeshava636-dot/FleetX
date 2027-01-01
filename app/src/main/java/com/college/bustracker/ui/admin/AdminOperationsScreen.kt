package com.college.bustracker.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.data.model.Bus
import com.college.bustracker.data.model.BusSwap
import com.college.bustracker.data.model.Route
import com.college.bustracker.data.model.TemporaryAssignment
import com.college.bustracker.data.model.UserProfile
import com.college.bustracker.data.model.UserRole
import com.college.bustracker.ui.common.SwissMonoPill
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.util.TemporaryDurationHelper

@Composable
fun AdminOperationsScreen(
    currentSubTab: String?,
    onSelectSubTab: (String?) -> Unit,
    buses: List<Bus>,
    routes: List<Route>,
    allDrivers: List<UserProfile>,
    temporaryAssignments: List<TemporaryAssignment>,
    swaps: List<BusSwap>,
    onAddBusClick: () -> Unit,
    onToggleBusActive: (String, Boolean) -> Unit,
    onAssignDriverClick: (Bus) -> Unit,
    onUnassignDriverClick: (Bus) -> Unit,
    onChangeRouteClick: (Bus) -> Unit,
    onDeleteBusClick: (Bus) -> Unit,
    onAddDriverClick: () -> Unit,
    onEditDriverClick: (UserProfile) -> Unit,
    onToggleDriverActive: (UserProfile, Boolean) -> Unit,
    onDeleteDriverClick: (UserProfile) -> Unit,
    onResetDriverPasswordClick: (UserProfile) -> Unit,
    onAddReplacementClick: () -> Unit,
    onCancelReplacementClick: (TemporaryAssignment) -> Unit,
    onAddSwapClick: () -> Unit,
    onCancelSwapClick: (BusSwap) -> Unit
) {
    when (currentSubTab) {
        "buses" -> {
            BusesSubScreen(
                buses = buses,
                routes = routes,
                allDrivers = allDrivers,
                onBack = { onSelectSubTab(null) },
                onAddBusClick = onAddBusClick,
                onToggleBusActive = onToggleBusActive,
                onAssignDriverClick = onAssignDriverClick,
                onUnassignDriverClick = onUnassignDriverClick,
                onChangeRouteClick = onChangeRouteClick,
                onDeleteBusClick = onDeleteBusClick
            )
        }
        "drivers" -> {
            DriversSubScreen(
                drivers = allDrivers,
                buses = buses,
                onBack = { onSelectSubTab(null) },
                onAddDriverClick = onAddDriverClick,
                onEditDriverClick = onEditDriverClick,
                onToggleDriverActive = onToggleDriverActive,
                onDeleteDriverClick = onDeleteDriverClick,
                onResetPasswordClick = onResetDriverPasswordClick,
                onAssignBusClick = { driver ->
                    val bus = buses.find { it.driverId == driver.uid } ?: buses.firstOrNull()
                    if (bus != null) onAssignDriverClick(bus)
                }
            )
        }
        "replacements" -> {
            ReplacementsSubScreen(
                replacements = temporaryAssignments,
                onBack = { onSelectSubTab(null) },
                onAddReplacementClick = onAddReplacementClick,
                onCancelReplacementClick = onCancelReplacementClick
            )
        }
        "swaps" -> {
            BusSwapsSubScreen(
                swaps = swaps,
                onBack = { onSelectSubTab(null) },
                onAddSwapClick = onAddSwapClick,
                onCancelSwapClick = onCancelSwapClick
            )
        }
        else -> {
            OperationsHubScreen(
                busesCount = buses.size,
                driversCount = allDrivers.size,
                activeReplacementsCount = temporaryAssignments.count { it.isActive(System.currentTimeMillis()) },
                activeSwapsCount = swaps.count { it.status == "ACTIVE" },
                onNavigate = onSelectSubTab
            )
        }
    }
}

@Composable
private fun OperationsHubScreen(
    busesCount: Int,
    driversCount: Int,
    activeReplacementsCount: Int,
    activeSwapsCount: Int,
    onNavigate: (String) -> Unit
) {
    val palette = FleetXTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
            .padding(16.dp)
    ) {
        AdminSectionTitle(title = "FLEET & STAFF OPERATIONS")

        AdminMenuRow(
            icon = Icons.Default.DirectionsBus,
            title = "Buses",
            subtitle = "Manage $busesCount buses and driver assignments",
            onClick = { onNavigate("buses") }
        )

        AdminMenuRow(
            icon = Icons.Default.Person,
            title = "Drivers",
            subtitle = "Manage $driversCount drivers and bus assignments",
            onClick = { onNavigate("drivers") }
        )

        AdminMenuRow(
            icon = Icons.Default.Cached,
            title = "Replacements",
            subtitle = "Temporary driver replacements ($activeReplacementsCount active)",
            badgeCount = activeReplacementsCount,
            badgeColor = palette.primary,
            onClick = { onNavigate("replacements") }
        )

        AdminMenuRow(
            icon = Icons.Default.SwapHoriz,
            title = "Bus Swaps",
            subtitle = "Manage temporary bus swaps ($activeSwapsCount active)",
            badgeCount = activeSwapsCount,
            badgeColor = palette.warning,
            onClick = { onNavigate("swaps") }
        )
    }
}

@Composable
private fun BusesSubScreen(
    buses: List<Bus>,
    routes: List<Route>,
    allDrivers: List<UserProfile>,
    onBack: () -> Unit,
    onAddBusClick: () -> Unit,
    onToggleBusActive: (String, Boolean) -> Unit,
    onAssignDriverClick: (Bus) -> Unit,
    onUnassignDriverClick: (Bus) -> Unit,
    onChangeRouteClick: (Bus) -> Unit,
    onDeleteBusClick: (Bus) -> Unit
) {
    val palette = FleetXTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    val debouncedQuery = com.college.bustracker.ui.common.rememberDebouncedState(searchQuery)
    var selectedFilter by remember { mutableStateOf("All") }
    val routeNameById = remember(routes) {
        routes.associateBy({ it.routeId }, { it.name })
    }

    val filteredBuses = remember(buses, routes, debouncedQuery, selectedFilter) {
        buses.filter { bus ->
            val resolvedRouteName = routeNameById[bus.routeId] ?: ""
            val matchesSearch = debouncedQuery.isBlank() ||
                bus.busNumber.contains(debouncedQuery, ignoreCase = true) ||
                bus.busId.contains(debouncedQuery, ignoreCase = true) ||
                bus.routeId.contains(debouncedQuery, ignoreCase = true) ||
                resolvedRouteName.contains(debouncedQuery, ignoreCase = true) ||
                (bus.driverName ?: "").contains(debouncedQuery, ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
                "Active" -> bus.active
                "Unassigned" -> bus.driverId.isNullOrBlank()
                else -> true
            }
            matchesSearch && matchesFilter
        }.sortedWith(compareBy({ it.numericBusNumber }, { it.busNumber }))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
    ) {
        AdminSubScreenHeader(
            title = "Buses",
            subtitle = "${filteredBuses.size} OF ${buses.size} BUSES",
            onBack = onBack,
            actions = {
                Button(
                    onClick = onAddBusClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Bus", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            AdminSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search buses, routes, drivers..."
            )

            Spacer(modifier = Modifier.height(8.dp))

            AdminFilterChips(
                options = listOf("All", "Active", "Unassigned"),
                selectedOption = selectedFilter,
                onOptionSelected = { selectedFilter = it }
            )
        }

        if (filteredBuses.isEmpty()) {
            AdminEmptyPlaceholder(
                icon = Icons.Default.DirectionsBus,
                title = "No buses found",
                subtitle = if (searchQuery.isNotBlank()) "Try another search term" else "Add a bus to get started"
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredBuses, key = { it.busId }) { bus ->
                    val routeName = routes.find { it.routeId.equals(bus.routeId, ignoreCase = true) }?.name ?: bus.routeId
                    val driverName = bus.driverName ?: allDrivers.find { it.uid == bus.driverId }?.name ?: "Unassigned"

                    BusCompactRow(
                        bus = bus,
                        routeName = routeName,
                        driverName = driverName,
                        onToggleActive = { onToggleBusActive(bus.busId, !bus.active) },
                        onAssignDriver = { onAssignDriverClick(bus) },
                        onUnassignDriver = { onUnassignDriverClick(bus) },
                        onChangeRoute = { onChangeRouteClick(bus) },
                        onDelete = { onDeleteBusClick(bus) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BusCompactRow(
    bus: Bus,
    routeName: String,
    driverName: String,
    onToggleActive: () -> Unit,
    onAssignDriver: () -> Unit,
    onUnassignDriver: () -> Unit,
    onChangeRoute: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = FleetXTheme.colors
    var showMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = bus.busNumber,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        color = palette.onSurfaceCard
                    )
                    AdminStatusBadge(
                        text = if (bus.active) "ACTIVE" else "INACTIVE",
                        isActive = bus.active
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = routeName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.onSurfaceCard,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Driver: $driverName",
                    fontSize = 12.sp,
                    color = if (driverName != "Unassigned") palette.textMuted else palette.textSubtle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Bus Actions",
                        tint = palette.textMuted
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = palette.surfaceCard
                ) {
                    DropdownMenuItem(
                        text = { Text("Assign Driver", color = palette.onSurfaceCard) },
                        onClick = {
                            showMenu = false
                            onAssignDriver()
                        }
                    )
                    if (!bus.driverId.isNullOrBlank()) {
                        DropdownMenuItem(
                            text = { Text("Unassign Driver", color = palette.onSurfaceCard) },
                            onClick = {
                                showMenu = false
                                onUnassignDriver()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Change Route", color = palette.onSurfaceCard) },
                        onClick = {
                            showMenu = false
                            onChangeRoute()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (bus.active) "Set Inactive" else "Set Active", color = palette.onSurfaceCard) },
                        onClick = {
                            showMenu = false
                            onToggleActive()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Bus", color = palette.error) },
                        onClick = {
                            showMenu = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DriversSubScreen(
    drivers: List<UserProfile>,
    buses: List<Bus>,
    onBack: () -> Unit,
    onAddDriverClick: () -> Unit,
    onEditDriverClick: (UserProfile) -> Unit,
    onToggleDriverActive: (UserProfile, Boolean) -> Unit,
    onDeleteDriverClick: (UserProfile) -> Unit,
    onResetPasswordClick: (UserProfile) -> Unit,
    onAssignBusClick: (UserProfile) -> Unit
) {
    val palette = FleetXTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }

    val filteredDrivers = remember(drivers, buses, searchQuery, selectedFilter) {
        drivers.filter { it.role == UserRole.DRIVER }.filter { driver ->
            val matchesSearch = searchQuery.isBlank() ||
                driver.name.contains(searchQuery, ignoreCase = true) ||
                driver.customId.contains(searchQuery, ignoreCase = true) ||
                (driver.phoneNumber ?: "").contains(searchQuery)
            val assignedBus = buses.find { it.driverId == driver.uid }
            val matchesFilter = when (selectedFilter) {
                "Assigned" -> assignedBus != null
                "Unassigned" -> assignedBus == null
                "Inactive" -> !driver.active
                else -> true
            }
            matchesSearch && matchesFilter
        }.sortedBy { it.name }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
    ) {
        AdminSubScreenHeader(
            title = "Drivers",
            subtitle = "${filteredDrivers.size} OF ${drivers.count { it.role == UserRole.DRIVER }} DRIVERS",
            onBack = onBack,
            actions = {
                Button(
                    onClick = onAddDriverClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Driver", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            AdminSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search drivers by name, ID, or phone..."
            )

            Spacer(modifier = Modifier.height(8.dp))

            AdminFilterChips(
                options = listOf("All", "Assigned", "Unassigned", "Inactive"),
                selectedOption = selectedFilter,
                onOptionSelected = { selectedFilter = it }
            )
        }

        if (filteredDrivers.isEmpty()) {
            AdminEmptyPlaceholder(
                icon = Icons.Default.Person,
                title = "No drivers found",
                subtitle = if (searchQuery.isNotBlank()) "Try another search term" else "Add a driver to get started"
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredDrivers, key = { it.uid }) { driver ->
                    val assignedBus = buses.find { it.driverId == driver.uid }
                    val busLabel = assignedBus?.busNumber ?: "UNASSIGNED"

                    DriverCompactRow(
                        driver = driver,
                        assignedBusLabel = busLabel,
                        onEdit = { onEditDriverClick(driver) },
                        onToggleActive = { onToggleDriverActive(driver, !driver.active) },
                        onAssignBus = { onAssignBusClick(driver) },
                        onResetPassword = { onResetPasswordClick(driver) },
                        onDelete = { onDeleteDriverClick(driver) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DriverCompactRow(
    driver: UserProfile,
    assignedBusLabel: String,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onAssignBus: () -> Unit,
    onResetPassword: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = FleetXTheme.colors
    var showMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = driver.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = palette.onSurfaceCard
                    )
                    AdminStatusBadge(
                        text = if (driver.active) "ACTIVE" else "INACTIVE",
                        isActive = driver.active
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                val phoneSuffix = if (!driver.phoneNumber.isNullOrBlank()) " · ${driver.phoneNumber}" else ""
                Text(
                    text = "${driver.customId.ifBlank { "DRV" }} · $assignedBusLabel$phoneSuffix",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Driver Actions",
                        tint = palette.textMuted
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = palette.surfaceCard
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit Details", color = palette.onSurfaceCard) },
                        onClick = {
                            showMenu = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Assign / Change Bus", color = palette.onSurfaceCard) },
                        onClick = {
                            showMenu = false
                            onAssignBus()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Reset Password", color = palette.onSurfaceCard) },
                        onClick = {
                            showMenu = false
                            onResetPassword()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (driver.active) "Deactivate Driver" else "Activate Driver", color = palette.onSurfaceCard) },
                        onClick = {
                            showMenu = false
                            onToggleActive()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Driver", color = palette.error) },
                        onClick = {
                            showMenu = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplacementsSubScreen(
    replacements: List<TemporaryAssignment>,
    onBack: () -> Unit,
    onAddReplacementClick: () -> Unit,
    onCancelReplacementClick: (TemporaryAssignment) -> Unit
) {
    val palette = FleetXTheme.colors
    var selectedFilter by remember { mutableStateOf("All") }
    val now = System.currentTimeMillis()

    val filteredReplacements = remember(replacements, selectedFilter) {
        replacements.filter { r ->
            when (selectedFilter) {
                "Active" -> r.isActive(now)
                "Upcoming" -> r.isUpcoming(now)
                "Cancelled" -> r.isCancelled()
                else -> true
            }
        }.sortedByDescending { it.startAt }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
    ) {
        AdminSubScreenHeader(
            title = "Temporary Replacements",
            subtitle = "${filteredReplacements.size} REPLACEMENTS",
            onBack = onBack,
            actions = {
                Button(
                    onClick = onAddReplacementClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            AdminFilterChips(
                options = listOf("All", "Active", "Upcoming", "Cancelled"),
                selectedOption = selectedFilter,
                onOptionSelected = { selectedFilter = it }
            )
        }

        if (filteredReplacements.isEmpty()) {
            AdminEmptyPlaceholder(
                icon = Icons.Default.Cached,
                title = "No replacements",
                subtitle = "No temporary driver replacements match this filter."
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredReplacements, key = { it.assignmentId }) { assignment ->
                    ReplacementCompactRow(
                        assignment = assignment,
                        now = now,
                        onCancel = { onCancelReplacementClick(assignment) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplacementCompactRow(
    assignment: TemporaryAssignment,
    now: Long,
    onCancel: () -> Unit
) {
    val palette = FleetXTheme.colors
    var showMenu by remember { mutableStateOf(false) }
    val status = assignment.getStatus()
    val isCancelled = assignment.isCancelled()
    val isActive = assignment.isActive(now)

    val (badgeBg, badgeFg) = when {
        isCancelled -> palette.errorTint to palette.onErrorTint
        isActive -> palette.successTint to palette.onSuccessTint
        else -> palette.primaryTint to palette.onPrimaryTint
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = assignment.busId,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        color = palette.onSurfaceCard
                    )
                    SwissMonoPill(
                        text = status.uppercase(),
                        containerColor = badgeBg,
                        contentColor = badgeFg
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${assignment.permanentDriverName} → ${assignment.replacementDriverName}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onSurfaceCard
                )

                val windowStr = TemporaryDurationHelper.formatCancelWindow(assignment.startAt, assignment.endAt)
                Text(
                    text = windowStr,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted
                )
            }

            if (!isCancelled) {
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Replacement Actions",
                            tint = palette.textMuted
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = palette.surfaceCard
                    ) {
                        DropdownMenuItem(
                            text = { Text("Cancel Replacement", color = palette.error) },
                            onClick = {
                                showMenu = false
                                onCancel()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BusSwapsSubScreen(
    swaps: List<BusSwap>,
    onBack: () -> Unit,
    onAddSwapClick: () -> Unit,
    onCancelSwapClick: (BusSwap) -> Unit
) {
    val palette = FleetXTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
    ) {
        AdminSubScreenHeader(
            title = "Bus Swaps",
            subtitle = "${swaps.size} TOTAL SWAPS",
            onBack = onBack,
            actions = {
                Button(
                    onClick = onAddSwapClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Swap", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        )

        if (swaps.isEmpty()) {
            AdminEmptyPlaceholder(
                icon = Icons.Default.SwapHoriz,
                title = "No bus swaps",
                subtitle = "Active and historical bus swaps will appear here."
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 10.dp)
            ) {
                items(swaps, key = { it.swapId }) { swap ->
                    BusSwapCompactRow(
                        swap = swap,
                        onCancel = { onCancelSwapClick(swap) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BusSwapCompactRow(
    swap: BusSwap,
    onCancel: () -> Unit
) {
    val palette = FleetXTheme.colors
    var showMenu by remember { mutableStateOf(false) }
    val isActive = swap.status == "ACTIVE"

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${swap.originalBusId} → ${swap.replacementBusId}",
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        color = palette.onSurfaceCard
                    )
                    AdminStatusBadge(
                        text = swap.status,
                        isActive = isActive
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = swap.message.ifBlank { "Maintenance / operational swap" },
                    fontSize = 12.sp,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isActive) {
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Swap Actions",
                            tint = palette.textMuted
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = palette.surfaceCard
                    ) {
                        DropdownMenuItem(
                            text = { Text("Cancel Swap", color = palette.error) },
                            onClick = {
                                showMenu = false
                                onCancel()
                            }
                        )
                    }
                }
            }
        }
    }
}
