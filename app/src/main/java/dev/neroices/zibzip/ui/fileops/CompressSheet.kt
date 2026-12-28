package dev.neroices.zibzip.ui.fileops

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.R
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.components.FloatingDropdownMenu
import dev.neroices.zibzip.ui.components.FloatingMenuItem
import dev.neroices.zibzip.ui.components.FolderPickerDialog
import dev.neroices.zibzip.ui.itemsLabel
import java.io.File

private val PrimaryArchiveFormats = setOf(
    ArchiveFormat.SEVEN_Z,
    ArchiveFormat.ZIP,
    ArchiveFormat.TAR_ZST,
    ArchiveFormat.TAR,
)

@Composable
fun CompressSheet(
    items: List<FileItem>,
    suggestedBaseName: String,
    initialDestPath: String,
    initialFormat: ArchiveFormat = ArchiveFormat.SEVEN_Z,
    initialLevel: Int = 5,
    initialKeepScreenOn: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (
        archiveName: String,
        destDirPath: String,
        format: ArchiveFormat,
        level: Int,
        password: String?,
        hideFileNames: Boolean,
        deleteSources: Boolean,
        keepScreenOn: Boolean,
    ) -> Unit,
) {
    val isEmptyArchive = items.isEmpty()
    val singleFile = items.size == 1 && !items[0].isDirectory
    val formats = remember(singleFile) {
        ArchiveFormat.creatable.filter { singleFile || it.multiFile }
    }
    val resolvedInitialFormat = remember(formats, initialFormat) {
        if (initialFormat in formats) initialFormat else ArchiveFormat.SEVEN_Z
    }
    val initialPresetLevel = remember(initialLevel) {
        when {
            initialLevel <= 0 -> 0
            initialLevel <= 2 -> 1
            initialLevel <= 6 -> 5
            else -> 9
        }
    }

    var format by rememberSaveable { mutableStateOf(resolvedInitialFormat) }
    val nameState = rememberTextFieldState(initialText = suggestedBaseName + format.primarySuffix)
    var destPath by rememberSaveable { mutableStateOf(initialDestPath) }
    var level by rememberSaveable { mutableIntStateOf(initialPresetLevel) }
    val passwordState = rememberTextFieldState()
    var showPassword by remember { mutableStateOf(false) }
    var hideFileNames by rememberSaveable { mutableStateOf(false) }
    var moreExpanded by rememberSaveable { mutableStateOf(false) }
    var keepScreenOn by rememberSaveable { mutableStateOf(initialKeepScreenOn) }
    var deleteSources by rememberSaveable { mutableStateOf(false) }
    var showFolderPicker by rememberSaveable { mutableStateOf(false) }
    var formatMenuExpanded by remember { mutableStateOf(false) }

    val archiveName = nameState.text.toString()
    val password = passwordState.text.toString()
    val supportsPassword = format.passwordOnCreate
    val supportsLevel = format.hasLevel
    val supportsHideFileNames = format == ArchiveFormat.SEVEN_Z
    val canHideFileNames = supportsHideFileNames && password.isNotEmpty()
    val validName = validateArchiveFileName(archiveName, format)

    val title = stringResource(
        if (isEmptyArchive) R.string.archive_create_title else R.string.action_compress,
    )
    val subtitle = when {
        isEmptyArchive -> stringResource(R.string.archive_create_empty_subtitle)
        items.size == 1 && items[0].isDirectory -> stringResource(R.string.fileop_folder_named, items[0].name)
        items.size == 1 -> items[0].name
        else -> {
            val total = items.sumOf { it.size }
            if (total > 0L) "${itemsLabel(items.size)} · ${formatSize(total)}" else itemsLabel(items.size)
        }
    }

    val submit = {
        if (validName && destPath.isNotBlank()) {
            val effectivePassword = if (supportsPassword) password.takeIf { it.isNotEmpty() } else null
            val effectiveLevel = if (supportsLevel) level else 0
            val effectiveHideNames = canHideFileNames && hideFileNames
            onConfirm(
                archiveName.trim(),
                destPath,
                format,
                effectiveLevel,
                effectivePassword,
                effectiveHideNames,
                !isEmptyArchive && deleteSources,
                keepScreenOn,
            )
        }
    }

    FileOpBottomSheet(
        title = title,
        subtitle = subtitle,
        onDismiss = onDismiss,
        footer = { dismissAndThen ->
            SheetActionBar(
                secondaryLabel = stringResource(android.R.string.cancel),
                onSecondaryClick = { dismissAndThen(onDismiss) },
                primaryLabel = stringResource(
                    if (isEmptyArchive) R.string.action_create else R.string.action_compress,
                ),
                onPrimaryClick = submit,
                primaryEnabled = validName && destPath.isNotBlank(),
            )
        },
    ) {
        SheetTextField(
            state = nameState,
            label = stringResource(R.string.archive_name_label),
            errorText = if (archiveName.isNotEmpty() && !validName) {
                stringResource(R.string.dialog_name_invalid)
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            onKeyboardAction = submit,
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(SheetFieldShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { showFolderPicker = true }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.fileop_save_to),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = destPath,
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }

        SheetSectionLabel(stringResource(R.string.archive_format_section))
        ArchiveFormatDropdown(
            selected = format,
            formats = formats,
            expanded = formatMenuExpanded,
            onExpandedChange = { formatMenuExpanded = it },
            onSelect = { next ->
                formatMenuExpanded = false
                if (next != format) {
                    nameState.setTextAndPlaceCursorAtEnd(swapArchiveExtension(archiveName, format, next))
                    format = next
                    if (next != ArchiveFormat.SEVEN_Z) {
                        hideFileNames = false
                    }
                }
            },
        )

        AnimatedVisibility(visible = supportsLevel) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SheetSectionLabel(stringResource(R.string.archive_compression_section))
                SheetSegmentedControl(
                    options = listOf(
                        0 to stringResource(R.string.compression_store),
                        1 to stringResource(R.string.compression_fast),
                        5 to stringResource(R.string.compression_normal),
                        9 to stringResource(R.string.compression_max),
                    ),
                    selected = level,
                    onSelect = { level = it },
                )
            }
        }

        AnimatedVisibility(visible = supportsPassword) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SheetSectionLabel(stringResource(R.string.fileop_password_section))
                SheetPasswordField(
                    state = passwordState,
                    showPassword = showPassword,
                    toggleLabel = stringResource(
                        if (showPassword) R.string.fileop_hide else R.string.fileop_show,
                    ),
                    onToggleVisibility = { showPassword = !showPassword },
                    placeholder = stringResource(R.string.fileop_password_placeholder),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                    ),
                    onKeyboardAction = submit,
                )
            }
        }

        AnimatedVisibility(visible = supportsHideFileNames) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(8.dp))
                SheetCheckboxRow(
                    label = stringResource(R.string.fileop_hide_file_names),
                    checked = canHideFileNames && hideFileNames,
                    onCheckedChange = { hideFileNames = it },
                    enabled = canHideFileNames,
                    showDivider = false,
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(SheetFieldShape)
                .clickable { moreExpanded = !moreExpanded }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.fileop_more_options),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (moreExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        AnimatedVisibility(visible = moreExpanded) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SheetCheckboxRow(
                    label = stringResource(R.string.archive_keep_screen_on),
                    checked = keepScreenOn,
                    onCheckedChange = { keepScreenOn = it },
                )
                if (!isEmptyArchive) {
                    SheetCheckboxRow(
                        label = stringResource(R.string.fileop_delete_sources),
                        checked = deleteSources,
                        onCheckedChange = { deleteSources = it },
                    )
                }
            }
        }
    }

    if (showFolderPicker) {
        FolderPickerDialog(
            initialDir = File(destPath),
            onDismiss = { showFolderPicker = false },
            onConfirm = { picked ->
                destPath = picked.path
                showFolderPicker = false
            },
        )
    }
}

@Composable
private fun ArchiveFormatDropdown(
    selected: ArchiveFormat,
    formats: List<ArchiveFormat>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (ArchiveFormat) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val borderColor by animateColorAsState(
        targetValue = if (expanded) cs.primary else cs.outlineVariant.copy(alpha = 0.55f),
        animationSpec = tween(160),
        label = "formatFieldBorder",
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "formatChevron",
    )
    val (common, other) = remember(formats) {
        val primary = formats.filter { it in PrimaryArchiveFormats }
            .sortedBy {
                when (it) {
                    ArchiveFormat.SEVEN_Z -> 0
                    ArchiveFormat.ZIP -> 1
                    ArchiveFormat.TAR_ZST -> 2
                    ArchiveFormat.TAR -> 3
                    else -> 4
                }
            }
        val secondary = formats.filter { it !in PrimaryArchiveFormats }
        primary to secondary
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(SheetFieldShape)
                .background(cs.surfaceContainerHighest)
                .border(width = if (expanded) 1.5.dp else 1.dp, color = borderColor, shape = SheetFieldShape)
                .clickable { onExpandedChange(!expanded) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = selected.label,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = cs.onSurface,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }

        FloatingDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            offset = DpOffset(x = 0.dp, y = 6.dp),
            modifier = Modifier.widthIn(min = 180.dp, max = 260.dp),
        ) {
            common.forEach { option ->
                FloatingMenuItem(
                    text = option.label,
                    checked = option == selected,
                    onClick = { onSelect(option) },
                )
            }
            if (other.isNotEmpty()) {
                HorizontalDivider(
                    color = cs.outlineVariant.copy(alpha = 0.35f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                other.forEach { option ->
                    FloatingMenuItem(
                        text = option.label,
                        checked = option == selected,
                        onClick = { onSelect(option) },
                    )
                }
            }
        }
    }
}
