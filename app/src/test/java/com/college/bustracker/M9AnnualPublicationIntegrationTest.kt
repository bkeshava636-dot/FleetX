package com.college.bustracker

import com.college.bustracker.data.model.DriverAssignmentResolver
import com.college.bustracker.data.model.DriverAssignmentStatus
import com.college.bustracker.data.model.UserProfile
import com.college.bustracker.data.model.UserRole
import com.college.bustracker.data.repository.AnnualPublicationMarker
import com.college.bustracker.data.repository.AnnualPublicationRepository
import com.college.bustracker.data.repository.AnnualPublicationSyncPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class M9AnnualPublicationIntegrationTest {

    @Test
    fun `accepts newer publication marker and ignores duplicate or older markers`() {
        val v1 = AnnualPublicationMarker(
            academicYear = "2032-2033",
            allocationId = "ALLOC-2032-2033-V1",
            allocationVersion = 1L,
            publicationId = "PUB-1",
            fencingToken = 5L,
            publishedAt = 1000L
        )
        assertTrue(AnnualPublicationSyncPolicy.shouldAcceptMarker(null, v1))
        assertFalse(AnnualPublicationSyncPolicy.shouldAcceptMarker(v1, v1))

        val olderFencing = v1.copy(publicationId = "PUB-0", fencingToken = 3L)
        assertFalse(AnnualPublicationSyncPolicy.shouldAcceptMarker(v1, olderFencing))

        val v2 = v1.copy(
            allocationId = "ALLOC-2032-2033-V2",
            allocationVersion = 2L,
            publicationId = "PUB-2",
            fencingToken = 6L
        )
        assertTrue(AnnualPublicationSyncPolicy.shouldAcceptMarker(v1, v2))
    }

    @Test
    fun `repository triggers refresh on new marker and clears on consume`() {
        val repo = AnnualPublicationRepository(context = null, database = null)
        val marker = AnnualPublicationMarker(
            academicYear = "2032-2033",
            allocationId = "ALLOC-2032-2033-V1",
            allocationVersion = 1L,
            publicationId = "PUB-1",
            fencingToken = 1L,
            publishedAt = 1000L
        )
        assertTrue(repo.onIncomingMarker(marker))
        assertTrue(repo.needsRefresh.value)
        assertEquals("PUB-1", repo.currentMarker.value?.publicationId)

        // Duplicate marker does not re-trigger refresh
        repo.markRefreshConsumed()
        assertFalse(repo.onIncomingMarker(marker))
        assertFalse(repo.needsRefresh.value)
    }

    @Test
    fun `driver assignment status resolves active, temp, revoked, unassigned and stale`() {
        val activeDriver = UserProfile(
            uid = "drv-1",
            permanentDriverId = "DRV-001",
            role = UserRole.DRIVER,
            assignedBusId = "BUS-01",
            active = true
        )
        assertEquals(
            DriverAssignmentStatus.ACTIVE,
            DriverAssignmentResolver.resolveStatus(activeDriver, false, "BUS-01", 10L, 10L)
        )
        assertEquals(
            DriverAssignmentStatus.TEMPORARY_ASSIGNMENT,
            DriverAssignmentResolver.resolveStatus(activeDriver, true, "BUS-01", 10L, 10L)
        )
        assertEquals(
            DriverAssignmentStatus.STALE_ASSIGNMENT,
            DriverAssignmentResolver.resolveStatus(activeDriver, false, "BUS-01", 9L, 10L)
        )
        assertEquals(
            DriverAssignmentStatus.NO_ASSIGNMENT,
            DriverAssignmentResolver.resolveStatus(activeDriver, false, null, 10L, 10L)
        )
        assertEquals(
            DriverAssignmentStatus.REVOKED,
            DriverAssignmentResolver.resolveStatus(activeDriver.copy(active = false), false, "BUS-01", 10L, 10L)
        )
        assertEquals(
            DriverAssignmentStatus.SYNC_PENDING,
            DriverAssignmentResolver.resolveStatus(activeDriver, false, "BUS-01", 10L, 10L, isSyncPending = true)
        )
        assertEquals(
            DriverAssignmentStatus.NO_ASSIGNMENT,
            DriverAssignmentResolver.resolveStatus(null, false, null, 0L, 0L)
        )
    }
}
