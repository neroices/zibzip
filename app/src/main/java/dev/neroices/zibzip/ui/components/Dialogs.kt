package dev.neroices.zibzip.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.FolderStats
import dev.neroices.zibzip.domain.FileItem
import java.text.NumberFormat

@Composable
fun PopupDialogContainer(
    onDismiss: () -> Unit,
    icon: ImageVector,
    iconContainerColor: Color,
    iconContentColor: Color,
    title: String,
    subtitle: String? = null,
    confirmLabel: String,
    cancelLabel: String? = null,
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val cancelText = cancelLabel ?: stringResource(R.string.action_cancel)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            val maxDialogHeight = maxHeight
            Surface(
                modifier = Modifier
                    .widthIn(min = 280.dp, max = 360.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxDialogHeight)
                    .wrapContentHeight(),
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceContainerHigh,
                tonalElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(iconContainerColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconContentColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                    ) {
                        content()
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                    ) {
                        val fontScale = LocalDensity.current.fontScale
                        val longestLabel = maxOf(confirmLabel.length, cancelText.length)
                        val shouldStack = maxWidth < 250.dp ||
                            (longestLabel > 10 && (maxWidth < 300.dp || fontScale > 1.05f)) ||
                            fontScale > 1.25f

                        val confirmColors = ButtonDefaults.buttonColors(
                            containerColor = if (destructive) cs.error else cs.primary,
                            contentColor = if (destructive) cs.onError else cs.onPrimary,
                            disabledContainerColor = cs.surfaceContainerHighest.copy(alpha = 0.5f),
                            disabledContentColor = cs.onSurface.copy(alpha = 0.38f),
                        )

                        if (shouldStack) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Button(
                                    onClick = onConfirm,
                                    enabled = confirmEnabled,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    colors = confirmColors,
                                ) {
                                    Text(
                                        text = confirmLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                }
                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text(
                                        text = cancelText,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = cancelText,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                    )
                                }
                                Button(
                                    onClick = onConfirm,
                                    enabled = confirmEnabled,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                                    colors = confirmColors,
                                ) {
                                    Text(
                                        text = confirmLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Single text field dialog (new folder, new file, rename). */
@Composable
fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    selectStem: Boolean = false,
    subtitle: String? = null,
    icon: ImageVector? = null,
) {
    val cs = MaterialTheme.colorScheme
    var value by remember {
        val stem = if (selectStem) initial.substringBeforeLast('.', initial).length else initial.length
        mutableStateOf(TextFieldValue(initial, TextRange(0, stem)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val resolvedIcon = icon ?: if (selectStem) Icons.Rounded.DriveFileRenameOutline else Icons.AutoMirrored.Rounded.NoteAdd
    val resolvedSubtitle = subtitle ?: stringResource(
        if (selectStem) R.string.dialog_rename_hint else R.string.dialog_new_file_hint,
    )

    PopupDialogContainer(
        onDismiss = onDismiss,
        icon = resolvedIcon,
        iconContainerColor = cs.primaryContainer,
        iconContentColor = cs.primary,
        title = title,
        subtitle = resolvedSubtitle,
        confirmLabel = confirmLabel,
        confirmEnabled = value.text.isNotBlank(),
        onConfirm = { onConfirm(value.text) },
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus),
        )
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    destructive: Boolean = false,
    subtitle: String? = null,
    items: List<FileItem>? = null,
    isTrash: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val icon = when {
        isTrash -> Icons.Rounded.Delete
        destructive -> Icons.Rounded.DeleteForever
        else -> Icons.Rounded.Info
    }
    val iconContainerColor = cs.primaryContainer
    val iconContentColor = cs.primary

    PopupDialogContainer(
        onDismiss = onDismiss,
        icon = icon,
        iconContainerColor = iconContainerColor,
        iconContentColor = iconContentColor,
        title = title,
        subtitle = subtitle,
        confirmLabel = confirmLabel,
        destructive = false,
        onConfirm = onConfirm,
    ) {
        if (!items.isNullOrEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // "Includes" block with file list
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dialog_includes),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        val displayed = items.take(3)
                        for (item in displayed) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (items.size > 3) {
                            val moreCount = items.size - displayed.size
                            val formattedMore = NumberFormat.getIntegerInstance().format(moreCount)
                            Text(
                                text = stringResource(R.string.dialog_more_items, formattedMore),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                ),
                                color = cs.primary,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }

                // "Restore" / "Warning" block
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = if (isTrash) Icons.Rounded.Restore else Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(if (isTrash) R.string.dialog_restore_title else R.string.dialog_warning_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isTrash) stringResource(R.string.dialog_restore_message) else message,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = cs.onSurface,
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 22.sp),
                    color = cs.onSurface,
                )
            }
        }
    }
}

@Composable
fun PasswordDialog(
    archiveName: String,
    wrong: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val passwordState = rememberTextFieldState()

    PopupDialogContainer(
        onDismiss = onDismiss,
        icon = Icons.Rounded.Lock,
        iconContainerColor = cs.primaryContainer,
        iconContentColor = cs.primary,
        title = stringResource(R.string.dialog_password_required),
        subtitle = archiveName,
        confirmLabel = stringResource(R.string.dialog_unlock),
        confirmEnabled = passwordState.text.isNotEmpty(),
        onConfirm = { onConfirm(passwordState.text.toString()) },
    ) {
        OutlinedSecureTextField(
            state = passwordState,
            label = { Text(stringResource(R.string.dialog_password_label)) },
            shape = RoundedCornerShape(16.dp),
            isError = wrong,
            supportingText = if (wrong) ({ Text(stringResource(R.string.dialog_wrong_password)) }) else null,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

@Composable
fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = cs.primaryContainer,
                    selectedLabelColor = cs.onPrimaryContainer,
                ),
            )
        }
    }
}


/**
 * File details view. Delegates to [dev.neroices.zibzip.ui.files.DetailsBottomSheet].
 */
@Composable
fun DetailsDialog(
    items: List<FileItem>,
    folderStats: suspend (String) -> FolderStats,
    onDismiss: () -> Unit,
    calculateSha256: (suspend (String) -> String)? = null,
) {
    dev.neroices.zibzip.ui.files.DetailsBottomSheet(
        items = items,
        folderStats = folderStats,
        onDismiss = onDismiss,
        calculateSha256 = calculateSha256,
    )
}

@Composable
fun CrashReportDialog(
    report: String,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onSaveToFile: () -> Unit,
    onShare: () -> Unit,
    onReportOnGithub: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val preview = remember(report) {
        val crashIndex = report.indexOf("--------- crash")
        if (crashIndex != -1) {
            report.substring(crashIndex).lines().take(12).joinToString("\n")
        } else {
            report.lines().take(12).joinToString("\n")
        }.ifBlank { report.take(500) }
    }

    PopupDialogContainer(
        onDismiss = onDismiss,
        icon = Icons.Rounded.BugReport,
        iconContainerColor = cs.errorContainer,
        iconContentColor = cs.error,
        title = stringResource(R.string.crash_dialog_title),
        subtitle = stringResource(R.string.crash_dialog_subtitle),
        confirmLabel = stringResource(R.string.crash_dialog_copy),
        cancelLabel = stringResource(R.string.action_dismiss),
        onConfirm = onCopy,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.crash_dialog_body),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLowest,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 140.dp),
            ) {
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    ),
                    color = cs.onSurface,
                    modifier = Modifier
                        .padding(10.dp)
                        .verticalScroll(rememberScrollState()),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surfaceContainerHighest,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSaveToFile() },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = null,
                            tint = cs.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.crash_dialog_save_to_file),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surfaceContainerHighest,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onShare() },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = cs.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.action_share),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cs.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onReportOnGithub() },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_github),
                            contentDescription = null,
                            tint = cs.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.crash_dialog_report_github),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
