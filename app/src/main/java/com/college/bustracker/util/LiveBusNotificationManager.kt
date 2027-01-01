package com.college.bustracker.util

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ConfigurationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.college.bustracker.CollegeBusApp
import com.college.bustracker.R
import com.college.bustracker.service.LiveBusNotificationReceiver
import com.college.bustracker.service.PushNotificationService
import com.college.bustracker.service.StudentLiveStripService
import com.college.bustracker.ui.MainActivity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class LiveBusStripData(
    val busId: String,
    val busLabel: String,
    val routeName: String,
    val etaMinutes: Int?,
    val isArrived: Boolean = false,
    val nextStopName: String,
    val currentStopName: String = "",
    val isUserStopPassed: Boolean = false,
    val stopsAway: Int,
    val startStopName: String,
    val userStopName: String?,
    val endStopName: String,
    val progressPercent: Int,
    val lastUpdatedLabel: String,
    val distanceLabel: String,
    val userStopFraction: Float = 0.5f,
    val statusHeadlineOverride: String? = null
)

object LiveBusNotificationManager {

    private const val TAG = "LiveBusNotifManager"
    private const val PREFS_NAME = "fleetx_live_bus_notif_prefs"
    private const val KEY_LAST_STARTED_TRIP = "last_started_trip_key"
    private const val KEY_LAST_FIVE_MIN_REMINDER = "last_five_min_key"
    private const val KEY_MUTED_TRIP_KEY = "muted_trip_key"

    const val LIVE_STRIP_NOTIFICATION_ID = 41001
    const val BUS_STARTED_ALERT_ID_BASE = 42000
    const val FIVE_MIN_ALERT_ID_BASE = 43000

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildTripKey(busId: String, dateIso: String): String {
        return "${busId.trim().uppercase(Locale.US)}_$dateIso"
    }

    fun buildFiveMinKey(busId: String, stopId: String, dateIso: String, period: String = ""): String {
        val cleanPeriod = period.trim().uppercase(Locale.US)
        return if (cleanPeriod.isBlank()) {
            "${busId.trim().uppercase(Locale.US)}_${stopId.trim()}_$dateIso"
        } else {
            "${busId.trim().uppercase(Locale.US)}_${stopId.trim()}_${dateIso}_$cleanPeriod"
        }
    }

    fun shouldTriggerFiveMinReminder(
        etaMinutes: Int?,
        isPassed: Boolean,
        currentKey: String,
        lastTriggeredKey: String?
    ): Boolean {
        if (isPassed || etaMinutes == null) return false
        if (etaMinutes !in 1..5) return false
        return currentKey != lastTriggeredKey
    }

    fun shouldShowLiveStrip(
        tripKey: String,
        mutedTripKey: String?
    ): Boolean {
        return tripKey != mutedTripKey
    }

    fun computeRouteProgressPercent(passedCount: Int, totalStops: Int): Int {
        if (totalStops <= 1) return 15
        val ratio = passedCount.toFloat() / (totalStops - 1).toFloat()
        return (ratio * 100f).toInt().coerceIn(8, 100)
    }

    fun formatArrivalClockTime(etaMinutes: Int?, nowMillis: Long = System.currentTimeMillis()): String {
        if (etaMinutes == null || etaMinutes < 0) return ""
        val arrivalMillis = nowMillis + etaMinutes * 60_000L
        val formatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())
        return Instant.ofEpochMilli(arrivalMillis)
            .atZone(ZoneId.systemDefault())
            .format(formatter)
    }

    fun onBusStartedPushReceived(
        context: Context,
        busId: String,
        busNumber: String,
        routeName: String,
        title: String,
        body: String
    ) {
        if (!hasNotificationPermission(context)) return
        val effectiveBusId = busId.ifBlank { busNumber }.trim()
        if (effectiveBusId.isBlank()) return
        val todayIso = KolkataTimeFormatter.getTodayIso()
        val tripKey = buildTripKey(effectiveBusId, todayIso)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LAST_STARTED_TRIP, tripKey)
            .remove(KEY_MUTED_TRIP_KEY)
            .apply()

        if (shouldShowLiveStrip(tripKey, prefs.getString(KEY_MUTED_TRIP_KEY, null))) {
            val label = formatBusPill(busNumber.ifBlank { effectiveBusId })
            showOrUpdateLiveStrip(
                context = context,
                data = LiveBusStripData(
                    busId = effectiveBusId,
                    busLabel = label,
                    routeName = routeName.ifBlank { label },
                    etaMinutes = null,
                    nextStopName = "",
                    stopsAway = 0,
                    startStopName = "",
                    userStopName = null,
                    endStopName = "",
                    progressPercent = 12,
                    lastUpdatedLabel = "just now",
                    distanceLabel = "",
                    statusHeadlineOverride = title.ifBlank { body }.takeIf { it.isNotBlank() }
                ),
                onlyAlertOnce = false
            )
            StudentLiveStripService.start(context, effectiveBusId)
        }
    }

    fun maybeNotifyBusStarted(
        context: Context,
        busId: String,
        busNumber: String,
        routeName: String
    ) {
        if (!hasNotificationPermission(context) || busId.isBlank()) return
        val todayIso = KolkataTimeFormatter.getTodayIso()
        val tripKey = buildTripKey(busId, todayIso)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_STARTED_TRIP, null) == tripKey) return

        prefs.edit().putString(KEY_LAST_STARTED_TRIP, tripKey).apply()
        if (shouldShowLiveStrip(tripKey, prefs.getString(KEY_MUTED_TRIP_KEY, null))) {
            val busLabel = formatBusPill(busNumber.ifBlank { busId })
            showOrUpdateLiveStrip(
                context = context,
                data = LiveBusStripData(
                    busId = busId,
                    busLabel = busLabel,
                    routeName = routeName.ifBlank { busLabel },
                    etaMinutes = null,
                    nextStopName = "",
                    stopsAway = 0,
                    startStopName = "",
                    userStopName = null,
                    endStopName = "",
                    progressPercent = 12,
                    lastUpdatedLabel = "just now",
                    distanceLabel = ""
                ),
                onlyAlertOnce = false
            )
            StudentLiveStripService.start(context, busId)
        }
    }

    fun maybeNotifyFiveMinArrival(
        context: Context,
        busId: String,
        busNumber: String,
        stopId: String,
        stopName: String,
        etaMinutes: Int?,
        isPassed: Boolean,
        distanceFormatted: String
    ) {
        if (!hasNotificationPermission(context) || busId.isBlank() || stopId.isBlank()) return
        val todayIso = KolkataTimeFormatter.getTodayIso()
        val period = if (java.time.ZonedDateTime.now(ZoneId.of("Asia/Kolkata")).hour < 12) "AM" else "PM"
        val key = buildFiveMinKey(busId, stopId, todayIso, period)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastKey = prefs.getString(KEY_LAST_FIVE_MIN_REMINDER, null)
        if (!shouldTriggerFiveMinReminder(etaMinutes, isPassed, key, lastKey)) return

        prefs.edit().putString(KEY_LAST_FIVE_MIN_REMINDER, key).apply()

        val localizedCtx = LocaleHelper.getLocalizedContext(context, LocaleHelper.getSavedLanguage(context))
        val busLabel = formatBusPill(busNumber.ifBlank { busId })
        val mins = (etaMinutes ?: 5).coerceAtLeast(1)
        val title = localizedCtx.getString(R.string.notif_five_min_title, busLabel, mins)
        val distPart = distanceFormatted.ifBlank { "~${mins} min" }
        val body = localizedCtx.getString(R.string.notif_five_min_body, stopName, distPart)

        val notifId = FIVE_MIN_ALERT_ID_BASE + Math.floorMod(busId.hashCode(), 1000)
        val pendingIntent = createOpenMapPendingIntent(context, busId, requestCode = notifId)
        val notification = NotificationCompat.Builder(context, CollegeBusApp.ALERTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_fleetx_bus_white)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.notify(FIVE_MIN_ALERT_ID_BASE + Math.floorMod(busId.hashCode(), 1000), notification)
        Log.i(TAG, "Posted 5-min arrival reminder for $busLabel at $stopName (eta=$mins min)")
    }

    fun buildLiveStripNotification(
        context: Context,
        data: LiveBusStripData,
        onlyAlertOnce: Boolean = true
    ): Notification {
        val localizedCtx = LocaleHelper.getLocalizedContext(context, LocaleHelper.getSavedLanguage(context))
        val userStop = data.userStopName?.trim()?.takeIf { it.isNotBlank() }
        val activeUserStop = userStop?.takeIf { !data.isUserStopPassed }
        val currentStop = data.currentStopName.trim()

        val etaHeadline = when {
            !data.statusHeadlineOverride.isNullOrBlank() -> data.statusHeadlineOverride
            data.isArrived -> localizedCtx.getString(R.string.notif_arriving_now)
            data.etaMinutes != null && data.etaMinutes <= 0 -> localizedCtx.getString(R.string.notif_arriving_now)
            data.etaMinutes != null -> localizedCtx.getString(R.string.notif_arriving_in_min, data.etaMinutes)
            else -> localizedCtx.getString(R.string.notif_bus_started_headline)
        }

        val clockEta = formatArrivalClockTime(data.etaMinutes)

        val nextStopLine = when {
            activeUserStop != null && clockEta.isNotBlank() -> "$activeUserStop · $clockEta"
            activeUserStop != null -> activeUserStop
            currentStop.isNotBlank() && data.nextStopName.isNotBlank() ->
                localizedCtx.getString(R.string.notif_at_next_stop_format, currentStop, data.nextStopName)
            data.nextStopName.isNotBlank() && clockEta.isNotBlank() ->
                "${localizedCtx.getString(R.string.notif_next_stop_format, data.nextStopName)} · $clockEta"
            data.nextStopName.isNotBlank() ->
                localizedCtx.getString(R.string.notif_next_stop_format, data.nextStopName)
            else -> data.routeName
        }

        val subStatus = when {
            activeUserStop != null && currentStop.isNotBlank() && !currentStop.equals(activeUserStop, ignoreCase = true) ->
                localizedCtx.getString(R.string.notif_at_my_stop_format, currentStop, activeUserStop)
            activeUserStop != null && data.stopsAway > 0 ->
                "${data.stopsAway} stops away · $activeUserStop"
            activeUserStop != null && data.nextStopName.isNotBlank() ->
                "$activeUserStop · ${localizedCtx.getString(R.string.notif_next_stop_format, data.nextStopName)}"
            currentStop.isNotBlank() && data.nextStopName.isNotBlank() ->
                localizedCtx.getString(R.string.notif_at_next_stop_format, currentStop, data.nextStopName)
            data.stopsAway > 0 && data.nextStopName.isNotBlank() ->
                localizedCtx.getString(R.string.notif_stops_away_format, data.stopsAway, data.nextStopName)
            data.nextStopName.isNotBlank() ->
                localizedCtx.getString(R.string.notif_next_stop_format, data.nextStopName)
            else -> data.routeName
        }
        val openMapPi = createOpenMapPendingIntent(context, data.busId, requestCode = LIVE_STRIP_NOTIFICATION_ID)
        val stopTrackingPi = createStopTrackingPendingIntent(context, data.busId)

        val collapsedStripBmp = renderRouteStripBitmap(
            context = context,
            progressPercent = data.progressPercent,
            userStopFraction = data.userStopFraction,
            isExpanded = false
        )
        val expandedStripBmp = renderRouteStripBitmap(
            context = context,
            progressPercent = data.progressPercent,
            userStopFraction = data.userStopFraction,
            isExpanded = true
        )

        val collapsedViews = RemoteViews(context.packageName, R.layout.notification_live_bus_collapsed).apply {
            setTextViewText(R.id.notif_bus_pill, data.busLabel)
            setTextViewText(R.id.notif_route_name, data.routeName)
            setTextViewText(R.id.notif_eta_headline, etaHeadline)
            setTextViewText(R.id.notif_next_stop, nextStopLine)
            setImageViewBitmap(R.id.notif_route_strip_image, collapsedStripBmp)
        }

        val expandedViews = RemoteViews(context.packageName, R.layout.notification_live_bus_expanded).apply {
            setTextViewText(R.id.notif_bus_pill, data.busLabel)
            setTextViewText(R.id.notif_route_name, data.routeName)
            setTextViewText(R.id.notif_eta_headline, etaHeadline)
            setTextViewText(R.id.notif_eta_clock, clockEta)
            setTextViewText(R.id.notif_sub_status, subStatus)
            setImageViewBitmap(R.id.notif_route_strip_image, expandedStripBmp)
            setTextViewText(R.id.notif_stop_start, data.startStopName.ifBlank { "Start" })
            setTextViewText(R.id.notif_stop_yours, data.userStopName?.ifBlank { null } ?: localizedCtx.getString(R.string.notif_your_stop))
            setTextViewText(R.id.notif_stop_end, data.endStopName.ifBlank { "Campus" })
            setTextViewText(R.id.notif_last_updated, localizedCtx.getString(R.string.notif_last_updated_format, data.lastUpdatedLabel.ifBlank { "just now" }))
            setTextViewText(R.id.notif_distance, data.distanceLabel)
            setOnClickPendingIntent(R.id.notif_btn_view_map, openMapPi)
            setOnClickPendingIntent(R.id.notif_btn_stop_tracking, stopTrackingPi)
        }

        val channelId = if (!onlyAlertOnce) CollegeBusApp.ALERTS_CHANNEL_ID else CollegeBusApp.LIVE_TRANSIT_CHANNEL_ID
        val priority = if (!onlyAlertOnce) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_fleetx_bus_white)
            .setContentTitle("${data.busLabel} · $etaHeadline")
            .setContentText(subStatus)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsedViews)
            .setCustomBigContentView(expandedViews)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setPriority(priority)
            .setOngoing(true)
            .setOnlyAlertOnce(onlyAlertOnce)
            .setContentIntent(openMapPi)
            .build()
    }

    fun showOrUpdateLiveStrip(
        context: Context,
        data: LiveBusStripData,
        onlyAlertOnce: Boolean = true
    ) {
        if (!hasNotificationPermission(context) || data.busId.isBlank()) return
        val todayIso = KolkataTimeFormatter.getTodayIso()
        val tripKey = buildTripKey(data.busId, todayIso)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!shouldShowLiveStrip(tripKey, prefs.getString(KEY_MUTED_TRIP_KEY, null))) {
            return
        }

        val notification = buildLiveStripNotification(context, data, onlyAlertOnce)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        // Ensure any separate legacy "Bus Started" alert is dismissed so only the single Live Strip remains
        manager.cancel(BUS_STARTED_ALERT_ID_BASE + Math.floorMod(data.busId.hashCode(), 1000))
        manager.notify(LIVE_STRIP_NOTIFICATION_ID, notification)
    }

    fun renderRouteStripBitmap(
        context: Context,
        progressPercent: Int,
        userStopFraction: Float,
        isExpanded: Boolean
    ): Bitmap {
        val width = 600
        val height = if (isExpanded) 52 else 44
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val nightModeFlags = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isDark = nightModeFlags == Configuration.UI_MODE_NIGHT_YES

        val padX = 34f
        val trackLen = width - padX * 2f
        val cy = height / 2f
        val trackHeight = 6f
        val progressFrac = (progressPercent.coerceIn(5, 100)) / 100f
        val stopFrac = userStopFraction.coerceIn(0.15f, 0.92f)
        val busX = padX + trackLen * progressFrac
        val stopX = padX + trackLen * stopFrac

        val primaryBlue = Color.parseColor("#155EEF")
        val trackBgColor = if (isDark) Color.parseColor("#334155") else Color.parseColor("#E2E8F0")
        val cardSurface = if (isDark) Color.parseColor("#1E293B") else Color.WHITE
        val borderGray = if (isDark) Color.parseColor("#475569") else Color.parseColor("#CBD5E1")

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = trackBgColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(
            RectF(padX, cy - trackHeight / 2f, padX + trackLen, cy + trackHeight / 2f),
            trackHeight / 2f,
            trackHeight / 2f,
            trackPaint
        )

        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryBlue
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(
            RectF(padX, cy - trackHeight / 2f, busX.coerceAtLeast(padX + 8f), cy + trackHeight / 2f),
            trackHeight / 2f,
            trackHeight / 2f,
            activePaint
        )

        val fillNodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokeNodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        if (isExpanded) {
            val milestones = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
            milestones.forEach { frac ->
                val mx = padX + trackLen * frac
                if (kotlin.math.abs(mx - busX) < 20f) return@forEach
                val isUserStop = kotlin.math.abs(frac - stopFrac) < 0.13f
                val isPassed = mx < busX
                when {
                    isUserStop -> {
                        fillNodePaint.color = cardSurface
                        canvas.drawCircle(mx, cy, 8f, fillNodePaint)
                        strokeNodePaint.color = primaryBlue
                        strokeNodePaint.strokeWidth = 3.5f
                        canvas.drawCircle(mx, cy, 8f, strokeNodePaint)
                    }
                    isPassed -> {
                        fillNodePaint.color = primaryBlue
                        canvas.drawCircle(mx, cy, 5.5f, fillNodePaint)
                    }
                    else -> {
                        fillNodePaint.color = cardSurface
                        canvas.drawCircle(mx, cy, 5f, fillNodePaint)
                        strokeNodePaint.color = borderGray
                        strokeNodePaint.strokeWidth = 2f
                        canvas.drawCircle(mx, cy, 5f, strokeNodePaint)
                    }
                }
            }
        } else {
            if (kotlin.math.abs(stopX - busX) >= 20f) {
                fillNodePaint.color = cardSurface
                canvas.drawCircle(stopX, cy, 7f, fillNodePaint)
                strokeNodePaint.color = primaryBlue
                strokeNodePaint.strokeWidth = 3f
                canvas.drawCircle(stopX, cy, 7f, strokeNodePaint)
            }
        }

        // Floating Blue Bus Pill on Track (true 1:1 proportions with fitCenter)
        val pillW = if (isExpanded) 46f else 38f
        val pillH = if (isExpanded) 30f else 24f
        val pillRect = RectF(busX - pillW / 2f, cy - pillH / 2f, busX + pillW / 2f, cy + pillH / 2f)

        val pillHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardSurface
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(
            RectF(pillRect.left - 2.5f, pillRect.top - 2.5f, pillRect.right + 2.5f, pillRect.bottom + 2.5f),
            (pillH + 5f) / 2f,
            (pillH + 5f) / 2f,
            pillHalo
        )

        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryBlue
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillPaint)

        // Crisp 1:1 White Bus Silhouette inside Pill
        val busSize = if (isExpanded) 18f else 14f
        val busLeft = busX - busSize / 2f
        val busTop = cy - busSize / 2f
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(
            RectF(busLeft, busTop, busLeft + busSize, busTop + busSize),
            3.5f,
            3.5f,
            whitePaint
        )
        val windshieldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryBlue
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(
            RectF(busLeft + 2.5f, busTop + 2.5f, busLeft + busSize - 2.5f, busTop + busSize * 0.50f),
            1.5f,
            1.5f,
            windshieldPaint
        )
        canvas.drawCircle(busLeft + 4f, busTop + busSize - 3.2f, 1.4f, windshieldPaint)
        canvas.drawCircle(busLeft + busSize - 4f, busTop + busSize - 3.2f, 1.4f, windshieldPaint)

        return bitmap
    }

    fun isLiveStripMuted(context: Context, busId: String): Boolean {
        if (busId.isBlank()) return true
        val tripKey = buildTripKey(busId, KolkataTimeFormatter.getTodayIso())
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !shouldShowLiveStrip(tripKey, prefs.getString(KEY_MUTED_TRIP_KEY, null))
    }

    fun muteAndCancelLiveStrip(context: Context, busId: String?) {
        if (!busId.isNullOrBlank()) {
            val todayIso = KolkataTimeFormatter.getTodayIso()
            val tripKey = buildTripKey(busId, todayIso)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_MUTED_TRIP_KEY, tripKey)
                .apply()
        }
        cancelLiveStrip(context)
    }

    fun unmuteLiveStrip(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_MUTED_TRIP_KEY)
            .apply()
    }

    fun cancelLiveStrip(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.cancel(LIVE_STRIP_NOTIFICATION_ID)
    }

    private fun postBusStartedAlert(
        context: Context,
        busId: String,
        busNumber: String,
        title: String,
        body: String
    ) {
        val pendingIntent = createOpenMapPendingIntent(
            context,
            busId,
            requestCode = BUS_STARTED_ALERT_ID_BASE + (busId.hashCode() and 0x0FFF)
        )
        val notification = NotificationCompat.Builder(context, CollegeBusApp.ALERTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_fleetx_bus_white)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.notify(BUS_STARTED_ALERT_ID_BASE + (busId.hashCode() and 0x0FFF), notification)
        Log.i(TAG, "Posted Bus Started alert for busId=$busId busNumber=$busNumber")
    }

    private fun createOpenMapPendingIntent(context: Context, busId: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(PushNotificationService.EXTRA_ROUTE, "student_map")
            if (busId.isNotBlank()) {
                putExtra(PushNotificationService.EXTRA_BUS_ID, busId)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createStopTrackingPendingIntent(context: Context, busId: String): PendingIntent {
        val intent = Intent(context, LiveBusNotificationReceiver::class.java).apply {
            action = LiveBusNotificationReceiver.ACTION_STOP_LIVE_NOTIFICATION
            putExtra(PushNotificationService.EXTRA_BUS_ID, busId)
        }
        return PendingIntent.getBroadcast(
            context,
            LIVE_STRIP_NOTIFICATION_ID + 1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun formatBusPill(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return "BUS"
        return if (trimmed.startsWith("bus", ignoreCase = true)) trimmed.uppercase(Locale.US) else "BUS ${trimmed.uppercase(Locale.US)}"
    }
}
