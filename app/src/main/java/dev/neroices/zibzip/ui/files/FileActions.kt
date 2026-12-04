package dev.neroices.zibzip.ui.files

import android.content.Context
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.FileKind
import dev.neroices.zibzip.domain.FileTypes
import dev.neroices.zibzip.ui.installApk
import dev.neroices.zibzip.ui.openFile
import dev.neroices.zibzip.zibzipApp
import java.io.File

internal fun openFileItem(
    context: Context,
    item: FileItem,
    items: List<FileItem>,
    onOpenArchive: (String) -> Unit,
    onOpenImage: (List<String>, Int) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenText: (String, Boolean) -> Unit,
    onOpenPdf: (String) -> Unit,
    onOpenFolder: (String) -> Unit = {},
) {
    when {
        item.isDirectory -> onOpenFolder(item.path)
        item.name.endsWith(".apk", ignoreCase = true) -> context.installApk(item.path)
        item.kind == FileKind.Archive -> onOpenArchive(item.path)
        item.name.endsWith(".pdf", ignoreCase = true) -> onOpenPdf(item.path)
        item.kind == FileKind.Image -> {
            val imagePaths = items.filter { it.kind == FileKind.Image && !it.isDirectory }.map { it.path }
            val initialIndex = imagePaths.indexOf(item.path).coerceAtLeast(0)
            onOpenImage(imagePaths, initialIndex)
        }

        item.kind == FileKind.Video || FileTypes.isVideoFile(item.name) -> onOpenVideo(item.path)
        item.kind == FileKind.Audio || FileTypes.isAudioFile(item.name) -> {
            val audioPaths = items
                .filter { !it.isDirectory && (it.kind == FileKind.Audio || FileTypes.isAudioFile(it.name)) }
                .map { it.path }
            context.zibzipApp.audioPlayer.playFile(item.path, audioPaths)
        }

        item.kind == FileKind.Code ||
            FileTypes.isTextFile(item.name) ||
            FileTypes.isTextFile(File(item.path)) -> onOpenText(item.path, false)

        else -> context.openFile(item.path)
    }
}

internal fun suggestedArchiveName(items: List<FileItem>, fallbackDirName: String? = null): String = when {
    items.size == 1 && items[0].isDirectory -> items[0].name
    items.size == 1 -> items[0].name.substringBeforeLast('.', items[0].name)
    else -> fallbackDirName?.ifBlank { null } ?: "Archive"
}

internal fun extractDestination(archive: File, parent: File, target: ExtractTarget): File {
    val format = ArchiveFormat.detect(archive.name)
    val defaultFolderName = (format?.stripSuffix(archive.name) ?: archive.nameWithoutExtension).ifBlank { "Extracted" }
    return when (target) {
        ExtractTarget.SameFolder -> parent
        ExtractTarget.NamedFolder -> File(parent, defaultFolderName)
        is ExtractTarget.CustomFolder -> {
            val base = File(target.path)
            if (target.createSubfolder) File(base, defaultFolderName) else base
        }
    }
}
