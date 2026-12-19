package com.abutorab.routine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashReporterTest {

    @Test
    fun formatCrashReport_includesMetadataAndAllCauses() {
        val root = IllegalStateException("root failure")
        val top = RuntimeException("wrapper failure", root)

        val report = CrashReporter.formatCrashReport(
            timeText = "2026-12-18 10:00:00 BDT",
            versionName = "1.42",
            versionCode = 1042,
            androidVersion = "14 (API 34)",
            deviceModel = "Google Pixel 7",
            threadName = "main",
            throwable = top
        )

        assertTrue(report.contains("2026-12-18 10:00:00 BDT"))
        assertTrue(report.contains("1.42 (1042)"))
        assertTrue(report.contains("14 (API 34)"))
        assertTrue(report.contains("Google Pixel 7"))
        assertTrue(report.contains("Thread: main"))
        assertTrue(report.contains("RuntimeException: wrapper failure"))
        assertTrue(report.contains("Caused by: java.lang.IllegalStateException: root failure"))
    }

    @Test
    fun trimToTailBytes_keepsDataUnderLimitAndPreservesUtf8() {
        val maxBytes = 20 * 1024
        val small = "hello".toByteArray(Charsets.UTF_8)
        assertEquals("hello", CrashReporter.trimToTailBytes(small, maxBytes).toString(Charsets.UTF_8))

        val text = "বাংলা-entry-".repeat(2500)
        val raw = text.toByteArray(Charsets.UTF_8)
        assertTrue(raw.size > maxBytes)

        val trimmed = CrashReporter.trimToTailBytes(raw, maxBytes)
        assertTrue(trimmed.size <= maxBytes)
        val decoded = trimmed.toString(Charsets.UTF_8)
        assertTrue(decoded.endsWith("বাংলা-entry-"))
        assertTrue(!decoded.contains('\uFFFD'))
    }
}
