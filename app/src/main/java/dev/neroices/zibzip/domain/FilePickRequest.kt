package dev.neroices.zibzip.domain

import androidx.compose.runtime.Immutable

/** A file-picker request from another app (`ACTION_GET_CONTENT`). */
@Immutable
data class FilePickRequest(
    val mimeTypes: List<String>,
    val allowMultiple: Boolean,
) {
    val isConstrained: Boolean = mimeTypes.none { it == "*/*" }

    fun accepts(item: FileItem): Boolean {
        if (item.isDirectory || !isConstrained) return true
        val extension = item.name.substringAfterLast('.', "").lowercase()
        return mimeTypes.any { mime -> matches(mime, item, extension) }
    }

    /** Folders stay navigable but can never be handed back to the caller. */
    fun canSelect(item: FileItem): Boolean = !item.isDirectory && accepts(item)

    private fun matches(mime: String, item: FileItem, extension: String): Boolean = when (mime) {
        "image/*" -> item.kind == FileKind.Image
        "video/*" -> item.kind == FileKind.Video
        "audio/*" -> item.kind == FileKind.Audio
        "text/*" -> item.kind == FileKind.Code || FileTypes.isTextFile(item.name)
        "application/octet-stream" -> true
        else -> {
            val actual = extensionMimes[extension]?.let(::normalize)
            when {
                actual == null -> false
                mime.endsWith("/*") -> actual.startsWith(mime.removeSuffix("*"))
                else -> actual == normalize(mime)
            }
        }
    }

    private fun normalize(mime: String): String = when (mime) {
        "application/x-zip-compressed" -> "application/zip"
        "application/x-rar-compressed" -> "application/vnd.rar"
        "application/x-gzip" -> "application/gzip"
        "application/x-zstd" -> "application/zstd"
        "image/jpg" -> "image/jpeg"
        "audio/x-wav" -> "audio/wav"
        else -> mime
    }

    private companion object {
        val extensionMimes = mapOf(
            "jpg" to "image/jpeg",
            "jpeg" to "image/jpeg",
            "png" to "image/png",
            "gif" to "image/gif",
            "webp" to "image/webp",
            "bmp" to "image/bmp",
            "heic" to "image/heic",
            "heif" to "image/heif",
            "svg" to "image/svg+xml",
            "avif" to "image/avif",
            "mp4" to "video/mp4",
            "mkv" to "video/x-matroska",
            "webm" to "video/webm",
            "avi" to "video/x-msvideo",
            "mov" to "video/quicktime",
            "3gp" to "video/3gpp",
            "m4v" to "video/x-m4v",
            "mp3" to "audio/mpeg",
            "flac" to "audio/flac",
            "wav" to "audio/wav",
            "ogg" to "audio/ogg",
            "m4a" to "audio/mp4",
            "aac" to "audio/aac",
            "opus" to "audio/opus",
            "amr" to "audio/amr",
            "pdf" to "application/pdf",
            "txt" to "text/plain",
            "log" to "text/plain",
            "md" to "text/markdown",
            "csv" to "text/csv",
            "json" to "application/json",
            "xml" to "application/xml",
            "html" to "text/html",
            "zip" to "application/zip",
            "7z" to "application/x-7z-compressed",
            "rar" to "application/vnd.rar",
            "tar" to "application/x-tar",
            "gz" to "application/gzip",
            "bz2" to "application/x-bzip2",
            "xz" to "application/x-xz",
            "zst" to "application/zstd",
            "apk" to "application/vnd.android.package-archive",
        )
    }
}
