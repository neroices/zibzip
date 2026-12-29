package dev.neroices.zibzip.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

@Serializable
data class NormalizedCropRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    fun isValid(): Boolean =
        left in 0f..1f &&
            top in 0f..1f &&
            right in 0f..1f &&
            bottom in 0f..1f &&
            right - left > 0.001f &&
            bottom - top > 0.001f
}

@Serializable
data class ImageEditRecord(
    val id: String,
    val targetPath: String,
    val backupFileName: String,
    val originalSize: Long,
    val editedSize: Long,
    val editedLastModified: Long,
    val editedSha256: String,
    val cropRect: NormalizedCropRect,
    val rotationDegrees: Float,
    val updatedAt: Long,
)

@Serializable
private data class ImageEditIndex(
    val records: List<ImageEditRecord> = emptyList(),
)

/**
 * Keeps untouched copies of images overwritten by the cropper so users can revert to the
 * original or re-crop non-destructively at any time.
 */
class ImageEditHistory(
    private val vaultDir: File,
    private val maxTotalBytes: Long = DEFAULT_MAX_BYTES,
) {
    private val lock = Any()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun findRecord(targetFile: File): ImageEditRecord? = synchronized(lock) {
        if (!targetFile.isFile) return null
        val canonical = canonicalPathOf(targetFile)
        val record = readIndexLocked().records.firstOrNull { it.targetPath == canonical } ?: return null
        val backup = File(vaultDir, record.backupFileName)
        if (!backup.isFile) return null
        if (!matchesEditedFile(targetFile, record)) return null
        record
    }

    fun backupFileFor(record: ImageEditRecord): File = File(vaultDir, record.backupFileName)

    fun commitOverwrite(
        targetFile: File,
        editedTempFile: File,
        cropRect: NormalizedCropRect,
        rotationDegrees: Float,
    ): ImageEditRecord = synchronized(lock) {
        vaultDir.mkdirs()
        val canonical = canonicalPathOf(targetFile)
        val current = readIndexLocked().records.toMutableList()
        val existingIdx = current.indexOfFirst { it.targetPath == canonical }
        val existing = current.getOrNull(existingIdx)
        val existingBackup = existing?.let { File(vaultDir, it.backupFileName) }
        val reuseOriginal = existing != null &&
            existingBackup != null &&
            existingBackup.isFile &&
            matchesEditedFile(targetFile, existing)

        val recordId: String
        val backupName: String
        val originalSize: Long
        if (reuseOriginal) {
            recordId = existing.id
            backupName = existing.backupFileName
            originalSize = existing.originalSize
        } else {
            if (existing != null) {
                existingBackup?.delete()
                current.removeAt(existingIdx)
            }
            recordId = UUID.randomUUID().toString()
            backupName = "$recordId.orig"
            val backupDest = File(vaultDir, backupName)
            copyAtomically(targetFile, backupDest)
            originalSize = backupDest.length()
        }

        replaceFileAtomically(editedTempFile, targetFile)

        val editedHash = sha256Hex(targetFile)
        val record = ImageEditRecord(
            id = recordId,
            targetPath = canonical,
            backupFileName = backupName,
            originalSize = originalSize,
            editedSize = targetFile.length(),
            editedLastModified = targetFile.lastModified(),
            editedSha256 = editedHash,
            cropRect = cropRect,
            rotationDegrees = ((rotationDegrees % 360f) + 360f) % 360f,
            updatedAt = System.currentTimeMillis(),
        )
        val updatedIdx = current.indexOfFirst { it.targetPath == canonical }
        if (updatedIdx >= 0) {
            current[updatedIdx] = record
        } else {
            current.add(record)
        }
        pruneListLocked(current)
        writeIndexLocked(ImageEditIndex(current))
        record
    }

    fun restoreOriginal(targetFile: File): Boolean = synchronized(lock) {
        if (!targetFile.isFile) return false
        val canonical = canonicalPathOf(targetFile)
        val current = readIndexLocked().records.toMutableList()
        val idx = current.indexOfFirst { it.targetPath == canonical }
        if (idx < 0) return false
        val record = current[idx]
        val backup = File(vaultDir, record.backupFileName)
        if (!backup.isFile || !matchesEditedFile(targetFile, record)) return false

        replaceFileAtomically(backup, targetFile)
        backup.delete()
        current.removeAt(idx)
        writeIndexLocked(ImageEditIndex(current))
        true
    }

    fun prune() {
        synchronized(lock) {
            if (!vaultDir.exists()) return
            val current = readIndexLocked().records.toMutableList()
            val beforeCount = current.size
            pruneListLocked(current)
            if (current.size != beforeCount) {
                writeIndexLocked(ImageEditIndex(current))
            }
            val referenced = current.mapTo(HashSet()) { it.backupFileName }
            vaultDir.listFiles()?.forEach { file ->
                if (file.name != INDEX_FILE_NAME && file.name !in referenced) {
                    file.delete()
                }
            }
        }
    }

    private fun pruneListLocked(records: MutableList<ImageEditRecord>) {
        records.removeAll { record ->
            val target = File(record.targetPath)
            val backup = File(vaultDir, record.backupFileName)
            val stale = !target.isFile || !backup.isFile || target.length() != record.editedSize
            if (stale) {
                backup.delete()
            }
            stale
        }

        var totalBytes = records.sumOf { File(vaultDir, it.backupFileName).length() }
        if (totalBytes <= maxTotalBytes) return

        val byOldest = records.sortedBy { it.updatedAt }
        for (oldest in byOldest) {
            if (totalBytes <= maxTotalBytes) break
            val backup = File(vaultDir, oldest.backupFileName)
            val len = backup.length()
            backup.delete()
            records.remove(oldest)
            totalBytes -= len
        }
    }

    private fun matchesEditedFile(targetFile: File, record: ImageEditRecord): Boolean {
        if (targetFile.length() != record.editedSize) return false
        if (targetFile.lastModified() == record.editedLastModified) return true
        return runCatching { sha256Hex(targetFile) == record.editedSha256 }.getOrDefault(false)
    }

    private fun readIndexLocked(): ImageEditIndex {
        val file = File(vaultDir, INDEX_FILE_NAME)
        if (!file.isFile) return ImageEditIndex()
        return runCatching {
            json.decodeFromString<ImageEditIndex>(file.readText())
        }.getOrDefault(ImageEditIndex())
    }

    private fun writeIndexLocked(index: ImageEditIndex) {
        vaultDir.mkdirs()
        val dest = File(vaultDir, INDEX_FILE_NAME)
        val tmp = File(vaultDir, "$INDEX_FILE_NAME.tmp")
        tmp.writeText(json.encodeToString(ImageEditIndex.serializer(), index))
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
    }

    private fun copyAtomically(src: File, dest: File) {
        val tmp = File(dest.parentFile ?: vaultDir, ".${dest.name}.tmp")
        try {
            src.inputStream().use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
        } catch (e: IOException) {
            tmp.delete()
            throw e
        }
    }

    private fun replaceFileAtomically(src: File, dest: File) {
        val parent = dest.parentFile ?: throw IOException("No parent directory for ${dest.path}")
        val tmp = File(parent, ".zibzip_edit_${UUID.randomUUID()}.tmp")
        try {
            src.inputStream().use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (!tmp.renameTo(dest)) {
                tmp.inputStream().use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                tmp.delete()
            }
        } catch (e: IOException) {
            tmp.delete()
            throw e
        }
    }

    private fun canonicalPathOf(file: File): String =
        runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val VAULT_DIR_NAME = "image_originals"
        private const val INDEX_FILE_NAME = "index.json"
        const val DEFAULT_MAX_BYTES = 200L * 1024L * 1024L
    }
}
