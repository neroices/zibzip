package dev.neroices.zibzip.ui.fileops

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.ConflictChoice
import dev.neroices.zibzip.data.ConflictPrompt
import dev.neroices.zibzip.data.ConflictResolution
import dev.neroices.zibzip.domain.formatSize

@Composable
fun ConflictSheet(
    prompt: ConflictPrompt,
    onResolve: (ConflictResolution) -> Unit,
) {
    var applyToAll by rememberSaveable(prompt.taskId) { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val existingDate = rememberFormattedDate(prompt.existingModified)
    val incomingDate = rememberFormattedDate(prompt.incomingModified)

    FileOpBottomSheet(
        title = stringResource(R.string.fileop_conflict_title, prompt.fileName),
        subtitle = stringResource(R.string.fileop_conflict_subtitle),
        dismissible = false,
        onDismiss = { onResolve(ConflictResolution(ConflictChoice.Cancel, applyToAll = false)) },
        footer = { dismissAndThen ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { dismissAndThen { onResolve(ConflictResolution(ConflictChoice.Replace, applyToAll)) } },
                        shape = SheetButtonShape,
                        border = BorderStroke(1.dp, cs.error.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.conflict_replace),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = { dismissAndThen { onResolve(ConflictResolution(ConflictChoice.KeepBoth, applyToAll)) } },
                        shape = SheetButtonShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.conflict_keep_both),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = { dismissAndThen { onResolve(ConflictResolution(ConflictChoice.Cancel, applyToAll = false)) } },
                        shape = SheetButtonShape,
                        colors = ButtonDefaults.textButtonColors(contentColor = cs.onSurface),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(android.R.string.cancel),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(
                        onClick = { dismissAndThen { onResolve(ConflictResolution(ConflictChoice.Skip, applyToAll)) } },
                        shape = SheetButtonShape,
                        colors = ButtonDefaults.textButtonColors(contentColor = cs.onSurface),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.fileop_conflict_skip_file),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
    ) {
        SheetRow(
            title = stringResource(R.string.fileop_conflict_existing),
            subtitle = existingDate.takeIf { it.isNotEmpty() },
            leadingIcon = Icons.Rounded.Description,
            trailingText = formatSize(prompt.existingSize),
            showDivider = false,
        )
        SheetRow(
            title = stringResource(R.string.fileop_conflict_new),
            subtitle = incomingDate.takeIf { it.isNotEmpty() },
            leadingIcon = Icons.AutoMirrored.Rounded.NoteAdd,
            trailingText = formatSize(prompt.incomingSize),
        )
        SheetCheckboxRow(
            label = stringResource(R.string.fileop_conflict_apply_all),
            checked = applyToAll,
            onCheckedChange = { applyToAll = it },
        )
    }
}
