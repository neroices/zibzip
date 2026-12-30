package dev.neroices.zibzip.ui.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.AppSettings
import dev.neroices.zibzip.domain.FileCategory
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.FileKind
import dev.neroices.zibzip.domain.SortField
import dev.neroices.zibzip.domain.SortOption
import dev.neroices.zibzip.domain.StorageVolumeInfo
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.components.EmptyState
import dev.neroices.zibzip.ui.components.FilePreviewContent
import dev.neroices.zibzip.ui.components.FileRow
import dev.neroices.zibzip.ui.components.LoadingState
import dev.neroices.zibzip.ui.components.MascotExpression
import dev.neroices.zibzip.ui.components.SortMenuButton
import dev.neroices.zibzip.ui.components.TopBarBlurSurface
import dev.neroices.zibzip.ui.components.TopBarOperationsButton
import dev.neroices.zibzip.ui.components.formatDate
import dev.neroices.zibzip.ui.components.kindVisual
import dev.neroices.zibzip.ui.components.rememberThumbnail
import dev.neroices.zibzip.ui.emptyMessageRes
import dev.neroices.zibzip.ui.emptyTitleRes
import dev.neroices.zibzip.ui.itemsLabel
import dev.neroices.zibzip.ui.label
import dev.neroices.zibzip.ui.files.FileDialogsHost
import dev.neroices.zibzip.ui.files.ItemsSelectionBar
import dev.neroices.zibzip.ui.files.LocalFloatingBarClearance
import dev.neroices.zibzip.ui.files.QuickAccessSection
import dev.neroices.zibzip.ui.files.StorageVolumeCard
import dev.neroices.zibzip.ui.files.TrashLocationCard
import dev.neroices.zibzip.ui.files.buildQuickShortcuts
import dev.neroices.zibzip.ui.files.openFileItem
import dev.neroices.zibzip.zibZipApp
import java.io.File

private fun FileCategory.fileKind(): FileKind = when (this) {
    FileCategory.Archives -> FileKind.Archive
    FileCategory.Apps -> FileKind.Apk
    FileCategory.Images -> FileKind.Image
    FileCategory.Videos -> FileKind.Video
    FileCategory.Audio -> FileKind.Audio
    FileCategory.Documents -> FileKind.Document
}

private const val HUB_RECENTS_LIMIT = 12

@Composable
fun LibraryScreen(
    vm: LibraryViewModel,
    settings: AppSettings,
    onOpenArchive: (String) -> Unit,
    onShowDetails: (String) -> Unit,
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
    onBack: () -> Unit = {},
) {
    val ui by vm.ui.collectAsStateWithLifecycle()

    AnimatedContent(
        targetState = ui.subpage,
        transitionSpec = {
            val forward = targetState != LibrarySubpage.Hub
            val slideSpec = tween<androidx.compose.ui.unit.IntOffset>(durationMillis = 200, easing = FastOutSlowInEasing)
            val fadeSpec = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)
            val enter = slideInHorizontally(animationSpec = slideSpec) { width ->
                if (forward) width / 6 else -width / 6
            } + fadeIn(animationSpec = fadeSpec)
            val exit = slideOutHorizontally(animationSpec = slideSpec) { width ->
                if (forward) -width / 6 else width / 6
            } + fadeOut(animationSpec = fadeSpec)
            enter togetherWith exit
        },
        label = "library_subpage_navigation",
        modifier = modifier.fillMaxSize(),
    ) { subpage ->
        when (subpage) {
            LibrarySubpage.Hub -> LibraryHub(
                ui = ui,
                vm = vm,
                settings = settings,
                volumes = volumes,
                activeVolumePath = activeVolumePath,
                onOpenFolder = onOpenFolder,
                onOpenTrash = onOpenTrash,
                onTogglePin = onTogglePin,
                onRefreshStorage = onRefreshStorage,
                onOpenArchive = onOpenArchive,
                onShowDetails = onShowDetails,
                onOpenImage = onOpenImage,
                onOpenVideo = onOpenVideo,
                onOpenText = onOpenText,
                onOpenPdf = onOpenPdf,
                onBack = onBack,
                modifier = Modifier.fillMaxSize(),
            )

            LibrarySubpage.AllRecents -> {
                val visibleItems = remember(ui.recents, ui.query) { filterLibraryItems(ui.recents, ui.query) }
                LibraryFileListScreen(
                    title = stringResource(R.string.library_recents),
                    subtitle = when {
                        ui.scanning && ui.recents.isEmpty() -> stringResource(R.string.library_scanning)
                        else -> itemsLabel(visibleItems.size)
                    },
                    items = visibleItems,
                    allBucketEmpty = ui.recents.isEmpty(),
                    ui = ui,
                    settings = settings,
                    emptyIcon = Icons.Rounded.Schedule,
                    emptyTitle = stringResource(R.string.library_no_recent_title),
                    emptyMessage = stringResource(R.string.library_no_recent_message),
                    showBack = true,
                    sortOption = null,
                    onSortChange = {},
                    onBack = vm::openHub,
                    vm = vm,
                    onOpenArchive = onOpenArchive,
                    onShowDetails = onShowDetails,
                    onOpenImage = onOpenImage,
                    onOpenVideo = onOpenVideo,
                    onOpenText = onOpenText,
                    onOpenPdf = onOpenPdf,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            is LibrarySubpage.Category -> {
                val category = subpage.category
                val rawItems = remember(ui.categories, category) { ui.categories[category].orEmpty() }
                val visibleItems = remember(rawItems, ui.query) { filterLibraryItems(rawItems, ui.query) }
                val totalBytes = remember(visibleItems) { visibleItems.sumOf { it.size } }
                val visual = kindVisual(category.fileKind())
                val emptyTitle = stringResource(category.emptyTitleRes)
                val emptyMessage = stringResource(category.emptyMessageRes)

                LibraryFileListScreen(
                    title = category.label(),
                    subtitle = when {
                        ui.scanning && rawItems.isEmpty() -> stringResource(R.string.library_scanning)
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
                    onBack = vm::openHub,
                    vm = vm,
                    onOpenArchive = onOpenArchive,
                    onShowDetails = onShowDetails,
                    onOpenImage = onOpenImage,
                    onOpenVideo = onOpenVideo,
                    onOpenText = onOpenText,
                    onOpenPdf = onOpenPdf,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
fun LibrarySelectionBar(
    vm: LibraryViewModel,
    modifier: Modifier = Modifier,
    onOpenLocation: ((String) -> Unit)? = null,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val pool = remember(ui.categories, ui.subpage, ui.recents) {
        when (val subpage = ui.subpage) {
            LibrarySubpage.Hub, LibrarySubpage.AllRecents -> ui.recents
            is LibrarySubpage.Category -> ui.categories[subpage.category].orEmpty()
        }
    }
    val selected = remember(ui.selection, pool) { pool.filter { it.path in ui.selection } }

    ItemsSelectionBar(
        selected = selected,
        onCopy = { vm.copySelection(selected, cut = false) },
        onCut = { vm.copySelection(selected, cut = true) },
        onShowDialog = vm::showDialog,
        onOpenLocation = onOpenLocation?.let { cb ->
            { item ->
                vm.clearSelection()
                cb(item.parentPath)
            }
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryHub(
    ui: LibraryUiState,
    vm: LibraryViewModel,
    settings: AppSettings,
    volumes: List<StorageVolumeInfo>,
    activeVolumePath: String?,
    onOpenFolder: (String) -> Unit,
    onOpenTrash: () -> Unit,
    onTogglePin: (String) -> Unit,
    onRefreshStorage: () -> Unit,
    onOpenArchive: (String) -> Unit,
    onShowDetails: (String) -> Unit,
    onOpenImage: (List<String>, Int) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenText: (String, Boolean) -> Unit,
    onOpenPdf: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val app = context.zibZipApp
    val cs = MaterialTheme.colorScheme
    val primary = remember { app.storage.primaryRoot.path }
    val shortcuts = remember(primary, settings.pinnedShortcuts, volumes) {
        buildQuickShortcuts(
            primaryRootPath = primary,
            pinnedPaths = settings.pinnedShortcuts,
            volumeRootPaths = volumes.map { it.path },
        )
    }
    LaunchedEffect(Unit) {
        onRefreshStorage()
        vm.scanIfNeeded()
    }

    val hubRecents = remember(ui.recents) { ui.recents.take(HUB_RECENTS_LIMIT) }
    val totalCount = remember(ui.summaries) { ui.summaries.values.sumOf { it.count } }
    val totalBytes = remember(ui.summaries) { ui.summaries.values.sumOf { it.totalBytes } }
    val subtitle = when {
        ui.scanning && !ui.scanned && totalCount == 0 -> stringResource(R.string.library_scanning_storage)
        totalCount == 0 -> stringResource(R.string.library_hub_empty_subtitle)
        else -> "${itemsLabel(totalCount)} · ${formatSize(totalBytes)}"
    }

    val hubHaze = rememberHazeState()
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeightDp = with(LocalDensity.current) { topBarHeightPx.toDp() }

    Box(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(hubHaze)) {
            LibraryPullToRefresh(
                isScanning = ui.scanning,
                onRefresh = {
                    onRefreshStorage()
                    vm.scan()
                },
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = topBarHeightDp + 12.dp,
                        bottom = LocalFloatingBarClearance.current,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "section_recents") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.library_recents),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.primary,
                            )
                            if (ui.recents.isNotEmpty()) {
                                TextButton(
                                    onClick = { vm.openSubpage(LibrarySubpage.AllRecents) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 44.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_see_all),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = cs.primary,
                                    )
                                }
                            }
                        }

                        when {
                            ui.scanning && !ui.scanned && hubRecents.isEmpty() -> {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = cs.surfaceContainerLow,
                                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = cs.primary,
                                        )
                                        Text(
                                            text = stringResource(R.string.library_scanning_recent),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            hubRecents.isEmpty() -> {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = cs.surfaceContainerLow,
                                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = stringResource(R.string.library_no_recent_yet),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                    )
                                }
                            }

                            else -> LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(hubRecents, key = { "recent_${it.path}" }) { item ->
                                    RecentEntryCard(
                                        item = item,
                                        selected = item.path in ui.selection,
                                        onClick = {
                                            if (ui.selection.isNotEmpty()) {
                                                vm.toggleSelection(item.path)
                                            } else {
                                                openFileItem(
                                                    context = context,
                                                    item = item,
                                                    items = ui.recents,
                                                    onOpenArchive = onOpenArchive,
                                                    onOpenImage = onOpenImage,
                                                    onOpenVideo = onOpenVideo,
                                                    onOpenText = onOpenText,
                                                    onOpenPdf = onOpenPdf,
                                                    onShowDetails = onShowDetails,
                                                )
                                            }
                                        },
                                        onLongClick = { vm.toggleSelection(item.path) },
                                    )
                                }
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }, key = "header_categories") {
                    Text(
                        text = stringResource(R.string.library_categories_header),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                    )
                }

                items(FileCategory.entries, key = { it.name }) { category ->
                    val summary = ui.summaries[category] ?: CategorySummary()
                    CategoryTile(
                        category = category,
                        summary = summary,
                        scanning = ui.scanning && !ui.scanned,
                        onClick = { vm.openSubpage(LibrarySubpage.Category(category)) },
                    )
                }

                if (shortcuts.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "section_quick_access") {
                        QuickAccessSection(
                            shortcuts = shortcuts,
                            hasPinned = settings.pinnedShortcuts.isNotEmpty(),
                            onOpen = onOpenFolder,
                            onUnpinShortcut = { path ->
                                onTogglePin(path)
                                app.toast(resources.getString(R.string.files_removed_shortcut_toast, File(path).name))
                            },
                            chipContainerColor = cs.surfaceContainerLow,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }

                if (volumes.isNotEmpty() || settings.useTrash) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "header_storage") {
                        Text(
                            text = stringResource(R.string.nav_storage),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.primary,
                            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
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
                            compact = true,
                            containerColor = cs.surfaceContainerLow,
                            onClick = { onOpenFolder(volume.path) },
                        )
                    }
                    if (settings.useTrash) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "location_trash") {
                            TrashLocationCard(
                                onClick = onOpenTrash,
                                compact = true,
                                totalBytes = volumes.firstOrNull()?.totalBytes ?: 0L,
                                containerColor = cs.surfaceContainerLow,
                            )
                        }
                    }
                }
            }
            }
        }

        TopBarBlurSurface(
            hazeState = hubHaze,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .onSizeChanged { topBarHeightPx = it.height },
        ) {
            if (ui.selection.isNotEmpty()) {
                LibrarySelectionHeader(
                    selectedCount = ui.selection.size,
                    onClear = vm::clearSelection,
                    onSelectAll = { vm.selectAll(hubRecents) },
                )
            } else {
                LibraryHeaderBar(
                    title = stringResource(R.string.nav_library),
                    subtitle = subtitle,
                    showBack = true,
                    onBack = onBack,
                    searchEnabled = false,
                    onSearch = {},
                    sortOption = null,
                    onSortChange = {},
                )
            }
        }

        FileDialogsHost(
            app = app,
            dialog = ui.dialog,
            settings = settings,
            suggestedArchiveName = vm::suggestedArchiveName,
            onDismiss = vm::dismissDialog,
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentEntryCard(
    item: FileItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val visual = kindVisual(item.kind)
    val thumbnail by rememberThumbnail(item.path, item.kind, item.lastModified)
    val parentName = remember(item.path) { File(item.path).parentFile?.name.orEmpty() }
    val meta = if (parentName.isEmpty()) {
        formatSize(item.size)
    } else {
        "${formatSize(item.size)} · $parentName"
    }
    val shape = RoundedCornerShape(14.dp)

    Surface(
        shape = shape,
        color = if (selected) cs.primaryContainer.copy(alpha = 0.35f) else cs.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) cs.primary.copy(alpha = 0.7f) else cs.outlineVariant.copy(alpha = 0.25f),
        ),
        modifier = Modifier
            .width(204.dp)
            .heightIn(min = 60.dp)
            .clip(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) cs.primary else visual.container),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = cs.onPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    FilePreviewContent(
                        title = item.name,
                        path = item.path,
                        kind = item.kind,
                        visual = visual,
                        thumbnail = thumbnail,
                        iconSize = 20.dp,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
        scanning && summary.count == 0 -> stringResource(R.string.library_scanning)
        summary.count == 0 -> stringResource(R.string.trash_subtitle_empty)
        else -> "${summary.count} · ${formatSize(summary.totalBytes)}"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.25f)),
        modifier = Modifier.heightIn(min = 56.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = visual.container,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = visual.icon,
                        contentDescription = null,
                        tint = visual.content,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.label(),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LibrarySelectionHeader(
    selectedCount: Int,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClear) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear_selection), tint = cs.primary)
        }
        Text(
            text = stringResource(R.string.selection_count, selectedCount),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = cs.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        )
        TopBarOperationsButton()
        IconButton(onClick = onSelectAll) {
            Icon(Icons.Rounded.SelectAll, contentDescription = stringResource(R.string.action_select_all), tint = cs.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    onShowDetails: (String) -> Unit,
    onOpenImage: (List<String>, Int) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenText: (String, Boolean) -> Unit,
    onOpenPdf: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val app = context.zibZipApp

    val listHaze = rememberHazeState()
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeightDp = with(LocalDensity.current) { topBarHeightPx.toDp() }

    Box(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(listHaze)) {
            LibraryPullToRefresh(
                isScanning = ui.scanning && (ui.scanned || !allBucketEmpty),
                onRefresh = vm::scan,
            ) {
                when {
                    ui.scanning && !ui.scanned && items.isEmpty() -> Box(Modifier.fillMaxSize().padding(top = topBarHeightDp)) {
                        LoadingState()
                    }
                    ui.error != null && items.isEmpty() -> {
                        val denied = ui.errorDenied
                        ScrollableEmptyContainer { height ->
                            EmptyState(
                                icon = emptyIcon,
                                mascot = if (denied) MascotExpression.Locked else MascotExpression.Sad,
                                title = stringResource(R.string.library_load_failed_title),
                                message = ui.error,
                                actionLabel = stringResource(R.string.action_try_again),
                                onAction = vm::scan,
                                modifier = Modifier.fillMaxWidth().height(height),
                            )
                        }
                    }

                    items.isEmpty() && ui.query.isNotBlank() -> ScrollableEmptyContainer { height ->
                        EmptyState(
                            icon = Icons.Rounded.SearchOff,
                            title = stringResource(R.string.files_no_matches_title),
                            message = stringResource(R.string.library_no_matches_message, ui.query),
                            actionLabel = stringResource(R.string.action_clear_search),
                            onAction = vm::closeSearch,
                            modifier = Modifier.fillMaxWidth().height(height),
                        )
                    }

                    items.isEmpty() -> ScrollableEmptyContainer { height ->
                        EmptyState(
                            icon = emptyIcon,
                            title = emptyTitle,
                            message = emptyMessage,
                            actionLabel = stringResource(R.string.action_refresh),
                            onAction = vm::scan,
                            modifier = Modifier.fillMaxWidth().height(height),
                        )
                    }

                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 340.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = topBarHeightDp + 4.dp,
                            bottom = LocalFloatingBarClearance.current,
                        ),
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
                                            onShowDetails = onShowDetails,
                                        )
                                    }
                                },
                                onLongClick = { vm.toggleSelection(item.path) },
                                dimmed = item.isHidden,
                                path = item.path,
                                lastModified = item.lastModified,
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }

        TopBarBlurSurface(
            hazeState = listHaze,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .onSizeChanged { topBarHeightPx = it.height },
        ) {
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
        }

        FileDialogsHost(
            app = app,
            dialog = ui.dialog,
            settings = settings,
            suggestedArchiveName = vm::suggestedArchiveName,
            onDismiss = vm::dismissDialog,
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
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear_selection), tint = cs.primary)
                }
                Text(
                    text = stringResource(R.string.selection_count, ui.selection.size),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = cs.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                )
                TopBarOperationsButton()
                IconButton(onClick = { vm.selectAll(visibleItems) }) {
                    Icon(Icons.Rounded.SelectAll, contentDescription = stringResource(R.string.action_select_all), tint = cs.primary)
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
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_close_search), tint = cs.primary)
                }
                TextField(
                    value = ui.query,
                    onValueChange = vm::setQuery,
                    placeholder = { Text(stringResource(R.string.library_search_placeholder, title)) },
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
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear), tint = cs.onSurfaceVariant)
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
        )
    }
}

@Composable
private fun ScrollableEmptyContainer(
    content: @Composable (androidx.compose.ui.unit.Dp) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        content(maxHeight)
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
                    contentDescription = stringResource(R.string.action_back),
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
        TopBarOperationsButton()
        if (searchEnabled) {
            IconButton(onClick = onSearch) {
                Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.action_search), tint = cs.primary)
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
    }
}

/** Shows the pull indicator only for real pulls; automatic scans already show their own progress. */
@Composable
private fun LibraryPullToRefresh(
    isScanning: Boolean,
    onRefresh: () -> Unit,
    content: @Composable () -> Unit,
) {
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(isScanning) {
        if (!isScanning) pulled = false
    }
    PullToRefreshBox(
        isRefreshing = pulled && isScanning,
        onRefresh = {
            pulled = true
            onRefresh()
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        content()
    }
}
