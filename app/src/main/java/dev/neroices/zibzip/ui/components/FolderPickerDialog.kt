package dev.neroices.zibzip.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.R
import dev.neroices.zibzip.domain.ProtectedStoragePaths
import dev.neroices.zibzip.domain.StorageVolumeInfo
import dev.neroices.zibzip.ui.userMessage
import dev.neroices.zibzip.zibZipApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val PickerSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val PickerButtonShape = RoundedCornerShape(12.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderPickerDialog(
    initialDir: File? = null,
    onDismiss: () -> Unit,
    onConfirm: (File) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    var hiding by remember { mutableStateOf(false) }

    val dismissAndThen: (() -> Unit) -> Unit = { onComplete ->
        if (!hiding) {
            hiding = true
            scope.launch {
                sheetState.hide()
            }.invokeOnCompletion {
                onComplete()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 440.dp,
        shape = PickerSheetShape,
        containerColor = cs.surfaceContainerLow,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                width = 32.dp,
                height = 4.dp,
                color = cs.outlineVariant.copy(alpha = 0.7f),
            )
        },
    ) {
        FolderPickerBody(
            initialDir = initialDir,
            onDismiss = { dismissAndThen(onDismiss) },
            onConfirm = { picked -> dismissAndThen { onConfirm(picked) } },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .navigationBarsPadding(),
        )
    }
}

@Composable
private fun FolderPickerBody(
    initialDir: File?,
    onDismiss: () -> Unit,
    onConfirm: (File) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val storage = remember { context.zibZipApp.storage }
    val primaryRoot = remember { storage.primaryRoot }
    val cs = MaterialTheme.colorScheme

    var volumes by remember { mutableStateOf<List<StorageVolumeInfo>>(emptyList()) }
    LaunchedEffect(Unit) {
        volumes = withContext(Dispatchers.IO) {
            storage.volumes(withStats = false)
        }
    }

    var currentDir by remember {
        mutableStateOf(
            initialDir?.takeIf {
                ProtectedStoragePaths.isRestrictedAndroidPath(it.path) || (it.exists() && it.isDirectory)
            } ?: primaryRoot,
        )
    }

    var subfolders by remember { mutableStateOf<List<File>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var showNewFolderDialog by remember { mutableStateOf(false) }

    LaunchedEffect(currentDir, reloadKey) {
        loading = true
        subfolders = try {
            context.zibZipApp.lister.list(currentDir, showHidden = false)
                .filter { it.isDirectory }
                .map { File(it.path) }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            emptyList()
        }
        loading = false
    }

    val activeVolume = remember(currentDir, volumes, primaryRoot) {
        volumes.filter { currentDir.path == it.path || currentDir.path.startsWith(it.path + "/") }
            .maxByOrNull { it.path.length }
    }
    val rootPath = activeVolume?.path ?: primaryRoot.path
    val defaultRootLabel = stringResource(R.string.storage_internal)
    val rootLabel = activeVolume?.label ?: defaultRootLabel
    val segments = remember(currentDir, rootPath) {
        currentDir.path.removePrefix(rootPath).split('/').filter { it.isNotEmpty() }
    }
    val canNavigateUp = segments.isNotEmpty() && currentDir.parentFile != null

    BackHandler(enabled = canNavigateUp) {
        currentDir.parentFile?.let { currentDir = it }
    }

    val confirmLabel = if (segments.isEmpty()) {
        stringResource(R.string.folder_picker_select)
    } else {
        stringResource(R.string.folder_picker_select_named, currentDir.name)
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.folder_picker_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showNewFolderDialog = true }) {
                Icon(
                    imageVector = Icons.Rounded.CreateNewFolder,
                    contentDescription = stringResource(R.string.action_new_folder),
                    tint = cs.primary,
                )
            }
        }

        if (volumes.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                volumes.forEach { volume ->
                    val selected = activeVolume?.path == volume.path
                    val bg by animateColorAsState(
                        if (selected) cs.primaryContainer else cs.surfaceContainerHigh,
                        tween(160),
                        label = "pickerVolBg",
                    )
                    val fg by animateColorAsState(
                        if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        tween(160),
                        label = "pickerVolFg",
                    )
                    Surface(
                        onClick = { currentDir = File(volume.path) },
                        shape = RoundedCornerShape(10.dp),
                        color = bg,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (volume.isRemovable) Icons.Rounded.SdCard else Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = volume.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        PickerBreadcrumbs(
            rootPath = rootPath,
            rootLabel = rootLabel,
            segments = segments,
            onNavigate = { target -> currentDir = File(target) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 8.dp),
        )

        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

        val listMode = when {
            loading -> 0
            subfolders.isEmpty() -> 1
            else -> 2
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 400.dp),
        ) {
            AnimatedContent(
                targetState = listMode,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                label = "folderPickerListMode",
            ) { mode ->
                when (mode) {
                    0 -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                            color = cs.primary,
                        )
                    }

                    1 -> Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = stringResource(R.string.folder_picker_no_subfolders),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        FilledTonalButton(
                            onClick = { showNewFolderDialog = true },
                            shape = PickerButtonShape,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier.heightIn(min = 44.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CreateNewFolder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_new_folder))
                        }
                    }

                    else -> {
                        val listState = rememberLazyListState()
                        LaunchedEffect(currentDir) {
                            listState.scrollToItem(0)
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .mouseDragScroll(listState),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        ) {
                            itemsIndexed(
                                items = subfolders,
                                key = { _, folder -> folder.absolutePath },
                            ) { index, folder ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    if (index > 0) {
                                        HorizontalDivider(
                                            color = cs.outlineVariant.copy(alpha = 0.45f),
                                            modifier = Modifier.padding(start = 56.dp, end = 8.dp),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { currentDir = folder }
                                            .heightIn(min = 52.dp)
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(cs.primaryContainer.copy(alpha = 0.4f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Folder,
                                                contentDescription = null,
                                                tint = cs.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = folder.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = cs.onSurfaceVariant.copy(alpha = 0.55f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = PickerButtonShape,
                border = BorderStroke(1.dp, cs.outlineVariant),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(android.R.string.cancel),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = { onConfirm(currentDir) },
                shape = PickerButtonShape,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1.35f)
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (showNewFolderDialog) {
        PickerNewFolderDialog(
            currentDir = currentDir,
            onDismiss = { showNewFolderDialog = false },
            onCreated = { newDir ->
                currentDir = newDir
                reloadKey++
                showNewFolderDialog = false
            },
        )
    }
}

@Composable
private fun PickerBreadcrumbs(
    rootPath: String,
    rootLabel: String,
    segments: List<String>,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    LaunchedEffect(rootPath, segments) {
        scroll.animateScrollTo(scroll.maxValue)
    }
    Row(
        modifier = modifier.horizontalScroll(scroll),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = rootLabel,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (segments.isEmpty()) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (segments.isEmpty()) cs.onSurface else cs.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onNavigate(rootPath) }
                .padding(horizontal = 6.dp, vertical = 6.dp),
        )
        var acc = rootPath
        segments.forEachIndexed { index, segment ->
            acc = "$acc/$segment"
            val target = acc
            val isLast = index == segments.lastIndex
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = cs.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = segment,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = if (isLast) cs.onSurface else cs.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onNavigate(target) }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun PickerNewFolderDialog(
    currentDir: File,
    onDismiss: () -> Unit,
    onCreated: (File) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    NameDialog(
        title = stringResource(R.string.action_new_folder),
        initial = "",
        confirmLabel = stringResource(R.string.action_create),
        onDismiss = onDismiss,
        subtitle = stringResource(R.string.dialog_new_folder_hint),
        icon = Icons.Rounded.CreateNewFolder,
        onConfirm = { name ->
            val clean = name.trim()
            if (clean.isNotEmpty()) {
                scope.launch {
                    try {
                        val newDir = withContext(Dispatchers.IO) {
                            context.zibZipApp.fileOps.createFolder(currentDir, clean)
                        }
                        onCreated(newDir)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        context.zibZipApp.toast(t.userMessage(resources))
                        onDismiss()
                    }
                }
            } else {
                onDismiss()
            }
        },
    )
}
