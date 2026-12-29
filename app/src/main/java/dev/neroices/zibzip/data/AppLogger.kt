package dev.neroices.zibzip.data

import android.os.Process
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object AppLogger {
    internal const val MAX_ENTRIES = 400
    private const val MAX_LOG_FILE_BYTES = 256L * 1024L
    private const val LOGS_DIR_NAME = "logs"
    private const val CURRENT_LOG_FILE = "current.log"
    private const val PREVIOUS_LOG_FILE = "previous.log"

    private val buffer = ArrayDeque<String>(MAX_ENTRIES)
    private val lock = Any()
    private val formatter = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss.SSS")
    private val ioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "zibzip-logger").apply { isDaemon = true }
    }

    @Volatile
    private var logsDir: File? = null

    private val pathRegex = Regex(
        """(?:/storage/emulated/\d+/Android/(?:data|obb)/[^/\s:,)\]"']+/[^\s:,)\]"']*""" +
            """|/storage/emulated/\d+/[^\s:,)\]"']*""" +
            """|/storage/[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}/[^\s:,)\]"']*""" +
            """|/data/user/\d+/[^/\s:,)\]"']+/(?:cache|files)/[^\s:,)\]"']*)""",
    )

    private val compoundExtensions = listOf(".tar.gz", ".tar.bz2", ".tar.xz", ".tar.zst")

    fun init(filesDir: File) {
        val dir = File(filesDir, LOGS_DIR_NAME)
        logsDir = dir
        ioExecutor.execute {
            try {
                dir.mkdirs()
                val current = File(dir, CURRENT_LOG_FILE)
                val previous = File(dir, PREVIOUS_LOG_FILE)
                if (current.isFile && current.length() > 0L) {
                    if (previous.exists()) previous.delete()
                    current.renameTo(previous)
                }
            } catch (_: Exception) {}
        }
    }

    fun log(message: String, throwable: Throwable? = null, level: Char = if (throwable != null) 'E' else 'I') {
        val timestamp = runCatching { LocalDateTime.now().format(formatter) }.getOrDefault("00-00 00:00:00.000")
        val pid = runCatching { Process.myPid() }.getOrDefault(0)
        val tid = runCatching { Process.myTid() }.getOrDefault(0)
        val pidStr = pid.toString().padStart(5)
        val tidStr = tid.toString().padStart(5)
        val prefix = "$timestamp $pidStr $tidStr $level zibzip  : "

        val entry = buildString {
            append(prefix).append(message)
            if (throwable != null) {
                append('\n')
                append(throwable.stackTraceToString().trimEnd())
            }
        }
        synchronized(lock) {
            if (buffer.size >= MAX_ENTRIES) {
                buffer.removeFirst()
            }
            buffer.addLast(entry)
        }
        val dir = logsDir ?: return
        ioExecutor.execute {
            try {
                dir.mkdirs()
                val current = File(dir, CURRENT_LOG_FILE)
                if (current.isFile && current.length() > MAX_LOG_FILE_BYTES) {
                    val previous = File(dir, PREVIOUS_LOG_FILE)
                    if (previous.exists()) previous.delete()
                    current.renameTo(previous)
                }
                current.appendText(entry + "\n")
            } catch (_: Exception) {}
        }
    }

    fun flush(timeoutMs: Long = 500L) {
        try {
            ioExecutor.submit {}.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {}
    }

    fun getRecentLogs(): List<String> {
        synchronized(lock) {
            return buffer.toList()
        }
    }

    fun getPreviousSessionLogs(maxLines: Int = 150): List<String> {
        val dir = logsDir ?: return emptyList()
        val previous = File(dir, PREVIOUS_LOG_FILE)
        if (!previous.isFile || previous.length() == 0L) return emptyList()
        return runCatching {
            val lines = previous.readLines()
            if (lines.size <= maxLines) lines else lines.takeLast(maxLines)
        }.getOrDefault(emptyList())
    }

    fun redactPaths(text: String): String {
        return pathRegex.replace(text) { match ->
            redactSinglePath(match.value)
        }
    }

    private fun redactSinglePath(path: String): String {
        val ext = extractExtension(path)
        return when {
            path.contains("/Android/data/") -> {
                val pkg = path.substringAfter("/Android/data/").substringBefore('/')
                "<android_data>/$pkg/<redacted>$ext"
            }
            path.contains("/Android/obb/") -> {
                val pkg = path.substringAfter("/Android/obb/").substringBefore('/')
                "<android_obb>/$pkg/<redacted>$ext"
            }
            path.startsWith("/storage/emulated/") -> "<internal>/<redacted>$ext"
            path.startsWith("/storage/") -> "<sd>/<redacted>$ext"
            path.contains("/cache/") -> "<app_cache>/<redacted>$ext"
            path.contains("/files/") -> "<app_files>/<redacted>$ext"
            else -> "<redacted>$ext"
        }
    }

    private fun extractExtension(path: String): String {
        val name = path.substringAfterLast('/')
        if (name.isEmpty() || !name.contains('.')) return ""
        val lower = name.lowercase()
        compoundExtensions.firstOrNull { lower.endsWith(it) }?.let { return it }
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.lastIndex) return ""
        val candidate = name.substring(dot)
        return if (candidate.length <= 10 && candidate.drop(1).all { it.isLetterOrDigit() }) {
            candidate.lowercase()
        } else {
            ""
        }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
        }
    }

    internal fun resetForTest() {
        flush()
        clear()
        logsDir = null
    }
}
