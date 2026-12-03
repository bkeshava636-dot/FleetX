package com.college.bustracker.data.model

import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class UserProfile(
    val uid: String = "",
    val customId: String = "",            // Unique staff ID code (e.g. staff badge / employee code)
    val permanentDriverId: String? = null,// Permanent driver identifier across academic years
    val name: String = "",
    val email: String = "",
    val role: UserRole = UserRole.STUDENT,
    val assignedBusId: String? = null,    // For DRIVER
    val phoneNumber: String? = null,      // Contact phone number (e.g. for DRIVER)
    val preferredBusId: String? = null,   // For STUDENT
    val preferredStopId: String? = null,  // For STUDENT
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
