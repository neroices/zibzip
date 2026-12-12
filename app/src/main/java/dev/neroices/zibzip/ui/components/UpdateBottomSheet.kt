package dev.neroices.zibzip.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.BuildConfig
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.UpdateRelease
import dev.neroices.zibzip.data.UpdateState
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.editor.MarkdownViewer
import dev.neroices.zibzip.ui.editor.createSyntaxColors
import dev.neroices.zibzip.zibZipApp

internal fun formatVersionLabel(version: String): String {
    val clean = version.trim().removePrefix("v").removePrefix("V")
    return if (clean.isEmpty()) version.trim() else "v$clean"
}

internal fun formatVersionTransition(currentVersion: String, release: UpdateRelease): String =
    "${formatVersionLabel(currentVersion)} → ${formatVersionLabel(release.versionName)}"

/** Date only: the update sheet has no room for a time. */
internal fun formatReleaseDate(epochMillis: Long): String =
    if (epochMillis <= 0L) {
        ""
    } else {
        java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.getDefault())
            .withZone(java.time.ZoneId.systemDefault())
            .format(java.time.Instant.ofEpochMilli(epochMillis))
    }

internal fun formatReleaseSubmeta(release: UpdateRelease): String = buildList {
    formatReleaseDate(release.publishedAt).takeIf { it.isNotEmpty() }?.let(::add)
    if (release.sizeBytes > 0L) add(formatSize(release.sizeBytes))
}.joinToString(" · ")

internal fun formatDownloadProgress(
    bytesDownloaded: Long,
    totalBytes: Long,
): String = if (totalBytes > 0L) {
    "${formatSize(bytesDownloaded)} / ${formatSize(totalBytes)}"
} else {
    formatSize(bytesDownloaded)
}

@Composable
internal fun UpdateLinearProgress(
    bytesDownloaded: Long,
    totalBytes: Long,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val barModifier = modifier
        .fillMaxWidth()
        .height(6.dp)
    if (totalBytes > 0L) {
        val target = (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f)
        val progress by animateFloatAsState(targetValue = target, label = "updateProgress")
        LinearProgressIndicator(
            progress = { progress },
            modifier = barModifier,
            color = cs.primary,
            trackColor = cs.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    } else {
        LinearProgressIndicator(
            modifier = barModifier,
            color = cs.primary,
            trackColor = cs.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateBottomSheet(
    release: UpdateRelease,
    state: UpdateState,
    onDismiss: () -> Unit,
    onDownload: (UpdateRelease) -> Unit,
    onCancel: () -> Unit,
    onInstall: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val resources = LocalResources.current
    val uriHandler = LocalUriHandler.current
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    val isDark = cs.background.luminance() < 0.5f || isSystemInDarkTheme()
    val syntaxColors = remember(isDark, cs) { createSyntaxColors(isDark, cs) }

    val matchingDownload = (state as? UpdateState.Downloading)?.takeIf { it.release.tagName == release.tagName }
    val matchingReady = (state as? UpdateState.ReadyToInstall)?.takeIf { it.release.tagName == release.tagName }
    val matchingError = state as? UpdateState.Error

    val releaseTitle = release.title.trim().takeIf {
        it.isNotEmpty() &&
            !it.equals(release.tagName, ignoreCase = true) &&
            !it.equals(release.versionName, ignoreCase = true)
    }
    val headerTitle = if (matchingDownload == null && matchingReady == null && releaseTitle != null) {
        releaseTitle
    } else {
        stringResource(
            when {
                matchingDownload != null -> R.string.update_downloading_title
                matchingReady != null -> R.string.update_ready_title
                else -> R.string.update_available_title
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 440.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = cs.surfaceContainer,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ZibbyMascot(
                    expression = MascotExpression.Neutral,
                    modifier = Modifier.size(48.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = formatVersionTransition(
                            currentVersion = BuildConfig.VERSION_NAME,
                            release = release,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = formatReleaseSubmeta(release),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (release.releaseUrl.isNotBlank()) {
                    IconButton(
                        onClick = {
                            try {
                                uriHandler.openUri(release.releaseUrl)
                            } catch (_: Exception) {
                                context.zibZipApp.toast(resources.getString(R.string.intent_no_app_open_link))
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = stringResource(R.string.update_view_github),
                            tint = cs.onSurfaceVariant,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.update_whats_new),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.primary,
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = cs.surfaceContainerHigh,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (release.notes.isBlank()) {
                        Text(
                            text = stringResource(R.string.update_no_release_notes),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    } else {
                        MarkdownViewer(
                            content = release.notes,
                            colors = syntaxColors,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp),
                        )
                    }
                }
            }

            when {
                matchingDownload != null -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.update_downloading_label),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                                Text(
                                    text = formatDownloadProgress(
                                        matchingDownload.bytesDownloaded,
                                        matchingDownload.totalBytes,
                                    ),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = cs.onSurface,
                                )
                            }
                            UpdateLinearProgress(
                                bytesDownloaded = matchingDownload.bytesDownloaded,
                                totalBytes = matchingDownload.totalBytes,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onCancel,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.action_cancel))
                            }
                            FilledTonalButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.action_hide))
                            }
                        }
                    }
                }

                matchingReady != null -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.action_later))
                        }
                        Button(
                            onClick = { onInstall(matchingReady.apkPath) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.update_install))
                        }
                    }
                }

                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (matchingError != null) {
                            Text(
                                text = matchingError.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.error,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.action_later))
                            }
                            Button(
                                onClick = { onDownload(release) },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(if (matchingError != null) R.string.action_retry else R.string.action_download))
                            }
                        }
                    }
                }
            }
        }
    }
}
