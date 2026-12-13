package com.college.bustracker.ui.student

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.college.bustracker.ui.common.FleetXMotion
import com.college.bustracker.ui.common.fleetXCardMotion
import com.college.bustracker.ui.common.fleetXTouchTarget
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import com.college.bustracker.pass.ui.BusPassScreen
import com.college.bustracker.pass.ui.BusPassViewModel
import com.college.bustracker.util.SchedulePdfHelper
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Language
import androidx.compose.ui.res.stringResource
import com.college.bustracker.R
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.data.model.BusStop
import com.college.bustracker.data.model.BusSwap
import com.college.bustracker.data.model.LiveLocation
import com.college.bustracker.data.model.Route
import com.college.bustracker.data.model.TrackingDisplayState
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.horizontalScroll
import com.college.bustracker.ui.common.DockTabItem
import com.college.bustracker.ui.common.FloatingCommuterDock
import com.college.bustracker.ui.common.HorizontalRouteStrip
import com.college.bustracker.ui.common.RouteStripNode
import com.college.bustracker.ui.common.SwissCard
import com.college.bustracker.ui.common.SwissLanguageChip
import com.college.bustracker.ui.common.SwissMonoPill
import com.college.bustracker.ui.common.SwissThemeToggleButton
import com.college.bustracker.ui.theme.FleetXMonoFamily
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.ui.common.EmptyStateCard
import com.college.bustracker.ui.common.LoadingCard
import com.college.bustracker.ui.common.SectionHeader
import com.college.bustracker.ui.common.StatusBadge
import com.college.bustracker.ui.theme.CollegePrimary
import com.college.bustracker.ui.theme.CollegeSurface
import com.college.bustracker.ui.theme.StatusActiveGreen
import com.college.bustracker.ui.theme.StatusDangerRed
import com.college.bustracker.ui.theme.StatusGreenContainer
import com.college.bustracker.ui.theme.StatusWarningOrange
import com.college.bustracker.util.AutomaticRideState
import com.college.bustracker.util.EtaStatus
import com.college.bustracker.util.RouteEtaResult
import com.college.bustracker.util.ScheduleHelper
import com.college.bustracker.util.StopEta

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentHomeScreen(
    viewModel: StudentViewModel,
    busPassViewModel: BusPassViewModel? = null,
    onNavigateToMap: () -> Unit,
    onNavigateToStaffLogin: () -> Unit,
    onNavigateToBusPass: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val buses by viewModel.buses.collectAsState()
    val isLoadingBuses by viewModel.isLoadingBuses.collectAsState()
    val selectedBus by viewModel.selectedBus.collectAsState()
    val route by viewModel.currentRoute.collectAsState()
    val selectedStop by viewModel.selectedStop.collectAsState()
    val liveLoc by viewModel.liveLocation.collectAsState()
    val trackingState by viewModel.trackingState.collectAsState()
    val nextStop by viewModel.nextStop.collectAsState()
    val nextStopEta by viewModel.nextStopEta.collectAsState()
    val upcomingStopsEta by viewModel.upcomingStopsEta.collectAsState()
    val routeEtaResult by viewModel.routeEtaResult.collectAsState()
    val swapAlert by viewModel.activeSwapForStudent.collectAsState()
    val activeSwapsForBus by viewModel.activeSwapsForBus.collectAsState()
    val lastUpdateText by viewModel.lastUpdateText.collectAsState()
    val isHolidayToday by viewModel.isHolidayToday.collectAsState()
    val todayHolidayName by viewModel.todayHolidayName.collectAsState()
    val driverInfo by viewModel.driverDisplayInfo.collectAsState()
    val operatingSchedule by viewModel.operatingSchedule.collectAsState()
    val announcements by viewModel.announcements.collectAsState()
    val notices by viewModel.notices.collectAsState()
    val noticesIncludeDrivers by viewModel.noticesIncludeDrivers.collectAsState()

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var feedbackInitialType by remember { mutableStateOf(com.college.bustracker.data.model.StudentFeedback.TYPE_APP) }
    var feedbackPreselectedBusId by remember { mutableStateOf<String?>(null) }
    var selectedAnnouncementForDetail by remember { mutableStateOf<com.college.bustracker.data.model.Announcement?>(null) }
    var busDropdownOpen by remember { mutableStateOf(false) }
    var stopDropdownOpen by remember { mutableStateOf(false) }

    val capturedStopLocation by viewModel.capturedStopLocation.collectAsState()
    val isSubmittingStop by viewModel.isSubmittingStop.collectAsState()
    val stopSubmissionMessage by viewModel.stopSubmissionMessage.collectAsState()
    val stopSubmissionError by viewModel.stopSubmissionError.collectAsState()
    val stabilizationDaysLeft by viewModel.stabilizationDaysLeft.collectAsState()
    var isCapturingStopLocation by remember { mutableStateOf(false) }
    var stopLocationCaptureError by remember { mutableStateOf<String?>(null) }
    var proposedStopName by remember { mutableStateOf("") }
    var proposedStopNameError by remember { mutableStateOf<String?>(null) }

    val stopLocationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isCapturingStopLocation = true
            stopLocationCaptureError = null
            proposedStopName = ""
            proposedStopNameError = null
            viewModel.captureCurrentStopLocation { success, errorMsg ->
                isCapturingStopLocation = false
                if (!success) {
                    stopLocationCaptureError = errorMsg ?: "Failed to capture GPS location"
                }
            }
        } else {
            stopLocationCaptureError = "Location permission is required to capture stop coordinates."
        }
    }

    val openAnnouncementId by viewModel.openAnnouncementEvent.collectAsState()
    LaunchedEffect(openAnnouncementId, announcements) {
        val targetId = openAnnouncementId
        if (!targetId.isNullOrBlank() && announcements.isNotEmpty()) {
            val matching = announcements.find { it.id == targetId }
            if (matching != null) {
                com.college.bustracker.data.repository.AnnouncementPreferences.markAsRead(context, matching.id)
                com.college.bustracker.analytics.StudentAnalyticsManager.logEvent(
                    context,
                    com.college.bustracker.analytics.StudentAnalyticsManager.EVENT_ANNOUNCEMENT_VIEWED
                )
                selectedAnnouncementForDetail = matching
                viewModel.clearOpenAnnouncement()
            }
        }
    }

    LaunchedEffect(Unit) {
        com.college.bustracker.analytics.StudentAnalyticsManager.logEvent(
            context,
            com.college.bustracker.analytics.StudentAnalyticsManager.EVENT_APP_OPENED
        )
    }

    val stops = remember(route) { route?.stops ?: emptyList() }
    val isSwapActive = remember(swapAlert) { swapAlert != null && !swapAlert?.replacementBusId.isNullOrBlank() }
    val displayBusNumber = remember(isSwapActive, swapAlert, selectedBus) {
        if (isSwapActive) swapAlert?.replacementBusId ?: "" else selectedBus?.busNumber ?: "—"
    }
    val formattedBusTitle = remember(displayBusNumber) {
        when {
            displayBusNumber.isBlank() || displayBusNumber == "—" -> "BUS —"
            displayBusNumber.startsWith("bus", ignoreCase = true) -> displayBusNumber.uppercase()
            else -> "BUS $displayBusNumber"
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    viewModel.pauseLiveTracking()
                }
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    viewModel.resumeLiveTracking()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val palette = FleetXTheme.colors
    val noticeReadRevision by com.college.bustracker.data.repository.AnnouncementPreferences.readRevision.collectAsState()
    val unreadNoticeCount = remember(notices, announcements, noticeReadRevision) {
        notices.count { !com.college.bustracker.data.repository.AnnouncementPreferences.isAnnouncementRead(context, it.id) }
    }

    Scaffold(
        containerColor = palette.surface,
        bottomBar = {
            FloatingCommuterDock(
                tabs = listOf(
                    DockTabItem(
                        label = stringResource(R.string.tab_live_track),
                        icon = Icons.Default.DirectionsBus
                    ),
                    DockTabItem(
                        label = stringResource(R.string.notices),
                        icon = Icons.Default.Description,
                        badgeCount = unreadNoticeCount
                    ),
                    DockTabItem(
                        label = stringResource(R.string.tab_bus_pass),
                        icon = Icons.Default.Badge
                    ),
                    DockTabItem(
                        label = stringResource(R.string.tab_schedule_info),
                        icon = Icons.Default.Schedule
                    )
                ),
                selectedIndex = selectedTab,
                onSelectTab = { selectedTab = it }
            )
        }
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.surface)
                .statusBarsPadding()
                .padding(contentPadding)
        ) {
            Crossfade(
                targetState = selectedTab,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                label = "studentTabCrossfade"
            ) { currentTab ->
                when (currentTab) {
                0 -> {
                    // TAB 0: LIVE TRACK
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.surface)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        StudentTopHeader(
                            subtitle = "LIVE TRACK",
                            onNavigateToStaffLogin = onNavigateToStaffLogin,
                            onLanguageClick = { showLanguageDialog = true }
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Persistent Update Reminder Banner (reminds users until updated)
                        val availableUpdate by com.college.bustracker.update.AppUpdateManager.instance.availableUpdateInfo.collectAsState()
                        if (availableUpdate != null) {
                            UpdateReminderBanner(
                                releaseInfo = availableUpdate!!,
                                onUpdateClick = {
                                    com.college.bustracker.update.AppUpdateManager.instance.promptUpdate(availableUpdate!!)
                                }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        // Campus Announcements Section (Prominently displayed at top)
                        if (announcements.isNotEmpty()) {
                            CampusAnnouncementsBanner(
                                announcements = announcements,
                                onAnnouncementClick = { ann ->
                                    com.college.bustracker.data.repository.AnnouncementPreferences.markAsRead(context, ann.id)
                                    selectedAnnouncementForDetail = ann
                                }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        if (isLoadingBuses) {
                            LoadingCard(message = stringResource(R.string.loading_fleet))
                        } else if (buses.isEmpty()) {
                            EmptyStateCard(
                                title = stringResource(R.string.no_active_buses_title),
                                description = stringResource(R.string.no_active_buses_desc),
                                icon = Icons.Default.DirectionsBus
                            )
                        } else {
                            // Location-Specific Bus Swap Banner
                            if (swapAlert != null || (activeSwapsForBus.isNotEmpty() && selectedStop == null)) {
                                BusSwapAlertBanner(swapAlert = swapAlert, allSwapsForBus = activeSwapsForBus, selectedStop = selectedStop)
                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            // Prominent Student Home Screen Bus ETA Card or Holiday Notice
                            if (isHolidayToday) {
                                HolidayNoticeCard(todayHolidayName = todayHolidayName)
                                Spacer(modifier = Modifier.height(12.dp))
                            } else {
                                ProminentEtaCard(
                                    formattedBusTitle = formattedBusTitle,
                                    isSwapActive = isSwapActive,
                                    originalBusId = swapAlert?.originalBusId,
                                    trackingState = trackingState,
                                    lastUpdateText = lastUpdateText,
                                    stops = stops,
                                    route = route,
                                    routeEtaResult = routeEtaResult,
                                    nextStopEta = nextStopEta,
                                    liveLoc = liveLoc,
                                    selectedStop = selectedStop,
                                    upcomingStopsEta = upcomingStopsEta,
                                    onNavigateToMap = onNavigateToMap,
                                    onReportIssue = {
                                        feedbackInitialType = com.college.bustracker.data.model.StudentFeedback.TYPE_BUS
                                        feedbackPreselectedBusId = selectedBus?.busId
                                        showFeedbackDialog = true
                                    }
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            // Driver & My Boarding Stop Bento Info
                            DriverInfoCard(
                                driverInfo = driverInfo,
                                selectedStop = selectedStop
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            // Bus & Stop Selector Card
                            BusAndStopSelectorCard(
                                buses = buses,
                                selectedBus = selectedBus,
                                route = route,
                                stops = stops,
                                selectedStop = selectedStop,
                                busDropdownOpen = busDropdownOpen,
                                onBusDropdownOpenChange = { busDropdownOpen = it },
                                onSelectBus = { bus ->
                                    viewModel.selectBus(bus)
                                    busDropdownOpen = false
                                },
                                stopDropdownOpen = stopDropdownOpen,
                                onStopDropdownOpenChange = { stopDropdownOpen = it },
                                onSelectStop = { stop ->
                                    viewModel.selectStop(stop)
                                    stopDropdownOpen = false
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // FleetX Updates & About Section (Track only)
                        com.college.bustracker.update.ui.UpdateCard()

                        Spacer(modifier = Modifier.height(12.dp))

                        // Student Propose New Stop Card (Track only)
                        StudentProposeStopCard(
                            isCapturing = isCapturingStopLocation,
                            captureError = stopLocationCaptureError,
                            submissionMessage = stopSubmissionMessage,
                            submissionError = stopSubmissionError,
                            stabilizationDaysLeft = stabilizationDaysLeft,
                            onProposeClick = {
                                viewModel.clearStopSubmissionStatus()
                                stopLocationCaptureError = null
                                proposedStopName = ""
                                proposedStopNameError = null
                                val hasPerm = androidx.core.content.ContextCompat.checkSelfPermission(
                                    context,
                                    android.Manifest.permission.ACCESS_FINE_LOCATION
                                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    isCapturingStopLocation = true
                                    viewModel.captureCurrentStopLocation { success, errorMsg ->
                                        isCapturingStopLocation = false
                                        if (!success) {
                                            stopLocationCaptureError = errorMsg ?: "Failed to capture GPS location"
                                        }
                                    }
                                } else {
                                    stopLocationPermissionLauncher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
                                }
                            }
                        )
                    }
                }

                1 -> {
                    // TAB 1: NOTICES (Between Track and Bus Pass)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.surface)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        StudentTopHeader(
                            subtitle = "CAMPUS NOTICES",
                            onNavigateToStaffLogin = onNavigateToStaffLogin,
                            onLanguageClick = { showLanguageDialog = true }
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        StudentNoticesCard(
                            notices = notices,
                            includeDrivers = noticesIncludeDrivers,
                            onSelectNotice = {
                                com.college.bustracker.data.repository.AnnouncementPreferences.markAsRead(context, it.id)
                                selectedAnnouncementForDetail = it
                            }
                        )
                    }
                }

                2 -> {
                    // TAB 2: BUS PASS
                    if (busPassViewModel != null) {
                        BusPassScreen(
                            viewModel = busPassViewModel,
                            onNavigateBack = { selectedTab = 0 },
                            showBackButton = false
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.surface)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onNavigateToBusPass,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                            ) {
                                Text(stringResource(R.string.view_scan))
                            }
                        }
                    }
                }

                3 -> {
                    // TAB 3: SCHEDULE & INFO
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.surface)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        StudentTopHeader(
                            subtitle = "ROUTE TIMETABLE",
                            onNavigateToStaffLogin = onNavigateToStaffLogin,
                            onLanguageClick = { showLanguageDialog = true }
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Master Timetable PDF Card (College-Wide / All Routes)
                        MasterSchedulePdfCard(
                            pdfUrl = operatingSchedule.allRoutesPdfUrl,
                            pdfName = operatingSchedule.allRoutesPdfName,
                            onViewPdf = { url, name ->
                                coroutineScope.launch {
                                    SchedulePdfHelper.openPdf(context, url, name)
                                }
                            }
                        )

                        // Route-Specific Timetable PDF Card (if route has an individual timetable)
                        val currentRoute = route
                        if (currentRoute != null && !currentRoute.schedulePdfUrl.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            RouteSchedulePdfCard(
                                route = currentRoute,
                                onViewPdf = { url, name ->
                                    coroutineScope.launch {
                                        SchedulePdfHelper.openPdf(context, url, name)
                                    }
                                }
                            )
                        }

                        // Route Stops Timeline Card
                        if (stops.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            RouteStopsTimelineCard(
                                routeName = route?.name,
                                stops = stops,
                                selectedStop = selectedStop
                            )
                        }

                        // Campus Announcements Card
                        if (announcements.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            CampusAnnouncementsBanner(
                                announcements = announcements,
                                onAnnouncementClick = { ann ->
                                    com.college.bustracker.data.repository.AnnouncementPreferences.markAsRead(context, ann.id)
                                    selectedAnnouncementForDetail = ann
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Automatic Student Transit Backup Card
                        AutomaticStudentTransitBackupCard(
                            viewModel = viewModel,
                            selectedBus = selectedBus
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Student Feedback & Transit Reports Card (Schedule tab)
                        StudentFeedbackCard(
                            onOpenFeedback = { isApp ->
                                feedbackInitialType = if (isApp) com.college.bustracker.data.model.StudentFeedback.TYPE_APP else com.college.bustracker.data.model.StudentFeedback.TYPE_BUS
                                feedbackPreselectedBusId = if (isApp) null else selectedBus?.busId
                                showFeedbackDialog = true
                            }
                        )
                    }
                }
            }
            }
        }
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

    if (showFeedbackDialog) {
        StudentFeedbackDialog(
            buses = buses,
            initialFeedbackType = feedbackInitialType,
            preselectedBusId = feedbackPreselectedBusId,
            onDismiss = { showFeedbackDialog = false },
            onSubmit = { report, onResult ->
                viewModel.submitFeedback(report, onResult)
            }
        )
    }

    val capturedLoc = capturedStopLocation
    if (capturedLoc != null) {
        val stopRequiredMsg = stringResource(R.string.stop_name_required)
        val modalPalette = FleetXTheme.colors
        AlertDialog(
            onDismissRequest = {
                if (!isSubmittingStop) {
                    viewModel.clearCapturedStopLocation()
                }
            },
            shape = RoundedCornerShape(22.dp),
            containerColor = modalPalette.surfaceCard,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(modalPalette.primaryTint, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddLocationAlt,
                            contentDescription = null,
                            tint = modalPalette.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.propose_bus_stop_title),
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = modalPalette.onSurfaceCard
                        )
                        Text(
                            text = "Student Stop Submission",
                            fontSize = 12.sp,
                            color = modalPalette.textMuted
                        )
                    }
                }
            },
            text = {
                Column {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, modalPalette.outline, RoundedCornerShape(14.dp)),
                        shape = RoundedCornerShape(14.dp),
                        color = modalPalette.surface
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SELECTED ROUTE",
                                    fontFamily = FleetXMonoFamily,
                                    fontSize = 10.sp,
                                    color = modalPalette.textMuted
                                )
                                SwissMonoPill(
                                    text = selectedBus?.busNumber?.let { if (it.startsWith("BUS", ignoreCase = true)) it.uppercase() else "BUS $it" } ?: "BUS",
                                    containerColor = modalPalette.primaryTint,
                                    contentColor = modalPalette.onPrimaryTint
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(
                                    R.string.assigned_bus_route_label,
                                    selectedBus?.busNumber ?: "Bus",
                                    route?.name ?: "Route"
                                ),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = modalPalette.onSurfaceCard
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(modalPalette.outline)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "CAPTURED GPS",
                                        fontFamily = FleetXMonoFamily,
                                        fontSize = 10.sp,
                                        color = modalPalette.textMuted
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.gps_coords_format,
                                            "%.5f".format(capturedLoc.latitude),
                                            "%.5f".format(capturedLoc.longitude)
                                        ),
                                        fontFamily = FleetXMonoFamily,
                                        style = FleetXMotion.TabularTextStyle,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = modalPalette.onSurfaceCard
                                    )
                                }
                                if (capturedLoc.hasAccuracy()) {
                                    SwissMonoPill(
                                        text = "±${capturedLoc.accuracy.toInt()}m",
                                        containerColor = modalPalette.successTint,
                                        contentColor = modalPalette.onSuccessTint,
                                        leadingDotColor = modalPalette.success
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = proposedStopName,
                        onValueChange = {
                            proposedStopName = it
                            proposedStopNameError = null
                        },
                        label = { Text(stringResource(R.string.stop_name_label)) },
                        placeholder = { Text(stringResource(R.string.stop_name_placeholder)) },
                        isError = proposedStopNameError != null,
                        supportingText = proposedStopNameError?.let { { Text(it, color = modalPalette.error) } },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = modalPalette.primary,
                            unfocusedBorderColor = modalPalette.outlineStrong,
                            focusedTextColor = modalPalette.onSurfaceCard,
                            unfocusedTextColor = modalPalette.onSurfaceCard
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (proposedStopName.trim().isBlank()) {
                            proposedStopNameError = stopRequiredMsg
                            return@Button
                        }
                        viewModel.submitStopRequest(proposedStopName)
                    },
                    enabled = !isSubmittingStop,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = modalPalette.primary)
                ) {
                    if (isSubmittingStop) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.submitting_ellipsis))
                    } else {
                        Text(stringResource(R.string.submit_to_admin_action), fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.clearCapturedStopLocation() },
                    enabled = !isSubmittingStop
                ) {
                    Text(stringResource(R.string.cancel), color = modalPalette.textMuted)
                }
            }
        )
    }
}

@Composable
private fun StudentNoticesCard(
    notices: List<com.college.bustracker.data.model.Announcement>,
    includeDrivers: Boolean,
    onSelectNotice: (com.college.bustracker.data.model.Announcement) -> Unit
) {
    val dateFmt = remember { java.text.SimpleDateFormat("dd MMM, hh:mm a", java.util.Locale.getDefault()) }
    val isKannada = LocalContext.current.resources.configuration.locales[0].language == "kn"
    var showAllNotices by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Emergency, 2=Important, 3=General
    val palette = FleetXTheme.colors

    val emergencyNotices = remember(notices) {
        notices.filter { it.priority == com.college.bustracker.data.model.Announcement.PRIORITY_URGENT }
    }
    val importantNotices = remember(notices) {
        notices.filter { it.priority == com.college.bustracker.data.model.Announcement.PRIORITY_IMPORTANT }
    }
    val generalNotices = remember(notices) {
        notices.filter {
            it.priority != com.college.bustracker.data.model.Announcement.PRIORITY_URGENT &&
                it.priority != com.college.bustracker.data.model.Announcement.PRIORITY_IMPORTANT
        }
    }
    val filteredNotices = remember(selectedFilter, notices, emergencyNotices, importantNotices, generalNotices) {
        when (selectedFilter) {
            1 -> emergencyNotices
            2 -> importantNotices
            3 -> generalNotices
            else -> notices
        }
    }
    val visibleNotices = if (showAllNotices) filteredNotices else filteredNotices.take(10)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fleetXCardMotion(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Notices Page Header & Scope Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Notices",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface
                )
                Spacer(modifier = Modifier.width(8.dp))
                SwissMonoPill(
                    text = "${notices.size.toString().padStart(2, '0')} ACTIVE",
                    containerColor = palette.primary,
                    contentColor = Color.White
                )
            }
            Text(
                text = if (includeDrivers) "ADMIN + DRIVER" else "ADMIN ONLY",
                fontFamily = FleetXMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textMuted
            )
        }

        // Interactive Category Filter Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf(
                stringResource(R.string.filter_all_count, notices.size),
                stringResource(R.string.filter_emergency_count, emergencyNotices.size),
                stringResource(R.string.filter_important_count, importantNotices.size),
                stringResource(R.string.filter_general_count, generalNotices.size)
            )
            filters.forEachIndexed { idx, label ->
                val isSelected = selectedFilter == idx
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSelected) palette.graphite else palette.surfaceCard,
                    border = if (isSelected) null else BorderStroke(1.dp, palette.outline),
                    modifier = Modifier.clickable {
                        selectedFilter = idx
                        showAllNotices = false
                    }
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelected) Color.White else palette.onSurfaceCard,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        if (filteredNotices.isEmpty()) {
            EmptyStateCard(
                title = stringResource(R.string.no_notices_found),
                description = stringResource(R.string.no_notices_filter_desc),
                icon = Icons.Default.Description
            )
        } else {
            visibleNotices.forEach { notice ->
                val title = notice.getDisplayTitle(isKannada)
                val msg = notice.getDisplayMessage(isKannada)
                val isUrgent = notice.priority == com.college.bustracker.data.model.Announcement.PRIORITY_URGENT
                val isImportant = notice.priority == com.college.bustracker.data.model.Announcement.PRIORITY_IMPORTANT

                val cardBg = if (isUrgent) palette.errorTint.copy(alpha = if (palette.isDark) 0.6f else 0.75f) else palette.surfaceCard
                val cardBorder = when {
                    isUrgent -> palette.error.copy(alpha = 0.45f)
                    isImportant -> palette.warning.copy(alpha = 0.35f)
                    else -> palette.outline
                }

                SwissCard(
                    cornerRadius = 18.dp,
                    containerColor = cardBg,
                    borderColor = cardBorder,
                    onClick = { onSelectNotice(notice) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SwissMonoPill(
                                    text = when {
                                        isUrgent -> stringResource(R.string.badge_emergency)
                                        isImportant -> stringResource(R.string.badge_important)
                                        else -> stringResource(R.string.badge_general)
                                    },
                                    containerColor = when {
                                        isUrgent -> palette.error
                                        isImportant -> palette.warningTint
                                        else -> palette.surfaceSubtle
                                    },
                                    contentColor = when {
                                        isUrgent -> Color.White
                                        isImportant -> palette.onWarningTint
                                        else -> palette.onSurfaceSubtle
                                    }
                                )
                                if (notice.targetAudience == com.college.bustracker.data.model.Announcement.AUDIENCE_DRIVERS_ONLY) {
                                    SwissMonoPill(
                                        text = stringResource(R.string.badge_driver),
                                        containerColor = palette.primaryTint,
                                        contentColor = palette.onPrimaryTint
                                    )
                                }
                            }
                            Text(
                                text = dateFmt.format(java.util.Date(notice.createdAt)),
                                fontFamily = FleetXMonoFamily,
                                style = FleetXMotion.TabularTextStyle,
                                fontSize = 10.sp,
                                color = if (isUrgent) palette.onErrorTint else palette.textMuted
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = if (isUrgent) palette.onErrorTint else palette.onSurfaceCard,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (msg.isNotBlank()) {
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = msg,
                                fontSize = 13.sp,
                                color = if (isUrgent) palette.onErrorTint.copy(alpha = 0.9f) else palette.textMuted,
                                lineHeight = 18.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (filteredNotices.size > 10) {
                TextButton(
                    onClick = { showAllNotices = !showAllNotices },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (showAllNotices) stringResource(R.string.show_less) else stringResource(R.string.show_all_count, filteredNotices.size),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun StudentProposeStopCard(
    isCapturing: Boolean,
    captureError: String?,
    submissionMessage: String?,
    submissionError: String?,
    stabilizationDaysLeft: Int?,
    onProposeClick: () -> Unit
) {
    val palette = FleetXTheme.colors
    SwissCard(
        modifier = Modifier.fleetXCardMotion(),
        cornerRadius = 18.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(palette.primaryTint, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddLocationAlt,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.propose_route_stop),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = palette.onSurfaceCard
                    )
                }
                if (stabilizationDaysLeft != null) {
                    SwissMonoPill(
                        text = "OPEN · ${stabilizationDaysLeft}d",
                        containerColor = palette.successTint,
                        contentColor = palette.onSuccessTint
                    )
                }
            }
            Text(
                text = "Notice a new boarding stop? Stand at the stop, capture GPS coordinates, and send it to Admin for review.",
                fontSize = 12.sp,
                color = palette.textMuted,
                lineHeight = 17.sp,
                modifier = Modifier.padding(vertical = 10.dp)
            )
            if (!captureError.isNullOrBlank()) {
                Text(
                    text = captureError,
                    fontSize = 12.sp,
                    color = palette.error,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            if (!submissionError.isNullOrBlank()) {
                Text(
                    text = submissionError,
                    fontSize = 12.sp,
                    color = palette.error,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            if (!submissionMessage.isNullOrBlank()) {
                Text(
                    text = submissionMessage,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.success,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            Button(
                onClick = onProposeClick,
                enabled = !isCapturing,
                modifier = Modifier
                    .fillMaxWidth()
                    .fleetXTouchTarget(),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
            ) {
                if (isCapturing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Capturing GPS...")
                } else {
                    Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.propose_route_stop), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StudentTopHeader(
    subtitle: String = "CAMPUS TRANSIT",
    onNavigateToStaffLogin: () -> Unit,
    onLanguageClick: () -> Unit
) {
    val palette = FleetXTheme.colors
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
                    .background(palette.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DirectionsBus,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = "FleetX",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontFamily = FleetXMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SwissThemeToggleButton()

            SwissLanguageChip(onClick = onLanguageClick)

            Button(
                onClick = onNavigateToStaffLogin,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (palette.isDark) palette.primary else palette.graphite,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.height(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = Color.White
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Staff",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun QuickTimetablePdfBanner(
    title: String? = null,
    pdfName: String?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBFDBFE)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFFDBEAFE), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = Color(0xFF1D4ED8),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title ?: stringResource(R.string.route_schedule_pdf_title),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFF1E3A8A)
                    )
                    Text(
                        text = pdfName ?: stringResource(R.string.route_schedule_pdf_desc),
                        fontSize = 12.sp,
                        color = Color(0xFF2563EB),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.OpenInNew,
                contentDescription = null,
                tint = Color(0xFF1D4ED8),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun RouteSchedulePdfCard(
    route: Route?,
    onViewPdf: (url: String, name: String?) -> Unit
) {
    val palette = FleetXTheme.colors
    if (route == null) return
    val url = route.schedulePdfUrl
    if (url.isNullOrBlank()) {
        SwissCard(modifier = Modifier.fleetXCardMotion(), cornerRadius = 18.dp) {
            Column(modifier = Modifier.padding(18.dp)) {
                SectionHeader(
                    title = stringResource(R.string.route_schedule_pdf_title),
                    icon = Icons.Default.Description
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surface, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = palette.textSubtle,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.no_schedule_pdf_available),
                        fontSize = 12.sp,
                        color = palette.textMuted
                    )
                }
            }
        }
    } else {
        SwissCard(
            modifier = Modifier.fleetXCardMotion(),
            cornerRadius = 18.dp,
            containerColor = palette.graphite,
            borderColor = palette.graphite,
            onClick = { onViewPdf(url, route.schedulePdfName) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(palette.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = route.schedulePdfName ?: stringResource(R.string.route_schedule_pdf_title),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.onGraphite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = route.name.uppercase(),
                            fontFamily = FleetXMonoFamily,
                            fontSize = 11.sp,
                            color = palette.onGraphite.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.OpenInNew,
                    contentDescription = null,
                    tint = palette.onGraphite.copy(alpha = 0.8f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun MasterSchedulePdfCard(
    pdfUrl: String?,
    pdfName: String?,
    onViewPdf: (url: String, name: String?) -> Unit
) {
    val palette = FleetXTheme.colors
    if (!pdfUrl.isNullOrBlank()) {
        SwissCard(
            modifier = Modifier.fleetXCardMotion(),
            cornerRadius = 18.dp,
            containerColor = palette.graphite,
            borderColor = palette.graphite,
            onClick = { onViewPdf(pdfUrl, pdfName) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(palette.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.master_timetable_title),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.onGraphite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = pdfName ?: "ALL ROUTES · OFFICIAL PDF",
                            fontFamily = FleetXMonoFamily,
                            fontSize = 11.sp,
                            color = palette.onGraphite.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.OpenInNew,
                    contentDescription = null,
                    tint = palette.onGraphite.copy(alpha = 0.8f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    } else {
        SwissCard(modifier = Modifier.fleetXCardMotion(), cornerRadius = 18.dp) {
            Column(modifier = Modifier.padding(18.dp)) {
                SectionHeader(
                    title = stringResource(R.string.master_timetable_title),
                    icon = Icons.Default.Description
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surface, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = palette.textSubtle,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.no_master_timetable_available),
                        fontSize = 12.sp,
                        color = palette.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun CampusAnnouncementsBanner(
    announcements: List<com.college.bustracker.data.model.Announcement>,
    onAnnouncementClick: (com.college.bustracker.data.model.Announcement) -> Unit
) {
    val context = LocalContext.current
    val palette = FleetXTheme.colors
    SwissCard(
        modifier = Modifier.fleetXCardMotion(),
        cornerRadius = 18.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .background(palette.primaryTint, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.campus_announcements),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurfaceCard
                    )
                }
                val unreadCount = announcements.count {
                    !com.college.bustracker.data.repository.AnnouncementPreferences.isAnnouncementRead(context, it.id)
                }
                if (unreadCount > 0) {
                    SwissMonoPill(
                        text = "$unreadCount ${stringResource(R.string.unread_badge)}",
                        containerColor = palette.primary,
                        contentColor = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                announcements.forEach { announcement ->
                    val isRead = com.college.bustracker.data.repository.AnnouncementPreferences.isAnnouncementRead(context, announcement.id)
                    com.college.bustracker.ui.announcement.AnnouncementCard(
                        announcement = announcement,
                        isUnread = !isRead,
                        onClick = { onAnnouncementClick(announcement) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BusSwapAlertBanner(
    swapAlert: BusSwap?,
    allSwapsForBus: List<BusSwap> = emptyList(),
    selectedStop: BusStop?
) {
    if (swapAlert == null && allSwapsForBus.isEmpty()) return
    val palette = FleetXTheme.colors

    SwissCard(
        cornerRadius = 18.dp,
        containerColor = palette.warningTint,
        borderColor = palette.warning.copy(alpha = 0.4f)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = null,
                    tint = if (palette.isDark) palette.onWarningTint else palette.warning,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.bus_replacement_notice),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onWarningTint
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (swapAlert != null) {
                Text(
                    text = stringResource(
                        R.string.bus_replacement_operating_today,
                        swapAlert.replacementBusId,
                        swapAlert.originalBusId
                    ),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onWarningTint
                )

                Text(
                    text = stringResource(
                        R.string.affects_stop,
                        selectedStop?.name ?: stringResource(R.string.all_route_stops_label)
                    ),
                    fontSize = 12.sp,
                    color = palette.onWarningTint.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                val rawMsg = swapAlert.message.trim()
                if (rawMsg.isNotBlank() && !rawMsg.startsWith("Bus swap reported:", ignoreCase = true)) {
                    Text(
                        text = "Reason: " + rawMsg,
                        fontSize = 12.sp,
                        color = palette.onWarningTint
                    )
                }
            } else if (allSwapsForBus.size > 1 && selectedStop == null) {
                Text(
                    text = "Multiple replacement buses operating today for this route:",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onWarningTint
                )
                Spacer(modifier = Modifier.height(6.dp))
                allSwapsForBus.forEach { swap ->
                    Text(
                        text = "• " + swap.replacementBusId + " operating for selected stops",
                        fontSize = 12.sp,
                        color = palette.onWarningTint,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Select your boarding stop above to view tracking for your bus.",
                    fontSize = 11.sp,
                    color = palette.onWarningTint.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun HolidayNoticeCard(todayHolidayName: String?) {
    val palette = FleetXTheme.colors
    SwissCard(
        modifier = Modifier.fleetXCardMotion(),
        cornerRadius = 18.dp,
        containerColor = palette.primaryTint,
        borderColor = palette.primary.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(palette.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = stringResource(R.string.no_bus_service_today),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onPrimaryTint
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = stringResource(
                        R.string.holiday_prefix,
                        todayHolidayName ?: stringResource(R.string.college_holiday)
                    ),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.onPrimaryTint.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BusAndStopSelectorCard(
    buses: List<com.college.bustracker.data.model.Bus>,
    selectedBus: com.college.bustracker.data.model.Bus?,
    route: Route?,
    stops: List<BusStop>,
    selectedStop: BusStop?,
    busDropdownOpen: Boolean,
    onBusDropdownOpenChange: (Boolean) -> Unit,
    onSelectBus: (com.college.bustracker.data.model.Bus) -> Unit,
    stopDropdownOpen: Boolean,
    onStopDropdownOpenChange: (Boolean) -> Unit,
    onSelectStop: (BusStop) -> Unit
) {
    val palette = FleetXTheme.colors
    SwissCard(
        modifier = Modifier.fleetXCardMotion(),
        cornerRadius = 18.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            SectionHeader(
                title = stringResource(R.string.select_bus_and_route),
                icon = Icons.Default.DirectionsBus
            )

            Spacer(modifier = Modifier.height(12.dp))

            ExposedDropdownMenuBox(
                expanded = busDropdownOpen,
                onExpandedChange = onBusDropdownOpenChange
            ) {
                OutlinedTextField(
                    value = selectedBus?.let {
                        if (it.registrationNumber.isNotBlank()) "${it.busNumber} • ${it.registrationNumber}" else it.busNumber
                    } ?: stringResource(R.string.select_a_bus),
                    onValueChange = {},
                    readOnly = true,
                    leadingIcon = {
                        Icon(Icons.Default.DirectionsBus, contentDescription = null, tint = palette.primary)
                    },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = busDropdownOpen) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.outlineStrong,
                        focusedTextColor = palette.onSurfaceCard,
                        unfocusedTextColor = palette.onSurfaceCard,
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface
                    )
                )
                ExposedDropdownMenu(
                    expanded = busDropdownOpen,
                    onDismissRequest = { onBusDropdownOpenChange(false) }
                ) {
                    buses.forEach { bus ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = if (bus.registrationNumber.isNotBlank()) "${bus.busNumber} • ${bus.registrationNumber}" else bus.busNumber,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                    if (bus.active) {
                                        Text(
                                            text = stringResource(R.string.in_active_service),
                                            fontSize = 11.sp,
                                            color = StatusActiveGreen
                                        )
                                    }
                                }
                            },
                            onClick = { onSelectBus(bus) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Route Summary Indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface, RoundedCornerShape(12.dp))
                    .border(1.dp, palette.outline, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(palette.primary, CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (route != null) stringResource(R.string.route_prefix, route.name) else stringResource(R.string.no_route_assigned),
                    fontFamily = FleetXMonoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (route != null) palette.onSurfaceCard else palette.textMuted
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Boarding Stop Selector
            Text(
                text = stringResource(R.string.my_boarding_stop_label),
                fontSize = 12.sp,
                color = palette.textMuted,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))

            ExposedDropdownMenuBox(
                expanded = stopDropdownOpen,
                onExpandedChange = { if (stops.isNotEmpty()) onStopDropdownOpenChange(!stopDropdownOpen) }
            ) {
                OutlinedTextField(
                    value = when {
                        stops.isEmpty() -> stringResource(R.string.no_active_stops)
                        selectedStop != null -> "${selectedStop.order.toString().padStart(2, '0')}. ${selectedStop.name}"
                        else -> stringResource(R.string.choose_boarding_stop)
                    },
                    onValueChange = {},
                    readOnly = true,
                    enabled = stops.isNotEmpty(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = if (stops.isNotEmpty()) palette.primary else palette.outlineStrong
                        )
                    },
                    trailingIcon = {
                        if (stops.isNotEmpty()) {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = stopDropdownOpen)
                        }
                    },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.outlineStrong,
                        focusedTextColor = palette.onSurfaceCard,
                        unfocusedTextColor = palette.onSurfaceCard,
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface
                    )
                )
                if (stops.isNotEmpty()) {
                    ExposedDropdownMenu(
                        expanded = stopDropdownOpen,
                        onDismissRequest = { onStopDropdownOpenChange(false) }
                    ) {
                        stops.forEach { stop ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .background(palette.primaryTint, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stop.order.toString().padStart(2, '0'),
                                                fontFamily = FleetXMonoFamily,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.primary
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = stop.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                },
                                onClick = { onSelectStop(stop) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OperatingScheduleCard(
    operatingSchedule: com.college.bustracker.data.model.RouteSchedule
) {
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
                title = stringResource(R.string.operating_windows),
                icon = Icons.Default.Schedule
            )

            Spacer(modifier = Modifier.height(12.dp))

            val sched = operatingSchedule
            if (!sched.morning.enabled && !sched.evening.enabled) {
                Text(
                    text = stringResource(R.string.operating_schedule_disabled),
                    fontSize = 13.sp,
                    color = Color(0xFF94A3B8)
                )
            } else {
                if (sched.morning.enabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF8FAFC), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.morning_route),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF475569)
                        )
                        Text(
                            text = "${sched.morning.startTime} – ${sched.morning.endTime}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (sched.evening.enabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF8FAFC), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.evening_return),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF475569)
                        )
                        Text(
                            text = "${sched.evening.startTime} – ${sched.evening.endTime}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteStopsTimelineCard(
    stops: List<BusStop>,
    selectedStop: BusStop?,
    routeName: String? = null
) {
    val palette = FleetXTheme.colors
    SwissCard(
        modifier = Modifier.fleetXCardMotion(),
        cornerRadius = 18.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = routeName ?: stringResource(R.string.route_stops_count, stops.size),
                    icon = Icons.Default.LocationOn,
                    modifier = Modifier.weight(1f)
                )
                SwissMonoPill(
                    text = "${stops.size.toString().padStart(2, '0')} STOPS",
                    containerColor = palette.surfaceSubtle,
                    contentColor = palette.onSurfaceSubtle
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.outline))
            Spacer(modifier = Modifier.height(12.dp))

            stops.forEachIndexed { index, stop ->
                val isSelectedBoardingStop = selectedStop?.stopId == stop.stopId
                val isFinalStop = index == stops.lastIndex
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isSelectedBoardingStop) palette.primaryTint else Color.Transparent,
                            RoundedCornerShape(12.dp)
                        )
                        .then(
                            if (isSelectedBoardingStop) {
                                Modifier.border(1.dp, palette.primary.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(
                                when {
                                    isSelectedBoardingStop -> palette.primary
                                    isFinalStop -> palette.graphite
                                    else -> palette.surfaceSubtle
                                },
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stop.order.toString().padStart(2, '0'),
                            fontFamily = FleetXMonoFamily,
                            style = FleetXMotion.TabularTextStyle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isSelectedBoardingStop || isFinalStop -> Color.White
                                else -> palette.onSurfaceCard
                            }
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stop.name,
                            fontSize = 14.sp,
                            fontWeight = if (isSelectedBoardingStop || isFinalStop) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelectedBoardingStop) palette.onPrimaryTint else palette.onSurfaceCard
                        )
                        if (isSelectedBoardingStop) {
                            Text(
                                text = "YOUR BOARDING STOP",
                                fontFamily = FleetXMonoFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                        } else if (isFinalStop) {
                            Text(
                                text = "CAMPUS DESTINATION",
                                fontFamily = FleetXMonoFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textMuted
                            )
                        }
                    }
                    SwissMonoPill(
                        text = "#${stop.order.toString().padStart(2, '0')}",
                        containerColor = if (isSelectedBoardingStop) palette.primary else palette.surface,
                        contentColor = if (isSelectedBoardingStop) Color.White else palette.textMuted
                    )
                }
                if (index < stops.size - 1) {
                    Box(
                        modifier = Modifier
                            .padding(start = 21.dp)
                            .width(2.dp)
                            .height(10.dp)
                            .background(palette.outline)
                    )
                }
            }
        }
    }
}

@Composable
private fun AutomaticStudentTransitBackupCard(
    viewModel: StudentViewModel,
    selectedBus: com.college.bustracker.data.model.Bus?
) {
    val context = LocalContext.current
    val isAutoEnabled by viewModel.isAutoSharingEnabled.collectAsState()
    val autoRideState by viewModel.automaticRideState.collectAsState()
    val autoAssignedBusId by viewModel.autoAssignedBusId.collectAsState()
    val isLocationServicesEnabled by viewModel.isLocationServicesEnabled.collectAsState()

    var showConsentDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var locationWarningDismissed by remember { mutableStateOf(false) }

    // Location Services OFF Banner
    if (!isLocationServicesEnabled && isAutoEnabled && !locationWarningDismissed) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFECACA)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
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
                                .size(32.dp)
                                .background(StatusDangerRed.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = StatusDangerRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.location_turned_off),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color(0xFF991B1B)
                            )
                            Text(
                                text = stringResource(R.string.turn_on_location_desc),
                                fontSize = 12.sp,
                                color = Color(0xFFB91C1C)
                            )
                        }
                    }
                    IconButton(
                        onClick = { locationWarningDismissed = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = Color(0xFF991B1B),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        com.college.bustracker.util.SettingsOpener.openLocationSettings(context)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDangerRed),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.open_settings), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    val palette = FleetXTheme.colors
    SwissCard(
        modifier = Modifier.fleetXCardMotion(),
        cornerRadius = 18.dp,
        containerColor = if (isAutoEnabled) palette.successTint else palette.surfaceCard,
        borderColor = if (isAutoEnabled) palette.success.copy(alpha = 0.35f) else palette.outline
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
                            .size(36.dp)
                            .background(
                                if (isAutoEnabled) palette.success.copy(alpha = 0.18f) else palette.primaryTint,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolunteerActivism,
                            contentDescription = null,
                            tint = if (isAutoEnabled) (if (palette.isDark) palette.onSuccessTint else palette.success) else palette.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.auto_backup_title),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurfaceCard
                        )
                        Text(
                            text = if (isAutoEnabled) stringResource(R.string.configured_for_bus, autoAssignedBusId ?: "Bus") else stringResource(R.string.one_time_setup),
                            fontSize = 11.sp,
                            color = palette.textMuted
                        )
                    }
                }

                if (isAutoEnabled) {
                    val (badgeText, badgeBg, badgeTextColor) = when (autoRideState) {
                        AutomaticRideState.CONTRIBUTING -> Triple("Active Contributor", palette.successTint, palette.onSuccessTint)
                        AutomaticRideState.POSSIBLY_RIDING -> Triple("Verifying Transit", palette.warningTint, palette.onWarningTint)
                        AutomaticRideState.WAITING_FOR_BUS -> Triple("Ready on Route", palette.successTint, palette.onSuccessTint)
                        AutomaticRideState.WAITING_FOR_WINDOW -> Triple("Standby Window", palette.surfaceSubtle, palette.onSurfaceSubtle)
                        AutomaticRideState.ENDING_RIDE -> Triple("Ride Concluded", palette.warningTint, palette.onWarningTint)
                        else -> Triple("Enabled", palette.successTint, palette.onSuccessTint)
                    }
                    Box(
                        modifier = Modifier
                            .background(badgeBg, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeTextColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (!isAutoEnabled) {
                Text(
                    text = stringResource(R.string.auto_backup_help),
                    fontSize = 12.sp,
                    color = palette.textMuted,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { showConsentDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(stringResource(R.string.enable_auto_sharing), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                val stateDescription = when (autoRideState) {
                    AutomaticRideState.CONTRIBUTING -> "Your phone is currently riding and contributing backup telemetry for ${autoAssignedBusId ?: "your bus"}."
                    AutomaticRideState.POSSIBLY_RIDING -> "Analyzing route alignment and velocity matching to confirm boarding."
                    AutomaticRideState.WAITING_FOR_BUS -> "Monitoring scheduled route windows. Will start automatically when you board ${autoAssignedBusId ?: "your bus"}."
                    AutomaticRideState.WAITING_FOR_WINDOW -> "Currently outside route schedule hours. Passive monitoring is fully sleeping (0% battery drain)."
                    AutomaticRideState.ENDING_RIDE -> "Disembarkation detected. Telemetry upload concluded."
                    else -> "Automatic ride monitoring active."
                }
                Text(
                    text = stateDescription,
                    fontSize = 12.sp,
                    color = palette.onSuccessTint,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        Text(stringResource(R.string.transit_settings), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { viewModel.disableAutoSharing() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusDangerRed),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        Text(stringResource(R.string.stop_sharing), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                }
            }
        }
    }

    // One-Time Consent Dialog
    if (showConsentDialog) {
        val busNumber = selectedBus?.busNumber ?: "Selected Bus"
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.enable_auto_backup_dialog_title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Contribute backup GPS for $busNumber seamlessly without manual toggling.",
                        fontSize = 13.sp,
                        color = Color(0xFF334155)
                    )
                    Row(verticalAlignment = Alignment.Top) {
                        Text("🕒 ", fontSize = 14.sp)
                        Text(
                            text = "Scheduled Hours Only: Operates exclusively during morning and evening route windows. 0% battery drain otherwise.",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Text("🔒 ", fontSize = 14.sp)
                        Text(
                            text = "Privacy Protected: Anonymous telemetry only. Your personal location is never visible to students or logged.",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Text("🤖 ", fontSize = 14.sp)
                        Text(
                            text = "Automatic Detection: Begins when motion matches the bus route, and stops automatically when you disembark.",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedBus?.busId?.let { id ->
                            viewModel.enableAutoSharing(id)
                        }
                        showConsentDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CollegePrimary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(stringResource(R.string.agree_and_enable), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConsentDialog = false }
                ) {
                    Text(stringResource(R.string.not_now), fontSize = 13.sp, color = Color(0xFF64748B))
                }
            }
        )
    }

    // Transit Settings Dialog
    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = {
                Text(stringResource(R.string.transit_backup_settings_title), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.currently_assigned_to, autoAssignedBusId ?: "None"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = stringResource(R.string.switch_anytime_desc, selectedBus?.busNumber ?: "None"),
                        fontSize = 12.sp,
                        color = Color(0xFF64748B)
                    )
                    if (selectedBus != null && selectedBus.busId != autoAssignedBusId) {
                        OutlinedButton(
                            onClick = {
                                viewModel.changeAutoSharingBus(selectedBus.busId)
                                showSettingsDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.switch_to_bus, selectedBus.busNumber))
                        }
                    }
                    Button(
                        onClick = {
                            viewModel.disableAutoSharing()
                            showSettingsDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusDangerRed),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(stringResource(R.string.disable_auto_sharing), color = Color.White)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }
}

@Composable
private fun ProminentEtaCard(
    formattedBusTitle: String,
    isSwapActive: Boolean,
    originalBusId: String?,
    trackingState: TrackingDisplayState,
    lastUpdateText: String,
    stops: List<BusStop>,
    route: Route?,
    routeEtaResult: RouteEtaResult?,
    nextStopEta: StopEta?,
    liveLoc: LiveLocation?,
    selectedStop: BusStop?,
    upcomingStopsEta: List<StopEta>,
    onNavigateToMap: () -> Unit,
    onReportIssue: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = FleetXTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current

    SwissCard(
        modifier = modifier.fleetXCardMotion(),
        cornerRadius = 22.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header Row: Bus Number & Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formattedBusTitle,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = palette.onSurfaceCard,
                            letterSpacing = (-0.3).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isSwapActive) {
                            Spacer(modifier = Modifier.width(8.dp))
                            SwissMonoPill(
                                text = stringResource(R.string.replacement_tag),
                                containerColor = palette.warningTint,
                                contentColor = palette.onWarningTint
                            )
                        }
                    }
                    if (isSwapActive) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.operating_for_bus, originalBusId ?: ""),
                            fontSize = 11.sp,
                            color = palette.warning,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.wrapContentWidth()
                ) {
                    StatusBadge(state = trackingState)
                    if (trackingState == TrackingDisplayState.ACTIVE && lastUpdateText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = lastUpdateText,
                            fontFamily = FleetXMonoFamily,
                            style = FleetXMotion.TabularTextStyle,
                            fontSize = 10.sp,
                            color = palette.textMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Live Horizontal Route Strip (up to 4 milestone nodes in current trip direction)
            val tripStops = remember(stops, upcomingStopsEta) {
                if (upcomingStopsEta.size >= 2) upcomingStopsEta.map { it.stop } else stops
            }
            if (tripStops.size >= 2) {
                Spacer(modifier = Modifier.height(14.dp))
                val stripNodes = remember(tripStops, nextStopEta, selectedStop, upcomingStopsEta) {
                    val passedIds = upcomingStopsEta.filter { it.isPassed }.map { it.stop.stopId }.toSet()
                    val activeStopId = nextStopEta?.stop?.stopId ?: selectedStop?.stopId
                    val indices = linkedSetOf(0)
                    val activeIdx = tripStops.indexOfFirst { it.stopId == activeStopId }
                    val selectedIdx = tripStops.indexOfFirst { it.stopId == selectedStop?.stopId }
                    if (activeIdx in 1 until tripStops.lastIndex) indices.add(activeIdx)
                    if (selectedIdx in 1 until tripStops.lastIndex && indices.size < 3) indices.add(selectedIdx)
                    if (indices.size < 3 && tripStops.size > 2) indices.add(tripStops.size / 2)
                    if (indices.size < 3 && tripStops.size > 3) indices.add((tripStops.size * 2) / 3)
                    indices.add(tripStops.lastIndex)
                    indices.sorted().take(4).map { idx ->
                        val s = tripStops[idx]
                        RouteStripNode(
                            orderLabel = s.order.toString().padStart(2, '0'),
                            shortName = s.name.split(" ").firstOrNull()?.take(8) ?: s.name.take(8),
                            isActive = s.stopId == activeStopId || (activeStopId == null && s.stopId == selectedStop?.stopId),
                            isPassed = passedIds.contains(s.stopId)
                        )
                    }
                }
                val passedCount = upcomingStopsEta.count { it.isPassed }
                val progressFraction = if (tripStops.size > 1 && trackingState == TrackingDisplayState.ACTIVE) {
                    (passedCount.toFloat() / (tripStops.size - 1).toFloat()).coerceIn(0.08f, 1f)
                } else {
                    0f
                }
                val firstOrder = tripStops.first().order.toString().padStart(2, '0')
                val lastOrder = tripStops.last().order.toString().padStart(2, '0')
                val lastShort = tripStops.last().name.split(" ").firstOrNull()?.take(8) ?: "BITM"

                HorizontalRouteStrip(
                    routeTitle = "$firstOrder -> $lastOrder $lastShort",
                    progressFraction = progressFraction,
                    nodes = stripNodes
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Next Stop / Destination Row
            val nextStopLabel = when {
                routeEtaResult?.status == EtaStatus.ARRIVED_FINAL_STOP -> stringResource(R.string.final_destination)
                trackingState == TrackingDisplayState.INACTIVE -> stringResource(R.string.first_scheduled_stop)
                else -> stringResource(R.string.next_stop)
            }
            val nextStopDisplayName = when {
                routeEtaResult?.status == EtaStatus.ARRIVED_FINAL_STOP ->
                    stops.lastOrNull()?.name ?: stringResource(R.string.campus_stop)
                nextStopEta != null ->
                    nextStopEta.stop.name
                stops.isNotEmpty() ->
                    stops.first().name
                else ->
                    stringResource(R.string.no_route_stops_assigned)
            }

            Column {
                Text(
                    text = nextStopLabel.uppercase(),
                    fontFamily = FleetXMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textMuted,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.NearMe,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = nextStopDisplayName,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurfaceCard,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Prominent ETA & Distance Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        when {
                            routeEtaResult?.status == EtaStatus.ARRIVED_FINAL_STOP -> palette.successTint
                            trackingState == TrackingDisplayState.ACTIVE -> palette.surface
                            trackingState == TrackingDisplayState.STALE -> palette.warningTint
                            else -> palette.surface
                        },
                        RoundedCornerShape(16.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = when {
                            routeEtaResult?.status == EtaStatus.ARRIVED_FINAL_STOP -> palette.success.copy(alpha = 0.35f)
                            trackingState == TrackingDisplayState.ACTIVE -> palette.outline
                            trackingState == TrackingDisplayState.STALE -> palette.warning.copy(alpha = 0.35f)
                            else -> palette.outline
                        },
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column {
                    when {
                        // 1. ARRIVED AT FINAL DESTINATION
                        routeEtaResult?.status == EtaStatus.ARRIVED_FINAL_STOP -> {
                            Text(
                                text = stringResource(R.string.status_label),
                                fontFamily = FleetXMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSuccessTint,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.arrived),
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black,
                                color = if (palette.isDark) palette.onSuccessTint else palette.success
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.at_final_destination),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.onSuccessTint
                            )
                        }

                        // 2. NO ROUTE / NO STOPS
                        route == null || stops.isEmpty() || routeEtaResult?.status == EtaStatus.NO_ROUTE -> {
                            Text(
                                text = stringResource(R.string.estimated_arrival_caps),
                                fontFamily = FleetXMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textMuted,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.eta_unavailable),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.no_route_stops_configured),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textSubtle
                            )
                        }

                        // 3. ACTIVE BUS WITH LIVE ETA
                        trackingState == TrackingDisplayState.ACTIVE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f, fill = false)) {
                                    Text(
                                        text = stringResource(R.string.eta_label),
                                        fontFamily = FleetXMonoFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textMuted,
                                        letterSpacing = 0.8.sp
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = nextStopEta?.etaFormatted ?: "~5 min",
                                        fontSize = 34.sp,
                                        fontWeight = FontWeight.Black,
                                        style = FleetXMotion.TabularTextStyle,
                                        color = if (palette.isDark) palette.onSuccessTint else palette.success,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                val distFormatted = nextStopEta?.distanceFormatted ?: ""
                                if (distFormatted.isNotBlank() && distFormatted != "—") {
                                    SwissMonoPill(
                                        text = stringResource(R.string.away_suffix, distFormatted),
                                        containerColor = palette.successTint,
                                        contentColor = palette.onSuccessTint
                                    )
                                }
                            }

                            val speedKmH = ((liveLoc?.speed ?: 0f) * 3.6).toInt()
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = null,
                                    tint = if (palette.isDark) palette.onSuccessTint else palette.success,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (speedKmH > 2) stringResource(R.string.in_motion, speedKmH) else stringResource(R.string.stationary_at_stop),
                                    fontFamily = FleetXMonoFamily,
                                    style = FleetXMotion.TabularTextStyle,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textMuted
                                )
                            }

                            if (selectedStop != null && nextStopEta != null && selectedStop.stopId != nextStopEta.stop.stopId) {
                                val boardingEta = remember(upcomingStopsEta, selectedStop) {
                                    upcomingStopsEta.find { it.stop.stopId == selectedStop.stopId }
                                }
                                if (boardingEta != null) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = palette.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(
                                                R.string.your_stop_eta_format,
                                                selectedStop.name,
                                                boardingEta.etaFormatted,
                                                boardingEta.distanceFormatted
                                            ),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.onSurfaceCard
                                        )
                                    }
                                }
                            }
                        }

                        // 4. WAITING FOR GPS
                        trackingState == TrackingDisplayState.WAITING_FOR_GPS -> {
                            Text(
                                text = stringResource(R.string.estimated_arrival_caps),
                                fontFamily = FleetXMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textMuted,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.eta_unavailable),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.waiting_for_location),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textSubtle
                            )
                        }

                        // 5. STALE LOCATION
                        trackingState == TrackingDisplayState.STALE -> {
                            Text(
                                text = stringResource(R.string.estimated_arrival_caps),
                                fontFamily = FleetXMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onWarningTint,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.eta_unavailable),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onWarningTint
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.location_stale_msg, lastUpdateText),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.onWarningTint
                            )
                        }

                        // 6. INACTIVE / BUS NOT STARTED
                        else -> {
                            Text(
                                text = stringResource(R.string.estimated_arrival_caps),
                                fontFamily = FleetXMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textMuted,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.bus_not_started),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurfaceCard
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.refer_to_scheduled_times),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textMuted
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ETA Accuracy Disclaimer Dropdown
            var isDisclaimerExpanded by rememberSaveable { mutableStateOf(false) }
            val isKn = com.college.bustracker.util.LocaleHelper.isKannada(context)

            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (isDisclaimerExpanded) palette.outlineStrong else palette.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .clickable { isDisclaimerExpanded = !isDisclaimerExpanded }
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isKn) "ETA ಅಂದಾಜು ಮಾಹಿತಿ (ಟ್ರಾಫಿಕ್/ವಿಳಂಬಗಳು)" else "ETA is estimated • Traffic conditions apply",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (isDisclaimerExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (isDisclaimerExpanded) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isKn) {
                                "ಬಸ್ ಆಗಮನದ ಸಮಯವು ಅಂದಾಜು ಮಾತ್ರವಾಗಿದ್ದು, GPS ಸಿಗ್ನಲ್, ನೆಟ್ವರ್ಕ್, ಟ್ರಾಫಿಕ್ ಅಥವಾ ರಸ್ತೆ ವಿಳಂಬಗಳಿಂದಾಗಿ ಬದಲಾಗಬಹುದು. ಗರಿಷ್ಠ ನಿಖರತೆಗಾಗಿ, ದಯವಿಟ್ಟು ಮ್ಯಾಪ್ನಲ್ಲಿ ಬಸ್ನ ರಿಯಲ್-ಟೈಮ್ ಲೈವ್ ಸ್ಥಳವನ್ನು ಪರಿಶೀಲಿಸಿ."
                            } else {
                                "Bus arrival times are calculated from live GPS and route progress. Estimates may vary due to signals, traffic density, boarding stops, or network latency. For real-time precision, check the live bus position on the map."
                            },
                            fontSize = 11.sp,
                            color = palette.textMuted,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Map Navigation Button: OPEN LIVE TRACK MAP ->
            Button(
                onClick = {
                    com.college.bustracker.analytics.StudentAnalyticsManager.logEvent(
                        context,
                        com.college.bustracker.analytics.StudentAnalyticsManager.EVENT_LIVE_TRACKING_OPENED
                    )
                    onNavigateToMap()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (trackingState == TrackingDisplayState.ACTIVE) palette.primary else palette.graphite
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Map,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.view_bus_map_action),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun DriverInfoCard(
    driverInfo: DriverDisplayInfo?,
    selectedStop: BusStop? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = FleetXTheme.colors

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Driver Card (Bento Left / Full if no stop selected)
        SwissCard(
            modifier = Modifier.weight(1f),
            cornerRadius = 18.dp
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = stringResource(R.string.driver_caps),
                    fontFamily = FleetXMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textMuted,
                    letterSpacing = 0.6.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = driverInfo?.driverName?.ifBlank { stringResource(R.string.driver_unassigned) } ?: stringResource(R.string.driver_unassigned),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (driverInfo?.isAssigned == true) palette.onSurfaceCard else palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val busTag = driverInfo?.busTitle?.takeIf { it.isNotBlank() && it != "—" }
                if (busTag != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (driverInfo.isReplacement) "TEMP · $busTag" else busTag,
                        fontFamily = FleetXMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (driverInfo.isReplacement) palette.warning else palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                val phone = driverInfo?.phoneNumber
                if (!phone.isNullOrBlank()) {
                    Button(
                        onClick = {
                            try {
                                val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                                    data = Uri.parse("tel:${phone.trim()}")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(dialIntent)
                            } catch (e: Exception) {
                                android.util.Log.e("StudentHomeScreen", "Failed to start phone dialer: ${e.message}", e)
                                android.widget.Toast.makeText(context, "Could not open dialer: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.success),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = "Call Driver",
                            modifier = Modifier.size(15.dp),
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.call_driver),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = if (driverInfo?.isAssigned == true) stringResource(R.string.phone_not_available) else "No driver active",
                        fontSize = 11.sp,
                        color = palette.textSubtle
                    )
                }
            }
        }

        // My Boarding Stop Bento Card (Right) when selected
        if (selectedStop != null) {
            SwissCard(
                modifier = Modifier.weight(1f),
                cornerRadius = 18.dp,
                containerColor = palette.primaryTint,
                borderColor = palette.primary.copy(alpha = 0.28f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "MY STOP",
                        fontFamily = FleetXMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryTint.copy(alpha = 0.8f),
                        letterSpacing = 0.6.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${selectedStop.order.toString().padStart(2, '0')}. ${selectedStop.name}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onPrimaryTint,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(palette.primary, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Arrival alerts active",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.onPrimaryTint,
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
private fun UpdateReminderBanner(
    releaseInfo: com.college.bustracker.update.model.AppReleaseInfo,
    onUpdateClick: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isKn = com.college.bustracker.util.LocaleHelper.isKannada(context)
    val palette = FleetXTheme.colors
    SwissCard(
        cornerRadius = 18.dp,
        containerColor = palette.primaryTint,
        borderColor = palette.primary.copy(alpha = 0.45f),
        onClick = onUpdateClick
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(palette.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isKn) "ಹೊಸ ಅಪ್ಡೇಟ್ ಲಭ್ಯವಿದೆ: v${releaseInfo.versionName}" else "Update Available: FleetX v${releaseInfo.versionName}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = palette.onPrimaryTint
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isKn) "ಉತ್ತಮ ಕಾರ್ಯಕ್ಷಮತೆ ಮತ್ತು ಹೊಸ ವೈಶಿಷ್ಟ್ಯಗಳಿಗಾಗಿ ಅಪ್ಡೇಟ್ ಮಾಡಿ" else "Tap here to download and install the latest version",
                    fontSize = 11.sp,
                    color = palette.primary,
                    lineHeight = 15.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onUpdateClick,
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (isKn) "ಅಪ್ಡೇಟ್" else "Update",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}
