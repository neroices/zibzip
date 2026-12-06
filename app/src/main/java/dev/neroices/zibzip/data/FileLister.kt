package dev.neroices.zibzip.data

import dev.neroices.zibzip.data.shizuku.ShizukuFileBridge
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.ProtectedStoragePaths
import dev.neroices.zibzip.domain.ZibZipException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Directory listing and search helper.
 */
class FileLister(private val shizuku: ShizukuFileBridge? = null) {

    suspend fun list(
        dir: File,
        showHidden: Boolean,
        sortField: Int = -1,
        ascending: Boolean = true,
        foldersFirst: Boolean = true,
    ): List<FileItem> = withContext(Dispatchers.IO) {
        if (ProtectedStoragePaths.isRestrictedAndroidPath(dir.absolutePath)) {
            val bridge = shizuku ?: throw ZibZipException.PermissionDenied(dir.path)
            return@withContext bridge.listDirectory(dir.absolutePath, showHidden)
        }

        if (!dir.exists()) throw ZibZipException.NotFound(dir.path)
        if (!dir.isDirectory) throw ZibZipException.Unsupported("${dir.name} is not a folder")

        try {
            val items = NativeArchiveBridge.nativeListDirectory(
                path = dir.absolutePath,
                showHidden = showHidden,
                sortField = sortField,
                ascending = ascending,
                foldersFirst = foldersFirst,
            )
            items.filterNot { it.name == TrashManager.TRASH_DIR_NAME }
        } catch (e: IOException) {
            throw IoSupport.mapIo(e, dir.path)
        } catch (t: Throwable) {
            throw IoSupport.mapIo(t, dir.path)
        }
    }

    /**
     * Walks [root] and emits matches in batches.
     */
    fun search(
        root: File,
        showHidden: Boolean,
        limit: Int = 5000,
        query: String = "",
        extensions: List<String>? = null,
        accept: (name: String, isDirectory: Boolean) -> Boolean = { _, _ -> true },
    ): Flow<List<FileItem>> = flow {
        if (ProtectedStoragePaths.isRestrictedAndroidPath(root.absolutePath)) {
            val bridge = shizuku ?: return@flow
            if (!bridge.isReady()) throw bridge.ensureReadyException(root.path)
            emit(bridge.search(root.absolutePath, query, extensions, showHidden, limit, accept))
            return@flow
        }

        if (!root.exists() || !root.isDirectory) return@flow

        val cancelToken = NativeArchiveBridge.nativeCreateCancelToken()
        val job = currentCoroutineContext()[Job]
        val cancelHandle = job?.invokeOnCompletion { cause ->
            if (cause != null) {
                NativeArchiveBridge.nativeCancelOperation(cancelToken)
            }
        }
        try {
            val results = NativeArchiveBridge.nativeSearchFiles(
                rootPath = root.absolutePath,
                query = query,
                extensions = extensions?.toTypedArray(),
                showHidden = showHidden,
                limit = limit,
                cancelToken = cancelToken,
            ) ?: return@flow

            val filtered = results.filter {
                it.name != TrashManager.TRASH_DIR_NAME &&
                    !it.path.contains("/${TrashManager.TRASH_DIR_NAME}/") &&
                    accept(it.name, it.isDirectory)
            }
            emit(filtered)
        } finally {
            cancelHandle?.dispose()
            NativeArchiveBridge.nativeFreeCancelToken(cancelToken)
        }
    }.flowOn(Dispatchers.IO)
}
