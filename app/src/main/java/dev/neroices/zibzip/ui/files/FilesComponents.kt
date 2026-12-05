package dev.neroices.zibzip.ui.files

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.ZibzipApp
import dev.neroices.zibzip.data.AppSettings
import dev.neroices.zibzip.data.isShortcutPinned
import dev.neroices.zibzip.data.withToggledPinnedShortcut
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.ConflictPolicy
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.FileKind
import dev.neroices.zibzip.domain.StorageVolumeInfo
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.domain.itemsLabel
import dev.neroices.zibzip.ui.archive.CompressDialog
import dev.neroices.zibzip.ui.archive.ExtractDialog
import dev.neroices.zibzip.ui.components.ConfirmDialog
import dev.neroices.zibzip.ui.components.FileRow
import dev.neroices.zibzip.ui.components.NameDialog
import dev.neroices.zibzip.ui.components.SelectionBar
import dev.neroices.zibzip.ui.components.mouseDragScroll
import dev.neroices.zibzip.ui.shareFiles
import dev.neroices.zibzip.zibzipApp
import java.io.File

@Composable
internal fun StorageOverview(volumes: List<StorageVolumeInfo>, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val primary = remember { context.zibzipApp.storage.primaryRoot.path }
    val appSettings by context.zibzipApp.settings.settings.collectAsStateWithLifecycle()
    val shortcuts = remember(primary, appSettings.pinnedShortcuts) {
        buildQuickShortcuts(primaryRootPath = primary, pinnedPaths = appSettings.pinnedShortcuts)
    }
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .mouseDragScroll(listState),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = LocalFloatingBarClearance.current),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(
            items = volumes,
            key = { it.path },
            contentType = { false },
        ) { volume ->
            StorageVolumeCard(
                volume = volume,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                onClick = { onOpen(volume.path) },
            )
        }
        if (shortcuts.isNotEmpty()) {
            item {
                Text(
                    "Quick access",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
            items(
                items = shortcuts,
                key = { it.path },
                contentType = { true },
            ) { shortcut ->
                FileRow(
                    title = shortcut.title,
                    subtitle = if (shortcut.pinned) "Pinned shortcut" else "Internal storage",
                    kind = FileKind.Folder,
                    badge = "",
                    selected = false,
                    onClick = { onOpen(shortcut.path) },
                    onLongClick = {},
                    path = shortcut.path,
                )
            }
        }
    }
}

/** The floating action pill that replaces the navigation bar while items are selected. */
@Composable
fun FilesSelectionBar(vm: FilesViewModel, modifier: Modifier = Modifier) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val selected by remember(ui.selection, items) {
        derivedStateOf { items.filter { it.path in ui.selection } }
    }
    ItemsSelectionBar(
        selected = selected,
        onCopy = { vm.copySelection(cut = false) },
        onCut = { vm.copySelection(cut = true) },
        onShowDialog = vm::showDialog,
        modifier = modifier,
    )
}

@Composable
internal fun ItemsSelectionBar(
    selected: List<FileItem>,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onShowDialog: (FileDialog) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.zibzipApp
    val appSettings by app.settings.settings.collectAsStateWithLifecycle()
    val single = selected.singleOrNull()
    val singleDir = single?.takeIf { it.isDirectory }
    val singlePinned = singleDir != null && appSettings.isShortcutPinned(singleDir.path)

    SelectionBar(
        single = single != null,
        singleIsArchive = single != null && single.kind == FileKind.Archive,
        singleIsDirectory = singleDir != null,
        singlePinned = singlePinned,
        onCopy = onCopy,
        onCut = onCut,
        onDelete = { onShowDialog(FileDialog.Delete(selected)) },
        onCompress = { onShowDialog(FileDialog.Compress(selected)) },
        onShare = {
            val files = selected.filter { !it.isDirectory }
            if (files.isEmpty()) app.toast("Folders can't be shared. Compress them first.")
            else context.shareFiles(files.map { it.path })
        },
        onRename = { single?.let { onShowDialog(FileDialog.Rename(it)) } },
        onTogglePin = singleDir?.let { dir ->
            {
                app.settings.update { it.withToggledPinnedShortcut(dir.path) }
                app.toast(if (singlePinned) "Unpinned \"${dir.name}\"" else "Pinned \"${dir.name}\" to shortcuts")
            }
        },
        onDetails = { onShowDialog(FileDialog.Details(selected)) },
        onExtract = { single?.let { onShowDialog(FileDialog.Extract(it)) } },
        modifier = modifier,
    )
}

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
