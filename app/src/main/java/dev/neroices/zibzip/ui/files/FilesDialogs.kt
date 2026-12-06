package dev.neroices.zibzip.ui.files

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.neroices.zibzip.ZibzipApp
import dev.neroices.zibzip.data.AppSettings
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.ConflictPolicy
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.domain.itemsLabel
import dev.neroices.zibzip.ui.archive.CompressDialog
import dev.neroices.zibzip.ui.archive.ExtractDialog
import dev.neroices.zibzip.ui.components.ConfirmDialog
import dev.neroices.zibzip.ui.components.NameDialog
import dev.neroices.zibzip.zibzipApp
import java.io.File

@Composable
internal fun FilesDialogs(vm: FilesViewModel, dialog: FileDialog?, settings: AppSettings) {
    val app = LocalContext.current.zibzipApp
    FileDialogsHost(
        app = app,
        dialog = dialog,
        settings = settings,
        suggestedArchiveName = vm::suggestedArchiveName,
        onDismiss = vm::dismissDialog,
        onCreateFolder = vm::createFolder,
        onCreateFile = vm::createFile,
        onRename = vm::rename,
        onDelete = vm::delete,
        onCompress = vm::compress,
        onExtract = vm::extract,
        trashSheet = {
            TrashBottomSheet(
                vm = vm,
                onDismiss = vm::dismissDialog,
            )
        },
    )
}

@Composable
internal fun FileDialogsHost(
    app: ZibzipApp,
    dialog: FileDialog?,
    settings: AppSettings,
    suggestedArchiveName: (List<FileItem>) -> String,
    onDismiss: () -> Unit,
    onRename: (FileItem, String) -> Unit,
    onDelete: (List<FileItem>) -> Unit,
    onCompress: (List<FileItem>, String, ArchiveFormat, Int, String?, Boolean) -> Unit,
    onExtract: (FileItem, ExtractTarget, ConflictPolicy, String?, Boolean) -> Unit,
    onCreateFolder: (String) -> Unit = {},
    onCreateFile: (String) -> Unit = {},
    trashSheet: @Composable () -> Unit = {},
) {
    when (dialog) {
        null -> Unit
        FileDialog.NewFolder -> NameDialog("New folder", "", "Create", onDismiss, onCreateFolder)
        FileDialog.NewFile -> NameDialog("New file", "", "Create", onDismiss, onCreateFile)
        is FileDialog.Rename -> NameDialog(
            title = "Rename",
            initial = dialog.item.name,
            confirmLabel = "Rename",
            onDismiss = onDismiss,
            onConfirm = { onRename(dialog.item, it) },
            selectStem = !dialog.item.isDirectory,
        )

        is FileDialog.Delete -> {
            val useTrash = settings.useTrash && !dialog.items.any { app.trash.isInsideTrash(File(it.path)) }
            val totalBytes = dialog.items.sumOf { it.size }
            ConfirmDialog(
                title = if (useTrash) "Move ${itemsLabel(dialog.items.size)} to Trash?" else "Delete ${itemsLabel(dialog.items.size)}?",
                subtitle = "${formatSize(totalBytes)} in total",
                message = if (useTrash) "You can restore them from Trash." else "This can't be undone.",
                confirmLabel = if (useTrash) "Move to Trash" else "Delete",
                onDismiss = onDismiss,
                onConfirm = { onDelete(dialog.items) },
                items = dialog.items,
                isTrash = useTrash,
            )
        }

        is FileDialog.Details -> DetailsBottomSheet(
            items = dialog.items,
            folderStats = { path -> app.fileOps.folderStats(File(path)) },
            onDismiss = onDismiss,
            calculateSha256 = { path -> app.fileOps.sha256(File(path)) },
        )

        is FileDialog.Compress -> CompressDialog(
            items = dialog.items,
            suggestedName = suggestedArchiveName(dialog.items),
            initialKeepScreenOn = settings.keepScreenOn,
            onDismiss = onDismiss,
            onConfirm = { name, format, level, password, keepScreenOn ->
                onCompress(dialog.items, name, format, level, password, keepScreenOn)
            },
        )

        is FileDialog.Extract -> ExtractDialog(
            archiveName = dialog.archive.name,
            folderName = ArchiveFormat.detect(dialog.archive.name)?.stripSuffix(dialog.archive.name) ?: dialog.archive.name,
            selectionOnly = false,
            initialPath = File(dialog.archive.path).parent,
            initialKeepScreenOn = settings.keepScreenOn,
            onDismiss = onDismiss,
            onConfirm = { target, conflict, password, keepScreenOn ->
                onExtract(dialog.archive, target, conflict, password, keepScreenOn)
            },
        )

        FileDialog.Trash -> trashSheet()
    }
}
