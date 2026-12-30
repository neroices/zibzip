package dev.neroices.zibzip.ui.files

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.TrashStats
import dev.neroices.zibzip.data.normalizeShortcutPath
import dev.neroices.zibzip.domain.FileKind
import dev.neroices.zibzip.domain.StorageVolumeInfo
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.components.FolderTileIcon
import dev.neroices.zibzip.ui.components.kindVisual
import dev.neroices.zibzip.ui.components.mouseDragScroll
import dev.neroices.zibzip.ui.components.rememberThumbnail
import dev.neroices.zibzip.ui.components.specialFolderBadgeIcon
import dev.neroices.zibzip.ui.itemsLabel
import dev.neroices.zibzip.zibZipApp
import java.io.File

private data class DefaultFolderSpec(
    val title: String,
    @param:StringRes @get:StringRes val titleRes: Int,
    val folderName: String,
    val icon: ImageVector,
)

private val DefaultShortcutSpecs = listOf(
    DefaultFolderSpec("Download", R.string.shortcut_download, "Download", Icons.Rounded.Download),
    DefaultFolderSpec("Camera", R.string.shortcut_camera, "DCIM", Icons.Rounded.PhotoCamera),
    DefaultFolderSpec("Documents", R.string.shortcut_documents, "Documents", Icons.Rounded.Description),
)

internal data class QuickAccessShortcut(
    val title: String,
    val path: String,
    val icon: ImageVector,
    val pinned: Boolean = false,
    @param:StringRes @get:StringRes val titleRes: Int? = null,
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

internal fun isPinnableShortcutPath(
    path: String?,
    volumes: List<StorageVolumeInfo>,
    primaryRootPath: String? = null,
): Boolean {
    if (path.isNullOrBlank()) return false
    val normalized = normalizeShortcutPath(path)
    if (normalized.isEmpty() || normalized == "/") return false
    if (primaryRootPath != null && normalized == normalizeShortcutPath(primaryRootPath)) return false
    return volumes.none { normalizeShortcutPath(it.path) == normalized }
}

internal fun buildQuickShortcuts(
    primaryRootPath: String,
    pinnedPaths: List<String>,
    volumeRootPaths: Collection<String> = emptyList(),
    existingOnly: Boolean = true,
    isDir: (String) -> Boolean = { File(it).isDirectory },
): List<QuickAccessShortcut> {
    val result = ArrayList<QuickAccessShortcut>(pinnedPaths.size + DefaultShortcutSpecs.size)
    val excludedRoots = HashSet<String>(volumeRootPaths.size + 2).apply {
        add("/")
        val normalizedPrimary = normalizeShortcutPath(primaryRootPath)
        if (normalizedPrimary.isNotEmpty()) add(normalizedPrimary)
        for (raw in volumeRootPaths) {
            val normalized = normalizeShortcutPath(raw)
            if (normalized.isNotEmpty()) add(normalized)
        }
    }
    val seen = HashSet<String>()

    for (rawPath in pinnedPaths) {
        val path = normalizeShortcutPath(rawPath)
        if (path.isEmpty() || path in excludedRoots || !seen.add(path)) continue
        if (existingOnly && !isDir(path)) continue
        val title = File(path).name.ifEmpty { path }
        result.add(QuickAccessShortcut(title = title, path = path, icon = Icons.Rounded.Folder, pinned = true))
    }

    for (spec in DefaultShortcutSpecs) {
        val path = normalizeShortcutPath(File(primaryRootPath, spec.folderName).path)
        if (!seen.add(path)) continue
        if (existingOnly && !isDir(path)) continue
        result.add(
            QuickAccessShortcut(
                title = spec.title,
                path = path,
                icon = spec.icon,
                pinned = false,
                titleRes = spec.titleRes,
            ),
        )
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
    val primary = remember { context.zibZipApp.storage.primaryRoot.path }
    val cs = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val activeVolumePath = remember(currentPath, volumes) {
        resolveActiveVolumePath(currentPath, volumes)
    }
    val shortcuts = remember(primary, pinnedShortcuts, volumes) {
        buildQuickShortcuts(
            primaryRootPath = primary,
            pinnedPaths = pinnedShortcuts,
            volumeRootPaths = volumes.map { it.path },
        )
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
                totalBytes = volumes.firstOrNull()?.totalBytes ?: 0L,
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
    totalBytes: Long = 0L,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var trashStats by remember { mutableStateOf<TrashStats?>(null) }
    LaunchedEffect(Unit) {
        trashStats = context.zibZipApp.trash.getTrashStats()
    }
    val usedBytes = trashStats?.totalBytes ?: 0L
    val fraction = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 12.dp else 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        text = stringResource(R.string.nav_trash),
                        style = (
                            if (compact) MaterialTheme.typography.titleSmall
                            else MaterialTheme.typography.titleMedium
                            ).copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurface,
                    )
                    val stats = trashStats
                    Text(
                        text = when {
                            stats == null -> stringResource(R.string.trash_card_hint)
                            stats.count == 0 -> stringResource(R.string.trash_subtitle_empty)
                            else -> "${itemsLabel(stats.count)} · ${formatSize(stats.totalBytes)}"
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
            if (totalBytes > 0L) {
                StorageUsageBar(fraction = fraction, compact = compact)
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
    var editing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(hasPinned) {
        if (!hasPinned) editing = false
    }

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
                text = stringResource(R.string.quick_access_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = cs.primary,
            )
            if (hasPinned && onUnpinShortcut != null) {
                TextButton(
                    onClick = { editing = !editing },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Text(
                        text = stringResource(if (editing) R.string.action_done else R.string.action_edit),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.primary,
                    )
                }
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
                    onRemove = if (editing && shortcut.pinned && onUnpinShortcut != null) {
                        { onUnpinShortcut(shortcut.path) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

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
                        text = stringResource(
                            if (compact) R.string.storage_free_compact else R.string.storage_free_of,
                            formatSize(volume.freeBytes),
                            formatSize(volume.totalBytes),
                        ),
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
                StorageUsageBar(fraction = fraction, compact = compact)
            }
        }
    }
}

@Composable
private fun StorageUsageBar(fraction: Float, compact: Boolean) {
    val cs = MaterialTheme.colorScheme
    LinearProgressIndicator(
        progress = { fraction },
        modifier = Modifier
            .padding(top = if (compact) 8.dp else 12.dp)
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(4.dp)),
        color = cs.primary,
        trackColor = cs.surfaceContainerHighest,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@Composable
internal fun QuickAccessFolderIcon(
    shortcut: QuickAccessShortcut,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier,
) {
    val visual = kindVisual(FileKind.Folder)
    val appIcon by rememberThumbnail(shortcut.path, FileKind.Folder, 0L)
    val badge = remember(shortcut.title, shortcut.path) {
        specialFolderBadgeIcon(shortcut.title, shortcut.path)
    }
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        if (shortcut.pinned || appIcon != null) {
            FolderTileIcon(
                visual = visual,
                badgeIcon = badge,
                appIcon = appIcon,
                folderSize = size,
                badgeSize = (size * 0.44f).coerceAtLeast(9.dp),
                appBadgeSize = (size * 0.52f).coerceAtLeast(11.dp),
            )
        } else {
            Icon(
                imageVector = shortcut.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.85f),
            )
        }
    }
}

@Composable
internal fun ShortcutChipPill(
    shortcut: QuickAccessShortcut,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val cs = MaterialTheme.colorScheme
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
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(
                start = 12.dp,
                end = if (onRemove != null) 6.dp else 12.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val label = shortcut.titleRes?.let { stringResource(it) } ?: shortcut.title
            QuickAccessFolderIcon(shortcut = shortcut, size = 22.dp)
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onRemove != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.shortcut_remove_cd, label),
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
