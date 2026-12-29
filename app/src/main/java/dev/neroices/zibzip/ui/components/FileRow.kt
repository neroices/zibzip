@file:OptIn(ExperimentalFoundationApi::class)

package dev.neroices.zibzip.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.data.ItemSize
import dev.neroices.zibzip.domain.FileKind
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Immutable
data class KindVisual(val icon: ImageVector, val container: Color, val content: Color)

@Composable
fun kindVisual(kind: FileKind): KindVisual {
    val c = MaterialTheme.colorScheme
    return when (kind) {
        FileKind.Folder -> KindVisual(
            icon = Icons.Rounded.Folder,
            container = c.primaryContainer.copy(alpha = 0.4f),
            content = c.primary,
        )
        FileKind.Archive -> KindVisual(
            icon = Icons.Rounded.FolderZip,
            container = c.primaryContainer.copy(alpha = 0.4f),
            content = c.primary,
        )
        FileKind.Image -> KindVisual(
            icon = Icons.Rounded.Image,
            container = c.secondaryContainer.copy(alpha = 0.4f),
            content = c.secondary,
        )
        FileKind.Video -> KindVisual(
            icon = Icons.Rounded.Movie,
            container = c.secondaryContainer.copy(alpha = 0.4f),
            content = c.secondary,
        )
        FileKind.Audio -> KindVisual(
            icon = Icons.Rounded.LibraryMusic,
            container = c.secondaryContainer.copy(alpha = 0.4f),
            content = c.secondary,
        )
        FileKind.Document -> KindVisual(
            icon = Icons.Rounded.Description,
            container = c.surfaceContainerHighest,
            content = c.onSurfaceVariant,
        )
        FileKind.Code -> KindVisual(
            icon = Icons.Rounded.Code,
            container = c.surfaceContainerHighest,
            content = c.primary,
        )
        FileKind.Apk -> KindVisual(
            icon = Icons.Rounded.Android,
            container = c.primaryContainer.copy(alpha = 0.4f),
            content = c.primary,
        )
        FileKind.Other -> KindVisual(
            icon = Icons.AutoMirrored.Rounded.InsertDriveFile,
            container = c.surfaceContainerHighest,
            content = c.onSurfaceVariant,
        )
    }
}

@Volatile
private var cachedDateFormat: Pair<Locale, DateTimeFormatter>? = null

private fun activeDateFormatter(): DateTimeFormatter {
    val locale = Locale.getDefault()
    val cached = cachedDateFormat
    if (cached != null && cached.first == locale) return cached.second
    return DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", locale)
        .withZone(ZoneId.systemDefault())
        .also { cachedDateFormat = locale to it }
}

fun formatDate(epochMillis: Long): String =
    if (epochMillis <= 0) "—" else activeDateFormatter().format(Instant.ofEpochMilli(epochMillis))

@Composable
internal fun BoxScope.FilePreviewContent(
    title: String,
    path: String?,
    kind: FileKind,
    visual: KindVisual,
    thumbnail: Bitmap?,
    iconSize: Dp,
    folderSize: Dp = iconSize,
) {
    if (kind == FileKind.Folder) {
        val folderBadge = remember(title, path) {
            specialFolderBadgeIcon(title, path)
        }
        FolderTileIcon(
            visual = visual,
            badgeIcon = folderBadge,
            appIcon = thumbnail,
            folderSize = folderSize,
            badgeSize = (folderSize * 0.42f).coerceAtLeast(10.dp),
            appBadgeSize = (folderSize * 0.50f).coerceAtLeast(12.dp),
        )
    } else if (thumbnail != null) {
        Image(
            bitmap = thumbnail.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        if (kind == FileKind.Video || kind == FileKind.Audio) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = if (kind == FileKind.Audio) 0.35f else 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (kind == FileKind.Audio) Icons.Rounded.MusicNote else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(iconSize * 0.8f),
                )
            }
        }
    } else if (kind == FileKind.Code) {
        val codeVisual = remember(title) { codeLanguageVisualFor(title) }
        if (codeVisual != null) {
            CodeLanguageIcon(visual = codeVisual, iconSize = iconSize)
        } else {
            Icon(
                imageVector = visual.icon,
                contentDescription = null,
                tint = visual.content,
                modifier = Modifier.size(iconSize),
            )
        }
    } else {
        Icon(
            imageVector = visual.icon,
            contentDescription = null,
            tint = visual.content,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Compact file row supporting configurable [itemSize] density.
 */
@Composable
fun FileRow(
    title: String,
    subtitle: String,
    kind: FileKind,
    badge: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    enabled: Boolean = true,
    path: String? = null,
    lastModified: Long = 0L,
    itemSize: ItemSize = ItemSize.Medium,
    thumbnailOverride: Bitmap? = null,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.surface.luminance() < 0.5f
    val visual = kindVisual(kind)
    val codeVisual = remember(title, kind) { if (kind == FileKind.Code) codeLanguageVisualFor(title) else null }
    val loadedThumbnail by rememberThumbnail(if (thumbnailOverride == null) path else null, kind, lastModified)
    val thumbnail = thumbnailOverride ?: loadedThumbnail
    val apkVersion by rememberApkVersion(path, kind, lastModified)
    val effectiveSubtitle = if (kind == FileKind.Apk && !apkVersion.isNullOrBlank()) {
        "$apkVersion · $subtitle"
    } else {
        subtitle
    }
    val rowHeight = when (itemSize) {
        ItemSize.Small -> 44.dp
        ItemSize.Medium -> 52.dp
        ItemSize.Large -> 64.dp
    }
    val tileSize = when (itemSize) {
        ItemSize.Small -> 30.dp
        ItemSize.Medium -> 36.dp
        ItemSize.Large -> 44.dp
    }
    val tileRadius = when (itemSize) {
        ItemSize.Small -> 8.dp
        ItemSize.Medium -> 10.dp
        ItemSize.Large -> 12.dp
    }
    val iconSize = when (itemSize) {
        ItemSize.Small -> 18.dp
        ItemSize.Medium -> 20.dp
        ItemSize.Large -> 24.dp
    }
    val verticalPad = when (itemSize) {
        ItemSize.Small -> 4.dp
        ItemSize.Medium -> 6.dp
        ItemSize.Large -> 8.dp
    }
    val titleStyle = when (itemSize) {
        ItemSize.Small -> MaterialTheme.typography.bodySmall
        ItemSize.Medium -> MaterialTheme.typography.bodyMedium
        ItemSize.Large -> MaterialTheme.typography.bodyLarge
    }.copy(fontWeight = FontWeight.Medium)
    val haptic = LocalHapticFeedback.current
    val rowBg by animateColorAsState(
        targetValue = if (selected) cs.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
        animationSpec = tween(180),
        label = "fileRowBg",
    )
    val tileBg by animateColorAsState(
        targetValue = when {
            selected -> cs.primary
            codeVisual != null -> codeVisual.container(isDark)
            else -> visual.container
        },
        animationSpec = tween(180),
        label = "fileRowTileBg",
    )
    val tileScale by animateFloatAsState(
        targetValue = if (selected) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "fileRowTileScale",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.5f else 1f)
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            )
            .heightIn(min = rowHeight)
            .padding(horizontal = 8.dp, vertical = verticalPad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(tileSize)
                .graphicsLayer {
                    scaleX = tileScale
                    scaleY = tileScale
                }
                .clip(RoundedCornerShape(tileRadius))
                .background(tileBg),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = selected,
                transitionSpec = {
                    val enter = fadeIn(tween(150)) + scaleIn(
                        initialScale = 0.72f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    )
                    val exit = fadeOut(tween(110)) + scaleOut(
                        targetScale = 0.72f,
                        animationSpec = tween(110),
                    )
                    enter togetherWith exit
                },
                label = "fileRowSelectionGlyph",
            ) { isSelected ->
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = cs.onPrimary,
                        modifier = Modifier.size(iconSize),
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        FilePreviewContent(
                            title = title,
                            path = path,
                            kind = kind,
                            visual = visual,
                            thumbnail = thumbnail,
                            iconSize = iconSize,
                            folderSize = iconSize * 1.35f,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = titleStyle,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = effectiveSubtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (badge.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** Grid tile card supporting configurable [itemSize] density. */
@Composable
fun FileGridTile(
    title: String,
    subtitle: String,
    kind: FileKind,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    enabled: Boolean = true,
    path: String? = null,
    lastModified: Long = 0L,
    itemSize: ItemSize = ItemSize.Medium,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.surface.luminance() < 0.5f
    val visual = kindVisual(kind)
    val codeVisual = remember(title, kind) { if (kind == FileKind.Code) codeLanguageVisualFor(title) else null }
    val thumbnail by rememberThumbnail(path, kind, lastModified)
    val apkVersion by rememberApkVersion(path, kind, lastModified)
    val effectiveSubtitle = if (kind == FileKind.Apk && !apkVersion.isNullOrBlank()) {
        "$apkVersion · $subtitle"
    } else {
        subtitle
    }
    val previewHeight = when (itemSize) {
        ItemSize.Small -> 68.dp
        ItemSize.Medium -> 88.dp
        ItemSize.Large -> 116.dp
    }
    val iconSize = when (itemSize) {
        ItemSize.Small -> 36.dp
        ItemSize.Medium -> 48.dp
        ItemSize.Large -> 60.dp
    }
    val titleStyle = when (itemSize) {
        ItemSize.Small -> MaterialTheme.typography.labelMedium
        ItemSize.Medium -> MaterialTheme.typography.bodySmall
        ItemSize.Large -> MaterialTheme.typography.bodyMedium
    }.copy(fontWeight = FontWeight.Medium)
    val shape = RoundedCornerShape(14.dp)
    val haptic = LocalHapticFeedback.current
    val cardBg by animateColorAsState(
        targetValue = if (selected) cs.primaryContainer.copy(alpha = 0.35f) else cs.surfaceContainerLow,
        animationSpec = tween(180),
        label = "fileGridBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) cs.primary.copy(alpha = 0.7f) else cs.outlineVariant.copy(alpha = 0.25f),
        animationSpec = tween(180),
        label = "fileGridBorder",
    )
    val previewScale by animateFloatAsState(
        targetValue = if (selected) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "fileGridPreviewScale",
    )

    Surface(
        shape = shape,
        color = cardBg,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = borderColor,
        ),
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.5f else 1f)
            .clip(shape)
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(previewHeight)
                    .padding(6.dp)
                    .graphicsLayer {
                        scaleX = previewScale
                        scaleY = previewScale
                    }
                    .clip(RoundedCornerShape(10.dp))
                    .background(codeVisual?.container(isDark) ?: visual.container),
                contentAlignment = Alignment.Center,
            ) {
                FilePreviewContent(
                    title = title,
                    path = path,
                    kind = kind,
                    visual = visual,
                    thumbnail = thumbnail,
                    iconSize = iconSize,
                    folderSize = iconSize * 1.15f,
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = selected,
                    enter = fadeIn(tween(150)) + scaleIn(
                        initialScale = 0.5f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ),
                    exit = fadeOut(tween(110)) + scaleOut(
                        targetScale = 0.5f,
                        animationSpec = tween(110),
                    ),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = cs.primary,
                        modifier = Modifier.size(22.dp),
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = cs.onPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = titleStyle,
                    color = cs.onSurface,
                    maxLines = if (itemSize == ItemSize.Small) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = effectiveSubtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
