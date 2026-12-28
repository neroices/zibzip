package dev.neroices.zibzip.ui.fileops

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.FolderStats
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.FileKind
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.itemsLabel

@Composable
fun DeleteSheet(
    items: List<FileItem>,
    mustDeletePermanently: Boolean,
    defaultPermanent: Boolean = false,
    folderStats: (suspend (String) -> FolderStats)? = null,
    onDismiss: () -> Unit,
    onConfirm: (permanent: Boolean) -> Unit,
) {
    var deletePermanently by rememberSaveable(mustDeletePermanently, defaultPermanent) {
        mutableStateOf(mustDeletePermanently || defaultPermanent)
    }
    val dirStats = remember(items) { mutableStateMapOf<String, FolderStats>() }

    LaunchedEffect(items, folderStats) {
        if (folderStats == null) return@LaunchedEffect
        for (item in items) {
            if (item.isDirectory) {
                runCatching { folderStats(item.path) }.getOrNull()?.let { stats ->
                    dirStats[item.path] = stats
                }
            }
        }
    }

    val totalBytes = items.sumOf { item ->
        if (item.isDirectory) dirStats[item.path]?.bytes ?: item.size else item.size
    }

    val single = items.singleOrNull()
    val title = if (single != null) {
        stringResource(R.string.fileop_delete_single_title, single.name)
    } else {
        pluralStringResource(R.plurals.dialog_delete_items_title, items.size, items.size)
    }
    val subtitle = if (totalBytes > 0L) {
        stringResource(R.string.fileop_total_in_size, formatSize(totalBytes))
    } else {
        itemsLabel(items.size)
    }
    val isPermanent = mustDeletePermanently || deletePermanently

    FileOpBottomSheet(
        title = title,
        subtitle = subtitle,
        onDismiss = onDismiss,
        footer = { dismissAndThen ->
            SheetActionBar(
                secondaryLabel = stringResource(android.R.string.cancel),
                onSecondaryClick = { dismissAndThen(onDismiss) },
                primaryLabel = stringResource(
                    if (isPermanent) R.string.fileop_delete_permanently else R.string.action_move_to_trash,
                ),
                onPrimaryClick = { dismissAndThen { onConfirm(isPermanent) } },
                primaryDestructive = isPermanent,
            )
        },
    ) {
        items.forEachIndexed { index, item ->
            val trailing = if (item.isDirectory) {
                val stats = dirStats[item.path]
                if (stats != null) {
                    itemsLabel(stats.files + stats.folders)
                } else {
                    stringResource(R.string.details_kind_folder)
                }
            } else {
                formatSize(item.size)
            }
            SheetRow(
                title = item.name,
                leadingIcon = fileKindIcon(item.kind),
                trailingText = trailing,
                showDivider = index > 0,
            )
        }
        Spacer(Modifier.height(4.dp))
        SheetCheckboxRow(
            label = stringResource(R.string.fileop_delete_permanently),
            checked = isPermanent,
            onCheckedChange = { deletePermanently = it },
            enabled = !mustDeletePermanently,
        )
    }
}

internal fun fileKindIcon(kind: FileKind): ImageVector = when (kind) {
    FileKind.Folder -> Icons.Rounded.Folder
    FileKind.Archive -> Icons.Rounded.FolderZip
    FileKind.Image -> Icons.Rounded.Image
    FileKind.Video -> Icons.Rounded.Videocam
    FileKind.Audio -> Icons.Rounded.MusicNote
    FileKind.Document, FileKind.Code, FileKind.Apk, FileKind.Other -> Icons.Rounded.Description
}
