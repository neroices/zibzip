package dev.neroices.zibzip.ui.files

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import dev.neroices.zibzip.ui.components.MascotExpression
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.data.AppSettings
import dev.neroices.zibzip.data.FolderLayout
import dev.neroices.zibzip.data.ItemSize
import dev.neroices.zibzip.data.withToggledPinnedShortcut
import java.io.File
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.FileKind
import dev.neroices.zibzip.domain.FileTypes
import dev.neroices.zibzip.domain.ProtectedStoragePaths
import dev.neroices.zibzip.domain.ShizukuAccessReason
import dev.neroices.zibzip.domain.SortField
import dev.neroices.zibzip.domain.StorageVolumeInfo
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.domain.itemsLabel
import dev.neroices.zibzip.domain.userMessage
import dev.neroices.zibzip.ui.components.mouseDragScroll
import dev.neroices.zibzip.zibZipApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import dev.neroices.zibzip.ui.components.EmptyState
import dev.neroices.zibzip.ui.components.FileGridTile
import dev.neroices.zibzip.ui.components.FileRow
import dev.neroices.zibzip.ui.components.FloatingDropdownMenu
import dev.neroices.zibzip.ui.components.FloatingMenuItem
import dev.neroices.zibzip.ui.components.LoadingState
import dev.neroices.zibzip.ui.components.SortMenuButton
import dev.neroices.zibzip.ui.components.SortToggleMenuItem
import dev.neroices.zibzip.ui.components.ToolbarIconButton
import dev.neroices.zibzip.ui.components.formatDate

/** Space kept free at the bottom of lists so the floating bars never cover the last rows. */
val FloatingBarClearance = 96.dp
val LocalFloatingBarClearance = androidx.compose.runtime.compositionLocalOf { FloatingBarClearance }

@Composable
fun FilesScreen(
    vm: FilesViewModel,
    onOpenArchive: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenImage: (images: List<String>, initialIndex: Int) -> Unit = { _, _ -> },
    onOpenVideo: (path: String) -> Unit = {},
    onOpenText: (path: String, isReadOnly: Boolean) -> Unit = { _, _ -> },
    onOpenPdf: (path: String) -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showStorageMenu by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp || (maxWidth > maxHeight && maxWidth >= 500.dp)

        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            FilesTopBar(
                ui = ui,
                count = items.size,
                settings = settings,
                vm = vm,
                isWide = isWide,
                storageMenuExpanded = showStorageMenu && !isWide,
                onStorageMenuChange = { expanded -> if (!isWide) showStorageMenu = expanded },
                onOpenLibrary = onOpenLibrary,
                onOpenTrash = onOpenTrash,
                onOpenSettings = onOpenSettings,
            )
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (isWide) {
                    Surface(
                        modifier = Modifier
                            .width(260.dp)
                            .fillMaxHeight(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        StorageNavigationContent(
                            volumes = ui.volumes,
                            useTrash = settings.useTrash,
                            currentPath = ui.path,
                            pinnedShortcuts = settings.pinnedShortcuts,
                            onOpen = { targetPath -> vm.open(targetPath) },
                            onOpenTrash = onOpenTrash,
                            onUnpinShortcut = { path ->
                                vm.updateSettings { it.withToggledPinnedShortcut(path) }
                                context.zibZipApp.toast("Removed \"${File(path).name}\" from shortcuts")
                            },
                            includeBottomClearance = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    VerticalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                }

                Box(Modifier.weight(1f).fillMaxHeight()) {
                    val path = ui.path
                    if (path == null) {
                        LaunchedEffect(Unit) {
                            vm.open(context.zibZipApp.storage.primaryRoot.path)
                        }
                    } else {
                        FileList(
                            items = items,
                            ui = ui,
                            settings = settings,
                            canNavigateUp = vm.canNavigateUp(),
                            onNavigateUp = { vm.navigateUp() },
                            onClick = { item ->
                                if (ui.selection.isNotEmpty()) {
                                    vm.toggleSelection(item.path)
                                } else if (!item.isDirectory && ProtectedStoragePaths.isRestrictedAndroidPath(item.path)) {
                                    if (item.kind == FileKind.Code || FileTypes.isTextFile(item.name)) {
                                        onOpenText(item.path, false)
                                    } else {
                                        scope.launch {
                                            try {
                                                val staged = context.zibZipApp.shizuku.stageReadableFile(item.path)
                                                val textCandidate = withContext(Dispatchers.IO) { FileTypes.isTextFile(staged) }
                                                if (textCandidate) {
                                                    onOpenText(item.path, false)
                                                } else {
                                                    val stagedItem = item.copy(path = staged.absolutePath)
                                                    val stagedList = items.map {
                                                        if (it.path == item.path) stagedItem else it
                                                    }
                                                    openFileItem(
                                                        context = context,
                                                        item = stagedItem,
                                                        items = stagedList,
                                                        onOpenArchive = onOpenArchive,
                                                        onOpenImage = onOpenImage,
                                                        onOpenVideo = onOpenVideo,
                                                        onOpenText = onOpenText,
                                                        onOpenPdf = onOpenPdf,
                                                        onOpenFolder = vm::open,
                                                    )
                                                }
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (t: Throwable) {
                                                context.zibZipApp.toast(t.userMessage())
                                            }
                                        }
                                    }
                                } else {
                                    openFileItem(
                                        context = context,
                                        item = item,
                                        items = items,
                                        onOpenArchive = onOpenArchive,
                                        onOpenImage = onOpenImage,
                                        onOpenVideo = onOpenVideo,
                                        onOpenText = onOpenText,
                                        onOpenPdf = onOpenPdf,
                                        onOpenFolder = vm::open,
                                    )
                                }
                            },
                            onLongClick = { item -> vm.toggleSelection(item.path) },
                            onRetry = { vm.refresh(silent = false) },
                            onGrantShizuku = vm::requestShizukuPermission,
                            onOpenShizuku = vm::openShizukuApp,
                            onRefresh = { vm.refresh(silent = false) },
                        )
                        if (ui.loading || ui.searchRunning) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        FilesDialogs(vm, ui.dialog, settings)
    }
}

@Composable
private fun FilesTopBar(
    ui: FilesUiState,
    count: Int,
    settings: AppSettings,
    vm: FilesViewModel,
    isWide: Boolean,
    storageMenuExpanded: Boolean,
    onStorageMenuChange: (Boolean) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                ui.selection.isNotEmpty() -> {
                    IconButton(onClick = vm::clearSelection) {
                        Icon(Icons.Rounded.Close, "Clear selection", tint = cs.primary)
                    }
                    Text(
                        "${ui.selection.size} selected",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = cs.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = vm::selectAll) {
                        Icon(Icons.Rounded.SelectAll, "Select all", tint = cs.primary)
                    }
                }

                ui.searchOpen -> {
                    IconButton(onClick = vm::closeSearch) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close search", tint = cs.primary)
                    }
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    TextField(
                        value = ui.query,
                        onValueChange = vm::setQuery,
                        singleLine = true,
                        placeholder = { Text("Search in this folder") },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = cs.primary,
                        ),
                        trailingIcon = {
                            if (ui.query.isNotEmpty()) {
                                IconButton(onClick = { vm.setQuery("") }) {
                                    Icon(Icons.Rounded.Close, "Clear", tint = cs.onSurfaceVariant)
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focus),
                    )
                }

                ui.path == null -> {
                    StorageMenuChip(
                        text = "Storage",
                        showDropdown = !isWide,
                        expanded = storageMenuExpanded,
                        onToggle = { onStorageMenuChange(true) },
                        onDismiss = { onStorageMenuChange(false) },
                        volumes = ui.volumes,
                        currentPath = ui.path,
                        useTrash = settings.useTrash,
                        pinnedShortcuts = settings.pinnedShortcuts,
                        onOpenPath = vm::open,
                        onOpenTrash = onOpenTrash,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    ToolbarIconButton(
                        icon = Icons.Rounded.GridView,
                        description = "Library",
                        onClick = onOpenLibrary,
                    )
                    ToolbarIconButton(
                        icon = Icons.Outlined.Settings,
                        description = "Settings",
                        onClick = onOpenSettings,
                    )
                }

                else -> {
                    Breadcrumbs(
                        path = ui.path.orEmpty(),
                        volumes = ui.volumes,
                        showStorageDropdown = !isWide,
                        storageMenuExpanded = storageMenuExpanded,
                        onOpenStorageMenu = { onStorageMenuChange(true) },
                        onDismissStorageMenu = { onStorageMenuChange(false) },
                        useTrash = settings.useTrash,
                        pinnedShortcuts = settings.pinnedShortcuts,
                        onNavigate = vm::open,
                        onOpenTrash = onOpenTrash,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp, end = 4.dp),
                    )
                    ToolbarIconButton(
                        icon = Icons.Rounded.GridView,
                        description = "Library",
                        onClick = onOpenLibrary,
                    )
                    SortMenu(settings, vm::updateSettings)
                    ToolbarIconButton(
                        icon = Icons.Outlined.Settings,
                        description = "Settings",
                        onClick = onOpenSettings,
                    )
                }
            }
        }
        if (ui.path != null && ui.selection.isEmpty()) {
            val sort = settings.sort
            val caption = if (ui.isSearching) {
                "$count ${if (count == 1) "result" else "results"}" + if (ui.searchRunning) " · searching…" else ""
            } else {
                "${itemsLabel(count)} · ${sort.field.name.lowercase()} ${if (sort.ascending) "↑" else "↓"}"
            }
            Text(
                caption,
                modifier = Modifier.padding(start = 18.dp, bottom = 4.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Breadcrumbs(
    path: String,
    volumes: List<StorageVolumeInfo>,
    showStorageDropdown: Boolean,
    storageMenuExpanded: Boolean,
    onOpenStorageMenu: () -> Unit,
    onDismissStorageMenu: () -> Unit,
    useTrash: Boolean,
    pinnedShortcuts: List<String>,
    onNavigate: (String) -> Unit,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val primary = remember { context.zibZipApp.storage.primaryRoot.path }
    val root by remember(path, volumes) {
        derivedStateOf {
            volumes.filter { path == it.path || path.startsWith(it.path + "/") }
                .maxByOrNull { it.path.length }?.path ?: primary
        }
    }
    val rootLabel = remember(volumes, root) {
        volumes.firstOrNull { it.path == root }?.label ?: "Internal storage"
    }
    val segments = remember(path, root) {
        path.removePrefix(root).split('/').filter { it.isNotEmpty() }
    }
    val scroll = rememberScrollState()
    LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }

    Row(
        modifier = modifier.horizontalScroll(scroll),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StorageMenuChip(
            text = rootLabel,
            showDropdown = showStorageDropdown,
            expanded = storageMenuExpanded,
            onToggle = onOpenStorageMenu,
            onDismiss = onDismissStorageMenu,
            volumes = volumes,
            currentPath = path,
            useTrash = useTrash,
            pinnedShortcuts = pinnedShortcuts,
            onOpenPath = onNavigate,
            onOpenTrash = onOpenTrash,
        )
        var acc = root
        segments.forEachIndexed { i, segment ->
            acc = "$acc/$segment"
            val target = acc
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
            Crumb(segment, last = i == segments.lastIndex) { onNavigate(target) }
        }
    }
}

@Composable
private fun StorageMenuChip(
    text: String,
    showDropdown: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    volumes: List<StorageVolumeInfo>,
    currentPath: String?,
    useTrash: Boolean,
    pinnedShortcuts: List<String>,
    onOpenPath: (String) -> Unit,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val primary = remember { context.zibZipApp.storage.primaryRoot.path }
    val cs = MaterialTheme.colorScheme
    val activeVolumePath = remember(currentPath, volumes) {
        resolveActiveVolumePath(currentPath, volumes)
    }
    val shortcuts = remember(primary, pinnedShortcuts) {
        buildQuickShortcuts(primaryRootPath = primary, pinnedPaths = pinnedShortcuts)
    }
    val (pinnedMenuShortcuts, defaultMenuShortcuts) = remember(shortcuts) {
        shortcuts.partition { it.pinned }
    }

    Box(modifier = modifier) {
        Surface(
            onClick = { if (showDropdown) onToggle() },
            enabled = showDropdown,
            shape = RoundedCornerShape(12.dp),
            color = cs.surfaceContainerHigh,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(
                    start = 10.dp,
                    end = if (showDropdown) 6.dp else 10.dp,
                    top = 6.dp,
                    bottom = 6.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    maxLines = 1,
                )
                if (showDropdown) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = "Switch storage",
                        tint = cs.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        if (showDropdown) {
            FloatingDropdownMenu(
                expanded = expanded,
                onDismissRequest = onDismiss,
                offset = DpOffset(x = 0.dp, y = 6.dp),
                modifier = Modifier.widthIn(min = 248.dp, max = 320.dp),
            ) {
                volumes.forEach { volume ->
                    val subtitle = if (volume.totalBytes > 0L) {
                        "${formatSize(volume.freeBytes)} free of ${formatSize(volume.totalBytes)}"
                    } else {
                        null
                    }
                    FloatingMenuItem(
                        text = volume.label,
                        subtitle = subtitle,
                        icon = if (volume.isRemovable) Icons.Rounded.SdCard else Icons.Rounded.PhoneAndroid,
                        checked = volume.path == activeVolumePath,
                        tabularNumbers = true,
                        onClick = {
                            onDismiss()
                            onOpenPath(volume.path)
                        },
                    )
                }
                if (useTrash) {
                    if (volumes.isNotEmpty()) {
                        StorageMenuDivider()
                    }
                    FloatingMenuItem(
                        text = "Trash",
                        icon = Icons.Rounded.Delete,
                        onClick = {
                            onDismiss()
                            onOpenTrash()
                        },
                    )
                }
                val shortcutGroups = listOf(pinnedMenuShortcuts, defaultMenuShortcuts)
                    .filter { it.isNotEmpty() }
                if (shortcutGroups.isNotEmpty()) {
                    StorageMenuDivider()
                    shortcutGroups.forEachIndexed { index, group ->
                        if (index > 0) StorageMenuDivider()
                        group.forEach { shortcut ->
                            FloatingMenuItem(
                                text = shortcut.title,
                                leadingContent = {
                                    QuickAccessFolderIcon(shortcut = shortcut, size = 22.dp)
                                },
                                onClick = {
                                    onDismiss()
                                    onOpenPath(shortcut.path)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageMenuDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

@Composable
private fun Crumb(text: String, last: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (last) FontWeight.SemiBold else FontWeight.Normal),
        color = if (last) cs.onSurface else cs.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    )
}

@Composable
private fun SortMenu(settings: AppSettings, onChange: ((AppSettings) -> AppSettings) -> Unit) {
    SortMenuButton(
        sort = settings.sort,
        contentDescription = "Sort and view",
        onSelectField = { field ->
            onChange { s ->
                if (s.sort.field == field) s.copy(sort = s.sort.copy(ascending = !s.sort.ascending))
                else s.copy(sort = s.sort.copy(field = field, ascending = true))
            }
        },
        extraItems = {
            SortToggleMenuItem(
                label = "Grid view",
                checked = settings.folderLayout == FolderLayout.Grid,
                onClick = {
                    onChange { s ->
                        val next = if (s.folderLayout == FolderLayout.Grid) FolderLayout.List else FolderLayout.Grid
                        s.copy(folderLayout = next)
                    }
                },
            )
            SortToggleMenuItem(
                label = "Folders first",
                checked = settings.sort.foldersFirst,
                onClick = { onChange { s -> s.copy(sort = s.sort.copy(foldersFirst = !s.sort.foldersFirst)) } },
            )
            SortToggleMenuItem(
                label = "Show hidden files",
                checked = settings.showHidden,
                onClick = { onChange { s -> s.copy(showHidden = !s.showHidden) } },
            )
            SortToggleMenuItem(
                label = "Show \"..\" folder",
                checked = settings.showParentFolder,
                onClick = { onChange { s -> s.copy(showParentFolder = !s.showParentFolder) } },
            )
        },
    )
}

internal fun formatFolderStatusSummary(items: List<FileItem>): String {
    if (items.isEmpty()) return "Empty folder"
    val folderCount = items.count { it.isDirectory }
    val fileCount = items.size - folderCount
    val directFilesBytes = items.filterNot { it.isDirectory }.sumOf { it.size }
    val foldersLabel = if (folderCount == 1) "1 folder" else "$folderCount folders"
    val filesLabel = if (fileCount == 1) "1 file" else "$fileCount files"
    return when {
        fileCount == 0 -> foldersLabel
        folderCount == 0 -> "$filesLabel · ${formatSize(directFilesBytes)}"
        else -> "$foldersLabel, $filesLabel · ${formatSize(directFilesBytes)}"
    }
}

@Composable
private fun FolderStatusCard(
    path: String,
    items: List<FileItem>,
    volumes: List<StorageVolumeInfo>,
    pullProgress: Float,
    isReadyToRefresh: Boolean,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val currentVolume = remember(volumes, path) {
        volumes.firstOrNull { path.startsWith(it.path) } ?: volumes.firstOrNull()
    }
    val folderName = remember(path, currentVolume) {
        val f = java.io.File(path)
        if (f.name.isEmpty()) currentVolume?.label ?: "Storage" else f.name
    }
    val summary = remember(items) { formatFolderStatusSummary(items) }
    val freeBytes = currentVolume?.freeBytes ?: 0L

    val headline = when {
        isRefreshing -> "Refreshing…"
        isReadyToRefresh -> "Release to refresh"
        else -> folderName
    }
    val headlineColor = if (isRefreshing || isReadyToRefresh) cs.primary else cs.onSurface

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(28.dp),
        color = cs.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (isReadyToRefresh || isRefreshing) cs.primaryContainer else cs.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = cs.primary,
                    )
                } else {
                    CircularProgressIndicator(
                        progress = { pullProgress },
                        modifier = Modifier.size(36.dp),
                        strokeWidth = 2.5.dp,
                        color = cs.primary,
                        trackColor = cs.outlineVariant.copy(alpha = 0.25f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = if (isReadyToRefresh) cs.primary else cs.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = pullProgress * 180f },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = headlineColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (freeBytes > 0L) {
                Text(
                    text = "${formatSize(freeBytes)} free",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun FileList(
    items: List<FileItem>,
    ui: FilesUiState,
    settings: AppSettings,
    canNavigateUp: Boolean,
    onNavigateUp: () -> Unit,
    onClick: (FileItem) -> Unit,
    onLongClick: (FileItem) -> Unit,
    onRetry: () -> Unit,
    onGrantShizuku: () -> Unit,
    onOpenShizuku: () -> Unit,
    onRefresh: () -> Unit,
) {
    val density = LocalDensity.current
    val peekHeight = 76.dp
    val peekHeightPx = with(density) { peekHeight.toPx() }
    val refreshThreshold = 84.dp
    val refreshThresholdPx = with(density) { refreshThreshold.toPx() }
    val haptic = LocalHapticFeedback.current

    var pullOffsetPx by remember { mutableFloatStateOf(0f) }
    var hasTriggeredHaptic by remember { mutableStateOf(false) }
    var isRefreshingHold by remember { mutableStateOf(false) }

    LaunchedEffect(ui.loading, isRefreshingHold) {
        if (!isRefreshingHold) return@LaunchedEffect
        if (!ui.loading) {
            kotlinx.coroutines.delay(250)
            isRefreshingHold = false
            pullOffsetPx = 0f
        }
    }

    val animatedOffset by animateFloatAsState(
        targetValue = pullOffsetPx,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pullOffset",
    )

    val lazyGridState = rememberLazyGridState()

    val isAtTop by remember {
        derivedStateOf {
            lazyGridState.firstVisibleItemIndex == 0 && lazyGridState.firstVisibleItemScrollOffset == 0
        }
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0 && pullOffsetPx > 0) {
                    val newOffset = (pullOffsetPx + available.y).coerceAtLeast(0f)
                    val consumed = pullOffsetPx - newOffset
                    pullOffsetPx = newOffset
                    if (pullOffsetPx < refreshThresholdPx) hasTriggeredHaptic = false
                    return Offset(0f, -consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0 && isAtTop && source == NestedScrollSource.UserInput) {
                    val resistance = (1f - (pullOffsetPx / (refreshThresholdPx * 2.2f))).coerceIn(0.2f, 0.65f)
                    val newOffset = (pullOffsetPx + available.y * resistance).coerceAtMost(refreshThresholdPx * 1.4f)
                    pullOffsetPx = newOffset
                    if (pullOffsetPx >= refreshThresholdPx && !hasTriggeredHaptic) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        hasTriggeredHaptic = true
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullOffsetPx >= refreshThresholdPx) {
                    isRefreshingHold = true
                    pullOffsetPx = peekHeightPx
                    onRefresh()
                } else {
                    pullOffsetPx = 0f
                }
                hasTriggeredHaptic = false
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
    ) {
        if (animatedOffset > 4f && ui.path != null) {
            val progress = (animatedOffset / refreshThresholdPx).coerceIn(0f, 1f)
            val isReady = animatedOffset >= refreshThresholdPx
            FolderStatusCard(
                path = ui.path,
                items = items,
                volumes = ui.volumes,
                pullProgress = progress,
                isReadyToRefresh = isReady,
                isRefreshing = ui.loading || isRefreshingHold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        translationY = (animatedOffset - peekHeightPx).coerceAtMost(0f)
                        alpha = (animatedOffset / (peekHeightPx * 0.35f)).coerceIn(0f, 1f)
                    },
            )
        }

        val showNavigateUp = settings.showParentFolder && canNavigateUp && !ui.isSearching

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = animatedOffset
                },
        ) {
            when {
                ui.error != null && items.isEmpty() -> {
                    val denied = ui.shizukuReason != null ||
                        ui.error.contains("denied", ignoreCase = true) ||
                        ui.error.contains("permission", ignoreCase = true) ||
                        ui.error.contains("shizuku", ignoreCase = true)
                    val title = when (ui.shizukuReason) {
                        ShizukuAccessReason.NotInstalled -> "Shizuku required"
                        ShizukuAccessReason.NotRunning -> "Shizuku isn't running"
                        ShizukuAccessReason.PermissionRequired -> "Shizuku permission required"
                        null -> if (denied) "Can't open this folder" else "Something went wrong"
                    }
                    val actionLabel = when (ui.shizukuReason) {
                        ShizukuAccessReason.PermissionRequired -> "Grant Shizuku"
                        ShizukuAccessReason.NotRunning -> "Open Shizuku"
                        ShizukuAccessReason.NotInstalled, null -> "Try again"
                    }
                    val actionHandler = when (ui.shizukuReason) {
                        ShizukuAccessReason.PermissionRequired -> onGrantShizuku
                        ShizukuAccessReason.NotRunning -> onOpenShizuku
                        ShizukuAccessReason.NotInstalled, null -> onRetry
                    }
                    EmptyState(
                        icon = Icons.Rounded.FolderOpen,
                        mascot = if (denied) MascotExpression.Locked else MascotExpression.Sad,
                        title = title,
                        message = ui.error,
                        actionLabel = actionLabel,
                        onAction = actionHandler,
                    )
                }

                items.isEmpty() && (ui.loading || ui.searchRunning) -> LoadingState()
                items.isEmpty() && ui.isSearching -> EmptyState(
                    Icons.Rounded.SearchOff,
                    "No matches",
                    "Nothing named “${ui.query.trim()}” in this folder.",
                )
                items.isEmpty() && !showNavigateUp -> EmptyState(Icons.Rounded.FolderOpen, "This folder is empty")
                else -> {
                    val base = ui.path.orEmpty()
                    val isGrid = settings.folderLayout == FolderLayout.Grid
                    val gridColumns = if (isGrid) {
                        GridCells.Adaptive(
                            minSize = when (settings.itemSize) {
                                ItemSize.Small -> 104.dp
                                ItemSize.Medium -> 136.dp
                                ItemSize.Large -> 176.dp
                            },
                        )
                    } else {
                        GridCells.Adaptive(minSize = 340.dp)
                    }
                    val gridPadding = if (isGrid) {
                        PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 6.dp,
                            bottom = LocalFloatingBarClearance.current,
                        )
                    } else {
                        PaddingValues(top = 2.dp, bottom = LocalFloatingBarClearance.current)
                    }
                    key(ui.path, settings.folderLayout, settings.itemSize) {
                        LazyVerticalGrid(
                            columns = gridColumns,
                            state = lazyGridState,
                            modifier = Modifier
                                .fillMaxSize()
                                .mouseDragScroll(lazyGridState),
                            contentPadding = gridPadding,
                            horizontalArrangement = Arrangement.spacedBy(if (isGrid) 10.dp else 8.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isGrid) 10.dp else 0.dp),
                        ) {
                            if (showNavigateUp) {
                                item(key = "..", span = { GridItemSpan(maxLineSpan) }, contentType = "parent_dir") {
                                    FileRow(
                                        title = "..",
                                        subtitle = "Parent folder",
                                        kind = FileKind.Folder,
                                        badge = "",
                                        selected = false,
                                        onClick = onNavigateUp,
                                        onLongClick = {},
                                        itemSize = if (isGrid) ItemSize.Small else settings.itemSize,
                                    )
                                }
                            }
                            if (items.isEmpty()) {
                                item(key = "__empty__", span = { GridItemSpan(maxLineSpan) }) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 100.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        EmptyState(
                                            icon = Icons.Rounded.FolderOpen,
                                            title = "This folder is empty",
                                        )
                                    }
                                }
                            } else {
                                items(
                                    items = items,
                                    key = { it.path },
                                    contentType = { it.isDirectory },
                                ) { item ->
                                    // Cache format string computations to avoid recalculating during scrolling
                                    val subtitle = remember(item.path, item.lastModified, item.size, item.isDirectory, ui.isSearching, ui.query) {
                                        val details = if (item.isDirectory) formatDate(item.lastModified)
                                        else "${formatSize(item.size)} · ${formatDate(item.lastModified)}"
                                        if (ui.isSearching) {
                                            val where = item.parentPath.removePrefix(base).trim('/')
                                            "$details · ${if (where.isEmpty()) "this folder" else where}"
                                        } else details
                                    }

                                    if (isGrid) {
                                        FileGridTile(
                                            title = item.name,
                                            subtitle = subtitle,
                                            kind = item.kind,
                                            selected = item.path in ui.selection,
                                            onClick = { onClick(item) },
                                            onLongClick = { onLongClick(item) },
                                            dimmed = item.isHidden,
                                            path = item.path,
                                            lastModified = item.lastModified,
                                            itemSize = settings.itemSize,
                                        )
                                    } else {
                                        FileRow(
                                            title = item.name,
                                            subtitle = subtitle,
                                            kind = item.kind,
                                            badge = item.typeLabel,
                                            selected = item.path in ui.selection,
                                            onClick = { onClick(item) },
                                            onLongClick = { onLongClick(item) },
                                            dimmed = item.isHidden,
                                            path = item.path,
                                            lastModified = item.lastModified,
                                            itemSize = settings.itemSize,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

