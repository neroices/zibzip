package dev.neroices.zibzip.data

import dev.neroices.zibzip.domain.ProgressListener
import dev.neroices.zibzip.domain.ProtectedStoragePaths
import dev.neroices.zibzip.domain.ZibZipException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest

data class FolderStats(val bytes: Long, val files: Int, val folders: Int)

interface ShizukuFileAccess {
    suspend fun exists(path: String): Boolean
    suspend fun isDirectory(path: String): Boolean
    suspend fun mkdirs(path: String): Boolean
    suspend fun createFile(path: String): Boolean
    suspend fun renameTo(srcPath: String, destPath: String): Boolean
    suspend fun deletePaths(paths: List<String>): Int
    suspend fun copyPath(srcPath: String, destPath: String): Boolean
    suspend fun folderStats(path: String): FolderStats
    suspend fun sha256(path: String): String
    suspend fun isSameFile(path1: String, path2: String): Boolean
}

/**
 * File operations (create, rename, copy, move, delete).
 */
class FileOperations(private val shizuku: ShizukuFileAccess? = null) {

    private fun bridgeOrDenied(path: String): ShizukuFileAccess =
        shizuku ?: throw ZibZipException.PermissionDenied(path)

    suspend fun createFolder(parent: File, name: String): File {
        val clean = name.trim()
        IoSupport.validateName(clean)
        val target = File(parent, clean)
        if (ProtectedStoragePaths.isRestrictedAndroidPath(parent.absolutePath)) {
            return createFolderRestricted(parent, target, clean)
        }
        if (target.exists()) throw ZibZipException.AlreadyExists(clean)
        if (!parent.canWrite()) throw ZibZipException.PermissionDenied(parent.path)
        if (!target.mkdir()) throw ZibZipException.Io("Could not create \"$clean\"")
        return target
    }

    suspend fun createFile(parent: File, name: String): File {
        val clean = name.trim()
        IoSupport.validateName(clean)
        val target = File(parent, clean)
        if (ProtectedStoragePaths.isRestrictedAndroidPath(parent.absolutePath)) {
            return createFileRestricted(parent, target, clean)
        }
        if (target.exists()) throw ZibZipException.AlreadyExists(clean)
        if (!parent.canWrite()) throw ZibZipException.PermissionDenied(parent.path)
        try {
            if (!target.createNewFile()) throw ZibZipException.AlreadyExists(clean)
        } catch (e: IOException) {
            throw IoSupport.mapIo(e, target.path)
        }
        return target
    }

    suspend fun rename(file: File, newName: String): File {
        val clean = newName.trim()
        IoSupport.validateName(clean)
        if (clean == file.name) return file
        val parent = file.parentFile ?: throw ZibZipException.Io("Cannot rename this item")
        val target = File(parent, clean)
        if (ProtectedStoragePaths.isRestrictedAndroidPath(file.absolutePath)) {
            return renameRestricted(file, target, clean)
        }
        // A case-insensitive filesystem reports the same file for both names; a case-sensitive
        // one has two different files and renameTo would replace the target.
        val sameFile = runCatching { target.canonicalPath == file.canonicalPath }.getOrDefault(false)
        if (target.exists() && !sameFile) {
            throw ZibZipException.AlreadyExists(clean)
        }
        if (!file.renameTo(target)) {
            throw if (!parent.canWrite()) ZibZipException.PermissionDenied(file.path)
            else ZibZipException.Io("Could not rename \"${file.name}\"")
        }
        return target
    }

    private suspend fun createFolderRestricted(parent: File, target: File, clean: String): File {
        val bridge = bridgeOrDenied(parent.path)
        if (bridge.exists(target.absolutePath)) throw ZibZipException.AlreadyExists(clean)
        if (!bridge.mkdirs(target.absolutePath)) throw ZibZipException.Io("Could not create \"$clean\"")
        return target
    }

    private suspend fun createFileRestricted(parent: File, target: File, clean: String): File {
        val bridge = bridgeOrDenied(parent.path)
        if (bridge.exists(target.absolutePath)) throw ZibZipException.AlreadyExists(clean)
        if (!bridge.createFile(target.absolutePath)) {
            if (bridge.exists(target.absolutePath)) throw ZibZipException.AlreadyExists(clean)
            throw ZibZipException.Io("Could not create \"$clean\"")
        }
        return target
    }

    private suspend fun renameRestricted(file: File, target: File, clean: String): File {
        val bridge = bridgeOrDenied(file.path)
        if (bridge.exists(target.absolutePath) &&
            !bridge.isSameFile(file.absolutePath, target.absolutePath)
        ) {
            throw ZibZipException.AlreadyExists(clean)
        }
        if (!bridge.renameTo(file.absolutePath, target.absolutePath)) {
            throw ZibZipException.Io("Could not rename \"${file.name}\"")
        }
        return target
    }

    /** Copies [sources] into [destDir] using native 256KB streaming I/O or Shizuku when restricted. */
    suspend fun copy(
        sources: List<File>,
        destDir: File,
        progress: ProgressListener = ProgressListener.None,
    ): List<File> = withContext(Dispatchers.IO) {
        val allPaths = ArrayList<String>(sources.size + 1)
        allPaths.add(destDir.absolutePath)
        sources.forEach { allPaths.add(it.absolutePath) }
        if (ProtectedStoragePaths.touchesRestrictedAndroidPath(allPaths)) {
            return@withContext copyViaShizuku(sources, destDir, progress)
        }

        validateDestination(destDir)
        sources.forEach { guardNotIntoSelf(it, destDir) }

        val job = currentCoroutineContext()[Job]
        val created = ArrayList<File>()
        val allocated = HashSet<String>(sources.size)
        for (src in sources) {
            val child = IoSupport.uniqueChild(destDir, src.name, allocated)
            allocated += child.name
            created.add(child)
        }

        try {
            val sourcePaths = sources.map { it.absolutePath }.toTypedArray()
            val targetPaths = created.map { it.absolutePath }.toTypedArray()
            val bytesCopied = withCancelToken { cancelToken ->
                NativeArchiveBridge.nativeCopyFiles(
                    sourcePaths = sourcePaths,
                    targetPaths = targetPaths,
                    destDirPath = destDir.absolutePath,
                    cancelToken = cancelToken,
                    progressListener = progress.toNative(),
                )
            }
            if (bytesCopied < 0) {
                if (job?.isCancelled == true) {
                    throw CancellationException("Operation cancelled")
                }
                throw ZibZipException.Io("Copy operation failed or was cancelled")
            }
            created
        } catch (t: Throwable) {
            for (file in created) {
                try {
                    file.deleteRecursively()
                } catch (_: Throwable) {
                }
            }
            if (job?.isCancelled == true || t is CancellationException || t.message?.contains("cancelled", ignoreCase = true) == true) {
                throw CancellationException("Operation cancelled", t)
            }
            throw IoSupport.mapIo(t, destDir.path)
        }
    }

    /** Moves [sources] into [destDir]; uses an instant rename when possible, native copy+delete otherwise. */
    suspend fun move(
        sources: List<File>,
        destDir: File,
        progress: ProgressListener = ProgressListener.None,
    ): Int = withContext(Dispatchers.IO) {
        val allPaths = ArrayList<String>(sources.size + 1)
        allPaths.add(destDir.absolutePath)
        sources.forEach { allPaths.add(it.absolutePath) }
        if (ProtectedStoragePaths.touchesRestrictedAndroidPath(allPaths)) {
            return@withContext moveViaShizuku(sources, destDir, progress)
        }

        validateDestination(destDir)
        sources.forEach { guardNotIntoSelf(it, destDir) }
        val destCanonical = destDir.canonicalPath
        val pending = ArrayList<File>()
        var moved = 0

        for (src in sources) {
            currentCoroutineContext().ensureActive()
            if (src.parentFile?.canonicalPath == destCanonical) {
                moved++
                continue
            }
            val target = IoSupport.uniqueChild(destDir, src.name)
            if (src.renameTo(target)) {
                moved++
            } else {
                pending += src
            }
        }

        if (pending.isNotEmpty()) {
            for (src in pending) {
                currentCoroutineContext().ensureActive()
                val copied = copy(listOf(src), destDir, progress)
                val targetFile = copied.firstOrNull()
                val targetExists = targetFile != null && Files.exists(
                    targetFile.toPath(),
                    LinkOption.NOFOLLOW_LINKS,
                )
                if (targetExists) {
                    delete(listOf(src), progress)
                    moved++
                }
            }
        }

        moved
    }

    suspend fun delete(
        files: List<File>,
        progress: ProgressListener = ProgressListener.None,
    ): Int = withContext(Dispatchers.IO) {
        if (ProtectedStoragePaths.touchesRestrictedAndroidPath(files.map { it.absolutePath })) {
            val bridge = bridgeOrDenied(files.firstOrNull()?.path.orEmpty())
            val total = files.size.toLong()
            var count = 0
            for (file in files) {
                currentCoroutineContext().ensureActive()
                count += bridge.deletePaths(listOf(file.absolutePath))
                progress.onProgress(count.toLong(), total, file.name)
            }
            return@withContext count
        }

        val job = currentCoroutineContext()[Job]
        try {
            val paths = files.map { it.absolutePath }.toTypedArray()
            val deleted = withCancelToken { cancelToken ->
                NativeArchiveBridge.nativeDeleteFiles(
                    paths = paths,
                    cancelToken = cancelToken,
                    progressListener = progress.toNative(),
                )
            }
            if (deleted < 0) {
                if (job?.isCancelled == true) {
                    throw CancellationException("Operation cancelled")
                }
                throw ZibZipException.Io("Delete operation failed")
            }
            deleted.toInt()
        } catch (t: Throwable) {
            if (job?.isCancelled == true || t is CancellationException || t.message?.contains("cancelled", ignoreCase = true) == true) {
                throw CancellationException("Operation cancelled", t)
            }
            throw IoSupport.mapIo(t, files.firstOrNull()?.path.orEmpty())
        }
    }

    suspend fun folderStats(dir: File): FolderStats = withContext(Dispatchers.IO) {
        if (ProtectedStoragePaths.isRestrictedAndroidPath(dir.absolutePath)) {
            return@withContext bridgeOrDenied(dir.path).folderStats(dir.absolutePath)
        }

        val job = coroutineContext[Job]
        try {
            val stats = withCancelToken { cancelToken ->
                NativeArchiveBridge.nativeFolderStats(dir.absolutePath, cancelToken)
            } ?: throw ZibZipException.Io("Could not read folder stats")
            if (stats.size < 3) throw ZibZipException.Io("Could not read folder stats")
            FolderStats(bytes = stats[0], files = stats[1].toInt(), folders = stats[2].toInt())
        } catch (t: Throwable) {
            if (job?.isCancelled == true || t is CancellationException) {
                throw CancellationException("Folder stats cancelled", t)
            }
            throw IoSupport.mapIo(t, dir.path)
        }
    }

    /** Computes the SHA-256 checksum for the specified file in 64-char hex format. */
    suspend fun sha256(file: File): String = withContext(Dispatchers.IO) {
        if (ProtectedStoragePaths.isRestrictedAndroidPath(file.absolutePath)) {
            return@withContext bridgeOrDenied(file.path).sha256(file.absolutePath)
        }

        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        file.inputStream().buffered().use { stream ->
            var read: Int
            while (stream.read(buffer).also { read = it } != -1) {
                currentCoroutineContext().ensureActive()
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    private suspend fun copyViaShizuku(
        sources: List<File>,
        destDir: File,
        progress: ProgressListener,
    ): List<File> {
        val bridge = bridgeOrDenied(destDir.path)
        if (!bridge.isDirectory(destDir.absolutePath)) throw ZibZipException.NotFound(destDir.path)
        sources.forEach { guardNotIntoSelf(it, destDir) }

        val allocated = HashSet<String>(sources.size)
        val created = ArrayList<File>(sources.size)
        for (src in sources) {
            currentCoroutineContext().ensureActive()
            val target = IoSupport.uniqueChildAsync(destDir, src.name, allocated) {
                bridge.exists(it.absolutePath)
            }
            allocated += target.name
            created.add(target)
        }

        val total = sources.size.toLong()
        try {
            for (i in sources.indices) {
                currentCoroutineContext().ensureActive()
                val src = sources[i]
                val target = created[i]
                if (!bridge.copyPath(src.absolutePath, target.absolutePath)) {
                    throw ZibZipException.Io("Could not copy \"${src.name}\"")
                }
                progress.onProgress((i + 1).toLong(), total, src.name)
            }
        } catch (t: Throwable) {
            for (file in created) {
                try {
                    bridge.deletePaths(listOf(file.absolutePath))
                } catch (_: Throwable) {
                }
            }
            throw t
        }
        return created
    }

    private suspend fun moveViaShizuku(
        sources: List<File>,
        destDir: File,
        progress: ProgressListener,
    ): Int {
        val bridge = bridgeOrDenied(destDir.path)
        if (!bridge.isDirectory(destDir.absolutePath)) throw ZibZipException.NotFound(destDir.path)
        sources.forEach { guardNotIntoSelf(it, destDir) }

        val destCanonical = destDir.canonicalPath
        val allocated = HashSet<String>(sources.size)
        var moved = 0
        val total = sources.size.toLong()

        for (src in sources) {
            currentCoroutineContext().ensureActive()
            if (src.parentFile?.canonicalPath == destCanonical) {
                moved++
                continue
            }
            val target = IoSupport.uniqueChildAsync(destDir, src.name, allocated) {
                bridge.exists(it.absolutePath)
            }
            allocated += target.name
            val renamed = bridge.renameTo(src.absolutePath, target.absolutePath)
            if (renamed) {
                moved++
            } else {
                val copied = bridge.copyPath(src.absolutePath, target.absolutePath)
                if (!copied || !bridge.exists(target.absolutePath)) {
                    throw ZibZipException.Io("Could not move \"${src.name}\"")
                }
                if (bridge.deletePaths(listOf(src.absolutePath)) == 0) {
                    throw ZibZipException.Io(
                        "Copied \"${src.name}\" to the destination, but could not remove the original",
                    )
                }
                moved++
            }
            progress.onProgress(moved.toLong(), total, src.name)
        }
        return moved
    }

    private fun validateDestination(destDir: File) {
        if (!destDir.isDirectory) throw ZibZipException.NotFound(destDir.path)
        if (!destDir.canWrite()) throw ZibZipException.PermissionDenied(destDir.path)
    }

    private fun guardNotIntoSelf(src: File, destDir: File) {
        if (!src.isDirectory) return
        val s = src.canonicalPath
        val d = destDir.canonicalPath
        if (d == s || d.startsWith(s + File.separator)) {
            throw ZibZipException.Unsupported("A folder can't be copied or moved into itself")
        }
    }
}
