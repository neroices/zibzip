package dev.neroices.zibzip.data

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import dev.neroices.zibzip.BuildConfig
import dev.neroices.zibzip.R
import dev.neroices.zibzip.ui.uriFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

@Serializable
internal data class GitHubAssetDto(
    val name: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String,
    val size: Long = 0L,
)

@Serializable
internal data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String,
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    @SerialName("published_at") val publishedAt: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList(),
)

data class UpdateRelease(
    val versionName: String,
    val tagName: String,
    val title: String,
    val notes: String,
    val releaseUrl: String,
    val apkName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val publishedAt: Long = 0L,
    val checksumUrl: String = "",
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: UpdateRelease) : UpdateState
    data class Downloading(
        val release: UpdateRelease,
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : UpdateState
    data class ReadyToInstall(val release: UpdateRelease, val apkPath: String) : UpdateState
    data class Error(val message: String) : UpdateState
}

internal data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val build: Int = 0,
    val preRelease: List<String> = emptyList(),
) : Comparable<SemVer> {

    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        if (build != other.build) return build.compareTo(other.build)

        if (preRelease.isEmpty() && other.preRelease.isEmpty()) return 0
        if (preRelease.isEmpty()) return 1
        if (other.preRelease.isEmpty()) return -1

        val count = minOf(preRelease.size, other.preRelease.size)
        for (i in 0 until count) {
            val a = preRelease[i]
            val b = other.preRelease[i]
            if (a == b) continue
            val aNum = a.toIntOrNull()
            val bNum = b.toIntOrNull()
            return when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1
                bNum != null -> 1
                else -> a.compareTo(b)
            }
        }
        return preRelease.size.compareTo(other.preRelease.size)
    }

    companion object {
        fun parse(raw: String): SemVer? {
            val stripped = raw.trim().removePrefix("v").removePrefix("V").substringBefore('+')
            if (stripped.isEmpty()) return null
            val dashIndex = stripped.indexOf('-')
            val corePart = if (dashIndex >= 0) stripped.substring(0, dashIndex) else stripped
            val prePart = if (dashIndex >= 0) stripped.substring(dashIndex + 1) else ""
            val nums = corePart.split('.')
            if (nums.size !in 2..4) return null
            val major = nums[0].toIntOrNull() ?: return null
            val minor = nums[1].toIntOrNull() ?: return null
            val patch = if (nums.size >= 3) nums[2].toIntOrNull() ?: return null else 0
            val build = if (nums.size == 4) nums[3].toIntOrNull() ?: return null else 0
            val pre = if (prePart.isEmpty()) emptyList() else prePart.split('.').filter { it.isNotEmpty() }
            return SemVer(major = major, minor = minor, patch = patch, build = build, preRelease = pre)
        }
    }
}

internal fun selectBestApkAsset(
    assets: List<GitHubAssetDto>,
    supportedAbis: List<String>,
): GitHubAssetDto? {
    val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
    if (apks.isEmpty()) return null
    for (abi in supportedAbis) {
        val needle = abi.lowercase()
        apks.firstOrNull { needle in it.name.lowercase() }?.let { return it }
    }
    return apks.firstOrNull { "universal" in it.name.lowercase() }
}

private const val CHECKSUM_ASSET_NAME = "SHA256SUMS.txt"

internal fun parsePublishedAt(raw: String): Long =
    runCatching { java.time.Instant.parse(raw).toEpochMilli() }.getOrDefault(0L)

internal fun parseSha256ForFile(sumsText: String, fileName: String): String? {
    for (rawLine in sumsText.lineSequence()) {
        val line = rawLine.trim()
        if (line.isEmpty()) continue
        val separator = line.indexOfFirst { it.isWhitespace() }
        if (separator <= 0) continue
        val hash = line.substring(0, separator)
        if (hash.length != 64 || !hash.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }) continue
        val name = line.substring(separator).trim().removePrefix("*")
        if (name == fileName) return hash.lowercase()
    }
    return null
}

internal fun selectLatestUpdate(
    releases: List<GitHubReleaseDto>,
    currentVersion: String,
    supportedAbis: List<String>,
): UpdateRelease? {
    val currentSemVer = SemVer.parse(currentVersion) ?: return null
    var bestVer: SemVer? = null
    var bestRelease: UpdateRelease? = null

    for (dto in releases) {
        if (dto.draft) continue
        val tagSemVer = SemVer.parse(dto.tagName) ?: continue
        if (tagSemVer <= currentSemVer) continue
        if (currentSemVer.preRelease.isEmpty() && tagSemVer.preRelease.isNotEmpty()) continue
        val asset = selectBestApkAsset(dto.assets, supportedAbis) ?: continue
        val prevBest = bestVer
        if (prevBest == null || tagSemVer > prevBest) {
            bestVer = tagSemVer
            val cleanVersion = dto.tagName.trim().removePrefix("v").removePrefix("V")
            val checksumUrl = dto.assets
                .firstOrNull { it.name.equals(CHECKSUM_ASSET_NAME, ignoreCase = true) }
                ?.browserDownloadUrl
                .orEmpty()
            bestRelease = UpdateRelease(
                versionName = cleanVersion,
                tagName = dto.tagName,
                title = dto.name.ifBlank { dto.tagName },
                notes = dto.body.trim(),
                releaseUrl = dto.htmlUrl,
                apkName = asset.name,
                downloadUrl = asset.browserDownloadUrl,
                sizeBytes = asset.size,
                publishedAt = parsePublishedAt(dto.publishedAt),
                checksumUrl = checksumUrl,
            )
        }
    }
    return bestRelease
}

class AppUpdater(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val updatesDir: File get() = File(context.cacheDir, UPDATES_DIR)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _promptRelease = MutableStateFlow<UpdateRelease?>(null)
    val promptRelease: StateFlow<UpdateRelease?> = _promptRelease.asStateFlow()

    private var activeJob: Job? = null

    fun checkForUpdates(silent: Boolean = false) {
        if (_state.value is UpdateState.Downloading) return
        if (silent && _state.value is UpdateState.Checking) return
        activeJob?.cancel()
        activeJob = scope.launch {
            if (!silent) _state.value = UpdateState.Checking
            try {
                val releases = withContext(Dispatchers.IO) { fetchReleases() }
                val latest = selectLatestUpdate(
                    releases = releases,
                    currentVersion = BuildConfig.VERSION_NAME,
                    supportedAbis = Build.SUPPORTED_ABIS.toList(),
                )
                if (latest != null) {
                    _state.value = UpdateState.Available(latest)
                    if (silent) _promptRelease.value = latest
                } else if (!silent) {
                    _state.value = UpdateState.UpToDate
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.log("Update check failed: ${e.message}", e)
                if (!silent) {
                    _state.value = UpdateState.Error(
                        e.message?.takeIf { it.isNotBlank() } ?: context.getString(R.string.update_error_check),
                    )
                }
            }
        }
    }

    fun downloadUpdate(release: UpdateRelease) {
        if (_state.value is UpdateState.Downloading) return
        activeJob?.cancel()
        activeJob = scope.launch {
            _state.value = UpdateState.Downloading(release, 0L, release.sizeBytes)
            try {
                val apkFile = withContext(Dispatchers.IO) {
                    downloadApk(release) { downloaded, total ->
                        _state.value = UpdateState.Downloading(release, downloaded, total)
                    }
                }
                _state.value = UpdateState.ReadyToInstall(release, apkFile.absolutePath)
                installApk(apkFile)
            } catch (e: CancellationException) {
                if (_state.value is UpdateState.Downloading) {
                    _state.value = UpdateState.Available(release)
                }
                throw e
            } catch (e: Exception) {
                AppLogger.log("Update download failed for ${release.tagName}: ${e.message}", e)
                _state.value = UpdateState.Error(
                    e.message?.takeIf { it.isNotBlank() } ?: context.getString(R.string.update_error_download),
                )
            }
        }
    }

    fun installDownloadedApk(apkPath: String): Boolean {
        val file = File(apkPath)
        if (!file.exists()) {
            _state.value = UpdateState.Error(context.getString(R.string.update_error_file_missing))
            return false
        }
        return installApk(file)
    }

    fun cancelDownload() {
        val current = _state.value
        activeJob?.cancel()
        if (current is UpdateState.Downloading) {
            _state.value = UpdateState.Available(current.release)
        }
    }

    fun dismissPrompt() {
        _promptRelease.value = null
    }

    private fun fetchReleases(): List<GitHubReleaseDto> {
        val conn = (URI.create(RELEASES_API_URL).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "zibzip/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IOException("GitHub returned HTTP $code")
            }
            val payload = conn.inputStream.bufferedReader().use { it.readText() }
            json.decodeFromString<List<GitHubReleaseDto>>(payload)
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun downloadApk(
        release: UpdateRelease,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): File {
        val dir = updatesDir.apply {
            if (exists()) {
                listFiles()?.forEach { it.delete() }
            }
            mkdirs()
        }
        val expectedSha256 = fetchChecksum(release)
        return downloadToFile(
            downloadUrl = release.downloadUrl,
            fileName = release.apkName,
            fallbackTotalBytes = release.sizeBytes,
            dir = dir,
            userAgent = "zibzip/${BuildConfig.VERSION_NAME}",
            expectedSha256 = expectedSha256,
            onProgress = onProgress,
        )
    }

    private fun fetchChecksum(release: UpdateRelease): String {
        if (release.checksumUrl.isBlank()) {
            throw IOException("Missing SHA-256 checksum for ${release.apkName}")
        }
        val conn = (URI.create(release.checksumUrl).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", "zibzip/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("Checksum download failed with HTTP $code")
            val payload = conn.inputStream.bufferedReader().use { it.readText() }
            parseSha256ForFile(payload, release.apkName)
                ?: throw IOException("No SHA-256 checksum found for ${release.apkName}")
        } finally {
            conn.disconnect()
        }
    }

    private fun installApk(apkFile: File): Boolean {
        return try {
            if (!context.packageManager.canRequestPackageInstalls()) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    "package:${context.packageName}".toUri(),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(settingsIntent)
                return false
            }
            val apkUri = context.uriFor(apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(apkUri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(installIntent)
            _promptRelease.value = null
            true
        } catch (e: Exception) {
            _state.value = UpdateState.Error(
                e.message?.takeIf { it.isNotBlank() } ?: context.getString(R.string.update_error_installer),
            )
            false
        }
    }

    companion object {
        const val UPDATES_DIR = "updates"
        private const val RELEASES_API_URL = "https://api.github.com/repos/neroices/zibzip/releases?per_page=20"
        internal const val CONNECT_TIMEOUT_MS = 10_000
        internal const val READ_TIMEOUT_MS = 20_000
    }
}

internal suspend fun downloadToFile(
    downloadUrl: String,
    fileName: String,
    fallbackTotalBytes: Long,
    dir: File,
    userAgent: String,
    expectedSha256: String,
    onProgress: (downloaded: Long, total: Long) -> Unit,
): File {
    val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val partFile = File(dir, "$safeName.part")
    val targetFile = File(dir, safeName)
    val digest = MessageDigest.getInstance("SHA-256")

    val conn = (URI.create(downloadUrl).toURL().openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        instanceFollowRedirects = true
        connectTimeout = AppUpdater.CONNECT_TIMEOUT_MS
        readTimeout = AppUpdater.READ_TIMEOUT_MS
        setRequestProperty("User-Agent", userAgent)
    }
    try {
        val code = conn.responseCode
        if (code !in 200..299) {
            throw IOException("Download failed with HTTP $code")
        }
        val expectedLength = conn.contentLengthLong
        val total = expectedLength.takeIf { it > 0L } ?: fallbackTotalBytes
        var downloaded = 0L
        var lastEmitAt = 0L
        conn.inputStream.use { input ->
            partFile.outputStream().use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    digest.update(buffer, 0, read)
                    downloaded += read
                    val now = System.currentTimeMillis()
                    if (now - lastEmitAt >= 120L) {
                        lastEmitAt = now
                        onProgress(downloaded, total)
                    }
                }
            }
        }
        if (expectedLength > 0L && downloaded != expectedLength) {
            throw IOException("Incomplete download ($downloaded / $expectedLength bytes)")
        }
        val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
        if (!actualSha256.equals(expectedSha256.trim(), ignoreCase = true)) {
            throw IOException("Downloaded file failed SHA-256 verification")
        }
        onProgress(downloaded, maxOf(total, downloaded))
        if (!partFile.renameTo(targetFile)) {
            partFile.copyTo(targetFile, overwrite = true)
            partFile.delete()
        }
        return targetFile
    } catch (t: Throwable) {
        partFile.delete()
        throw t
    } finally {
        conn.disconnect()
    }
}
