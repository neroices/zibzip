package dev.neroices.zibzip.ui.editor

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.WrapText
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FormatLineSpacing
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import dev.neroices.zibzip.ui.components.FloatingDropdownMenu
import dev.neroices.zibzip.ui.components.FloatingMenuItem
import dev.neroices.zibzip.ui.components.MascotExpression
import dev.neroices.zibzip.ui.components.PopupDialogContainer
import dev.neroices.zibzip.ui.components.ToolbarIconButton
import dev.neroices.zibzip.ui.components.ZibbyMascot
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neroices.zibzip.R
import dev.neroices.zibzip.domain.formatSize

internal const val LARGE_FILE_EDIT_WARNING_THRESHOLD = 512L * 1024L
internal const val LARGE_FILE_OPEN_WARNING_THRESHOLD = 2L * 1024L * 1024L
internal const val MAX_SUPPORTED_FILE_SIZE = 10L * 1024L * 1024L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TextEditorTopBar(
    fileName: String,
    isDirty: Boolean,
    isMarkdown: Boolean,
    showMarkdownPreview: Boolean,
    isReadOnly: Boolean,
    isReadOnlyLock: Boolean,
    language: SyntaxLanguage,
    textLength: Long,
    totalLines: Int,
    searchOpen: Boolean,
    wordWrap: Boolean,
    showLineNumbers: Boolean,
    isSaving: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    fontSizeSp: Float,
    editorBackgroundColor: Color,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleSearch: () -> Unit,
    onToggleMarkdownPreview: () -> Unit,
    onToggleReadOnlyLock: () -> Unit,
    onSave: () -> Unit,
    onToggleWordWrap: () -> Unit,
    onToggleLineNumbers: () -> Unit,
    onIncreaseFontSize: () -> Unit,
    onDecreaseFontSize: () -> Unit,
    onResetFontSize: () -> Unit,
    onCopyAll: () -> Unit,
    onOpenExternal: () -> Unit,
    onShare: () -> Unit,
    onDiscardChanges: () -> Unit,
) {
    var showMoreMenu by remember { mutableStateOf(false) }

    TopAppBar(
        title = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = fileName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isDirty) {
                        Text(
                            text = "  ●",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 12.sp,
                        )
                    }
                }
                val modeSubtitle = stringResource(
                    when {
                        isReadOnly -> R.string.editor_mode_read_only
                        isReadOnlyLock -> R.string.editor_mode_locked
                        isMarkdown && showMarkdownPreview -> R.string.editor_mode_preview
                        else -> R.string.editor_mode_editing
                    },
                )
                val langName = language.labelRes?.let { stringResource(it) } ?: language.displayName
                Text(
                    text = stringResource(
                        R.string.editor_topbar_subtitle,
                        langName,
                        formatSize(textLength),
                        pluralStringResource(R.plurals.editor_lines, totalLines, totalLines),
                        modeSubtitle,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
        },
        actions = {
            IconButton(onClick = onToggleSearch) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.action_search),
                    tint = if (searchOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }

            if (!isReadOnly && !isReadOnlyLock) {
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = stringResource(R.string.editor_undo),
                        tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                    )
                }

                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = stringResource(R.string.editor_redo),
                        tint = if (canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                    )
                }
            }

            if (isMarkdown) {
                IconButton(onClick = onToggleMarkdownPreview) {
                    Icon(
                        imageVector = if (showMarkdownPreview) Icons.Rounded.Code else Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = stringResource(
                            if (showMarkdownPreview) {
                                R.string.editor_view_markdown_source
                            } else {
                                R.string.editor_view_markdown_preview
                            },
                        ),
                        tint = if (showMarkdownPreview) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            IconButton(onClick = onToggleWordWrap) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.WrapText,
                    contentDescription = stringResource(
                        if (wordWrap) R.string.editor_word_wrap_on else R.string.editor_word_wrap_off,
                    ),
                    tint = if (wordWrap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!isReadOnly) {
                IconButton(
                    onClick = onSave,
                    enabled = !isSaving && isDirty,
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = stringResource(R.string.editor_save),
                            tint = if (isDirty) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                        )
                    }
                }
            }

            Box {
                val cs = MaterialTheme.colorScheme
                ToolbarIconButton(
                    icon = Icons.Rounded.MoreVert,
                    description = stringResource(R.string.editor_more_options),
                    active = showMoreMenu,
                    tint = cs.onSurface,
                    onClick = { showMoreMenu = true },
                )
                FloatingDropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                ) {
                    val dividerMod = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    FloatingMenuItem(
                        text = stringResource(
                            if (showLineNumbers) R.string.editor_hide_line_numbers else R.string.editor_show_line_numbers,
                        ),
                        icon = Icons.Rounded.FormatLineSpacing,
                        checked = showLineNumbers,
                        onClick = {
                            onToggleLineNumbers()
                            showMoreMenu = false
                        },
                    )
                    if (!isReadOnly) {
                        FloatingMenuItem(
                            text = stringResource(
                                if (isReadOnlyLock) R.string.editor_unlock_editing else R.string.editor_lock_read_only,
                            ),
                            icon = if (isReadOnlyLock) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            onClick = {
                                onToggleReadOnlyLock()
                                showMoreMenu = false
                            },
                        )
                    }
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.25f), modifier = dividerMod)
                    FloatingMenuItem(
                        text = stringResource(R.string.editor_zoom_in, fontSizeSp.toInt() + 2),
                        icon = Icons.Rounded.ZoomIn,
                        tabularNumbers = true,
                        onClick = {
                            onIncreaseFontSize()
                            showMoreMenu = false
                        },
                    )
                    FloatingMenuItem(
                        text = stringResource(R.string.editor_zoom_out, fontSizeSp.toInt() - 2),
                        icon = Icons.Rounded.ZoomOut,
                        tabularNumbers = true,
                        onClick = {
                            onDecreaseFontSize()
                            showMoreMenu = false
                        },
                    )
                    FloatingMenuItem(
                        text = stringResource(R.string.editor_reset_zoom),
                        tabularNumbers = true,
                        onClick = {
                            onResetFontSize()
                            showMoreMenu = false
                        },
                    )
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.25f), modifier = dividerMod)
                    FloatingMenuItem(
                        text = stringResource(R.string.editor_copy_all_text),
                        icon = Icons.Rounded.ContentCopy,
                        onClick = {
                            showMoreMenu = false
                            onCopyAll()
                        },
                    )
                    FloatingMenuItem(
                        text = stringResource(R.string.action_open_in_external_app),
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = {
                            showMoreMenu = false
                            onOpenExternal()
                        },
                    )
                    FloatingMenuItem(
                        text = stringResource(R.string.editor_share_file),
                        icon = Icons.Rounded.Share,
                        onClick = {
                            showMoreMenu = false
                            onShare()
                        },
                    )
                    if (isDirty) {
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.25f), modifier = dividerMod)
                        FloatingMenuItem(
                            text = stringResource(R.string.editor_discard_changes),
                            icon = Icons.Rounded.Close,
                            tint = cs.error,
                            textColor = cs.error,
                            onClick = {
                                showMoreMenu = false
                                onDiscardChanges()
                            },
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = editorBackgroundColor,
        ),
        windowInsets = WindowInsets(0),
    )
}

@Composable
internal fun TextEditorSearchBar(
    searchOpen: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchMatchesCount: Int,
    activeMatchIndex: Int,
    searchCaseSensitive: Boolean,
    searchFocusRequester: FocusRequester,
    onToggleCaseSensitive: () -> Unit,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onCloseSearch: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    AnimatedVisibility(
        visible = searchOpen,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Surface(
            color = colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.editor_find_placeholder), fontSize = 14.sp) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 14.sp),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(searchFocusRequester),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    ),
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_clear_search),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                )

                Text(
                    text = if (searchMatchesCount > 0) "${activeMatchIndex + 1}/$searchMatchesCount" else "0",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )

                IconButton(
                    onClick = onToggleCaseSensitive,
                    modifier = Modifier.size(36.dp),
                ) {
                    Text(
                        text = "Aa",
                        fontWeight = if (searchCaseSensitive) FontWeight.Bold else FontWeight.Normal,
                        color = if (searchCaseSensitive) colorScheme.primary else colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                }

                IconButton(
                    onClick = onPrevMatch,
                    enabled = searchMatchesCount > 0,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = stringResource(R.string.editor_previous_match))
                }

                IconButton(
                    onClick = onNextMatch,
                    enabled = searchMatchesCount > 0,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(R.string.editor_next_match))
                }

                IconButton(
                    onClick = onCloseSearch,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close_search))
                }
            }
        }
    }
}

@Composable
internal fun TextEditorStatusBar(
    cursorLine: Int,
    cursorCol: Int,
    selectedChars: Int,
    totalLines: Int,
    wordWrap: Boolean,
    fontSizeSp: Float,
    isReadOnly: Boolean,
    colors: SyntaxColors,
) {
    Surface(
        color = colors.gutterBackground,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val selectionText = if (selectedChars > 0) {
                " " + stringResource(R.string.editor_selected_chars, selectedChars)
            } else {
                ""
            }
            val readOnlyText = if (isReadOnly) " " + stringResource(R.string.editor_read_only_tag) else ""
            val statusText = stringResource(
                R.string.editor_status_bar,
                cursorLine,
                cursorCol,
                selectionText,
                pluralStringResource(R.plurals.editor_lines, totalLines, totalLines),
                readOnlyText,
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = colors.gutterText,
                fontFamily = FontFamily.Monospace,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.editor_font_size_sp, fontSizeSp.toInt()),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.gutterText,
                    fontFamily = FontFamily.Monospace,
                )
                Text(
                    text = stringResource(if (wordWrap) R.string.editor_wrap_on else R.string.editor_wrap_off),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.gutterText,
                )
                Text(
                    text = stringResource(R.string.editor_encoding_utf8),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.gutterText,
                )
            }
        }
    }
}

@Composable
internal fun TextEditorErrorView(
    errorMessage: String,
    onOpenExternal: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ZibbyMascot(
            expression = MascotExpression.Sad,
            modifier = Modifier.size(84.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.editor_unable_to_read),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.error,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onOpenExternal) {
            Text(stringResource(R.string.action_open_in_external_app))
        }
    }
}

@Composable
internal fun TextEditorDialogs(
    showSaveConfirmDialog: Boolean,
    onDismissSaveConfirmDialog: () -> Unit,
    onConfirmSave: () -> Unit,
    showUnsavedDialog: Boolean,
    onDismissUnsavedDialog: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onConfirmSaveAndClose: () -> Unit,
    showLargeFileEditDialog: Boolean,
    onDismissLargeFileDialog: () -> Unit,
    onConfirmLargeFileEdit: () -> Unit,
    onOpenExternalLargeFile: () -> Unit,
    showFileTooLargeDialog: Boolean,
    onDismissFileTooLargeDialog: () -> Unit,
    onOpenExternalFileTooLarge: () -> Unit,
    showLargeFileOpenDialog: Boolean,
    onDismissLargeFileOpenDialog: () -> Unit,
    onConfirmLargeFileOpen: () -> Unit,
    onOpenExternalLargeFileOpen: () -> Unit,
    fileName: String,
    fileSize: Long,
    totalLines: Int,
    fileLength: Long,
) {
    val cs = MaterialTheme.colorScheme

    if (showSaveConfirmDialog) {
        PopupDialogContainer(
            onDismiss = onDismissSaveConfirmDialog,
            icon = Icons.Rounded.Save,
            iconContainerColor = cs.primaryContainer,
            iconContentColor = cs.primary,
            title = stringResource(R.string.editor_save_changes_title),
            confirmLabel = stringResource(R.string.editor_save),
            onConfirm = onConfirmSave,
        ) {
            Text(
                text = stringResource(R.string.editor_save_confirm_message, fileName),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
        }
    }

    if (showUnsavedDialog) {
        PopupDialogContainer(
            onDismiss = onDismissUnsavedDialog,
            icon = Icons.Rounded.Save,
            iconContainerColor = cs.primaryContainer,
            iconContentColor = cs.primary,
            title = stringResource(R.string.editor_save_changes_title),
            confirmLabel = stringResource(R.string.editor_save_and_exit),
            neutralLabel = stringResource(R.string.editor_discard),
            onNeutral = onConfirmDiscard,
            neutralDestructive = true,
            onConfirm = onConfirmSaveAndClose,
        ) {
            Text(
                text = stringResource(R.string.editor_unsaved_message, fileName),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
        }
    }

    if (showLargeFileEditDialog) {
        PopupDialogContainer(
            onDismiss = onDismissLargeFileDialog,
            icon = Icons.Rounded.Warning,
            iconContainerColor = cs.tertiaryContainer,
            iconContentColor = cs.onTertiaryContainer,
            title = stringResource(R.string.editor_large_file_warning_title),
            confirmLabel = stringResource(R.string.editor_edit_anyway),
            neutralLabel = stringResource(R.string.editor_open_external),
            onNeutral = onOpenExternalLargeFile,
            onConfirm = onConfirmLargeFileEdit,
        ) {
            Text(
                text = stringResource(
                    R.string.editor_large_file_warning_message,
                    formatSize(fileLength),
                    pluralStringResource(R.plurals.editor_lines, totalLines, totalLines),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
        }
    }

    if (showFileTooLargeDialog) {
        PopupDialogContainer(
            onDismiss = onDismissFileTooLargeDialog,
            icon = Icons.Rounded.Warning,
            iconContainerColor = cs.errorContainer,
            iconContentColor = cs.error,
            title = stringResource(R.string.editor_file_too_large_title),
            confirmLabel = stringResource(R.string.editor_open_external),
            cancelLabel = stringResource(R.string.action_close),
            onConfirm = onOpenExternalFileTooLarge,
        ) {
            Text(
                text = stringResource(
                    R.string.editor_file_too_large_dialog_message,
                    formatSize(fileSize),
                    formatSize(MAX_SUPPORTED_FILE_SIZE),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
        }
    }

    if (showLargeFileOpenDialog) {
        PopupDialogContainer(
            onDismiss = onDismissLargeFileOpenDialog,
            icon = Icons.Rounded.Description,
            iconContainerColor = cs.tertiaryContainer,
            iconContentColor = cs.onTertiaryContainer,
            title = stringResource(R.string.editor_open_large_file_title),
            confirmLabel = stringResource(R.string.editor_open_anyway),
            neutralLabel = stringResource(R.string.editor_open_external),
            onNeutral = onOpenExternalLargeFileOpen,
            onConfirm = onConfirmLargeFileOpen,
        ) {
            Text(
                text = stringResource(
                    R.string.editor_open_large_file_message,
                    formatSize(fileSize),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
        }
    }
}
