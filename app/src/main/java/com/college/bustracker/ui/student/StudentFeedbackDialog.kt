package com.college.bustracker.ui.student

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.college.bustracker.R
import com.college.bustracker.data.model.Bus
import com.college.bustracker.data.model.StudentFeedback
import com.college.bustracker.ui.theme.FleetXTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentFeedbackDialog(
    buses: List<Bus>,
    initialFeedbackType: String = StudentFeedback.TYPE_APP,
    preselectedBusId: String? = null,
    onDismiss: () -> Unit,
    onSubmit: (StudentFeedback, onResult: (Boolean, String?) -> Unit) -> Unit
) {
    var feedbackType by remember {
        mutableStateOf(
            if (!preselectedBusId.isNullOrBlank()) StudentFeedback.TYPE_BUS else initialFeedbackType
        )
    }
    var selectedCategory by remember(feedbackType) {
        mutableStateOf(
            if (feedbackType == StudentFeedback.TYPE_APP) StudentFeedback.CATEGORY_APP_BUG
            else StudentFeedback.CATEGORY_GPS_ISSUE
        )
    }
    var selectedBusId by remember { mutableStateOf(preselectedBusId ?: "") }
    var busDropdownOpen by remember { mutableStateOf(false) }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var studentName by remember { mutableStateOf("") }
    var studentContact by remember { mutableStateOf("") }

    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmittedSuccess by remember { mutableStateOf(false) }

    val selectedBus = remember(buses, selectedBusId) {
        buses.find { it.busId == selectedBusId }
    }

    val currentCategories = remember(feedbackType) {
        if (feedbackType == StudentFeedback.TYPE_APP) StudentFeedback.APP_CATEGORIES
        else StudentFeedback.BUS_CATEGORIES
    }

    val palette = FleetXTheme.colors
    Dialog(
        onDismissRequest = {
            if (!isSubmitting) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 24.dp),
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceCard,
            border = BorderStroke(1.dp, palette.outline),
            tonalElevation = 0.dp
        ) {
            if (isSubmittedSuccess) {
                // Success View
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(palette.successTint, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (palette.isDark) palette.onSuccessTint else palette.success,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.feedback_submitted_success_title),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurfaceCard,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = stringResource(R.string.feedback_submitted_success_desc),
                        fontSize = 13.sp,
                        color = palette.textMuted,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                    ) {
                        Text(
                            text = stringResource(R.string.close),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                // Form View
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Header Row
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
                                    .background(
                                        if (feedbackType == StudentFeedback.TYPE_APP) palette.primaryTint else palette.warningTint,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (feedbackType == StudentFeedback.TYPE_APP) Icons.Default.BugReport else Icons.Default.DirectionsBus,
                                    contentDescription = null,
                                    tint = if (feedbackType == StudentFeedback.TYPE_APP) palette.primary else palette.warning,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.student_feedback_title),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onSurfaceCard
                                )
                                Text(
                                    text = stringResource(R.string.student_feedback_subtitle),
                                    fontSize = 12.sp,
                                    color = palette.textMuted,
                                    lineHeight = 15.sp
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(36.dp)
                                .background(palette.surface, CircleShape)
                                .border(1.dp, palette.outline, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = palette.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Type Selector Pills (App Feedback vs Bus Issue)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surface, RoundedCornerShape(999.dp))
                            .border(1.dp, palette.outline, RoundedCornerShape(999.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    color = if (feedbackType == StudentFeedback.TYPE_APP) palette.primary else Color.Transparent,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable { feedbackType = StudentFeedback.TYPE_APP }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.BugReport,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = if (feedbackType == StudentFeedback.TYPE_APP) Color.White else palette.textMuted
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.feedback_type_app),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (feedbackType == StudentFeedback.TYPE_APP) Color.White else palette.textMuted
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    color = if (feedbackType == StudentFeedback.TYPE_BUS) palette.primary else Color.Transparent,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable { feedbackType = StudentFeedback.TYPE_BUS }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.DirectionsBus,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = if (feedbackType == StudentFeedback.TYPE_BUS) Color.White else palette.textMuted
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.feedback_type_bus),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (feedbackType == StudentFeedback.TYPE_BUS) Color.White else palette.textMuted
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Category Selection Chips
                    Text(
                        text = stringResource(R.string.select_category_label),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onSurfaceCard
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        currentCategories.forEach { category ->
                            val isSelected = category == selectedCategory
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = if (isSelected) palette.primary else palette.surface,
                                        shape = RoundedCornerShape(999.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) palette.primary else palette.outline,
                                        RoundedCornerShape(999.dp)
                                    )
                                    .clickable { selectedCategory = category }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = category,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else palette.onSurfaceCard
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Affected Bus Selector (Shown for Bus Transit type, or optional for App)
                    if (feedbackType == StudentFeedback.TYPE_BUS) {
                        Text(
                            text = stringResource(R.string.select_bus_label),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurfaceCard
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { busDropdownOpen = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, palette.outlineStrong),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = palette.surface),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DirectionsBus,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = palette.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (selectedBus != null) {
                                                "Bus ${selectedBus.busNumber}" + (if (!selectedBus.routeId.isNullOrBlank()) " (${selectedBus.routeId})" else "")
                                            } else {
                                                stringResource(R.string.general_no_bus)
                                            },
                                            fontSize = 13.sp,
                                            color = palette.onSurfaceCard
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = palette.textMuted
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = busDropdownOpen,
                                onDismissRequest = { busDropdownOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.general_no_bus), fontSize = 13.sp) },
                                    onClick = {
                                        selectedBusId = ""
                                        busDropdownOpen = false
                                    }
                                )
                                buses.forEach { bus ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Bus ${bus.busNumber}" + (if (!bus.routeId.isNullOrBlank()) " (${bus.routeId})" else ""),
                                                fontSize = 13.sp
                                            )
                                        },
                                        onClick = {
                                            selectedBusId = bus.busId
                                            busDropdownOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // Subject Field
                    Text(
                        text = stringResource(R.string.subject_label),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onSurfaceCard
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        placeholder = {
                            Text(
                                text = if (feedbackType == StudentFeedback.TYPE_APP) "e.g. Map is freezing / Suggestion" else stringResource(R.string.subject_hint),
                                fontSize = 12.sp,
                                color = palette.textSubtle
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.outlineStrong,
                            focusedTextColor = palette.onSurfaceCard,
                            unfocusedTextColor = palette.onSurfaceCard,
                            focusedContainerColor = palette.surface,
                            unfocusedContainerColor = palette.surface
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Description Field
                    Text(
                        text = stringResource(R.string.description_label) + " *",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onSurfaceCard
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        placeholder = { Text(stringResource(R.string.description_hint), fontSize = 12.sp, color = palette.textSubtle) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp),
                        shape = RoundedCornerShape(12.dp),
                        minLines = 3,
                        maxLines = 5,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.outlineStrong,
                            focusedTextColor = palette.onSurfaceCard,
                            unfocusedTextColor = palette.onSurfaceCard,
                            focusedContainerColor = palette.surface,
                            unfocusedContainerColor = palette.surface
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Optional Student Name & USN / Contact Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.student_name_label),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = studentName,
                                onValueChange = { studentName = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.primary,
                                    unfocusedBorderColor = palette.outlineStrong,
                                    focusedTextColor = palette.onSurfaceCard,
                                    unfocusedTextColor = palette.onSurfaceCard,
                                    focusedContainerColor = palette.surface,
                                    unfocusedContainerColor = palette.surface
                                )
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.student_contact_label),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = studentContact,
                                onValueChange = { studentContact = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.primary,
                                    unfocusedBorderColor = palette.outlineStrong,
                                    focusedTextColor = palette.onSurfaceCard,
                                    unfocusedTextColor = palette.onSurfaceCard,
                                    focusedContainerColor = palette.surface,
                                    unfocusedContainerColor = palette.surface
                                )
                            )
                        }
                    }

                    // Error Message Banner
                    val err = errorMessage
                    if (!err.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = err,
                            fontSize = 12.sp,
                            color = palette.error,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Action Buttons Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(0.8f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, palette.outline),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            enabled = !isSubmitting
                        ) {
                            Text(
                                text = stringResource(R.string.cancel),
                                color = palette.onSurfaceCard,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = {
                                if (description.trim().isBlank()) {
                                    errorMessage = "Please provide a brief description."
                                    return@Button
                                }
                                errorMessage = null
                                isSubmitting = true
                                val report = StudentFeedback(
                                    feedbackId = "",
                                    feedbackType = feedbackType,
                                    busId = if (feedbackType == StudentFeedback.TYPE_APP) "" else selectedBusId,
                                    routeId = if (feedbackType == StudentFeedback.TYPE_APP) "" else (selectedBus?.routeId ?: ""),
                                    category = selectedCategory,
                                    subject = subject.trim(),
                                    description = description.trim(),
                                    studentName = studentName.trim(),
                                    studentContact = studentContact.trim(),
                                    timestamp = System.currentTimeMillis()
                                )
                                onSubmit(report) { success, submitError ->
                                    isSubmitting = false
                                    if (success) {
                                        isSubmittedSuccess = true
                                    } else {
                                        errorMessage = submitError ?: "Submission failed. Please check network."
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1.5f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            enabled = !isSubmitting
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (feedbackType == StudentFeedback.TYPE_APP) Icons.Default.BugReport else Icons.Default.Feedback,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.submit_feedback_action),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
