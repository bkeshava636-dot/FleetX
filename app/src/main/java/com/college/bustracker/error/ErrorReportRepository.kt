package com.college.bustracker.error

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ErrorReportRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    companion object {
        private const val TAG = "ErrorReportRepository"
        const val COLLECTION_ERROR_REPORTS = "app_error_reports"
    }

    suspend fun submitErrorReport(report: AppErrorReport): Result<Unit> {
        return try {
            val id = report.errorId.ifBlank { UUID.randomUUID().toString() }.take(64)
            val payload = report.copy(
                errorId = id,
                status = AppErrorReport.STATUS_NEW
            ).toMap()
            firestore.collection(COLLECTION_ERROR_REPORTS)
                .document(id)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to upload error report: ${e.message}")
            Result.failure(e)
        }
    }

    fun getErrorReportsFlow(limitCount: Long = 100L): Flow<List<AppErrorReport>> = callbackFlow {
        val registration = firestore.collection(COLLECTION_ERROR_REPORTS)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(limitCount)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    Log.w(TAG, "Error listening to error reports: ${error?.message}")
                    return@addSnapshotListener
                }
                val reports = snapshot.documents.mapNotNull { doc ->
                    try {
                        AppErrorReport(
                            errorId = doc.getString("errorId") ?: doc.id,
                            source = doc.getString("source") ?: AppErrorReport.SOURCE_UI_ERROR,
                            userRole = doc.getString("userRole") ?: AppErrorReport.ROLE_UNKNOWN,
                            busId = doc.getString("busId") ?: "",
                            routeId = doc.getString("routeId") ?: "",
                            screen = doc.getString("screen") ?: "",
                            summary = doc.getString("summary") ?: "",
                            stackTrace = doc.getString("stackTrace") ?: "",
                            appVersion = doc.getString("appVersion") ?: "",
                            deviceModel = doc.getString("deviceModel") ?: "",
                            androidVersion = doc.getString("androidVersion") ?: "",
                            isAutoReported = doc.getBoolean("isAutoReported") ?: true,
                            userNote = doc.getString("userNote") ?: "",
                            timestamp = doc.getLong("timestamp") ?: 0L,
                            status = doc.getString("status") ?: AppErrorReport.STATUS_NEW
                        )
                    } catch (e: Exception) {
                        null
                    }
                }
                trySend(reports)
            }
        awaitClose { registration.remove() }
    }

    suspend fun markResolved(errorId: String): Result<Unit> = runCatching {
        firestore.collection(COLLECTION_ERROR_REPORTS)
            .document(errorId)
            .update("status", AppErrorReport.STATUS_RESOLVED)
            .await()
    }

    suspend fun deleteErrorReport(errorId: String): Result<Unit> = runCatching {
        firestore.collection(COLLECTION_ERROR_REPORTS)
            .document(errorId)
            .delete()
            .await()
    }
}
