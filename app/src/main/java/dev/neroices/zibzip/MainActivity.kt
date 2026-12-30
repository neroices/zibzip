package dev.neroices.zibzip

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.domain.FilePickRequest
import dev.neroices.zibzip.service.OperationService
import dev.neroices.zibzip.ui.ZibZipRoot
import dev.neroices.zibzip.ui.fileops.FileOpHostCoordinator
import dev.neroices.zibzip.ui.uriFor
import dev.neroices.zibzip.ui.theme.ZibZipTheme
import java.io.File

class MainActivity : ComponentActivity() {

    private var pickRequest by mutableStateOf<FilePickRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        enableEdgeToEdge()
        setContent {
            val settings by zibZipApp.settings.settings.collectAsStateWithLifecycle()
            ZibZipTheme(settings) {
                ZibZipRoot(
                    pickRequest = pickRequest,
                    onPicked = ::finishPick,
                    onCancelPick = ::finishPickCanceled,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(OperationService.EXTRA_SHOW_OPERATIONS, false) == true) {
            FileOpHostCoordinator.requestShowRunning(zibZipApp.runner.tasks.value)
        }
        if (intent?.action == Intent.ACTION_GET_CONTENT) {
            zibZipApp.consumeIncoming()
            pickRequest = FilePickRequest(
                mimeTypes = requestedMimeTypes(intent),
                allowMultiple = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false),
            )
            return
        }
        if (pickRequest != null) return
        val uri = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        } ?: return
        if (uri.scheme != "content" && uri.scheme != "file") return
        zibZipApp.openIncoming(uri)
    }

    private fun requestedMimeTypes(intent: Intent): List<String> {
        val declared = intent.type?.takeIf { it.isNotBlank() }
        val extras = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val types = (listOfNotNull(declared) + extras).distinct().filter { it != "*/*" }
        return types.ifEmpty { listOf("*/*") }
    }

    private fun finishPick(paths: List<String>) {
        val uris = paths.mapNotNull { path ->
            runCatching {
                val file = File(path)
                if (!file.isFile || !file.canRead()) return@runCatching null
                uriFor(file)
            }.getOrNull()
        }
        if (uris.isEmpty()) {
            finishPickCanceled()
            return
        }
        if (uris.size < paths.size) {
            Toast.makeText(this, R.string.pick_some_files_unavailable, Toast.LENGTH_SHORT).show()
        }
        val result = buildPickResult(uris)
        val clip = ClipData.newUri(contentResolver, "files", result.uris.first()).apply {
            result.uris.drop(1).forEach { addItem(ClipData.Item(it)) }
        }
        setResult(
            RESULT_OK,
            Intent().apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = clip
                result.data?.let { setData(it) }
            },
        )
        pickRequest = null
        finish()
    }

    private fun finishPickCanceled() {
        setResult(RESULT_CANCELED)
        pickRequest = null
        finish()
    }
}

internal data class PickResult<T>(val uris: List<T>, val data: T?)

/**
 * Multi-select callers read ClipData; a lone data URI makes some of them (Chrome) treat the
 * result as a single file.
 */
internal fun <T> buildPickResult(uris: List<T>): PickResult<T> = PickResult(uris, uris.singleOrNull())
