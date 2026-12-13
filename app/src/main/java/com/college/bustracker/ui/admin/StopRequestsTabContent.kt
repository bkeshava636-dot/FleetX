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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.data.model.Route
import com.college.bustracker.data.model.StopRequest
import com.college.bustracker.ui.common.EmptyStateCard
import com.college.bustracker.ui.common.SwissMonoPill
import com.college.bustracker.ui.theme.FleetXTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StopRequestsTabContent(
    requests: List<StopRequest>,
    routes: List<Route>,
    onApprove: (request: StopRequest, name: String, lat: Double, lng: Double, note: String?) -> Unit,
    onReject: (request: StopRequest, reason: String?) -> Unit,
    onEditDraft: (request: StopRequest, name: String, lat: Double, lng: Double, note: String?) -> Unit
) {
    val palette = FleetXTheme.colors
    var selectedFilter by remember { mutableStateOf(StopRequest.STATUS_PENDING) }

    var requestToEdit by remember { mutableStateOf<StopRequest?>(null) }
    var requestToApprove by remember { mutableStateOf<StopRequest?>(null) }
    var requestToReject by remember { mutableStateOf<StopRequest?>(null) }

    val filteredList = remember(requests, selectedFilter) {
        requests.filter { it.status.equals(selectedFilter, ignoreCase = true) }
    }

    val pendingCount = remember(requests) { requests.count { it.status == StopRequest.STATUS_PENDING } }
    val approvedCount = remember(requests) { requests.count { it.status == StopRequest.STATUS_APPROVED } }
    val rejectedCount = remember(requests) { requests.count { it.status == StopRequest.STATUS_REJECTED } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == StopRequest.STATUS_PENDING,
                onClick = { selectedFilter = StopRequest.STATUS_PENDING },
                shape = RoundedCornerShape(999.dp),
                label = { Text("Pending ($pendingCount)", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.warningTint,
                    selectedLabelColor = palette.onWarningTint,
                    containerColor = palette.surfaceCard,
                    labelColor = palette.textMuted
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedFilter == StopRequest.STATUS_PENDING,
                    borderColor = if (selectedFilter == StopRequest.STATUS_PENDING) palette.warning else palette.outline
                )
            )
            FilterChip(
                selected = selectedFilter == StopRequest.STATUS_APPROVED,
                onClick = { selectedFilter = StopRequest.STATUS_APPROVED },
                shape = RoundedCornerShape(999.dp),
                label = { Text("Approved ($approvedCount)", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.successTint,
                    selectedLabelColor = palette.onSuccessTint,
                    containerColor = palette.surfaceCard,
                    labelColor = palette.textMuted
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedFilter == StopRequest.STATUS_APPROVED,
                    borderColor = if (selectedFilter == StopRequest.STATUS_APPROVED) palette.success else palette.outline
                )
            )
            FilterChip(
                selected = selectedFilter == StopRequest.STATUS_REJECTED,
                onClick = { selectedFilter = StopRequest.STATUS_REJECTED },
                shape = RoundedCornerShape(999.dp),
                label = { Text("Rejected ($rejectedCount)", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.errorTint,
                    selectedLabelColor = palette.onErrorTint,
                    containerColor = palette.surfaceCard,
                    labelColor = palette.textMuted
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedFilter == StopRequest.STATUS_REJECTED,
                    borderColor = if (selectedFilter == StopRequest.STATUS_REJECTED) palette.error else palette.outline
                )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filteredList.isEmpty()) {
            EmptyStateCard(
                title = "No ${selectedFilter.lowercase().replaceFirstChar { it.uppercase() }} Requests",
                description = when (selectedFilter) {
                    StopRequest.STATUS_PENDING -> "No pending stop proposals submitted right now."
                    StopRequest.STATUS_APPROVED -> "No stop proposals have been approved yet."
                    else -> "No stop proposals have been rejected."
                },
                icon = Icons.Default.Place
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredList, key = { it.requestId }) { req ->
                    val matchedRoute = routes.find { it.routeId.equals(req.routeId, ignoreCase = true) }
                    StopRequestCard(
                        request = req,
                        routeName = matchedRoute?.name ?: req.routeId,
                        onEdit = { requestToEdit = req },
                        onApprove = { requestToApprove = req },
                        onReject = { requestToReject = req }
                    )
                }
            }
        }
    }

    val editing = requestToEdit
    if (editing != null) {
        EditStopRequestDialog(
            request = editing,
            onDismiss = { requestToEdit = null },
            onSave = { name, lat, lng, note ->
                onEditDraft(editing, name, lat, lng, note)
                requestToEdit = null
            }
        )
    }

    val approving = requestToApprove
    if (approving != null) {
        val matchedRoute = routes.find { it.routeId.equals(approving.routeId, ignoreCase = true) }
        ApproveStopRequestDialog(
            request = approving,
            routeName = matchedRoute?.name ?: approving.routeId,
            onDismiss = { requestToApprove = null },
            onConfirm = { finalName, finalLat, finalLng, note ->
                onApprove(approving, finalName, finalLat, finalLng, note)
                requestToApprove = null
            }
        )
    }

    val rejecting = requestToReject
    if (rejecting != null) {
        RejectStopRequestDialog(
            request = rejecting,
            onDismiss = { requestToReject = null },
            onConfirm = { reason ->
                onReject(rejecting, reason)
                requestToReject = null
            }
        )
    }
}

@Composable
fun StopRequestCard(
    request: StopRequest,
    routeName: String,
    onEdit: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val palette = FleetXTheme.colors
    val dateStr = remember(request.createdAt) {
        if (request.createdAt > 0) {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(request.createdAt))
        } else "—"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SwissMonoPill(
                        text = request.busId.uppercase(),
                        containerColor = palette.primaryTint,
                        contentColor = palette.onPrimaryTint
                    )
                    Text(
                        text = dateStr,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textMuted
                    )
                }

                val (badgeBg, badgeColor) = when (request.status) {
                    StopRequest.STATUS_APPROVED -> palette.successTint to palette.onSuccessTint
                    StopRequest.STATUS_REJECTED -> palette.errorTint to palette.onErrorTint
                    else -> palette.warningTint to palette.onWarningTint
                }
                SwissMonoPill(
                    text = request.status.uppercase(),
                    containerColor = badgeBg,
                    contentColor = badgeColor
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val displayName = request.finalStopName ?: request.proposedStopName
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Place,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = displayName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurfaceCard,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Route, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = routeName,
                        fontSize = 12.sp,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = request.driverName.ifBlank { request.driverId },
                        fontSize = 12.sp,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val displayLat = request.finalLatitude ?: request.latitude
            val displayLng = request.finalLongitude ?: request.longitude
            Text(
                text = String.format(Locale.US, "GPS: %.5f, %.5f", displayLat, displayLng),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = palette.textSubtle
            )

            if (!request.adminNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Admin Note: ${request.adminNote}",
                    fontSize = 12.sp,
                    color = palette.onSurfaceCard,
                    fontWeight = FontWeight.Medium
                )
            }

            if (!request.rejectionReason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Reason: ${request.rejectionReason}",
                    fontSize = 12.sp,
                    color = palette.error,
                    fontWeight = FontWeight.Medium
                )
            }

            if (request.status == StopRequest.STATUS_PENDING) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = palette.outline)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, palette.outline),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.onSurfaceCard)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.onSurfaceCard)
                    }

                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, palette.error.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.errorTint,
                            contentColor = palette.onErrorTint
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reject", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = onApprove,
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.success),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Approve", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun EditStopRequestDialog(
    request: StopRequest,
    onDismiss: () -> Unit,
    onSave: (name: String, lat: Double, lng: Double, note: String?) -> Unit
) {
    val palette = FleetXTheme.colors
    var name by remember { mutableStateOf(request.finalStopName ?: request.proposedStopName) }
    var latStr by remember { mutableStateOf((request.finalLatitude ?: request.latitude).toString()) }
    var lngStr by remember { mutableStateOf((request.finalLongitude ?: request.longitude).toString()) }
    var note by remember { mutableStateOf(request.adminNote ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceCard,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Edit Stop Proposal", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = palette.onSurfaceCard) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Stop Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latStr,
                        onValueChange = { latStr = it; error = null },
                        label = { Text("Latitude") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lngStr,
                        onValueChange = { lngStr = it; error = null },
                        label = { Text("Longitude") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Admin Note (Optional)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error ?: "", color = palette.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isBlank()) {
                        error = "Stop name cannot be blank."
                        return@Button
                    }
                    val lat = latStr.toDoubleOrNull()
                    val lng = lngStr.toDoubleOrNull()
                    if (lat == null || lat !in -90.0..90.0 || lng == null || lng !in -180.0..180.0) {
                        error = "Valid latitude & longitude required."
                        return@Button
                    }
                    onSave(cleanName, lat, lng, note.ifBlank { null })
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textMuted) }
        }
    )
}

@Composable
fun ApproveStopRequestDialog(
    request: StopRequest,
    routeName: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, lat: Double, lng: Double, note: String?) -> Unit
) {
    val palette = FleetXTheme.colors
    var finalName by remember { mutableStateOf(request.finalStopName ?: request.proposedStopName) }
    var adminNote by remember { mutableStateOf(request.adminNote ?: "") }
    val finalLat = request.finalLatitude ?: request.latitude
    val finalLng = request.finalLongitude ?: request.longitude

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceCard,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Approve Bus Stop", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = palette.onSurfaceCard) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "This stop will be appended to Route: $routeName as an official stop.",
                    fontSize = 13.sp,
                    color = palette.textMuted
                )
                OutlinedTextField(
                    value = finalName,
                    onValueChange = { finalName = it },
                    label = { Text("Confirmed Stop Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = String.format(Locale.US, "Coordinates: %.5f, %.5f", finalLat, finalLng),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted
                )
                OutlinedTextField(
                    value = adminNote,
                    onValueChange = { adminNote = it },
                    label = { Text("Optional Admin Note") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (finalName.trim().isNotBlank()) {
                        onConfirm(finalName.trim(), finalLat, finalLng, adminNote.ifBlank { null })
                    }
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.success)
            ) {
                Text("Confirm & Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textMuted) }
        }
    )
}

@Composable
fun RejectStopRequestDialog(
    request: StopRequest,
    onDismiss: () -> Unit,
    onConfirm: (reason: String?) -> Unit
) {
    val palette = FleetXTheme.colors
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceCard,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Reject Stop Proposal", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = palette.onSurfaceCard) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Are you sure you want to reject this stop proposal from ${request.driverName.ifBlank { request.driverId }}?",
                    fontSize = 13.sp,
                    color = palette.textMuted
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Rejection Reason (Optional)") },
                    placeholder = { Text("e.g. Too close to Stop #2, traffic hazard") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.ifBlank { null }) },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.error)
            ) {
                Text("Reject Proposal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textMuted) }
        }
    )
}
