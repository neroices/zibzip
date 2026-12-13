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
            val actual = FileTypes.mimeFor(extension)?.let(FileTypes::normalizeMime)
            when {
                actual == null -> false
                mime.endsWith("/*") -> actual.startsWith(mime.removeSuffix("*"))
                else -> actual == FileTypes.normalizeMime(mime)
            }
        }
    }
}
