package dev.neroices.zibzip.ui.files

import android.content.ClipData
import android.content.ClipboardManager
import android.webkit.MimeTypeMap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.FileMagic
import dev.neroices.zibzip.domain.FileTypes
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.components.TopBarBlurSurface
import dev.neroices.zibzip.ui.components.formatDate
import dev.neroices.zibzip.ui.components.kindVisual
import dev.neroices.zibzip.ui.openFileWith
import dev.neroices.zibzip.ui.shareFiles
import dev.neroices.zibzip.zibZipApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val PREVIEW_BYTES = 4096

/** Read-only metadata screen for files no viewer can display. */
@Composable
fun FileDetailsScreen(path: String, onClose: () -> Unit) {
    BackHandler(enabled = true) { onClose() }

    val context = LocalContext.current
    val resources = LocalResources.current
    val file = remember(path) { File(path) }
    val visual = kindVisual(FileTypes.kindOf(file.name, isDirectory = false))

    val mime = remember(path) {
        val extension = file.name.substringAfterLast('.', "").lowercase()
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
    }
    var head by remember(path) { mutableStateOf<ByteArray?>(null) }
    var loading by remember(path) { mutableStateOf(true) }

    LaunchedEffect(path) {
        loading = true
        head = withContext(Dispatchers.IO) {
            runCatching {
                if (!file.exists() || !file.canRead()) return@runCatching null
                val length = minOf(file.length(), PREVIEW_BYTES.toLong()).toInt()
                val bytes = ByteArray(length)
                var read = 0
                file.inputStream().use { input ->
                    while (read < length) {
                        val count = input.read(bytes, read, length - read)
                        if (count <= 0) break
                        read += count
                    }
                }
                bytes.copyOf(read)
            }.getOrNull()
        }
        loading = false
    }

    val headBytes = head
    val preview = headBytes?.takeIf { it.isNotEmpty() }?.let(::hexDump)
    val elf = headBytes?.let(FileMagic::elfKind)
    val detected = when {
        elf == FileMagic.ElfKind.SharedObject -> stringResource(R.string.file_details_elf_shared)
        elf == FileMagic.ElfKind.Executable -> stringResource(R.string.file_details_elf_executable)
        elf != null -> stringResource(R.string.file_details_elf_other)
        headBytes != null -> FileMagic.sniffExtension(headBytes)?.uppercase()
            ?: stringResource(R.string.file_details_unknown)
        else -> stringResource(R.string.file_details_unknown)
    }
    val exists = file.exists()

    val detailsHaze = rememberHazeState()
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeightDp = with(LocalDensity.current) { topBarHeightPx.toDp() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(detailsHaze)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = topBarHeightDp + 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = visual.container,
                    modifier = Modifier.padding(end = 14.dp),
                ) {
                    Icon(
                        imageVector = visual.icon,
                        contentDescription = null,
                        tint = visual.content,
                        modifier = Modifier.padding(14.dp).size(28.dp),
                    )
                }
                Column {
                    SelectionContainer {
                        Text(
                            text = file.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = if (exists) formatSize(file.length()) else stringResource(R.string.details_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            InfoCard {
                InfoRow(stringResource(R.string.details_label_path), path)
                InfoRow(stringResource(R.string.file_details_mime), mime)
                InfoRow(stringResource(R.string.file_details_detected), detected)
                InfoRow(stringResource(R.string.details_label_modified), formatDate(file.lastModified()))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { context.shareFiles(listOf(path)) },
                    enabled = exists,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_share), maxLines = 1)
                }
                OutlinedButton(
                    onClick = { context.openFileWith(path) },
                    enabled = exists,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_open_with), maxLines = 1)
                }
            }

            TextButton(
                onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText(file.name, path))
                    context.zibZipApp.toast(resources.getString(R.string.details_path_copied))
                },
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.details_copy_path))
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.file_details_preview),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                when {
                    loading -> Text(
                        text = stringResource(R.string.file_details_loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    preview == null -> Text(
                        text = stringResource(R.string.file_details_preview_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    else -> Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = preview.orEmpty(),
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        TopBarBlurSurface(
            hazeState = detailsHaze,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .onSizeChanged { topBarHeightPx = it.height },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
                Text(
                    text = stringResource(R.string.file_details_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SelectionContainer {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

internal fun hexDump(bytes: ByteArray, bytesPerLine: Int = 8): String {
    if (bytes.isEmpty()) return ""
    val builder = StringBuilder()
    var offset = 0
    while (offset < bytes.size) {
        val end = minOf(offset + bytesPerLine, bytes.size)
        builder.append(offset.toString(16).uppercase().padStart(8, '0')).append("  ")
        for (index in offset until end) {
            builder.append((bytes[index].toInt() and 0xFF).toString(16).uppercase().padStart(2, '0')).append(' ')
        }
        repeat(bytesPerLine - (end - offset)) { builder.append("   ") }
        builder.append(' ')
        for (index in offset until end) {
            val value = bytes[index].toInt() and 0xFF
            builder.append(if (value in 0x20..0x7E) value.toChar() else '.')
        }
        if (end < bytes.size) builder.append('\n')
        offset = end
    }
    return builder.toString()
}
