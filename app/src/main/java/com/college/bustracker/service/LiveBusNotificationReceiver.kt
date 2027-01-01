package com.college.bustracker.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.college.bustracker.data.repository.StudentPreferences
import com.college.bustracker.util.LiveBusNotificationManager

/**
 * Handles notification action taps (e.g. "Stop tracking" on the live transit strip)
 * and periodic background wake checks so the live strip appears when the bus starts.
 */
class LiveBusNotificationReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_STOP_LIVE_NOTIFICATION = "com.college.bustracker.ACTION_STOP_LIVE_NOTIFICATION"
        const val ACTION_WAKE_CHECK_LIVE_STRIP = "com.college.bustracker.ACTION_WAKE_CHECK_LIVE_STRIP"
        private const val WAKE_CHECK_REQUEST_CODE = 41999

        fun schedulePeriodicWakeCheck(context: Context) {
            val savedBusId = StudentPreferences.getSavedBusId(context)
            if (savedBusId.isNullOrBlank()) return
            if (!LiveBusNotificationManager.hasNotificationPermission(context)) return

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, LiveBusNotificationReceiver::class.java).apply {
                action = ACTION_WAKE_CHECK_LIVE_STRIP
            }
            val pi = PendingIntent.getBroadcast(
                context,
                WAKE_CHECK_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAt = System.currentTimeMillis() + 5 * 60_000L
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                AlarmManager.INTERVAL_FIFTEEN_MINUTES,
                pi
            )
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_STOP_LIVE_NOTIFICATION -> {
                val busId = intent.getStringExtra(PushNotificationService.EXTRA_BUS_ID)
                LiveBusNotificationManager.muteAndCancelLiveStrip(context, busId)
                StudentLiveStripService.stop(context)
            }
            ACTION_WAKE_CHECK_LIVE_STRIP -> {
                val busId = StudentPreferences.getSavedBusId(context) ?: return
                if (LiveBusNotificationManager.isLiveStripMuted(context, busId)) return
                val isWorking = com.college.bustracker.util.CollegeCalendarService.isWorkingDay()
                val inWindow = com.college.bustracker.util.ScheduleHelper.isWithinOperatingWindow()
                if (isWorking && inWindow) {
                    try {
                        StudentLiveStripService.start(context, busId)
                    } catch (e: Exception) {
                        android.util.Log.w("LiveBusWake", "Background FGS start deferred: ${e.message}")
                    }
                }
            }
        }
    }
}
