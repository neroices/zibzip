package dev.neroices.zibzip.data

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import dev.neroices.zibzip.BuildConfig
import dev.neroices.zibzip.ZibZipApp
import dev.neroices.zibzip.domain.formatSize
import java.io.File
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object CrashReportManager {
    private const val CRASH_FILE_NAME = "last_crash.txt"
    private const val ISSUES_BASE_URL = "https://github.com/neroices/zibzip/issues/new"
    private const val BUG_REPORT_TEMPLATE = "bug_report.yml"

    @Volatile
    private var appContext: Context? = null

    fun getLogFileName(): String {
        val date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        return "zibzip-log-$date.txt"
    }

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        AppLogger.init(app.filesDir)
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                AppLogger.flush(300L)
                val report = buildCrashReport(buildDiagnostics(app), throwable, thread.name)
                File(app.filesDir, CRASH_FILE_NAME).writeText(report)
            } catch (_: Throwable) {
                // Ensure handler failures never block process termination.
            } finally {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun getPendingCrashReport(context: Context): String? = getPendingCrashReport(context.filesDir)

    fun getPendingCrashReport(filesDir: File): String? {
        val file = File(filesDir, CRASH_FILE_NAME)
        return if (file.exists() && file.length() > 0) {
            runCatching { file.readText() }.getOrNull()
        } else {
            null
        }
    }

    fun clearPendingCrashReport(context: Context) = clearPendingCrashReport(context.filesDir)

    fun clearPendingCrashReport(filesDir: File) {
        try {
            File(filesDir, CRASH_FILE_NAME).delete()
        } catch (_: SecurityException) {
            // Best-effort cleanup
        }
    }

    fun buildGitHubIssueUrl(): String {
        val version = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
        val androidInfo = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}"
        val encodedVersion = URLEncoder.encode(version, "UTF-8")
        val encodedAndroid = URLEncoder.encode(androidInfo, "UTF-8")
        return "$ISSUES_BASE_URL?template=$BUG_REPORT_TEMPLATE&version=$encodedVersion&android=$encodedAndroid"
    }

    fun buildDiagnostics(context: Context? = appContext): String {
        val buildType = if (BuildConfig.DEBUG) "debug" else "release"
        val timestamp = Instant.now().toString()
        val runtime = Runtime.getRuntime()
        val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
        val maxMb = runtime.maxMemory() / (1024L * 1024L)

        return buildString {
            appendLine("--------- system")
            appendLine("Application: ${BuildConfig.APPLICATION_ID} v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) [$buildType]")
            appendLine("Android OS : Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device     : ${Build.MANUFACTURER} ${Build.MODEL} (${Build.PRODUCT})")
            appendLine("ABIs       : ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("Locale     : ${Locale.getDefault().toLanguageTag()}")
            appendLine("Memory     : heap ${usedMb}MB / ${maxMb}MB")
            if (context != null) {
                val allFiles = runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
                val freeInternal = runCatching {
                    val stat = StatFs(Environment.getExternalStorageDirectory().path)
                    formatSize(stat.availableBytes)
                }.getOrDefault("unknown")
                appendLine("Storage    : allFilesAccess=$allFiles, free=$freeInternal")
                val app = context.applicationContext as? ZibZipApp
                if (app != null) {
                    val settings = app.settings.settings.value
                    appendLine("Shizuku    : ${app.shizuku.status.value}")
                    appendLine(
                        "Settings   : theme=${settings.theme}, dynamic=${settings.dynamicColor}, " +
                            "blur=${settings.blur}, layout=${settings.folderLayout}, " +
                            "trash=${settings.useTrash}, hidden=${settings.showHidden}",
                    )
                }
            }
            append("Timestamp  : $timestamp")
        }
    }

    fun buildCrashReport(throwable: Throwable): String {
        return buildCrashReport(buildDiagnostics(), throwable, Thread.currentThread().name)
    }

    fun buildCrashReport(
        diagnostics: String,
        throwable: Throwable,
        threadName: String = Thread.currentThread().name,
    ): String {
        val stackTrace = throwable.stackTraceToString().trimEnd()
        val recentLogs = AppLogger.getRecentLogs()
        val eventsSection = if (recentLogs.isEmpty()) {
            ""
        } else {
            "\n--------- events\n" + recentLogs.joinToString("\n")
        }
        return """
            $diagnostics
            --------- crash
            FATAL EXCEPTION: $threadName
            Process: ${BuildConfig.APPLICATION_ID}
            $stackTrace$eventsSection
        """.trimIndent()
    }

    fun buildFullDiagnosticReport(
        context: Context? = appContext,
        redactPaths: Boolean = true,
    ): String {
        val diagnostics = buildDiagnostics(context)
        val exits = if (context != null) collectProcessExitReasons(context) else emptyList()
        val prevLogs = AppLogger.getPreviousSessionLogs()
        val recentLogs = AppLogger.getRecentLogs()
        val raw = buildString {
            append(diagnostics)
            if (exits.isNotEmpty()) {
                append("\n--------- process exits\n")
                exits.forEach { appendLine(it) }
            }
            if (prevLogs.isNotEmpty()) {
                append("\n--------- previous session\n")
                prevLogs.forEach { appendLine(it) }
            }
            append("\n--------- events\n")
            if (recentLogs.isEmpty()) {
                append("(no recent events recorded)\n")
            } else {
                recentLogs.forEach { appendLine(it) }
            }
        }
        return if (redactPaths) AppLogger.redactPaths(raw) else raw
    }

    private fun collectProcessExitReasons(context: Context): List<String> {
        return runCatching {
            val am = context.getSystemService(ActivityManager::class.java) ?: return emptyList()
            am.getHistoricalProcessExitReasons(context.packageName, 0, 5)
                .filter { info ->
                    info.reason == ApplicationExitInfo.REASON_CRASH ||
                        info.reason == ApplicationExitInfo.REASON_CRASH_NATIVE ||
                        info.reason == ApplicationExitInfo.REASON_ANR ||
                        info.reason == ApplicationExitInfo.REASON_LOW_MEMORY ||
                        info.reason == ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE
                }
                .map { info ->
                    val time = Instant.ofEpochMilli(info.timestamp).toString()
                    val reason = exitReasonLabel(info.reason)
                    val desc = info.description?.take(200).orEmpty()
                    if (desc.isNotEmpty()) "$time $reason (status=${info.status}): $desc"
                    else "$time $reason (status=${info.status})"
                }
        }.getOrDefault(emptyList())
    }

    private fun exitReasonLabel(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
        else -> "REASON_$reason"
    }
}
