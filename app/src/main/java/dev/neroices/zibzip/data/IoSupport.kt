package dev.neroices.zibzip.data

import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.ZibZipException
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption

internal object IoSupport {

    private fun exists(file: File) = Files.exists(file.toPath(), LinkOption.NOFOLLOW_LINKS)

    private fun splitUniqueName(name: String): Pair<String, String> {
        val format = ArchiveFormat.detect(name)
        if (format != null) {
            val lower = name.lowercase()
            val suffix = format.suffixes.filter { lower.endsWith(it) }.maxBy { it.length }
            return name.dropLast(suffix.length) to name.takeLast(suffix.length)
        }
        val dot = name.lastIndexOf('.')
        return if (dot > 0) {
            name.substring(0, dot) to name.substring(dot)
        } else {
            name to ""
        }
    }

    /** "name (1).ext", "name (2).ext", ... until a free name is found. */
    fun uniqueChild(dir: File, name: String, reserved: Set<String> = emptySet()): File {
        var candidate = File(dir, name)
        if (!exists(candidate) && candidate.name !in reserved) return candidate
        val (base, ext) = splitUniqueName(name)
        var i = 1
        while (true) {
            candidate = File(dir, "$base ($i)$ext")
            if (!exists(candidate) && candidate.name !in reserved) return candidate
            i++
        }
    }

    suspend fun uniqueChildAsync(
        dir: File,
        name: String,
        reserved: Set<String> = emptySet(),
        existsCheck: suspend (File) -> Boolean,
    ): File {
        var candidate = File(dir, name)
        if (candidate.name !in reserved && !existsCheck(candidate)) return candidate
        val (base, ext) = splitUniqueName(name)
        var i = 1
        while (true) {
            candidate = File(dir, "$base ($i)$ext")
            if (candidate.name !in reserved && !existsCheck(candidate)) return candidate
            i++
        }
    }

    fun validateName(name: String) {
        val bad = name.isBlank() || name == "." || name == ".." || name.contains('/') ||
            name.contains('\u0000') || name.toByteArray().size > 255
        if (bad) throw ZibZipException.InvalidName(name)
    }

    /** Maps low-level failures to typed [ZibZipException]s. Cancellation passes through untouched. */
    fun mapIo(e: Throwable, path: String): Throwable {
        if (e is CancellationException || e is ZibZipException) return e
        if (e.message?.contains("cancel", ignoreCase = true) == true) {
            return CancellationException("Operation cancelled", e)
        }
        return when (e) {
            is SecurityException -> ZibZipException.PermissionDenied(path)
            is java.nio.file.AccessDeniedException -> ZibZipException.PermissionDenied(path)
            is java.nio.file.NoSuchFileException -> ZibZipException.NotFound(path)
            is FileNotFoundException ->
                if (isPermissionMessage(e.message)) ZibZipException.PermissionDenied(path) else ZibZipException.NotFound(path)
            is IOException -> {
                val m = e.message.orEmpty()
                when {
                    "ENOSPC" in m || "No space left" in m -> ZibZipException.InsufficientSpace(-1, 0)
                    isPermissionMessage(m) -> ZibZipException.PermissionDenied(path)
                    "EROFS" in m || "Read-only file system" in m -> ZibZipException.Io("The destination is read-only", e)
                    else -> ZibZipException.Io(m.ifBlank { "I/O error" }, e)
                }
            }
            else -> e
        }
    }

    private fun isPermissionMessage(m: String?): Boolean {
        val s = m.orEmpty()
        return "EACCES" in s || "Permission denied" in s || "EPERM" in s || "Operation not permitted" in s
    }
}
