package com.college.bustracker.ui.driver

import com.college.bustracker.data.model.BusSwap

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NetworkCell
import androidx.compose.material.icons.filled.SignalCellularConnectedNoInternet0Bar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import com.college.bustracker.R
import com.college.bustracker.ui.common.FleetXMotion
import com.college.bustracker.ui.common.fleetXCardMotion
import com.college.bustracker.ui.common.fleetXTouchTarget
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.ui.common.NetworkBadge
import com.college.bustracker.ui.common.SectionHeader
import com.college.bustracker.ui.theme.CollegePrimary
import com.college.bustracker.ui.theme.CollegeSurface
import com.college.bustracker.ui.theme.StatusActiveGreen
import com.college.bustracker.ui.theme.StatusDangerRed
import com.college.bustracker.ui.theme.StatusWarningOrange
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.college.bustracker.util.SettingsOpener
import com.college.bustracker.util.ScheduleHelper
import com.college.bustracker.util.SchedulePdfHelper
import kotlinx.coroutines.launch

@Composable
fun DriverHomeScreen(
    viewModel: DriverViewModel,
    onNavigateToSwap: () -> Unit,
    onNavigateToDiagnostics: () -> Unit,
    onLogout: () -> Unit
) {
    val bus by viewModel.assignedBus.collectAsState()
    val route by viewModel.assignedRoute.collectAsState()
    val assignmentStatus by viewModel.assignmentStatus.collectAsState()
    val publicationMarker by viewModel.currentPublicationMarker.collectAsState()
    val isAutoTracking by viewModel.isAutoTrackingEnabled.collectAsState()
    val isTrackingLive by viewModel.isTrackingLive.collectAsState()
    val isWindowOverriddenOff by viewModel.isWindowOverriddenOff.collectAsState()
    val gpsStatus by viewModel.gpsStatus.collectAsState()
    val isInternet by viewModel.isInternetConnected.collectAsState()
    val lastUpdateText by viewModel.lastUpdateText.collectAsState()
    val activeSwap by viewModel.activeSwapForDriver.collectAsState()
    val activeSwaps by viewModel.activeSwapsForDriver.collectAsState()
    val todayIso = remember { com.college.bustracker.util.KolkataTimeFormatter.getTodayIso() }
    val previousDaySwaps = remember(activeSwaps, todayIso) {
        activeSwaps.filter { it.date.isNotBlank() && it.date != todayIso }
    }
    var promptSwapFromYesterday by remember { mutableStateOf<com.college.bustracker.data.model.BusSwap?>(null) }
    var hasPromptedPreviousDaySwap by remember { mutableStateOf(false) }
    var handledPreviousDaySwapIds by remember { mutableStateOf(setOf<String>()) }
    var startTrackingAfterPrompt by remember { mutableStateOf(false) }

    LaunchedEffect(previousDaySwaps) {
        if (previousDaySwaps.isNotEmpty() && !hasPromptedPreviousDaySwap) {
            promptSwapFromYesterday = previousDaySwaps.first()
            hasPromptedPreviousDaySwap = true
        }
    }
    val holidayWarning by viewModel.holidayWarningMessage.collectAsState()
    val isHolidayToday by viewModel.isHolidayToday.collectAsState()
    val todayHolidayName by viewModel.todayHolidayName.collectAsState()

    val activeReplacement by viewModel.activeReplacementForDriver.collectAsState()
    val operatingAsTempBus by viewModel.operatingAsTemporaryBus.collectAsState()
    val eligibleDrivers by viewModel.eligibleReplacementDrivers.collectAsState()
    val isReplacementLoading by viewModel.isReplacementLoading.collectAsState()

    val capturedStopLocation by viewModel.capturedStopLocation.collectAsState()
    val isSubmittingStop by viewModel.isSubmittingStop.collectAsState()
    val stopSubmissionMsg by viewModel.stopSubmissionMessage.collectAsState()
    val stopSubmissionErr by viewModel.stopSubmissionError.collectAsState()
    val driverAnnouncements by viewModel.driverAnnouncements.collectAsState()
    val isLocationServicesEnabled by viewModel.isLocationServicesEnabled.collectAsState()
    val isMobileDataEnabled by viewModel.isMobileDataEnabled.collectAsState()
    val operatingSchedule by viewModel.operatingSchedule.collectAsState()

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val activity = remember(context) { SettingsOpener.findActivity(context) }
    val isOperatingWindow = remember(operatingSchedule, isHolidayToday, isTrackingLive) {
        (ScheduleHelper.isWithinOperatingWindow(operatingSchedule) && !isHolidayToday) || isTrackingLive
    }

    // Automatically prompt location turn-on resolution if GPS is off during active operating window
    LaunchedEffect(isOperatingWindow, isLocationServicesEnabled) {
        if (isOperatingWindow && !isLocationServicesEnabled && activity != null) {
            com.college.bustracker.util.DriverConnectivityHelper.promptEnableLocation(activity)
        }
    }

    var showLanguageDialog by remember { mutableStateOf(false) }
    var selectedAnnouncementForDetail by remember { mutableStateOf<com.college.bustracker.data.model.Announcement?>(null) }
    var showStopConfirmationDialog by remember { mutableStateOf(false) }
    var showBackgroundLocationDialog by remember { mutableStateOf(false) }
    var showVivoRecentsLockDialog by remember { mutableStateOf(false) }
    val isVivoDevice = remember { Build.MANUFACTURER.lowercase().contains("vivo") }
    var isCapturingLocation by remember { mutableStateOf(false) }
    var locationCaptureError by remember { mutableStateOf<String?>(null) }
    var proposedStopName by remember { mutableStateOf("") }
    var stopNameError by remember { mutableStateOf<String?>(null) }
    var showVerifyStopDialog by remember { mutableStateOf(false) }


    if (promptSwapFromYesterday != null) {
        val targetSwap = promptSwapFromYesterday!!
        AlertDialog(
            onDismissRequest = {
                promptSwapFromYesterday = null
                startTrackingAfterPrompt = false
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = StatusWarningOrange,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text("Active Bus Swap from Yesterday", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    Text(
                        "Your bus (${bus?.busNumber ?: targetSwap.originalBusId}) has an active bus swap reported from yesterday (${targetSwap.date}):",
                        fontSize = 13.sp,
                        color = Color(0xFF334155)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${bus?.busNumber ?: targetSwap.originalBusId}  ➔  ${targetSwap.replacementBusId}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color(0xFF78350F)
                    )
                    if (targetSwap.affectedStopIds.isNotEmpty()) {
                        val stopNames = targetSwap.affectedStopIds.mapNotNull { id -> route?.stops?.find { it.stopId == id }?.name ?: id }.joinToString(", ")
                        Text("Affects: $stopNames", fontSize = 12.sp, color = Color(0xFF92400E))
                    } else {
                        Text("Affects: All route stops", fontSize = 12.sp, color = Color(0xFF92400E))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Before starting today's route, would you like to cancel this swap and restore your regular bus, or keep it active for today?",
                        fontSize = 13.sp,
                        color = Color(0xFF1E293B)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val s = promptSwapFromYesterday
                        if (s != null) {
                            val updatedHandled = handledPreviousDaySwapIds + s.swapId
                            handledPreviousDaySwapIds = updatedHandled
                            val nextPending = previousDaySwaps.firstOrNull { it.swapId !in updatedHandled }
                            promptSwapFromYesterday = nextPending
                            viewModel.cancelSwap(s) { result ->
                                if (result.isSuccess && nextPending == null && startTrackingAfterPrompt) {
                                    startTrackingAfterPrompt = false
                                    viewModel.startManualTracking()
                                }
                            }
                        } else {
                            promptSwapFromYesterday = null
                            startTrackingAfterPrompt = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDangerRed)
                ) {
                    Text("Cancel Swap & Restore Bus", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    val currentId = promptSwapFromYesterday?.swapId ?: ""
                    val updatedKept = handledPreviousDaySwapIds + currentId
                    handledPreviousDaySwapIds = updatedKept
                    val nextPending = previousDaySwaps.firstOrNull { it.swapId !in updatedKept }
                    promptSwapFromYesterday = nextPending
                    if (nextPending == null && startTrackingAfterPrompt) {
                        startTrackingAfterPrompt = false
                        viewModel.startManualTracking()
                    }
                }) {
                    Text("Keep Active for Today")
                }
            }
        )
    }

    if (showVivoRecentsLockDialog) {
        AlertDialog(
            onDismissRequest = { showVivoRecentsLockDialog = false },
            title = { Text(stringResource(R.string.lock_recents_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.lock_recents_desc), fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = { showVivoRecentsLockDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CollegePrimary)
                ) {
                    Text(stringResource(R.string.got_it_action))
                }
            }
        )
    }

    if (showBackgroundLocationDialog) {
        AlertDialog(
            onDismissRequest = { showBackgroundLocationDialog = false },
            title = { Text(stringResource(R.string.bg_location_dialog_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(stringResource(R.string.bg_location_dialog_desc))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBackgroundLocationDialog = false
                        SettingsOpener.openAppDetails(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CollegePrimary)
                ) {
                    Text(stringResource(R.string.open_settings_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackgroundLocationDialog = false }) {
                    Text(stringResource(R.string.later_action))
                }
            }
        )
    }

    if (holidayWarning != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissHolidayWarning() },
            title = { Text(stringResource(R.string.tracking_unavailable_title), fontWeight = FontWeight.Bold) },
            text = { Text(holidayWarning!!) },
            confirmButton = {
                Button(
                    onClick = { viewModel.dismissHolidayWarning() },
                    colors = ButtonDefaults.buttonColors(containerColor = CollegePrimary)
                ) {
                    Text(stringResource(R.string.ok_action))
                }
            }
        )
    }

    BackHandler(enabled = true) {
        if (showStopConfirmationDialog) {
            showStopConfirmationDialog = false
        } else {
            (context as? Activity)?.moveTaskToBack(true)
        }
    }

    val nextSessionText = remember(operatingSchedule) {
        ScheduleHelper.getNextSessionDescription(operatingSchedule)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CollegeSurface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        // Driver Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.driver_console_title),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.driver_console_subtitle) +
                        (publicationMarker?.academicYear?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    fontSize = 12.sp,
                    color = Color(0xFF64748B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showLanguageDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF0F766E)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = "Language",
                        modifier = Modifier.size(13.dp),
                        tint = Color(0xFF0F766E)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (com.college.bustracker.util.LocaleHelper.isKannada()) "ಕನ್ನಡ" else "EN",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OutlinedButton(
                    onClick = onLogout,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.logout),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF334155),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (assignmentStatus != com.college.bustracker.data.model.DriverAssignmentStatus.ACTIVE) {
            val statusMessage = when (assignmentStatus) {
                com.college.bustracker.data.model.DriverAssignmentStatus.REVOKED ->
                    "Account or assignment revoked. Tracking is disabled."
                com.college.bustracker.data.model.DriverAssignmentStatus.NO_ASSIGNMENT ->
                    "No bus assigned for the current annual allocation."
                com.college.bustracker.data.model.DriverAssignmentStatus.STALE_ASSIGNMENT ->
                    "Assignment update detected. Synchronizing latest bus & route..."
                com.college.bustracker.data.model.DriverAssignmentStatus.SYNC_PENDING ->
                    "Synchronizing driver assignment..."
                com.college.bustracker.data.model.DriverAssignmentStatus.TEMPORARY_ASSIGNMENT ->
                    "Operating under an active temporary bus assignment."
                com.college.bustracker.data.model.DriverAssignmentStatus.PAUSED ->
                    "Driver assignment is currently paused."
                else -> ""
            }
            if (statusMessage.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (assignmentStatus == com.college.bustracker.data.model.DriverAssignmentStatus.REVOKED ||
                        assignmentStatus == com.college.bustracker.data.model.DriverAssignmentStatus.NO_ASSIGNMENT
                    ) Color(0xFFFEE2E2) else Color(0xFFFEF3C7),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Text(
                        text = statusMessage,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0F172A),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // 1. Announcements Banner (Prominently displayed at top of driver dashboard)
        if (driverAnnouncements.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Campaign,
                                contentDescription = null,
                                tint = CollegePrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.announcements),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                        }
                        val unreadCount = driverAnnouncements.count {
                            !com.college.bustracker.data.repository.AnnouncementPreferences.isAnnouncementRead(context, it.id)
                        }
                        if (unreadCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = CollegePrimary
                            ) {
                                Text(
                                    text = "$unreadCount ${stringResource(R.string.unread_badge)}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        driverAnnouncements.forEach { announcement ->
                            val isRead = com.college.bustracker.data.repository.AnnouncementPreferences.isAnnouncementRead(context, announcement.id)
                            com.college.bustracker.ui.announcement.AnnouncementCard(
                                announcement = announcement,
                                isUnread = !isRead,
                                onClick = {
                                    com.college.bustracker.data.repository.AnnouncementPreferences.markAsRead(context, announcement.id)
                                    selectedAnnouncementForDetail = announcement
                                }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // 2. Urgent GPS Location Turned Off Banner during operating window
        if (!isLocationServicesEnabled && isOperatingWindow) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                border = BorderStroke(1.dp, Color(0xFFFECACA)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocationOff,
                            contentDescription = null,
                            tint = StatusDangerRed,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.location_disabled_during_shift_title),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF991B1B)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.location_disabled_during_shift_desc),
                        fontSize = 12.sp,
                        color = Color(0xFF7F1D1D)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (activity != null) {
                                com.college.bustracker.util.DriverConnectivityHelper.promptEnableLocation(activity)
                            } else {
                                SettingsOpener.openLocationSettings(context)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusDangerRed),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.turn_on_gps_action),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // 3. Urgent Mobile Data Disconnected Banner during operating window
        if ((!isMobileDataEnabled || !isInternet) && isOperatingWindow) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SignalCellularConnectedNoInternet0Bar,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.mobile_data_disabled_during_shift_title),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF92400E)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.mobile_data_disabled_during_shift_desc),
                        fontSize = 12.sp,
                        color = Color(0xFF78350F)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            com.college.bustracker.util.DriverConnectivityHelper.tryEnableMobileData(context)
                            SettingsOpener.openMobileDataSettings(context)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.NetworkCell, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.turn_on_mobile_data_action),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Holiday Notice Banner
        if (isHolidayToday) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = StatusWarningOrange,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.holiday_today),
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E),
                            fontSize = 14.sp
                        )
                        Text(
                            text = stringResource(
                                R.string.holiday_tracking_disabled,
                                todayHolidayName ?: stringResource(R.string.holiday_today)
                            ),
                            fontSize = 12.sp,
                            color = Color(0xFF78350F)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Battery Optimization & Permission state observers (Reactive on resume from Settings)
        val lifecycleOwner = LocalLifecycleOwner.current
        val powerManager = remember { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
        var isBatteryOptimized by remember {
            mutableStateOf(powerManager?.isIgnoringBatteryOptimizations(context.packageName) == false)
        }
        var hasBgLocationPermission by remember {
            mutableStateOf(
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    androidx.core.content.ContextCompat.checkSelfPermission(
                        context,
                        android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                } else true
            )
        }

        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    isBatteryOptimized = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == false
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        hasBgLocationPermission = androidx.core.content.ContextCompat.checkSelfPermission(
                            context,
                            android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    }
                    viewModel.refreshWindowOverrideState()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        if (isBatteryOptimized) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.BatteryAlert,
                            contentDescription = null,
                            tint = StatusWarningOrange,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.battery_optimization_title),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFF92400E)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.battery_optimization_desc),
                        fontSize = 12.sp,
                        color = Color(0xFF78350F)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            SettingsOpener.openBatteryOptimization(context)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(stringResource(R.string.enable_unrestricted_gps), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }


        if (isVivoDevice) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = Color(0xFF1D4ED8),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.vivo_stability_title),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFF1E40AF)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.vivo_autostart_desc),
                        fontSize = 12.sp,
                        color = Color(0xFF1E3A8A)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { SettingsOpener.openVivoAutostart(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(stringResource(R.string.open_vivo_autostart), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { showVivoRecentsLockDialog = true },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1D4ED8))
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.lock_recents_title), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Assigned Bus & Route Summary Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(CollegePrimary.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsBus,
                            contentDescription = null,
                            tint = CollegePrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = bus?.busNumber ?: stringResource(R.string.no_bus_assigned),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = stringResource(
                                R.string.route_prefix,
                                route?.name ?: if (bus != null) "Route ${bus?.routeId}" else stringResource(R.string.unassigned_route)
                            ),
                            fontSize = 13.sp,
                            color = Color(0xFF64748B),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live Tracking HUD (when active)
        if (isTrackingLive) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(StatusActiveGreen, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.live_tracking_in_progress),
                                fontWeight = FontWeight.ExtraBold,
                                color = StatusActiveGreen,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = bus?.busNumber ?: "",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF065F46),
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.GpsFixed,
                                contentDescription = null,
                                tint = if (gpsStatus == "Locked") StatusActiveGreen else StatusWarningOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.gps_label, gpsStatus),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1E293B)
                            )
                        }

                        NetworkBadge(isOnline = isInternet)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.last_gps_broadcast, lastUpdateText),
                        fontSize = 12.sp,
                        color = Color(0xFF065F46)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = { showStopConfirmationDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusDangerRed)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.stop_tracking_off),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // AUTO TRACKING Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.auto_scheduled_tracking),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = if (isAutoTracking) stringResource(R.string.auto_tracking_arming) else stringResource(R.string.auto_tracking_inactive),
                            fontSize = 12.sp,
                            color = if (isAutoTracking) StatusActiveGreen else Color(0xFF64748B),
                            fontWeight = FontWeight.Medium
                        )
                    }

                    val hasBgLocPermission = remember(context) {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                            androidx.core.content.ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        } else true
                    }

                    Switch(
                        checked = isAutoTracking,
                        onCheckedChange = { enable ->
                            if (enable) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    val hasBg = androidx.core.content.ContextCompat.checkSelfPermission(
                                        context,
                                        android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                    if (!hasBg) {
                                        showBackgroundLocationDialog = true
                                        return@Switch
                                    }
                                }
                            }
                            viewModel.toggleAutoTracking(enable)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = StatusActiveGreen
                        )
                    )
                }

                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    if (!hasBgLocationPermission) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFFEF3C7), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.requires_bg_location),
                                fontSize = 11.sp,
                                color = Color(0xFF92400E),
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { showBackgroundLocationDialog = true },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) {
                                Text(stringResource(R.string.fix_button), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF8FAFC), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = nextSessionText,
                        fontSize = 12.sp,
                        color = Color(0xFF334155),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Master College Bus Timetable (All Routes PDF) Card
        if (!operatingSchedule.allRoutesPdfUrl.isNullOrBlank()) {
            MasterSchedulePdfDriverCard(
                pdfUrl = operatingSchedule.allRoutesPdfUrl!!,
                pdfName = operatingSchedule.allRoutesPdfName,
                onViewPdf = { url, name ->
                    coroutineScope.launch {
                        SchedulePdfHelper.openPdf(context, url, name)
                    }
                }
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        // MANUAL TRACKING / OVERRIDE Card (when not currently live)
        if (!isTrackingLive) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isWindowOverriddenOff) Color(0xFFFFFBEB) else Color.White
                ),
                border = if (isWindowOverriddenOff) BorderStroke(1.dp, Color(0xFFFDE68A)) else null,
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    SectionHeader(
                        title = if (isWindowOverriddenOff) {
                            stringResource(R.string.shift_tracking_paused_title)
                        } else {
                            stringResource(R.string.manual_dispatch)
                        },
                        icon = if (isWindowOverriddenOff) Icons.Default.PauseCircle else Icons.Default.PlayArrow
                    )
                    Text(
                        text = if (isWindowOverriddenOff) {
                            stringResource(R.string.shift_tracking_paused_desc)
                        } else {
                            stringResource(R.string.manual_dispatch_desc)
                        },
                        fontSize = 12.sp,
                        color = if (isWindowOverriddenOff) Color(0xFF92400E) else Color(0xFF64748B),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    val isReplacedNow = remember(activeReplacement) {
                        activeReplacement?.isActive(System.currentTimeMillis()) == true
                    }
                    val isActingAsTemp = remember(operatingAsTempBus) {
                        operatingAsTempBus?.isActive(System.currentTimeMillis()) == true
                    }

                    Button(
                        onClick = {
                            val pending = previousDaySwaps.firstOrNull { it.swapId !in handledPreviousDaySwapIds }
                            if (pending != null) {
                                startTrackingAfterPrompt = true
                                promptSwapFromYesterday = pending
                            } else {
                                viewModel.startManualTracking()
                            }
                        },
                        enabled = !isReplacedNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isReplacedNow) Color(0xFF94A3B8) else if (isWindowOverriddenOff) Color(0xFFD97706) else CollegePrimary,
                            disabledContainerColor = Color(0xFFE2E8F0)
                        )
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isReplacedNow -> stringResource(R.string.tracking_disabled_replacement)
                                isActingAsTemp -> stringResource(R.string.start_tracking_temp, operatingAsTempBus?.busId ?: "")
                                isWindowOverriddenOff -> stringResource(R.string.resume_tracking_now)
                                else -> stringResource(R.string.start_tracking_on)
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // BUS SWAP Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                SectionHeader(
                    title = stringResource(R.string.vehicle_substitution),
                    icon = Icons.Default.SwapHoriz
                )
                Text(
                    text = stringResource(R.string.vehicle_substitution_desc),
                    fontSize = 12.sp,
                    color = Color(0xFF64748B),
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                if (activeSwaps.isNotEmpty()) {
                    activeSwaps.forEach { s ->
                        val isOld = s.date.isNotBlank() && s.date != todayIso
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                            border = if (isOld) BorderStroke(1.dp, Color(0xFFF59E0B)) else null
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = StatusWarningOrange,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "${bus?.busNumber ?: s.originalBusId}  ➔  ${s.replacementBusId}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = Color(0xFF92400E)
                                        )
                                        if (isOld) {
                                            Spacer(Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .background(Color(0xFFDC2626), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            ) {
                                                Text("From Yesterday", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    val scopeSummary = if (s.scopeType == BusSwap.SCOPE_ALL_STOPS || s.affectedStopIds.isEmpty()) "All route stops" else "${s.affectedStopIds.size} stop(s)"
                                    Text(
                                        text = "Scope: $scopeSummary",
                                        fontSize = 11.sp,
                                        color = Color(0xFF78350F)
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onNavigateToSwap,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Cached, contentDescription = null, tint = CollegePrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (activeSwaps.isNotEmpty()) "${activeSwaps.size} Active Swap(s) • Manage or Add" else stringResource(R.string.report_bus_swap),
                        fontWeight = FontWeight.Bold,
                        color = CollegePrimary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = CollegePrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // TEMPORARY DRIVER REPLACEMENT Card
        DriverReplacementCard(
            activeReplacement = activeReplacement,
            operatingAsTempBus = operatingAsTempBus,
            assignedBus = bus,
            eligibleDrivers = eligibleDrivers,
            schedule = operatingSchedule,
            isLoading = isReplacementLoading,
            onActivateReplacement = { repUid, startAt, endAt, cb ->
                viewModel.activateTemporaryReplacement(repUid, startAt, endAt, cb)
            },
            onCancelReplacement = { assignId, cb ->
                viewModel.cancelTemporaryReplacement(assignId, cb)
            }
        )

        Spacer(modifier = Modifier.height(14.dp))

        // PROPOSE NEW STOP / SAVE STOP Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fleetXCardMotion(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                SectionHeader(
                    title = stringResource(R.string.propose_route_stop),
                    icon = Icons.Default.AddLocationAlt
                )
                Text(
                    text = stringResource(R.string.propose_stop_desc),
                    fontSize = 12.sp,
                    color = Color(0xFF64748B),
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Button(
                    onClick = {
                        isCapturingLocation = true
                        locationCaptureError = null
                        proposedStopName = ""
                        stopNameError = null
                        viewModel.captureCurrentStopLocation { success, errorMsg ->
                            isCapturingLocation = false
                            if (!success) {
                                locationCaptureError = errorMsg ?: "Failed to capture GPS location"
                            }
                        }
                    },
                    enabled = !isCapturingLocation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488))
                ) {
                    if (isCapturingLocation) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.acquiring_gps_fix), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.save_stop_current_location),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }

                if ((route?.stops?.isNotEmpty() == true)) {
                    Spacer(modifier = Modifier.height(10.dp))
                    androidx.compose.material3.OutlinedButton(
                        onClick = { showVerifyStopDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF0D9488))
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color(0xFF0D9488),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Verify Existing Stop on Map",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0D9488)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // GPS DIAGNOSTICS Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(CollegePrimary.copy(alpha = 0.1f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = CollegePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.gps_diagnostics),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = stringResource(R.string.gps_diagnostics_subtitle),
                                fontSize = 12.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onNavigateToDiagnostics,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, CollegePrimary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = stringResource(R.string.gps_diagnostics).uppercase(),
                        fontWeight = FontWeight.Bold,
                        color = CollegePrimary,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // FleetX Updates & About Section
        com.college.bustracker.update.ui.UpdateCard()
    }

    // Stop Confirmation Dialog
    if (showStopConfirmationDialog) {
        AlertDialog(
            onDismissRequest = { showStopConfirmationDialog = false },
            title = {
                Text(text = stringResource(R.string.stop_tracking_dialog_title), fontWeight = FontWeight.Bold)
            },
            text = {
                Text(stringResource(R.string.stop_tracking_dialog_desc, bus?.busNumber ?: ""))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showStopConfirmationDialog = false
                        viewModel.stopTracking()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDangerRed)
                ) {
                    Text(stringResource(R.string.stop_session_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirmationDialog = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        )
    }

    // Save Stop Dialog (Captures current GPS and asks for stop name)
    val locToSave = capturedStopLocation
    if (locToSave != null) {
        val stopRequiredMsg = stringResource(R.string.stop_name_required)
        AlertDialog(
            onDismissRequest = {
                if (!isSubmittingStop) viewModel.clearCapturedStopLocation()
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AddLocationAlt,
                        contentDescription = null,
                        tint = Color(0xFF0D9488),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.propose_bus_stop_title), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            },
            text = {
                Column {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.assigned_bus_route_label,
                                    bus?.busNumber ?: "Bus",
                                    route?.name ?: "Route"
                                ),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF334155)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(
                                    R.string.gps_coords_format,
                                    "%.5f".format(locToSave.latitude),
                                    "%.5f".format(locToSave.longitude)
                                ),
                                fontSize = 12.sp,
                                color = Color(0xFF64748B)
                            )
                            if (locToSave.hasAccuracy()) {
                                Text(
                                    text = stringResource(R.string.gps_accuracy_format, locToSave.accuracy.toInt()),
                                    fontSize = 11.sp,
                                    color = Color(0xFF0D9488)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = proposedStopName,
                        onValueChange = {
                            proposedStopName = it
                            stopNameError = null
                        },
                        label = { Text(stringResource(R.string.stop_name_label)) },
                        placeholder = { Text(stringResource(R.string.stop_name_placeholder)) },
                        isError = stopNameError != null,
                        supportingText = stopNameError?.let { { Text(it, color = StatusDangerRed) } },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (proposedStopName.trim().isBlank()) {
                            stopNameError = stopRequiredMsg
                            return@Button
                        }
                        viewModel.submitStopRequest(proposedStopName)
                    },
                    enabled = !isSubmittingStop,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488))
                ) {
                    if (isSubmittingStop) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.submitting_ellipsis))
                    } else {
                        Text(stringResource(R.string.submit_to_admin_action))
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.clearCapturedStopLocation() },
                    enabled = !isSubmittingStop
                ) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        )
    }

    if (showVerifyStopDialog && route != null && route!!.stops.isNotEmpty()) {
        DriverVerifyStopMapDialog(
            route = route!!,
            viewModel = viewModel,
            onDismiss = { showVerifyStopDialog = false }
        )
    }

    // Location Capture Error Dialog
    if (locationCaptureError != null) {
        AlertDialog(
            onDismissRequest = { locationCaptureError = null },
            title = { Text(stringResource(R.string.gps_capture_failed_title), fontWeight = FontWeight.Bold) },
            text = { Text(locationCaptureError!!) },
            confirmButton = {
                Button(
                    onClick = { locationCaptureError = null },
                    colors = ButtonDefaults.buttonColors(containerColor = CollegePrimary)
                ) {
                    Text(stringResource(R.string.ok_action))
                }
            }
        )
    }

    // Submission Success Dialog
    if (stopSubmissionMsg != null) {
        AlertDialog(
            onDismissRequest = { viewModel.clearStopSubmissionFeedback() },
            title = { Text(stringResource(R.string.submission_success_title), fontWeight = FontWeight.Bold, color = StatusActiveGreen) },
            text = { Text(stopSubmissionMsg!!) },
            confirmButton = {
                Button(
                    onClick = { viewModel.clearStopSubmissionFeedback() },
                    colors = ButtonDefaults.buttonColors(containerColor = CollegePrimary)
                ) {
                    Text(stringResource(R.string.ok_action))
                }
            }
        )
    }

    // Submission Error Dialog
    if (stopSubmissionErr != null) {
        AlertDialog(
            onDismissRequest = { viewModel.clearStopSubmissionFeedback() },
            title = { Text(stringResource(R.string.submission_failed_title), fontWeight = FontWeight.Bold, color = StatusDangerRed) },
            text = { Text(stopSubmissionErr!!) },
            confirmButton = {
                Button(
                    onClick = { viewModel.clearStopSubmissionFeedback() },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDangerRed)
                ) {
                    Text(stringResource(R.string.ok_action))
                }
            }
        )
    }

    if (showLanguageDialog) {
        com.college.bustracker.ui.common.LanguageSelectionDialog(
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (selectedAnnouncementForDetail != null) {
        com.college.bustracker.ui.announcement.AnnouncementDetailDialog(
            announcement = selectedAnnouncementForDetail!!,
            onDismiss = { selectedAnnouncementForDetail = null },
            onMarkAsRead = {
                com.college.bustracker.data.repository.AnnouncementPreferences.markAsRead(context, selectedAnnouncementForDetail!!.id)
            }
        )
    }
}

@Composable
private fun MasterSchedulePdfDriverCard(
    pdfUrl: String,
    pdfName: String?,
    onViewPdf: (url: String, name: String?) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            SectionHeader(
                title = stringResource(R.string.master_timetable_title),
                icon = Icons.Default.Description,
                action = {
                    Surface(
                        color = StatusActiveGreen.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.active_for_all_users),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = StatusActiveGreen,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.master_timetable_desc),
                fontSize = 12.sp,
                color = Color(0xFF64748B)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { onViewPdf(pdfUrl, pdfName) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CollegePrimary)
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = pdfName ?: stringResource(R.string.view_master_timetable_action),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DriverVerifyStopMapDialog(
    route: com.college.bustracker.data.model.Route,
    viewModel: DriverViewModel,
    onDismiss: () -> Unit
) {
    val stops = route.stops
    var selectedStopId by remember(route.routeId) { mutableStateOf(stops.first().stopId) }
    val selectedStop = stops.find { it.stopId == selectedStopId } ?: stops.first()
    var stopMenuExpanded by remember { mutableStateOf(false) }
    val initialLatLng = remember(selectedStop.stopId, selectedStop.latitude, selectedStop.longitude) {
        if (selectedStop.hasCoordinates) {
            com.google.android.gms.maps.model.LatLng(selectedStop.latitude, selectedStop.longitude)
        } else {
            com.google.android.gms.maps.model.LatLng(15.1394, 76.9214)
        }
    }
    var pinPosition by remember(selectedStop.stopId) { mutableStateOf(initialLatLng) }
    var hasUserSelectedPin by remember(selectedStop.stopId) { mutableStateOf(selectedStop.hasCoordinates) }
    var isCapturingGps by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    val cameraPositionState = com.google.maps.android.compose.rememberCameraPositionState {
        position = com.google.android.gms.maps.model.CameraPosition.fromLatLngZoom(initialLatLng, 16f)
    }

    LaunchedEffect(selectedStop.stopId, selectedStop.latitude, selectedStop.longitude) {
        val target = if (selectedStop.hasCoordinates) {
            com.google.android.gms.maps.model.LatLng(selectedStop.latitude, selectedStop.longitude)
        } else {
            com.google.android.gms.maps.model.LatLng(15.1394, 76.9214)
        }
        pinPosition = target
        hasUserSelectedPin = selectedStop.hasCoordinates
        cameraPositionState.position = com.google.android.gms.maps.model.CameraPosition.fromLatLngZoom(target, 16f)
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF0D9488), modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Verify Stop on Map", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { stopMenuExpanded = true },
                        enabled = !isSubmitting,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${selectedStop.order}. ${selectedStop.name}",
                            maxLines = 1,
                            color = Color(0xFF0F172A)
                        )
                    }
                    androidx.compose.material3.DropdownMenu(
                        expanded = stopMenuExpanded,
                        onDismissRequest = { stopMenuExpanded = false }
                    ) {
                        stops.forEach { stop ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = {
                                    Text(
                                        "${stop.order}. ${stop.name}" +
                                            if (stop.hasCoordinates) "" else " (Missing Coords)"
                                    )
                                },
                                onClick = {
                                    selectedStopId = stop.stopId
                                    stopMenuExpanded = false
                                    statusMessage = null
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (selectedStop.hasCoordinates) {
                        "Saved: %.5f, %.5f — Tap map to adjust if needed.".format(selectedStop.latitude, selectedStop.longitude)
                    } else {
                        "No coordinates saved yet — tap map or use GPS to set."
                    },
                    fontSize = 11.sp,
                    color = Color(0xFF64748B)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    com.google.maps.android.compose.GoogleMap(
                        modifier = Modifier.fillMaxSize(),
                        cameraPositionState = cameraPositionState,
                        onMapClick = { latLng ->
                            pinPosition = latLng
                            hasUserSelectedPin = true
                            statusMessage = null
                        }
                    ) {
                        if (selectedStop.hasCoordinates) {
                            com.google.maps.android.compose.Marker(
                                state = com.google.maps.android.compose.rememberMarkerState(
                                    key = "saved_${selectedStop.stopId}",
                                    position = com.google.android.gms.maps.model.LatLng(selectedStop.latitude, selectedStop.longitude)
                                ),
                                title = "Saved: ${selectedStop.name}",
                                icon = com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker(
                                    com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_GREEN
                                )
                            )
                        }
                        com.google.maps.android.compose.Marker(
                            state = com.google.maps.android.compose.rememberMarkerState(
                                key = "pin_${pinPosition.latitude}_${pinPosition.longitude}",
                                position = pinPosition
                            ),
                            title = "Verified Position",
                            icon = com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker(
                                com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_AZURE
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pin: %.5f, %.5f".format(pinPosition.latitude, pinPosition.longitude),
                        fontSize = 11.sp,
                        color = Color(0xFF0F172A),
                        fontWeight = FontWeight.Medium,
                        style = FleetXMotion.TabularTextStyle
                    )
                    TextButton(
                        onClick = {
                            isCapturingGps = true
                            viewModel.captureCurrentStopLocation { ok, err ->
                                isCapturingGps = false
                                val loc = viewModel.capturedStopLocation.value
                                if (ok && loc != null) {
                                    val gpsLatLng = com.google.android.gms.maps.model.LatLng(loc.latitude, loc.longitude)
                                    pinPosition = gpsLatLng
                                    hasUserSelectedPin = true
                                    cameraPositionState.position = com.google.android.gms.maps.model.CameraPosition.fromLatLngZoom(gpsLatLng, 17f)
                                    viewModel.clearCapturedStopLocation()
                                } else {
                                    isError = true
                                    statusMessage = err ?: "Could not capture GPS"
                                }
                            }
                        },
                        enabled = !isCapturingGps
                    ) {
                        Text(if (isCapturingGps) "Getting GPS..." else "Use Current GPS", fontSize = 11.sp)
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage!!,
                        fontSize = 12.sp,
                        color = if (isError) Color(0xFFDC2626) else Color(0xFF0D9488),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isSubmitting = true
                    statusMessage = null
                    viewModel.submitStopCoordinateVerification(
                        routeId = route.routeId,
                        stopId = selectedStop.stopId,
                        latitude = pinPosition.latitude,
                        longitude = pinPosition.longitude,
                        source = "MAP_PICKER",
                        notes = "Driver map verification for ${selectedStop.name}"
                    ) { ok, msg ->
                        isSubmitting = false
                        isError = !ok
                        statusMessage = msg
                    }
                },
                enabled = !isSubmitting && hasUserSelectedPin,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488))
            ) {
                Text(if (isSubmitting) "Submitting..." else "Submit Verified Pin")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(stringResource(R.string.cancel_action))
            }
        }
    )
}

