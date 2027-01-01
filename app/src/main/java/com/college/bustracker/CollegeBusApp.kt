package com.college.bustracker

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.college.bustracker.data.repository.AuthRepository
import com.college.bustracker.data.repository.BusRepository
import com.college.bustracker.data.repository.BusSwapRepository
import com.college.bustracker.data.repository.RouteRepository
import com.college.bustracker.data.repository.TrackingRepository
import com.college.bustracker.util.NetworkMonitor
import com.college.bustracker.util.OsmConfigHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

import kotlinx.coroutines.SupervisorJob

class CollegeBusApp : Application() {

    companion object {
        const val TRACKING_CHANNEL_ID = "tracking_service_channel"
        const val ALERTS_CHANNEL_ID = "bus_alerts_channel"
        const val ANNOUNCEMENTS_CHANNEL_ID = "announcements_channel"
        const val LIVE_TRANSIT_CHANNEL_ID = "live_transit_strip_channel"

        lateinit var instance: CollegeBusApp
            private set
    }

    // Managed application-level coroutine scope
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Application-level repositories (Clean lightweight service locator)
    lateinit var authRepository: AuthRepository
    lateinit var busRepository: BusRepository
    lateinit var routeRepository: RouteRepository
    lateinit var busSwapRepository: BusSwapRepository
    lateinit var trackingRepository: TrackingRepository
    lateinit var calendarRepository: com.college.bustracker.data.repository.CalendarRepository
    lateinit var operatingScheduleRepository: com.college.bustracker.data.repository.OperatingScheduleRepository
    lateinit var stopRequestRepository: com.college.bustracker.data.repository.StopRequestRepository
    lateinit var temporaryAssignmentRepository: com.college.bustracker.data.repository.TemporaryAssignmentRepository
    lateinit var announcementRepository: com.college.bustracker.data.repository.AnnouncementRepository
    lateinit var feedbackRepository: com.college.bustracker.data.repository.FeedbackRepository
    lateinit var historyRepository: com.college.bustracker.data.repository.HistoryRepository
    lateinit var annualPublicationRepository: com.college.bustracker.data.repository.AnnualPublicationRepository
    lateinit var networkMonitor: NetworkMonitor

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Install persistent fatal crash logger
        val defaultUncaught = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                android.util.Log.e("FATAL_CRASH", "Uncaught exception on thread ${thread.name}: ${throwable.message}", throwable)
                val crashFile = java.io.File(filesDir, "last_crash.txt")
                crashFile.writeText(android.util.Log.getStackTraceString(throwable))
            } catch (ignored: Exception) {}
            defaultUncaught?.uncaughtException(thread, throwable)
        }

        // 1. Initialize OpenStreetMap Tile Configuration (User-Agent, offline caching)
        OsmConfigHelper.initialize(this)

        // Run self-healing upgrade migration and cache pruning off the main thread
        appScope.launch {
            performAppUpgradeMaintenance(this@CollegeBusApp)
            com.college.bustracker.service.LiveBusNotificationReceiver.schedulePeriodicWakeCheck(this@CollegeBusApp)
        }

        // Initialize Locale preference
        com.college.bustracker.util.LocaleHelper.init(this)

        // 2. Setup Notification Channels
        createNotificationChannels()

        // 2b. Initialize Firebase, verify environment isolation, and install App Check
        val firebaseApp = FirebaseApp.initializeApp(this) ?: FirebaseApp.getInstance()
        val actualProjectId = firebaseApp.options.projectId
        if (actualProjectId != BuildConfig.EXPECTED_FIREBASE_PROJECT_ID) {
            throw IllegalStateException(
                "Firebase environment mismatch: build flavor '${BuildConfig.FIREBASE_ENV}' " +
                    "expected '${BuildConfig.EXPECTED_FIREBASE_PROJECT_ID}' but initialized '$actualProjectId'."
            )
        }
        AppCheckProviderHelper.install(FirebaseAppCheck.getInstance())

        // 3. Initialize Repositories
        authRepository = AuthRepository(this)
        busRepository = BusRepository()
        routeRepository = RouteRepository()
        busSwapRepository = BusSwapRepository()
        trackingRepository = TrackingRepository()
        calendarRepository = com.college.bustracker.data.repository.CalendarRepository()
        operatingScheduleRepository = com.college.bustracker.data.repository.OperatingScheduleRepository()
        stopRequestRepository = com.college.bustracker.data.repository.StopRequestRepository()
        temporaryAssignmentRepository = com.college.bustracker.data.repository.TemporaryAssignmentRepository()
        announcementRepository = com.college.bustracker.data.repository.AnnouncementRepository()
        feedbackRepository = com.college.bustracker.data.repository.FeedbackRepository()
        historyRepository = com.college.bustracker.data.repository.HistoryRepository()
        annualPublicationRepository = com.college.bustracker.data.repository.AnnualPublicationRepository(
            context = this,
            database = com.google.firebase.database.FirebaseDatabase.getInstance()
        )
        annualPublicationRepository.startListening()
        networkMonitor = NetworkMonitor(this)

        // Subscribe to general announcement topics
        com.college.bustracker.util.AnnouncementTopicManager.subscribeToGeneralTopics()
        val currentProfile = authRepository.getActiveProfile()
        if (currentProfile != null) {
            com.college.bustracker.util.AnnouncementTopicManager.updateRoleSubscriptions(currentProfile.role)
        } else {
            com.college.bustracker.util.AnnouncementTopicManager.updateRoleSubscriptions(com.college.bustracker.data.model.UserRole.STUDENT)
        }

        // 4. Initialize Calendar & Operating Schedule Services and keep caches reactive
        com.college.bustracker.util.CollegeCalendarService.init(this)
        com.college.bustracker.util.OperatingScheduleService.init(this)

        appScope.launch {
            calendarRepository.getCalendarExceptionsFlow().collect { exceptions ->
                com.college.bustracker.util.CollegeCalendarService.updateCachedExceptions(exceptions, this@CollegeBusApp)

                // Authoritative calendar overrides take precedence over any temporary manual window overrides
                com.college.bustracker.service.AutoTrackingScheduler.clearWindowOverride(this@CollegeBusApp)

                val prefs = getSharedPreferences(com.college.bustracker.service.AutoTrackingScheduler.PREF_FILE, Context.MODE_PRIVATE)
                val isDriverAutoEnabled = prefs.getBoolean(com.college.bustracker.service.AutoTrackingScheduler.KEY_AUTO_ENABLED, false)
                val currentSchedule = com.college.bustracker.util.OperatingScheduleService.getSchedule()

                if (isDriverAutoEnabled) {
                    com.college.bustracker.service.AutoTrackingScheduler.scheduleAlarms(this@CollegeBusApp, currentSchedule)
                    // Check and trigger auto tracking: if today became a working day during window, turns ON;
                    // if today became a holiday during window, turns OFF.
                    com.college.bustracker.service.AutoTrackingScheduler.checkAndTriggerAutoTracking(this@CollegeBusApp)
                } else if (com.college.bustracker.service.TrackingServiceHelper.isTracking.value && com.college.bustracker.util.CollegeCalendarService.isHoliday()) {
                    // If tracking was started manually and an admin overrides today to a holiday, shut down tracking
                    android.util.Log.i("CollegeBusApp", "Calendar override changed today to HOLIDAY -> turning tracking OFF")
                    com.college.bustracker.service.TrackingServiceHelper.stopTracking(this@CollegeBusApp, "CALENDAR_HOLIDAY_OVERRIDE", "CollegeBusApp")
                }

                val ridePrefs = getSharedPreferences(com.college.bustracker.service.StudentAutoTrackingScheduler.PREFS_NAME, Context.MODE_PRIVATE)
                val isStudentAutoEnabled = ridePrefs.getBoolean("auto_ride_sharing_enabled", false)
                if (isStudentAutoEnabled) {
                    com.college.bustracker.service.StudentAutoTrackingScheduler.scheduleAlarms(this@CollegeBusApp, currentSchedule)
                }
            }
        }
        appScope.launch {
            operatingScheduleRepository.getOperatingScheduleFlow().collect { schedule ->
                com.college.bustracker.util.OperatingScheduleService.updateCachedSchedule(schedule, this@CollegeBusApp)
                // Sync active auto-tracking alarms with the authoritative schedule
                val prefs = getSharedPreferences(com.college.bustracker.service.AutoTrackingScheduler.PREF_FILE, Context.MODE_PRIVATE)
                val isDriverAutoEnabled = prefs.getBoolean(com.college.bustracker.service.AutoTrackingScheduler.KEY_AUTO_ENABLED, false)
                if (isDriverAutoEnabled) {
                    com.college.bustracker.service.AutoTrackingScheduler.saveSchedule(this@CollegeBusApp, schedule)
                    com.college.bustracker.service.AutoTrackingScheduler.scheduleAlarms(this@CollegeBusApp, schedule)
                    com.college.bustracker.service.AutoTrackingScheduler.checkAndTriggerAutoTracking(this@CollegeBusApp)
                }

                val ridePrefs = getSharedPreferences(com.college.bustracker.service.StudentAutoTrackingScheduler.PREFS_NAME, Context.MODE_PRIVATE)
                val isStudentAutoEnabled = ridePrefs.getBoolean("auto_ride_sharing_enabled", false)
                if (isStudentAutoEnabled) {
                    com.college.bustracker.service.StudentAutoTrackingScheduler.saveSchedule(this@CollegeBusApp, schedule)
                    com.college.bustracker.service.StudentAutoTrackingScheduler.scheduleAlarms(this@CollegeBusApp, schedule)
                }
            }
        }
        com.college.bustracker.util.AutomaticRideManager.init(this)

        // 5. Initialize Driver Location State Monitor for automatic GPS tracking recovery
        com.college.bustracker.util.DriverLocationStateMonitor.init(this)

        // 6. Initialize Background GPS Diagnostic System
        com.college.bustracker.diagnostics.GpsDiagnosticManager.init(this)
        com.college.bustracker.diagnostics.GpsDiagnosticManager.onProcessStarted(this)

        // 7. Register Activity Lifecycle Tracker for diagnostics
        registerDiagnosticActivityCallbacks()

        try {
            com.college.bustracker.service.AutoTrackingScheduler.checkAndTriggerAutoTracking(this)
        } catch (e: Exception) {
            android.util.Log.w("CollegeBusApp", "Safe checkAndTriggerAutoTracking skipped on app create: ${e.message}")
        }
    }

    private var activeActivityCount = 0

    private fun registerDiagnosticActivityCallbacks() {
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {}
            override fun onActivityStarted(activity: android.app.Activity) {
                activeActivityCount++
            }
            override fun onActivityResumed(activity: android.app.Activity) {
                com.college.bustracker.diagnostics.GpsDiagnosticManager.onActivityResumed(this@CollegeBusApp, activity.javaClass.simpleName)
            }
            override fun onActivityPaused(activity: android.app.Activity) {
                com.college.bustracker.diagnostics.GpsDiagnosticManager.onActivityPaused(this@CollegeBusApp, activity.javaClass.simpleName)
            }
            override fun onActivityStopped(activity: android.app.Activity) {
                activeActivityCount = (activeActivityCount - 1).coerceAtLeast(0)
                if (activeActivityCount == 0) {
                    com.college.bustracker.diagnostics.GpsDiagnosticManager.onAppMovedToBackground(this@CollegeBusApp)
                }
            }
            override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) {}
            override fun onActivityDestroyed(activity: android.app.Activity) {}
        })
    }

    private fun performAppUpgradeMaintenance(context: Context) {
        try {
            val prefs = context.getSharedPreferences("app_version_migration", Context.MODE_PRIVATE)
            val lastVersion = prefs.getLong("last_installed_version_code", 0L)
            val packageInfo = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageInfo(context.packageName, 0)
                }
            } catch (e: Exception) { null }

            val currentVersion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo?.longVersionCode ?: 0L
            } else {
                @Suppress("DEPRECATION")
                packageInfo?.versionCode?.toLong() ?: 0L
            }

            if (currentVersion > lastVersion) {
                android.util.Log.i("CollegeBusApp", "App update detected: old=$lastVersion -> new=$currentVersion. Performing cache maintenance.")

                // 1. Delete downloaded update APKs so repeated updates never bloat app storage
                try {
                    val updatesDir = java.io.File(context.cacheDir, "updates")
                    if (updatesDir.exists()) {
                        updatesDir.deleteRecursively()
                    }
                } catch (ignored: Exception) {}

                // 2. Clear obsolete route road polyline disk cache that could hold outdated geometries
                try {
                    val roadRoutesDir = java.io.File(context.cacheDir, "road_routes")
                    if (roadRoutesDir.exists()) {
                        roadRoutesDir.deleteRecursively()
                    }
                } catch (ignored: Exception) {}

                // 3. Clear stale cache metadata to force fresh Firestore sync for fleet and routes
                try {
                    val cachePrefs = context.getSharedPreferences("firestore_cache_metadata", Context.MODE_PRIVATE)
                    cachePrefs.edit().clear().apply()
                } catch (ignored: Exception) {}

                prefs.edit().putLong("last_installed_version_code", currentVersion).apply()
                pruneStorageCaches(context)
            } else {
                // 4. Throttle routine cache pruning to at most once per 24 hours
                val lastPruned = prefs.getLong("last_cache_prune_ms", 0L)
                if (System.currentTimeMillis() - lastPruned > 24L * 60 * 60 * 1000) {
                    pruneStorageCaches(context)
                    prefs.edit().putLong("last_cache_prune_ms", System.currentTimeMillis()).apply()
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("CollegeBusApp", "Upgrade maintenance check skipped: ${e.message}")
        }
    }

    private fun pruneStorageCaches(context: Context) {
        try {
            val sevenDaysAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
            val exportsDir = java.io.File(context.filesDir, "gps_diagnostics/exports")
            if (exportsDir.exists() && exportsDir.isDirectory) {
                exportsDir.listFiles()?.forEach { file ->
                    if (file.lastModified() < sevenDaysAgo) {
                        file.deleteRecursively()
                    }
                }
            }
            val osmdroidTiles = java.io.File(context.cacheDir, "osmdroid/tiles")
            if (osmdroidTiles.exists() && osmdroidTiles.isDirectory) {
                val files = osmdroidTiles.walkTopDown().filter { it.isFile }.toList()
                var totalBytes = files.sumOf { it.length() }
                val maxBytes = 60L * 1024 * 1024
                if (totalBytes > maxBytes) {
                    files.sortedBy { it.lastModified() }.forEach { file ->
                        if (totalBytes <= maxBytes) return@forEach
                        val len = file.length()
                        if (file.delete()) totalBytes -= len
                    }
                }
            }
        } catch (ignored: Exception) {}
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // Tracking service channel (low importance so it doesn't beep continuously)
            val trackingChannel = NotificationChannel(
                TRACKING_CHANNEL_ID,
                getString(R.string.channel_tracking_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_tracking_desc)
                setShowBadge(false)
            }

            // High-priority alerts channel for bus swap notifications
            val alertsChannel = NotificationChannel(
                ALERTS_CHANNEL_ID,
                getString(R.string.channel_alerts_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.channel_alerts_desc)
                enableVibration(true)
            }

            // High-priority channel for campus announcements & timing changes
            val announcementsChannel = NotificationChannel(
                ANNOUNCEMENTS_CHANNEL_ID,
                getString(R.string.channel_announcements_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.channel_announcements_desc)
                enableVibration(true)
            }

            // Ongoing live bus strip & lock screen card (silent updates, visible on lock screen)
            val liveTransitChannel = NotificationChannel(
                LIVE_TRANSIT_CHANNEL_ID,
                getString(R.string.channel_live_transit_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.channel_live_transit_desc)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            notificationManager.createNotificationChannel(trackingChannel)
            notificationManager.createNotificationChannel(alertsChannel)
            notificationManager.createNotificationChannel(announcementsChannel)
            notificationManager.createNotificationChannel(liveTransitChannel)
        }
    }
}
