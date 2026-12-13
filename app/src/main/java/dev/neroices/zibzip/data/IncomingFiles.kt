package dev.neroices.zibzip.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import dev.neroices.zibzip.domain.ProgressListener
import dev.neroices.zibzip.domain.ZibZipException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Copies files handed over by other apps into the cache so every viewer keeps working on real paths.
 */
object IncomingFiles {

    const val DIR = "incoming"
    private const val MAX_NAME_LENGTH = 120
    private const val HEAD_BYTES = 512
    private const val BUFFER_BYTES = 64 * 1024
    private const val MAX_AGE_MS = 24 * 60 * 60 * 1000L
    private const val FREE_SPACE_MARGIN = 64L * 1024 * 1024
    private const val SPACE_CHECK_BYTES = 8L * 1024 * 1024

    fun directory(context: Context): File = File(context.cacheDir, DIR)

    suspend fun import(
        context: Context,
        uri: Uri,
        progress: ProgressListener = ProgressListener.None,
    ): File = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val total = querySize(resolver, uri)
        val cacheRoot = directory(context).apply { mkdirs() }
        val free = cacheRoot.usableSpace
        if (total > 0 && total + FREE_SPACE_MARGIN > free) {
            throw ZibZipException.InsufficientSpace(total, free)
        }
        val input = resolver.openInputStream(uri) ?: throw IOException("No stream for $uri")
        input.use { stream ->
            val head = ByteArray(HEAD_BYTES)
            var headLength = 0
            while (headLength < head.size) {
                val read = stream.read(head, headLength, head.size - headLength)
                if (read <= 0) break
                headLength += read
            }
            val name = resolveName(
                rawName = queryDisplayName(resolver, uri)
                    ?: uri.takeIf { it.scheme == "file" }?.lastPathSegment,
                mime = resolver.getType(uri),
                head = head.copyOf(headLength),
            )
            val dir = File(directory(context), System.currentTimeMillis().toString()).apply { mkdirs() }
            val file = File(dir, name)
            try {
                file.outputStream().use { output ->
                    output.write(head, 0, headLength)
                    var done = headLength.toLong()
                    progress.onProgress(done, total, name)
                    val buffer = ByteArray(BUFFER_BYTES)
                    var lastReport = 0L
                    var sinceSpaceCheck = 0L
                    while (true) {
                        val read = stream.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        sinceSpaceCheck += read
                        if (sinceSpaceCheck >= SPACE_CHECK_BYTES) {
                            sinceSpaceCheck = 0L
                            val freeNow = cacheRoot.usableSpace
                            if (FREE_SPACE_MARGIN > freeNow) {
                                throw ZibZipException.InsufficientSpace(done, freeNow)
                            }
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastReport >= 100) {
                            lastReport = now
                            progress.onProgress(done, total, name)
                        }
                    }
                    progress.onProgress(done, if (total > 0) total else done, name)
                }
            } catch (t: Throwable) {
                file.delete()
                throw t
            }
            file
        }
    }

    fun prune(context: Context) {
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        directory(context).listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.deleteRecursively()
        }
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun querySize(resolver: ContentResolver, uri: Uri): Long = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L
        } ?: -1L
    }.getOrDefault(-1L)

    internal fun sanitizeName(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val base = trimmed.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = buildString {
            base.forEach { char ->
                append(if (char.isISOControl() || char in "/\\:*?\"<>|") '_' else char)
            }
        }.trim().trim('.')
        if (cleaned.isBlank()) return null
        return cleaned.take(MAX_NAME_LENGTH).trimEnd('.', ' ')
    }

    internal fun resolveName(rawName: String?, mime: String?, head: ByteArray): String {
        val base = sanitizeName(rawName) ?: "file"
        val extension = base.substringAfterLast('.', "").lowercase()
        if (extension.isNotEmpty() && extension != "bin") return base
        val sniffed = FileMagic.sniffExtension(head)
        if (sniffed == "elf" && extension == "bin") return base
        val resolved = sniffed ?: mimeExtension(mime) ?: return base
        val stem = if (extension == "bin") base.dropLast(4).trimEnd('.') else base
        return "$stem.$resolved"
    }

    private fun mimeExtension(mime: String?): String? {
        val normalized = mime?.substringBefore(';')?.trim()?.lowercase() ?: return null
        mimeExtensions[normalized]?.let { return it }
        val system = MimeTypeMap.getSingleton().getExtensionFromMimeType(normalized) ?: return null
        return system.lowercase().takeIf { it.matches(Regex("[a-z0-9]{1,8}")) }?.let {
            if (it == "jpeg") "jpg" else it
        }
    }

    private val mimeExtensions = mapOf(
        "application/zip" to "zip",
        "application/x-zip-compressed" to "zip",
        "application/x-7z-compressed" to "7z",
        "application/vnd.rar" to "rar",
        "application/x-rar-compressed" to "rar",
        "application/x-tar" to "tar",
        "application/gzip" to "gz",
        "application/x-gzip" to "gz",
        "application/x-bzip2" to "bz2",
        "application/x-xz" to "xz",
        "application/zstd" to "zst",
        "application/x-zstd" to "zst",
        "application/pdf" to "pdf",
        "text/plain" to "txt",
        "image/jpeg" to "jpg",
        "image/png" to "png",
        "image/gif" to "gif",
        "image/webp" to "webp",
        "image/heic" to "heic",
        "image/heif" to "heif",
        "video/mp4" to "mp4",
        "video/webm" to "webm",
        "video/x-matroska" to "mkv",
        "audio/mpeg" to "mp3",
        "audio/flac" to "flac",
        "audio/ogg" to "ogg",
        "audio/wav" to "wav",
        "audio/x-wav" to "wav",
        "audio/mp4" to "m4a",
    )
}
