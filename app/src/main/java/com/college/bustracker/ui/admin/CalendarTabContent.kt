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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.data.model.CalendarException
import com.college.bustracker.data.model.RouteSchedule
import com.college.bustracker.ui.common.SwissMonoPill
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.util.CollegeCalendarService
import com.college.bustracker.util.DayEvaluation
import com.college.bustracker.util.OperatingScheduleService
import java.time.LocalDate

@Composable
fun CalendarTabContent(
    operatingSchedule: RouteSchedule,
    exceptions: List<CalendarException>,
    todayEvaluation: DayEvaluation,
    onEditOperatingScheduleClick: (isMorning: Boolean) -> Unit,
    onAddExceptionClick: () -> Unit,
    onEditExceptionClick: (CalendarException) -> Unit,
    onDeleteExceptionClick: (CalendarException) -> Unit,
    onUploadMasterPdfClick: (() -> Unit)? = null,
    onViewMasterPdfClick: ((url: String, name: String?) -> Unit)? = null,
    onDeleteMasterPdfClick: (() -> Unit)? = null,
    onSaveMasterPdfUrlClick: ((url: String, name: String) -> Unit)? = null
) {
    val palette = FleetXTheme.colors
    val sortedExceptions = remember(exceptions) {
        exceptions.sortedBy { it.date }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TodayStatusCard(todayEvaluation = todayEvaluation)
        }

        item {
            OperatingScheduleCard(
                schedule = operatingSchedule,
                onEditMorningClick = { onEditOperatingScheduleClick(true) },
                onEditEveningClick = { onEditOperatingScheduleClick(false) }
            )
        }

        item {
            AdminMasterSchedulePdfCard(
                schedule = operatingSchedule,
                onUploadClick = { onUploadMasterPdfClick?.invoke() },
                onViewClick = { url, name -> onViewMasterPdfClick?.invoke(url, name) },
                onDeleteClick = { onDeleteMasterPdfClick?.invoke() },
                onSaveUrlClick = { url, name -> onSaveMasterPdfUrlClick?.invoke(url, name) }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Calendar Overrides",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface
                    )
                    Text(
                        text = "${exceptions.size} special exception(s)",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textMuted
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onAddExceptionClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Override",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (sortedExceptions.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surfaceCard,
                    border = BorderStroke(1.dp, palette.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(palette.primaryTint, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = palette.onPrimaryTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No Special Exceptions",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = palette.onSurfaceCard
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Default recurring calendar rules are currently in effect. Add special dates using the Override button above.",
                            fontSize = 12.sp,
                            color = palette.textMuted,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        } else {
            items(sortedExceptions, key = { it.date }) { ex ->
                CalendarExceptionCard(
                    exception = ex,
                    onEditClick = { onEditExceptionClick(ex) },
                    onDeleteClick = { onDeleteExceptionClick(ex) }
                )
            }
        }

        item { DefaultRulesCard() }
        item { UpcomingHolidaysCard() }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun TodayStatusCard(todayEvaluation: DayEvaluation) {
    val palette = FleetXTheme.colors
    val isWorking = todayEvaluation.isWorkingDay
    val containerBg = if (isWorking) palette.successTint else palette.warningTint
    val contentColor = if (isWorking) palette.onSuccessTint else palette.onWarningTint
    val borderColor = if (isWorking) palette.success.copy(alpha = 0.35f) else palette.warning.copy(alpha = 0.35f)
    val iconTint = if (isWorking) palette.success else palette.warning
    val icon = if (isWorking) Icons.Default.CheckCircle else Icons.Default.EventBusy

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = containerBg,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(palette.surfaceCard, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                val sourceTag = if (todayEvaluation.isOverride) "ADMIN OVERRIDE" else "DEFAULT RULE"
                Text(
                    text = "TODAY: ${todayEvaluation.date} · $sourceTag",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isWorking) "Working Day" else todayEvaluation.summary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = if (isWorking) "GPS tracking & schedules active" else "GPS tracking automatically disabled",
                    fontSize = 12.sp,
                    color = contentColor.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
private fun CalendarExceptionCard(
    exception: CalendarException,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val palette = FleetXTheme.colors
    val isHoliday = exception.type == CalendarException.TYPE_FULL_DAY_HOLIDAY
    val badgeBg = if (isHoliday) palette.errorTint else palette.successTint
    val badgeFg = if (isHoliday) palette.onErrorTint else palette.onSuccessTint
    val badgeText = if (isHoliday) "HOLIDAY" else "WORKING OVERRIDE"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = exception.date,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        color = palette.onSurfaceCard,
                        maxLines = 1
                    )
                    SwissMonoPill(
                        text = badgeText,
                        containerColor = badgeBg,
                        contentColor = badgeFg
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = exception.name.ifBlank { if (isHoliday) "Special Holiday" else "Compensatory Working Day" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEditClick) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Exception", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Exception", tint = palette.error, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun DefaultRulesCard() {
    val palette = FleetXTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Default College Calendar Rules",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = palette.onSurfaceCard
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "• Every Sunday = Holiday (GPS tracking disabled)\n" +
                    "• 1st & 3rd Saturday = Holiday (GPS tracking disabled)\n" +
                    "• 2nd, 4th & 5th Saturday = Working Day by default\n" +
                    "• Monday–Friday = Working Day (Governed by route schedule)\n" +
                    "• Admin Overrides above take highest priority",
                fontSize = 12.sp,
                color = palette.textMuted,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun UpcomingHolidaysCard() {
    val palette = FleetXTheme.colors
    val upcoming = remember {
        val today = LocalDate.now()
        val list = mutableListOf<DayEvaluation>()
        var cursor = today.plusDays(1)
        while (list.size < 4 && cursor.isBefore(today.plusDays(40))) {
            val eval = CollegeCalendarService.evaluateDay(cursor)
            if (eval.isHoliday) {
                list.add(eval)
            }
            cursor = cursor.plusDays(1)
        }
        list
    }

    if (upcoming.isNotEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = palette.surfaceCard,
            border = BorderStroke(1.dp, palette.outline)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Upcoming Holidays",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = palette.onSurfaceCard
                )
                upcoming.forEach { day ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${day.date} (${day.date.dayOfWeek.name.take(3)})",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textMuted,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = day.holidayName ?: "Holiday",
                            fontSize = 12.sp,
                            color = palette.onSurfaceCard,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddEditHolidayDialog(
    initialException: CalendarException?,
    onDismiss: () -> Unit,
    onConfirm: (date: String, type: String, name: String, onError: (String) -> Unit) -> Unit
) {
    val palette = FleetXTheme.colors
    var dateText by remember { mutableStateOf(initialException?.date ?: LocalDate.now().toString()) }
    var selectedType by remember {
        mutableStateOf(initialException?.type ?: CalendarException.TYPE_FULL_DAY_HOLIDAY)
    }
    var reasonText by remember { mutableStateOf(initialException?.name ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val isEdit = initialException != null

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = palette.surfaceCard,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = if (isEdit) "Edit Calendar Override" else "Add Calendar Override",
                fontWeight = FontWeight.Bold,
                color = palette.onSurfaceCard
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it.trim() },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    enabled = !isSubmitting && !isEdit,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!isEdit) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { dateText = LocalDate.now().toString() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("Today", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { dateText = LocalDate.now().plusDays(1).toString() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("Tomorrow", fontSize = 11.sp)
                        }
                    }
                }

                Text("Override Type:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.onSurfaceCard)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedType = CalendarException.TYPE_FULL_DAY_HOLIDAY },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedType == CalendarException.TYPE_FULL_DAY_HOLIDAY,
                        onClick = { selectedType = CalendarException.TYPE_FULL_DAY_HOLIDAY },
                        colors = RadioButtonDefaults.colors(selectedColor = palette.primary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text("Full-Day Holiday", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.onSurfaceCard)
                        Text("Disables GPS tracking & student backup", fontSize = 11.sp, color = palette.textMuted)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedType = CalendarException.TYPE_WORKING_DAY },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedType == CalendarException.TYPE_WORKING_DAY,
                        onClick = { selectedType = CalendarException.TYPE_WORKING_DAY },
                        colors = RadioButtonDefaults.colors(selectedColor = palette.primary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text("Working-Day Override", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.onSurfaceCard)
                        Text("Allows tracking on a normally-off day", fontSize = 11.sp, color = palette.textMuted)
                    }
                }

                OutlinedTextField(
                    value = reasonText,
                    onValueChange = { reasonText = it },
                    label = { Text("Reason / Name (e.g. Independence Day)") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = palette.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = CollegeCalendarService.parseDate(dateText)
                    if (parsed == null) {
                        errorMessage = "Invalid date format. Use YYYY-MM-DD (e.g. 2026-09-15)"
                        return@Button
                    }
                    if (reasonText.trim().isBlank()) {
                        errorMessage = "Please enter a name or reason for this override."
                        return@Button
                    }

                    isSubmitting = true
                    errorMessage = null
                    onConfirm(dateText, selectedType, reasonText) { err ->
                        isSubmitting = false
                        errorMessage = err
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (isEdit) "Update" else "Save Override")
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text("Cancel", color = palette.onSurfaceCard)
            }
        }
    )
}

@Composable
fun DeleteHolidayDialog(
    exception: CalendarException,
    onDismiss: () -> Unit,
    onConfirm: (onError: (String) -> Unit) -> Unit
) {
    val palette = FleetXTheme.colors
    var isDeleting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        containerColor = palette.surfaceCard,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Delete Override", fontWeight = FontWeight.Bold, color = palette.onSurfaceCard) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Are you sure you want to remove the override for ${exception.date} (${exception.name})?\n\nThis date will immediately revert to its default calendar rule.",
                    fontSize = 14.sp,
                    color = palette.textMuted
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = palette.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isDeleting = true
                    errorMessage = null
                    onConfirm { err ->
                        isDeleting = false
                        errorMessage = err
                    }
                },
                enabled = !isDeleting,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.error)
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("Delete")
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text("Cancel", color = palette.onSurfaceCard)
            }
        }
    )
}

@Composable
fun OperatingScheduleCard(
    schedule: RouteSchedule,
    onEditMorningClick: () -> Unit,
    onEditEveningClick: () -> Unit
) {
    val palette = FleetXTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Operating Schedule",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = palette.onSurfaceCard
            )
            Text(
                text = "Daily operating windows for tracking & directions",
                fontSize = 12.sp,
                color = palette.textMuted
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Side-by-side Bento Morning / Evening tiles matching fleetx_admin_calendar_mobile
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ScheduleWindowTile(
                    tag = "MORNING",
                    icon = Icons.Default.WbSunny,
                    timeDisplay = OperatingScheduleService.formatWindowDisplay(
                        schedule.morning.startTime,
                        schedule.morning.endTime
                    ),
                    isEnabled = schedule.morning.enabled,
                    onEditClick = onEditMorningClick,
                    modifier = Modifier.weight(1f)
                )
                ScheduleWindowTile(
                    tag = "EVENING",
                    icon = Icons.Default.NightsStay,
                    timeDisplay = OperatingScheduleService.formatWindowDisplay(
                        schedule.evening.startTime,
                        schedule.evening.endTime
                    ),
                    isEnabled = schedule.evening.enabled,
                    onEditClick = onEditEveningClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ScheduleWindowTile(
    tag: String,
    icon: ImageVector,
    timeDisplay: String,
    isEnabled: Boolean,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = FleetXTheme.colors
    Surface(
        modifier = modifier.clickable { onEditClick() },
        shape = RoundedCornerShape(12.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(14.dp))
                    Text(
                        text = tag,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = palette.textMuted
                    )
                }
                Text(
                    text = "Edit",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = timeDisplay,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = if (isEnabled) palette.onSurfaceCard else palette.textSubtle,
                maxLines = 2
            )
            if (!isEnabled) {
                Spacer(modifier = Modifier.height(4.dp))
                SwissMonoPill(
                    text = "DISABLED",
                    containerColor = palette.errorTint,
                    contentColor = palette.onErrorTint
                )
            }
        }
    }
}

@Composable
fun EditOperatingScheduleDialog(
    isMorning: Boolean,
    schedule: RouteSchedule,
    onDismiss: () -> Unit,
    onSave: (startTime: String, endTime: String, enabled: Boolean, onError: (String) -> Unit) -> Unit
) {
    val palette = FleetXTheme.colors
    val context = LocalContext.current
    val currentWindow = if (isMorning) schedule.morning else schedule.evening
    val title = if (isMorning) "Edit Morning Trip Window" else "Edit Evening Trip Window"

    var startTime by remember { mutableStateOf(currentWindow.startTime) }
    var endTime by remember { mutableStateOf(currentWindow.endTime) }
    var isEnabled by remember { mutableStateOf(currentWindow.enabled) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    fun showTimePicker(initialTime: String, onSelected: (String) -> Unit) {
        val parts = initialTime.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: if (isMorning) 7 else 16
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0

        android.app.TimePickerDialog(
            context,
            { _, hour, minute ->
                val formatted = String.format(java.util.Locale.US, "%02d:%02d", hour, minute)
                onSelected(formatted)
                errorMessage = null
            },
            h,
            m,
            false
        ).show()
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = palette.surfaceCard,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(text = title, fontWeight = FontWeight.Bold, color = palette.onSurfaceCard)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Configure standard start and end times for this operating trip window.",
                    fontSize = 12.sp,
                    color = palette.textMuted
                )

                OutlinedTextField(
                    value = "${OperatingScheduleService.formatTime12h(startTime)} ($startTime)",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Start Time") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimePicker(startTime) { startTime = it } },
                    trailingIcon = {
                        IconButton(onClick = { showTimePicker(startTime) { startTime = it } }) {
                            Icon(Icons.Default.AccessTime, contentDescription = "Pick Start Time", tint = palette.primary)
                        }
                    },
                    enabled = !isSubmitting
                )

                OutlinedTextField(
                    value = "${OperatingScheduleService.formatTime12h(endTime)} ($endTime)",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("End Time") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimePicker(endTime) { endTime = it } },
                    trailingIcon = {
                        IconButton(onClick = { showTimePicker(endTime) { endTime = it } }) {
                            Icon(Icons.Default.AccessTime, contentDescription = "Pick End Time", tint = palette.primary)
                        }
                    },
                    enabled = !isSubmitting
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Trip Enabled", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.onSurfaceCard)
                        Text("Include in daily schedule & auto-tracking", fontSize = 11.sp, color = palette.textMuted)
                    }
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { isEnabled = it },
                        enabled = !isSubmitting
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = palette.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val (valid, error) = OperatingScheduleService.validateWindow(startTime, endTime)
                    if (!valid) {
                        errorMessage = error
                        return@Button
                    }
                    isSubmitting = true
                    errorMessage = null
                    onSave(startTime, endTime, isEnabled) { err ->
                        isSubmitting = false
                        errorMessage = err
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("Save Window")
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text("Cancel", color = palette.onSurfaceCard)
            }
        }
    )
}

@Composable
private fun AdminMasterSchedulePdfCard(
    schedule: RouteSchedule,
    onUploadClick: () -> Unit,
    onViewClick: (url: String, name: String?) -> Unit,
    onDeleteClick: () -> Unit,
    onSaveUrlClick: (url: String, name: String) -> Unit
) {
    val palette = FleetXTheme.colors
    var showLinkUrlDialog by remember { mutableStateOf(false) }
    var showReplaceOptionsDialog by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }

    if (showLinkUrlDialog) {
        AlertDialog(
            onDismissRequest = { showLinkUrlDialog = false },
            containerColor = palette.surfaceCard,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Link Timetable (Web / Google Drive)", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = palette.onSurfaceCard) },
            text = {
                Column {
                    Text(
                        "Paste a public Google Drive link, college portal URL, or web PDF link:",
                        fontSize = 12.sp,
                        color = palette.textMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("PDF / Google Drive URL") },
                        placeholder = { Text("https://drive.google.com/...") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name (optional)") },
                        placeholder = { Text("College Bus Schedule (All Routes)") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = urlInput.trim()
                        if (trimmed.isNotBlank()) {
                            onSaveUrlClick(trimmed, nameInput.trim().ifBlank { "College Bus Timetable.pdf" })
                            showLinkUrlDialog = false
                            urlInput = ""
                            nameInput = ""
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text("Save Link")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showLinkUrlDialog = false }, shape = RoundedCornerShape(999.dp)) {
                    Text("Cancel", color = palette.onSurfaceCard)
                }
            }
        )
    }

    if (showReplaceOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showReplaceOptionsDialog = false },
            containerColor = palette.surfaceCard,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Replace Timetable PDF", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = palette.onSurfaceCard) },
            text = {
                Text(
                    "Choose how you want to update the college bus timetable:",
                    fontSize = 13.sp,
                    color = palette.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReplaceOptionsDialog = false
                        onUploadClick()
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text("Upload File")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showReplaceOptionsDialog = false
                        urlInput = schedule.allRoutesPdfUrl ?: ""
                        nameInput = schedule.allRoutesPdfName ?: ""
                        showLinkUrlDialog = true
                    },
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text("Paste Web / Drive Link", color = palette.onSurfaceCard)
                }
            }
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(palette.primaryTint, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = palette.onPrimaryTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Timetable PDF (All Routes)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = palette.onSurfaceCard
                        )
                        Text(
                            text = "Synced to students & drivers",
                            fontSize = 11.sp,
                            color = palette.textMuted
                        )
                    }
                }

                if (!schedule.allRoutesPdfUrl.isNullOrBlank()) {
                    SwissMonoPill(
                        text = "LIVE",
                        containerColor = palette.successTint,
                        contentColor = palette.onSuccessTint
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!schedule.allRoutesPdfUrl.isNullOrBlank()) {
                Surface(
                    color = palette.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = schedule.allRoutesPdfName ?: "master_timetable.pdf",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurfaceCard,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onViewClick(schedule.allRoutesPdfUrl!!, schedule.allRoutesPdfName) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { showReplaceOptionsDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, palette.outline)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.onSurfaceCard)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Replace", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.onSurfaceCard)
                    }

                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .background(palette.errorTint, CircleShape)
                            .size(40.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete PDF", tint = palette.onErrorTint, modifier = Modifier.size(18.dp))
                    }
                }
            } else {
                Surface(
                    color = palette.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No master college bus route PDF uploaded yet.",
                            fontSize = 12.sp,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onUploadClick,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Upload PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { showLinkUrlDialog = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, palette.outline)
                            ) {
                                Text("Link Web/Drive", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.onSurfaceCard)
                            }
                        }
                    }
                }
            }
        }
    }
}
