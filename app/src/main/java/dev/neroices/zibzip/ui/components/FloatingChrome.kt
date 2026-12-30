package dev.neroices.zibzip.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.neroices.zibzip.R
import dev.neroices.zibzip.domain.FileKind
import dev.neroices.zibzip.domain.OpState
import dev.neroices.zibzip.domain.SortField
import dev.neroices.zibzip.domain.SortOption
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.UiText
import dev.neroices.zibzip.ui.asString
import dev.neroices.zibzip.ui.labelRes

enum class AppScreen {
    Files,
    Library,
    Trash,
    Settings,
}

internal enum class FloatingBottomBarMode {
    FilesActions,
    FilesSelection,
    LibrarySelection,
    Hidden,
}

internal fun resolveBottomBarMode(
    screen: AppScreen,
    filesAtFolder: Boolean,
    filesSearchOpen: Boolean,
    filesHasSelection: Boolean,
    libraryHasSelection: Boolean,
): FloatingBottomBarMode = when {
    screen == AppScreen.Files && filesHasSelection -> FloatingBottomBarMode.FilesSelection
    screen == AppScreen.Files && filesAtFolder && !filesSearchOpen -> FloatingBottomBarMode.FilesActions
    screen == AppScreen.Library && libraryHasSelection -> FloatingBottomBarMode.LibrarySelection
    else -> FloatingBottomBarMode.Hidden
}

private const val BLUR_TINT_ALPHA = 0.10f

data class BlurConfig(
    val enabled: Boolean = false,
    val hazeState: HazeState? = null,
)

val LocalBlur = compositionLocalOf { BlurConfig() }

private val PillShape = RoundedCornerShape(32.dp)
val FloatingFabSize = 56.dp

@Composable
fun FloatingBlurSurface(
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    tonalElevation: Dp = 4.dp,
    shadowElevation: Dp = 8.dp,
    translucent: Boolean = false,
    content: @Composable () -> Unit,
) {
    val blur = LocalBlur.current
    val cs = MaterialTheme.colorScheme
    val hazeState = blur.hazeState
    if (blur.enabled && hazeState != null) {
        val isDark = cs.surface.luminance() < 0.5f
        val baseAlpha = if (isDark) BLUR_TINT_ALPHA else (BLUR_TINT_ALPHA + 0.25f).coerceAtMost(0.90f)
        val effectiveAlpha = if (translucent) baseAlpha * 0.65f else baseAlpha
        val blurTint = if (isDark) {
            cs.surfaceBright.copy(alpha = effectiveAlpha)
        } else {
            cs.surfaceContainerHigh.copy(alpha = effectiveAlpha)
        }
        val fallbackTint = cs.surfaceContainerHigh.copy(alpha = if (isDark) 0.90f else 0.94f)
        val blurStyle = remember(cs.surface, blurTint, fallbackTint) {
            HazeBlurStyle {
                blurEnabled(true)
                blurRadius(28.dp)
                noiseFactor(0f)
                backgroundColor(cs.surface)
                colorEffects(listOf(HazeColorEffect.tint(blurTint)))
                fallbackColorEffect(HazeColorEffect.tint(fallbackTint))
            }
        }
        val rimBrush = remember(isDark, cs.outlineVariant) {
            Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.04f))
                } else {
                    listOf(cs.outlineVariant.copy(alpha = 0.55f), cs.outlineVariant.copy(alpha = 0.35f))
                },
            )
        }
        Box(
            modifier = modifier
                .clip(shape)
                .hazeBlur(
                    input = HazeInput.Sources(hazeState),
                    style = blurStyle,
                )
                .border(width = 0.75.dp, brush = rimBrush, shape = shape),
        ) {
            CompositionLocalProvider(
                LocalContentColor provides cs.onSurface,
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier.border(1.dp, cs.outlineVariant.copy(alpha = 0.35f), shape),
            shape = shape,
            color = cs.surfaceContainerHigh,
            tonalElevation = tonalElevation,
            shadowElevation = shadowElevation,
            content = content,
        )
    }
}

@Composable
fun TopBarBlurSurface(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    showBottomBorder: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val blur = LocalBlur.current
    val cs = MaterialTheme.colorScheme
    val isDark = cs.surface.luminance() < 0.5f

    val bgModifier = if (blur.enabled) {
        val blurTint = cs.surface.copy(alpha = if (isDark) 0.58f else 0.72f)
        val fallbackTint = cs.surface.copy(alpha = 0.94f)
        val blurStyle = remember(cs.surface, blurTint, fallbackTint) {
            HazeBlurStyle {
                blurEnabled(true)
                blurRadius(24.dp)
                noiseFactor(0f)
                backgroundColor(cs.surface)
                colorEffects(listOf(HazeColorEffect.tint(blurTint)))
                fallbackColorEffect(HazeColorEffect.tint(fallbackTint))
            }
        }
        Modifier.hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = blurStyle,
        )
    } else {
        Modifier.background(cs.surface)
    }

    Column(modifier = modifier.then(bgModifier)) {
        content()
        if (showBottomBorder) {
            HorizontalDivider(
                thickness = 0.75.dp,
                color = cs.outlineVariant.copy(alpha = if (isDark) 0.22f else 0.32f),
            )
        }
    }
}

@Composable
fun DarkViewerBlurSurface(
    hazeState: HazeState,
    shape: Shape,
    modifier: Modifier = Modifier,
    showBorder: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val blur = LocalBlur.current
    val baseBg = Color(0xFF121216)
    val surfaceModifier = if (blur.enabled) {
        val tint = baseBg.copy(alpha = 0.52f)
        val fallbackTint = baseBg.copy(alpha = 0.84f)
        val blurStyle = remember(tint, fallbackTint) {
            HazeBlurStyle {
                blurEnabled(true)
                blurRadius(22.dp)
                noiseFactor(0f)
                backgroundColor(baseBg)
                colorEffects(listOf(HazeColorEffect.tint(tint)))
                fallbackColorEffect(HazeColorEffect.tint(fallbackTint))
            }
        }
        Modifier
            .clip(shape)
            .hazeBlur(
                input = HazeInput.Sources(hazeState),
                style = blurStyle,
            )
    } else {
        Modifier
            .clip(shape)
            .background(baseBg.copy(alpha = 0.78f))
    }

    val borderModifier = if (showBorder) {
        Modifier.border(0.75.dp, Color.White.copy(alpha = 0.14f), shape)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(surfaceModifier)
            .then(borderModifier),
        content = content,
    )
}

private val LocalInsideFloatingPill = compositionLocalOf { false }

/** Shared look of every floating pill (navigation, selection actions, paste bar). */
@Composable
private fun FloatingPill(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FloatingBlurSurface(
        shape = PillShape,
        modifier = modifier,
        content = content,
    )
}

@Composable
private fun PillShellIfNeeded(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (LocalInsideFloatingPill.current) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) { content() }
    } else {
        FloatingPill(modifier = modifier, content = content)
    }
}

/** Smoothly swaps inner chrome (nav tabs <-> selection actions) inside one shared pill. */
@Composable
fun <T> FloatingPillTransition(
    targetState: T,
    isEnteringSelection: (initial: T, target: T) -> Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    FloatingPill(modifier.widthIn(max = 352.dp).fillMaxWidth()) {
        AnimatedContent(
            targetState = targetState,
            transitionSpec = {
                val forward = isEnteringSelection(initialState, targetState)
                val enterOffset: (Int) -> Int = { height -> if (forward) height / 2 else -height / 2 }
                val exitOffset: (Int) -> Int = { height -> if (forward) -height / 2 else height / 2 }
                (slideInVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    initialOffsetY = enterOffset,
                ) + fadeIn(
                    animationSpec = tween(durationMillis = 180, delayMillis = 30),
                ) + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = tween(durationMillis = 180, delayMillis = 30),
                )).togetherWith(
                    slideOutVertically(
                        animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
                        targetOffsetY = exitOffset,
                    ) + fadeOut(
                        animationSpec = tween(durationMillis = 120),
                    ),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .clip(PillShape),
            label = "floatingPillTransition",
        ) { state ->
            CompositionLocalProvider(LocalInsideFloatingPill provides true) {
                content(state)
            }
        }
    }
}

/** Floating action pill for folder actions and search on the Files workspace. */
@Composable
fun FilesActionBar(
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    onNewArchive: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    currentFolderPinned: Boolean = false,
    onOpenFile: (() -> Unit)? = null,
    onPickPhoto: (() -> Unit)? = null,
    onSelectAll: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null,
    onDetails: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val menuEntries = folderActionMenuEntries(
        pinned = currentFolderPinned,
        onOpenFile = onOpenFile,
        onPickPhoto = onPickPhoto,
        onSelectAll = onSelectAll,
        onTogglePin = onTogglePin,
        onRefresh = onRefresh,
        onDetails = onDetails,
    )
    PillShellIfNeeded(modifier.widthIn(max = 352.dp).fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BarAction(Icons.Rounded.CreateNewFolder, stringResource(R.string.action_new_folder), tint = cs.primary, onClick = onNewFolder)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BarAction(Icons.AutoMirrored.Rounded.NoteAdd, stringResource(R.string.action_new_file), tint = cs.primary, onClick = onNewFile)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BarAction(Icons.Rounded.Archive, stringResource(R.string.action_new_archive), tint = cs.primary, onClick = onNewArchive)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BarAction(Icons.Rounded.Search, stringResource(R.string.action_search), tint = cs.primary, onClick = onSearch)
            }
            if (menuEntries.isNotEmpty()) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    BarMoreMenu(entries = menuEntries, tint = cs.primary)
                }
            }
        }
    }
}

@Composable
fun FloatingDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(x = (-8).dp, y = 6.dp),
    containerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.surface.luminance() < 0.5f
    val resolvedContainer = containerColor ?: if (isDark) cs.surfaceContainerHighest else cs.surfaceContainerHigh
    val borderColor = if (isDark) cs.onSurface.copy(alpha = 0.12f) else cs.outlineVariant.copy(alpha = 0.45f)

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        offset = offset,
        shape = RoundedCornerShape(16.dp),
        containerColor = resolvedContainer,
        tonalElevation = 0.dp,
        shadowElevation = if (isDark) 0.dp else 4.dp,
        border = BorderStroke(1.dp, borderColor),
        content = content,
    )
}

@Composable
fun FloatingMenuItem(
    text: String,
    icon: ImageVector? = null,
    subtitle: String? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    checked: Boolean = false,
    tabularNumbers: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val baseStyle = MaterialTheme.typography.bodyMedium.let {
        if (tabularNumbers) it.copy(fontFeatureSettings = "tnum") else it
    }
    DropdownMenuItem(
        text = {
            if (subtitle == null) {
                Text(
                    text = text,
                    style = baseStyle,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Column {
                    Text(
                        text = text,
                        style = baseStyle,
                        color = textColor,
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
            }
        },
        leadingIcon = when {
            leadingContent != null -> leadingContent
            icon != null -> {
                {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            else -> null
        },
        trailingIcon = if (checked) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
        onClick = onClick,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolbarIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.primary,
    tooltipAbove: Boolean = false,
    tooltipSpacing: Dp = 6.dp,
) {
    val blur = LocalBlur.current
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "toolbarBtnPress",
    )
    val bgColor by animateColorAsState(
        targetValue = if (active) cs.primaryContainer.copy(alpha = if (blur.enabled) 0.56f else 0.65f) else Color.Transparent,
        animationSpec = tween(160),
        label = "toolbarBtnBg",
    )
    val resolvedTint by animateColorAsState(
        targetValue = if (active) cs.onPrimaryContainer else tint,
        animationSpec = tween(160),
        label = "toolbarBtnTint",
    )

    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            positioning = if (tooltipAbove) TooltipAnchorPosition.Above else TooltipAnchorPosition.Below,
            spacingBetweenTooltipAndAnchor = tooltipSpacing,
        ),
        tooltip = {
            PlainTooltip(
                shape = CircleShape,
                containerColor = cs.surfaceContainerHighest,
                contentColor = cs.onSurface,
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
            ) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        },
        state = rememberTooltipState(),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center,
        ) {
            IconButton(
                onClick = onClick,
                interactionSource = interactionSource,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = description,
                    tint = resolvedTint,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
fun SortMenuButton(
    sort: SortOption,
    onSelectField: (SortField) -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    dismissOnFieldClick: Boolean = false,
    extraItems: (@Composable ColumnScope.(dismiss: () -> Unit) -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme

    Box(modifier = modifier) {
        ToolbarIconButton(
            icon = Icons.AutoMirrored.Rounded.Sort,
            description = contentDescription ?: stringResource(R.string.action_sort),
            active = open,
            tint = cs.primary,
            onClick = { open = true },
        )
        FloatingDropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
        ) {
            SortField.entries.forEach { field ->
                val selected = field == sort.field
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(field.labelRes),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (selected) cs.primary else cs.onSurface,
                        )
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = if (sort.ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                contentDescription = stringResource(
                                    if (sort.ascending) R.string.sort_ascending else R.string.sort_descending,
                                ),
                                tint = cs.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        onSelectField(field)
                        if (dismissOnFieldClick) open = false
                    },
                )
            }
            if (extraItems != null) {
                HorizontalDivider(
                    color = cs.outlineVariant.copy(alpha = 0.25f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                extraItems { open = false }
            }
        }
    }
}

@Composable
fun SortToggleMenuItem(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                ),
                color = if (checked) cs.primary else cs.onSurface,
            )
        },
        trailingIcon = if (checked) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
        onClick = onClick,
    )
}

@Composable
private fun BarAction(
    icon: ImageVector,
    description: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    ToolbarIconButton(
        icon = icon,
        description = description,
        active = selected,
        tint = tint,
        tooltipAbove = true,
        tooltipSpacing = 10.dp,
        onClick = onClick,
    )
}

internal data class SelectionMenuEntry(
    val label: UiText,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

internal fun folderActionMenuEntries(
    pinned: Boolean = false,
    onOpenFile: (() -> Unit)? = null,
    onPickPhoto: (() -> Unit)? = null,
    onSelectAll: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null,
    onDetails: (() -> Unit)? = null,
): List<SelectionMenuEntry> = buildList {
    if (onOpenFile != null) add(SelectionMenuEntry(UiText.res(R.string.action_open_file), Icons.Rounded.FolderOpen, onOpenFile))
    if (onPickPhoto != null) add(SelectionMenuEntry(UiText.res(R.string.action_pick_photo), Icons.Rounded.Image, onPickPhoto))
    if (onSelectAll != null) add(SelectionMenuEntry(UiText.res(R.string.action_select_all), Icons.Rounded.SelectAll, onSelectAll))
    if (onTogglePin != null) {
        add(
            SelectionMenuEntry(
                label = UiText.res(if (pinned) R.string.action_unpin_shortcut else R.string.action_pin_shortcut),
                icon = if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                onClick = onTogglePin,
            ),
        )
    }
    if (onRefresh != null) add(SelectionMenuEntry(UiText.res(R.string.action_refresh), Icons.Rounded.Refresh, onRefresh))
    if (onDetails != null) add(SelectionMenuEntry(UiText.res(R.string.action_details), Icons.Rounded.Info, onDetails))
}

internal enum class SelectionPrimaryAction {
    Compress,
    Extract,
    Share,
}

internal fun resolveSelectionPrimaryAction(
    single: Boolean,
    singleKind: FileKind?,
): SelectionPrimaryAction {
    if (!single || singleKind == null) return SelectionPrimaryAction.Compress
    return when (singleKind) {
        FileKind.Archive -> SelectionPrimaryAction.Extract
        FileKind.Image,
        FileKind.Video,
        FileKind.Audio,
        FileKind.Apk,
        -> SelectionPrimaryAction.Share
        FileKind.Folder,
        FileKind.Document,
        FileKind.Code,
        FileKind.Other,
        -> SelectionPrimaryAction.Compress
    }
}

internal fun selectionMenuEntries(
    single: Boolean,
    singleKind: FileKind? = null,
    singlePinned: Boolean = false,
    onExtract: () -> Unit = {},
    onCompress: () -> Unit = {},
    onOpenLocation: (() -> Unit)? = null,
    onRename: () -> Unit = {},
    onTogglePin: (() -> Unit)? = null,
    onShare: () -> Unit = {},
    onOpenWith: (() -> Unit)? = null,
    onDetails: () -> Unit = {},
): List<SelectionMenuEntry> = buildList {
    val primaryAction = resolveSelectionPrimaryAction(single = single, singleKind = singleKind)
    val singleIsArchive = single && singleKind == FileKind.Archive
    val singleIsDirectory = single && singleKind == FileKind.Folder
    if (singleIsArchive && primaryAction != SelectionPrimaryAction.Extract) {
        add(SelectionMenuEntry(UiText.res(R.string.action_extract), Icons.Rounded.Unarchive, onExtract))
    }
    if (primaryAction != SelectionPrimaryAction.Compress) {
        add(SelectionMenuEntry(UiText.res(R.string.action_compress), Icons.Rounded.Archive, onCompress))
    }
    if (single && onOpenLocation != null) {
        add(SelectionMenuEntry(UiText.res(R.string.action_open_location), Icons.Rounded.FolderOpen, onOpenLocation))
    }
    if (single) add(SelectionMenuEntry(UiText.res(R.string.action_rename), Icons.Rounded.DriveFileRenameOutline, onRename))
    if (singleIsDirectory && onTogglePin != null) {
        add(
            SelectionMenuEntry(
                label = UiText.res(if (singlePinned) R.string.action_unpin_shortcut else R.string.action_pin_shortcut),
                icon = if (singlePinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                onClick = onTogglePin,
            ),
        )
    }
    if (primaryAction != SelectionPrimaryAction.Share) {
        add(SelectionMenuEntry(UiText.res(R.string.action_share), Icons.Rounded.Share, onShare))
    }
    if (single && onOpenWith != null) {
        add(SelectionMenuEntry(UiText.res(R.string.action_open_with), Icons.AutoMirrored.Rounded.OpenInNew, onOpenWith))
    }
    add(SelectionMenuEntry(UiText.res(R.string.action_details), Icons.Rounded.Info, onDetails))
}

@Composable
private fun BarMoreMenu(
    entries: List<SelectionMenuEntry>,
    tint: Color,
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        BarAction(
            icon = Icons.Rounded.MoreVert,
            description = stringResource(R.string.action_more),
            tint = tint,
            selected = menu,
            onClick = { menu = true },
        )
        FloatingDropdownMenu(
            expanded = menu,
            onDismissRequest = { menu = false },
            offset = DpOffset(x = (-8).dp, y = (-10).dp),
        ) {
            entries.forEach { entry ->
                FloatingMenuItem(
                    text = entry.label.asString(),
                    icon = entry.icon,
                    onClick = {
                        menu = false
                        entry.onClick()
                    },
                )
            }
        }
    }
}

/** Replaces the navigation pill while items are selected, matching the main nav footprint. */
@Composable
fun SelectionBar(
    single: Boolean,
    singleKind: FileKind?,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onDelete: () -> Unit,
    onCompress: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onExtract: () -> Unit,
    modifier: Modifier = Modifier,
    singlePinned: Boolean = false,
    onOpenLocation: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onOpenWith: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val primaryAction = resolveSelectionPrimaryAction(single = single, singleKind = singleKind)
    val menuEntries = selectionMenuEntries(
        single = single,
        singleKind = singleKind,
        singlePinned = singlePinned,
        onExtract = onExtract,
        onCompress = onCompress,
        onOpenLocation = onOpenLocation,
        onRename = onRename,
        onTogglePin = onTogglePin,
        onShare = onShare,
        onOpenWith = onOpenWith,
        onDetails = onDetails,
    )

    PillShellIfNeeded(modifier.widthIn(max = 352.dp).fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BarAction(Icons.Rounded.ContentCopy, stringResource(R.string.action_copy), tint = cs.primary, onClick = onCopy)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BarAction(Icons.Rounded.ContentCut, stringResource(R.string.action_move), tint = cs.primary, onClick = onCut)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = primaryAction,
                    transitionSpec = {
                        val enter = fadeIn(tween(160)) + scaleIn(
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
                    label = "selectionCenterAction",
                ) { action ->
                    when (action) {
                        SelectionPrimaryAction.Extract -> BarAction(
                            icon = Icons.Rounded.Unarchive,
                            description = stringResource(R.string.action_extract),
                            tint = cs.primary,
                            onClick = onExtract,
                        )
                        SelectionPrimaryAction.Share -> BarAction(
                            icon = Icons.Rounded.Share,
                            description = stringResource(R.string.action_share),
                            tint = cs.primary,
                            onClick = onShare,
                        )
                        SelectionPrimaryAction.Compress -> BarAction(
                            icon = Icons.Rounded.Archive,
                            description = stringResource(R.string.action_compress),
                            tint = cs.primary,
                            onClick = onCompress,
                        )
                    }
                }
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BarAction(Icons.Rounded.Delete, stringResource(R.string.action_delete), tint = cs.error, onClick = onDelete)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BarMoreMenu(entries = menuEntries, tint = cs.primary)
            }
        }
    }
}

/** Bar for the archive viewer: extract the current selection. */
@Composable
fun ArchiveSelectionBar(onExtract: () -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    FloatingPill(modifier) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onExtract) {
                Icon(
                    Icons.Rounded.Unarchive,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = cs.primary,
                )
                Text(
                    stringResource(R.string.action_extract_selected),
                    modifier = Modifier.padding(start = 8.dp),
                    color = cs.primary,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
            BarAction(Icons.Rounded.Close, stringResource(R.string.action_clear_selection), tint = cs.onSurfaceVariant, onClick = onClear)
        }
    }
}

/** Shown while another app is picking files: hand back the current multi-selection. */
@Composable
fun PickFilesBar(count: Int, onUse: () -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    FloatingPill(modifier) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onUse) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = cs.primary,
                )
                Text(
                    text = pluralStringResource(R.plurals.pick_use_files, count, count),
                    modifier = Modifier.padding(start = 8.dp),
                    color = cs.primary,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
            BarAction(Icons.Rounded.Close, stringResource(R.string.action_clear_selection), tint = cs.onSurfaceVariant, onClick = onClear)
        }
    }
}

/** Shown above the nav pill after Copy / Move: paste into whichever folder is open. */@Composable
fun PasteBar(count: Int, cut: Boolean, onPaste: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    FloatingPill(modifier) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.ContentPaste,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = cs.primary,
            )
            Text(
                text = pluralStringResource(if (cut) R.plurals.paste_move_items else R.plurals.paste_copy_items, count, count),
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurface,
            )
            TextButton(onClick = onPaste) {
                Text(
                    stringResource(R.string.action_paste_here),
                    color = cs.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            BarAction(Icons.Rounded.Close, stringResource(R.string.action_cancel), tint = cs.onSurfaceVariant, onClick = onCancel)
        }
    }
}

/** Progress for the running operation, with speed and cancel. */
@Composable
fun OperationCard(
    state: OpState.Running,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    FloatingBlurSurface(
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base },
    ) {
        Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = state.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // Real-time speed and percentage indicator
                val speedText = if (state.speedBytesPerSec > 0) " · ${formatSize(state.speedBytesPerSec)}/s" else ""
                val progressLabel = if (state.total > 0) "${state.percentage}%$speedText" else if (speedText.isNotEmpty()) speedText.removePrefix(" · ") else ""
                if (progressLabel.isNotEmpty()) {
                    Text(
                        text = progressLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = cs.primary,
                    )
                }
                TextButton(onClick = onCancel) {
                    Text(
                        stringResource(R.string.action_cancel),
                        color = cs.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            val fraction = state.fraction
            if (fraction != null) {
                val animatedFraction by animateFloatAsState(
                    targetValue = fraction,
                    label = "operationProgress",
                )
                LinearProgressIndicator(
                    progress = { animatedFraction },
                    modifier = Modifier
                        .padding(top = 4.dp, end = 4.dp)
                        .fillMaxWidth(),
                    color = cs.primary,
                    trackColor = cs.surfaceContainerLow,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .padding(top = 4.dp, end = 4.dp)
                        .fillMaxWidth(),
                    color = cs.primary,
                    trackColor = cs.surfaceContainerLow,
                )
            }
            if (state.current.isNotEmpty()) {
                Text(
                    text = state.current,
                    modifier = Modifier.padding(top = 6.dp, end = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Container that renders a single card for 1 task, or a multi-task list for multiple concurrent tasks. */
@Composable
fun OperationsContainer(
    tasks: List<OpState.Running>,
    onCancelTask: (String) -> Unit,
    onCancelAll: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenTask: ((String) -> Unit)? = null,
) {
    if (tasks.isEmpty()) return

    if (tasks.size == 1) {
        val task = tasks.first()
        OperationCard(
            state = task,
            onCancel = { onCancelTask(task.id) },
            onClick = onOpenTask?.let { cb -> { cb(task.id) } },
            modifier = modifier,
        )
    } else {
        MultiOperationCard(
            tasks = tasks,
            onCancelTask = onCancelTask,
            onCancelAll = onCancelAll,
            onOpenTask = onOpenTask,
            modifier = modifier,
        )
    }
}

@Composable
fun MultiOperationCard(
    tasks: List<OpState.Running>,
    onCancelTask: (String) -> Unit,
    onCancelAll: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenTask: ((String) -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    FloatingBlurSurface(
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.animateContentSize(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ),
    ) {
        Column(
            Modifier.padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
            ) {
                Text(
                    text = pluralStringResource(R.plurals.active_tasks, tasks.size, tasks.size),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onCancelAll,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        stringResource(R.string.action_cancel_all),
                        color = cs.error,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }

            // Task list with max height so it never overwhelms the screen
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tasks.forEachIndexed { index, task ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 2.dp),
                            color = cs.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                    OperationTaskRow(
                        task = task,
                        onCancel = { onCancelTask(task.id) },
                        onClick = onOpenTask?.let { cb -> { cb(task.id) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun OperationTaskRow(
    task: OpState.Running,
    onCancel: () -> Unit,
    onClick: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val speedText = if (task.speedBytesPerSec > 0) " · ${formatSize(task.speedBytesPerSec)}/s" else ""
            val progressLabel = if (task.total > 0) "${task.percentage}%$speedText" else if (speedText.isNotEmpty()) speedText.removePrefix(" · ") else ""
            if (progressLabel.isNotEmpty()) {
                Text(
                    text = progressLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = cs.primary,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            IconButton(
                onClick = onCancel,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_cancel_task),
                    tint = cs.error,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        val fraction = task.fraction
        if (fraction != null) {
            val animatedFraction by animateFloatAsState(
                targetValue = fraction,
                label = "taskProgress",
            )
            LinearProgressIndicator(
                progress = { animatedFraction },
                modifier = Modifier
                    .padding(top = 2.dp, end = 4.dp)
                    .fillMaxWidth(),
                color = cs.primary,
                trackColor = cs.surfaceContainerLow,
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier
                    .padding(top = 2.dp, end = 4.dp)
                    .fillMaxWidth(),
                color = cs.primary,
                trackColor = cs.surfaceContainerLow,
            )
        }
        if (task.current.isNotEmpty()) {
            Text(
                text = task.current,
                modifier = Modifier.padding(top = 2.dp, end = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
