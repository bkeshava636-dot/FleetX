package com.college.bustracker.util

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.college.bustracker.CollegeBusApp
import com.college.bustracker.R
import com.college.bustracker.service.LiveBusNotificationReceiver
import com.college.bustracker.service.PushNotificationService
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
    val stopsAway: Int,
    val startStopName: String,
    val userStopName: String?,
    val endStopName: String,
    val progressPercent: Int,
    val lastUpdatedLabel: String,
    val distanceLabel: String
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

    fun buildFiveMinKey(busId: String, stopId: String, dateIso: String): String {
        return "${busId.trim().uppercase(Locale.US)}_${stopId.trim()}_$dateIso"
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
        val todayIso = KolkataTimeFormatter.getTodayIso()
        val tripKey = buildTripKey(busId.ifBlank { busNumber }, todayIso)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LAST_STARTED_TRIP, tripKey).apply()

        postBusStartedAlert(context, busId, busNumber, title, body)

        if (shouldShowLiveStrip(tripKey, prefs.getString(KEY_MUTED_TRIP_KEY, null))) {
            val label = formatBusPill(busNumber.ifBlank { busId })
            showOrUpdateLiveStrip(
                context = context,
                data = LiveBusStripData(
                    busId = busId,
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
                    distanceLabel = ""
                )
            )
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
        val busLabel = formatBusPill(busNumber.ifBlank { busId })
        val title = context.getString(R.string.notif_bus_started_alert_title, busLabel)
        val body = if (routeName.isNotBlank()) {
            "$routeName — ${context.getString(R.string.notif_bus_started_alert_body, busLabel)}"
        } else {
            context.getString(R.string.notif_bus_started_alert_body, busLabel)
        }
        postBusStartedAlert(context, busId, busNumber, title, body)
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
        val key = buildFiveMinKey(busId, stopId, todayIso)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastKey = prefs.getString(KEY_LAST_FIVE_MIN_REMINDER, null)
        if (!shouldTriggerFiveMinReminder(etaMinutes, isPassed, key, lastKey)) return

        prefs.edit().putString(KEY_LAST_FIVE_MIN_REMINDER, key).apply()

        val busLabel = formatBusPill(busNumber.ifBlank { busId })
        val mins = etaMinutes ?: 5
        val title = context.getString(R.string.notif_five_min_title, busLabel, mins)
        val distPart = distanceFormatted.ifBlank { "~${mins} min" }
        val body = context.getString(R.string.notif_five_min_body, stopName, distPart)

        val pendingIntent = createOpenMapPendingIntent(context, busId, requestCode = FIVE_MIN_ALERT_ID_BASE + busId.hashCode())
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
        manager.notify(FIVE_MIN_ALERT_ID_BASE + (busId.hashCode() and 0x0FFF), notification)
        Log.i(TAG, "Posted 5-min arrival reminder for $busLabel at $stopName (eta=$mins min)")
    }

    fun showOrUpdateLiveStrip(context: Context, data: LiveBusStripData) {
        if (!hasNotificationPermission(context) || data.busId.isBlank()) return
        val todayIso = KolkataTimeFormatter.getTodayIso()
        val tripKey = buildTripKey(data.busId, todayIso)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!shouldShowLiveStrip(tripKey, prefs.getString(KEY_MUTED_TRIP_KEY, null))) {
            return
        }

        val localizedCtx = LocaleHelper.getLocalizedContext(context, LocaleHelper.getSavedLanguage(context))
        val etaHeadline = when {
            data.isArrived -> localizedCtx.getString(R.string.notif_arriving_now)
            data.etaMinutes != null && data.etaMinutes <= 0 -> localizedCtx.getString(R.string.notif_arriving_now)
            data.etaMinutes != null -> localizedCtx.getString(R.string.notif_arriving_in_min, data.etaMinutes)
            else -> localizedCtx.getString(R.string.notif_bus_started_headline)
        }

        val nextStopLine = if (data.nextStopName.isNotBlank()) {
            localizedCtx.getString(R.string.notif_next_stop_format, data.nextStopName)
        } else {
            data.routeName
        }

        val subStatus = when {
            data.stopsAway > 0 && data.nextStopName.isNotBlank() ->
                localizedCtx.getString(R.string.notif_stops_away_format, data.stopsAway, data.nextStopName)
            data.nextStopName.isNotBlank() -> nextStopLine
            else -> data.routeName
        }

        val clockEta = formatArrivalClockTime(data.etaMinutes)
        val openMapPi = createOpenMapPendingIntent(context, data.busId, requestCode = LIVE_STRIP_NOTIFICATION_ID)
        val stopTrackingPi = createStopTrackingPendingIntent(context, data.busId)

        val collapsedViews = RemoteViews(context.packageName, R.layout.notification_live_bus_collapsed).apply {
            setTextViewText(R.id.notif_bus_pill, data.busLabel)
            setTextViewText(R.id.notif_route_name, data.routeName)
            setTextViewText(R.id.notif_eta_headline, etaHeadline)
            setTextViewText(R.id.notif_next_stop, nextStopLine)
            setProgressBar(R.id.notif_progress, 100, data.progressPercent.coerceIn(5, 100), false)
        }

        val expandedViews = RemoteViews(context.packageName, R.layout.notification_live_bus_expanded).apply {
            setTextViewText(R.id.notif_bus_pill, data.busLabel)
            setTextViewText(R.id.notif_route_name, data.routeName)
            setTextViewText(R.id.notif_eta_headline, etaHeadline)
            setTextViewText(R.id.notif_eta_clock, clockEta)
            setTextViewText(R.id.notif_sub_status, subStatus)
            setProgressBar(R.id.notif_progress, 100, data.progressPercent.coerceIn(5, 100), false)
            setTextViewText(R.id.notif_stop_start, data.startStopName.ifBlank { "Start" })
            setTextViewText(R.id.notif_stop_yours, data.userStopName?.ifBlank { null } ?: localizedCtx.getString(R.string.notif_your_stop))
            setTextViewText(R.id.notif_stop_end, data.endStopName.ifBlank { "Campus" })
            setTextViewText(R.id.notif_last_updated, localizedCtx.getString(R.string.notif_last_updated_format, data.lastUpdatedLabel.ifBlank { "just now" }))
            setTextViewText(R.id.notif_distance, data.distanceLabel)
            setOnClickPendingIntent(R.id.notif_btn_view_map, openMapPi)
            setOnClickPendingIntent(R.id.notif_btn_stop_tracking, stopTrackingPi)
        }

        val notification = NotificationCompat.Builder(context, CollegeBusApp.LIVE_TRANSIT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_fleetx_bus_white)
            .setContentTitle("${data.busLabel} · $etaHeadline")
            .setContentText(subStatus)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsedViews)
            .setCustomBigContentView(expandedViews)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openMapPi)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.notify(LIVE_STRIP_NOTIFICATION_ID, notification)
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
