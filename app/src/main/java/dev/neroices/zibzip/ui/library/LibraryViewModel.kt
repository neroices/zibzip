package dev.neroices.zibzip.ui.library

import android.app.Application
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.neroices.zibzip.R
import dev.neroices.zibzip.ZibZipApp
import dev.neroices.zibzip.data.IoSupport
import dev.neroices.zibzip.data.TrashManager
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.ConflictPolicy
import dev.neroices.zibzip.domain.FileCategory
import dev.neroices.zibzip.domain.FileClipboard
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.FileTypes
import dev.neroices.zibzip.domain.OperationKind
import dev.neroices.zibzip.domain.ProgressListener
import dev.neroices.zibzip.domain.ProtectedStoragePaths
import dev.neroices.zibzip.domain.SortField
import dev.neroices.zibzip.domain.SortOption
import dev.neroices.zibzip.domain.ZibZipException
import dev.neroices.zibzip.ui.files.FileDialog
import dev.neroices.zibzip.ui.files.suggestedArchiveName
import dev.neroices.zibzip.ui.label
import dev.neroices.zibzip.ui.userMessage
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_RECENTS = 200
private const val MAX_CATEGORY_ITEMS = 2_000
private const val DISK_CATEGORY_SCAN_LIMIT = 50_000

sealed interface LibrarySubpage {
    data object Hub : LibrarySubpage
    data object AllRecents : LibrarySubpage
    data class Category(val category: FileCategory) : LibrarySubpage
}

data class CategorySummary(
    val count: Int = 0,
    val totalBytes: Long = 0L,
)

data class LibraryUiState(
    val categories: Map<FileCategory, List<FileItem>> = FileCategory.entries.associateWith { emptyList() },
    val summaries: Map<FileCategory, CategorySummary> = FileCategory.entries.associateWith { CategorySummary() },
    val recents: List<FileItem> = emptyList(),
    val subpage: LibrarySubpage = LibrarySubpage.Hub,
    val sort: SortOption = SortOption(SortField.Date, ascending = false),
    val searchOpen: Boolean = false,
    val query: String = "",
    val selection: Set<String> = emptySet(),
    val scanning: Boolean = false,
    val scanned: Boolean = false,
    val error: String? = null,
    val errorDenied: Boolean = false,
    val dialog: FileDialog? = null,
)

internal data class LibrarySnapshot(
    val categories: Map<FileCategory, List<FileItem>>,
    val summaries: Map<FileCategory, CategorySummary>,
    val recents: List<FileItem>,
)

internal fun isVisibleLibraryPath(path: String, showHidden: Boolean): Boolean {
    if (path.contains("/${TrashManager.TRASH_DIR_NAME}/")) return false
    if (!showHidden && path.contains("/.")) return false
    return true
}

internal fun mergeLibraryItems(
    mediaStoreCategoryItems: List<FileItem>,
    mediaStoreRecents: List<FileItem>,
    diskCategoryItems: List<FileItem>,
    sort: SortOption,
    recentsLimit: Int = MAX_RECENTS,
    categoryLimit: Int = MAX_CATEGORY_ITEMS,
): LibrarySnapshot {
    val byPath = LinkedHashMap<String, FileItem>(mediaStoreCategoryItems.size + diskCategoryItems.size)
    for (item in mediaStoreCategoryItems) byPath[item.path] = item
    for (item in diskCategoryItems) byPath[item.path] = item

    val grouped = FileCategory.entries.associateWith { mutableListOf<FileItem>() }
    for (item in byPath.values) {
        val category = FileTypes.categoryOf(item) ?: continue
        grouped.getValue(category).add(item)
    }
    byPath.clear()

    val summaries = FileCategory.entries.associateWith { category ->
        val list = grouped.getValue(category)
        CategorySummary(count = list.size, totalBytes = list.sumOf { it.size })
    }
    val comparator = sort.comparator()
    val sortedCategories = FileCategory.entries.associateWith { category ->
        grouped.getValue(category).sortedWith(comparator).take(categoryLimit)
    }
    grouped.values.forEach { it.clear() }

    val recentsByPath = LinkedHashMap<String, FileItem>(mediaStoreRecents.size + diskCategoryItems.size)
    for (item in mediaStoreRecents) recentsByPath[item.path] = item
    for (item in diskCategoryItems) recentsByPath[item.path] = item
    val recents = recentsByPath.values
        .filter { !it.isDirectory }
        .sortedByDescending { it.lastModified }
        .take(recentsLimit)

    return LibrarySnapshot(
        categories = sortedCategories,
        summaries = summaries,
        recents = recents,
    )
}

internal fun filterLibraryItems(items: List<FileItem>, query: String): List<FileItem> {
    val q = query.trim()
    if (q.isEmpty()) return items
    return items.filter { it.name.contains(q, ignoreCase = true) }
}

internal fun shouldStartInitialLibraryScan(
    hasAccess: Boolean,
    scanned: Boolean,
    scanning: Boolean,
): Boolean = hasAccess && !scanned && !scanning

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ZibZipApp
    private val _ui = MutableStateFlow(LibraryUiState())
    val ui: StateFlow<LibraryUiState> = _ui.asStateFlow()

    private var scanJob: Job? = null
    private var isActive = false

    init {
        viewModelScope.launch {
            app.settings.settings.map { it.showHidden }.distinctUntilChanged().collect {
                if (isActive) scan() else markScanStale()
            }
        }
        viewModelScope.launch {
            app.runner.results.collect {
                if (isActive) scan() else markScanStale()
            }
        }
    }

    /** The Library screen decides when scanning is worth it. */
    fun setActive(active: Boolean) {
        isActive = active
        if (active) {
            scanIfNeeded()
        } else {
            scanJob?.cancel()
            scanJob = null
            _ui.update { it.copy(scanning = false) }
        }
    }

    private fun markScanStale() {
        _ui.update { if (it.scanned) it.copy(scanned = false) else it }
    }

    fun scanIfNeeded() {
        val current = _ui.value
        if (shouldStartInitialLibraryScan(app.storage.hasAccess(), current.scanned, current.scanning)) {
            scan()
        }
    }

    fun scan() {
        if (!app.storage.hasAccess()) {
            _ui.update { it.copy(scanning = false, scanned = false) }
            return
        }
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            val showHidden = app.settings.settings.value.showHidden
            val sort = _ui.value.sort
            _ui.update { it.copy(scanning = true, error = null) }
            try {
                val mediaStore = withContext(Dispatchers.IO) { queryMediaStore(showHidden) }
                if (mediaStore.categoryItems.isNotEmpty() || mediaStore.recents.isNotEmpty()) {
                    applySnapshot(
                        withContext(Dispatchers.Default) {
                            mergeLibraryItems(
                                mediaStoreCategoryItems = mediaStore.categoryItems,
                                mediaStoreRecents = mediaStore.recents,
                                diskCategoryItems = emptyList(),
                                sort = sort,
                            )
                        },
                    )
                }

                val diskItems = withContext(Dispatchers.IO) { scanDiskCategories(showHidden) }
                applySnapshot(
                    withContext(Dispatchers.Default) {
                        mergeLibraryItems(
                            mediaStoreCategoryItems = mediaStore.categoryItems,
                            mediaStoreRecents = mediaStore.recents,
                            diskCategoryItems = diskItems,
                            sort = sort,
                        )
                    },
                )
                _ui.update { it.copy(scanning = false, scanned = true, errorDenied = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val denied = t is ZibZipException.PermissionDenied ||
                    t is ZibZipException.ShizukuRequired ||
                    t is SecurityException
                _ui.update { it.copy(scanning = false, scanned = true, error = t.userMessage(app), errorDenied = denied) }
            }
        }
    }

    private fun applySnapshot(snapshot: LibrarySnapshot) {
        _ui.update { state ->
            state.copy(
                categories = snapshot.categories,
                summaries = snapshot.summaries,
                recents = snapshot.recents,
                selection = state.selection.filter { path ->
                    snapshot.recents.any { it.path == path } ||
                        snapshot.categories.values.any { list -> list.any { it.path == path } }
                }.toSet(),
            )
        }
    }

    private data class MediaStoreResult(
        val categoryItems: List<FileItem>,
        val recents: List<FileItem>,
    )

    private fun queryMediaStore(showHidden: Boolean): MediaStoreResult {
        val categoryItems = mutableListOf<FileItem>()
        val recents = mutableListOf<FileItem>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
        )
        try {
            app.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                while (cursor.moveToNext()) {
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    if (path.isNullOrBlank() || !isVisibleLibraryPath(path, showHidden)) continue
                    val name = (if (nameCol >= 0) cursor.getString(nameCol) else null)
                        ?.takeIf { it.isNotBlank() }
                        ?: path.substringAfterLast('/')
                    if (!showHidden && name.startsWith(".")) continue
                    val kind = FileTypes.kindOf(name, isDirectory = false)
                    val isCategorized = FileTypes.categoryOf(kind) != null
                    val needRecent = recents.size < MAX_RECENTS
                    if (!isCategorized && !needRecent) continue
                    // MediaStore only lists existing files; statting each row is too slow.
                    val file = File(path)
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else file.length()
                    val dateSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    val modifiedMs = if (dateSec > 0L) dateSec * 1000L else file.lastModified()
                    val item = FileItem(
                        path = path,
                        name = name,
                        isDirectory = false,
                        size = size,
                        lastModified = modifiedMs,
                        isHidden = name.startsWith(".") || path.contains("/."),
                    )
                    if (isCategorized) categoryItems.add(item)
                    if (needRecent) recents.add(item)
                }
            }
        } catch (_: SecurityException) {
            // Storage permission may be revoked mid-query
        } catch (_: IllegalStateException) {
            // ContentResolver query may fail on unmounted media volumes
        }
        return MediaStoreResult(categoryItems, recents)
    }

    private suspend fun scanDiskCategories(showHidden: Boolean): List<FileItem> {
        val found = mutableListOf<FileItem>()
        val categoryExtensions = FileTypes.libraryCategoryExtensions()
        for (vol in app.storage.volumes(withStats = false)) {
            app.lister.search(
                root = File(vol.path),
                showHidden = showHidden,
                limit = DISK_CATEGORY_SCAN_LIMIT,
                extensions = categoryExtensions,
                accept = { name, isDir ->
                    !isDir && FileTypes.categoryOf(FileTypes.kindOf(name, isDirectory = false)) != null
                },
            ).collect { batch ->
                for (item in batch) {
                    if (isVisibleLibraryPath(item.path, showHidden)) found.add(item)
                }
            }
        }
        return found
    }

    fun openSubpage(subpage: LibrarySubpage) {
        _ui.update {
            it.copy(
                subpage = subpage,
                selection = emptySet(),
                searchOpen = false,
                query = "",
            )
        }
    }

    fun openHub() = openSubpage(LibrarySubpage.Hub)

    fun openSearch() = _ui.update { it.copy(searchOpen = true) }

    fun closeSearch() = _ui.update { it.copy(searchOpen = false, query = "") }

    fun setQuery(query: String) = _ui.update { it.copy(query = query) }

    fun setSort(option: SortOption) {
        _ui.update { state ->
            val comparator = option.comparator()
            val sorted = state.categories.mapValues { (_, list) -> list.sortedWith(comparator) }
            state.copy(sort = option, categories = sorted)
        }
    }

    fun toggleSelection(path: String) {
        _ui.update { state ->
            val next = if (path in state.selection) state.selection - path else state.selection + path
            state.copy(selection = next)
        }
    }

    fun selectAll(visibleItems: List<FileItem>) {
        _ui.update { it.copy(selection = visibleItems.mapTo(LinkedHashSet()) { item -> item.path }) }
    }

    fun clearSelection() {
        _ui.update { it.copy(selection = emptySet()) }
    }

    fun onTabExit() {
        _ui.update {
            it.copy(
                subpage = LibrarySubpage.Hub,
                selection = emptySet(),
                searchOpen = false,
                query = "",
            )
        }
    }

    fun handleBack(): Boolean {
        val state = _ui.value
        return when {
            state.selection.isNotEmpty() -> {
                clearSelection()
                true
            }

            state.searchOpen -> {
                closeSearch()
                true
            }

            state.subpage != LibrarySubpage.Hub -> {
                openHub()
                true
            }

            else -> false
        }
    }

    fun showDialog(dialog: FileDialog) = _ui.update { it.copy(dialog = dialog) }

    fun dismissDialog() = _ui.update { it.copy(dialog = null) }

    fun copySelection(items: List<FileItem>, cut: Boolean) {
        val paths = items.map { it.path }
        if (paths.isEmpty()) return
        app.clipboard.value = FileClipboard(paths, cut)
        clearSelection()
    }

    fun rename(item: FileItem, newName: String) {
        dismissDialog()
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { app.fileOps.rename(File(item.path), newName) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                app.toast(t.userMessage(app))
            }
            clearSelection()
            scan()
        }
    }

    fun delete(items: List<FileItem>, permanent: Boolean? = null) {
        dismissDialog()
        val files = items.map { File(it.path) }
        val forcePermanent = files.any {
            app.trash.isInsideTrash(it) || ProtectedStoragePaths.isRestrictedAndroidPath(it.path)
        }
        val useTrash = when {
            forcePermanent -> false
            permanent != null -> !permanent
            else -> app.settings.settings.value.useTrash
        }
        val res = app.resources
        val actionTitle = if (useTrash) {
            res.getString(R.string.op_moving_to_trash)
        } else {
            res.getQuantityString(R.plurals.op_deleting_items, files.size, files.size)
        }
        if (startOp(actionTitle, trackSpeed = false) { p ->
                if (useTrash) {
                    val count = app.trash.moveToTrash(files, p)
                    res.getQuantityString(R.plurals.op_moved_to_trash, count, count)
                } else {
                    val count = app.fileOps.delete(files, p)
                    res.getQuantityString(R.plurals.op_deleted_items, count, count)
                }
            }
        ) clearSelection()
    }

    fun compress(
        items: List<FileItem>,
        baseName: String,
        format: ArchiveFormat,
        level: Int,
        password: String?,
        keepScreenOn: Boolean = false,
        destDirPath: String? = null,
        encryptHeader: Boolean = false,
        deleteSources: Boolean = false,
    ) {
        dismissDialog()
        app.settings.update {
            it.copy(
                keepScreenOn = keepScreenOn,
                compressFormat = format,
                compressLevel = if (format.hasLevel) level else it.compressLevel,
            )
        }
        val dir = destDirPath?.takeIf { it.isNotBlank() }?.let(::File)
            ?: items.firstOrNull()?.let { File(it.path).parentFile }
            ?: app.storage.primaryRoot
        val clean = baseName.trim().ifEmpty { app.getString(R.string.default_archive_name) }
        val fileName = if (clean.lowercase().endsWith(format.primarySuffix)) clean else clean + format.primarySuffix
        val files = items.map { File(it.path) }
        val effectivePassword = password?.takeIf { it.isNotEmpty() }
        if (startOp(
                app.getString(R.string.op_compressing_to, fileName),
                keepScreenOn = keepScreenOn,
                kind = OperationKind.Compress,
            ) { p ->
                val out = IoSupport.uniqueChild(dir, fileName)
                app.archives.create(
                    sources = files,
                    output = out,
                    format = format,
                    level = level,
                    password = effectivePassword,
                    progress = p,
                    encryptHeader = encryptHeader,
                )
                if (deleteSources && files.isNotEmpty()) {
                    app.archives.verifyArchive(out, effectivePassword)
                    app.fileOps.delete(files)
                }
                app.getString(R.string.op_created_named, out.name)
            }
        ) clearSelection()
    }

    fun extract(
        archive: FileItem,
        destPath: String,
        conflict: ConflictPolicy,
        password: String?,
        keepScreenOn: Boolean = false,
    ) {
        dismissDialog()
        app.settings.update { it.copy(keepScreenOn = keepScreenOn) }
        val file = File(archive.path)
        val dest = File(destPath)
        val res = app.resources
        if (startOp(
                res.getString(R.string.op_extracting_named, file.name),
                keepScreenOn = keepScreenOn,
                kind = OperationKind.Extract,
            ) { p ->
                val resolver = if (conflict == ConflictPolicy.Ask) app.runner.createConflictResolver() else null
                val count = app.archives.extract(
                    archive = file,
                    destDir = dest,
                    password = password?.takeIf { it.isNotEmpty() },
                    conflict = conflict,
                    progress = p,
                    conflictResolver = resolver,
                )
                res.getQuantityString(R.plurals.op_extracted_files_to, count, count, dest.name)
            }
        ) clearSelection()
    }

    fun suggestedArchiveName(items: List<FileItem>): String =
        suggestedArchiveName(items, (_ui.value.subpage as? LibrarySubpage.Category)?.category?.label(app))

    private fun startOp(
        title: String,
        keepScreenOn: Boolean = false,
        trackSpeed: Boolean = true,
        kind: OperationKind = OperationKind.Other,
        block: suspend (ProgressListener) -> String,
    ): Boolean {
        val started = app.runner.start(title, keepScreenOn, trackSpeed, kind, block)
        if (!started) app.toast(app.getString(R.string.op_too_many_running))
        return started
    }
}
