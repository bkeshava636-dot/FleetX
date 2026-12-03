package com.college.bustracker.data.repository

import android.content.Context
import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AnnualPublicationMarker(
    val academicYear: String = "",
    val allocationId: String = "",
    val allocationVersion: Long = 0L,
    val publicationId: String = "",
    val fencingToken: Long = 0L,
    val publishedAt: Long = 0L
)

/**
 * Pure monotonic comparison logic for `/operational_state/annual_publication`.
 * Prevents duplicate refreshes and rejects stale/older publications.
 */
object AnnualPublicationSyncPolicy {
    fun shouldAcceptMarker(
        current: AnnualPublicationMarker?,
        incoming: AnnualPublicationMarker
    ): Boolean {
        if (incoming.publicationId.isBlank() || incoming.allocationId.isBlank()) return false
        if (current == null || current.publicationId.isBlank()) return true

        // Ignore exact duplicate event
        if (
            current.publicationId == incoming.publicationId &&
            current.fencingToken == incoming.fencingToken &&
            current.allocationVersion == incoming.allocationVersion
        ) {
            return false
        }

        // Reject strictly older fencing token
        if (incoming.fencingToken > 0L && current.fencingToken > 0L && incoming.fencingToken < current.fencingToken) {
            return false
        }

        // Reject older allocation version within the same academic year
        if (
            incoming.academicYear == current.academicYear &&
            incoming.allocationVersion < current.allocationVersion
        ) {
            return false
        }

        return true
    }
}

/**
 * Single app-level listener on RTDB `/operational_state/annual_publication`.
 * Invalidates route/bus cache metadata when a newer annual allocation is published
 * without touching OfflineLocationQueue.
 */
class AnnualPublicationRepository(
    private val context: Context? = null,
    private val database: FirebaseDatabase? = null
) {
    companion object {
        private const val TAG = "AnnualPubRepo"
        private const val PREFS_NAME = "annual_publication_cache"
        private const val KEY_YEAR = "academic_year"
        private const val KEY_ALLOC_ID = "allocation_id"
        private const val KEY_ALLOC_VER = "allocation_version"
        private const val KEY_PUB_ID = "publication_id"
        private const val KEY_FENCING = "fencing_token"
        private const val KEY_PUBLISHED_AT = "published_at"
        private const val PREFS_ROUTE_CACHE = "firestore_cache_metadata"
        private const val KEY_LAST_ROUTE_SYNC_MS = "last_route_sync_ms"
    }

    private val _currentMarker = MutableStateFlow<AnnualPublicationMarker?>(loadCachedMarker())
    val currentMarker: StateFlow<AnnualPublicationMarker?> = _currentMarker.asStateFlow()

    private val _needsRefresh = MutableStateFlow(false)
    val needsRefresh: StateFlow<Boolean> = _needsRefresh.asStateFlow()

    private var listener: ValueEventListener? = null

    fun loadCachedMarker(): AnnualPublicationMarker? {
        val prefs = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return null
        val pubId = prefs.getString(KEY_PUB_ID, null) ?: return null
        return AnnualPublicationMarker(
            academicYear = prefs.getString(KEY_YEAR, "") ?: "",
            allocationId = prefs.getString(KEY_ALLOC_ID, "") ?: "",
            allocationVersion = prefs.getLong(KEY_ALLOC_VER, 0L),
            publicationId = pubId,
            fencingToken = prefs.getLong(KEY_FENCING, 0L),
            publishedAt = prefs.getLong(KEY_PUBLISHED_AT, 0L)
        )
    }

    private fun saveCachedMarker(marker: AnnualPublicationMarker) {
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()?.apply {
            putString(KEY_YEAR, marker.academicYear)
            putString(KEY_ALLOC_ID, marker.allocationId)
            putLong(KEY_ALLOC_VER, marker.allocationVersion)
            putString(KEY_PUB_ID, marker.publicationId)
            putLong(KEY_FENCING, marker.fencingToken)
            putLong(KEY_PUBLISHED_AT, marker.publishedAt)
            apply()
        }
    }

    private fun invalidateRouteCacheTimestamp() {
        context?.getSharedPreferences(PREFS_ROUTE_CACHE, Context.MODE_PRIVATE)
            ?.edit()
            ?.putLong(KEY_LAST_ROUTE_SYNC_MS, 0L)
            ?.apply()
    }

    fun onIncomingMarker(incoming: AnnualPublicationMarker): Boolean {
        val current = _currentMarker.value
        if (!AnnualPublicationSyncPolicy.shouldAcceptMarker(current, incoming)) {
            return false
        }
        _currentMarker.value = incoming
        saveCachedMarker(incoming)
        invalidateRouteCacheTimestamp()
        _needsRefresh.value = true
        Log.i(TAG, "Accepted new annual publication ${incoming.publicationId} (${incoming.academicYear} v${incoming.allocationVersion})")
        return true
    }

    fun markRefreshConsumed() {
        _needsRefresh.value = false
    }

    fun startListening() {
        if (listener != null || database == null) return
        val ref = database.getReference("operational_state/annual_publication")
        val vel = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) return
                val marker = AnnualPublicationMarker(
                    academicYear = snapshot.child("academicYear").getValue(String::class.java) ?: "",
                    allocationId = snapshot.child("allocationId").getValue(String::class.java) ?: "",
                    allocationVersion = snapshot.child("allocationVersion").getValue(Long::class.java) ?: 0L,
                    publicationId = snapshot.child("publicationId").getValue(String::class.java) ?: "",
                    fencingToken = snapshot.child("fencingToken").getValue(Long::class.java) ?: 0L,
                    publishedAt = snapshot.child("publishedAt").getValue(Long::class.java) ?: 0L
                )
                onIncomingMarker(marker)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Annual publication listener cancelled: ${error.message}")
            }
        }
        ref.addValueEventListener(vel)
        listener = vel
    }

    fun stopListening() {
        val vel = listener ?: return
        database?.getReference("operational_state/annual_publication")?.removeEventListener(vel)
        listener = null
    }
}
