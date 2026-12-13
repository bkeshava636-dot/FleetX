package com.college.bustracker.ui.admin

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.data.model.Bus
import com.college.bustracker.data.model.BusStop
import com.college.bustracker.data.model.Route
import com.college.bustracker.data.model.StopRequest
import com.college.bustracker.ui.common.SwissMonoPill
import com.college.bustracker.ui.theme.FleetXTheme
import java.util.Locale

@Composable
fun AdminRoutesScreen(
    currentSubTab: String?,
    onSelectSubTab: (String?) -> Unit,
    routes: List<Route>,
    buses: List<Bus>,
    stopRequests: List<StopRequest>,
    pendingStopRequestsCount: Int,
    selectedRouteForStops: Route?,
    onSelectRouteForStops: (Route?) -> Unit,
    onAddRouteClick: () -> Unit,
    onEditRouteClick: (Route) -> Unit,
    onDeleteRouteClick: (Route) -> Unit,
    onAddStopClick: (Route) -> Unit,
    onOpenMapStopCreator: (Route) -> Unit,
    onEditStopClick: (Route, BusStop) -> Unit,
    onMoveStopUp: (Route, BusStop) -> Unit,
    onMoveStopDown: (Route, BusStop) -> Unit,
    onDeleteStopClick: (Route, BusStop) -> Unit,
    onApproveStopRequest: (StopRequest, String, Double, Double, String?) -> Unit,
    onRejectStopRequest: (StopRequest, String?) -> Unit,
    onEditStopRequestDraft: (StopRequest, String, Double, Double, String?) -> Unit,
    onUploadSchedulePdf: ((Route) -> Unit)? = null,
    onViewSchedulePdf: ((Route) -> Unit)? = null,
    onRemoveSchedulePdf: ((Route) -> Unit)? = null,
    onNavigateToCalendar: (() -> Unit)? = null
) {
    val palette = FleetXTheme.colors
    when (currentSubTab) {
        "routes" -> {
            RoutesSubScreen(
                routes = routes,
                buses = buses,
                onBack = { onSelectSubTab(null) },
                onAddRouteClick = onAddRouteClick,
                onEditRouteClick = onEditRouteClick,
                onManageStopsClick = { route ->
                    onSelectRouteForStops(route)
                    onSelectSubTab("stops")
                },
                onDeleteRouteClick = onDeleteRouteClick,
                onUploadSchedulePdf = onUploadSchedulePdf,
                onViewSchedulePdf = onViewSchedulePdf,
                onRemoveSchedulePdf = onRemoveSchedulePdf
            )
        }
        "stops" -> {
            StopsSubScreen(
                routes = routes,
                selectedRoute = selectedRouteForStops ?: routes.firstOrNull(),
                onSelectRoute = onSelectRouteForStops,
                onBack = { onSelectSubTab(null) },
                onAddStopClick = onAddStopClick,
                onOpenMapCreator = onOpenMapStopCreator,
                onEditStopClick = onEditStopClick,
                onMoveStopUp = onMoveStopUp,
                onMoveStopDown = onMoveStopDown,
                onDeleteStopClick = onDeleteStopClick
            )
        }
        "stop_requests" -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.surface)
            ) {
                AdminSubScreenHeader(
                    title = "Stop Requests",
                    subtitle = "$pendingStopRequestsCount PENDING REVIEW",
                    onBack = { onSelectSubTab(null) }
                )
                StopRequestsTabContent(
                    requests = stopRequests,
                    routes = routes,
                    onApprove = onApproveStopRequest,
                    onReject = onRejectStopRequest,
                    onEditDraft = onEditStopRequestDraft
                )
            }
        }
        else -> {
            RoutesHubScreen(
                routesCount = routes.size,
                totalStopsCount = routes.sumOf { it.stops.size },
                pendingStopRequestsCount = pendingStopRequestsCount,
                onNavigate = onSelectSubTab,
                onNavigateToCalendar = onNavigateToCalendar
            )
        }
    }
}

@Composable
private fun RoutesHubScreen(
    routesCount: Int,
    totalStopsCount: Int,
    pendingStopRequestsCount: Int,
    onNavigate: (String) -> Unit,
    onNavigateToCalendar: (() -> Unit)? = null
) {
    val palette = FleetXTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
            .padding(16.dp)
    ) {
        AdminSectionTitle(title = "ROUTES & STOPS")

        AdminMenuRow(
            icon = Icons.Default.Route,
            title = "Routes",
            subtitle = "Manage $routesCount transit routes and assigned buses",
            onClick = { onNavigate("routes") }
        )

        AdminMenuRow(
            icon = Icons.Default.Place,
            title = "Stops",
            subtitle = "Manage $totalStopsCount stops and stop ordering",
            onClick = { onNavigate("stops") }
        )

        AdminMenuRow(
            icon = Icons.Default.Place,
            title = "Stop Requests",
            subtitle = "Review proposed stops ($pendingStopRequestsCount pending)",
            badgeCount = pendingStopRequestsCount,
            badgeColor = palette.warning,
            onClick = { onNavigate("stop_requests") }
        )

        AdminMenuRow(
            icon = Icons.Default.Description,
            title = "All Routes Timetable (PDF)",
            subtitle = "Manage college-wide timetable PDF for all students & drivers",
            onClick = { onNavigateToCalendar?.invoke() }
        )
    }
}

@Composable
private fun RoutesSubScreen(
    routes: List<Route>,
    buses: List<Bus>,
    onBack: () -> Unit,
    onAddRouteClick: () -> Unit,
    onEditRouteClick: (Route) -> Unit,
    onManageStopsClick: (Route) -> Unit,
    onDeleteRouteClick: (Route) -> Unit,
    onUploadSchedulePdf: ((Route) -> Unit)? = null,
    onViewSchedulePdf: ((Route) -> Unit)? = null,
    onRemoveSchedulePdf: ((Route) -> Unit)? = null
) {
    val palette = FleetXTheme.colors
    var searchQuery by remember { mutableStateOf("") }

    val filteredRoutes = remember(routes, searchQuery) {
        routes.filter { route ->
            searchQuery.isBlank() ||
                route.name.contains(searchQuery, ignoreCase = true) ||
                route.routeId.contains(searchQuery, ignoreCase = true)
        }.sortedBy { it.name }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
    ) {
        AdminSubScreenHeader(
            title = "Routes",
            subtitle = "${filteredRoutes.size} ROUTES",
            onBack = onBack,
            actions = {
                Button(
                    onClick = onAddRouteClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Route", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            AdminSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search routes..."
            )
        }

        if (filteredRoutes.isEmpty()) {
            AdminEmptyPlaceholder(
                icon = Icons.Default.Route,
                title = "No routes found",
                subtitle = if (searchQuery.isNotBlank()) "Try another search term" else "Add a route to get started"
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredRoutes, key = { it.routeId }) { route ->
                    val assignedBuses = buses.filter { it.routeId.equals(route.routeId, ignoreCase = true) }
                    val busListStr = if (assignedBuses.isNotEmpty()) {
                        assignedBuses.joinToString(", ") { it.busNumber }
                    } else "UNASSIGNED"

                    RouteCompactRow(
                        route = route,
                        busListStr = busListStr,
                        stopsCount = route.stops.size,
                        onEdit = { onEditRouteClick(route) },
                        onManageStops = { onManageStopsClick(route) },
                        onDelete = { onDeleteRouteClick(route) },
                        onUploadPdf = { onUploadSchedulePdf?.invoke(route) },
                        onViewPdf = { onViewSchedulePdf?.invoke(route) },
                        onRemovePdf = { onRemoveSchedulePdf?.invoke(route) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteCompactRow(
    route: Route,
    busListStr: String,
    stopsCount: Int,
    onEdit: () -> Unit,
    onManageStops: () -> Unit,
    onDelete: () -> Unit,
    onUploadPdf: (() -> Unit)? = null,
    onViewPdf: (() -> Unit)? = null,
    onRemovePdf: (() -> Unit)? = null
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = route.routeId,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textMuted
                    )
                    SwissMonoPill(
                        text = busListStr,
                        containerColor = palette.primaryTint,
                        contentColor = palette.onPrimaryTint
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = route.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = palette.onSurfaceCard
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = String.format(Locale.US, "%02d STOPS", stopsCount),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted
                )

                if (!route.schedulePdfUrl.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    SwissMonoPill(
                        text = route.schedulePdfName ?: "Timetable PDF",
                        containerColor = palette.primaryTint,
                        contentColor = palette.onPrimaryTint
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Route Actions",
                        tint = palette.textMuted
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = palette.surfaceCard
                ) {
                    DropdownMenuItem(
                        text = { Text("Manage Stops ($stopsCount)", color = palette.onSurfaceCard) },
                        onClick = {
                            showMenu = false
                            onManageStops()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Edit Route", color = palette.onSurfaceCard) },
                        onClick = {
                            showMenu = false
                            onEdit()
                        }
                    )
                    if (!route.schedulePdfUrl.isNullOrBlank()) {
                        DropdownMenuItem(
                            text = { Text("View Timetable (PDF)", color = palette.onSurfaceCard) },
                            onClick = {
                                showMenu = false
                                onViewPdf?.invoke()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Replace Timetable (PDF)", color = palette.onSurfaceCard) },
                            onClick = {
                                showMenu = false
                                onUploadPdf?.invoke()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Remove Timetable (PDF)", color = palette.error) },
                            onClick = {
                                showMenu = false
                                onRemovePdf?.invoke()
                            }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Upload Timetable (PDF)", color = palette.onSurfaceCard) },
                            onClick = {
                                showMenu = false
                                onUploadPdf?.invoke()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete Route", color = palette.error) },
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
private fun StopsSubScreen(
    routes: List<Route>,
    selectedRoute: Route?,
    onSelectRoute: (Route?) -> Unit,
    onBack: () -> Unit,
    onAddStopClick: (Route) -> Unit,
    onOpenMapCreator: (Route) -> Unit,
    onEditStopClick: (Route, BusStop) -> Unit,
    onMoveStopUp: (Route, BusStop) -> Unit,
    onMoveStopDown: (Route, BusStop) -> Unit,
    onDeleteStopClick: (Route, BusStop) -> Unit
) {
    val palette = FleetXTheme.colors
    var showRoutePicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
    ) {
        AdminSubScreenHeader(
            title = "Manage Stops",
            subtitle = selectedRoute?.name ?: "Select a route",
            onBack = onBack,
            actions = {
                if (selectedRoute != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onOpenMapCreator(selectedRoute) },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, palette.outline),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.onSurfaceCard)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Map", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.onSurfaceCard)
                        }
                        Button(
                            onClick = { onAddStopClick(selectedRoute) },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Stop", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        )

        Surface(
            color = palette.surfaceCard,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, palette.outline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable { showRoutePicker = true }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SELECTED ROUTE",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = selectedRoute?.name ?: "Tap to choose route",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurfaceCard,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = palette.textMuted
                    )
                }

                DropdownMenu(
                    expanded = showRoutePicker,
                    onDismissRequest = { showRoutePicker = false },
                    containerColor = palette.surfaceCard
                ) {
                    routes.forEach { route ->
                        DropdownMenuItem(
                            text = { Text("${route.name} (${route.stops.size} stops)", color = palette.onSurfaceCard) },
                            onClick = {
                                showRoutePicker = false
                                onSelectRoute(route)
                            }
                        )
                    }
                }
            }
        }

        if (selectedRoute == null || selectedRoute.stops.isEmpty()) {
            AdminEmptyPlaceholder(
                icon = Icons.Default.Place,
                title = "No stops in this route",
                subtitle = "Use '+ Add Stop' or 'Map' to create stops."
            )
        } else {
            val sortedStops = remember(selectedRoute.stops) {
                selectedRoute.stops.sortedBy { it.order }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(sortedStops, key = { _, stop -> stop.stopId }) { index, stop ->
                    StopCompactRow(
                        index = index,
                        totalStops = sortedStops.size,
                        stop = stop,
                        onEdit = { onEditStopClick(selectedRoute, stop) },
                        onMoveUp = { onMoveStopUp(selectedRoute, stop) },
                        onMoveDown = { onMoveStopDown(selectedRoute, stop) },
                        onDelete = { onDeleteStopClick(selectedRoute, stop) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StopCompactRow(
    index: Int,
    totalStops: Int,
    stop: BusStop,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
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
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(if (index == 0) palette.primary else palette.primaryTint, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = String.format(Locale.US, "%02d", index + 1),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = if (index == 0) Color.White else palette.onPrimaryTint
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stop.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = palette.onSurfaceCard
                )
                Text(
                    text = String.format(Locale.US, "%.5f, %.5f", stop.latitude, stop.longitude),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted
                )
            }

            IconButton(
                onClick = onMoveUp,
                enabled = index > 0,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    Icons.Default.ArrowUpward,
                    contentDescription = "Move Up",
                    tint = if (index > 0) palette.textMuted else palette.outlineStrong,
                    modifier = Modifier.size(16.dp)
                )
            }

            IconButton(
                onClick = onMoveDown,
                enabled = index < totalStops - 1,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    Icons.Default.ArrowDownward,
                    contentDescription = "Move Down",
                    tint = if (index < totalStops - 1) palette.textMuted else palette.outlineStrong,
                    modifier = Modifier.size(16.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Stop Actions",
                        tint = palette.textMuted
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = palette.surfaceCard
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit Stop", color = palette.onSurfaceCard) },
                        onClick = {
                            showMenu = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Stop", color = palette.error) },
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
