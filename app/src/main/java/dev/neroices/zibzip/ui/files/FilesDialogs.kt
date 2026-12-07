package dev.neroices.zibzip.ui.files

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.neroices.zibzip.R
import dev.neroices.zibzip.ZibZipApp
import dev.neroices.zibzip.data.AppSettings
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.ConflictPolicy
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.archive.CompressDialog
import dev.neroices.zibzip.ui.archive.ExtractDialog
import dev.neroices.zibzip.ui.components.ConfirmDialog
import dev.neroices.zibzip.ui.components.NameDialog
import dev.neroices.zibzip.zibZipApp
import java.io.File

@Composable
internal fun FilesDialogs(vm: FilesViewModel, dialog: FileDialog?, settings: AppSettings) {
    val app = LocalContext.current.zibZipApp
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
    )
}

@Composable
internal fun FileDialogsHost(
    app: ZibZipApp,
    dialog: FileDialog?,
    settings: AppSettings,
    suggestedArchiveName: (List<FileItem>) -> String,
    onDismiss: () -> Unit,
    onRename: (FileItem, String) -> Unit,
    onDelete: (List<FileItem>) -> Unit,
    onCompress: (List<FileItem>, String, ArchiveFormat, Int, String?, Boolean) -> Unit,
    onExtract: (FileItem, String, ConflictPolicy, String?, Boolean) -> Unit,
    onCreateFolder: (String) -> Unit = {},
    onCreateFile: (String) -> Unit = {},
) {
    when (dialog) {
        null -> Unit
        FileDialog.NewFolder -> NameDialog(
            title = stringResource(R.string.action_new_folder),
            initial = "",
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = onDismiss,
            onConfirm = onCreateFolder,
            subtitle = stringResource(R.string.dialog_new_folder_hint),
            icon = Icons.Rounded.CreateNewFolder,
        )
        FileDialog.NewFile -> NameDialog(
            title = stringResource(R.string.action_new_file),
            initial = "",
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = onDismiss,
            onConfirm = onCreateFile,
            subtitle = stringResource(R.string.dialog_new_file_hint),
            icon = Icons.AutoMirrored.Rounded.NoteAdd,
        )
        is FileDialog.Rename -> NameDialog(
            title = stringResource(R.string.action_rename),
            initial = dialog.item.name,
            confirmLabel = stringResource(R.string.action_rename),
            onDismiss = onDismiss,
            onConfirm = { onRename(dialog.item, it) },
            selectStem = !dialog.item.isDirectory,
            subtitle = stringResource(R.string.dialog_rename_hint),
            icon = Icons.Rounded.DriveFileRenameOutline,
        )

        is FileDialog.Delete -> {
            val useTrash = settings.useTrash && !dialog.items.any { app.trash.isInsideTrash(File(it.path)) }
            val totalBytes = dialog.items.sumOf { it.size }
            ConfirmDialog(
                title = pluralStringResource(
                    if (useTrash) R.plurals.dialog_move_trash_title else R.plurals.dialog_delete_items_title,
                    dialog.items.size,
                    dialog.items.size,
                ),
                subtitle = stringResource(R.string.dialog_total_size, formatSize(totalBytes)),
                message = stringResource(if (useTrash) R.string.dialog_restore_message else R.string.dialog_delete_irreversible),
                confirmLabel = stringResource(if (useTrash) R.string.action_move_to_trash else R.string.action_delete),
                onDismiss = onDismiss,
                onConfirm = { onDelete(dialog.items) },
                destructive = !useTrash,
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
            onConfirm = { destPath, conflict, password, keepScreenOn ->
                onExtract(dialog.archive, destPath, conflict, password, keepScreenOn)
            },
        )
    }
}
