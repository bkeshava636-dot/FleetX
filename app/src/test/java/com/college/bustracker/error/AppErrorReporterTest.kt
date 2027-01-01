package com.college.bustracker.error

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppErrorReporterTest {

    @Test
    fun deduplicatesIdenticalSignaturesWithinCooldown() {
        val sig = "UI_ERROR|Track|TestException_${System.nanoTime()}"
        assertTrue(AppErrorReporter.shouldReportSignature(sig, nowMs = 10_000L))
        assertFalse(AppErrorReporter.shouldReportSignature(sig, nowMs = 20_000L))
        assertTrue(AppErrorReporter.shouldReportSignature(sig, nowMs = 10_000L + 5 * 60_000L + 1L))
    }

    @Test
    fun sanitizeUserMessageHidesTechnicalDetails() {
        val msg = AppErrorReporter.sanitizeUserMessage()
        assertFalse(msg.contains("Exception"))
        assertFalse(msg.contains("Stack"))
        assertTrue(msg.contains("Admin"))
    }

    @Test
    fun clipboardFormatIncludesSummaryAndStackTrace() {
        val report = AppErrorReport(
            errorId = "err-123",
            source = AppErrorReport.SOURCE_CRASH,
            userRole = AppErrorReport.ROLE_DRIVER,
            busId = "BUS-16",
            screen = "DriverConsole",
            summary = "NullPointerException at line 42",
            stackTrace = "java.lang.NullPointerException\n\tat Foo.bar(Foo.kt:42)",
            appVersion = "1.0.59 (10059)",
            deviceModel = "Samsung SM-A52",
            androidVersion = "14"
        )
        val text = report.formatForClipboard()
        assertTrue(text.contains("err-123"))
        assertTrue(text.contains("NullPointerException at line 42"))
        assertTrue(text.contains("at Foo.bar(Foo.kt:42)"))
        assertTrue(text.contains("BUS-16"))
    }
}
