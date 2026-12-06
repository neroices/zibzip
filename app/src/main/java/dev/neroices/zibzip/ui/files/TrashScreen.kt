package dev.neroices.zibzip.ui.files

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.data.TrashedItem
import dev.neroices.zibzip.domain.FileTypes
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.domain.itemsLabel
import dev.neroices.zibzip.ui.components.ConfirmDialog
import dev.neroices.zibzip.ui.components.EmptyState
import dev.neroices.zibzip.ui.components.formatDate
import dev.neroices.zibzip.ui.components.kindVisual
import dev.neroices.zibzip.ui.components.mouseDragScroll

@Composable
fun TrashScreen(
    vm: FilesViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val trashItems by vm.trashItems.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme

    var showEmptyConfirm by remember { mutableStateOf(false) }
    var itemToDeletePermanently by remember { mutableStateOf<TrashedItem?>(null) }

    LaunchedEffect(Unit) {
        vm.refreshTrash()
    }

    val totalBytes = remember(trashItems) { trashItems.sumOf { it.size } }
    val subtitle = if (trashItems.isEmpty()) {
        "Empty"
    } else {
        "${itemsLabel(trashItems.size)} · ${formatSize(totalBytes)}"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = cs.primary,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp),
            ) {
                Text(
                    text = "Trash",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trashItems.isNotEmpty()) {
                TextButton(
                    onClick = { vm.restoreAllFromTrash() },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Text(
                        text = "Restore all",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
                TextButton(
                    onClick = { showEmptyConfirm = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = cs.error),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Text(
                        text = "Empty",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }

        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.25f))

        if (trashItems.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.DeleteOutline,
                title = "Trash is empty",
                message = "Deleted files and folders appear here when Trash is enabled in Settings",
            )
        } else {
            val trashListState = rememberLazyListState()
            LazyColumn(
                state = trashListState,
                modifier = Modifier
                    .fillMaxSize()
                    .mouseDragScroll(trashListState),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = LocalFloatingBarClearance.current,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = trashItems,
                    key = { it.id },
                ) { item ->
                    TrashedItemCard(
                        item = item,
                        onRestore = { vm.restoreFromTrash(item) },
                        onDeletePermanently = { itemToDeletePermanently = item },
                    )
                }
            }
        }
    }

    if (showEmptyConfirm) {
        val sizeLabel = if (totalBytes > 0L) " (${formatSize(totalBytes)})" else ""
        ConfirmDialog(
            title = "Empty Trash?",
            message = "All ${itemsLabel(trashItems.size)}$sizeLabel in Trash will be permanently deleted." +
                "\n\nThis cannot be undone.",
            confirmLabel = "Empty",
            onDismiss = { showEmptyConfirm = false },
            onConfirm = {
                showEmptyConfirm = false
                vm.emptyTrash()
            },
            isTrash = true,
        )
    }

    itemToDeletePermanently?.let { item ->
        val sizeLabel = if (item.size > 0L) " (${formatSize(item.size)})" else ""
        ConfirmDialog(
            title = "Delete permanently?",
            message = "\"${item.originalName}\"$sizeLabel will be permanently deleted.\n\nThis cannot be undone.",
            confirmLabel = "Delete",
            onDismiss = { itemToDeletePermanently = null },
            onConfirm = {
                itemToDeletePermanently = null
                vm.deletePermanentlyFromTrash(item)
            },
        )
    }
}

@Composable
private fun TrashedItemCard(
    item: TrashedItem,
    onRestore: () -> Unit,
    onDeletePermanently: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val kind = FileTypes.kindOf(item.originalName, item.isDirectory)
    val visual = kindVisual(kind)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(visual.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    tint = visual.content,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.originalName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${formatDate(item.deletedAt)} · ${formatSize(item.size)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
                val originalParent = item.originalPath.substringBeforeLast('/', "")
                if (originalParent.isNotEmpty()) {
                    Text(
                        text = "From: $originalParent",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRestore) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = "Restore",
                        tint = cs.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onDeletePermanently) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = "Delete permanently",
                        tint = cs.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
