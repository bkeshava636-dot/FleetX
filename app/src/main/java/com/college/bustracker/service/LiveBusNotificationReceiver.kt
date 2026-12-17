package com.college.bustracker.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.college.bustracker.util.LiveBusNotificationManager

/**
 * Handles notification action taps (e.g. "Stop tracking" on the live transit strip).
 */
class LiveBusNotificationReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_STOP_LIVE_NOTIFICATION = "com.college.bustracker.ACTION_STOP_LIVE_NOTIFICATION"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == ACTION_STOP_LIVE_NOTIFICATION) {
            val busId = intent.getStringExtra(PushNotificationService.EXTRA_BUS_ID)
            LiveBusNotificationManager.muteAndCancelLiveStrip(context, busId)
            StudentLiveStripService.stop(context)
        }
    }
}
