package com.college.bustracker.data.model

enum class DriverAssignmentStatus {
    ACTIVE,
    TEMPORARY_ASSIGNMENT,
    NO_ASSIGNMENT,
    PAUSED,
    REVOKED,
    STALE_ASSIGNMENT,
    SYNC_PENDING
}

object DriverAssignmentResolver {
    fun resolveStatus(
        profile: UserProfile?,
        hasActiveTemporaryAssignment: Boolean,
        assignedBusId: String?,
        localEpoch: Long,
        remoteEpoch: Long,
        isSyncPending: Boolean = false
    ): DriverAssignmentStatus {
        if (profile == null) return DriverAssignmentStatus.NO_ASSIGNMENT
        if (!profile.active) return DriverAssignmentStatus.REVOKED
        if (isSyncPending) return DriverAssignmentStatus.SYNC_PENDING
        if (remoteEpoch > 0L && localEpoch > 0L && localEpoch < remoteEpoch) {
            return DriverAssignmentStatus.STALE_ASSIGNMENT
        }
        if (hasActiveTemporaryAssignment) return DriverAssignmentStatus.TEMPORARY_ASSIGNMENT
        if (assignedBusId.isNullOrBlank()) return DriverAssignmentStatus.NO_ASSIGNMENT
        return DriverAssignmentStatus.ACTIVE
    }
}
