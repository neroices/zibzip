package dev.neroices.zibzip.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CrashReportManagerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @After
    fun tearDown() {
        AppLogger.resetForTest()
    }

    @Test
    fun getPendingCrashReport_returnsNullWhenFileDoesNotExist() {
        val dir = tmp.newFolder()
        assertNull(CrashReportManager.getPendingCrashReport(dir))
    }

    @Test
    fun getPendingCrashReport_returnsContentAndClears() {
        val dir = tmp.newFolder()
        val crashFile = File(dir, "last_crash.txt")
        crashFile.writeText("sample crash report")

        val report = CrashReportManager.getPendingCrashReport(dir)
        assertEquals("sample crash report", report)

        CrashReportManager.clearPendingCrashReport(dir)
        assertFalse(crashFile.exists())
        assertNull(CrashReportManager.getPendingCrashReport(dir))
    }

    @Test
    fun buildCrashReport_containsDiagnosticsAndStackTrace() {
        val diagnostics = "--------- system\nOS : Linux"
        val exception = IllegalStateException("Test crash message")

        val report = CrashReportManager.buildCrashReport(diagnostics, exception, "worker-1")

        assertTrue(report.contains("--------- crash"))
        assertTrue(report.contains("FATAL EXCEPTION: worker-1"))
        assertTrue(report.contains("OS : Linux"))
        assertTrue(report.contains("IllegalStateException: Test crash message"))
        assertTrue(report.contains("CrashReportManagerTest"))
    }

    @Test
    fun appLogger_recordsAndTruncatesToMaxEntries() {
        AppLogger.clear()
        repeat(AppLogger.MAX_ENTRIES + 25) { i ->
            AppLogger.log("Log event $i")
        }

        val logs = AppLogger.getRecentLogs()
        assertEquals(AppLogger.MAX_ENTRIES, logs.size)
        assertTrue(logs.first().contains("Log event 25"))
        assertTrue(logs.last().contains("Log event ${AppLogger.MAX_ENTRIES + 24}"))
    }

    @Test
    fun appLogger_persistsAndRotatesPreviousSessionLogs() {
        val filesDir = tmp.newFolder()
        AppLogger.init(filesDir)
        AppLogger.log("first session event")
        AppLogger.flush()

        AppLogger.init(filesDir)
        AppLogger.flush()
        val prev = AppLogger.getPreviousSessionLogs()
        assertTrue(prev.any { it.contains("first session event") })
    }

    @Test
    fun appLogger_redactPathsHidesNamesWhileKeepingStorageAndExtension() {
        val raw = buildString {
            appendLine("Failed opening /storage/emulated/0/Download/SecretTax2026.tar.zst")
            appendLine("Shizuku error on /storage/emulated/0/Android/data/com.example.app/files/private.7z")
            appendLine("SD card read /storage/1A2B-3C4D/DCIM/Camera/IMG_9999.jpg failed")
        }
        val redacted = AppLogger.redactPaths(raw)
        assertFalse(redacted.contains("SecretTax2026"))
        assertFalse(redacted.contains("private.7z"))
        assertFalse(redacted.contains("IMG_9999"))
        assertTrue(redacted.contains("<internal>/<redacted>.tar.zst"))
        assertTrue(redacted.contains("<android_data>/com.example.app/<redacted>.7z"))
        assertTrue(redacted.contains("<sd>/<redacted>.jpg"))
    }

    @Test
    fun buildGitHubIssueUrl_prefillsBugReportFields() {
        val url = CrashReportManager.buildGitHubIssueUrl()
        assertTrue(url.startsWith("https://github.com/neroices/zibzip/issues/new?template=bug_report.yml"))
        assertTrue(url.contains("&version="))
        assertTrue(url.contains("&android="))
    }

    @Test
    fun getLogFileName_matchesExpectedPattern() {
        val fileName = CrashReportManager.getLogFileName()
        assertTrue(fileName.startsWith("zibzip-log-"))
        assertTrue(fileName.endsWith(".txt"))
        val datePart = fileName.removePrefix("zibzip-log-").removeSuffix(".txt")
        assertEquals(8, datePart.length)
        assertTrue(datePart.all { it.isDigit() })
    }
}
