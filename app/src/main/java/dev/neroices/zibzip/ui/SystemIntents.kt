package dev.neroices.zibzip.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import dev.neroices.zibzip.MainActivity
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.CrashReportManager
import dev.neroices.zibzip.data.StorageProvider
import dev.neroices.zibzip.domain.FileTypes
import dev.neroices.zibzip.zibZipApp
import java.io.File

internal fun Context.uriFor(file: File): Uri {
    val target = file.canonicalFile
    val roots = buildList {
        StorageProvider(this@uriFor).volumes(withStats = false).forEach { add(File(it.path)) }
        add(cacheDir)
        add(filesDir)
        externalCacheDir?.let(::add)
        addAll(getExternalFilesDirs(null).filterNotNull())
    }
    val allowed = roots.any { root ->
        val base = root.canonicalPath.trimEnd('/')
        target.path == base || target.path.startsWith("$base/")
    }
    if (!allowed) throw SecurityException("Refusing to share a file outside storage: $target")
    return FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
}

private fun mimeOf(file: File): String {
    val byName = mimeOf(file.name)
    return if (byName == "*/*" && FileTypes.isTextFile(file)) "text/plain" else byName
}

private fun mimeOf(name: String): String {
    val ext = name.substringAfterLast('.', "").lowercase()
    if (ext == "apk") return "application/vnd.android.package-archive"
    val systemMime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
    if (systemMime != null) return systemMime
    if (FileTypes.isTextFile(name)) return "text/plain"
    return "*/*"
}

/** Directly prompts Android Package Installer to install [path]. */
fun Context.installApk(path: String) {
    val file = File(path)
    if (!file.exists()) {
        zibZipApp.toast(getString(R.string.intent_apk_missing))
        return
    }
    try {
        val uri = uriFor(file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        zibZipApp.toast(getString(R.string.intent_no_package_installer))
    } catch (e: SecurityException) {
        // If unknown sources permission is blocked
        try {
            val manageIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(manageIntent)
            zibZipApp.toast(getString(R.string.intent_allow_install_unknown_apps))
        } catch (_: Exception) {
            zibZipApp.toast(getString(R.string.intent_install_permission_required))
        }
    } catch (e: Exception) {
        zibZipApp.toast(getString(R.string.intent_installer_open_failed, e.message ?: ""))
    }
}

/** Opens [path] in whichever app the user has chosen for that type. */
fun Context.openFile(path: String) {
    val file = File(path)
    if (!file.exists()) {
        zibZipApp.toast(getString(R.string.intent_file_missing))
        return
    }
    if (file.extension.equals("apk", ignoreCase = true)) {
        installApk(path)
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uriFor(file), mimeOf(file))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        zibZipApp.toast(getString(R.string.intent_no_app_open_file))
    } catch (e: IllegalArgumentException) {
        zibZipApp.toast(getString(R.string.intent_file_cannot_share))
    }
}

/** Opens the chooser for [path] without offering ZibZip itself. */
fun Context.openFileWith(path: String) {
    val file = File(path)
    if (!file.exists()) {
        zibZipApp.toast(getString(R.string.intent_file_missing))
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uriFor(file), mimeOf(file))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = Intent.createChooser(intent, null)
            .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(this, MainActivity::class.java)))
        startActivity(chooser)
    } catch (_: ActivityNotFoundException) {
        zibZipApp.toast(getString(R.string.intent_no_app_open_file))
    } catch (_: IllegalArgumentException) {
        zibZipApp.toast(getString(R.string.intent_file_cannot_share))
    }
}

fun Context.shareFiles(paths: List<String>) {
    val files = paths.map(::File).filter { it.isFile }
    if (files.isEmpty()) return
    try {
        val uris = ArrayList(files.map { uriFor(it) })
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND)
                .setType(mimeOf(files[0]))
                .putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE)
                .setType("*/*")
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        zibZipApp.toast(getString(R.string.intent_no_app_share))
    } catch (e: IllegalArgumentException) {
        zibZipApp.toast(getString(R.string.intent_files_cannot_share))
    }
}

fun Context.shareTextFile(content: String, filename: String = CrashReportManager.getLogFileName()) {
    try {
        val file = File(cacheDir, filename)
        file.writeText(content)
        val uri = uriFor(file)
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, content)
            .putExtra(Intent.EXTRA_SUBJECT, filename)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        zibZipApp.toast(getString(R.string.intent_no_app_share_log))
    } catch (e: IllegalArgumentException) {
        zibZipApp.toast(getString(R.string.intent_log_cannot_share))
    }
}

/** Opens the system screen where the user grants "All files access" to this app. */
fun Context.openAllFilesAccessSettings() {
    val appIntent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(appIntent)
    } catch (e: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
