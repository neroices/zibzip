package dev.neroices.zibzip.data.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.RemoteException
import dev.neroices.zibzip.BuildConfig
import dev.neroices.zibzip.data.AppLogger
import dev.neroices.zibzip.data.FolderStats
import dev.neroices.zibzip.data.ShizukuFileAccess
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.ShizukuAccessReason
import dev.neroices.zibzip.domain.ZibZipException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader

internal fun parseListEntry(raw: String): FileItem? {
    val parts = raw.split('\t')
    if (parts.size < 6) return null
    val name = decodeBase64(parts[4]) ?: return null
    val fullPath = decodeBase64(parts[5]) ?: return null
    return FileItem(
        path = fullPath,
        name = name,
        isDirectory = parts[0] == "1",
        size = parts[1].toLongOrNull() ?: 0L,
        lastModified = parts[2].toLongOrNull() ?: 0L,
        isHidden = parts[3] == "1",
    )
}

private fun decodeBase64(value: String): String? = runCatching {
    String(java.util.Base64.getDecoder().decode(value), Charsets.UTF_8)
}.getOrNull()

enum class ShizukuStatus {
    NotInstalled,
    NotRunning,
    PermissionRequired,
    Ready,
}

/** Coordinates Shizuku permission, UserService binding, and file access for restricted Android folders. */
class ShizukuFileBridge(private val context: Context) : ShizukuFileAccess {

    private val appContext = context.applicationContext
    private val serviceMutex = Mutex()
    private var service: IPrivilegedFileService? = null

    private val _status = MutableStateFlow(computeStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val _permissionResults = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val permissionResults: SharedFlow<Boolean> = _permissionResults.asSharedFlow()

    private val serviceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, ShizukuUserService::class.java.name),
        )
            .daemon(false)
            .processNameSuffix("shizuku_fs")
            .tag("zibzip_fs")
            .version(BuildConfig.VERSION_CODE)
            .debuggable(BuildConfig.DEBUG)
    }

    init {
        Shizuku.addBinderReceivedListenerSticky { refreshStatus() }
        Shizuku.addBinderDeadListener {
            service = null
            refreshStatus()
        }
        Shizuku.addRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == SHIZUKU_REQUEST_CODE) {
                refreshStatus()
                _permissionResults.tryEmit(grantResult == PackageManager.PERMISSION_GRANTED)
            }
        }
    }

    fun refreshStatus(): ShizukuStatus {
        val next = computeStatus()
        _status.value = next
        return next
    }

    fun isReady(): Boolean = refreshStatus() == ShizukuStatus.Ready

    fun requestPermission(): Boolean {
        val current = refreshStatus()
        if (current == ShizukuStatus.Ready) return true
        if (current != ShizukuStatus.PermissionRequired) return false
        Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
        return true
    }

    fun openShizukuApp(): Boolean {
        val intent = appContext.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun ensureReadyException(path: String): ZibZipException.ShizukuRequired =
        when (refreshStatus()) {
            ShizukuStatus.NotInstalled -> ZibZipException.ShizukuRequired(
                path = path,
                reason = ShizukuAccessReason.NotInstalled,
                message = "Android restricts Android/data and Android/obb. Install and start Shizuku to view these folders.",
            )
            ShizukuStatus.NotRunning -> ZibZipException.ShizukuRequired(
                path = path,
                reason = ShizukuAccessReason.NotRunning,
                message = "Start the Shizuku service via Wireless Debugging or ADB to open Android/data and Android/obb.",
            )
            ShizukuStatus.PermissionRequired, ShizukuStatus.Ready -> ZibZipException.ShizukuRequired(
                path = path,
                reason = ShizukuAccessReason.PermissionRequired,
                message = "Grant ZibZip permission in Shizuku to view and manage Android/data and Android/obb.",
            )
        }

    private fun computeStatus(): ShizukuStatus {
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            return if (isShizukuInstalled()) ShizukuStatus.NotRunning else ShizukuStatus.NotInstalled
        }
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        return if (granted) ShizukuStatus.Ready else ShizukuStatus.PermissionRequired
    }

    private fun isShizukuInstalled(): Boolean = runCatching {
        @Suppress("DEPRECATION")
        appContext.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    }.getOrDefault(false)

    private suspend fun requireService(path: String): IPrivilegedFileService =
        serviceMutex.withLock {
            if (!isReady()) throw ensureReadyException(path)
            val existing = service
            if (existing != null && existing.asBinder().pingBinder()) {
                return@withLock existing
            }
            service = null
            bindFreshService(path)
        }

    private suspend fun bindFreshService(path: String): IPrivilegedFileService {
        val deferred = CompletableDeferred<IPrivilegedFileService>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                val iface = binder?.let { IPrivilegedFileService.Stub.asInterface(it) }
                if (iface != null) {
                    service = iface
                    deferred.complete(iface)
                } else {
                    deferred.completeExceptionally(
                        ZibZipException.Io("Shizuku file service returned an invalid binder"),
                    )
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                service = null
                if (!deferred.isCompleted) {
                    deferred.completeExceptionally(ZibZipException.Io("Shizuku file service disconnected"))
                }
            }
        }

        try {
            Shizuku.bindUserService(serviceArgs, connection)
            return withTimeout(BIND_TIMEOUT_MS) { deferred.await() }
        } catch (e: CancellationException) {
            try {
                Shizuku.unbindUserService(serviceArgs, connection, true)
            } catch (_: RuntimeException) {
                // Best-effort unbind on cancellation
            }
            throw e
        } catch (t: Throwable) {
            try {
                Shizuku.unbindUserService(serviceArgs, connection, true)
            } catch (_: RuntimeException) {
                // Best-effort unbind on failure
            }
            if (!isReady()) throw ensureReadyException(path)
            throw ZibZipException.Io("Failed to start Shizuku file service: ${t.message}", t)
        }
    }

    override suspend fun exists(path: String): Boolean = withContext(Dispatchers.IO) {
        callRemote(path) { it.exists(path) }
    }

    override suspend fun isDirectory(path: String): Boolean = withContext(Dispatchers.IO) {
        callRemote(path) { it.isDirectory(path) }
    }

    suspend fun length(path: String): Long = withContext(Dispatchers.IO) {
        callRemote(path) { it.length(path) }
    }

    suspend fun listDirectory(path: String, showHidden: Boolean): List<FileItem> = withContext(Dispatchers.IO) {
        val pfd = callRemote(path) { it.listDirectory(path, showHidden) }
        val result = ArrayList<FileItem>()
        BufferedReader(
            InputStreamReader(ParcelFileDescriptor.AutoCloseInputStream(pfd), Charsets.UTF_8),
        ).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                currentCoroutineContext().ensureActive()
                parseListEntry(line ?: continue)?.let(result::add)
            }
        }
        result
    }

    suspend fun search(
        rootPath: String,
        query: String,
        extensions: List<String>?,
        showHidden: Boolean,
        limit: Int,
        accept: (name: String, isDirectory: Boolean) -> Boolean,
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val lowerQuery = query.lowercase()
        val extSet = extensions?.map { it.lowercase() }?.toSet()
        val matches = ArrayList<FileItem>()
        val queue = ArrayDeque<String>()
        queue.addLast(rootPath)

        while (queue.isNotEmpty() && matches.size < limit) {
            currentCoroutineContext().ensureActive()
            val dir = queue.removeFirst()
            val entries = runCatching { listDirectory(dir, showHidden) }.getOrNull() ?: continue
            for (entry in entries) {
                if (entry.isDirectory) {
                    queue.addLast(entry.path)
                }
                val nameMatch = lowerQuery.isEmpty() || entry.name.lowercase().contains(lowerQuery)
                val extMatch = extSet == null || (!entry.isDirectory && entry.name.substringAfterLast('.', "").lowercase() in extSet)
                if (nameMatch && extMatch && accept(entry.name, entry.isDirectory)) {
                    matches.add(entry)
                    if (matches.size >= limit) break
                }
            }
        }
        matches
    }

    override suspend fun mkdirs(path: String): Boolean = withContext(Dispatchers.IO) {
        callRemote(path) { it.mkdirs(path) }
    }

    override suspend fun createFile(path: String): Boolean = withContext(Dispatchers.IO) {
        callRemote(path) { it.createFile(path) }
    }

    override suspend fun renameTo(srcPath: String, destPath: String): Boolean = withContext(Dispatchers.IO) {
        callRemote(srcPath) { it.renameTo(srcPath, destPath) }
    }

    override suspend fun deletePaths(paths: List<String>): Int = withContext(Dispatchers.IO) {
        if (paths.isEmpty()) return@withContext 0
        callRemote(paths.first()) { it.deletePaths(paths.toTypedArray()) }
    }

    override suspend fun copyPath(srcPath: String, destPath: String): Boolean = withContext(Dispatchers.IO) {
        callRemote(srcPath) { it.copyPath(srcPath, destPath) }
    }

    override suspend fun folderStats(path: String): FolderStats = withContext(Dispatchers.IO) {
        val raw = callRemote(path) { it.folderStats(path) }
        if (raw.size >= 3) {
            FolderStats(bytes = raw[0], files = raw[1].toInt(), folders = raw[2].toInt())
        } else {
            FolderStats(0L, 0, 0)
        }
    }

    override suspend fun sha256(path: String): String = withContext(Dispatchers.IO) {
        callRemote(path) { it.sha256(path) }
    }

    override suspend fun isSameFile(path1: String, path2: String): Boolean = withContext(Dispatchers.IO) {
        callRemote(path1) { it.isSameFile(path1, path2) }
    }

    suspend fun readText(path: String): String = withContext(Dispatchers.IO) {
        val pfd = callRemote(path) { it.openFileDescriptor(path, false) }
        ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
    }

    suspend fun writeText(path: String, content: String) = withContext(Dispatchers.IO) {
        val pfd = callRemote(path) { it.openFileDescriptor(path, true) }
        ParcelFileDescriptor.AutoCloseOutputStream(pfd).bufferedWriter(Charsets.UTF_8).use {
            it.write(content)
        }
    }

    suspend fun stageReadableFile(path: String): File = withContext(Dispatchers.IO) {
        val length = callRemote(path) { it.length(path) }
        val cacheRoot = File(appContext.cacheDir, SHIZUKU_STAGE_DIR).apply { mkdirs() }
        val free = cacheRoot.usableSpace
        if (length > 0 && length + FREE_SPACE_MARGIN > free) {
            throw ZibZipException.InsufficientSpace(length, free)
        }
        val pfd = callRemote(path) { it.openFileDescriptor(path, false) }
        val fileName = File(path).name.ifBlank { "file" }
        val staged = File(cacheRoot, "${path.hashCode().toUInt()}_$fileName")
        val buffer = ByteArray(STAGE_BUFFER_SIZE)
        ParcelFileDescriptor.AutoCloseInputStream(pfd).use { input ->
            FileOutputStream(staged).use { output ->
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    currentCoroutineContext().ensureActive()
                    output.write(buffer, 0, read)
                }
            }
        }
        staged
    }

    private suspend fun <T> callRemote(path: String, block: (IPrivilegedFileService) -> T): T {
        val remote = requireService(path)
        return try {
            block(remote)
        } catch (e: RemoteException) {
            service = null
            if (!isReady()) throw ensureReadyException(path)
            val reconnected = requireService(path)
            try {
                block(reconnected)
            } catch (retryError: RemoteException) {
                service = null
                AppLogger.log("Shizuku IPC failed for $path", retryError)
                throw ZibZipException.Io("Shizuku IPC failed: ${retryError.message}", retryError)
            }
        } catch (e: SecurityException) {
            AppLogger.log("Shizuku permission denied for $path", e)
            throw ZibZipException.PermissionDenied(path)
        } catch (e: IllegalStateException) {
            AppLogger.log("Shizuku state error for $path: ${e.message}", e)
            throw mapIllegalState(path, e)
        }
    }

    private fun mapIllegalState(path: String, e: IllegalStateException): ZibZipException {
        val msg = e.message.orEmpty()
        return when {
            msg.startsWith("Not found:") -> ZibZipException.NotFound(path)
            msg.startsWith("Not a folder:") -> ZibZipException.Unsupported(msg)
            else -> ZibZipException.Io(msg.ifBlank { "Operation failed" }, e)
        }
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val SHIZUKU_REQUEST_CODE = 1001
        private const val BIND_TIMEOUT_MS = 10_000L
        private const val STAGE_BUFFER_SIZE = 256 * 1024
        private const val SHIZUKU_STAGE_DIR = "open/shizuku"
        private const val FREE_SPACE_MARGIN = 64L * 1024 * 1024
    }
}
