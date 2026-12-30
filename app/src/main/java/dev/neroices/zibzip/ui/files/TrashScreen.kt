package dev.neroices.zibzip.ui.files

import android.text.BidiFormatter
import android.text.TextDirectionHeuristics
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.TrashedItem
import dev.neroices.zibzip.domain.FileTypes
import dev.neroices.zibzip.domain.formatSize
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.neroices.zibzip.ui.components.ConfirmDialog
import dev.neroices.zibzip.ui.components.EmptyState
import dev.neroices.zibzip.ui.components.TopBarBlurSurface
import dev.neroices.zibzip.ui.components.TopBarOperationsButton
import dev.neroices.zibzip.ui.components.formatDate
import dev.neroices.zibzip.ui.components.kindVisual
import dev.neroices.zibzip.ui.components.mouseDragScroll
import dev.neroices.zibzip.ui.itemsLabel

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
        stringResource(R.string.trash_subtitle_empty)
    } else {
        "${itemsLabel(trashItems.size)} · ${formatSize(totalBytes)}"
    }

    val trashHaze = rememberHazeState()
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeightDp = with(LocalDensity.current) { topBarHeightPx.toDp() }

    Box(modifier = modifier.fillMaxSize()) {
        if (trashItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topBarHeightDp),
            ) {
                EmptyState(
                    icon = Icons.Rounded.DeleteOutline,
                    title = stringResource(R.string.trash_is_empty),
                    message = stringResource(R.string.trash_empty_description),
                )
            }
        } else {
            val trashListState = rememberLazyListState()
            LazyColumn(
                state = trashListState,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(trashHaze)
                    .mouseDragScroll(trashListState),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = topBarHeightDp + 12.dp,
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
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }

        TopBarBlurSurface(
            hazeState = trashHaze,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .onSizeChanged { topBarHeightPx = it.height },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = cs.primary,
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.nav_trash),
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
                TopBarOperationsButton()
                if (trashItems.isNotEmpty()) {
                    TextButton(
                        onClick = { vm.restoreAllFromTrash() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 44.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_restore_all),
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
                            text = stringResource(R.string.action_empty),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        }
    }

    if (showEmptyConfirm) {
        val sizeLabel = if (totalBytes > 0L) " (${formatSize(totalBytes)})" else ""
        ConfirmDialog(
            title = stringResource(R.string.trash_empty_confirm_title),
            message = stringResource(R.string.trash_empty_confirm_message, itemsLabel(trashItems.size), sizeLabel),
            confirmLabel = stringResource(R.string.action_empty),
            onDismiss = { showEmptyConfirm = false },
            onConfirm = {
                showEmptyConfirm = false
                vm.emptyTrash()
            },
            destructive = true,
            isTrash = true,
        )
    }

    itemToDeletePermanently?.let { item ->
        val sizeLabel = if (item.size > 0L) " (${formatSize(item.size)})" else ""
        ConfirmDialog(
            title = stringResource(R.string.trash_delete_permanently_title),
            message = stringResource(R.string.trash_delete_permanently_message, item.originalName, sizeLabel),
            confirmLabel = stringResource(R.string.action_delete),
            onDismiss = { itemToDeletePermanently = null },
            onConfirm = {
                itemToDeletePermanently = null
                vm.deletePermanentlyFromTrash(item)
            },
            destructive = true,
        )
    }
}

@Composable
private fun TrashedItemCard(
    item: TrashedItem,
    onRestore: () -> Unit,
    onDeletePermanently: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val kind = FileTypes.kindOf(item.originalName, item.isDirectory)
    val visual = kindVisual(kind)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth(),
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
                    val ltrParent = BidiFormatter.getInstance().unicodeWrap(
                        originalParent,
                        TextDirectionHeuristics.LTR,
                    )
                    Text(
                        text = stringResource(R.string.trash_from_parent, ltrParent),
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
                        contentDescription = stringResource(R.string.action_restore),
                        tint = cs.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onDeletePermanently) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = stringResource(R.string.action_delete_permanently),
                        tint = cs.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
