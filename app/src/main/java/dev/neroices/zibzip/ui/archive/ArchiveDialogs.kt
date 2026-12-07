package dev.neroices.zibzip.ui.archive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.R
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.ConflictPolicy
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.components.ChipRow
import dev.neroices.zibzip.ui.components.FolderPickerDialog
import dev.neroices.zibzip.ui.components.PopupDialogContainer
import dev.neroices.zibzip.ui.components.SectionLabel
import dev.neroices.zibzip.zibZipApp
import java.io.File

private val CompressionPresetRes = listOf(
    0 to R.string.compression_store,
    3 to R.string.compression_fast,
    5 to R.string.compression_normal,
    9 to R.string.compression_max,
)

internal fun defaultExtractBasePath(initialPath: String?, fallbackRoot: String): String {
    val candidate = initialPath?.trim()?.trimEnd('/')
    if (!candidate.isNullOrEmpty()) return candidate
    return fallbackRoot.trim().trimEnd('/').ifEmpty { "/" }
}

internal fun buildExtractPath(basePath: String, folderName: String, createSubfolder: Boolean): String {
    val cleanBase = basePath.trim().trimEnd('/').ifEmpty { "/" }
    val cleanFolder = folderName.trim().trim('/')
    if (!createSubfolder || cleanFolder.isEmpty()) return cleanBase
    return if (cleanBase == "/") "/$cleanFolder" else "$cleanBase/$cleanFolder"
}

internal fun stripOneExtractSubfolder(currentPath: String, folderName: String): String {
    val cleanBase = currentPath.trim().trimEnd('/').ifEmpty { "/" }
    val cleanFolder = folderName.trim().trim('/')
    if (cleanFolder.isEmpty()) return cleanBase
    val suffix = "/$cleanFolder"
    return when {
        cleanBase == suffix -> "/"
        cleanBase.endsWith(suffix) -> cleanBase.removeSuffix(suffix)
        else -> cleanBase
    }
}

@Composable
fun CompressDialog(
    items: List<FileItem>,
    suggestedName: String,
    initialKeepScreenOn: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (name: String, format: ArchiveFormat, level: Int, password: String?, keepScreenOn: Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isEmptyArchive = items.isEmpty()
    val singleFile = items.size == 1 && !items[0].isDirectory
    val formats = remember(singleFile) { ArchiveFormat.creatable.filter { singleFile || it.multiFile } }
    var name by remember { mutableStateOf(suggestedName) }
    var format by remember { mutableStateOf(formats.first()) }
    var level by remember { mutableIntStateOf(5) }
    val passwordState = rememberTextFieldState()
    var keepScreenOn by remember { mutableStateOf(initialKeepScreenOn) }
    val totalBytes = remember(items) { items.sumOf { it.size } }

    PopupDialogContainer(
        onDismiss = onDismiss,
        icon = Icons.Rounded.Archive,
        iconContainerColor = cs.primaryContainer,
        iconContentColor = cs.primary,
        title = if (isEmptyArchive) {
            stringResource(R.string.archive_create_title)
        } else {
            pluralStringResource(R.plurals.archive_compress_title, items.size, items.size)
        },
        subtitle = if (isEmptyArchive) {
            stringResource(R.string.archive_create_empty_subtitle)
        } else {
            stringResource(R.string.archive_total_size, formatSize(totalBytes))
        },
        confirmLabel = stringResource(if (isEmptyArchive) R.string.action_create else R.string.action_compress),
        confirmEnabled = name.isNotBlank(),
        onConfirm = {
            onConfirm(
                name,
                format,
                level,
                if (format.passwordOnCreate) passwordState.text.toString() else null,
                keepScreenOn,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.archive_name_label)) },
                suffix = { Text(format.primarySuffix) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            SectionLabel(stringResource(R.string.archive_format_section))
            ChipRow(formats.map { it to it.label }, format) { format = it }
            if (format.hasLevel) {
                SectionLabel(stringResource(R.string.archive_compression_section))
                ChipRow(CompressionPresetRes.map { (preset, labelRes) -> preset to stringResource(labelRes) }, level) {
                    level = it
                }
            }
            DialogOptionsSection(
                showPassword = format.passwordOnCreate,
                passwordLabel = stringResource(R.string.archive_password_aes256),
                passwordState = passwordState,
                keepScreenOn = keepScreenOn,
                onKeepScreenOnChange = { keepScreenOn = it },
            )
        }
    }
}

/**
 * Extract options. [selectionOnly] switches the wording for "extract selected entries" in the viewer.
 */
@Composable
fun ExtractDialog(
    archiveName: String,
    folderName: String,
    selectionOnly: Boolean,
    initialPath: String? = null,
    initialKeepScreenOn: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (destPath: String, conflict: ConflictPolicy, password: String?, keepScreenOn: Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val fallbackRoot = remember { context.zibZipApp.storage.primaryRoot.path }
    val cleanFolder = remember(folderName) { folderName.trim().trim('/') }
    var createSubfolder by remember { mutableStateOf(!selectionOnly) }
    var subfolderAppended by remember { mutableStateOf(!selectionOnly && cleanFolder.isNotEmpty()) }
    var extractPath by remember {
        mutableStateOf(
            buildExtractPath(
                basePath = defaultExtractBasePath(initialPath, fallbackRoot),
                folderName = cleanFolder,
                createSubfolder = !selectionOnly,
            ),
        )
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var conflict by remember { mutableStateOf(ConflictPolicy.KeepBoth) }
    val passwordState = rememberTextFieldState()
    var keepScreenOn by remember { mutableStateOf(initialKeepScreenOn) }

    if (showFolderPicker) {
        val current = File(extractPath.trim())
        val pickerInitial = if (subfolderAppended && current.name == cleanFolder && current.parentFile != null) {
            current.parentFile
        } else {
            current
        }
        FolderPickerDialog(
            initialDir = pickerInitial,
            onDismiss = { showFolderPicker = false },
            onConfirm = { selectedDir ->
                extractPath = buildExtractPath(
                    basePath = selectedDir.absolutePath,
                    folderName = cleanFolder,
                    createSubfolder = createSubfolder,
                )
                subfolderAppended = createSubfolder && cleanFolder.isNotEmpty()
                showFolderPicker = false
            },
        )
    } else {
        PopupDialogContainer(
            onDismiss = onDismiss,
            icon = Icons.Rounded.Unarchive,
            iconContainerColor = cs.primaryContainer,
            iconContentColor = cs.primary,
            title = stringResource(if (selectionOnly) R.string.action_extract_selected else R.string.archive_extract_title),
            subtitle = archiveName,
            confirmLabel = stringResource(R.string.action_extract),
            confirmEnabled = extractPath.isNotBlank(),
            onConfirm = {
                onConfirm(
                    extractPath.trim(),
                    conflict,
                    passwordState.text.toString().ifEmpty { null },
                    keepScreenOn,
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = extractPath,
                    onValueChange = {
                        extractPath = it
                        subfolderAppended = false
                    },
                    singleLine = true,
                    label = { Text(stringResource(R.string.archive_extract_path_label)) },
                    trailingIcon = {
                        IconButton(onClick = { showFolderPicker = true }) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = stringResource(R.string.archive_browse_folder),
                                tint = cs.primary,
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!selectionOnly) {
                    val toggleSubfolder = { next: Boolean ->
                        createSubfolder = next
                        if (next) {
                            if (!subfolderAppended) {
                                extractPath = buildExtractPath(extractPath, cleanFolder, true)
                                subfolderAppended = cleanFolder.isNotEmpty()
                            }
                        } else if (subfolderAppended) {
                            extractPath = stripOneExtractSubfolder(extractPath, cleanFolder)
                            subfolderAppended = false
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { toggleSubfolder(!createSubfolder) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = createSubfolder,
                            onCheckedChange = toggleSubfolder,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.archive_extract_subfolder, folderName),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface,
                        )
                    }
                }

                SectionLabel(stringResource(R.string.archive_if_file_exists))
                ChipRow(
                    listOf(
                        ConflictPolicy.KeepBoth to stringResource(R.string.conflict_keep_both),
                        ConflictPolicy.Overwrite to stringResource(R.string.conflict_replace),
                        ConflictPolicy.Skip to stringResource(R.string.conflict_skip),
                    ),
                    conflict,
                ) { conflict = it }

                DialogOptionsSection(
                    showPassword = true,
                    passwordLabel = stringResource(R.string.archive_password_if_protected),
                    passwordState = passwordState,
                    keepScreenOn = keepScreenOn,
                    onKeepScreenOnChange = { keepScreenOn = it },
                )
            }
        }
    }
}

@Composable
private fun DialogOptionsSection(
    showPassword: Boolean,
    passwordLabel: String,
    passwordState: TextFieldState,
    keepScreenOn: Boolean,
    onKeepScreenOnChange: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { expanded = !expanded }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.archive_options_section),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = cs.onSurfaceVariant,
        )
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = cs.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }

    AnimatedVisibility(visible = expanded) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (showPassword) {
                OutlinedSecureTextField(
                    state = passwordState,
                    label = { Text(passwordLabel) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onKeepScreenOnChange(!keepScreenOn) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = keepScreenOn,
                    onCheckedChange = onKeepScreenOnChange,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.archive_keep_screen_on),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurface,
                )
            }
        }
    }
}
