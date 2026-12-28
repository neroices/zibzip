package dev.neroices.zibzip.ui.files

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.R
import dev.neroices.zibzip.ZibZipApp
import dev.neroices.zibzip.data.AppSettings
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.ConflictPolicy
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.ProtectedStoragePaths
import dev.neroices.zibzip.domain.ZibZipException
import dev.neroices.zibzip.ui.components.NameDialog
import dev.neroices.zibzip.ui.fileops.ArchivePasswordSheet
import dev.neroices.zibzip.ui.fileops.CompressSheet
import dev.neroices.zibzip.ui.fileops.DeleteSheet
import dev.neroices.zibzip.ui.fileops.ExtractSheet
import dev.neroices.zibzip.ui.fileops.FileInfoSheet
import dev.neroices.zibzip.ui.fileops.FileOperationProgressHost
import dev.neroices.zibzip.zibZipApp
import kotlinx.coroutines.launch
import java.io.File

private data class PendingExtractRequest(
    val archive: FileItem,
    val destPath: String,
    val conflict: ConflictPolicy,
    val keepScreenOn: Boolean,
    val wrongPassword: Boolean = false,
)

@Composable
internal fun FilesDialogs(vm: FilesViewModel, dialog: FileDialog?, settings: AppSettings) {
    val app = LocalContext.current.zibZipApp
    val ui by vm.ui.collectAsStateWithLifecycle()
    FileDialogsHost(
        app = app,
        dialog = dialog,
        settings = settings,
        currentDirPath = ui.path,
        suggestedArchiveName = vm::suggestedArchiveName,
        onDismiss = vm::dismissDialog,
        onCreateFolder = vm::createFolder,
        onCreateFile = vm::createFile,
        onRename = vm::rename,
        onDelete = { items, permanent -> vm.delete(items, permanent) },
        onCompress = { items, name, destDirPath, format, level, password, hideNames, deleteSources, keepScreenOn ->
            vm.compress(
                items = items,
                baseName = name,
                format = format,
                level = level,
                password = password,
                keepScreenOn = keepScreenOn,
                destDirPath = destDirPath,
                encryptHeader = hideNames,
                deleteSources = deleteSources,
            )
        },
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
    onDelete: (List<FileItem>, Boolean) -> Unit,
    onCompress: (
        items: List<FileItem>,
        name: String,
        destDirPath: String,
        format: ArchiveFormat,
        level: Int,
        password: String?,
        hideFileNames: Boolean,
        deleteSources: Boolean,
        keepScreenOn: Boolean,
    ) -> Unit,
    onExtract: (FileItem, String, ConflictPolicy, String?, Boolean) -> Unit,
    currentDirPath: String? = null,
    onCreateFolder: (String) -> Unit = {},
    onCreateFile: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var pendingPasswordExtract by remember { mutableStateOf<PendingExtractRequest?>(null) }
    var lastExtractAttempt by remember { mutableStateOf<PendingExtractRequest?>(null) }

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
            val mustBePermanent = dialog.items.any { item ->
                app.trash.isInsideTrash(File(item.path)) ||
                    ProtectedStoragePaths.isRestrictedAndroidPath(item.path)
            }
            DeleteSheet(
                items = dialog.items,
                mustDeletePermanently = mustBePermanent,
                defaultPermanent = !settings.useTrash,
                folderStats = { path -> app.fileOps.folderStats(File(path)) },
                onDismiss = onDismiss,
                onConfirm = { permanent -> onDelete(dialog.items, permanent) },
            )
        }

        is FileDialog.Details -> FileInfoSheet(
            items = dialog.items,
            folderStats = { path -> app.fileOps.folderStats(File(path)) },
            calculateSha256 = { path -> app.fileOps.sha256(File(path)) },
            onDismiss = onDismiss,
        )

        is FileDialog.Compress -> {
            val initialDest = currentDirPath
                ?: dialog.items.firstOrNull()?.let { File(it.path).parent }
                ?: app.storage.primaryRoot.path
            CompressSheet(
                items = dialog.items,
                suggestedBaseName = suggestedArchiveName(dialog.items),
                initialDestPath = initialDest,
                initialFormat = settings.compressFormat,
                initialLevel = settings.compressLevel,
                initialKeepScreenOn = settings.keepScreenOn,
                onDismiss = onDismiss,
                onConfirm = { name, destDirPath, format, level, password, hideFileNames, deleteSources, keepScreenOn ->
                    onCompress(
                        dialog.items,
                        name,
                        destDirPath,
                        format,
                        level,
                        password,
                        hideFileNames,
                        deleteSources,
                        keepScreenOn,
                    )
                },
            )
        }

        is FileDialog.Extract -> {
            val folderName = (ArchiveFormat.detect(dialog.archive.name)?.stripSuffix(dialog.archive.name)
                ?: File(dialog.archive.name).nameWithoutExtension)
                .ifBlank { stringResource(R.string.archive_default_extract_folder) }
            val baseDir = File(dialog.archive.path).parent ?: app.storage.primaryRoot.path
            ExtractSheet(
                archiveName = dialog.archive.name,
                folderName = folderName,
                archiveSizeBytes = dialog.archive.size,
                baseDirPath = baseDir,
                selectionOnly = false,
                initialKeepScreenOn = settings.keepScreenOn,
                onDismiss = onDismiss,
                onConfirm = { destPath, conflict, keepScreenOn ->
                    val request = PendingExtractRequest(dialog.archive, destPath, conflict, keepScreenOn)
                    onDismiss()
                    scope.launch {
                        val needsPassword = app.archives.requiresPassword(File(dialog.archive.path))
                        if (needsPassword) {
                            pendingPasswordExtract = request
                        } else {
                            lastExtractAttempt = request
                            onExtract(dialog.archive, destPath, conflict, null, keepScreenOn)
                        }
                    }
                },
            )
        }
    }

    pendingPasswordExtract?.let { request ->
        ArchivePasswordSheet(
            archiveName = request.archive.name,
            wrongPassword = request.wrongPassword,
            confirmLabel = stringResource(R.string.action_extract),
            onDismiss = { pendingPasswordExtract = null },
            onConfirm = { password ->
                pendingPasswordExtract = null
                lastExtractAttempt = request.copy(wrongPassword = false)
                onExtract(request.archive, request.destPath, request.conflict, password, request.keepScreenOn)
            },
        )
    }

    FileOperationProgressHost(
        app = app,
        priority = 0,
        onRetryPassword = { error ->
            val attempt = lastExtractAttempt
            if (attempt != null && (error is ZibZipException.PasswordRequired || error is ZibZipException.WrongPassword)) {
                pendingPasswordExtract = attempt.copy(wrongPassword = error is ZibZipException.WrongPassword)
                true
            } else {
                false
            }
        },
    )
}
