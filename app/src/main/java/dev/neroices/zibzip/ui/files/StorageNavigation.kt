package dev.neroices.zibzip.ui.files

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.data.TrashStats
import dev.neroices.zibzip.data.normalizeShortcutPath
import dev.neroices.zibzip.domain.StorageVolumeInfo
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.components.mouseDragScroll
import dev.neroices.zibzip.zibzipApp
import java.io.File

private data class DefaultFolderSpec(
    val title: String,
    val folderName: String,
    val icon: ImageVector,
)

private val DefaultShortcutSpecs = listOf(
    DefaultFolderSpec("Download", "Download", Icons.Rounded.Download),
    DefaultFolderSpec("Camera", "DCIM", Icons.Rounded.PhotoCamera),
    DefaultFolderSpec("Pictures", "Pictures", Icons.Rounded.Image),
    DefaultFolderSpec("Documents", "Documents", Icons.Rounded.Description),
    DefaultFolderSpec("Music", "Music", Icons.Rounded.LibraryMusic),
    DefaultFolderSpec("Movies", "Movies", Icons.Rounded.Movie),
)

internal data class QuickAccessShortcut(
    val title: String,
    val path: String,
    val icon: ImageVector,
    val pinned: Boolean = false,
)

internal fun resolveActiveVolumePath(
    currentPath: String?,
    volumes: List<StorageVolumeInfo>,
): String? {
    if (currentPath == null) return null
    val normalized = normalizeShortcutPath(currentPath)
    return volumes
        .filter { vol ->
            val volPath = normalizeShortcutPath(vol.path)
            normalized == volPath || normalized.startsWith("$volPath/")
        }
        .maxByOrNull { it.path.length }
        ?.path
}

internal fun buildQuickShortcuts(
    primaryRootPath: String,
    pinnedPaths: List<String>,
    existingOnly: Boolean = true,
    isDir: (String) -> Boolean = { File(it).isDirectory },
): List<QuickAccessShortcut> {
    val result = ArrayList<QuickAccessShortcut>(pinnedPaths.size + DefaultShortcutSpecs.size)
    val seen = HashSet<String>()

    for (rawPath in pinnedPaths) {
        val path = normalizeShortcutPath(rawPath)
        if (path.isEmpty() || !seen.add(path)) continue
        if (existingOnly && !isDir(path)) continue
        val title = File(path).name.ifEmpty { path }
        result.add(QuickAccessShortcut(title = title, path = path, icon = Icons.Rounded.PushPin, pinned = true))
    }

    for (spec in DefaultShortcutSpecs) {
        val path = normalizeShortcutPath(File(primaryRootPath, spec.folderName).path)
        if (!seen.add(path)) continue
        if (existingOnly && !isDir(path)) continue
        result.add(QuickAccessShortcut(title = spec.title, path = path, icon = spec.icon, pinned = false))
    }

    return result
}

@Composable
fun StorageNavigationContent(
    volumes: List<StorageVolumeInfo>,
    useTrash: Boolean = false,
    currentPath: String? = null,
    pinnedShortcuts: List<String> = emptyList(),
    onOpen: (String) -> Unit,
    onOpenTrash: () -> Unit = {},
    onUnpinShortcut: ((String) -> Unit)? = null,
    includeBottomClearance: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val primary = remember { context.zibzipApp.storage.primaryRoot.path }
    val cs = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val activeVolumePath = remember(currentPath, volumes) {
        resolveActiveVolumePath(currentPath, volumes)
    }
    val shortcuts = remember(primary, pinnedShortcuts) {
        buildQuickShortcuts(primaryRootPath = primary, pinnedPaths = pinnedShortcuts)
    }

    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .mouseDragScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        volumes.forEach { volume ->
            StorageVolumeCard(
                volume = volume,
                isActive = volume.path == activeVolumePath,
                onClick = { onOpen(volume.path) },
            )
        }

        if (useTrash) {
            TrashLocationCard(
                onClick = onOpenTrash,
                containerColor = cs.surfaceContainerHigh,
            )
        }

        if (shortcuts.isNotEmpty()) {
            QuickAccessSection(
                shortcuts = shortcuts,
                hasPinned = pinnedShortcuts.isNotEmpty(),
                onOpen = onOpen,
                onUnpinShortcut = onUnpinShortcut,
                chipContainerColor = cs.surfaceContainerHigh,
            )
        }

        if (includeBottomClearance) {
            Spacer(Modifier.height(LocalFloatingBarClearance.current))
        }
    }
}

@Composable
internal fun TrashLocationCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var trashStats by remember { mutableStateOf<TrashStats?>(null) }
    LaunchedEffect(Unit) {
        trashStats = context.zibzipApp.trash.getTrashStats()
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 12.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = cs.primaryContainer,
                modifier = Modifier.size(if (compact) 36.dp else 40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier
                        .padding(8.dp)
                        .fillMaxSize(),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Trash",
                    style = (
                        if (compact) MaterialTheme.typography.titleSmall
                        else MaterialTheme.typography.titleMedium
                        ).copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                )
                val stats = trashStats
                Text(
                    text = when {
                        stats == null -> "Restore or permanently delete items"
                        stats.count == 0 -> "Empty"
                        else -> {
                            val unit = if (stats.count == 1) "item" else "items"
                            "${countLabel(stats.count, unit)} · ${formatSize(stats.totalBytes)}"
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!compact) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
internal fun QuickAccessSection(
    shortcuts: List<QuickAccessShortcut>,
    hasPinned: Boolean,
    onOpen: (String) -> Unit,
    onUnpinShortcut: ((String) -> Unit)? = null,
    chipContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Quick access",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = cs.primary,
            )
            if (hasPinned && onUnpinShortcut != null) {
                Text(
                    text = "Hold pinned to remove",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            shortcuts.forEach { shortcut ->
                ShortcutChipPill(
                    shortcut = shortcut,
                    containerColor = chipContainerColor,
                    onClick = { onOpen(shortcut.path) },
                    onLongClick = if (shortcut.pinned && onUnpinShortcut != null) {
                        { onUnpinShortcut(shortcut.path) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

private fun countLabel(count: Int, unit: String): String = "$count $unit"

@Composable
internal fun StorageVolumeCard(
    volume: StorageVolumeInfo,
    isActive: Boolean = false,
    compact: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val cs = MaterialTheme.colorScheme
    val used = (volume.totalBytes - volume.freeBytes).coerceAtLeast(0)
    val fraction = if (volume.totalBytes > 0) (used.toFloat() / volume.totalBytes).coerceIn(0f, 1f) else 0f
    val border = if (isActive) {
        BorderStroke(1.5.dp, cs.primary.copy(alpha = 0.7f))
    } else {
        BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.25f))
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = border,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 12.dp else 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(if (compact) 36.dp else 40.dp),
                ) {
                    Icon(
                        imageVector = if (volume.isRemovable) Icons.Rounded.SdCard else Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = cs.onPrimaryContainer,
                        modifier = Modifier
                            .padding(8.dp)
                            .fillMaxSize(),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = volume.label,
                        style = (
                            if (compact) MaterialTheme.typography.titleSmall
                            else MaterialTheme.typography.titleMedium
                            ).copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (compact) {
                            "${formatSize(volume.freeBytes)} free / ${formatSize(volume.totalBytes)}"
                        } else {
                            "${formatSize(volume.freeBytes)} free of ${formatSize(volume.totalBytes)}"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!compact) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (volume.totalBytes > 0) {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .padding(top = if (compact) 8.dp else 12.dp)
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = cs.primary,
                    trackColor = cs.surfaceContainerHighest,
                )
            }
        }
    }
}

@Composable
internal fun ShortcutChipPill(
    shortcut: QuickAccessShortcut,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val borderColor = if (shortcut.pinned) {
        cs.primary.copy(alpha = 0.45f)
    } else {
        cs.outlineVariant.copy(alpha = 0.25f)
    }
    val shape = RoundedCornerShape(12.dp)

    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongClick != null) {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else {
                    null
                },
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = shortcut.icon,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = shortcut.title,
                style = MaterialTheme.typography.labelLarge,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
