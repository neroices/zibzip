package dev.neroices.zibzip.ui.archive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.neroices.zibzip.R
import dev.neroices.zibzip.domain.ArchiveEntryItem
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.ArchiveTree
import dev.neroices.zibzip.domain.ConflictPolicy
import dev.neroices.zibzip.domain.FileKind
import dev.neroices.zibzip.domain.FileTypes
import dev.neroices.zibzip.domain.ZibZipException
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.components.ConfirmDialog
import dev.neroices.zibzip.ui.components.EmptyState
import dev.neroices.zibzip.ui.components.FileRow
import dev.neroices.zibzip.ui.components.FloatingDropdownMenu
import dev.neroices.zibzip.ui.components.FloatingMenuItem
import dev.neroices.zibzip.ui.components.LoadingState
import dev.neroices.zibzip.ui.components.MascotExpression
import dev.neroices.zibzip.ui.components.TopBarBlurSurface
import dev.neroices.zibzip.ui.components.TopBarOperationsButton
import dev.neroices.zibzip.ui.components.isZipThumbnailEligible
import dev.neroices.zibzip.ui.components.rememberArchiveEntryThumbnail
import dev.neroices.zibzip.ui.fileops.ArchivePasswordSheet
import dev.neroices.zibzip.ui.fileops.ExtractSheet
import dev.neroices.zibzip.ui.fileops.FileOperationProgressHost
import dev.neroices.zibzip.ui.itemsLabel
import dev.neroices.zibzip.ui.components.ToolbarIconButton
import dev.neroices.zibzip.ui.components.mouseDragScroll
import dev.neroices.zibzip.ui.components.formatDate
import dev.neroices.zibzip.ui.files.FloatingBarClearance
import dev.neroices.zibzip.ui.files.LocalFloatingBarClearance
import dev.neroices.zibzip.zibZipApp

@Composable
fun ArchivesScreen(vm: ArchivesViewModel, modifier: Modifier = Modifier) {
    val state by vm.list.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val gridState = rememberLazyGridState()
    LaunchedEffect(Unit) { vm.scan() }

    Column(modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.category_archives),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface,
                )
            }
            IconButton(onClick = { vm.scan(force = true) }, enabled = !state.scanning) {
                Icon(Icons.Rounded.Refresh, stringResource(R.string.action_rescan), tint = cs.primary)
            }
        }
        Text(
            text = stringResource(
                if (state.scanning) R.string.archives_found_scanning else R.string.archives_found_count,
                state.items.size,
            ),
            modifier = Modifier.padding(start = 18.dp, bottom = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.items.isEmpty() && state.scanning -> LoadingState()
                state.items.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.FolderZip,
                    title = stringResource(R.string.category_archives_empty_title),
                    message = stringResource(R.string.archives_empty_message),
                )

                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 340.dp),
                    state = gridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .mouseDragScroll(gridState),
                    contentPadding = PaddingValues(top = 2.dp, bottom = LocalFloatingBarClearance.current),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = state.items,
                        key = { it.path },
                        contentType = { false },
                    ) { item ->
                        val sizeText = remember(item.size) { formatSize(item.size) }
                        val dateText = remember(item.lastModified) { formatDate(item.lastModified) }
                        val folderName = remember(item.parentPath) { item.parentPath.substringAfterLast('/') }
                        FileRow(
                            title = item.name,
                            subtitle = stringResource(R.string.archive_item_meta, sizeText, dateText, folderName),
                            kind = item.kind,
                            badge = item.typeLabel,
                            selected = false,
                            onClick = { vm.openArchive(item.path) },
                            onLongClick = {},
                        )
                    }
                }
            }
            if (state.scanning) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = cs.primary,
                )
            }
        }
    }
}

@Composable
fun ArchiveViewerScreen(
    vm: ArchivesViewModel,
    state: ViewerState,
    modifier: Modifier = Modifier,
    onOpenImage: (String) -> Unit = {},
    onOpenVideo: (String) -> Unit = {},
    onOpenText: (String) -> Unit = {},
    onOpenPdf: (String) -> Unit = {},
) {
    val clipboard by vm.clipboard.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val gridState = rememberLazyGridState()
    val archiveHaze = rememberHazeState()
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeightDp = with(LocalDensity.current) { topBarHeightPx.toDp() }

    Surface(modifier.fillMaxSize(), color = cs.surface) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                when {
                    state.error != null -> {
                        Box(Modifier.fillMaxSize().padding(top = topBarHeightDp)) {
                            EmptyState(
                                icon = Icons.Rounded.ErrorOutline,
                                mascot = if (state.errorLocked) MascotExpression.Locked else MascotExpression.Sad,
                                title = stringResource(R.string.archive_open_failed_title),
                                message = state.error,
                                actionLabel = stringResource(R.string.action_close),
                                onAction = vm::closeViewer,
                            )
                        }
                    }

                    state.loading && state.visible.isEmpty() -> Box(Modifier.fillMaxSize().padding(top = topBarHeightDp)) {
                        LoadingState()
                    }
                    else -> Column(Modifier.fillMaxSize()) {
                        if (state.hasEncrypted && state.password == null) {
                            Spacer(Modifier.height(topBarHeightDp))
                            LockedBanner(onUnlock = { vm.showDialog(ViewerDialog.Password(wrong = false)) })
                        }
                        val showNavigateUp = settings.showParentFolder && state.dir.isNotEmpty()
                        val listTopPadding = if (state.hasEncrypted && state.password == null) 2.dp else topBarHeightDp + 2.dp
                        if (state.visible.isEmpty() && !showNavigateUp) {
                            Box(Modifier.fillMaxSize().padding(top = listTopPadding)) {
                                EmptyState(Icons.Rounded.FolderZip, stringResource(R.string.files_folder_empty_title))
                            }
                        } else {
                            val archiveLastModified = remember(state.path) {
                                java.io.File(state.path).lastModified()
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 340.dp),
                                state = gridState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .hazeSource(archiveHaze)
                                    .mouseDragScroll(gridState),
                                contentPadding = PaddingValues(
                                    top = listTopPadding,
                                    bottom = LocalFloatingBarClearance.current,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (showNavigateUp) {
                                    item(key = "..", span = { GridItemSpan(maxLineSpan) }, contentType = "parent_dir") {
                                        FileRow(
                                            title = "..",
                                            subtitle = stringResource(R.string.folder_picker_parent),
                                            kind = FileKind.Folder,
                                            badge = "",
                                            selected = false,
                                            onClick = { vm.enter(ArchiveTree.parentOf(state.dir)) },
                                            onLongClick = {},
                                        )
                                    }
                                }
                                if (state.visible.isEmpty()) {
                                    item(key = "__empty__", span = { GridItemSpan(maxLineSpan) }) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 100.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            EmptyState(
                                                icon = Icons.Rounded.FolderZip,
                                                title = stringResource(R.string.files_folder_empty_title),
                                            )
                                        }
                                    }
                                } else {
                                    items(
                                        items = state.visible,
                                        key = { it.path },
                                        contentType = { it.isDirectory },
                                    ) { entry ->
                                        EntryRow(
                                            archivePath = state.path,
                                            archiveFormat = state.format,
                                            archiveLastModified = archiveLastModified,
                                            entry = entry,
                                            selected = entry.path in state.selection,
                                            onClick = {
                                                when {
                                                    state.selection.isNotEmpty() -> vm.toggleSelection(entry.path)
                                                    entry.isDirectory -> vm.enter(entry.path)
                                                    else -> vm.preview(entry, onOpenImage, onOpenVideo, onOpenText, onOpenPdf)
                                                }
                                            },
                                            onLongClick = { vm.toggleSelection(entry.path) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (state.loading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = topBarHeightDp),
                        color = cs.primary,
                    )
                }
            }
            TopBarBlurSurface(
                hazeState = archiveHaze,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .onSizeChanged { topBarHeightPx = it.height },
            ) {
                Box(Modifier.statusBarsPadding()) {
                    ViewerTopBar(vm, state, canAdd = state.canEdit && clipboard != null)
                }
            }
        }
    }
    ViewerDialogs(vm, state)
}

@Composable
private fun EntryRow(
    archivePath: String,
    archiveFormat: ArchiveFormat?,
    archiveLastModified: Long,
    entry: ArchiveEntryItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val sizeText = remember(entry.size) { formatSize(entry.size) }
    val dateText = remember(entry.lastModified) { formatDate(entry.lastModified) }
    val subtitle = when {
        entry.isDirectory -> if (entry.lastModified > 0) dateText else stringResource(R.string.details_kind_folder)
        else -> stringResource(R.string.archive_entry_meta, sizeText, dateText)
    }
    val canThumb = remember(archiveFormat, entry) { isZipThumbnailEligible(archiveFormat, entry) }
    val entryThumb by rememberArchiveEntryThumbnail(
        archivePath = archivePath,
        archiveLastModified = archiveLastModified,
        entryPath = entry.path,
        enabled = canThumb,
    )
    FileRow(
        title = entry.name,
        subtitle = subtitle,
        kind = FileTypes.kindOf(entry.name, entry.isDirectory),
        badge = when {
            entry.isEncrypted -> stringResource(R.string.archive_entry_locked_badge)
            entry.isDirectory -> ""
            else -> entry.name.substringAfterLast('.', "").uppercase().take(7)
        },
        selected = selected,
        onClick = onClick,
        onLongClick = onLongClick,
        thumbnailOverride = entryThumb,
    )
}

@Composable
private fun LockedBanner(onUnlock: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.tertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, null, tint = cs.onTertiaryContainer, modifier = Modifier.size(18.dp))
            Text(
                stringResource(R.string.archive_locked_banner),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = cs.onTertiaryContainer,
            )
            TextButton(onClick = onUnlock) {
                Text(stringResource(R.string.dialog_unlock), color = cs.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ViewerTopBar(vm: ArchivesViewModel, state: ViewerState, canAdd: Boolean) {
    var menu by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.selection.isNotEmpty()) {
            IconButton(onClick = vm::clearSelection) {
                Icon(Icons.Rounded.Close, stringResource(R.string.action_clear_selection), tint = cs.primary)
            }
            Text(
                stringResource(R.string.selection_count, state.selection.size),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
                modifier = Modifier.weight(1f),
            )
            TopBarOperationsButton(anchorPriority = 1)
            if (state.canEdit) {
                IconButton(onClick = { vm.showDialog(ViewerDialog.DeleteEntries) }) {
                    Icon(Icons.Rounded.Delete, stringResource(R.string.archive_remove_from_archive_cd), tint = cs.error)
                }
            }
            IconButton(onClick = vm::selectAll) {
                Icon(Icons.Rounded.SelectAll, stringResource(R.string.action_select_all), tint = cs.primary)
            }
        } else {
            IconButton(onClick = vm::back) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), tint = cs.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    state.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (state.dir.isEmpty()) {
                        stringResource(
                            R.string.archive_viewer_meta,
                            state.format?.label ?: stringResource(R.string.default_archive_name),
                            itemsLabel(state.fileCount),
                            formatSize(state.totalSize),
                        )
                    } else "/${state.dir}",
                    style = if (state.dir.isEmpty()) {
                        MaterialTheme.typography.labelSmall
                    } else {
                        MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr)
                    },
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TopBarOperationsButton(anchorPriority = 1)
            IconButton(
                onClick = { vm.showDialog(ViewerDialog.Extract(selectionOnly = false)) },
                enabled = state.error == null && !state.loading && !state.isExternal,
            ) {
                Icon(Icons.Rounded.Unarchive, stringResource(R.string.archive_extract_all_cd), tint = cs.primary)
            }
            if (canAdd) {
                Box {
                    ToolbarIconButton(
                        icon = Icons.Rounded.MoreVert,
                        description = stringResource(R.string.action_more),
                        active = menu,
                        tint = cs.primary,
                        onClick = { menu = true },
                    )
                    FloatingDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        FloatingMenuItem(
                            text = stringResource(R.string.archive_add_copied_items),
                            icon = Icons.AutoMirrored.Rounded.NoteAdd,
                            onClick = { menu = false; vm.addClipboardItems() },
                        )
                    }
                }
            }
        }
    }
}

private data class PendingViewerExtract(
    val selectionOnly: Boolean,
    val destPath: String,
    val conflict: ConflictPolicy,
    val keepScreenOn: Boolean,
    val wrongPassword: Boolean = false,
)

@Composable
private fun ViewerDialogs(vm: ArchivesViewModel, state: ViewerState) {
    val app = LocalContext.current.zibZipApp
    val settings by vm.settings.collectAsStateWithLifecycle()
    var pendingPasswordExtract by remember(state.path) { mutableStateOf<PendingViewerExtract?>(null) }
    var lastExtractAttempt by remember(state.path) { mutableStateOf<PendingViewerExtract?>(null) }

    when (val dialog = state.dialog) {
        null -> Unit
        is ViewerDialog.Password -> ArchivePasswordSheet(
            archiveName = state.name,
            wrongPassword = dialog.wrong,
            confirmLabel = stringResource(R.string.dialog_unlock),
            onDismiss = vm::dismissDialog,
            onConfirm = vm::setPassword,
        )

        is ViewerDialog.Extract -> {
            val baseDir = java.io.File(state.path).parent ?: app.storage.primaryRoot.path
            ExtractSheet(
                archiveName = state.name,
                folderName = vm.folderNameFor(state.name),
                archiveSizeBytes = state.totalSize.takeIf { it > 0L },
                baseDirPath = baseDir,
                selectionOnly = dialog.selectionOnly,
                initialKeepScreenOn = settings.keepScreenOn,
                onDismiss = vm::dismissDialog,
                onConfirm = { destPath, conflict, keepScreenOn ->
                    val request = PendingViewerExtract(dialog.selectionOnly, destPath, conflict, keepScreenOn)
                    if (state.hasEncrypted && state.password == null) {
                        vm.dismissDialog()
                        pendingPasswordExtract = request
                    } else {
                        lastExtractAttempt = request
                        vm.extract(dialog.selectionOnly, destPath, conflict, state.password, keepScreenOn)
                    }
                },
            )
        }

        ViewerDialog.DeleteEntries -> ConfirmDialog(
            title = pluralStringResource(R.plurals.archive_remove_entries_title, state.selection.size, state.selection.size),
            message = stringResource(R.string.archive_remove_entries_message),
            confirmLabel = stringResource(R.string.action_remove),
            onDismiss = vm::dismissDialog,
            onConfirm = vm::deleteSelectedEntries,
            destructive = true,
        )
    }

    pendingPasswordExtract?.let { request ->
        ArchivePasswordSheet(
            archiveName = state.name,
            wrongPassword = request.wrongPassword,
            confirmLabel = stringResource(R.string.action_extract),
            onDismiss = { pendingPasswordExtract = null },
            onConfirm = { password ->
                pendingPasswordExtract = null
                lastExtractAttempt = request.copy(wrongPassword = false)
                vm.extract(request.selectionOnly, request.destPath, request.conflict, password, request.keepScreenOn)
            },
        )
    }

    FileOperationProgressHost(
        app = app,
        priority = 1,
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
