package com.college.bustracker.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.college.bustracker.data.repository.StudentPreferences
import com.college.bustracker.service.PushNotificationService
import com.college.bustracker.ui.navigation.AppNavHost
import com.college.bustracker.ui.student.StudentViewModel
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import com.college.bustracker.ui.theme.CollegeBusTrackerTheme
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.ui.theme.FleetXThemeController

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: android.content.Context) {
        val lang = com.college.bustracker.util.LocaleHelper.getSavedLanguage(newBase)
        val context = com.college.bustracker.util.LocaleHelper.applyLocale(newBase, lang)
        super.attachBaseContext(context)
    }

    private val studentViewModel: StudentViewModel by viewModels()

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // Fine / Coarse location and notification permissions handled
        try {
            com.college.bustracker.service.AutoTrackingScheduler.checkAndTriggerAutoTracking(this)
        } catch (ignored: Exception) {}
    }

    override fun onResume() {
        super.onResume()
        try {
            com.college.bustracker.service.AutoTrackingScheduler.checkAndTriggerAutoTracking(this)
        } catch (ignored: Exception) {}
        triggerAutoUpdateCheck()
    }

    private var startupUpdateInfo by androidx.compose.runtime.mutableStateOf<com.college.bustracker.update.model.AppReleaseInfo?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        handleNotificationIntent(intent)

        // Request runtime permissions for location and notifications
        requestRequiredPermissions()

        // Non-blocking update check on application start & periodic auto-detection
        triggerAutoUpdateCheck()
        lifecycleScope.launch {
            while (true) {
                kotlinx.coroutines.delay(15 * 60 * 1000L) // Auto-check every 15 minutes
                triggerAutoUpdateCheck()
            }
        }

        com.college.bustracker.util.LocaleHelper.init(this)
        FleetXThemeController.init(this)

        setContent {
            val currentLang by com.college.bustracker.util.LocaleHelper.currentLanguage.collectAsState()
            val darkOverride by FleetXThemeController.darkOverride.collectAsState()
            val isLiquidGlass by FleetXThemeController.liquidGlassEnabled.collectAsState()
            val isDarkTheme = darkOverride ?: isSystemInDarkTheme()
            val localizedContext = androidx.compose.runtime.remember(currentLang) {
                com.college.bustracker.util.LocaleHelper.applyLocale(this@MainActivity, currentLang)
                com.college.bustracker.util.LocaleHelper.applyLocale(applicationContext, currentLang)
                com.college.bustracker.util.LocaleHelper.getLocalizedContext(this@MainActivity, currentLang)
            }
            val localizedConfiguration = androidx.compose.runtime.remember(currentLang) {
                android.content.res.Configuration(localizedContext.resources.configuration)
            }

            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalContext provides localizedContext,
                androidx.compose.ui.platform.LocalConfiguration provides localizedConfiguration,
                androidx.activity.compose.LocalActivityResultRegistryOwner provides this@MainActivity
            ) {
                CollegeBusTrackerTheme(darkTheme = isDarkTheme, liquidGlassEnabled = isLiquidGlass) {
                    val palette = FleetXTheme.colors
                    SideEffect {
                        window.statusBarColor = palette.surface.toArgb()
                        window.navigationBarColor = palette.surface.toArgb()
                        val controller = WindowCompat.getInsetsController(window, window.decorView)
                        controller.isAppearanceLightStatusBars = !isDarkTheme
                        controller.isAppearanceLightNavigationBars = !isDarkTheme
                    }
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = palette.surface
                    ) {
                        AppNavHost(studentViewModel = studentViewModel)

                        var previousCrashLog by androidx.compose.runtime.remember {
                            val crashFile = java.io.File(filesDir, "last_crash.txt")
                            val text = if (crashFile.exists()) {
                                val content = crashFile.readText()
                                crashFile.delete()
                                content
                            } else null
                            androidx.compose.runtime.mutableStateOf(text)
                        }

                        androidx.compose.runtime.LaunchedEffect(Unit) {
                            com.college.bustracker.error.AppErrorReporter.flushPendingReports(this@MainActivity)
                        }

                        androidx.compose.runtime.LaunchedEffect(previousCrashLog) {
                            previousCrashLog?.let { crashText ->
                                val firstLine = crashText.lineSequence().firstOrNull { it.isNotBlank() } ?: "App crash"
                                com.college.bustracker.error.AppErrorReporter.reportError(
                                    context = this@MainActivity,
                                    source = com.college.bustracker.error.AppErrorReport.SOURCE_CRASH,
                                    userRole = com.college.bustracker.error.AppErrorReport.ROLE_UNKNOWN,
                                    screen = "AppStartup",
                                    summary = firstLine,
                                    rawStackTrace = crashText,
                                    isAutoReported = true
                                )
                            }
                        }

                        previousCrashLog?.let {
                            androidx.compose.material3.AlertDialog(
                                onDismissRequest = { previousCrashLog = null },
                                icon = {
                                    androidx.compose.material3.Icon(
                                        androidx.compose.material.icons.Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = com.college.bustracker.ui.theme.StatusDangerRed
                                    )
                                },
                                title = { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(com.college.bustracker.R.string.crash_queued_title)) },
                                text = {
                                    androidx.compose.material3.Text(
                                        androidx.compose.ui.res.stringResource(com.college.bustracker.R.string.crash_queued_body),
                                        fontSize = 13.sp
                                    )
                                },
                                confirmButton = {
                                    androidx.compose.material3.Button(onClick = { previousCrashLog = null }) {
                                        androidx.compose.material3.Text("OK")
                                    }
                                }
                            )
                        }

                        val updateManager = com.college.bustracker.update.AppUpdateManager.instance
                        val requestedUpdate by updateManager.requestShowUpdateDialog.collectAsState()
                        val activeDialogRelease = startupUpdateInfo ?: requestedUpdate
                        activeDialogRelease?.let { release ->
                            com.college.bustracker.update.ui.UpdateDialog(
                                releaseInfo = release,
                                installedVersionName = updateManager.getInstalledVersionName(this@MainActivity),
                                installedVersionCode = updateManager.getInstalledVersionCode(this@MainActivity),
                                onDismiss = {
                                    startupUpdateInfo = null
                                    updateManager.dismissPrompt()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun triggerAutoUpdateCheck() {
        lifecycleScope.launch {
            try {
                val updateManager = com.college.bustracker.update.AppUpdateManager.instance
                val result = updateManager.checkForUpdates(
                    this@MainActivity,
                    isManual = false
                )
                if (result is com.college.bustracker.update.model.UpdateCheckResult.UpdateAvailable) {
                    if (!updateManager.isVersionDismissed(
                            this@MainActivity,
                            result.releaseInfo.versionCode
                        )
                    ) {
                        startupUpdateInfo = result.releaseInfo
                    }
                }
            } catch (ignored: Exception) {}
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        val busId = intent.getStringExtra(PushNotificationService.EXTRA_BUS_ID)
        val stopId = intent.getStringExtra(PushNotificationService.EXTRA_STOP_ID)
        if (!busId.isNullOrBlank()) {
            StudentPreferences.saveSelection(this, busId, stopId)
            studentViewModel.selectBusById(busId, stopId)
        }

        val targetRoute = intent.getStringExtra(PushNotificationService.EXTRA_ROUTE)
        if (targetRoute == "student_map") {
            studentViewModel.requestNavigateToRoute("student_map")
        }

        val announcementId = intent.getStringExtra(PushNotificationService.EXTRA_ANNOUNCEMENT_ID)
            ?: intent.getStringExtra("EXTRA_ANNOUNCEMENT_ID")
            ?: intent.getStringExtra("announcementId")
        if (!announcementId.isNullOrBlank()) {
            studentViewModel.openAnnouncementById(announcementId)
            com.college.bustracker.data.repository.AnnouncementPreferences.markAsRead(this, announcementId)
        }
        if (com.college.bustracker.BuildConfig.DEBUG && intent.hasExtra("EXTRA_MORNING_START")) {
            val current = com.college.bustracker.util.OperatingScheduleService.getSchedule()
            val morningStart = intent.getStringExtra("EXTRA_MORNING_START") ?: current.morning.startTime
            val morningEnd = intent.getStringExtra("EXTRA_MORNING_END") ?: current.morning.endTime
            val eveningStart = intent.getStringExtra("EXTRA_EVENING_START") ?: current.evening.startTime
            val eveningEnd = intent.getStringExtra("EXTRA_EVENING_END") ?: current.evening.endTime
            val newSchedule = com.college.bustracker.data.model.RouteSchedule(
                morning = com.college.bustracker.data.model.ScheduleWindow(morningStart, morningEnd, true),
                evening = com.college.bustracker.data.model.ScheduleWindow(eveningStart, eveningEnd, true)
            )
            com.college.bustracker.service.AutoTrackingScheduler.saveSchedule(this, newSchedule)
            com.college.bustracker.service.AutoTrackingScheduler.scheduleAlarms(this, newSchedule)
            com.college.bustracker.service.AutoTrackingScheduler.checkAndTriggerAutoTracking(this)
        }
    }

    private fun requestRequiredPermissions() {
        val permissionsToRequest = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missingPermissions = permissionsToRequest.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missingPermissions.isNotEmpty()) {
            requestPermissionsLauncher.launch(missingPermissions.toTypedArray())
        }
    }
}
