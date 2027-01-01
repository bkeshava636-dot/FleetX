package com.college.bustracker.ui.student

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.college.bustracker.CollegeBusApp
import com.college.bustracker.data.model.Bus
import com.college.bustracker.data.model.BusStop
import com.college.bustracker.data.model.BusSwap
import com.college.bustracker.data.model.LiveLocation
import com.college.bustracker.data.model.Route
import com.college.bustracker.data.model.RouteSchedule
import com.college.bustracker.data.model.TrackingDisplayState
import com.college.bustracker.data.model.UserProfile
import com.college.bustracker.data.model.getDisplayState
import com.college.bustracker.util.AutomaticRideManager
import com.college.bustracker.util.AutomaticRideState
import com.college.bustracker.data.repository.StudentPreferences
import com.college.bustracker.util.AnnouncementTopicManager
import com.college.bustracker.util.BusTopicManager
import com.college.bustracker.util.EtaEngine
import com.college.bustracker.util.EtaStatus
import com.college.bustracker.util.LocationThrottler
import com.college.bustracker.util.RouteEtaResult
import com.college.bustracker.util.RoadRoutingEngine
import com.college.bustracker.util.ScheduleHelper
import com.college.bustracker.util.OperatingScheduleService
import com.college.bustracker.util.CollegeCalendarService
import com.college.bustracker.util.StopEta
import com.college.bustracker.util.StudentLocationAssistant
import com.college.bustracker.util.MultiSourceLocationEngine
import com.college.bustracker.util.SelectedSourceType
import com.college.bustracker.data.model.TemporaryAssignment
import com.google.android.gms.maps.model.LatLng
import kotlin.math.max
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StudentViewModel : ViewModel() {

    private val app = CollegeBusApp.instance
    private val busRepo = app.busRepository
    private val routeRepo = app.routeRepository
    private val swapRepo = app.busSwapRepository
    private val trackingRepo = app.trackingRepository
    private val tempAssignRepo = app.temporaryAssignmentRepository
    private val announcementRepo = app.announcementRepository
    private val stopRequestRepo = app.stopRequestRepository

    private val allFleetBuses = MutableStateFlow<List<Bus>>(emptyList())
    private var currentListeningBusId: String? = null
    private var currentListeningRouteId: String? = null

    private val _buses = MutableStateFlow<List<Bus>>(emptyList())
    val buses: StateFlow<List<Bus>> = _buses.asStateFlow()

    private val _isLoadingBuses = MutableStateFlow(true)
    val isLoadingBuses: StateFlow<Boolean> = _isLoadingBuses.asStateFlow()

    private val _selectedBus = MutableStateFlow<Bus?>(null)
    val selectedBus: StateFlow<Bus?> = _selectedBus.asStateFlow()

    private val _currentRoute = MutableStateFlow<Route?>(null)
    val currentRoute: StateFlow<Route?> = _currentRoute.asStateFlow()

    private val _selectedStop = MutableStateFlow<BusStop?>(null)
    val selectedStop: StateFlow<BusStop?> = _selectedStop.asStateFlow()

    private val _capturedStopLocation = MutableStateFlow<android.location.Location?>(null)
    val capturedStopLocation: StateFlow<android.location.Location?> = _capturedStopLocation.asStateFlow()

    private val _isSubmittingStop = MutableStateFlow(false)
    val isSubmittingStop: StateFlow<Boolean> = _isSubmittingStop.asStateFlow()

    private val _stopSubmissionMessage = MutableStateFlow<String?>(null)
    val stopSubmissionMessage: StateFlow<String?> = _stopSubmissionMessage.asStateFlow()

    private val _stopSubmissionError = MutableStateFlow<String?>(null)
    val stopSubmissionError: StateFlow<String?> = _stopSubmissionError.asStateFlow()

    private val _stabilizationDaysLeft = MutableStateFlow<Int?>(null)
    val stabilizationDaysLeft: StateFlow<Int?> = _stabilizationDaysLeft.asStateFlow()

    private var stabilizationListener: com.google.firebase.firestore.ListenerRegistration? = null

    private val _noticesIncludeDrivers = MutableStateFlow(false)
    val noticesIncludeDrivers: StateFlow<Boolean> = _noticesIncludeDrivers.asStateFlow()
    private var noticesConfigListener: com.google.firebase.firestore.ListenerRegistration? = null

    val notices: StateFlow<List<com.college.bustracker.data.model.Announcement>> = combine(
        announcementRepo.getAnnouncementsFlow(),
        _noticesIncludeDrivers
    ) { list, includeDrivers ->
        val now = System.currentTimeMillis()
        list.filter { ann ->
            val notExpired = ann.expiresAt == null || ann.expiresAt > now
            val isPublished = ann.status == com.college.bustracker.data.model.Announcement.STATUS_PUBLISHED
            val matchesRoleFilter = includeDrivers ||
                ann.targetAudience != com.college.bustracker.data.model.Announcement.AUDIENCE_DRIVERS_ONLY
            isPublished && notExpired && matchesRoleFilter
        }
    }.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), emptyList())

    val announcements: StateFlow<List<com.college.bustracker.data.model.Announcement>> = combine(
        announcementRepo.getAnnouncementsFlow(),
        _selectedBus,
        _currentRoute,
        _selectedStop
    ) { list, bus, route, stop ->
        val now = System.currentTimeMillis()
        list.filter { it.isRelevantToStudent(bus?.busId, route?.routeId, stop?.stopId, now) }
    }.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), emptyList())

    private val _liveLocation = MutableStateFlow<LiveLocation?>(null)
    val liveLocation: StateFlow<LiveLocation?> = _liveLocation.asStateFlow()

    private val _trackingState = MutableStateFlow(TrackingDisplayState.INACTIVE)
    val trackingState: StateFlow<TrackingDisplayState> = _trackingState.asStateFlow()

    private val _activeSwapForStudent = MutableStateFlow<BusSwap?>(null)
    val activeSwapForStudent: StateFlow<BusSwap?> = _activeSwapForStudent.asStateFlow()

    private val _assignedDriverPhone = MutableStateFlow<String?>(null)

    private val _activeSwapsForBus = MutableStateFlow<List<BusSwap>>(emptyList())
    val activeSwapsForBus: StateFlow<List<BusSwap>> = _activeSwapsForBus.asStateFlow()

    private val _activeTemporaryAssignment = MutableStateFlow<TemporaryAssignment?>(null)
    val activeTemporaryAssignment: StateFlow<TemporaryAssignment?> = _activeTemporaryAssignment.asStateFlow()

    private val _nextStop = MutableStateFlow<BusStop?>(null)
    val nextStop: StateFlow<BusStop?> = _nextStop.asStateFlow()

    private val _routeEtaResult = MutableStateFlow<RouteEtaResult?>(null)
    val routeEtaResult: StateFlow<RouteEtaResult?> = _routeEtaResult.asStateFlow()

    private val _nextStopEta = MutableStateFlow<StopEta?>(null)
    val nextStopEta: StateFlow<StopEta?> = _nextStopEta.asStateFlow()

    private val _upcomingStopsEta = MutableStateFlow<List<StopEta>>(emptyList())
    val upcomingStopsEta: StateFlow<List<StopEta>> = _upcomingStopsEta.asStateFlow()

    private val _drivers = MutableStateFlow<List<UserProfile>>(emptyList())
    val drivers: StateFlow<List<UserProfile>> = _drivers.asStateFlow()

    private val _driverDisplayInfo = MutableStateFlow<DriverDisplayInfo?>(null)
    val driverDisplayInfo: StateFlow<DriverDisplayInfo?> = _driverDisplayInfo.asStateFlow()

    private val _routeRoadPolyline = MutableStateFlow<List<LatLng>>(emptyList())
    val routeRoadPolyline: StateFlow<List<LatLng>> = _routeRoadPolyline.asStateFlow()

    private val _activeDetourPolyline = MutableStateFlow<List<LatLng>?>(null)
    val activeDetourPolyline: StateFlow<List<LatLng>?> = _activeDetourPolyline.asStateFlow()

    private val _isOffRoute = MutableStateFlow(false)
    val isOffRoute: StateFlow<Boolean> = _isOffRoute.asStateFlow()

    private var detourFetchJob: Job? = null

    private var lastCalcLat = 0.0
    private var lastCalcLon = 0.0
    private var lastCalcTimeMs = 0L
    private var previousPassedStopIndex = -1
    private var lastCalculatedSpeedMs = -1.0f
    private var lastNextStopEtaMinutes: Int? = null
    private var lastNextStopId: String? = null

    private val allRoutes = MutableStateFlow<List<Route>>(emptyList())

    private var lastSubscribedBusId: String? = null

    private val _openAnnouncementEvent = MutableStateFlow<String?>(null)
    val openAnnouncementEvent: StateFlow<String?> = _openAnnouncementEvent.asStateFlow()

    private val _pendingNavigationRoute = MutableStateFlow<String?>(null)
    val pendingNavigationRoute: StateFlow<String?> = _pendingNavigationRoute.asStateFlow()

    fun requestNavigateToRoute(route: String) {
        _pendingNavigationRoute.value = route
    }

    fun clearPendingNavigationRoute() {
        _pendingNavigationRoute.value = null
    }

    private val _lastUpdateText = MutableStateFlow("Never")
    val lastUpdateText: StateFlow<String> = _lastUpdateText.asStateFlow()

    val isSharingLocation: StateFlow<Boolean> = StudentLocationAssistant.isSharing
    val contributedBusId: StateFlow<String?> = StudentLocationAssistant.contributedBusId

    val automaticRideState: StateFlow<AutomaticRideState> = AutomaticRideManager.rideState
    val isAutoSharingEnabled: StateFlow<Boolean> = AutomaticRideManager.isAutoSharingEnabled
    val isLocationServicesEnabled: StateFlow<Boolean> = AutomaticRideManager.isLocationServicesEnabled
    val autoAssignedBusId: StateFlow<String?> = AutomaticRideManager.assignedBusId
    val rideConfidence: StateFlow<Int> = AutomaticRideManager.currentConfidence

    private val _isHolidayToday = MutableStateFlow(
        com.college.bustracker.util.CollegeCalendarService.isHoliday()
    )
    val isHolidayToday: StateFlow<Boolean> = _isHolidayToday.asStateFlow()

    private val _todayHolidayName = MutableStateFlow(
        com.college.bustracker.util.CollegeCalendarService.getHolidayName()
    )
    val todayHolidayName: StateFlow<String?> = _todayHolidayName.asStateFlow()

    val operatingSchedule: StateFlow<RouteSchedule> = com.college.bustracker.util.OperatingScheduleService.operatingSchedule

    private var liveTrackingJob: Job? = null

    init {
        AutomaticRideManager.init(app.applicationContext)

        stabilizationListener = com.google.firebase.firestore.FirebaseFirestore.getInstance()
            .collection("operating_schedule")
            .document("stabilization_window")
            .addSnapshotListener { snap, _ ->
                if (snap != null && snap.exists()) {
                    val enabled = snap.getBoolean("enabled") ?: false
                    val endsAt = snap.getLong("endsAt") ?: 0L
                    val now = System.currentTimeMillis()
                    if (enabled && endsAt > now) {
                        val days = kotlin.math.max(1L, ((endsAt - now) + 86_399_999L) / 86_400_000L).toInt()
                        _stabilizationDaysLeft.value = days
                    } else {
                        _stabilizationDaysLeft.value = null
                    }
                } else {
                    _stabilizationDaysLeft.value = null
                }
            }

        noticesConfigListener = com.google.firebase.firestore.FirebaseFirestore.getInstance()
            .collection("operating_schedule")
            .document("notices_config")
            .addSnapshotListener { snap, _ ->
                _noticesIncludeDrivers.value = snap?.getBoolean("includeDriverNotifications") ?: false
            }

        // Collect calendar exceptions to keep holiday evaluation reactive
        viewModelScope.launch {
            app.calendarRepository.getCalendarExceptionsFlow().collect {
                _isHolidayToday.value = com.college.bustracker.util.CollegeCalendarService.isHoliday()
                _todayHolidayName.value = com.college.bustracker.util.CollegeCalendarService.getHolidayName()
                updateEtaCalculation(_liveLocation.value, force = true)
            }
        }

        // Collect operating schedule to recalculate ETA/direction reactively
        viewModelScope.launch {
            operatingSchedule.collect {
                updateEtaCalculation(_liveLocation.value, force = true)
            }
        }

        // Single shared cache of active fleet routes from Firestore (auto-refreshes on new annual publication)
        viewModelScope.launch {
            app.annualPublicationRepository.currentMarker
                .flatMapLatest { marker ->
                    routeRepo.getRoutesFlow(forceRefresh = marker != null)
                }
                .collect { routes ->
                    allRoutes.value = routes
                    val savedStopId = StudentPreferences.getSavedStopId(app.applicationContext)
                    updateCurrentRouteForSelectedBus(preferredStopId = savedStopId)
                    app.annualPublicationRepository.markRefreshConsumed()
                }
        }

        // Collect active fleet buses only (excluding non-student test buses unless selected)
        viewModelScope.launch {
            busRepo.getBusesFlow().collect { busList ->
                allFleetBuses.value = busList
                val activeBuses = busList.filter { it.active }
                val currentSelected = _selectedBus.value
                val studentBuses = activeBuses.filter {
                    !it.busId.startsWith("TEST-", ignoreCase = true) || it.busId.equals(currentSelected?.busId, ignoreCase = true)
                }.sortedWith(compareBy({ it.numericBusNumber }, { it.busNumber }))

                _buses.value = studentBuses
                _isLoadingBuses.value = false
                updateDriverDisplayInfo()

                val savedBusId = StudentPreferences.getSavedBusId(app.applicationContext)
                val savedStopId = StudentPreferences.getSavedStopId(app.applicationContext)
                val matchedSavedBus = if (!savedBusId.isNullOrBlank()) {
                    activeBuses.find { it.busId.equals(savedBusId, ignoreCase = true) }
                } else null

                if (currentSelected == null && activeBuses.isNotEmpty()) {
                    if (matchedSavedBus != null) {
                        selectBus(matchedSavedBus, preferredStopId = savedStopId)
                    } else {
                        selectBus(studentBuses.firstOrNull() ?: activeBuses.first())
                    }
                } else if (currentSelected != null && activeBuses.none { it.busId.equals(currentSelected.busId, ignoreCase = true) }) {
                    if (studentBuses.isNotEmpty()) {
                        selectBus(studentBuses.first())
                    } else {
                        _selectedBus.value = null
                        _currentRoute.value = null
                        _routeRoadPolyline.value = emptyList()
                        _activeDetourPolyline.value = null
                        _isOffRoute.value = false
                        _selectedStop.value = null
                        _liveLocation.value = null
                        _trackingState.value = TrackingDisplayState.INACTIVE
                        syncTopicSubscription()
                        updateDriverDisplayInfo()
                    }
                }
            }
        }

        // Collect active drivers from Firestore
        viewModelScope.launch {
            busRepo.getDriversFlow().collect { driverList ->
                _drivers.value = driverList
                updateDriverDisplayInfo()
            }
        }

        // Continuously react to bus swaps for selected bus & stop
        viewModelScope.launch {
            combine(
                swapRepo.getSwapsFlow(),
                _selectedBus,
                _selectedStop
            ) { swaps, bus, stop ->
                if (bus == null) {
                    emptyList<BusSwap>() to null
                } else {
                    val activeForBus = swaps.filter {
                        it.status == "ACTIVE" && it.originalBusId.equals(bus.busId, ignoreCase = true)
                    }
                    val matching = if (stop == null) {
                        if (activeForBus.size == 1) activeForBus.first()
                        else activeForBus.find { it.scopeType == BusSwap.SCOPE_ALL_STOPS }
                    } else {
                        activeForBus.find { it.isAffectingStop(stop.stopId) }
                    }
                    activeForBus to matching
                }
            }.collect { (activeForBus, matchingSwap) ->
                _activeSwapsForBus.value = activeForBus
                _activeSwapForStudent.value = matchingSwap
                updateDriverDisplayInfo()
                val bus = _selectedBus.value
                val targetBusId = if (matchingSwap != null && matchingSwap.replacementBusId.isNotBlank()) {
                    matchingSwap.replacementBusId
                } else {
                    bus?.busId
                }
                if (!targetBusId.isNullOrBlank()) {
                    startListeningToLiveBus(targetBusId)
                }
            }
        }

        // Collect temporary assignments for the selected bus to resolve effective driver in real time
        viewModelScope.launch {
            _selectedBus.flatMapLatest { bus ->
                if (bus == null) flowOf(null)
                else tempAssignRepo.getAssignmentsForBusFlow(bus.busId).map { list ->
                    val now = tempAssignRepo.getEstimatedServerTime()
                    list.firstOrNull { it.isActive(now) }
                }
            }.collect { activeTemp ->
                _activeTemporaryAssignment.value = activeTemp
                updateDriverDisplayInfo()
            }
        }

        // Collect per-bus active driver contact phone for the selected/swapped bus
        viewModelScope.launch {
            combine(_selectedBus, _activeSwapForStudent) { bus, swap ->
                if (bus == null) ""
                else if (swap != null && swap.status == "ACTIVE" &&
                    swap.originalBusId.equals(bus.busId, ignoreCase = true) &&
                    swap.replacementBusId.isNotBlank()
                ) swap.replacementBusId else bus.busId
            }.flatMapLatest { effectiveBusId ->
                if (effectiveBusId.isBlank()) flowOf(null)
                else busRepo.getAssignedDriverContactFlow(effectiveBusId)
            }.collect { phone ->
                _assignedDriverPhone.value = phone
                updateDriverDisplayInfo()
            }
        }

        // Ticker for stale timer and relative time formatting
        viewModelScope.launch {
            var previousState = TrackingDisplayState.INACTIVE
            var previousText = ""
            while (true) {
                val isOperating = ScheduleHelper.isWithinOperatingWindow(OperatingScheduleService.getSchedule()) && CollegeCalendarService.isWorkingDay()
                val loc = _liveLocation.value
                val serverNow = trackingRepo.getEstimatedServerTime()
                val displayState = if (!isOperating) {
                    TrackingDisplayState.INACTIVE
                } else {
                    loc.getDisplayState(serverNow, isWithinOperatingWindow = true)
                }

                if (_trackingState.value != displayState) {
                    _trackingState.value = displayState
                }

                val newText = if (!isOperating || displayState == TrackingDisplayState.INACTIVE) {
                    ""
                } else if (loc != null && loc.lastUpdated > 0L) {
                    ScheduleHelper.formatRelativeTime(loc.lastUpdated)
                } else {
                    ""
                }
                if (newText != previousText) {
                    previousText = newText
                    _lastUpdateText.value = newText
                }

                if (displayState != previousState) {
                    previousState = displayState
                    if (isOperating) {
                        updateEtaCalculation(loc, force = true)
                    } else {
                        _routeEtaResult.value = null
                        _nextStopEta.value = null
                        _upcomingStopsEta.value = emptyList()
                    }
                }

                delay(5000L)
            }
        }

        // Notify students immediately when a new active announcement or timing alert is published
        viewModelScope.launch {
            announcements.collect { list ->
                com.college.bustracker.util.AnnouncementNotificationHelper.notifyIfNew(app.applicationContext, list)
            }
        }
    }

    fun selectBus(bus: Bus, preferredStopId: String? = null) {
        android.util.Log.i(
            "BusTrackerGPS",
            "STUDENT_SELECTED_BUS: busId=${bus.busId}, timestamp=${System.currentTimeMillis()}"
        )

        // If auto sharing is enabled and selected bus changes, update assigned bus in AutomaticRideManager
        if (AutomaticRideManager.isAutoSharingEnabled.value && AutomaticRideManager.assignedBusId.value != bus.busId) {
            AutomaticRideManager.changeAssignedBus(app.applicationContext, bus.busId)
        }

        // If sharing location for a different bus, stop sharing
        if (StudentLocationAssistant.isSharing.value && StudentLocationAssistant.contributedBusId.value != bus.busId) {
            StudentLocationAssistant.stopSharing()
        }

        _selectedBus.value = bus
        _liveLocation.value = null
        _trackingState.value = TrackingDisplayState.INACTIVE
        lastCalcLat = 0.0
        lastCalcLon = 0.0
        previousPassedStopIndex = -1
        lastCalculatedSpeedMs = -1.0f
        lastNextStopEtaMinutes = null
        lastCalcTimeMs = 0L

        val targetStopId = preferredStopId ?: _selectedStop.value?.stopId ?: StudentPreferences.getSavedStopId(app.applicationContext)
        val targetStopOrder = _selectedStop.value?.order ?: StudentPreferences.getSavedStopOrder(app.applicationContext)
        StudentPreferences.saveSelection(app.applicationContext, bus.busId, targetStopId, targetStopOrder)

        updateCurrentRouteForSelectedBus(preferredStopId)

        val activeSwap = _activeSwapForStudent.value
        val targetBusId = if (activeSwap != null && activeSwap.originalBusId == bus.busId && activeSwap.replacementBusId.isNotBlank()) {
            activeSwap.replacementBusId
        } else {
            bus.busId
        }
        startListeningToLiveBus(targetBusId)
    }

    fun selectBusById(busId: String, preferredStopId: String? = null) {
        val bus = _buses.value.find { it.busId.equals(busId, ignoreCase = true) }
            ?: allFleetBuses.value.find { it.busId.equals(busId, ignoreCase = true) }
            ?: Bus(busId = busId, busNumber = busId, active = true)
        selectBus(bus, preferredStopId)
    }

    private fun updateCurrentRouteForSelectedBus(preferredStopId: String? = null) {
        val bus = _selectedBus.value ?: return
        val activeSwap = _activeSwapForStudent.value
        val effectiveBusId = if (activeSwap != null && activeSwap.originalBusId == bus.busId && activeSwap.replacementBusId.isNotBlank()) {
            activeSwap.replacementBusId
        } else {
            bus.busId
        }
        val routes = allRoutes.value
        val r = routes.find { it.active && it.routeId == bus.routeId }
        val sanitizedRoute = r?.copy(
            stops = r.stops.filter { it.active }.sortedBy { it.order }
        )
        val oldRouteId = _currentRoute.value?.routeId
        _currentRoute.value = sanitizedRoute
        fetchRouteRoadPolyline(sanitizedRoute?.stops ?: emptyList(), effectiveBusId)

        // Rebind live bus listeners if route ID changed, ensuring travel-path observer tracks the new route
        if (sanitizedRoute?.routeId != oldRouteId && effectiveBusId.isNotBlank()) {
            startListeningToLiveBus(effectiveBusId)
        }

        val currentSelected = _selectedStop.value
        val savedStopId = StudentPreferences.getSavedStopId(app.applicationContext)
        val savedStopOrder = StudentPreferences.getSavedStopOrder(app.applicationContext)
        val targetStopId = preferredStopId ?: currentSelected?.stopId ?: savedStopId
        if (sanitizedRoute?.stops?.isNotEmpty() == true) {
            val matchingStop = if (!targetStopId.isNullOrBlank()) {
                sanitizedRoute.stops.find { it.stopId.equals(targetStopId, ignoreCase = true) }
            } else null

            // Fallback 1: match by saved stop order (e.g. Stop 2) if stop ID did not match (seed vs Firestore)
            val matchingByOrder = if (matchingStop == null && savedStopOrder in 1..998) {
                sanitizedRoute.stops.find { it.order == savedStopOrder }
            } else null

            // Fallback 2: match by stop name if previously selected
            val matchingByName = if (matchingStop == null && matchingByOrder == null && currentSelected != null) {
                sanitizedRoute.stops.find { it.name.equals(currentSelected.name, ignoreCase = true) }
            } else null

            val chosenStop = matchingStop ?: matchingByOrder ?: matchingByName ?: sanitizedRoute.stops.first()
            _selectedStop.value = chosenStop

            // Persist selection ONLY when matched by fallback or when no stop was previously saved;
            // never overwrite an existing saved stop if routes/seed load before Firestore matches.
            if (matchingByOrder != null || matchingByName != null || (savedStopId.isNullOrBlank() && savedStopOrder <= 0)) {
                StudentPreferences.saveSelection(app.applicationContext, bus.busId, chosenStop.stopId, chosenStop.order)
            }
        } else {
            // When route or stops are temporarily unavailable (e.g. cold launch seed), do NOT wipe StudentPreferences!
            if (sanitizedRoute == null) {
                _selectedStop.value = null
            }
        }
        syncTopicSubscription(persistSelection = false)
        updateEtaCalculation(_liveLocation.value, force = true)
        updateDriverDisplayInfo()
    }

    private var routeRoadJob: Job? = null

    private fun fetchRouteRoadPolyline(stops: List<BusStop>, busId: String? = null) {
        routeRoadJob?.cancel()
        if (stops.isEmpty()) {
            _routeRoadPolyline.value = emptyList()
            return
        }
        val targetBusId = busId ?: _selectedBus.value?.busId ?: ""
        val targetRouteId = _currentRoute.value?.routeId ?: ""

        routeRoadJob = viewModelScope.launch {
            val mappedStopsCount = stops.count { it.hasCoordinates }
            if (mappedStopsCount >= 2) {
                // Always prefer the clean road-snapped stop baseline when >= 2 stops are mapped
                // so noisy/spiked legacy travel paths never disrupt the route line.
                val result = RoadRoutingEngine.getRouteRoadPath(stops)
                _routeRoadPolyline.value = result.points
                updateEtaCalculation(_liveLocation.value, force = true)
                return@launch
            }

            // Fallback to recorded travel path only when route stops lack >= 2 mapped coordinates
            val cachedTravelPath = if (targetBusId.isNotBlank()) {
                trackingRepo.getCachedTravelPath(targetBusId, targetRouteId)
            } else null

            if (!cachedTravelPath.isNullOrEmpty() && cachedTravelPath.size >= 5) {
                _routeRoadPolyline.value = cachedTravelPath
                updateEtaCalculation(_liveLocation.value, force = true)
                return@launch
            }

            val result = RoadRoutingEngine.getRouteRoadPath(stops)
            _routeRoadPolyline.value = result.points
            updateEtaCalculation(_liveLocation.value, force = true)
        }
    }

    private fun updateDriverDisplayInfo() {
        _driverDisplayInfo.value = DriverInfoLogic.resolveDriver(
            selectedBus = _selectedBus.value,
            activeSwap = _activeSwapForStudent.value,
            allBuses = _buses.value,
            allDrivers = _drivers.value,
            activeTemporaryAssignment = _activeTemporaryAssignment.value,
            nowMillis = tempAssignRepo.getEstimatedServerTime(),
            assignedDriverPhone = _assignedDriverPhone.value
        )
    }

    fun openAnnouncementById(announcementId: String) {
        _openAnnouncementEvent.value = announcementId
    }

    fun clearOpenAnnouncement() {
        _openAnnouncementEvent.value = null
    }

    fun selectStop(stop: BusStop) {
        _selectedStop.value = stop
        val busId = _selectedBus.value?.busId
        StudentPreferences.saveSelection(app.applicationContext, busId, stop.stopId, stop.order)
        syncTopicSubscription(persistSelection = false)
    }

    private fun syncTopicSubscription(persistSelection: Boolean = false) {
        val busId = _selectedBus.value?.busId
        val stopId = _selectedStop.value?.stopId
        val stopOrder = _selectedStop.value?.order ?: 999
        BusTopicManager.updateSubscription(app.applicationContext, busId, stopId, stopOrder, persistSelection = persistSelection)
        if (busId != lastSubscribedBusId) {
            AnnouncementTopicManager.updateBusSubscription(lastSubscribedBusId, busId)
            lastSubscribedBusId = busId
        }
    }

    private var studentSourcesJob: Job? = null
    private var travelPathJob: Job? = null

    fun startListeningToLiveBus(busId: String) {
        if (busId.isBlank()) return
        val targetRouteId = _currentRoute.value?.routeId ?: ""
        val isSameBus = currentListeningBusId == busId
        val isSameRoute = currentListeningRouteId == targetRouteId

        if (isSameBus && isSameRoute && liveTrackingJob?.isActive == true && travelPathJob?.isActive == true) {
            return
        }
        currentListeningBusId = busId
        currentListeningRouteId = targetRouteId

        if (!isSameBus || liveTrackingJob?.isActive != true) {
            liveTrackingJob?.cancel()
            liveTrackingJob = viewModelScope.launch {
                trackingRepo.getLiveLocationFlow(busId).collect { loc ->
                    val current = _liveLocation.value
                    val serverNow = trackingRepo.getEstimatedServerTime()
                    val isDriverRecovery = current?.sourceType == "STUDENT_ASSISTED" &&
                            loc.sourceType != "STUDENT_ASSISTED" &&
                            !loc.isStale(nowMillis = serverNow) &&
                            loc.trackingStatus == "ACTIVE"

                    val isNewData = current == null ||
                            current.busId != loc.busId ||
                            loc.lastUpdated >= current.lastUpdated ||
                            isDriverRecovery

                    if (isNewData) {
                        _liveLocation.value = loc
                        val isOperating = ScheduleHelper.isWithinOperatingWindow(OperatingScheduleService.getSchedule()) && CollegeCalendarService.isWorkingDay()
                        val hasFreshActiveLive = loc.trackingStatus == "ACTIVE" &&
                                !loc.isStale(nowMillis = serverNow) &&
                                loc.latitude != 0.0 &&
                                loc.longitude != 0.0
                        val isEffectivelyOperating = isOperating || hasFreshActiveLive
                        val displayState = if (!isEffectivelyOperating) {
                            TrackingDisplayState.INACTIVE
                        } else {
                            loc.getDisplayState(serverNow, isWithinOperatingWindow = true)
                        }
                        val prevDisplayState = _trackingState.value
                        _trackingState.value = displayState
                        val busObj = _selectedBus.value
                        val routeObj = _currentRoute.value
                        if (displayState == TrackingDisplayState.ACTIVE && prevDisplayState != TrackingDisplayState.ACTIVE && busObj != null) {
                            com.college.bustracker.util.LiveBusNotificationManager.unmuteLiveStrip(app.applicationContext)
                            com.college.bustracker.util.LiveBusNotificationManager.maybeNotifyBusStarted(
                                context = app.applicationContext,
                                busId = busObj.busId,
                                busNumber = busObj.busNumber,
                                routeName = routeObj?.name ?: ""
                            )
                        } else if (displayState == TrackingDisplayState.INACTIVE && prevDisplayState != TrackingDisplayState.INACTIVE) {
                            com.college.bustracker.util.LiveBusNotificationManager.cancelLiveStrip(app.applicationContext)
                        }
                        _lastUpdateText.value = if (!isEffectivelyOperating || displayState == TrackingDisplayState.INACTIVE) {
                            ""
                        } else if (loc.lastUpdated > 0L) {
                            ScheduleHelper.formatRelativeTime(loc.lastUpdated)
                        } else {
                            ""
                        }
                        if (isEffectivelyOperating) {
                            updateEtaCalculation(loc, force = false)
                        } else {
                            _routeEtaResult.value = null
                            _nextStopEta.value = null
                            _upcomingStopsEta.value = emptyList()
                        }
                        android.util.Log.i(
                            "BusTrackerGPS",
                            "LIVE_LOCATION_STATE_UPDATED: busId=${loc.busId}, lat=${loc.latitude}, lon=${loc.longitude}, lastUpdated=${loc.lastUpdated}"
                        )
                    }
                }
            }
        }

        if (!isSameBus || studentSourcesJob?.isActive != true) {
            studentSourcesJob?.cancel()
            studentSourcesJob = viewModelScope.launch {
                trackingRepo.getLocationSourcesFlow(busId).collect { sources ->
                    val isOperating = ScheduleHelper.isWithinOperatingWindow(OperatingScheduleService.getSchedule()) && CollegeCalendarService.isWorkingDay()
                    if (!isOperating) {
                        return@collect
                    }
                    val serverNow = trackingRepo.getEstimatedServerTime()
                    val activeDriverLoc = _liveLocation.value
                    val isDriverFresh = activeDriverLoc != null &&
                            !activeDriverLoc.isStale(nowMillis = serverNow) &&
                            activeDriverLoc.trackingStatus == "ACTIVE" &&
                            activeDriverLoc.sourceType != "STUDENT_ASSISTED"

                    if (!isDriverFresh && sources.isNotEmpty()) {
                        val validStudents = sources.filter { it.sourceType == "SECONDARY_STUDENT" && it.active }
                        if (validStudents.isNotEmpty()) {
                            val bus = _selectedBus.value
                            val fusion = MultiSourceLocationEngine.selectBestLocation(
                                busId = busId,
                                routeId = bus?.routeId ?: "",
                                driverId = "",
                                mode = "STUDENT_ASSISTED",
                                previousLocation = activeDriverLoc,
                                driverSource = null,
                                studentSources = validStudents,
                                now = serverNow
                            )
                            if (fusion.selectedSourceType == SelectedSourceType.STUDENT_ASSISTED) {
                                val candidate = fusion.liveLocation.copy(sourceType = "STUDENT_ASSISTED")
                                _liveLocation.value = candidate
                                _trackingState.value = TrackingDisplayState.ACTIVE
                                _lastUpdateText.value = ScheduleHelper.formatRelativeTime(candidate.lastUpdated) + " (Student GPS)"
                                updateEtaCalculation(candidate, force = false)
                                android.util.Log.i("BusTrackerGPS", "STUDENT_VIEWMODEL_FAILOVER: Using ${fusion.usedSourcesCount} student source(s) for bus $busId")
                            }
                        }
                    }
                }
            }
        }

        // Observe recorded travel path only as a fallback when route stops lack >= 2 mapped coordinates
        travelPathJob?.cancel()
        travelPathJob = viewModelScope.launch {
            trackingRepo.getTravelPathFlow(busId, targetRouteId).collect { travelPath ->
                val stops = _currentRoute.value?.stops ?: emptyList()
                val mappedStopsCount = stops.count { it.hasCoordinates }
                if (mappedStopsCount >= 2) {
                    fetchRouteRoadPolyline(stops, busId)
                } else if (travelPath.size >= 5) {
                    routeRoadJob?.cancel()
                    _routeRoadPolyline.value = travelPath
                    updateEtaCalculation(_liveLocation.value, force = true)
                } else if (stops.isNotEmpty()) {
                    fetchRouteRoadPolyline(stops, busId)
                } else {
                    _routeRoadPolyline.value = emptyList()
                }
            }
        }
    }

    private var pausedListeningBusId: String? = null
    private val _isLiveTrackingPaused = MutableStateFlow(false)
    val isLiveTrackingPaused: StateFlow<Boolean> = _isLiveTrackingPaused.asStateFlow()

    fun pauseLiveTracking() {
        val activeBusId = currentListeningBusId ?: _selectedBus.value?.busId
        if (!activeBusId.isNullOrBlank()) {
            pausedListeningBusId = activeBusId
            _isLiveTrackingPaused.value = true
            stopListeningToLiveBus()
            android.util.Log.d("BusTrackerGPS", "LIVE_TRACKING_PAUSED: Suspended RTDB listener for $activeBusId")
        }
    }

    fun resumeLiveTracking() {
        val targetBusId = pausedListeningBusId ?: _selectedBus.value?.busId
        _isLiveTrackingPaused.value = false
        pausedListeningBusId = null
        if (!targetBusId.isNullOrBlank()) {
            startListeningToLiveBus(targetBusId)
            android.util.Log.d("BusTrackerGPS", "LIVE_TRACKING_RESUMED: Resumed RTDB listener for $targetBusId")
        }
    }

    fun stopListeningToLiveBus() {
        liveTrackingJob?.cancel()
        liveTrackingJob = null
        studentSourcesJob?.cancel()
        studentSourcesJob = null
        travelPathJob?.cancel()
        travelPathJob = null
        currentListeningBusId = null
        currentListeningRouteId = null
    }

    private var lastCalculatedDirection: com.college.bustracker.util.RouteDirection? = null

    private fun updateEtaCalculation(loc: LiveLocation?, force: Boolean = false) {
        val route = _currentRoute.value
        val rawStops = route?.stops ?: emptyList()
        val serverNow = trackingRepo.getEstimatedServerTime()
        val trackingState = loc.getDisplayState(serverNow)

        if (rawStops.isEmpty()) {
            _routeEtaResult.value = RouteEtaResult(
                nextStopEta = null,
                upcomingStops = emptyList(),
                status = EtaStatus.NO_ROUTE,
                statusMessage = "ETA unavailable",
                isReliable = false
            )
            _nextStopEta.value = null
            _nextStop.value = null
            _upcomingStopsEta.value = emptyList()
            lastCalculatedSpeedMs = -1.0f
            lastNextStopEtaMinutes = null
            return
        }

        val schedule = com.college.bustracker.util.OperatingScheduleService.getSchedule()
        val currentDirection = ScheduleHelper.determineRouteDirection(schedule)
        if (lastCalculatedDirection != currentDirection) {
            lastCalculatedDirection = currentDirection
            previousPassedStopIndex = -1
        }

        val stops = if (currentDirection == com.college.bustracker.util.RouteDirection.COLLEGE_TO_STOPS) {
            rawStops.reversed()
        } else {
            rawStops
        }

        val now = System.currentTimeMillis()
        val lat = loc?.latitude ?: 0.0
        val lon = loc?.longitude ?: 0.0

        if (!force && trackingState == TrackingDisplayState.ACTIVE) {
            val distMoved = LocationThrottler.calculateDistanceMeters(lastCalcLat, lastCalcLon, lat, lon)
            val timeElapsed = now - lastCalcTimeMs
            if (distMoved < 5.0 && timeElapsed < 3000L) {
                return
            }
        }

        val plannedRoadPoints = _routeRoadPolyline.value
        var isDetour = false
        var detourRoadDistance: Double? = null

        if (trackingState == TrackingDisplayState.ACTIVE && plannedRoadPoints.isNotEmpty() && lat != 0.0 && lon != 0.0) {
            val offRoute = RoadRoutingEngine.isBusOffRoute(lat, lon, plannedRoadPoints, thresholdMeters = 95.0)
            if (offRoute) {
                isDetour = true
                _isOffRoute.value = true
                val tentativeNext = _nextStop.value ?: stops.firstOrNull()
                if (tentativeNext != null) {
                    if (detourFetchJob?.isActive != true) {
                        detourFetchJob = viewModelScope.launch {
                            val detourResult = RoadRoutingEngine.getDetourPath(lat, lon, tentativeNext)
                            if (detourResult != null) {
                                _activeDetourPolyline.value = detourResult.points
                            }
                        }
                    }
                    val directToNext = EtaEngine.calculateDistanceMeters(lat, lon, tentativeNext.latitude, tentativeNext.longitude)
                    detourRoadDistance = directToNext * 1.30 // account for road curvature on detour
                }
            } else {
                _isOffRoute.value = false
                _activeDetourPolyline.value = null
            }
        } else {
            _isOffRoute.value = false
            _activeDetourPolyline.value = null
        }

        val result = EtaEngine.computeRouteEta(
            busLat = lat,
            busLon = lon,
            busSpeedMs = loc?.speed ?: 0.0f,
            busBearing = loc?.bearing ?: 0.0f,
            trackingState = trackingState,
            stops = stops,
            previousPassedIndex = previousPassedStopIndex,
            previousSpeedMs = lastCalculatedSpeedMs,
            previousEtaMinutes = lastNextStopEtaMinutes,
            detourRoadDistanceMeters = detourRoadDistance,
            isDetourActive = isDetour,
            routeRoadPolyline = if (currentDirection == com.college.bustracker.util.RouteDirection.COLLEGE_TO_STOPS) plannedRoadPoints.reversed() else plannedRoadPoints
        )

        _routeEtaResult.value = result
        _nextStopEta.value = result.nextStopEta
        _nextStop.value = result.nextStopEta?.stop
        _upcomingStopsEta.value = result.upcomingStops

        lastCalculatedSpeedMs = loc?.speed ?: 0.0f
        val currentNextId = result.nextStopEta?.stop?.stopId
        if (currentNextId != lastNextStopId) {
            lastNextStopId = currentNextId
            lastNextStopEtaMinutes = result.nextStopEta?.etaMinutes
        } else {
            lastNextStopEtaMinutes = result.nextStopEta?.etaMinutes
        }

        lastCalcLat = lat
        lastCalcLon = lon
        lastCalcTimeMs = now

        val nextIdx = result.nextStopEta?.let { n -> stops.indexOfFirst { it.stopId == n.stop.stopId } } ?: -1
        if (nextIdx > 0) {
            previousPassedStopIndex = max(previousPassedStopIndex, nextIdx - 1)
        }

        // Update Live Transit Strip & Lock Screen Notification + 5-min Pre-Arrival Reminder
        val busObj = _selectedBus.value
        val routeObj = _currentRoute.value
        val userSelectedStop = _selectedStop.value
        if (trackingState == TrackingDisplayState.ACTIVE && busObj != null) {
            val swap = _activeSwapForStudent.value
            val effectiveBusLabel = if (swap != null && swap.replacementBusId.isNotBlank()) {
                val rep = swap.replacementBusId.trim()
                if (rep.startsWith("bus", ignoreCase = true)) rep.uppercase() else "BUS ${rep.uppercase()}"
            } else {
                busObj.busNumber.ifBlank { busObj.busId }.uppercase()
            }

            val selectedStopEta = userSelectedStop?.let { target ->
                result.upcomingStops.find { it.stop.stopId == target.stopId }
            }

            if (userSelectedStop != null && selectedStopEta != null && !userSelectedStop.stopId.isBlank()) {
                com.college.bustracker.util.LiveBusNotificationManager.maybeNotifyFiveMinArrival(
                    context = app.applicationContext,
                    busId = busObj.busId,
                    busNumber = effectiveBusLabel,
                    stopId = userSelectedStop.stopId,
                    stopName = userSelectedStop.name,
                    etaMinutes = selectedStopEta.etaMinutes,
                    isPassed = selectedStopEta.isPassed,
                    distanceFormatted = selectedStopEta.distanceFormatted
                )
            }

            val targetEta = selectedStopEta?.takeIf { !it.isPassed } ?: result.nextStopEta
            val passedCount = result.upcomingStops.count { it.isPassed }
            val userStopIdx = userSelectedStop?.let { s -> stops.indexOfFirst { it.stopId == s.stopId } } ?: -1
            val stopsAway = if (userStopIdx >= 0 && passedCount <= userStopIdx) {
                (userStopIdx - passedCount).coerceAtLeast(0)
            } else if (nextIdx >= 0) {
                (nextIdx - passedCount).coerceAtLeast(0)
            } else {
                0
            }

            val progressPercent = com.college.bustracker.util.LiveBusNotificationManager.computeRouteProgressPercent(
                passedCount = passedCount,
                totalStops = stops.size
            )
            val userStopFraction = if (stops.size > 1 && userStopIdx >= 0) {
                (userStopIdx.toFloat() / (stops.size - 1).toFloat()).coerceIn(0.15f, 0.92f)
            } else {
                0.5f
            }
            val currentStopName = result.upcomingStops.lastOrNull { it.isPassed }?.stop?.name
                ?: stops.firstOrNull()?.name
                ?: ""
            val isUserStopPassed = selectedStopEta?.isPassed == true
            com.college.bustracker.util.LiveBusNotificationManager.showOrUpdateLiveStrip(
                context = app.applicationContext,
                data = com.college.bustracker.util.LiveBusStripData(
                    busId = busObj.busId,
                    busLabel = effectiveBusLabel,
                    routeName = routeObj?.name ?: effectiveBusLabel,
                    etaMinutes = targetEta?.etaMinutes,
                    isArrived = result.status == EtaStatus.ARRIVED_FINAL_STOP,
                    nextStopName = result.nextStopEta?.stop?.name ?: userSelectedStop?.name ?: "",
                    currentStopName = currentStopName,
                    isUserStopPassed = isUserStopPassed,
                    stopsAway = stopsAway,
                    startStopName = stops.firstOrNull()?.name ?: "Start",
                    userStopName = userSelectedStop?.name,
                    endStopName = stops.lastOrNull()?.name ?: "Campus",
                    progressPercent = progressPercent,
                    lastUpdatedLabel = _lastUpdateText.value.ifBlank { "just now" },
                    distanceLabel = targetEta?.distanceFormatted ?: "",
                    userStopFraction = userStopFraction
                )
            )
            if (!com.college.bustracker.util.LiveBusNotificationManager.isLiveStripMuted(app.applicationContext, busObj.busId)) {
                com.college.bustracker.service.StudentLiveStripService.start(app.applicationContext, busObj.busId)
            }
        } else if (trackingState == TrackingDisplayState.INACTIVE) {
            com.college.bustracker.util.LiveBusNotificationManager.cancelLiveStrip(app.applicationContext)
            com.college.bustracker.service.StudentLiveStripService.stop(app.applicationContext)
        }

        android.util.Log.d(
            "EtaEngineDebug",
            "ETA DEBUG: bus=${_selectedBus.value?.busId} loc=($lat,$lon) nextStop=${result.nextStopEta?.stop?.stopId} ${result.nextStopEta?.stop?.name} stopLoc=(${result.nextStopEta?.stop?.latitude},${result.nextStopEta?.stop?.longitude}) distance=${result.nextStopEta?.distanceMeters}m speed=${(loc?.speed ?: 0f)*3.6f}km/h eta=${result.nextStopEta?.etaFormatted} direction=$currentDirection stopIdx=$nextIdx"
        )
    }

    fun startSharingLocation(context: Context) {
        val busId = _selectedBus.value?.busId ?: return
        StudentLocationAssistant.startSharing(context, busId)
    }

    fun stopSharingLocation() {
        StudentLocationAssistant.stopSharing()
        AutomaticRideManager.disableAutoSharing(app.applicationContext)
    }

    fun enableAutoSharing(busId: String) {
        val schedule = com.college.bustracker.util.OperatingScheduleService.getSchedule()
        AutomaticRideManager.enableAutoSharing(app.applicationContext, busId, schedule)
    }

    fun disableAutoSharing() {
        AutomaticRideManager.disableAutoSharing(app.applicationContext)
    }

    fun changeAutoSharingBus(busId: String) {
        val schedule = com.college.bustracker.util.OperatingScheduleService.getSchedule()
        AutomaticRideManager.changeAssignedBus(app.applicationContext, busId, schedule)
    }

    fun submitFeedback(
        feedback: com.college.bustracker.data.model.StudentFeedback,
        onComplete: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            val result = app.feedbackRepository.submitFeedback(feedback)
            if (result.isSuccess) {
                onComplete(true, null)
            } else {
                val err = result.exceptionOrNull()
                com.college.bustracker.error.AppErrorReporter.reportError(
                    context = app.applicationContext,
                    source = com.college.bustracker.error.AppErrorReport.SOURCE_UI_ERROR,
                    userRole = com.college.bustracker.error.AppErrorReport.ROLE_STUDENT,
                    screen = "StudentFeedback",
                    summary = err?.message ?: "Failed to submit feedback",
                    throwable = err,
                    busId = feedback.busId,
                    routeId = feedback.routeId
                )
                onComplete(false, com.college.bustracker.error.AppErrorReporter.sanitizeUserMessage("Unable to submit right now. This issue was reported to Admin."))
            }
        }
    }

    fun captureCurrentStopLocation(onResult: (Boolean, String?) -> Unit) {
        val fusedClient = com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(app)
        try {
            fusedClient.getCurrentLocation(
                com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                null
            ).addOnSuccessListener { loc ->
                if (loc != null && loc.latitude != 0.0 && loc.longitude != 0.0) {
                    _capturedStopLocation.value = loc
                    onResult(true, null)
                } else {
                    fusedClient.lastLocation.addOnSuccessListener { lastLoc ->
                        if (lastLoc != null && lastLoc.latitude != 0.0 && lastLoc.longitude != 0.0) {
                            _capturedStopLocation.value = lastLoc
                            onResult(true, null)
                        } else {
                            onResult(false, "Could not acquire GPS fix. Please ensure Location is ON.")
                        }
                    }.addOnFailureListener {
                        onResult(false, "Failed to get location: ${it.message}")
                    }
                }
            }.addOnFailureListener { e ->
                onResult(false, "GPS capture failed: ${e.message}")
            }
        } catch (e: SecurityException) {
            onResult(false, "Location permission not granted")
        } catch (e: Exception) {
            onResult(false, "Location error: ${e.message}")
        }
    }

    fun clearCapturedStopLocation() {
        _capturedStopLocation.value = null
    }

    fun clearStopSubmissionStatus() {
        _stopSubmissionMessage.value = null
        _stopSubmissionError.value = null
    }

    fun submitStopRequest(stopName: String) {
        val loc = _capturedStopLocation.value
        if (loc == null) {
            _stopSubmissionError.value = "No GPS fix captured"
            return
        }
        val trimmedName = stopName.trim()
        if (trimmedName.isBlank()) {
            _stopSubmissionError.value = "Please enter a stop name"
            return
        }
        val authProfile = app.authRepository.currentProfile.value
        val uid = authProfile?.uid?.takeIf { it.isNotBlank() }
            ?: com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
            ?: ""
        if (uid.isBlank()) {
            _stopSubmissionError.value = "Please sign in as a student to propose a stop"
            return
        }

        val bus = _selectedBus.value
        val route = _currentRoute.value
        val busId = bus?.busId ?: ""
        val routeId = route?.routeId ?: bus?.routeId ?: ""
        if (routeId.isBlank()) {
            _stopSubmissionError.value = "Please select a bus/route first before proposing a stop"
            return
        }

        val studentName = authProfile?.name?.takeIf { it.isNotBlank() } ?: "Student"
        val studentId = authProfile?.customId ?: ""
        val requestId = "req_${System.currentTimeMillis()}_stu_${uid.take(6)}"
        val request = com.college.bustracker.data.model.StopRequest(
            requestId = requestId,
            driverUid = uid,
            driverId = studentId,
            driverName = "Student ($studentName)",
            busId = busId,
            routeId = routeId,
            proposedStopName = trimmedName,
            latitude = loc.latitude,
            longitude = loc.longitude,
            status = com.college.bustracker.data.model.StopRequest.STATUS_PENDING,
            createdAt = System.currentTimeMillis(),
            submittedByRole = com.college.bustracker.data.model.StopRequest.ROLE_STUDENT,
            submittedByUid = uid,
            submittedByName = studentName
        )

        viewModelScope.launch {
            _isSubmittingStop.value = true
            _stopSubmissionError.value = null
            val result = stopRequestRepo.submitStopRequest(request)
            _isSubmittingStop.value = false
            if (result.isSuccess) {
                _stopSubmissionMessage.value = "Stop proposal submitted for Admin review!"
                _capturedStopLocation.value = null
            } else {
                _stopSubmissionError.value = result.exceptionOrNull()?.message ?: "Failed to submit request"
            }
        }
    }

    override fun onCleared() {
        // If automatic sharing is enabled, keep background contributor alive during confirmed rides
        if (!AutomaticRideManager.isAutoSharingEnabled.value) {
            StudentLocationAssistant.stopSharing()
        }
        stopListeningToLiveBus()
        stabilizationListener?.remove()
        stabilizationListener = null
        noticesConfigListener?.remove()
        noticesConfigListener = null
        routeRoadJob?.cancel()
        routeRoadJob = null
        super.onCleared()
    }
}
