package com.college.bustracker.error

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AppErrorReport(
    val errorId: String = "",
    val source: String = SOURCE_UI_ERROR,
    val userRole: String = ROLE_UNKNOWN,
    val busId: String = "",
    val routeId: String = "",
    val screen: String = "",
    val summary: String = "",
    val stackTrace: String = "",
    val appVersion: String = "",
    val deviceModel: String = "",
    val androidVersion: String = "",
    val isAutoReported: Boolean = true,
    val userNote: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = STATUS_NEW
) {
    companion object {
        const val SOURCE_CRASH = "CRASH"
        const val SOURCE_UI_ERROR = "UI_ERROR"
        const val SOURCE_NETWORK = "NETWORK"
        const val SOURCE_UPDATE = "UPDATE"
        const val SOURCE_REPORTED = "REPORTED"

        const val ROLE_STUDENT = "STUDENT"
        const val ROLE_DRIVER = "DRIVER"
        const val ROLE_ADMIN = "ADMIN"
        const val ROLE_UNKNOWN = "UNKNOWN"

        const val STATUS_NEW = "NEW"
        const val STATUS_RESOLVED = "RESOLVED"
    }

    fun toMap(): Map<String, Any> = mapOf(
        "errorId" to errorId.take(64),
        "source" to source,
        "userRole" to userRole,
        "busId" to busId.take(128),
        "routeId" to routeId.take(128),
        "screen" to screen.take(128),
        "summary" to summary.take(300).ifBlank { "Unexpected application error" },
        "stackTrace" to stackTrace.take(4000),
        "appVersion" to appVersion.take(128),
        "deviceModel" to deviceModel.take(128),
        "androidVersion" to androidVersion.take(128),
        "isAutoReported" to isAutoReported,
        "userNote" to userNote.take(1000),
        "timestamp" to timestamp,
        "status" to status
    )

    fun formatForClipboard(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return buildString {
            appendLine("=== FleetX Error Report ===")
            appendLine("ID: $errorId")
            appendLine("Time: ${fmt.format(Date(timestamp))}")
            appendLine("Source: $source | Role: $userRole | Status: $status")
            if (screen.isNotBlank()) appendLine("Screen: $screen")
            if (busId.isNotBlank()) appendLine("Bus: $busId | Route: $routeId")
            appendLine("App: $appVersion | Device: $deviceModel (Android $androidVersion)")
            appendLine("Summary: $summary")
            if (userNote.isNotBlank()) appendLine("User Note: $userNote")
            if (stackTrace.isNotBlank()) {
                appendLine("--- Stack Trace ---")
                appendLine(stackTrace)
            }
        }
    }
}
