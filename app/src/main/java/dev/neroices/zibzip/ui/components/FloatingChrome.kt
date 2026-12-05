package dev.neroices.zibzip.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.neroices.zibzip.domain.OpState
import dev.neroices.zibzip.domain.SortField
import dev.neroices.zibzip.domain.SortOption
import dev.neroices.zibzip.domain.formatSize

enum class Tab(
    val label: String,
    val icon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    Files("Files", Icons.Rounded.Folder, Icons.Outlined.Folder),
    Categories("Categories", Icons.Rounded.GridView, Icons.Outlined.GridView),
    Recents("Recents", Icons.Rounded.Schedule, Icons.Outlined.Schedule),
    Settings("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

internal enum class FloatingBottomBarMode {
    MainNav,
    FilesSelection,
    LibrarySelection,
}

internal fun resolveBottomBarMode(
    tab: Tab,
    filesHasSelection: Boolean,
    libraryHasSelection: Boolean,
): FloatingBottomBarMode = when {
    tab == Tab.Files && filesHasSelection -> FloatingBottomBarMode.FilesSelection
    (tab == Tab.Categories || tab == Tab.Recents) && libraryHasSelection -> FloatingBottomBarMode.LibrarySelection
    else -> FloatingBottomBarMode.MainNav
}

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
    content: @Composable () -> Unit,
) {
    val blur = LocalBlur.current
    val cs = MaterialTheme.colorScheme
    val hazeState = blur.hazeState
    if (blur.enabled && hazeState != null) {
        val isDark = cs.surface.luminance() < 0.5f
        val blurTint = if (isDark) {
            cs.surfaceContainerHigh.copy(alpha = 0.34f)
        } else {
            cs.surfaceContainerHigh.copy(alpha = 0.52f)
        }
        val fallbackTint = cs.surfaceContainerHigh.copy(alpha = if (isDark) 0.88f else 0.92f)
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
        val rimBrush = remember(isDark) {
            Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(Color.White.copy(alpha = 0.09f), Color.White.copy(alpha = 0.03f))
                } else {
                    listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.08f))
                },
            )
        }
        Box(
            modifier = modifier
                .shadow(
                    elevation = 4.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.22f),
                    spotColor = Color.Black.copy(alpha = 0.26f),
                )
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

/** Full-width floating capsule navigation with a sliding active pill indicator. */
@Composable
fun FloatingNavBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val blur = LocalBlur.current
    val cs = MaterialTheme.colorScheme
    val isDark = cs.surface.luminance() < 0.5f

    PillShellIfNeeded(modifier.widthIn(max = 352.dp).fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
        ) {
            val tabs = Tab.entries
            val selectedIndex = tabs.indexOf(selected).coerceAtLeast(0)
            val tabWidth = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "navIndicatorOffset",
            )
            val indicatorColor = if (blur.enabled) {
                cs.onSurface.copy(alpha = if (isDark) 0.13f else 0.09f)
            } else {
                cs.primaryContainer.copy(alpha = 0.65f)
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(indicatorOffset.roundToPx(), 0) }
                    .width(tabWidth)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(indicatorColor),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val isSelected = tab == selected
                    val targetTint = when {
                        blur.enabled && isSelected -> cs.onSurface
                        blur.enabled -> cs.onSurface.copy(alpha = if (isDark) 0.72f else 0.65f)
                        isSelected -> cs.onPrimaryContainer
                        else -> cs.onSurfaceVariant
                    }
                    val iconTint by animateColorAsState(targetTint, label = "navIconTint")
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(CircleShape)
                            .selectable(
                                selected = isSelected,
                                role = Role.Tab,
                                onClick = { onSelect(tab) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.icon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = iconTint,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}

/** "+" speed-dial button with 3 icon-only actions scrolling upward cleanly above it. */
@Composable
fun NewItemFab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    onNewArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val iconRotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "newFabRotation",
    )
    val containerColor by animateColorAsState(
        targetValue = if (expanded) cs.surfaceContainerHighest else cs.primary,
        animationSpec = tween(durationMillis = 160),
        label = "newFabContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (expanded) cs.onSurface else cs.onPrimary,
        animationSpec = tween(durationMillis = 160),
        label = "newFabContent",
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val actions = listOf(
            Triple(Icons.Rounded.Archive, "Create archive", onNewArchive),
            Triple(Icons.AutoMirrored.Rounded.NoteAdd, "Create file", onNewFile),
            Triple(Icons.Rounded.CreateNewFolder, "Create folder", onNewFolder),
        )
        actions.forEachIndexed { index, (icon, description, action) ->
            val indexFromBottom = actions.lastIndex - index
            AnimatedVisibility(
                visible = expanded,
                enter = slideInVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ) { height -> height * (indexFromBottom + 1) } + scaleIn(
                    initialScale = 0.78f,
                    animationSpec = tween(durationMillis = 160, delayMillis = indexFromBottom * 35),
                ) + fadeIn(
                    animationSpec = tween(durationMillis = 150, delayMillis = indexFromBottom * 35),
                ),
                exit = slideOutVertically(
                    animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                ) { height -> (height * (indexFromBottom + 1)) / 2 } + scaleOut(
                    targetScale = 0.78f,
                    animationSpec = tween(durationMillis = 120),
                ) + fadeOut(
                    animationSpec = tween(durationMillis = 110),
                ),
            ) {
                SpeedDialIconButton(
                    icon = icon,
                    contentDescription = description,
                    onClick = {
                        onExpandedChange(false)
                        action()
                    },
                )
            }
        }

        FloatingActionButton(
            onClick = { onExpandedChange(!expanded) },
            shape = CircleShape,
            containerColor = containerColor,
            contentColor = contentColor,
            modifier = Modifier.size(FloatingFabSize),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = if (expanded) "Close" else "New",
                modifier = Modifier.graphicsLayer { rotationZ = iconRotation },
            )
        }
    }
}

@Composable
private fun SpeedDialIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    FloatingBlurSurface(
        shape = CircleShape,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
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
            Text(
                text = text,
                style = baseStyle,
                color = textColor,
            )
        },
        leadingIcon = if (icon != null) {
            {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            null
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
    val isDark = cs.surface.luminance() < 0.5f
    val activeBg = if (blur.enabled) {
        cs.onSurface.copy(alpha = if (isDark) 0.13f else 0.09f)
    } else {
        cs.primaryContainer.copy(alpha = 0.65f)
    }
    val resolvedTint = when {
        active && blur.enabled -> cs.onSurface
        active -> cs.onPrimaryContainer
        else -> tint
    }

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
                .clip(CircleShape)
                .then(if (active) Modifier.background(activeBg) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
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
    contentDescription: String = "Sort",
    dismissOnFieldClick: Boolean = false,
    extraItems: (@Composable ColumnScope.(dismiss: () -> Unit) -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme

    Box(modifier = modifier) {
        ToolbarIconButton(
            icon = Icons.AutoMirrored.Rounded.Sort,
            description = contentDescription,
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
                            text = field.name,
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
                                contentDescription = if (sort.ascending) "Ascending" else "Descending",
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
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

internal fun selectionMenuEntries(
    single: Boolean,
    singleIsArchive: Boolean,
    singleIsDirectory: Boolean = false,
    singlePinned: Boolean = false,
    onExtract: () -> Unit = {},
    onRename: () -> Unit = {},
    onTogglePin: (() -> Unit)? = null,
    onShare: () -> Unit = {},
    onDetails: () -> Unit = {},
): List<SelectionMenuEntry> = buildList {
    if (singleIsArchive) add(SelectionMenuEntry("Extract", Icons.Rounded.Unarchive, onExtract))
    if (single) add(SelectionMenuEntry("Rename", Icons.Rounded.DriveFileRenameOutline, onRename))
    if (singleIsDirectory && onTogglePin != null) {
        add(
            SelectionMenuEntry(
                label = if (singlePinned) "Unpin shortcut" else "Pin shortcut",
                icon = if (singlePinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                onClick = onTogglePin,
            ),
        )
    }
    add(SelectionMenuEntry("Share", Icons.Rounded.Share, onShare))
    add(SelectionMenuEntry("Details", Icons.Rounded.Info, onDetails))
}

/** Replaces the navigation pill while items are selected, matching the main nav footprint. */
@Composable
fun SelectionBar(
    single: Boolean,
    singleIsArchive: Boolean,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onDelete: () -> Unit,
    onCompress: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onExtract: () -> Unit,
    modifier: Modifier = Modifier,
    singleIsDirectory: Boolean = false,
    singlePinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val menuEntries = selectionMenuEntries(
        single = single,
        singleIsArchive = singleIsArchive,
        singleIsDirectory = singleIsDirectory,
        singlePinned = singlePinned,
        onExtract = onExtract,
        onRename = onRename,
        onTogglePin = onTogglePin,
        onShare = onShare,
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
                BarAction(Icons.Rounded.ContentCopy, "Copy", tint = cs.primary, onClick = onCopy)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BarAction(Icons.Rounded.ContentCut, "Move", tint = cs.primary, onClick = onCut)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BarAction(Icons.Rounded.Archive, "Compress", tint = cs.primary, onClick = onCompress)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BarAction(Icons.Rounded.Delete, "Delete", tint = cs.error, onClick = onDelete)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box {
                    BarAction(
                        icon = Icons.Rounded.MoreVert,
                        description = "More",
                        tint = cs.primary,
                        selected = menu,
                        onClick = { menu = true },
                    )
                    FloatingDropdownMenu(
                        expanded = menu,
                        onDismissRequest = { menu = false },
                        offset = DpOffset(x = (-8).dp, y = (-10).dp),
                    ) {
                        menuEntries.forEach { entry ->
                            FloatingMenuItem(
                                text = entry.label,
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
                    "Extract selected",
                    modifier = Modifier.padding(start = 8.dp),
                    color = cs.primary,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
            BarAction(Icons.Rounded.Close, "Clear selection", tint = cs.onSurfaceVariant, onClick = onClear)
        }
    }
}

/** Shown above the nav pill after Copy / Move: paste into whichever folder is open. */
@Composable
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
                text = (if (cut) "Move " else "Copy ") + count + if (count == 1) " item" else " items",
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurface,
            )
            TextButton(onClick = onPaste) {
                Text(
                    "Paste here",
                    color = cs.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            BarAction(Icons.Rounded.Close, "Cancel", tint = cs.onSurfaceVariant, onClick = onCancel)
        }
    }
}

/** Progress for the running operation, with speed and cancel. */
@Composable
fun OperationCard(state: OpState.Running, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    FloatingBlurSurface(
        shape = RoundedCornerShape(24.dp),
        modifier = modifier,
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
                        "Cancel",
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
) {
    if (tasks.isEmpty()) return

    if (tasks.size == 1) {
        val task = tasks.first()
        OperationCard(
            state = task,
            onCancel = { onCancelTask(task.id) },
            modifier = modifier,
        )
    } else {
        MultiOperationCard(
            tasks = tasks,
            onCancelTask = onCancelTask,
            onCancelAll = onCancelAll,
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
) {
    val cs = MaterialTheme.colorScheme
    FloatingBlurSurface(
        shape = RoundedCornerShape(24.dp),
        modifier = modifier,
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
                    text = "${tasks.size} active tasks",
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
                        "Cancel all",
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
                    OperationTaskRow(task = task, onCancel = { onCancelTask(task.id) })
                }
            }
        }
    }
}

@Composable
private fun OperationTaskRow(task: OpState.Running, onCancel: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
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
                    contentDescription = "Cancel task",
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
