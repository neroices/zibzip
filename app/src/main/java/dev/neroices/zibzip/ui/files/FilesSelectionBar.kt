package dev.neroices.zibzip.ui.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.isShortcutPinned
import dev.neroices.zibzip.data.withToggledPinnedShortcut
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.ui.components.FilesActionBar
import dev.neroices.zibzip.ui.components.SelectionBar
import dev.neroices.zibzip.ui.openFileWith
import dev.neroices.zibzip.ui.shareFiles
import dev.neroices.zibzip.zibZipApp
import java.io.File

@Composable
internal fun FilesWorkspaceActionBar(
    vm: FilesViewModel,
    onOpenFile: () -> Unit,
    onPickPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val app = context.zibZipApp
    val ui by vm.ui.collectAsStateWithLifecycle()
    val appSettings by app.settings.settings.collectAsStateWithLifecycle()
    val currentPath = ui.path
    val canPinCurrent = isPinnableShortcutPath(currentPath, ui.volumes, app.storage.primaryRoot.path)
    val isPinned = canPinCurrent && currentPath != null && appSettings.isShortcutPinned(currentPath)

    FilesActionBar(
        onNewFolder = { vm.showDialog(FileDialog.NewFolder) },
        onNewFile = { vm.showDialog(FileDialog.NewFile) },
        onNewArchive = { vm.showDialog(FileDialog.Compress(emptyList())) },
        onSearch = vm::openSearch,
        modifier = modifier,
        currentFolderPinned = isPinned,
        onOpenFile = onOpenFile,
        onPickPhoto = onPickPhoto,
        onSelectAll = vm::selectAll,
        onTogglePin = currentPath?.takeIf { canPinCurrent }?.let { path ->
            {
                val label = File(path).name.ifEmpty { resources.getString(R.string.nav_storage) }
                app.settings.update { it.withToggledPinnedShortcut(path) }
                app.toast(
                    resources.getString(
                        if (isPinned) R.string.files_unpinned_toast else R.string.files_pinned_toast,
                        label,
                    ),
                )
            }
        },
        onRefresh = { vm.refresh(silent = false) },
        onDetails = currentPath?.let { path ->
            {
                val dir = File(path)
                val label = dir.name.ifEmpty {
                    ui.volumes.firstOrNull { it.path == path }?.label ?: resources.getString(R.string.nav_storage)
                }
                vm.showDialog(
                    FileDialog.Details(
                        listOf(
                            FileItem(
                                path = path,
                                name = label,
                                isDirectory = true,
                                size = 0L,
                                lastModified = dir.lastModified(),
                                isHidden = label.startsWith("."),
                            ),
                        ),
                    ),
                )
            }
        },
    )
}

/** The floating action pill that replaces the action bar while items are selected. */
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
        onOpenLocation = if (ui.isSearching) {
            { item ->
                vm.clearSelection()
                vm.closeSearch()
                vm.open(item.parentPath)
            }
        } else {
            null
        },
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
    onOpenLocation: ((FileItem) -> Unit)? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val app = context.zibZipApp
    val appSettings by app.settings.settings.collectAsStateWithLifecycle()
    val single = selected.singleOrNull()
    val singleDir = single?.takeIf {
        it.isDirectory && isPinnableShortcutPath(it.path, emptyList(), app.storage.primaryRoot.path)
    }
    val singlePinned = singleDir != null && appSettings.isShortcutPinned(singleDir.path)

    SelectionBar(
        single = single != null,
        singleKind = single?.kind,
        singlePinned = singlePinned,
        onCopy = onCopy,
        onCut = onCut,
        onDelete = { onShowDialog(FileDialog.Delete(selected)) },
        onCompress = { onShowDialog(FileDialog.Compress(selected)) },
        onShare = {
            val files = selected.filter { !it.isDirectory }
            if (files.isEmpty()) app.toast(resources.getString(R.string.files_folders_cannot_share))
            else context.shareFiles(files.map { it.path })
        },
        onOpenLocation = single?.let { item -> onOpenLocation?.let { cb -> { cb(item) } } },
        onRename = { single?.let { onShowDialog(FileDialog.Rename(it)) } },
        onTogglePin = singleDir?.let { dir ->
            {
                app.settings.update { it.withToggledPinnedShortcut(dir.path) }
                app.toast(
                    resources.getString(
                        if (singlePinned) R.string.files_unpinned_toast else R.string.files_pinned_toast,
                        dir.name,
                    ),
                )
            }
        },
        onDetails = { onShowDialog(FileDialog.Details(selected)) },
        onExtract = { single?.let { onShowDialog(FileDialog.Extract(it)) } },
        onOpenWith = single?.takeIf { !it.isDirectory }?.let { item ->
            { context.openFileWith(item.path) }
        },
        modifier = modifier,
    )
}
