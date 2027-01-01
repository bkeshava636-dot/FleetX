package com.college.bustracker.ui.student

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import com.college.bustracker.ui.common.FleetXMotion
import com.college.bustracker.ui.common.fleetXCardMotion
import com.college.bustracker.ui.common.fleetXTouchTarget
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Translate
import androidx.compose.ui.window.Dialog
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
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
    val routeRoadPolyline by viewModel.routeRoadPolyline.collectAsState()
    val activeDetourPolyline by viewModel.activeDetourPolyline.collectAsState()
    val isOffRoute by viewModel.isOffRoute.collectAsState()

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showInfoUpdatesDialog by remember { mutableStateOf(false) }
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

    val pagerState = rememberPagerState(initialPage = selectedTab, pageCount = { 4 })
    var isFullMapExpanded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(pagerState.currentPage) {
        selectedTab = pagerState.currentPage
        if (pagerState.currentPage != 0 && isFullMapExpanded) {
            isFullMapExpanded = false
        }
    }
    BackHandler(enabled = isFullMapExpanded) {
        isFullMapExpanded = false
    }

    val hazeState = remember { HazeState() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 3,
            userScrollEnabled = pagerState.currentPage != 0 && !isFullMapExpanded,
            modifier = Modifier
                .fillMaxSize()
                .haze(state = hazeState)
                .statusBarsPadding()
        ) { currentTab ->
            when (currentTab) {
                0 -> {
                    // TAB 0: MAP-FIRST LIVE TRACK (Swiss / Rapido Layout)
                    val passedStopIds = remember(upcomingStopsEta) {
                        upcomingStopsEta.filter { it.isPassed }.map { it.stop.stopId }.toSet()
                    }
                    var mapType by remember { mutableStateOf(MapType.NORMAL) }
                    val mapStops = remember(stops) { stops.filter { it.hasCoordinates } }
                    val fallbackCenter = remember(selectedStop, mapStops) {
                        selectedStop?.takeIf { it.hasCoordinates }?.let { LatLng(it.latitude, it.longitude) }
                            ?: mapStops.firstOrNull()?.let { LatLng(it.latitude, it.longitude) }
                            ?: LatLng(15.1394, 76.9214)
                    }
                    val cameraPositionState = rememberCameraPositionState {
                        val lat = liveLoc?.latitude ?: 0.0
                        val lng = liveLoc?.longitude ?: 0.0
                        val target = if (lat != 0.0 && lng != 0.0 && trackingState != TrackingDisplayState.INACTIVE) {
                            LatLng(lat, lng)
                        } else {
                            fallbackCenter
                        }
                        position = CameraPosition.fromLatLngZoom(target, 14.5f)
                    }
                    var centeredBusIdForLive by remember { mutableStateOf<String?>(null) }
                    var centeredTargetKeyForFallback by remember { mutableStateOf<String?>(null) }
                    LaunchedEffect(
                        selectedBus?.busId,
                        selectedStop?.stopId,
                        liveLoc?.latitude,
                        liveLoc?.longitude,
                        trackingState,
                        mapStops
                    ) {
                        val busId = selectedBus?.busId ?: return@LaunchedEffect
                        val lat = liveLoc?.latitude ?: 0.0
                        val lng = liveLoc?.longitude ?: 0.0
                        if (lat != 0.0 && lng != 0.0 && trackingState != TrackingDisplayState.INACTIVE) {
                            if (centeredBusIdForLive != busId) {
                                val isInitial = centeredBusIdForLive == null && centeredTargetKeyForFallback == null
                                centeredBusIdForLive = busId
                                val update = CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), 14.5f)
                                if (isInitial) {
                                    cameraPositionState.move(update)
                                } else {
                                    cameraPositionState.animate(update, 450)
                                }
                            }
                        } else if (mapStops.isNotEmpty() || selectedStop?.hasCoordinates == true) {
                            val stopKey = "${busId}_${selectedStop?.stopId ?: ""}_${fallbackCenter.latitude}_${fallbackCenter.longitude}"
                            if (centeredTargetKeyForFallback != stopKey && centeredBusIdForLive != busId) {
                                val isInitial = centeredTargetKeyForFallback == null && centeredBusIdForLive == null
                                centeredTargetKeyForFallback = stopKey
                                val update = CameraUpdateFactory.newLatLngZoom(fallbackCenter, 14.5f)
                                if (isInitial) {
                                    cameraPositionState.move(update)
                                } else {
                                    cameraPositionState.animate(update, 450)
                                }
                            }
                        }
                    }

                    val availableUpdate by com.college.bustracker.update.AppUpdateManager.instance.availableUpdateInfo.collectAsState()
                    val density = LocalDensity.current
                    val sheetDragY = remember { Animatable(0f) }
                    var sheetHeightPx by remember { mutableIntStateOf(0) }
                    val pullDismissThresholdPx = with(density) { 88.dp.toPx() }
                    val pullUpMaxPx = with(density) { 156.dp.toPx() }
                    val sheetVisibilityProgress by animateFloatAsState(
                        targetValue = if (isFullMapExpanded) 0f else 1f,
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                        label = "sheetVisibility"
                    )
                    val totalSheetOffsetPx = ((1f - sheetVisibilityProgress) * sheetHeightPx.toFloat()) + sheetDragY.value
                    val mapBottomPaddingDp = with(density) {
                        ((sheetHeightPx - totalSheetOffsetPx).coerceAtLeast(0f)).toDp()
                    }
                    val pullUpProgress = if (isFullMapExpanded) 0f else ((-sheetDragY.value) / pullUpMaxPx).coerceIn(0f, 1f)

                    LaunchedEffect(isFullMapExpanded) {
                        if (!isFullMapExpanded && sheetDragY.value != 0f) {
                            sheetDragY.snapTo(0f)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.surface)
                    ) {
                        // Full-bleed Map Viewport behind the draggable bottom sheet
                        GoogleMap(
                            modifier = Modifier.fillMaxSize(),
                            cameraPositionState = cameraPositionState,
                            properties = MapProperties(mapType = mapType),
                            contentPadding = PaddingValues(bottom = mapBottomPaddingDp),
                            uiSettings = MapUiSettings(
                                zoomControlsEnabled = false,
                                compassEnabled = false,
                                mapToolbarEnabled = false,
                                myLocationButtonEnabled = false
                            )
                        ) {
                                val roadPoints = if (routeRoadPolyline.isNotEmpty()) {
                                    routeRoadPolyline
                                } else {
                                    mapStops.map { LatLng(it.latitude, it.longitude) }
                                }
                                if (roadPoints.isNotEmpty()) {
                                    Polyline(
                                        points = roadPoints,
                                        color = Color(0xFF155EEF),
                                        width = 9f
                                    )
                                }
                                val detourPoints = activeDetourPolyline
                                if (isOffRoute && !detourPoints.isNullOrEmpty()) {
                                    Polyline(
                                        points = detourPoints,
                                        color = Color(0xFFD97706),
                                        width = 10f
                                    )
                                }
                                val nextStopId = nextStopEta?.stop?.stopId
                                val targetSelectedStopId = selectedStop?.stopId
                                mapStops.forEach { stop ->
                                    val state = when {
                                        stop.stopId == nextStopId -> StopMarkerIconCache.StopState.NEXT_ETA
                                        stop.stopId == targetSelectedStopId -> StopMarkerIconCache.StopState.SELECTED
                                        passedStopIds.contains(stop.stopId) -> StopMarkerIconCache.StopState.PASSED
                                        else -> StopMarkerIconCache.StopState.NORMAL
                                    }
                                    Marker(
                                        state = rememberMarkerState(
                                            key = "home_stop_${stop.stopId}_${stop.latitude}_${stop.longitude}",
                                            position = LatLng(stop.latitude, stop.longitude)
                                        ).apply {
                                            position = LatLng(stop.latitude, stop.longitude)
                                        },
                                        title = "${stop.order}. ${stop.name}",
                                        icon = StopMarkerIconCache.getIcon(context, stop.order, state),
                                        anchor = androidx.compose.ui.geometry.Offset(0.5f, 0.5f),
                                        onClick = {
                                            viewModel.selectStop(stop)
                                            false
                                        }
                                    )
                                }
                                val lat = liveLoc?.latitude ?: 0.0
                                val lng = liveLoc?.longitude ?: 0.0
                                val speedMps = liveLoc?.speed ?: 0.0f
                                val bearing = liveLoc?.bearing ?: 0.0f
                                if (lat != 0.0 && lng != 0.0 && trackingState != TrackingDisplayState.INACTIVE) {
                                    Marker(
                                        state = rememberMarkerState(
                                            key = "home_live_bus",
                                            position = LatLng(lat, lng)
                                        ).apply { position = LatLng(lat, lng) },
                                        title = formattedBusTitle,
                                        snippet = lastUpdateText,
                                        rotation = if (speedMps > 1.0f) bearing else 0.0f,
                                        anchor = androidx.compose.ui.geometry.Offset(0.5f, 0.5f),
                                        flat = true,
                                        icon = BusMarkerIconCache.getIcon(context, trackingState, speedMps > 1.0f)
                                    )
                                }
                            }

                            // Floating Top Bar over Map
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                com.college.bustracker.ui.common.LiquidGlassSurface(
                                    onClick = if (isFullMapExpanded) ({ isFullMapExpanded = false }) else null,
                                    shape = RoundedCornerShape(999.dp),
                                    shadowElevation = 4.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(palette.primary, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isFullMapExpanded) Icons.AutoMirrored.Filled.ArrowBack else Icons.Default.DirectionsBus,
                                                contentDescription = if (isFullMapExpanded) stringResource(R.string.back) else null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = if (isFullMapExpanded) formattedBusTitle else "FleetX",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = palette.onSurfaceCard,
                                                lineHeight = 14.sp
                                            )
                                            Text(
                                                text = if (isFullMapExpanded) (route?.name ?: stringResource(R.string.live_map_subtitle)) else stringResource(R.string.live_map_subtitle),
                                                fontFamily = FleetXMonoFamily,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = palette.textMuted,
                                                letterSpacing = 0.6.sp,
                                                lineHeight = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SwissThemeToggleButton()

                                    com.college.bustracker.ui.common.LiquidGlassSurface(
                                        onClick = { showInfoUpdatesDialog = true },
                                        shape = CircleShape,
                                        shadowElevation = 4.dp,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Info,
                                                contentDescription = stringResource(R.string.updates_and_info),
                                                tint = palette.onSurfaceCard,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            if (availableUpdate != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(7.dp)
                                                        .size(7.dp)
                                                        .background(palette.error, CircleShape)
                                                )
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = onNavigateToStaffLogin,
                                        shape = RoundedCornerShape(999.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.primary,
                                            contentColor = Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = stringResource(R.string.staff_btn),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            // Floating Bottom-of-Map Controls (Status Pill + Re-center/Layers/Expand)
                            val selectedEtaRow = remember(selectedStop, upcomingStopsEta, nextStopEta) {
                                val targetId = selectedStop?.stopId
                                if (targetId != null) {
                                    upcomingStopsEta.find { it.stop.stopId == targetId } ?: nextStopEta
                                } else {
                                    nextStopEta
                                }
                            }
                            val statusDotColor = when {
                                isHolidayToday -> palette.warning
                                trackingState == TrackingDisplayState.ACTIVE -> palette.success
                                trackingState == TrackingDisplayState.WAITING_FOR_GPS -> palette.warning
                                trackingState == TrackingDisplayState.STALE -> palette.warning
                                else -> palette.textSubtle
                            }
                            val etaPillLabel = when {
                                isHolidayToday -> stringResource(R.string.status_pill_holiday, formattedBusTitle)
                                trackingState == TrackingDisplayState.ACTIVE -> {
                                    val mins = selectedEtaRow?.etaMinutes
                                    if (mins != null) stringResource(R.string.status_pill_eta_min, formattedBusTitle, mins)
                                    else stringResource(R.string.status_pill_live, formattedBusTitle)
                                }
                                trackingState == TrackingDisplayState.WAITING_FOR_GPS -> stringResource(R.string.status_pill_gps_wait, formattedBusTitle)
                                trackingState == TrackingDisplayState.STALE -> stringResource(R.string.status_pill_stale, formattedBusTitle)
                                else -> stringResource(R.string.status_pill_off_duty, formattedBusTitle)
                            }

                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(
                                        start = 12.dp,
                                        end = 12.dp,
                                        bottom = mapBottomPaddingDp + 12.dp
                                    ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = palette.surfaceCard.copy(alpha = 0.94f),
                                    border = BorderStroke(1.dp, palette.outline),
                                    shadowElevation = 4.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(statusDotColor, CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = etaPillLabel,
                                            fontFamily = FleetXMonoFamily,
                                            style = FleetXMotion.TabularTextStyle,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.onSurfaceCard,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    com.college.bustracker.ui.common.LiquidGlassSurface(
                                        onClick = {
                                            coroutineScope.launch {
                                                val lat = liveLoc?.latitude ?: 0.0
                                                val lng = liveLoc?.longitude ?: 0.0
                                                val target = if (lat != 0.0 && lng != 0.0 && trackingState != TrackingDisplayState.INACTIVE) {
                                                    LatLng(lat, lng)
                                                } else {
                                                    fallbackCenter
                                                }
                                                cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(target, 15f), 500)
                                            }
                                        },
                                        shape = CircleShape,
                                        shadowElevation = 4.dp,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.MyLocation,
                                                contentDescription = stringResource(R.string.recenter_map),
                                                tint = palette.onSurfaceCard,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    com.college.bustracker.ui.common.LiquidGlassSurface(
                                        onClick = {
                                            mapType = if (mapType == MapType.NORMAL) MapType.HYBRID else MapType.NORMAL
                                        },
                                        shape = CircleShape,
                                        shadowElevation = 4.dp,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Layers,
                                                contentDescription = stringResource(R.string.map_layer_toggle),
                                                tint = if (mapType == MapType.HYBRID) palette.primary else palette.onSurfaceCard,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    com.college.bustracker.ui.common.LiquidGlassSurface(
                                        onClick = { isFullMapExpanded = !isFullMapExpanded },
                                        shape = CircleShape,
                                        shadowElevation = 4.dp,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isFullMapExpanded) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                                                contentDescription = stringResource(R.string.expand_full_map),
                                                tint = palette.onSurfaceCard,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }

                        // Draggable Rounded Bottom Sheet: Live Route Strip + Driver / My Stop Bento
                        // Extends seamlessly behind FloatingCommuterDock (zero extra layer seam).
                        // Pull DOWN past threshold to smoothly open Full Map; pull UP for rubber-band FleetX reveal.
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .onSizeChanged { sheetHeightPx = it.height }
                                .offset { IntOffset(0, totalSheetOffsetPx.roundToInt()) }
                                .pointerInput(pullDismissThresholdPx, pullUpMaxPx, isFullMapExpanded) {
                                    if (isFullMapExpanded) return@pointerInput
                                    detectVerticalDragGestures(
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            val rawNext = sheetDragY.value + dragAmount
                                            val next = if (rawNext < 0f) {
                                                // Smooth progressive rubber-band resistance when pulling UP
                                                val factor = if (sheetDragY.value < -pullUpMaxPx * 0.55f) 0.25f else 0.45f
                                                val damped = sheetDragY.value + (dragAmount * factor)
                                                damped.coerceIn(-pullUpMaxPx, 0f)
                                            } else {
                                                rawNext.coerceAtLeast(0f)
                                            }
                                            coroutineScope.launch { sheetDragY.snapTo(next) }
                                        },
                                        onDragEnd = {
                                            coroutineScope.launch {
                                                if (sheetDragY.value > pullDismissThresholdPx) {
                                                    isFullMapExpanded = true
                                                    sheetDragY.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                                                    )
                                                } else {
                                                    sheetDragY.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = spring(
                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            coroutineScope.launch {
                                                sheetDragY.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                        }
                                    )
                                },
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                            color = if (FleetXTheme.liquidGlassEnabled) {
                                palette.surface.copy(alpha = 0.88f)
                            } else {
                                palette.surface
                            },
                            border = if (FleetXTheme.liquidGlassEnabled) {
                                BorderStroke(
                                    1.dp,
                                    androidx.compose.ui.graphics.Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = if (palette.isDark) 0.22f else 0.78f),
                                            Color.Transparent
                                        )
                                    )
                                )
                            } else null,
                            shadowElevation = 14.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 92.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Drag handle pill
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .width(36.dp)
                                        .height(4.dp)
                                        .background(palette.outlineStrong, RoundedCornerShape(999.dp))
                                )

                                if (isLoadingBuses) {
                                    com.college.bustracker.ui.common.TrackTabSkeleton()
                                } else if (buses.isEmpty()) {
                                    EmptyStateCard(
                                        title = stringResource(R.string.no_active_buses_title),
                                        description = stringResource(R.string.no_active_buses_desc),
                                        icon = Icons.Default.DirectionsBus
                                    )
                                } else {
                                    if (swapAlert != null || (activeSwapsForBus.isNotEmpty() && selectedStop == null)) {
                                        BusSwapAlertBanner(
                                            swapAlert = swapAlert,
                                            allSwapsForBus = activeSwapsForBus,
                                            selectedStop = selectedStop
                                        )
                                    }
                                    if (isHolidayToday) {
                                        HolidayNoticeCard(todayHolidayName = todayHolidayName)
                                    }

                                    // Live Route Strip Card
                                    val tripStops = remember(stops, upcomingStopsEta) {
                                        if (upcomingStopsEta.size >= 2) upcomingStopsEta.map { it.stop } else stops
                                    }
                                    if (tripStops.size >= 2) {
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

                                    // 2-Column Driver & My Stop Bento Cards
                                    DriverInfoCard(
                                        driverInfo = driverInfo,
                                        selectedStop = selectedStop
                                    )

                                    // Animated Cartoon Bus Pull-Up Reveal: visible right above the dock while pulling UP
                                    if (pullUpProgress > 0.02f) {
                                        AnimatedCartoonBusReveal(progress = pullUpProgress)
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // TAB 1: NOTICES (Between Track and Bus Pass)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.surface)
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp)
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
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .padding(bottom = 86.dp)
                    ) {
                        if (busPassViewModel != null) {
                            val stopShortLabel = selectedStop?.let { stop ->
                                val firstWord = stop.name.split(" ").firstOrNull()?.uppercase() ?: stop.name.uppercase()
                                "${stop.order.toString().padStart(2, '0')} · $firstWord"
                            }
                            BusPassScreen(
                                viewModel = busPassViewModel,
                                onNavigateBack = {
                                    coroutineScope.launch { pagerState.animateScrollToPage(0) }
                                },
                                showBackButton = false,
                                busNumberLabel = stringResource(R.string.bus_pass_title_format, formattedBusTitle),
                                stopShortLabel = stopShortLabel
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
                }

                3 -> {
                    // TAB 3: SCHEDULE / ROUTE TIMETABLE
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.surface)
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp)
                    ) {
                        StudentTopHeader(
                            subtitle = stringResource(R.string.route_timetable_subtitle),
                            onNavigateToStaffLogin = onNavigateToStaffLogin,
                            onLanguageClick = { showLanguageDialog = true },
                            trailingPillText = formattedBusTitle
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Select Bus & Route (Moved to top of Schedule)
                        if (buses.isNotEmpty()) {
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
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        // Official Timetable PDF Card (Clean Swiss row, preferring route-specific PDF if available)
                        val masterPdfUrl = operatingSchedule.allRoutesPdfUrl
                        val currentRoute = route
                        val routePdfUrl = currentRoute?.schedulePdfUrl?.takeIf { it.isNotBlank() }
                        val effectivePdfUrl = routePdfUrl ?: masterPdfUrl?.takeIf { it.isNotBlank() }
                        val effectivePdfName = if (routePdfUrl != null) currentRoute?.schedulePdfName else operatingSchedule.allRoutesPdfName
                        OfficialTimetablePdfRow(
                            pdfUrl = effectivePdfUrl,
                            pdfName = effectivePdfName,
                            stopsCount = stops.size,
                            operatingSchedule = operatingSchedule,
                            onViewPdf = { url, name ->
                                coroutineScope.launch {
                                    SchedulePdfHelper.openPdf(context, url, name)
                                }
                            }
                        )

                        // Route Stops Timeline Card
                        if (stops.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            RouteStopsTimelineCard(
                                routeName = route?.name,
                                stops = stops,
                                selectedStop = selectedStop
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Automatic Student Transit Backup Card
                        AutomaticStudentTransitBackupCard(
                            viewModel = viewModel,
                            selectedBus = selectedBus
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Compact Propose Route Stop Row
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
            }
        }

        AnimatedVisibility(
            visible = !isFullMapExpanded,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(180)),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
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
                        label = stringResource(R.string.bus_pass),
                        icon = Icons.Default.Badge
                    ),
                    DockTabItem(
                        label = stringResource(R.string.tab_schedule_info),
                        icon = Icons.Default.Schedule
                    )
                ),
                selectedIndex = selectedTab,
                selectedPositionFraction = pagerState.currentPage + pagerState.currentPageOffsetFraction,
                hazeState = hazeState,
                onSelectTab = { target ->
                    coroutineScope.launch { pagerState.animateScrollToPage(target) }
                }
            )
        }
    }

    if (showInfoUpdatesDialog) {
        val updateManager = remember { com.college.bustracker.update.AppUpdateManager.instance }
        val availableUpdate by updateManager.availableUpdateInfo.collectAsState()
        val updateResult by updateManager.updateCheckResult.collectAsState()
        val installedVersionName = remember { updateManager.getInstalledVersionName(context) }
        val installedVersionCode = remember { updateManager.getInstalledVersionCode(context) }
        var isCheckingUpdate by remember { mutableStateOf(false) }
        var showEtaDisclaimerDialog by remember { mutableStateOf(false) }
        val isKn = com.college.bustracker.util.LocaleHelper.isKannada()

        val versionStatusLabel = when {
            availableUpdate != null -> stringResource(
                R.string.version_status_update_format,
                installedVersionName,
                installedVersionCode,
                availableUpdate!!.versionName
            )
            updateResult is com.college.bustracker.update.model.UpdateCheckResult.Error -> stringResource(
                R.string.version_status_failed_format,
                installedVersionName,
                installedVersionCode
            )
            else -> stringResource(
                R.string.version_status_latest_format,
                installedVersionName,
                installedVersionCode
            )
        }

        Dialog(onDismissRequest = { showInfoUpdatesDialog = false }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.outline),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = palette.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.help_and_support),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurfaceCard
                            )
                        }
                        Surface(
                            onClick = { showInfoUpdatesDialog = false },
                            shape = CircleShape,
                            color = palette.surfaceSubtle,
                            border = BorderStroke(1.dp, palette.outline),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = palette.onSurfaceCard,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.outline))
                    Spacer(modifier = Modifier.height(14.dp))

                    // Row 1: FleetX Updates
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.fleetx_updates_title),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurfaceCard
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = versionStatusLabel,
                                fontFamily = FleetXMonoFamily,
                                fontSize = 12.sp,
                                color = if (availableUpdate != null) palette.primary else palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OutlinedButton(
                            onClick = {
                                val pending = availableUpdate
                                if (pending != null) {
                                    updateManager.promptUpdate(pending)
                                } else if (!isCheckingUpdate) {
                                    isCheckingUpdate = true
                                    coroutineScope.launch {
                                        updateManager.checkForUpdates(context, isManual = true)
                                        isCheckingUpdate = false
                                    }
                                }
                            },
                            enabled = !isCheckingUpdate,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, palette.outlineStrong),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.onSurfaceCard),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (availableUpdate != null) stringResource(R.string.action_update) else stringResource(R.string.action_check),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.outline))
                    Spacer(modifier = Modifier.height(14.dp))

                    // Row 2: ETA Disclaimer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.eta_disclaimer_title),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurfaceCard
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.eta_disclaimer_subtitle),
                                fontSize = 12.sp,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OutlinedButton(
                            onClick = { showEtaDisclaimerDialog = true },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, palette.outlineStrong),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.onSurfaceCard),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_view),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.outline))
                    Spacer(modifier = Modifier.height(14.dp))

                    // Row 3: Language
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.language_label),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurfaceCard
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isKn) stringResource(R.string.language_kannada_label) else stringResource(R.string.language_english_default),
                                fontSize = 12.sp,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OutlinedButton(
                            onClick = {
                                showInfoUpdatesDialog = false
                                showLanguageDialog = true
                            },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, palette.outlineStrong),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.onSurfaceCard),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Translate,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isKn) "KN" else "EN",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.outline))
                    Spacer(modifier = Modifier.height(14.dp))

                    // Row 4: Liquid Glass UI Toggle
                    val isLiquidGlass = FleetXTheme.liquidGlassEnabled
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.liquid_glass_title),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurfaceCard,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.liquid_glass_subtitle),
                                fontSize = 12.sp,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        val liquidGlassDesc = stringResource(R.string.liquid_glass_title)
                        androidx.compose.material3.Switch(
                            checked = isLiquidGlass,
                            onCheckedChange = { enabled ->
                                com.college.bustracker.ui.theme.FleetXThemeController.setLiquidGlass(context, enabled)
                            },
                            modifier = Modifier.semantics { contentDescription = liquidGlassDesc }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.outline))
                    Spacer(modifier = Modifier.height(14.dp))

                    // Row 5: Report Issue or App Feedback
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.report_issue_or_feedback),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurfaceCard,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.report_issue_subtitle),
                                fontSize = 12.sp,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OutlinedButton(
                            onClick = {
                                showInfoUpdatesDialog = false
                                feedbackInitialType = com.college.bustracker.data.model.StudentFeedback.TYPE_BUS
                                feedbackPreselectedBusId = selectedBus?.busId
                                showFeedbackDialog = true
                            },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, palette.outlineStrong),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.onSurfaceCard),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Feedback,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_report),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        if (showEtaDisclaimerDialog) {
            AlertDialog(
                onDismissRequest = { showEtaDisclaimerDialog = false },
                containerColor = palette.surfaceCard,
                title = {
                    Text(
                        text = stringResource(R.string.eta_disclaimer_title),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurfaceCard
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.eta_disclaimer_body),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = palette.textMuted
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showEtaDisclaimerDialog = false }) {
                        Text(stringResource(R.string.action_got_it), fontWeight = FontWeight.Bold, color = palette.primary)
                    }
                }
            )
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
    val currentLang by com.college.bustracker.util.LocaleHelper.currentLanguage.collectAsState()
    val isKannada = currentLang == com.college.bustracker.util.LocaleHelper.LANGUAGE_KN
    var pageLimit by remember { mutableIntStateOf(20) }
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
    val visibleNotices = remember(filteredNotices, pageLimit) {
        filteredNotices.take(pageLimit)
    }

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
                        pageLimit = 20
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

            val remainingNotices = (filteredNotices.size - visibleNotices.size).coerceAtLeast(0)
            if (remainingNotices > 0) {
                com.college.bustracker.ui.common.PaginatedLoadMoreButton(
                    remainingCount = remainingNotices,
                    onLoadMore = { pageLimit += 20 }
                )
            } else if (pageLimit > 20 && filteredNotices.size > 20) {
                TextButton(
                    onClick = { pageLimit = 20 },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.show_less),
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
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.propose_route_stop),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = palette.onSurfaceCard
                        )
                        if (stabilizationDaysLeft != null) {
                            SwissMonoPill(
                                text = "${stabilizationDaysLeft}d",
                                containerColor = palette.successTint,
                                contentColor = palette.onSuccessTint
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.propose_stop_short_desc),
                        fontSize = 12.sp,
                        color = palette.textMuted
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Button(
                    onClick = onProposeClick,
                    enabled = !isCapturing,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.height(40.dp)
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GPS...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.AddLocationAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_propose), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (!captureError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = captureError,
                    fontSize = 12.sp,
                    color = palette.error
                )
            }
            if (!submissionError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = submissionError,
                    fontSize = 12.sp,
                    color = palette.error
                )
            }
            if (!submissionMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = submissionMessage,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.success
                )
            }
        }
    }
}

@Composable
private fun StudentTopHeader(
    subtitle: String = "CAMPUS TRANSIT",
    onNavigateToStaffLogin: () -> Unit,
    onLanguageClick: () -> Unit,
    trailingPillText: String? = null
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
            if (!trailingPillText.isNullOrBlank()) {
                SwissMonoPill(
                    text = trailingPillText,
                    containerColor = palette.surfaceCard,
                    contentColor = palette.onSurfaceCard,
                    borderColor = palette.outline
                )
            } else {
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
private fun OfficialTimetablePdfRow(
    pdfUrl: String?,
    pdfName: String?,
    stopsCount: Int,
    operatingSchedule: com.college.bustracker.data.model.RouteSchedule,
    onViewPdf: (url: String, name: String?) -> Unit
) {
    val palette = FleetXTheme.colors
    val scheduleHours = remember(operatingSchedule) {
        when {
            operatingSchedule.morning.enabled && operatingSchedule.evening.enabled ->
                "${operatingSchedule.morning.startTime} – ${operatingSchedule.evening.endTime}"
            operatingSchedule.morning.enabled ->
                "${operatingSchedule.morning.startTime} – ${operatingSchedule.morning.endTime}"
            operatingSchedule.evening.enabled ->
                "${operatingSchedule.evening.startTime} – ${operatingSchedule.evening.endTime}"
            else -> null
        }
    }
    val stopsBadge = stringResource(R.string.stops_count_badge, stopsCount.coerceAtLeast(1))
    val subtitleText = if (!pdfUrl.isNullOrBlank()) {
        if (scheduleHours != null) "$scheduleHours · $stopsBadge" else (pdfName?.takeIf { it.isNotBlank() } ?: stopsBadge)
    } else {
        stringResource(R.string.no_master_timetable_available)
    }
    SwissCard(
        modifier = Modifier.fleetXCardMotion(),
        cornerRadius = 18.dp,
        onClick = if (!pdfUrl.isNullOrBlank()) {
            { onViewPdf(pdfUrl, pdfName) }
        } else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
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
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.official_timetable_pdf),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurfaceCard,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleText,
                        fontFamily = FleetXMonoFamily,
                        fontSize = 11.sp,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!pdfUrl.isNullOrBlank()) {
                Icon(
                    imageVector = Icons.Default.OpenInNew,
                    contentDescription = stringResource(R.string.open_pdf_desc),
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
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
                var isEvening by remember {
                    mutableStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) >= 12)
                }
                val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                        if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                            isEvening = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) >= 12
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
                LaunchedEffect(Unit) {
                    while (true) {
                        val cal = java.util.Calendar.getInstance()
                        isEvening = cal.get(java.util.Calendar.HOUR_OF_DAY) >= 12
                        val target = (cal.clone() as java.util.Calendar).apply {
                            if (get(java.util.Calendar.HOUR_OF_DAY) >= 12) {
                                add(java.util.Calendar.DAY_OF_YEAR, 1)
                                set(java.util.Calendar.HOUR_OF_DAY, 0)
                            } else {
                                set(java.util.Calendar.HOUR_OF_DAY, 12)
                            }
                            set(java.util.Calendar.MINUTE, 0)
                            set(java.util.Calendar.SECOND, 1)
                            set(java.util.Calendar.MILLISECOND, 0)
                        }
                        val delayMs = (target.timeInMillis - cal.timeInMillis).coerceAtLeast(1_000L)
                        kotlinx.coroutines.delay(delayMs)
                    }
                }
                Text(
                    text = if (isEvening) stringResource(R.string.period_evening) else stringResource(R.string.period_morning),
                    fontFamily = FleetXMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textMuted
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
                                    isFinalStop -> palette.primary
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
    selectedBus: com.college.bustracker.data.model.Bus?,
    onReportIssue: (() -> Unit)? = null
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

            if (onReportIssue != null) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onReportIssue,
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, palette.outlineStrong),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.onSurfaceCard)
                ) {
                    Icon(
                        imageVector = Icons.Default.Feedback,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = palette.textMuted
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.report_issue_or_feedback),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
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
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Driver Card (Bento Left / Full if no stop selected)
        SwissCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            cornerRadius = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(14.dp)
            ) {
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
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                cornerRadius = 18.dp,
                containerColor = palette.primaryTint,
                borderColor = palette.primary.copy(alpha = 0.28f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(14.dp)
                ) {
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

@Composable
private fun AnimatedCartoonBusReveal(progress: Float) {
    val palette = FleetXTheme.colors
    val clamped = progress.coerceIn(0f, 1f)
    val infiniteTransition = rememberInfiniteTransition(label = "fleetxPullUpScene")

    val wheelAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wheelSpin"
    )
    val roadPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "roadScroll"
    )
    val bouncePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "coachBounce"
    )
    val cloudDrift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cloudDrift"
    )

    val skyColors = if (palette.isDark) {
        listOf(Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF4C1D95), Color(0xFF7C2D12))
    } else {
        listOf(Color(0xFF93A5E8), Color(0xFFBFAFE6), Color(0xFFF3C6A5), Color(0xFFFDE0B8))
    }
    val farMountainColor = if (palette.isDark) Color(0xFF312E81).copy(alpha = 0.65f) else Color(0xFF9FA8DA).copy(alpha = 0.55f)
    val nearMountainColor = if (palette.isDark) Color(0xFF1E293B).copy(alpha = 0.85f) else Color(0xFF7986CB).copy(alpha = 0.55f)
    val skylineColor = if (palette.isDark) Color(0xFF1E293B).copy(alpha = 0.7f) else Color(0xFF8C9EFF).copy(alpha = 0.30f)
    val treeFoliageDark = if (palette.isDark) Color(0xFF14532D) else Color(0xFF3F6212)
    val treeFoliageLight = if (palette.isDark) Color(0xFF166534) else Color(0xFF65A30D)
    val roadTopColor = if (palette.isDark) Color(0xFF0F172A) else Color(0xFF334155)
    val roadBottomColor = if (palette.isDark) Color(0xFF020617) else Color(0xFF1E293B)
    val busBlue = palette.primary
    val warmGold = Color(0xFFFBBF24)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height((148f * clamped).dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, palette.outline, RoundedCornerShape(18.dp))
            .graphicsLayer { alpha = (clamped * 1.25f).coerceIn(0f, 1f) }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val roadTop = h * 0.74f
            val roadH = h - roadTop

            // 1. Golden-hour / twilight gradient sky + horizon sun glow
            drawRect(
                brush = Brush.verticalGradient(colors = skyColors, startY = 0f, endY = roadTop),
                topLeft = Offset.Zero,
                size = Size(w, roadTop)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x66FDE68A), Color(0x00FDE68A)),
                    center = Offset(w * 0.56f, roadTop - h * 0.08f),
                    radius = w * 0.42f
                ),
                center = Offset(w * 0.56f, roadTop - h * 0.08f),
                radius = w * 0.42f
            )

            // 2. Soft sunlit clouds
            val c1x = ((w * 0.28f - cloudDrift * w * 0.45f) + w * 1.25f) % (w * 1.25f) - w * 0.12f
            val c2x = ((w * 0.75f - cloudDrift * w * 0.30f) + w * 1.25f) % (w * 1.25f) - w * 0.12f
            val cloudTint = if (palette.isDark) Color(0x44CBD5E1) else Color(0x88FFF7ED)
            listOf(Pair(c1x, h * 0.18f), Pair(c2x, h * 0.13f)).forEach { (cx, cy) ->
                drawRoundRect(cloudTint, topLeft = Offset(cx, cy), size = Size(68f, 14f), cornerRadius = CornerRadius(999f, 999f))
                drawCircle(cloudTint, radius = 14f, center = Offset(cx + 22f, cy + 2f))
                drawCircle(cloudTint, radius = 11f, center = Offset(cx + 42f, cy + 4f))
            }

            // 3. Layered mountain ridges & hazy campus/city skyline
            val farHill = Path().apply {
                moveTo(0f, roadTop)
                lineTo(0f, roadTop - h * 0.18f)
                quadraticTo(w * 0.18f, roadTop - h * 0.34f, w * 0.42f, roadTop - h * 0.16f)
                quadraticTo(w * 0.68f, roadTop - h * 0.32f, w, roadTop - h * 0.14f)
                lineTo(w, roadTop)
                close()
            }
            drawPath(farHill, color = farMountainColor)

            val bWidths = listOf(18f, 24f, 15f, 28f, 20f, 16f, 26f, 22f)
            val bHeights = listOf(28f, 44f, 24f, 52f, 34f, 22f, 46f, 30f)
            var bx = w * 0.46f
            for (i in bWidths.indices) {
                if (bx > w * 0.92f) break
                drawRect(
                    color = skylineColor,
                    topLeft = Offset(bx, roadTop - bHeights[i]),
                    size = Size(bWidths[i], bHeights[i])
                )
                bx += bWidths[i] + 4f
            }

            val nearHill = Path().apply {
                moveTo(0f, roadTop)
                lineTo(0f, roadTop - h * 0.12f)
                quadraticTo(w * 0.25f, roadTop - h * 0.24f, w * 0.56f, roadTop - h * 0.08f)
                quadraticTo(w * 0.80f, roadTop - h * 0.16f, w, roadTop - h * 0.06f)
                lineTo(w, roadTop)
                close()
            }
            drawPath(nearHill, color = nearMountainColor)

            // 4. Sunlit Foliage Trees (Left & Right)
            listOf(Triple(w * 0.09f, 32f, 24f), Triple(w * 0.93f, 28f, 20f)).forEach { (tx, trunkH, crownR) ->
                drawLine(Color(0xFF451A03), Offset(tx, roadTop), Offset(tx, roadTop - trunkH), strokeWidth = 5f, cap = StrokeCap.Round)
                drawCircle(treeFoliageDark, radius = crownR, center = Offset(tx, roadTop - trunkH - crownR * 0.45f))
                drawCircle(treeFoliageLight, radius = crownR * 0.72f, center = Offset(tx - crownR * 0.2f, roadTop - trunkH - crownR * 0.65f))
            }

            // 5. Asphalt Road, Curb & Scrolling Dashes
            drawRect(
                brush = Brush.verticalGradient(colors = listOf(roadTopColor, roadBottomColor), startY = roadTop, endY = h),
                topLeft = Offset(0f, roadTop),
                size = Size(w, roadH)
            )
            drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, roadTop), Offset(w, roadTop), strokeWidth = 2f)
            val dashW = 30f
            val dashGap = 24f
            val step = dashW + dashGap
            var dx = -(roadPhase * step)
            val dashY = roadTop + roadH * 0.55f
            while (dx < w) {
                drawLine(
                    color = Color.White.copy(alpha = 0.65f),
                    start = Offset(dx, dashY),
                    end = Offset(dx + dashW, dashY),
                    strokeWidth = 3.5f,
                    cap = StrokeCap.Round
                )
                dx += step
            }

            // 6. Warmly Lit Glass Bus-Stop Shelter & Waiting Student (Right)
            val shelterW = 94f
            val shelterH = 68f
            val shelterX = w * 0.74f
            val shelterBottom = roadTop + 2f
            val shelterTop = shelterBottom - shelterH

            // Warm amber interior glow
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x66FBBF24), Color(0x00FBBF24)),
                    center = Offset(shelterX + shelterW * 0.5f, shelterTop + shelterH * 0.45f),
                    radius = shelterW * 0.7f
                ),
                topLeft = Offset(shelterX, shelterTop),
                size = Size(shelterW, shelterH)
            )
            // Glass back panel + roof + posts
            drawRect(Color(0x28FFFFFF), topLeft = Offset(shelterX + 6f, shelterTop + 8f), size = Size(shelterW - 12f, shelterH - 10f))
            drawLine(Color(0xFF475569), Offset(shelterX + 6f, shelterTop + 6f), Offset(shelterX + 6f, shelterBottom), strokeWidth = 4f)
            drawLine(Color(0xFF475569), Offset(shelterX + shelterW - 6f, shelterTop + 6f), Offset(shelterX + shelterW - 6f, shelterBottom), strokeWidth = 4f)
            drawRoundRect(
                color = Color(0xFF334155),
                topLeft = Offset(shelterX - 4f, shelterTop),
                size = Size(shelterW + 8f, 9f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            // Warm interior ceiling strip
            drawLine(warmGold.copy(alpha = 0.85f), Offset(shelterX + 12f, shelterTop + 10f), Offset(shelterX + shelterW - 12f, shelterTop + 10f), strokeWidth = 3f)
            // Waiting student silhouette
            val stuX = shelterX + shelterW * 0.5f
            drawCircle(Color(0xFF1E293B), radius = 5.5f, center = Offset(stuX, shelterBottom - 36f))
            drawRoundRect(Color(0xFF1E293B), topLeft = Offset(stuX - 5f, shelterBottom - 30f), size = Size(10f, 18f), cornerRadius = CornerRadius(4f, 4f))
            drawLine(Color(0xFF0F172A), Offset(stuX - 2.5f, shelterBottom - 12f), Offset(stuX - 2.5f, shelterBottom), strokeWidth = 3f)
            drawLine(Color(0xFF0F172A), Offset(stuX + 2.5f, shelterBottom - 12f), Offset(stuX + 2.5f, shelterBottom), strokeWidth = 3f)

            // Blue bus-stop sign pole
            val poleX = shelterX + shelterW + 10f
            val poleTop = shelterTop - 16f
            drawLine(Color(0xFF475569), Offset(poleX, shelterBottom), Offset(poleX, poleTop), strokeWidth = 3.5f)
            drawRoundRect(busBlue, topLeft = Offset(poleX - 11f, poleTop - 8f), size = Size(22f, 20f), cornerRadius = CornerRadius(5f, 5f))
            drawRoundRect(Color.White, topLeft = Offset(poleX - 5.5f, poleTop - 3f), size = Size(11f, 10f), cornerRadius = CornerRadius(2.5f, 2.5f))

            // 7. Modern FleetX White-and-Blue Coach Bus with Glowing Speed Trails
            val busW = 196f
            val busH = 68f
            val busX = (w * 0.14f) + (w * 0.18f * clamped)
            val bounceY = sin(bouncePhase) * 1.6f
            val busBottom = roadTop + 2f + bounceY
            val busTop = busBottom - busH

            // Glowing amber horizontal speed trails behind coach
            for (i in 0..3) {
                val trailY = busTop + 16f + i * 13f
                val trailLen = 58f + (i % 2) * 26f
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0x00FBBF24), warmGold.copy(alpha = 0.72f)),
                        startX = busX - trailLen,
                        endX = busX
                    ),
                    start = Offset(busX - trailLen, trailY),
                    end = Offset(busX, trailY),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }

            // Headlight beam ahead of coach
            val beam = Path().apply {
                moveTo(busX + busW, busBottom - 16f)
                lineTo(busX + busW + 58f, busBottom - 26f)
                lineTo(busX + busW + 58f, busBottom - 4f)
                close()
            }
            drawPath(beam, color = Color(0x38FDE68A))

            // Ground shadow under coach
            drawRoundRect(
                color = Color(0x66020617),
                topLeft = Offset(busX + 6f, roadTop - 2f),
                size = Size(busW - 10f, 8f),
                cornerRadius = CornerRadius(999f, 999f)
            )

            // Sleek white coach body
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0)),
                    startY = busTop,
                    endY = busBottom
                ),
                topLeft = Offset(busX, busTop),
                size = Size(busW, busH),
                cornerRadius = CornerRadius(14f, 14f)
            )
            // FleetX blue lower swoop accent
            drawRoundRect(
                color = busBlue,
                topLeft = Offset(busX, busTop + busH * 0.56f),
                size = Size(busW * 0.96f, busH * 0.24f),
                cornerRadius = CornerRadius(8f, 8f)
            )
            // Panoramic tinted side windows + curved front windshield
            drawRoundRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(busX + 10f, busTop + 9f),
                size = Size(busW - 38f, 23f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = Color(0xFF1E293B),
                topLeft = Offset(busX + busW - 24f, busTop + 8f),
                size = Size(18f, 32f),
                cornerRadius = CornerRadius(5f, 5f)
            )
            // Window divider mullions
            for (m in 1..4) {
                val mx = busX + 10f + m * ((busW - 38f) / 5f)
                drawLine(Color(0xFFCBD5E1), Offset(mx, busTop + 9f), Offset(mx, busTop + 32f), strokeWidth = 2f)
            }
            // LED Headlight
            drawCircle(Color(0xFFFEF08A), radius = 4f, center = Offset(busX + busW - 4f, busBottom - 14f))

            // Spinning Alloy Wheels
            val wheelR = 12f
            listOf(busX + 42f, busX + busW - 38f).forEach { wx ->
                val wy = roadTop - 2f
                drawCircle(Color(0xFF0F172A), radius = wheelR, center = Offset(wx, wy))
                drawCircle(Color(0xFFCBD5E1), radius = wheelR * 0.54f, center = Offset(wx, wy))
                rotate(degrees = wheelAngle, pivot = Offset(wx, wy)) {
                    for (s in 0..2) {
                        val rad = (s * 60.0) * PI / 180.0
                        val sx = (cos(rad) * wheelR * 0.48f).toFloat()
                        val sy = (sin(rad) * wheelR * 0.48f).toFloat()
                        drawLine(Color(0xFF475569), Offset(wx - sx, wy - sy), Offset(wx + sx, wy + sy), strokeWidth = 2f)
                    }
                }
            }
        }

        // Frosted #FleetX Pill Badge in Top-Left Corner
        Text(
            text = "#FleetX",
            fontFamily = FleetXMonoFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = palette.primary,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .background(palette.surfaceCard.copy(alpha = 0.88f), RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
