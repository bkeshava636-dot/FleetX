package com.college.bustracker.error

import android.content.Context
import android.os.Build
import android.util.Log
import com.college.bustracker.BuildConfig
import com.college.bustracker.data.repository.StudentPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Automatically captures and uploads application errors to Admin (Firestore `app_error_reports`),
 * with deduplication cooldown and an offline pending queue so errors are never lost or exposed
 * as raw code/stack traces to public users.
 */
object AppErrorReporter {

    private const val TAG = "AppErrorReporter"
    private const val PENDING_FILE = "pending_error_reports.json"
    private const val MAX_PENDING_REPORTS = 20
    private const val DEDUP_COOLDOWN_MS = 5 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentSignatures = ConcurrentHashMap<String, Long>()
    private val queueLock = Any()

    /**
     * Converts any raw technical exception message into a clean, non-technical message safe for
     * Students and Drivers.
     */
    fun sanitizeUserMessage(fallback: String = "Something went wrong. This issue was reported to Admin."): String {
        return fallback
    }

    fun shouldReportSignature(signature: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val prev = recentSignatures[signature]
        if (prev != null && (nowMs - prev) < DEDUP_COOLDOWN_MS) {
            return false
        }
        recentSignatures[signature] = nowMs
        return true
    }

    fun reportError(
        context: Context,
        source: String,
        userRole: String,
        screen: String,
        summary: String,
        throwable: Throwable? = null,
        rawStackTrace: String? = null,
        busId: String = "",
        routeId: String = "",
        isAutoReported: Boolean = true,
        userNote: String = ""
    ) {
        val cleanSummary = summary.trim().ifBlank { throwable?.message ?: "Unexpected error" }.take(300)
        val signature = "$source|$screen|$cleanSummary"
        if (isAutoReported && !shouldReportSignature(signature)) {
            return
        }

        val trace = (rawStackTrace ?: throwable?.let { Log.getStackTraceString(it) } ?: "").take(4000)
        val effectiveBusId = busId.ifBlank {
            try { StudentPreferences.getSavedBusId(context) ?: "" } catch (_: Exception) { "" }
        }
        val report = AppErrorReport(
            errorId = UUID.randomUUID().toString(),
            source = source,
            userRole = userRole,
            busId = effectiveBusId,
            routeId = routeId,
            screen = screen,
            summary = cleanSummary,
            stackTrace = trace,
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            isAutoReported = isAutoReported,
            userNote = userNote.take(1000),
            timestamp = System.currentTimeMillis(),
            status = AppErrorReport.STATUS_NEW
        )

        scope.launch {
            val repo = ErrorReportRepository()
            val result = repo.submitErrorReport(report)
            if (result.isFailure) {
                enqueuePending(context, report)
            } else {
                flushPendingReports(context)
            }
        }
    }

    fun flushPendingReports(context: Context) {
        scope.launch {
            val pending = synchronized(queueLock) { readPendingList(context) }
            if (pending.isEmpty()) return@launch
            val repo = ErrorReportRepository()
            val stillPending = mutableListOf<AppErrorReport>()
            for (item in pending) {
                val res = repo.submitErrorReport(item)
                if (res.isFailure) {
                    stillPending.add(item)
                }
            }
            synchronized(queueLock) {
                writePendingList(context, stillPending)
            }
        }
    }

    private fun enqueuePending(context: Context, report: AppErrorReport) {
        synchronized(queueLock) {
            val list = readPendingList(context).toMutableList()
            list.add(report)
            val trimmed = if (list.size > MAX_PENDING_REPORTS) list.takeLast(MAX_PENDING_REPORTS) else list
            writePendingList(context, trimmed)
        }
    }

    private fun readPendingList(context: Context): List<AppErrorReport> {
        return try {
            val file = File(context.filesDir, PENDING_FILE)
            if (!file.exists()) return emptyList()
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                AppErrorReport(
                    errorId = obj.optString("errorId"),
                    source = obj.optString("source", AppErrorReport.SOURCE_UI_ERROR),
                    userRole = obj.optString("userRole", AppErrorReport.ROLE_UNKNOWN),
                    busId = obj.optString("busId"),
                    routeId = obj.optString("routeId"),
                    screen = obj.optString("screen"),
                    summary = obj.optString("summary"),
                    stackTrace = obj.optString("stackTrace"),
                    appVersion = obj.optString("appVersion"),
                    deviceModel = obj.optString("deviceModel"),
                    androidVersion = obj.optString("androidVersion"),
                    isAutoReported = obj.optBoolean("isAutoReported", true),
                    userNote = obj.optString("userNote"),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    status = AppErrorReport.STATUS_NEW
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writePendingList(context: Context, list: List<AppErrorReport>) {
        try {
            val file = File(context.filesDir, PENDING_FILE)
            if (list.isEmpty()) {
                if (file.exists()) file.delete()
                return
            }
            val arr = JSONArray()
            list.forEach { r ->
                arr.put(JSONObject().apply {
                    put("errorId", r.errorId)
                    put("source", r.source)
                    put("userRole", r.userRole)
                    put("busId", r.busId)
                    put("routeId", r.routeId)
                    put("screen", r.screen)
                    put("summary", r.summary)
                    put("stackTrace", r.stackTrace)
                    put("appVersion", r.appVersion)
                    put("deviceModel", r.deviceModel)
                    put("androidVersion", r.androidVersion)
                    put("isAutoReported", r.isAutoReported)
                    put("userNote", r.userNote)
                    put("timestamp", r.timestamp)
                })
            }
            file.writeText(arr.toString())
        } catch (ignored: Exception) {}
    }
}
