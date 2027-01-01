package com.college.bustracker.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import com.college.bustracker.CollegeBusApp
import com.college.bustracker.data.model.Bus
import com.college.bustracker.data.model.LiveLocation
import com.college.bustracker.data.model.Route
import com.college.bustracker.data.model.TrackingDisplayState
import com.college.bustracker.data.repository.StudentPreferences
import com.college.bustracker.util.CollegeCalendarService
import com.college.bustracker.util.EtaEngine
import com.college.bustracker.util.EtaStatus
import com.college.bustracker.util.LiveBusNotificationManager
import com.college.bustracker.util.LiveBusStripData
import com.college.bustracker.util.OperatingScheduleService
import com.college.bustracker.util.RoadRoutingEngine
import com.college.bustracker.util.ScheduleHelper
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight background foreground service that keeps the student's live notification strip
 * and 5-minute arrival reminder updating in real time even when the app is minimized or locked.
 */
class StudentLiveStripService : Service() {

    companion object {
        private const val TAG = "StudentLiveStripSvc"
        private const val ACTION_START = "com.college.bustracker.ACTION_START_LIVE_STRIP"
        private const val ACTION_STOP = "com.college.bustracker.ACTION_STOP_LIVE_STRIP"
        private const val EXTRA_BUS_ID = "extra_bus_id"

        @Volatile
        private var currentActiveBusId: String? = null

        fun start(context: Context, busId: String) {
            if (busId.isBlank()) return
            if (!LiveBusNotificationManager.hasNotificationPermission(context)) return
            if (currentActiveBusId.equals(busId, ignoreCase = true)) return

            val intent = Intent(context, StudentLiveStripService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_BUS_ID, busId)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start StudentLiveStripService: ${e.message}")
            }
        }

        fun stop(context: Context) {
            currentActiveBusId = null
            try {
                context.stopService(Intent(context, StudentLiveStripService::class.java))
            } catch (e: Exception) {
                Log.w(TAG, "Unable to stop StudentLiveStripService: ${e.message}")
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var trackingJob: Job? = null
    private var tickerJob: Job? = null
    private var lastBusId: String = ""
    private var lastLoc: LiveLocation? = null
    private var lastStripData: LiveBusStripData? = null
    private var lastPassedIndex: Int = -1
    private var lastSpeedMs: Float = -1.0f
    private var lastEtaMins: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val rawBusId = intent?.getStringExtra(EXTRA_BUS_ID)?.takeIf { it.isNotBlank() }
            ?: StudentPreferences.getSavedBusId(applicationContext)
            ?: ""

        // Always satisfy Android's startForegroundService() -> startForeground() contract immediately
        // before any early-return or stopSelf(), preventing ForegroundServiceDidNotStartInTimeException.
        val safeBusId = rawBusId.ifBlank { "BUS" }
        val busPill = if (safeBusId.startsWith("bus", ignoreCase = true)) safeBusId.uppercase() else "BUS ${safeBusId.uppercase()}"
        val initialData = lastStripData ?: LiveBusStripData(
            busId = safeBusId,
            busLabel = busPill,
            routeName = busPill,
            etaMinutes = null,
            nextStopName = "",
            stopsAway = 0,
            startStopName = "Start",
            userStopName = null,
            endStopName = "Campus",
            progressPercent = 12,
            lastUpdatedLabel = "just now",
            distanceLabel = ""
        )
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        androidx.core.app.ServiceCompat.startForeground(
            this,
            LiveBusNotificationManager.LIVE_STRIP_NOTIFICATION_ID,
            LiveBusNotificationManager.buildLiveStripNotification(applicationContext, initialData),
            fgType
        )

        if (intent?.action == ACTION_STOP ||
            rawBusId.isBlank() ||
            !LiveBusNotificationManager.hasNotificationPermission(applicationContext) ||
            LiveBusNotificationManager.isLiveStripMuted(applicationContext, rawBusId)
        ) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        if (!rawBusId.equals(lastBusId, ignoreCase = true) || trackingJob?.isActive != true) {
            lastBusId = rawBusId
            currentActiveBusId = rawBusId
            startObservingBus(rawBusId)
        }

        return START_NOT_STICKY
    }

    private fun startObservingBus(busId: String) {
        trackingJob?.cancel()
        tickerJob?.cancel()

        val app = application as? CollegeBusApp ?: run {
            stopSelfCleanly()
            return
        }

        trackingJob = serviceScope.launch {
            var resolvedBus: Bus? = null
            var resolvedRoute: Route? = null
            var roadPolyline: List<LatLng> = emptyList()

            try {
                val buses = app.busRepository.getBusesFlow().first()
                resolvedBus = buses.find { it.busId.equals(busId, ignoreCase = true) }
                val routeId = resolvedBus?.routeId
                if (!routeId.isNullOrBlank()) {
                    val routes = app.routeRepository.getRoutesFlow().first()
                    resolvedRoute = routes.find { it.routeId == routeId }
                    val stops = resolvedRoute?.stops ?: emptyList()
                    if (stops.count { it.hasCoordinates } >= 2) {
                        roadPolyline = RoadRoutingEngine.getRouteRoadPath(stops).points
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Initial route resolve failed: ${e.message}")
            }

            val serviceStartMs = System.currentTimeMillis()
            var hasSeenActiveEmission = false

            app.trackingRepository.getLiveLocationFlow(busId).collect { loc ->
                if (loc == null) return@collect
                lastLoc = loc

                val isOperating = ScheduleHelper.isWithinOperatingWindow(OperatingScheduleService.getSchedule()) &&
                    CollegeCalendarService.isWorkingDay()
                val serverNow = app.trackingRepository.getEstimatedServerTime()
                val isFresh = !loc.isStale(nowMillis = serverNow)
                val hasFreshActiveLive = loc.trackingStatus == "ACTIVE" &&
                    isFresh &&
                    loc.latitude != 0.0 &&
                    loc.longitude != 0.0
                val pastStartupGrace = (System.currentTimeMillis() - serviceStartMs) > 20_000L
                if (!isOperating && !hasFreshActiveLive && (hasSeenActiveEmission || pastStartupGrace)) {
                    stopSelfCleanly()
                    return@collect
                }

                val displayState = when {
                    hasFreshActiveLive -> TrackingDisplayState.ACTIVE
                    loc.trackingStatus == "ACTIVE" && !isFresh -> TrackingDisplayState.STALE
                    else -> TrackingDisplayState.INACTIVE
                }

                if (displayState == TrackingDisplayState.ACTIVE) {
                    hasSeenActiveEmission = true
                }

                if (displayState == TrackingDisplayState.INACTIVE) {
                    if (hasSeenActiveEmission || pastStartupGrace) {
                        stopSelfCleanly()
                    }
                    return@collect
                }

                val stops = resolvedRoute?.stops ?: emptyList()
                val savedStopId = StudentPreferences.getSavedStopId(applicationContext)
                val savedStopOrder = StudentPreferences.getSavedStopOrder(applicationContext)
                val userSelectedStop = when {
                    !savedStopId.isNullOrBlank() -> stops.find { it.stopId == savedStopId }
                    savedStopOrder > 0 -> stops.find { it.order == savedStopOrder }
                    else -> null
                }

                val etaResult = EtaEngine.computeRouteEta(
                    busLat = loc.latitude,
                    busLon = loc.longitude,
                    busSpeedMs = loc.speed,
                    busBearing = loc.bearing,
                    trackingState = displayState,
                    stops = stops,
                    previousPassedIndex = lastPassedIndex,
                    previousSpeedMs = lastSpeedMs,
                    previousEtaMinutes = lastEtaMins,
                    routeRoadPolyline = roadPolyline
                )

                val nextIdx = etaResult.nextStopEta?.let { next ->
                    stops.indexOfFirst { it.stopId == next.stop.stopId }
                } ?: -1
                if (nextIdx > 0) {
                    lastPassedIndex = (nextIdx - 1).coerceAtLeast(lastPassedIndex)
                }
                lastSpeedMs = loc.speed
                lastEtaMins = etaResult.nextStopEta?.etaMinutes

                val busLabel = (resolvedBus?.busNumber ?: busId).let {
                    if (it.startsWith("bus", ignoreCase = true)) it.uppercase() else "BUS ${it.uppercase()}"
                }

                val selectedStopEta = userSelectedStop?.let { target ->
                    etaResult.upcomingStops.find { it.stop.stopId == target.stopId }
                }

                if (userSelectedStop != null && selectedStopEta != null) {
                    LiveBusNotificationManager.maybeNotifyFiveMinArrival(
                        context = applicationContext,
                        busId = busId,
                        busNumber = busLabel,
                        stopId = userSelectedStop.stopId,
                        stopName = userSelectedStop.name,
                        etaMinutes = selectedStopEta.etaMinutes,
                        isPassed = selectedStopEta.isPassed,
                        distanceFormatted = selectedStopEta.distanceFormatted
                    )
                }

                val targetEta = selectedStopEta?.takeIf { !it.isPassed } ?: etaResult.nextStopEta
                val passedCount = etaResult.upcomingStops.count { it.isPassed }
                val userStopIdx = userSelectedStop?.let { s -> stops.indexOfFirst { it.stopId == s.stopId } } ?: -1
                val stopsAway = if (userStopIdx >= 0 && passedCount <= userStopIdx) {
                    (userStopIdx - passedCount).coerceAtLeast(0)
                } else if (nextIdx >= 0) {
                    (nextIdx - passedCount).coerceAtLeast(0)
                } else {
                    0
                }
                val userStopFraction = if (stops.size > 1 && userStopIdx >= 0) {
                    (userStopIdx.toFloat() / (stops.size - 1).toFloat()).coerceIn(0.15f, 0.92f)
                } else {
                    0.5f
                }

                val currentStopName = etaResult.upcomingStops.lastOrNull { it.isPassed }?.stop?.name
                    ?: stops.firstOrNull()?.name
                    ?: ""
                val isUserStopPassed = selectedStopEta?.isPassed == true
                val updatedText = if (loc.lastUpdated > 0L) ScheduleHelper.formatRelativeTime(loc.lastUpdated) else "just now"
                val stripData = LiveBusStripData(
                    busId = busId,
                    busLabel = busLabel,
                    routeName = resolvedRoute?.name ?: busLabel,
                    etaMinutes = targetEta?.etaMinutes,
                    isArrived = etaResult.status == EtaStatus.ARRIVED_FINAL_STOP,
                    nextStopName = etaResult.nextStopEta?.stop?.name ?: userSelectedStop?.name ?: "",
                    currentStopName = currentStopName,
                    isUserStopPassed = isUserStopPassed,
                    stopsAway = stopsAway,
                    startStopName = stops.firstOrNull()?.name ?: "Start",
                    userStopName = userSelectedStop?.name,
                    endStopName = stops.lastOrNull()?.name ?: "Campus",
                    progressPercent = LiveBusNotificationManager.computeRouteProgressPercent(passedCount, stops.size),
                    lastUpdatedLabel = updatedText,
                    distanceLabel = targetEta?.distanceFormatted ?: "",
                    userStopFraction = userStopFraction
                )
                lastStripData = stripData
                LiveBusNotificationManager.showOrUpdateLiveStrip(applicationContext, stripData)
            }
        }

        // Refresh relative "Last updated X ago" label every 30s while active
        tickerJob = serviceScope.launch {
            while (isActive) {
                delay(30_000L)
                val loc = lastLoc ?: continue
                val prev = lastStripData ?: continue
                if (loc.lastUpdated > 0L) {
                    val refreshed = prev.copy(lastUpdatedLabel = ScheduleHelper.formatRelativeTime(loc.lastUpdated))
                    lastStripData = refreshed
                    LiveBusNotificationManager.showOrUpdateLiveStrip(applicationContext, refreshed)
                }
            }
        }
    }

    private fun stopSelfCleanly() {
        currentActiveBusId = null
        trackingJob?.cancel()
        tickerJob?.cancel()
        LiveBusNotificationManager.cancelLiveStrip(applicationContext)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        currentActiveBusId = null
        trackingJob?.cancel()
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
