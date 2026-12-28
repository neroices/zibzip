package dev.neroices.zibzip.ui.fileops

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.R
import dev.neroices.zibzip.domain.ConflictPolicy
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.components.FolderPickerDialog
import java.io.File

private enum class ExtractDestinationMode { NewFolder, ThisFolder, AnotherFolder }

@Composable
fun ExtractSheet(
    archiveName: String,
    folderName: String,
    archiveSizeBytes: Long?,
    baseDirPath: String,
    selectionOnly: Boolean = false,
    initialKeepScreenOn: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (destPath: String, conflict: ConflictPolicy, keepScreenOn: Boolean) -> Unit,
) {
    var mode by rememberSaveable(selectionOnly) {
        mutableStateOf(
            if (selectionOnly) ExtractDestinationMode.ThisFolder else ExtractDestinationMode.NewFolder,
        )
    }
    var customPath by rememberSaveable { mutableStateOf(baseDirPath) }
    var conflict by rememberSaveable { mutableStateOf(ConflictPolicy.Ask) }
    var keepScreenOn by rememberSaveable { mutableStateOf(initialKeepScreenOn) }
    var showFolderPicker by rememberSaveable { mutableStateOf(false) }

    val resolvedDestPath = when (mode) {
        ExtractDestinationMode.NewFolder -> File(baseDirPath, folderName).path
        ExtractDestinationMode.ThisFolder -> baseDirPath
        ExtractDestinationMode.AnotherFolder -> customPath
    }

    val title = if (selectionOnly) {
        stringResource(R.string.action_extract_selected)
    } else {
        stringResource(R.string.fileop_extract_named, archiveName)
    }
    val subtitle = when {
        selectionOnly -> archiveName
        archiveSizeBytes != null && archiveSizeBytes > 0L -> formatSize(archiveSizeBytes)
        else -> null
    }

    FileOpBottomSheet(
        title = title,
        subtitle = subtitle,
        onDismiss = onDismiss,
        footer = { dismissAndThen ->
            SheetActionBar(
                secondaryLabel = stringResource(android.R.string.cancel),
                onSecondaryClick = { dismissAndThen(onDismiss) },
                primaryLabel = stringResource(R.string.action_extract),
                onPrimaryClick = { onConfirm(resolvedDestPath, conflict, keepScreenOn) },
                primaryEnabled = resolvedDestPath.isNotBlank(),
            )
        },
    ) {
        SheetSectionLabel(stringResource(R.string.fileop_extract_to))
        SheetRadioRow(
            label = stringResource(R.string.fileop_new_folder_named, folderName),
            selected = mode == ExtractDestinationMode.NewFolder,
            onClick = { mode = ExtractDestinationMode.NewFolder },
            showDivider = false,
        )
        SheetRadioRow(
            label = stringResource(R.string.fileop_this_folder),
            selected = mode == ExtractDestinationMode.ThisFolder,
            onClick = { mode = ExtractDestinationMode.ThisFolder },
        )
        SheetRadioRow(
            label = stringResource(R.string.fileop_another_folder),
            subtitle = if (mode == ExtractDestinationMode.AnotherFolder) customPath else null,
            subtitleTextDirection = TextDirection.Ltr,
            selected = mode == ExtractDestinationMode.AnotherFolder,
            onClick = {
                mode = ExtractDestinationMode.AnotherFolder
                showFolderPicker = true
            },
        )

        SheetSectionLabel(stringResource(R.string.fileop_if_file_exists))
        SheetSegmentedControl(
            options = listOf(
                ConflictPolicy.Ask to stringResource(R.string.fileop_conflict_ask),
                ConflictPolicy.Overwrite to stringResource(R.string.conflict_replace),
                ConflictPolicy.Skip to stringResource(R.string.conflict_skip),
                ConflictPolicy.KeepBoth to stringResource(R.string.fileop_conflict_rename),
            ),
            selected = conflict,
            onSelect = { conflict = it },
        )

        Spacer(Modifier.height(12.dp))
        SheetCheckboxRow(
            label = stringResource(R.string.archive_keep_screen_on),
            checked = keepScreenOn,
            onCheckedChange = { keepScreenOn = it },
        )
    }

    if (showFolderPicker) {
        FolderPickerDialog(
            initialDir = File(customPath),
            onDismiss = { showFolderPicker = false },
            onConfirm = { picked ->
                customPath = picked.path
                mode = ExtractDestinationMode.AnotherFolder
                showFolderPicker = false
            },
        )
    }
}

@Composable
fun ArchivePasswordSheet(
    archiveName: String,
    wrongPassword: Boolean,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (password: String) -> Unit,
) {
    val passwordState = rememberTextFieldState()
    var showPassword by remember { mutableStateOf(false) }

    val password = passwordState.text.toString()
    val submit = {
        if (password.isNotEmpty()) {
            onConfirm(password)
        }
    }

    FileOpBottomSheet(
        title = stringResource(R.string.dialog_password_required),
        subtitle = archiveName,
        onDismiss = onDismiss,
        footer = { dismissAndThen ->
            SheetActionBar(
                secondaryLabel = stringResource(android.R.string.cancel),
                onSecondaryClick = { dismissAndThen(onDismiss) },
                primaryLabel = confirmLabel,
                onPrimaryClick = submit,
                primaryEnabled = password.isNotEmpty(),
            )
        },
    ) {
        SheetPasswordField(
            state = passwordState,
            showPassword = showPassword,
            toggleLabel = stringResource(
                if (showPassword) R.string.fileop_hide else R.string.fileop_show,
            ),
            onToggleVisibility = { showPassword = !showPassword },
            label = stringResource(R.string.dialog_password_label),
            placeholder = stringResource(R.string.fileop_password_enter_hint),
            errorText = if (wrongPassword) stringResource(R.string.dialog_wrong_password) else null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            onKeyboardAction = submit,
        )
    }
}
