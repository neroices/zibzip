package dev.neroices.zibzip.ui.files

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.neroices.zibzip.R
import dev.neroices.zibzip.ZibZipApp
import dev.neroices.zibzip.data.AppSettings
import dev.neroices.zibzip.data.FolderStats
import dev.neroices.zibzip.data.IoSupport
import dev.neroices.zibzip.data.TrashedItem
import dev.neroices.zibzip.data.TrashStats
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.ConflictPolicy
import dev.neroices.zibzip.domain.FileClipboard
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.OperationKind
import dev.neroices.zibzip.domain.ProgressListener
import dev.neroices.zibzip.domain.ProtectedStoragePaths
import dev.neroices.zibzip.domain.ShizukuAccessReason
import dev.neroices.zibzip.domain.StorageVolumeInfo
import dev.neroices.zibzip.domain.ZibZipException
import dev.neroices.zibzip.ui.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Modal dialogs the Files tab can show. */
sealed interface FileDialog {
    data object NewFolder : FileDialog
    data object NewFile : FileDialog
    data class Rename(val item: FileItem) : FileDialog
    data class Delete(val items: List<FileItem>) : FileDialog
    data class Details(val items: List<FileItem>) : FileDialog
    data class Compress(val items: List<FileItem>) : FileDialog
    data class Extract(val archive: FileItem) : FileDialog
}

data class FilesUiState(
    val hasAccess: Boolean = true,
    val volumes: List<StorageVolumeInfo> = emptyList(),
    /** Open folder, or `null` for the "all storage volumes" screen. */
    val path: String? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val errorDenied: Boolean = false,
    val shizukuReason: ShizukuAccessReason? = null,
    val selection: Set<String> = emptySet(),
    val searchOpen: Boolean = false,
    val query: String = "",
    val searchRunning: Boolean = false,
    val dialog: FileDialog? = null,
) {
    val isSearching: Boolean get() = searchOpen && query.isNotBlank()

    /** True when "back" has nowhere further to go inside the app (a volume root or the overview). */
    val atRoot: Boolean get() = path == null || volumes.any { it.path == path }
    val canNavigateUp: Boolean get() = !atRoot && path != null
}

class FilesViewModel(application: Application) : AndroidViewModel(application) {

    private val app: ZibZipApp get() = getApplication()

    private val _ui = MutableStateFlow(FilesUiState(hasAccess = app.storage.hasAccess()))
    val ui: StateFlow<FilesUiState> = _ui.asStateFlow()

    /** Unsorted entries of the open folder (or the current search results). */
    private val raw = MutableStateFlow<List<FileItem>>(emptyList())

    /** The open folder's own listing, kept so closing a search can restore it instantly. */
    private var dirItems: List<FileItem> = emptyList()

    /** Sorted off the main thread; re-sorts when the sort option changes. */
    val items: StateFlow<List<FileItem>> = combine(
        raw,
        app.settings.settings.map { it.sort }.distinctUntilChanged(),
    ) { list, sort -> list.sortedWith(sort.comparator()) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val settings: StateFlow<AppSettings> = app.settings.settings
    val clipboard: StateFlow<FileClipboard?> = app.clipboard

    private val _trashItems = MutableStateFlow<List<TrashedItem>>(emptyList())
    val trashItems: StateFlow<List<TrashedItem>> = _trashItems.asStateFlow()

    private var loadJob: Job? = null
    private var searchJob: Job? = null
    private var searchGeneration = 0

    init {
        if (_ui.value.hasAccess) start()
        viewModelScope.launch {
            app.settings.settings.map { it.showHidden }.distinctUntilChanged().drop(1).collect { refresh() }
        }
        // Whatever an operation did to the disk, show it.
        viewModelScope.launch { app.runner.results.collect { refresh() } }
        viewModelScope.launch {
            app.shizuku.permissionResults.collect { granted ->
                if (granted && _ui.value.shizukuReason != null) {
                    refresh(silent = false)
                }
            }
        }
    }

    /** Called whenever the app returns to the foreground (e.g. back from the permission screen). */
    fun onResume() {
        app.shizuku.refreshStatus()
        val has = app.storage.hasAccess()
        if (has != _ui.value.hasAccess) {
            _ui.update { it.copy(hasAccess = has) }
            if (has) start()
        } else if (has) {
            if (_ui.value.shizukuReason != null && app.shizuku.isReady()) {
                refresh(silent = false)
            } else {
                refresh(silent = true)
            }
        }
    }

    fun requestShizukuPermission() {
        if (!app.shizuku.requestPermission()) {
            openShizukuApp()
        }
    }

    fun openShizukuApp() {
        if (!app.shizuku.openShizukuApp()) {
            app.toast(app.getString(R.string.files_install_shizuku_toast))
        }
    }

    private fun start() {
        loadVolumes()
        if (_ui.value.path == null) open(app.storage.primaryRoot.path)
    }

    fun refreshVolumes() {
        loadVolumes()
    }

    private fun loadVolumes() {
        viewModelScope.launch {
            val volumes = withContext(Dispatchers.IO) { app.storage.volumes() }
            _ui.update { it.copy(volumes = volumes) }
        }
    }

    /** Opens [path]; `null` shows the storage volumes overview. */
    fun open(path: String?) {
        searchJob?.cancel()
        loadJob?.cancel()
        _ui.update {
            it.copy(
                path = path, selection = emptySet(), searchOpen = false, query = "",
                searchRunning = false, error = null, shizukuReason = null,
            )
        }
        if (path == null) {
            dirItems = emptyList()
            raw.value = emptyList()
            loadVolumes()
        } else {
            raw.value = emptyList()
            load(path, silent = false)
        }
    }

    /** Handles the system back button. Returns false when there is nothing left to go back to. */
    fun back(): Boolean {
        val s = _ui.value
        val path = s.path
        when {
            s.selection.isNotEmpty() -> clearSelection()
            s.searchOpen -> closeSearch()
            path == null -> return false
            else -> open(parentOf(path) ?: return false)
        }
        return true
    }

    /** Navigates up to the parent directory if possible. Returns true if navigated. */
    fun navigateUp(): Boolean {
        val path = _ui.value.path ?: return false
        val parent = parentOf(path) ?: return false
        open(parent)
        return true
    }

    fun canNavigateUp(): Boolean {
        val path = _ui.value.path ?: return false
        return parentOf(path) != null
    }

    internal fun parentOf(path: String): String? {
        val roots = _ui.value.volumes.map { it.path } + app.storage.primaryRoot.path
        if (path in roots) return null
        val parent = File(path).parent ?: return null
        return if (roots.any { parent == it || parent.startsWith("$it/") }) parent else null
    }

    private fun load(path: String, silent: Boolean) {
        loadJob?.cancel()
        if (!silent) _ui.update { it.copy(loading = true, error = null, shizukuReason = null) }
        loadJob = viewModelScope.launch {
            try {
                val list = app.lister.list(File(path), settings.value.showHidden)
                dirItems = list
                if (!_ui.value.isSearching) raw.value = list
                _ui.update { it.copy(loading = false, error = null, errorDenied = false, shizukuReason = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                dirItems = emptyList()
                if (!_ui.value.isSearching) raw.value = emptyList()
                val shizukuReason = (t as? ZibZipException.ShizukuRequired)?.reason
                val denied = shizukuReason != null ||
                    t is ZibZipException.PermissionDenied ||
                    t is SecurityException
                _ui.update {
                    it.copy(
                        loading = false,
                        error = t.userMessage(app),
                        errorDenied = denied,
                        shizukuReason = shizukuReason,
                    )
                }
            }
        }
    }

    fun refresh(silent: Boolean = true) {
        val s = _ui.value
        val path = s.path ?: return
        if (s.isSearching) runSearch(s.query, immediately = true) else load(path, silent)
    }

    fun openSearch() {
        _ui.update { it.copy(searchOpen = true, selection = emptySet()) }
    }

    fun closeSearch() {
        searchJob?.cancel()
        _ui.update { it.copy(searchOpen = false, query = "", searchRunning = false) }
        raw.value = dirItems
    }

    fun setQuery(query: String) {
        _ui.update { it.copy(query = query) }
        if (query.isBlank()) {
            searchJob?.cancel()
            _ui.update { it.copy(searchRunning = false) }
            raw.value = dirItems
        } else {
            runSearch(query, immediately = false)
        }
    }

    private fun runSearch(query: String, immediately: Boolean) {
        val path = _ui.value.path ?: return
        val needle = query.trim()
        searchJob?.cancel()
        val generation = ++searchGeneration
        searchJob = viewModelScope.launch {
            if (!immediately) delay(250) // debounce typing
            _ui.update { it.copy(searchRunning = true) }
            raw.value = emptyList()
            val found = ArrayList<FileItem>()
            try {
                app.lister.search(
                    root = File(path),
                    showHidden = settings.value.showHidden,
                    query = needle,
                ).collect { batch ->
                    if (generation != searchGeneration) return@collect
                    found += batch
                    raw.value = found.toList()
                }
            } finally {
                if (generation == searchGeneration) {
                    _ui.update { it.copy(searchRunning = false) }
                }
            }
        }
    }

    fun toggleSelection(path: String) {
        _ui.update { s ->
            s.copy(selection = if (path in s.selection) s.selection - path else s.selection + path)
        }
    }

    fun selectAll() {
        _ui.update { s -> s.copy(selection = items.value.mapTo(HashSet(items.value.size)) { it.path }) }
    }

    fun clearSelection() {
        _ui.update { it.copy(selection = emptySet()) }
    }

    fun selectedItems(): List<FileItem> {
        val sel = _ui.value.selection
        return items.value.filter { it.path in sel }
    }

    fun showDialog(dialog: FileDialog) = _ui.update { it.copy(dialog = dialog) }
    fun dismissDialog() = _ui.update { it.copy(dialog = null) }

    private fun currentDir(): File? = _ui.value.path?.let(::File)

    private fun quick(block: suspend () -> String?) {
        dismissDialog()
        viewModelScope.launch {
            try {
                val message = withContext(Dispatchers.IO) { block() }
                if (message != null) app.toast(message)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                app.toast(t.userMessage(app))
            }
            clearSelection()
            refresh()
        }
    }

    fun createFolder(name: String) {
        val dir = currentDir() ?: return
        quick { app.fileOps.createFolder(dir, name); null }
    }

    fun createFile(name: String) {
        val dir = currentDir() ?: return
        quick { app.fileOps.createFile(dir, name); null }
    }

    fun rename(item: FileItem, newName: String) = quick { app.fileOps.rename(File(item.path), newName); null }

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

    fun isInsideTrash(file: File): Boolean = app.trash.isInsideTrash(file)

    fun delete(items: List<FileItem>, permanent: Boolean? = null) {
        dismissDialog()
        val files = items.map { File(it.path) }
        val forcePermanent = files.any {
            app.trash.isInsideTrash(it) || ProtectedStoragePaths.isRestrictedAndroidPath(it.path)
        }
        val useTrash = when {
            forcePermanent -> false
            permanent != null -> !permanent
            else -> settings.value.useTrash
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

    fun refreshTrash() {
        viewModelScope.launch {
            _trashItems.value = app.trash.listTrash()
        }
    }

    fun restoreFromTrash(item: TrashedItem) {
        viewModelScope.launch {
            try {
                val restored = app.trash.restore(item)
                app.toast(app.getString(R.string.op_restored_named, restored.name))
                refreshTrash()
                refresh()
            } catch (t: Throwable) {
                app.toast(t.userMessage(app))
            }
        }
    }

    fun restoreAllFromTrash() {
        viewModelScope.launch {
            try {
                val items = _trashItems.value
                var count = 0
                for (item in items) {
                    runCatching { app.trash.restore(item) }.onSuccess { count++ }
                }
                app.toast(app.resources.getQuantityString(R.plurals.op_restored_items, count, count))
                refreshTrash()
                refresh()
            } catch (t: Throwable) {
                app.toast(t.userMessage(app))
            }
        }
    }

    fun deletePermanentlyFromTrash(item: TrashedItem) {
        startOp(app.getString(R.string.op_deleting_permanently), trackSpeed = false) { p ->
            val deleted = app.trash.deletePermanently(item, p)
            refreshTrash()
            if (deleted) {
                app.getString(R.string.op_permanently_deleted_named, item.originalName)
            } else {
                app.getString(R.string.op_delete_failed_named, item.originalName)
            }
        }
    }

    fun emptyTrash() {
        val res = app.resources
        startOp(res.getString(R.string.op_emptying_trash), trackSpeed = false) { p ->
            val count = app.trash.emptyTrash(p)
            refreshTrash()
            if (count > 0) {
                res.getQuantityString(R.plurals.op_emptied_trash, count, count)
            } else {
                res.getString(R.string.trash_is_empty)
            }
        }
    }

    fun copySelection(cut: Boolean) {
        val paths = selectedItems().map { it.path }
        if (paths.isEmpty()) return
        app.clipboard.value = FileClipboard(paths, cut)
        clearSelection()
    }

    fun cancelClipboard() {
        app.clipboard.value = null
    }

    fun paste() {
        val clip = app.clipboard.value ?: return
        val dest = currentDir() ?: return
        val files = clip.paths.map(::File).filter {
            ProtectedStoragePaths.isRestrictedAndroidPath(it.path) || it.exists()
        }
        if (files.isEmpty()) {
            app.clipboard.value = null
            app.toast(app.getString(R.string.op_copied_items_missing))
            return
        }
        val res = app.resources
        val started = if (clip.cut) {
            startOp(res.getQuantityString(R.plurals.op_moving_items, files.size, files.size)) { p ->
                val count = app.fileOps.move(files, dest, p)
                res.getQuantityString(R.plurals.op_moved_items, count, count)
            }
        } else {
            startOp(res.getQuantityString(R.plurals.op_copying_items, files.size, files.size)) { p ->
                val count = app.fileOps.copy(files, dest, p).size
                res.getQuantityString(R.plurals.op_copied_items, count, count)
            }
        }
        if (started && clip.cut) app.clipboard.value = null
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
        updateSettings {
            it.copy(
                keepScreenOn = keepScreenOn,
                compressFormat = format,
                compressLevel = if (format.hasLevel) level else it.compressLevel,
            )
        }
        val dir = destDirPath?.takeIf { it.isNotBlank() }?.let(::File) ?: currentDir() ?: return
        val clean = baseName.trim().ifEmpty { app.getString(R.string.default_archive_name) }
        val fileName = if (clean.lowercase().endsWith(format.primarySuffix)) clean else clean + format.primarySuffix
        val files = items.map { File(it.path) }
        val opTitle = app.getString(
            if (files.isEmpty()) R.string.op_creating_archive else R.string.op_compressing_to,
            fileName,
        )
        val effectivePassword = password?.takeIf { it.isNotEmpty() }
        val started = startOp(opTitle, keepScreenOn = keepScreenOn, kind = OperationKind.Compress) { p ->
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
        if (started) clearSelection()
    }

    fun extract(archive: FileItem, destPath: String, conflict: ConflictPolicy, password: String?, keepScreenOn: Boolean = false) {
        dismissDialog()
        updateSettings { it.copy(keepScreenOn = keepScreenOn) }
        val file = File(archive.path)
        val dest = File(destPath)
        val res = app.resources
        val started = startOp(
            res.getString(R.string.op_extracting_named, file.name),
            keepScreenOn = keepScreenOn,
            kind = OperationKind.Extract,
        ) { p ->
            val resolver = if (conflict == ConflictPolicy.Ask) app.runner.createConflictResolver() else null
            val n = app.archives.extract(
                archive = file,
                destDir = dest,
                password = password?.takeIf { it.isNotEmpty() },
                conflict = conflict,
                progress = p,
                conflictResolver = resolver,
            )
            res.getQuantityString(R.plurals.op_extracted_files_to, n, n, dest.name)
        }
        if (started) clearSelection()
    }

    suspend fun folderStats(path: String): FolderStats = app.fileOps.folderStats(File(path))

    suspend fun calculateSha256(path: String): String = app.fileOps.sha256(File(path))

    fun updateSettings(transform: (AppSettings) -> AppSettings) = app.settings.update(transform)

    /** Name suggested in the Compress dialog. */
    fun suggestedArchiveName(items: List<FileItem>): String =
        suggestedArchiveName(items, currentDir()?.name)
}
