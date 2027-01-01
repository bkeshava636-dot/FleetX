package com.college.bustracker.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveBusNotificationUnitTest {

    @Test
    fun `LiveBusStripData tracks isUserStopPassed false vs true`() {
        val approachingData = LiveBusStripData(
            busId = "bus-01",
            busLabel = "BUS 01",
            routeName = "North Campus Express",
            etaMinutes = 4,
            nextStopName = "Library Gate",
            currentStopName = "Main Gate",
            isUserStopPassed = false,
            stopsAway = 2,
            startStopName = "Depot",
            userStopName = "Hostel Block",
            endStopName = "Campus",
            progressPercent = 45,
            lastUpdatedLabel = "just now",
            distanceLabel = "1.2 km"
        )

        val passedData = approachingData.copy(
            isUserStopPassed = true,
            stopsAway = 0,
            progressPercent = 85
        )

        assertFalse(approachingData.isUserStopPassed)
        assertTrue(passedData.isUserStopPassed)
        assertEquals("Hostel Block", approachingData.userStopName)
        assertEquals("Hostel Block", passedData.userStopName)
    }

    @Test
    fun `five min reminder helper respects isUserStopPassed false vs true`() {
        val amKey = LiveBusNotificationManager.buildFiveMinKey("bus-01", "stop-hostel", "2027-01-01", "AM")
        val pmKey = LiveBusNotificationManager.buildFiveMinKey("bus-01", "stop-hostel", "2027-01-01", "PM")

        assertTrue(
            "Reminder should trigger when user stop is not passed and ETA is within 1..5 min",
            LiveBusNotificationManager.shouldTriggerFiveMinReminder(
                etaMinutes = 1,
                isPassed = false,
                currentKey = amKey,
                lastTriggeredKey = null
            )
        )

        assertTrue(
            "Evening trip should still trigger after morning trip already fired",
            LiveBusNotificationManager.shouldTriggerFiveMinReminder(
                etaMinutes = 4,
                isPassed = false,
                currentKey = pmKey,
                lastTriggeredKey = amKey
            )
        )

        assertFalse(
            "Reminder must NOT trigger once user stop is passed",
            LiveBusNotificationManager.shouldTriggerFiveMinReminder(
                etaMinutes = 3,
                isPassed = true,
                currentKey = amKey,
                lastTriggeredKey = null
            )
        )
    }

    @Test
    fun `bus started alert id and five min alert id never overlap across busIds`() {
        val busIds = listOf(
            "bus-01",
            "bus-02",
            "BUS_100",
            "route-alpha-express",
            "",
            "polygenelubricants", // hashCode == Int.MIN_VALUE
            "GydZG_",             // negative hashCode
            "DESIGNING WORKHOUSES"
        )

        val startedIds = busIds.map { id ->
            LiveBusNotificationManager.BUS_STARTED_ALERT_ID_BASE + Math.floorMod(id.hashCode(), 1000)
        }
        val fiveMinIds = busIds.map { id ->
            LiveBusNotificationManager.FIVE_MIN_ALERT_ID_BASE + Math.floorMod(id.hashCode(), 1000)
        }

        // Verify all IDs stay strictly within their respective 1000-slot bands
        startedIds.forEach { id ->
            assertTrue(
                "Bus started ID $id out of [42000, 42999]",
                id in LiveBusNotificationManager.BUS_STARTED_ALERT_ID_BASE until (LiveBusNotificationManager.BUS_STARTED_ALERT_ID_BASE + 1000)
            )
            assertNotEquals(LiveBusNotificationManager.LIVE_STRIP_NOTIFICATION_ID, id)
        }

        fiveMinIds.forEach { id ->
            assertTrue(
                "Five min ID $id out of [43000, 43999]",
                id in LiveBusNotificationManager.FIVE_MIN_ALERT_ID_BASE until (LiveBusNotificationManager.FIVE_MIN_ALERT_ID_BASE + 1000)
            )
            assertNotEquals(LiveBusNotificationManager.LIVE_STRIP_NOTIFICATION_ID, id)
        }

        // Disjoint sets: no started ID can ever equal any five-min ID
        assertTrue(
            "BUS_STARTED_ALERT_ID_BASE and FIVE_MIN_ALERT_ID_BASE ranges must be disjoint",
            startedIds.toSet().intersect(fiveMinIds.toSet()).isEmpty()
        )
    }

    @Test
    fun `strip data helpers compute bounded progress and trip keys`() {
        assertEquals("BUS-07_2027-01-01", LiveBusNotificationManager.buildTripKey(" bus-07 ", "2027-01-01"))
        assertEquals(8, LiveBusNotificationManager.computeRouteProgressPercent(0, 10))
        assertEquals(100, LiveBusNotificationManager.computeRouteProgressPercent(12, 10))
        assertTrue(LiveBusNotificationManager.shouldShowLiveStrip("BUS-07_2027-01-01", "BUS-06_2027-01-01"))
        assertFalse(LiveBusNotificationManager.shouldShowLiveStrip("BUS-07_2027-01-01", "BUS-07_2027-01-01"))
    }
}
