package dev.neroices.zibzip

import android.app.Application
import android.content.Context
import android.net.Uri
import dev.neroices.zibzip.data.AppUpdater
import dev.neroices.zibzip.data.ArchiveManager
import dev.neroices.zibzip.data.CrashReportManager
import dev.neroices.zibzip.data.FileLister
import dev.neroices.zibzip.data.FileOperations
import dev.neroices.zibzip.data.ImageEditHistory
import dev.neroices.zibzip.data.IncomingFiles
import dev.neroices.zibzip.data.OperationRunner
import dev.neroices.zibzip.data.SettingsStore
import dev.neroices.zibzip.data.StorageProvider
import dev.neroices.zibzip.data.TrashManager
import dev.neroices.zibzip.data.shizuku.ShizukuFileBridge
import dev.neroices.zibzip.domain.FileClipboard
import dev.neroices.zibzip.domain.OpState
import dev.neroices.zibzip.service.OperationService
import dev.neroices.zibzip.ui.image.CROP_CACHE_DIR
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Application object doubling as a tiny service locator. Everything here is cheap to create and
 * either stateless or intentionally process-wide (the operation runner, settings, messages).
 */
class ZibZipApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings: SettingsStore by lazy { SettingsStore(this) }
    val storage: StorageProvider by lazy { StorageProvider(this) }
    val shizuku: ShizukuFileBridge by lazy { ShizukuFileBridge(this) }
    val lister by lazy { FileLister(shizuku) }
    val fileOps by lazy { FileOperations(shizuku) }
    val trash: TrashManager by lazy { TrashManager(storage, fileOps) }
    val imageEditHistory: ImageEditHistory by lazy {
        ImageEditHistory(File(filesDir, ImageEditHistory.VAULT_DIR_NAME))
    }
    val archives = ArchiveManager()
    val runner = OperationRunner(appScope)
    val updater by lazy { AppUpdater(this, appScope) }
    val audioPlayer by lazy { dev.neroices.zibzip.audio.AudioPlayerController(this) }

    /** Copy / Move clipboard, shared by the Files tab and the archive viewer ("add to archive"). */
    val clipboard = MutableStateFlow<FileClipboard?>(null)

    private val _incoming = MutableStateFlow<File?>(null)

    /** A file sent by another app, waiting for the UI to route it to a viewer. */
    val incoming = _incoming.asStateFlow()

    private val _importing = MutableStateFlow(false)
    val importing = _importing.asStateFlow()

    private val pendingIncoming = java.util.concurrent.atomic.AtomicReference<Uri?>(null)

    /** Copies [uri] into the cache and publishes it through [incoming]. */
    fun openIncoming(uri: Uri) {
        if (_importing.value) {
            pendingIncoming.set(uri)
            return
        }
        startIncoming(uri)
    }

    private fun startIncoming(uri: Uri) {
        _importing.value = true
        val started = runner.start(getString(R.string.op_opening_file), trackSpeed = true) { progress ->
            try {
                val file = IncomingFiles.import(this, uri) { done, total, _ ->
                    progress.onProgress(done, total, "")
                }
                _incoming.value = file
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                toast(getString(R.string.incoming_open_failed))
            } finally {
                _importing.value = false
                pendingIncoming.getAndSet(null)?.let(::openIncoming)
            }
            ""
        }
        if (!started) {
            _importing.value = false
            toast(getString(R.string.op_too_many_running))
            pendingIncoming.getAndSet(null)?.let(::openIncoming)
        }
    }

    fun consumeIncoming() {
        _incoming.value = null
    }

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)

    /** One-shot user messages (shown as snackbars by the root UI). */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun toast(message: String) {
        _messages.tryEmit(message)
    }

    override fun onCreate() {
        super.onCreate()
        CrashReportManager.init(this)
        // Files extracted only to be opened externally live in the cache; drop leftovers from last run.
        appScope.launch(Dispatchers.IO) {
            File(cacheDir, OPEN_CACHE_DIR).deleteRecursively()
            File(cacheDir, CROP_CACHE_DIR).deleteRecursively()
            IncomingFiles.prune(this@ZibZipApp)
            imageEditHistory.prune()
            File(cacheDir, AppUpdater.UPDATES_DIR)
                .listFiles()
                ?.filter { it.name.endsWith(".part") }
                ?.forEach { it.delete() }
        }
        // Run a foreground service for as long as any operation is active.
        appScope.launch {
            runner.tasks.map { it.isNotEmpty() }.distinctUntilChanged().collect { running ->
                if (running) OperationService.start(this@ZibZipApp)
            }
        }
    }

    companion object {
        const val OPEN_CACHE_DIR = "open"
    }
}

val Context.zibZipApp: ZibZipApp get() = applicationContext as ZibZipApp
