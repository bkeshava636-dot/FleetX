package com.college.bustracker

import com.college.bustracker.util.LiveBusNotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveBusNotificationLogicTest {

    @Test
    fun `five min reminder triggers for eta 1 to 5 when not passed and not yet notified`() {
        val key = LiveBusNotificationManager.buildFiveMinKey("BUS-01", "STOP-04", "2026-12-16")
        for (eta in 1..5) {
            assertTrue(
                "Expected reminder to trigger for eta=$eta",
                LiveBusNotificationManager.shouldTriggerFiveMinReminder(
                    etaMinutes = eta,
                    isPassed = false,
                    currentKey = key,
                    lastTriggeredKey = null
                )
            )
        }
    }

    @Test
    fun `five min reminder does not trigger when eta is over 5 or zero or passed or duplicate`() {
        val key = LiveBusNotificationManager.buildFiveMinKey("BUS-01", "STOP-04", "2026-12-16")

        assertFalse(
            LiveBusNotificationManager.shouldTriggerFiveMinReminder(
                etaMinutes = 6,
                isPassed = false,
                currentKey = key,
                lastTriggeredKey = null
            )
        )
        assertFalse(
            LiveBusNotificationManager.shouldTriggerFiveMinReminder(
                etaMinutes = 0,
                isPassed = false,
                currentKey = key,
                lastTriggeredKey = null
            )
        )
        assertFalse(
            LiveBusNotificationManager.shouldTriggerFiveMinReminder(
                etaMinutes = 3,
                isPassed = true,
                currentKey = key,
                lastTriggeredKey = null
            )
        )
        assertFalse(
            LiveBusNotificationManager.shouldTriggerFiveMinReminder(
                etaMinutes = 4,
                isPassed = false,
                currentKey = key,
                lastTriggeredKey = key
            )
        )
    }

    @Test
    fun `live strip respects muted trip key and unmutes on new day or bus`() {
        val tripToday = LiveBusNotificationManager.buildTripKey("bus-01", "2026-12-16")
        val tripTomorrow = LiveBusNotificationManager.buildTripKey("bus-01", "2026-12-17")
        val otherBus = LiveBusNotificationManager.buildTripKey("bus-02", "2026-12-16")

        assertFalse(LiveBusNotificationManager.shouldShowLiveStrip(tripToday, tripToday))
        assertTrue(LiveBusNotificationManager.shouldShowLiveStrip(tripTomorrow, tripToday))
        assertTrue(LiveBusNotificationManager.shouldShowLiveStrip(otherBus, tripToday))
    }

    @Test
    fun `route progress percent stays bounded and scales linearly`() {
        assertEquals(8, LiveBusNotificationManager.computeRouteProgressPercent(0, 5))
        assertEquals(50, LiveBusNotificationManager.computeRouteProgressPercent(2, 5))
        assertEquals(100, LiveBusNotificationManager.computeRouteProgressPercent(4, 5))
        assertEquals(15, LiveBusNotificationManager.computeRouteProgressPercent(0, 1))
    }

    @Test
    fun `arrival clock time formats non-empty for valid eta and blank for null`() {
        assertEquals("", LiveBusNotificationManager.formatArrivalClockTime(null))
        assertEquals("", LiveBusNotificationManager.formatArrivalClockTime(-1))
        assertTrue(LiveBusNotificationManager.formatArrivalClockTime(5, 1_700_000_000_000L).isNotBlank())
    }
}
