package dev.neroices.zibzip.ui.components

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dev.neroices.zibzip.domain.ArchiveEntryItem
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.FileKind
import dev.neroices.zibzip.domain.FileTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

object ThumbnailLoader {

    private const val MAX_DISK_CACHE_BYTES = 25L * 1024 * 1024
    internal const val MAX_ARCHIVE_THUMB_ENTRY_BYTES = 15L * 1024 * 1024
    private var lastTrimTime = 0L
    private val archiveThumbSemaphore = Semaphore(2)

    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024).toInt()
    private val cacheSizeKb = (maxMemoryKb / 8).coerceIn(16 * 1024, 64 * 1024)

    private val cache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int {
            return bitmap.byteCount / 1024
        }
    }

    private val apkVersionCache = object : LruCache<String, String>(1024) {}
    private val noApkVersionCache = object : LruCache<String, Boolean>(1024) {}
    private val failedArchiveThumbCache = object : LruCache<String, Boolean>(1024) {}

    fun get(path: String, lastModified: Long): Bitmap? {
        return cache.get("$path:$lastModified")
    }

    fun invalidate(path: String) {
        val prefix = "$path:"
        cache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { cache.remove(it) }
    }

    fun getArchiveEntry(archivePath: String, archiveLastModified: Long, entryPath: String): Bitmap? {
        return cache.get(archiveEntryKey(archivePath, archiveLastModified, entryPath))
    }

    private fun archiveEntryKey(archivePath: String, archiveLastModified: Long, entryPath: String): String =
        "zipthumb:$archivePath:$archiveLastModified:$entryPath"

    suspend fun loadArchiveEntryThumbnail(
        context: Context,
        archivePath: String,
        archiveLastModified: Long,
        entryPath: String,
    ): Bitmap? {
        val key = archiveEntryKey(archivePath, archiveLastModified, entryPath)
        cache.get(key)?.let { return it }
        if (failedArchiveThumbCache.get(key) == true) return null

        return withContext(Dispatchers.IO) {
            readFromDiskCache(context, key)?.let { cached ->
                cache.put(key, cached)
                return@withContext cached
            }
            val bitmap = archiveThumbSemaphore.withPermit {
                val bytes = readZipEntryBytes(File(archivePath), entryPath, MAX_ARCHIVE_THUMB_ENTRY_BYTES)
                    ?: return@withPermit null
                decodeSampledImageBytes(bytes, 96, 96)
            }
            if (bitmap != null) {
                saveToDiskCache(context, key, bitmap)
                cache.put(key, bitmap)
            } else {
                failedArchiveThumbCache.put(key, true)
            }
            bitmap
        }
    }

    fun getApkVersion(path: String, lastModified: Long): String? {
        return apkVersionCache.get("$path:$lastModified")
    }

    fun hasNoApkVersion(path: String, lastModified: Long): Boolean {
        return noApkVersionCache.get("$path:$lastModified") == true
    }

    suspend fun loadThumbnail(context: Context, path: String, kind: FileKind, lastModified: Long): Bitmap? {
        val key = "$path:$lastModified"
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            readFromDiskCache(context, key)?.let { cached ->
                cache.put(key, cached)
                return@withContext cached
            }

            val bitmap: Bitmap? = if (kind == FileKind.Folder) {
                decodeFolderAppIcon(context, path)
            } else {
                val file = File(path)
                if (!file.exists() || !file.canRead()) return@withContext null
                when (kind) {
                    FileKind.Image -> decodeImageThumbnail(file, 96, 96)
                    FileKind.Video -> decodeVideoThumbnail(file, 96, 96)
                    FileKind.Apk -> decodeApkIcon(context, file)
                    FileKind.Audio -> decodeAudioThumbnail(file, 96, 96)
                    else -> null
                }
            }

            if (bitmap != null) {
                saveToDiskCache(context, key, bitmap)
                cache.put(key, bitmap)
            }
            bitmap
        }
    }

    private fun diskCacheFile(context: Context, key: String): File {
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(File(context.cacheDir, "thumbnails"), "$hash.thumb")
    }

    private fun readFromDiskCache(context: Context, key: String): Bitmap? {
        return try {
            val file = diskCacheFile(context, key)
            if (file.exists() && file.length() > 0) {
                file.setLastModified(System.currentTimeMillis())
                BitmapFactory.decodeFile(file.absolutePath)
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun saveToDiskCache(context: Context, key: String, bitmap: Bitmap) {
        try {
            val dir = File(context.cacheDir, "thumbnails").apply { if (!exists()) mkdirs() }
            val file = diskCacheFile(context, key)
            val tempFile = File(dir, "${file.name}.tmp")
            tempFile.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 80, out)
            }
            tempFile.renameTo(file)
            trimDiskCache(dir)
        } catch (_: Throwable) {}
    }

    private fun trimDiskCache(dir: File) {
        val now = System.currentTimeMillis()
        if (now - lastTrimTime < 60_000) return
        lastTrimTime = now
        val files = dir.listFiles() ?: return
        var totalSize = files.sumOf { it.length() }
        if (totalSize > MAX_DISK_CACHE_BYTES) {
            files.sortBy { it.lastModified() }
            for (file in files) {
                val len = file.length()
                if (file.delete()) {
                    totalSize -= len
                    if (totalSize <= MAX_DISK_CACHE_BYTES * 3 / 4) break
                }
            }
        }
    }

    private fun decodeImageThumbnail(file: File, targetW: Int, targetH: Int): Bitmap? {
        return try {
            ThumbnailUtils.createImageThumbnail(file, Size(targetW, targetH), null)
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeVideoThumbnail(file: File, targetW: Int, targetH: Int): Bitmap? {
        return try {
            ThumbnailUtils.createVideoThumbnail(file, Size(targetW, targetH), null)
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun loadApkVersion(context: Context, path: String, lastModified: Long): String? {
        val key = "$path:$lastModified"
        apkVersionCache.get(key)?.let { return it }
        if (noApkVersionCache.get(key) == true) return null

        return withContext(Dispatchers.IO) {
            val file = File(path)
            if (!file.exists() || !file.canRead()) {
                noApkVersionCache.put(key, true)
                return@withContext null
            }
            val pi = archivePackageInfo(context.packageManager, file.absolutePath)
            val version = formatApkVersionLabel(pi?.versionName, pi?.longVersionCode ?: 0L)
            if (version != null) {
                apkVersionCache.put(key, version)
            } else {
                noApkVersionCache.put(key, true)
            }
            version
        }
    }

    private fun archivePackageInfo(pm: PackageManager, path: String): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(path, 0)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeApkIcon(context: Context, file: File): Bitmap? {
        return try {
            val pm = context.packageManager
            val pi = archivePackageInfo(pm, file.absolutePath) ?: return null
            val key = "${file.absolutePath}:${file.lastModified()}"
            val version = formatApkVersionLabel(pi.versionName, pi.longVersionCode)
            if (version != null) {
                apkVersionCache.put(key, version)
            } else {
                noApkVersionCache.put(key, true)
            }
            val appInfo = pi.applicationInfo ?: return null
            appInfo.sourceDir = file.absolutePath
            appInfo.publicSourceDir = file.absolutePath
            val iconDrawable = appInfo.loadIcon(pm) ?: return null
            drawableToBitmap(iconDrawable, 96, 96)
        } catch (_: Throwable) {
            null
        }
    }

    @Volatile
    private var installedLabelPackages: Map<String, String>? = null

    private fun decodeFolderAppIcon(context: Context, path: String): Bitmap? {
        for (pkg in appPackageCandidatesForFolder(path)) {
            decodePackageIcon(context, pkg)?.let { return it }
        }
        val key = appFolderLookupKey(path) ?: return null
        val matchedPkg = installedPackagesByLabel(context)[key] ?: return null
        return decodePackageIcon(context, matchedPkg)
    }

    private fun installedPackagesByLabel(context: Context): Map<String, String> {
        installedLabelPackages?.let { return it }
        val pm = context.packageManager
        val apps = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
        } catch (_: Throwable) {
            emptyList()
        }
        val map = LinkedHashMap<String, String>(apps.size)
        for (appInfo in apps) {
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrNull() ?: continue
            val normalized = normalizeAppFolderKey(label)
            if (normalized.length >= 3) {
                map.putIfAbsent(normalized, appInfo.packageName)
            }
        }
        installedLabelPackages = map
        return map
    }

    private fun decodePackageIcon(context: Context, packageName: String): Bitmap? {
        return try {
            val iconDrawable = context.packageManager.getApplicationIcon(packageName)
            drawableToBitmap(iconDrawable, 96, 96)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (_: Throwable) {
            null
        }
    }
}

private fun decodeAudioThumbnail(file: File, targetW: Int, targetH: Int): Bitmap? {
    try {
        return ThumbnailUtils.createAudioThumbnail(file, Size(targetW, targetH), null)
    } catch (_: Throwable) {}
    return decodeAudioEmbeddedPicture(file, targetW, targetH)
}

private fun decodeAudioEmbeddedPicture(file: File, targetW: Int, targetH: Int): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.absolutePath)
        val picBytes = retriever.embeddedPicture ?: return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(picBytes, 0, picBytes.size, opts)
        opts.inSampleSize = calculateInSampleSize(opts, targetW, targetH)
        opts.inJustDecodeBounds = false
        opts.inPreferredConfig = Bitmap.Config.RGB_565
        BitmapFactory.decodeByteArray(picBytes, 0, picBytes.size, opts)
    } catch (_: Throwable) {
        null
    } finally {
        try { retriever.release() } catch (_: Throwable) {}
    }
}

private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
    val (height: Int, width: Int) = options.outHeight to options.outWidth
    var inSampleSize = 1
    if (height > reqHeight || width > reqWidth) {
        val halfHeight: Int = height / 2
        val halfWidth: Int = width / 2
        while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize
}

private fun drawableToBitmap(drawable: Drawable, width: Int, height: Int): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        val b = drawable.bitmap
        if (b.width == width && b.height == height) return b
        return Bitmap.createScaledBitmap(b, width, height, true)
    }
    val bitmap = Bitmap.createBitmap(
        width.coerceAtLeast(1),
        height.coerceAtLeast(1),
        Bitmap.Config.ARGB_8888,
    )
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

internal fun formatApkVersionLabel(versionName: String?, versionCode: Long): String? {
    val clean = versionName?.trim()?.removePrefix("v")?.removePrefix("V")?.trim()
    if (!clean.isNullOrEmpty()) return "v$clean"
    if (versionCode > 0L) return "v$versionCode"
    return null
}

/**
 * Remembers a lightweight asynchronous thumbnail for a file row.
 */
@Composable
fun rememberThumbnail(path: String?, kind: FileKind, lastModified: Long): State<Bitmap?> {
    val context = LocalContext.current
    val state = remember(path, lastModified) {
        mutableStateOf(path?.let { ThumbnailLoader.get(it, lastModified) })
    }

    val shouldLoad = path != null && (
        kind == FileKind.Image ||
            kind == FileKind.Video ||
            kind == FileKind.Apk ||
            kind == FileKind.Audio ||
            (
                kind == FileKind.Folder &&
                    (androidPackageNameForFolder(path) != null || appFolderLookupKey(path) != null)
                )
        )
    if (path != null && shouldLoad) {
        LaunchedEffect(path, lastModified) {
            if (state.value == null) {
                state.value = ThumbnailLoader.loadThumbnail(context, path, kind, lastModified)
            }
        }
    }

    return state
}

internal fun isZipThumbnailEligible(format: ArchiveFormat?, entry: ArchiveEntryItem): Boolean {
    if (format != ArchiveFormat.ZIP) return false
    if (entry.isDirectory || entry.isEncrypted) return false
    if (entry.size <= 0L || entry.size > ThumbnailLoader.MAX_ARCHIVE_THUMB_ENTRY_BYTES) return false
    if (entry.name.endsWith(".svg", ignoreCase = true)) return false
    return FileTypes.kindOf(entry.name, isDirectory = false) == FileKind.Image
}

internal fun readZipEntryBytes(archiveFile: File, entryPath: String, maxBytes: Long): ByteArray? {
    if (!archiveFile.isFile || !archiveFile.canRead()) return null
    return runCatching {
        ZipFile(archiveFile).use { zip ->
            val normalized = entryPath.trimStart('/')
            val entry = zip.getEntry(normalized) ?: zip.getEntry("/$normalized") ?: return@use null
            if (entry.isDirectory) return@use null
            if (entry.size > maxBytes) return@use null
            zip.getInputStream(entry).use { input ->
                val out = ByteArrayOutputStream(entry.size.coerceIn(1024L, 262_144L).toInt())
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) return@use null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        }
    }.getOrNull()
}

private fun decodeSampledImageBytes(bytes: ByteArray, targetW: Int, targetH: Int): Bitmap? {
    return try {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        opts.inSampleSize = calculateInSampleSize(opts, targetW, targetH)
        opts.inJustDecodeBounds = false
        opts.inPreferredConfig = Bitmap.Config.RGB_565
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    } catch (_: Throwable) {
        null
    }
}

@Composable
fun rememberArchiveEntryThumbnail(
    archivePath: String,
    archiveLastModified: Long,
    entryPath: String,
    enabled: Boolean,
): State<Bitmap?> {
    val context = LocalContext.current
    val state = remember(archivePath, archiveLastModified, entryPath, enabled) {
        mutableStateOf(
            if (enabled) ThumbnailLoader.getArchiveEntry(archivePath, archiveLastModified, entryPath) else null,
        )
    }
    if (enabled) {
        LaunchedEffect(archivePath, archiveLastModified, entryPath) {
            if (state.value == null) {
                state.value = ThumbnailLoader.loadArchiveEntryThumbnail(
                    context = context,
                    archivePath = archivePath,
                    archiveLastModified = archiveLastModified,
                    entryPath = entryPath,
                )
            }
        }
    }
    return state
}

@Composable
fun rememberApkVersion(path: String?, kind: FileKind, lastModified: Long): State<String?> {
    val context = LocalContext.current
    val apkPath = path?.takeIf { kind == FileKind.Apk && it.endsWith(".apk", ignoreCase = true) }
    val state = remember(apkPath, lastModified) {
        mutableStateOf(apkPath?.let { ThumbnailLoader.getApkVersion(it, lastModified) })
    }

    if (apkPath != null) {
        LaunchedEffect(apkPath, lastModified) {
            if (state.value == null && !ThumbnailLoader.hasNoApkVersion(apkPath, lastModified)) {
                state.value = ThumbnailLoader.loadApkVersion(context, apkPath, lastModified)
            }
        }
    }

    return state
}
