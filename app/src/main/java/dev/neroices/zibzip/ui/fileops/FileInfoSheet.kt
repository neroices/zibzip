package dev.neroices.zibzip.ui.fileops

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.FolderStats
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.FileKind
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.components.CodeLanguageIcon
import dev.neroices.zibzip.ui.components.FolderTileIcon
import dev.neroices.zibzip.ui.components.codeLanguageVisualFor
import dev.neroices.zibzip.ui.components.kindVisual
import dev.neroices.zibzip.ui.components.rememberThumbnail
import dev.neroices.zibzip.ui.components.specialFolderBadgeIcon
import dev.neroices.zibzip.ui.itemsLabel
import dev.neroices.zibzip.ui.shareFiles
import dev.neroices.zibzip.zibZipApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat

@Composable
fun FileInfoSheet(
    items: List<FileItem>,
    folderStats: suspend (String) -> FolderStats,
    calculateSha256: suspend (String) -> String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val locale = LocalLocale.current.platformLocale
    val intFormat = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val clipboard = remember(context) { context.getSystemService(ClipboardManager::class.java) }

    val single = items.singleOrNull()
    val isSingleFile = single != null && !single.isDirectory

    var totalBytes by remember(items) { mutableStateOf<Long?>(if (isSingleFile) single.size else null) }
    var fileCount by remember(items) { mutableIntStateOf(0) }
    var folderCount by remember(items) { mutableIntStateOf(0) }
    var permissions by remember(single?.path) { mutableStateOf<String?>(null) }

    var shaTrigger by remember(single?.path) { mutableIntStateOf(0) }
    var shaLoading by remember(single?.path) { mutableStateOf(false) }
    var shaValue by remember(single?.path) { mutableStateOf<String?>(null) }
    var shaFailed by remember(single?.path) { mutableStateOf(false) }

    LaunchedEffect(single?.path) {
        if (single != null) {
            permissions = withContext(Dispatchers.IO) { readFilePermissions(single.path) }
        }
    }

    LaunchedEffect(items) {
        if (isSingleFile) {
            totalBytes = single.size
            return@LaunchedEffect
        }
        var bytes = 0L
        var files = 0
        var folders = 0
        for (item in items) {
            if (item.isDirectory) {
                folders++
                val stats = runCatching { folderStats(item.path) }.getOrNull()
                if (stats != null) {
                    bytes += stats.bytes
                    files += stats.files
                    folders += stats.folders
                }
            } else {
                files++
                bytes += item.size
            }
            totalBytes = bytes
            fileCount = files
            folderCount = folders
        }
        totalBytes = bytes
    }

    LaunchedEffect(single?.path, shaTrigger) {
        if (isSingleFile && shaTrigger > 0 && shaValue == null) {
            shaLoading = true
            shaFailed = false
            val hash = runCatching { calculateSha256(single.path) }.getOrNull()
            if (hash != null) {
                shaValue = hash
            } else {
                shaFailed = true
            }
            shaLoading = false
        }
    }

    val title = single?.name ?: itemsLabel(items.size)
    val subtitle = when {
        single == null -> totalBytes?.let { formatSize(it) } ?: stringResource(R.string.fileop_info_calculating)
        single.isDirectory -> stringResource(R.string.details_kind_folder)
        ArchiveFormat.detect(single.name) != null -> {
            val fmt = ArchiveFormat.detect(single.name)?.label.orEmpty()
            stringResource(R.string.fileop_info_type_archive, fmt)
        }
        single.typeLabel.isNotEmpty() -> single.typeLabel
        else -> stringResource(R.string.fileop_info_type_file)
    }

    val shareablePaths = remember(items) { items.filter { !it.isDirectory }.map { it.path } }
    val curBytes = totalBytes
    val sizeText = if (curBytes == null) {
        stringResource(R.string.fileop_info_calculating)
    } else {
        stringResource(
            R.string.details_size_with_bytes,
            formatSize(curBytes),
            intFormat.format(curBytes),
        )
    }
    val locationText = single?.parentPath?.ifEmpty { "/" }
        ?: items.firstOrNull()?.parentPath?.ifEmpty { "/" }.orEmpty()
    val modifiedText = rememberFormattedDateTime(single?.lastModified ?: 0L)

    val copyToClipboard: (String, String) -> Unit = { label, text ->
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        context.zibZipApp.toast(resources.getString(R.string.fileop_info_copied))
    }

    FileOpBottomSheet(
        title = title,
        subtitle = subtitle,
        onDismiss = onDismiss,
        headerLeading = { InfoHeaderPreview(single = single) },
        footer = { dismissAndThen ->
            SheetActionBar(
                secondaryLabel = stringResource(R.string.action_share),
                onSecondaryClick = {
                    if (shareablePaths.isNotEmpty()) {
                        context.shareFiles(shareablePaths)
                    }
                },
                secondaryEnabled = shareablePaths.isNotEmpty(),
                primaryLabel = stringResource(R.string.action_done),
                onPrimaryClick = { dismissAndThen(onDismiss) },
            )
        },
    ) {
        SheetRow(
            title = stringResource(R.string.fileop_info_size),
            trailingText = sizeText,
            showDivider = false,
        )
        if (single == null || single.isDirectory) {
            SheetRow(
                title = stringResource(R.string.details_label_contains),
                trailingText = stringResource(
                    R.string.details_contains_value,
                    pluralStringResource(R.plurals.file_count, fileCount, fileCount),
                    pluralStringResource(R.plurals.folder_count, folderCount, folderCount),
                ),
            )
        }
        if (locationText.isNotEmpty()) {
            SheetRow(
                title = stringResource(R.string.fileop_info_location),
                subtitle = locationText,
                subtitleTextDirection = TextDirection.Ltr,
                onClick = { copyToClipboard(resources.getString(R.string.fileop_info_location), locationText) },
            )
        }
        if (single != null) {
            SheetRow(
                title = stringResource(R.string.details_label_path),
                subtitle = single.path,
                subtitleTextDirection = TextDirection.Ltr,
                onClick = { copyToClipboard(resources.getString(R.string.details_path_clip_label), single.path) },
            )
        }
        if (modifiedText.isNotEmpty()) {
            SheetRow(
                title = stringResource(R.string.fileop_info_modified),
                trailingText = modifiedText,
            )
        }
        if (single != null && !permissions.isNullOrEmpty()) {
            SheetRow(
                title = stringResource(R.string.fileop_info_permissions),
                trailingText = permissions,
            )
        }
        if (isSingleFile) {
            val hash = shaValue
            SheetRow(
                title = stringResource(R.string.fileop_info_sha256),
                subtitle = when {
                    hash != null -> hash
                    shaLoading -> stringResource(R.string.fileop_info_calculating)
                    shaFailed -> stringResource(R.string.details_unavailable)
                    else -> null
                },
                trailingContent = {
                    val trailingState = when {
                        hash != null -> 2
                        shaLoading -> 1
                        else -> 0
                    }
                    AnimatedContent(
                        targetState = trailingState,
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                        label = "shaTrailing",
                    ) { state ->
                        when (state) {
                            2 -> {
                                FilledTonalButton(
                                    onClick = { if (hash != null) copyToClipboard("SHA-256", hash) },
                                    shape = SheetButtonShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_copy),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                            1 -> {
                                Text(
                                    text = stringResource(R.string.fileop_info_calculating),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            else -> {
                                FilledTonalButton(
                                    onClick = { shaTrigger++ },
                                    shape = SheetButtonShape,
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (shaFailed) R.string.fileop_info_retry else R.string.fileop_info_calculate,
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                },
                onClick = hash?.let { { copyToClipboard("SHA-256", it) } },
            )
        }
    }
}

@Composable
private fun InfoHeaderPreview(single: FileItem?) {
    val cs = MaterialTheme.colorScheme
    if (single == null) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(cs.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = cs.onSecondaryContainer,
                modifier = Modifier.size(26.dp),
            )
        }
        return
    }

    val isDark = cs.surface.luminance() < 0.5f
    val visual = kindVisual(single.kind)
    val codeVisual = remember(single.name, single.kind) {
        if (single.kind == FileKind.Code) codeLanguageVisualFor(single.name) else null
    }
    val thumbnail by rememberThumbnail(single.path, single.kind, single.lastModified)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(codeVisual?.container(isDark) ?: visual.container),
        contentAlignment = Alignment.Center,
    ) {
        val thumb = thumbnail
        when {
            single.kind == FileKind.Folder -> {
                val badge = remember(single.name, single.path) {
                    specialFolderBadgeIcon(single.name, single.path)
                }
                FolderTileIcon(
                    visual = visual,
                    badgeIcon = badge,
                    appIcon = thumb,
                    folderSize = 34.dp,
                    badgeSize = 14.dp,
                    appBadgeSize = 22.dp,
                )
            }
            thumb != null -> {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                if (single.kind == FileKind.Video || single.kind == FileKind.Audio) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = 0.28f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (single.kind == FileKind.Video) Icons.Rounded.PlayArrow else Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            codeVisual != null -> {
                CodeLanguageIcon(visual = codeVisual, iconSize = 26.dp)
            }
            else -> {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    tint = visual.content,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}
