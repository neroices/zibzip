package dev.neroices.zibzip.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.data.AppSettings
import dev.neroices.zibzip.domain.FileCategory
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.FileKind
import dev.neroices.zibzip.domain.SortField
import dev.neroices.zibzip.domain.SortOption
import dev.neroices.zibzip.domain.StorageVolumeInfo
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.domain.itemsLabel
import dev.neroices.zibzip.ui.components.EmptyState
import dev.neroices.zibzip.ui.components.FileRow
import dev.neroices.zibzip.ui.components.LoadingState
import dev.neroices.zibzip.ui.components.MascotExpression
import dev.neroices.zibzip.ui.components.SortMenuButton
import dev.neroices.zibzip.ui.components.formatDate
import dev.neroices.zibzip.ui.components.kindVisual
import dev.neroices.zibzip.ui.files.FileDialogsHost
import dev.neroices.zibzip.ui.files.ItemsSelectionBar
import dev.neroices.zibzip.ui.files.LocalFloatingBarClearance
import dev.neroices.zibzip.ui.files.QuickAccessShortcut
import dev.neroices.zibzip.ui.files.ShortcutChipPill
import dev.neroices.zibzip.ui.files.StorageVolumeCard
import dev.neroices.zibzip.ui.files.buildQuickShortcuts
import dev.neroices.zibzip.ui.files.openFileItem
import dev.neroices.zibzip.zibzipApp
import java.io.File

private fun FileCategory.fileKind(): FileKind = when (this) {
    FileCategory.Archives -> FileKind.Archive
    FileCategory.Apps -> FileKind.Apk
    FileCategory.Images -> FileKind.Image
    FileCategory.Videos -> FileKind.Video
    FileCategory.Audio -> FileKind.Audio
    FileCategory.Documents -> FileKind.Document
}

@Composable
fun CategoriesScreen(
    vm: LibraryViewModel,
    settings: AppSettings,
    onOpenArchive: (String) -> Unit,
    onOpenImage: (List<String>, Int) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenText: (String, Boolean) -> Unit,
    onOpenPdf: (String) -> Unit,
    modifier: Modifier = Modifier,
    volumes: List<StorageVolumeInfo> = emptyList(),
    activeVolumePath: String? = null,
    onOpenFolder: (String) -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onTogglePin: (String) -> Unit = {},
    onRefreshStorage: () -> Unit = {},
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val category = ui.selectedCategory

    if (category == null) {
        CategoryHub(
            ui = ui,
            vm = vm,
            settings = settings,
            volumes = volumes,
            activeVolumePath = activeVolumePath,
            onOpenFolder = onOpenFolder,
            onOpenTrash = onOpenTrash,
            onTogglePin = onTogglePin,
            onRefreshStorage = onRefreshStorage,
            modifier = modifier,
        )
    } else {
        val rawItems = remember(ui.categories, category) { ui.categories[category].orEmpty() }
        val visibleItems = remember(rawItems, ui.query) { filterLibraryItems(rawItems, ui.query) }
        val totalBytes = remember(visibleItems) { visibleItems.sumOf { it.size } }
        val visual = kindVisual(category.fileKind())
        val emptyTitle = "No ${category.title.lowercase()} found"
        val emptyMessage = if (category == FileCategory.Documents) {
            "PDFs, Office files, e-books, and text notes on storage appear here"
        } else {
            "${category.title} across your storage will appear here"
        }

        LibraryFileListScreen(
            title = category.title,
            subtitle = when {
                ui.scanning && rawItems.isEmpty() -> "Scanning…"
                else -> "${itemsLabel(visibleItems.size)} · ${formatSize(totalBytes)}"
            },
            items = visibleItems,
            allBucketEmpty = rawItems.isEmpty(),
            ui = ui,
            settings = settings,
            emptyIcon = visual.icon,
            emptyTitle = emptyTitle,
            emptyMessage = emptyMessage,
            showBack = true,
            sortOption = ui.sort,
            onSortChange = vm::setSort,
            onBack = { vm.openCategory(null) },
            vm = vm,
            onOpenArchive = onOpenArchive,
            onOpenImage = onOpenImage,
            onOpenVideo = onOpenVideo,
            onOpenText = onOpenText,
            onOpenPdf = onOpenPdf,
            modifier = modifier,
        )
    }
}

@Composable
fun RecentsScreen(
    vm: LibraryViewModel,
    settings: AppSettings,
    onOpenArchive: (String) -> Unit,
    onOpenImage: (List<String>, Int) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenText: (String, Boolean) -> Unit,
    onOpenPdf: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val visibleItems = remember(ui.recents, ui.query) { filterLibraryItems(ui.recents, ui.query) }

    LibraryFileListScreen(
        title = "Recents",
        subtitle = when {
            ui.scanning && ui.recents.isEmpty() -> "Scanning…"
            else -> itemsLabel(visibleItems.size)
        },
        items = visibleItems,
        allBucketEmpty = ui.recents.isEmpty(),
        ui = ui,
        settings = settings,
        emptyIcon = Icons.Rounded.Schedule,
        emptyTitle = "No recent files",
        emptyMessage = "Recently added or modified files across storage appear here",
        showBack = false,
        sortOption = null,
        onSortChange = {},
        onBack = {},
        vm = vm,
        onOpenArchive = onOpenArchive,
        onOpenImage = onOpenImage,
        onOpenVideo = onOpenVideo,
        onOpenText = onOpenText,
        onOpenPdf = onOpenPdf,
        modifier = modifier,
    )
}

@Composable
fun LibrarySelectionBar(
    vm: LibraryViewModel,
    isCategoriesTab: Boolean,
    modifier: Modifier = Modifier,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val pool = remember(ui.categories, ui.selectedCategory, ui.recents, isCategoriesTab) {
        if (isCategoriesTab) {
            ui.selectedCategory?.let { ui.categories[it] }.orEmpty()
        } else {
            ui.recents
        }
    }
    val selected = remember(ui.selection, pool) { pool.filter { it.path in ui.selection } }

    ItemsSelectionBar(
        selected = selected,
        onCopy = { vm.copySelection(selected, cut = false) },
        onCut = { vm.copySelection(selected, cut = true) },
        onShowDialog = vm::showDialog,
        modifier = modifier,
    )
}

@Composable
private fun CategoryHub(
    ui: LibraryUiState,
    vm: LibraryViewModel,
    settings: AppSettings,
    volumes: List<StorageVolumeInfo>,
    activeVolumePath: String?,
    onOpenFolder: (String) -> Unit,
    onOpenTrash: () -> Unit,
    onTogglePin: (String) -> Unit,
    onRefreshStorage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val primary = remember { context.zibzipApp.storage.primaryRoot.path }
    val shortcuts = remember(primary, settings.pinnedShortcuts) {
        buildQuickShortcuts(primaryRootPath = primary, pinnedPaths = settings.pinnedShortcuts)
    }
    LaunchedEffect(Unit) { onRefreshStorage() }

    val totalCount = remember(ui.summaries) { ui.summaries.values.sumOf { it.count } }
    val totalBytes = remember(ui.summaries) { ui.summaries.values.sumOf { it.totalBytes } }
    val subtitle = when {
        ui.scanning && !ui.scanned && totalCount == 0 -> "Scanning storage…"
        totalCount == 0 -> "Browse files by type"
        else -> "${itemsLabel(totalCount)} · ${formatSize(totalBytes)}"
    }

    Column(modifier = modifier.fillMaxSize()) {
        LibraryHeaderBar(
            title = "Categories",
            subtitle = subtitle,
            showBack = false,
            onBack = {},
            searchEnabled = false,
            onSearch = {},
            sortOption = null,
            onSortChange = {},
            scanning = ui.scanning,
            onRefresh = {
                onRefreshStorage()
                vm.scan()
            },
        )

        if (ui.scanning) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = LocalFloatingBarClearance.current,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (volumes.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "header_storage") {
                    Text(
                        text = "Storage",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.primary,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
                items(
                    items = volumes,
                    key = { "vol_${it.path}" },
                    span = { GridItemSpan(if (volumes.size == 1) maxLineSpan else 1) },
                ) { volume ->
                    StorageVolumeCard(
                        volume = volume,
                        isActive = volume.path == activeVolumePath,
                        compact = volumes.size > 1,
                        containerColor = cs.surfaceContainerLow,
                        onClick = { onOpenFolder(volume.path) },
                    )
                }
            }

            if (shortcuts.isNotEmpty() || settings.useTrash) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "section_quick_access") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Quick access",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.primary,
                            )
                            if (settings.pinnedShortcuts.isNotEmpty()) {
                                Text(
                                    text = "Hold pinned to remove",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(shortcuts, key = { "shortcut_${it.path}" }) { shortcut ->
                                ShortcutChipPill(
                                    shortcut = shortcut,
                                    containerColor = cs.surfaceContainerLow,
                                    onClick = { onOpenFolder(shortcut.path) },
                                    onLongClick = if (shortcut.pinned) {
                                        {
                                            onTogglePin(shortcut.path)
                                            context.zibzipApp.toast("Removed \"${shortcut.title}\" from shortcuts")
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                            if (settings.useTrash) {
                                item(key = "shortcut_trash") {
                                    ShortcutChipPill(
                                        shortcut = QuickAccessShortcut("Trash", "__trash__", Icons.Rounded.Delete),
                                        containerColor = cs.surfaceContainerLow,
                                        onClick = onOpenTrash,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (volumes.isNotEmpty() || shortcuts.isNotEmpty() || settings.useTrash) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "header_categories") {
                    Text(
                        text = "Categories",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    )
                }
            }

            items(FileCategory.entries, key = { it.name }) { category ->
                val summary = ui.summaries[category] ?: CategorySummary()
                CategoryTile(
                    category = category,
                    summary = summary,
                    scanning = ui.scanning && !ui.scanned,
                    onClick = { vm.openCategory(category) },
                )
            }
        }
    }
}

@Composable
private fun CategoryTile(
    category: FileCategory,
    summary: CategorySummary,
    scanning: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val visual = kindVisual(category.fileKind())
    val countLabel = when {
        scanning && summary.count == 0 -> "Scanning…"
        summary.count == 0 -> "Empty"
        else -> "${itemsLabel(summary.count)} · ${formatSize(summary.totalBytes)}"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = visual.container,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = visual.icon,
                        contentDescription = null,
                        tint = visual.content,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = category.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = countLabel,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LibraryFileListScreen(
    title: String,
    subtitle: String,
    items: List<FileItem>,
    allBucketEmpty: Boolean,
    ui: LibraryUiState,
    settings: AppSettings,
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector,
    emptyTitle: String,
    emptyMessage: String,
    showBack: Boolean,
    sortOption: SortOption?,
    onSortChange: (SortOption) -> Unit,
    onBack: () -> Unit,
    vm: LibraryViewModel,
    onOpenArchive: (String) -> Unit,
    onOpenImage: (List<String>, Int) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenText: (String, Boolean) -> Unit,
    onOpenPdf: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.zibzipApp

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            LibraryTopSection(
                title = title,
                subtitle = subtitle,
                showBack = showBack,
                ui = ui,
                visibleItems = items,
                sortOption = sortOption,
                onSortChange = onSortChange,
                onBack = onBack,
                vm = vm,
            )

            if (ui.scanning && !allBucketEmpty) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            }

            when {
                ui.scanning && !ui.scanned && items.isEmpty() -> LoadingState()
                ui.error != null && items.isEmpty() -> {
                    val denied = ui.error.contains("denied", ignoreCase = true) ||
                        ui.error.contains("permission", ignoreCase = true)
                    EmptyState(
                        icon = emptyIcon,
                        mascot = if (denied) MascotExpression.Locked else MascotExpression.Sad,
                        title = "Couldn't load files",
                        message = ui.error,
                        actionLabel = "Try again",
                        onAction = vm::scan,
                    )
                }

                items.isEmpty() && ui.query.isNotBlank() -> EmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = "No matches",
                    message = "No files match \"${ui.query}\"",
                    actionLabel = "Clear search",
                    onAction = vm::closeSearch,
                )

                items.isEmpty() -> EmptyState(
                    icon = emptyIcon,
                    title = emptyTitle,
                    message = emptyMessage,
                    actionLabel = "Refresh",
                    onAction = vm::scan,
                )

                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 340.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = LocalFloatingBarClearance.current),
                ) {
                    items(items, key = { it.path }) { item ->
                        val parentName = File(item.path).parentFile?.name
                        val rowSubtitle = if (parentName.isNullOrBlank()) {
                            "${formatSize(item.size)} · ${formatDate(item.lastModified)}"
                        } else {
                            "${formatSize(item.size)} · ${formatDate(item.lastModified)} · $parentName"
                        }
                        FileRow(
                            title = item.name,
                            subtitle = rowSubtitle,
                            kind = item.kind,
                            badge = item.typeLabel,
                            selected = item.path in ui.selection,
                            onClick = {
                                if (ui.selection.isNotEmpty()) {
                                    vm.toggleSelection(item.path)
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
                                    )
                                }
                            },
                            onLongClick = { vm.toggleSelection(item.path) },
                            dimmed = item.isHidden,
                            path = item.path,
                            lastModified = item.lastModified,
                        )
                    }
                }
            }
        }

        FileDialogsHost(
            app = app,
            dialog = ui.dialog,
            settings = settings,
            suggestedArchiveName = vm::suggestedArchiveName,
            onDismiss = vm::dismissDialog,
            onRename = vm::rename,
            onDelete = vm::delete,
            onCompress = vm::compress,
            onExtract = vm::extract,
        )
    }
}

@Composable
private fun LibraryTopSection(
    title: String,
    subtitle: String,
    showBack: Boolean,
    ui: LibraryUiState,
    visibleItems: List<FileItem>,
    sortOption: SortOption?,
    onSortChange: (SortOption) -> Unit,
    onBack: () -> Unit,
    vm: LibraryViewModel,
) {
    when {
        ui.selection.isNotEmpty() -> {
            val cs = MaterialTheme.colorScheme
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = vm::clearSelection) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear selection", tint = cs.primary)
                }
                Text(
                    text = "${ui.selection.size} selected",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = cs.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                )
                IconButton(onClick = { vm.selectAll(visibleItems) }) {
                    Icon(Icons.Rounded.SelectAll, contentDescription = "Select all", tint = cs.primary)
                }
            }
        }

        ui.searchOpen -> {
            val cs = MaterialTheme.colorScheme
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = vm::closeSearch) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close search", tint = cs.primary)
                }
                TextField(
                    value = ui.query,
                    onValueChange = vm::setQuery,
                    placeholder = { Text("Search $title") },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = cs.primary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                )
                if (ui.query.isNotEmpty()) {
                    IconButton(onClick = { vm.setQuery("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = cs.onSurfaceVariant)
                    }
                }
            }
        }

        else -> LibraryHeaderBar(
            title = title,
            subtitle = subtitle,
            showBack = showBack,
            onBack = onBack,
            searchEnabled = true,
            onSearch = vm::openSearch,
            sortOption = sortOption,
            onSortChange = onSortChange,
            scanning = ui.scanning,
            onRefresh = vm::scan,
        )
    }
}

@Composable
private fun LibraryHeaderBar(
    title: String,
    subtitle: String,
    showBack: Boolean,
    onBack: () -> Unit,
    searchEnabled: Boolean,
    onSearch: () -> Unit,
    sortOption: SortOption?,
    onSortChange: (SortOption) -> Unit,
    scanning: Boolean,
    onRefresh: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(start = if (showBack) 4.dp else 20.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to categories",
                    tint = cs.primary,
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (searchEnabled) {
            IconButton(onClick = onSearch) {
                Icon(Icons.Rounded.Search, contentDescription = "Search", tint = cs.primary)
            }
        }
        if (sortOption != null) {
            SortMenuButton(
                sort = sortOption,
                dismissOnFieldClick = true,
                onSelectField = { field ->
                    val ascending = if (field == sortOption.field) !sortOption.ascending else field != SortField.Date
                    onSortChange(sortOption.copy(field = field, ascending = ascending))
                },
            )
        }
        IconButton(onClick = onRefresh) {
            if (scanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = cs.primary,
                )
            } else {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = cs.primary)
            }
        }
    }
}
