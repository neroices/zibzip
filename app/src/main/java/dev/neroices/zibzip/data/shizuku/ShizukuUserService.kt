package dev.neroices.zibzip.data.shizuku

import android.content.Context
import android.os.ParcelFileDescriptor
import android.util.Base64
import dev.neroices.zibzip.data.TrashManager
import java.io.BufferedWriter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStreamWriter
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.system.exitProcess

/** Shizuku UserService executing restricted storage operations with shell privilege. */
class ShizukuUserService @Suppress("unused") constructor() : IPrivilegedFileService.Stub() {

    @Suppress("UNUSED_PARAMETER", "unused")
    constructor(context: Context) : this()

    override fun destroy() {
        exitProcess(0)
    }

    override fun exists(path: String): Boolean = File(path).exists()

    override fun isDirectory(path: String): Boolean = File(path).isDirectory

    override fun length(path: String): Long = File(path).length()

    override fun listDirectory(path: String, showHidden: Boolean): ParcelFileDescriptor {
        val dir = File(path)
        if (!dir.exists()) throw IllegalStateException("Not found: $path")
        if (!dir.isDirectory) throw IllegalStateException("Not a folder: $path")
        val children = dir.listFiles() ?: throw SecurityException("Permission denied: $path")

        val pipe = ParcelFileDescriptor.createPipe()
        val readSide = pipe[0]
        val writeSide = pipe[1]

        Thread {
            try {
                BufferedWriter(
                    OutputStreamWriter(ParcelFileDescriptor.AutoCloseOutputStream(writeSide), Charsets.UTF_8),
                ).use { writer ->
                    for (file in children) {
                        val name = file.name
                        if (name == TrashManager.TRASH_DIR_NAME) continue
                        val hidden = file.isHidden || name.startsWith('.')
                        if (!showHidden && hidden) continue

                        val isDir = if (file.isDirectory) "1" else "0"
                        val size = if (file.isDirectory) 0L else file.length()
                        val mod = file.lastModified()
                        val hiddenFlag = if (hidden) "1" else "0"
                        val encodedName = Base64.encodeToString(name.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                        val encodedPath = Base64.encodeToString(
                            file.absolutePath.toByteArray(Charsets.UTF_8),
                            Base64.NO_WRAP,
                        )
                        writer.write("$isDir\t$size\t$mod\t$hiddenFlag\t$encodedName\t$encodedPath\n")
                    }
                }
            } catch (_: IOException) {
                try {
                    writeSide.close()
                } catch (_: IOException) {
                    // Best-effort cleanup
                }
            }
        }.apply {
            isDaemon = true
            start()
        }

        return readSide
    }

    override fun mkdirs(path: String): Boolean {
        val dir = File(path)
        return dir.exists() || dir.mkdirs()
    }

    override fun createFile(path: String): Boolean {
        val file = File(path)
        file.parentFile?.mkdirs()
        return file.createNewFile()
    }

    override fun renameTo(srcPath: String, destPath: String): Boolean =
        File(srcPath).renameTo(File(destPath))

    override fun deletePaths(paths: Array<out String>): Int {
        var deleted = 0
        for (path in paths) {
            val file = File(path)
            if (file.exists() && file.deleteRecursively()) {
                deleted++
            }
        }
        return deleted
    }

    override fun copyPath(srcPath: String, destPath: String): Boolean =
        copyRecursively(File(srcPath), File(destPath))

    override fun openFileDescriptor(path: String, write: Boolean): ParcelFileDescriptor {
        val file = File(path)
        if (write) {
            file.parentFile?.mkdirs()
            val mode = ParcelFileDescriptor.MODE_CREATE or
                ParcelFileDescriptor.MODE_TRUNCATE or
                ParcelFileDescriptor.MODE_READ_WRITE
            return ParcelFileDescriptor.open(file, mode)
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun folderStats(path: String): LongArray {
        val root = File(path)
        if (!root.exists() || !root.isDirectory) return longArrayOf(0L, 0L, 0L)

        var totalBytes = 0L
        var filesCount = 0L
        var foldersCount = 0L
        val stack = ArrayDeque<File>()
        stack.addLast(root)

        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            val children = current.listFiles() ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    foldersCount++
                    stack.addLast(child)
                } else {
                    filesCount++
                    totalBytes += child.length()
                }
            }
        }
        return longArrayOf(totalBytes, filesCount, foldersCount)
    }

    override fun sha256(path: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(IO_BUFFER_SIZE)
        FileInputStream(File(path)).use { input ->
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    override fun isSameFile(path1: String, path2: String): Boolean = try {
        Files.isSameFile(File(path1).toPath(), File(path2).toPath())
    } catch (_: IOException) {
        false
    }

    private fun copyRecursively(src: File, dest: File): Boolean {
        if (!src.exists()) return false
        if (src.isDirectory) {
            if (!dest.exists() && !dest.mkdirs()) return false
            val children = src.listFiles() ?: return false
            for (child in children) {
                if (!copyRecursively(child, File(dest, child.name))) return false
            }
            return true
        }
        dest.parentFile?.mkdirs()
        val buffer = ByteArray(IO_BUFFER_SIZE)
        FileInputStream(src).use { input ->
            FileOutputStream(dest).use { output ->
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                }
            }
        }
        return true
    }

    companion object {
        private const val IO_BUFFER_SIZE = 256 * 1024
    }
}
