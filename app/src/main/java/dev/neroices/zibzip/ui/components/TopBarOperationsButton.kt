package dev.neroices.zibzip.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.OpResult
import dev.neroices.zibzip.domain.OpState
import dev.neroices.zibzip.domain.OperationKind
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.fileops.FileOpHostCoordinator
import dev.neroices.zibzip.zibZipApp
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin

private const val COMPLETION_HOLD_MS = 1_200L
private const val COMPLETION_TRACKING_WINDOW_MS = 1_500L

private sealed interface TopBarGlyphState {
    data object Completed : TopBarGlyphState
    data class Multi(val count: Int) : TopBarGlyphState
    data class Single(val kind: OperationKind) : TopBarGlyphState
}

/**
 * Compact top-bar progress ring with a minimize landing pulse, completion check beat,
 * and an anchored Nautilus-style operations popover.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBarOperationsButton(
    modifier: Modifier = Modifier,
    anchorPriority: Int = 0,
) {
    val app = LocalContext.current.zibZipApp
    val anchorId = remember { UUID.randomUUID().toString() }
    DisposableEffect(anchorId, anchorPriority) {
        FileOpHostCoordinator.registerPopoverAnchor(anchorId, anchorPriority)
        onDispose { FileOpHostCoordinator.unregisterPopoverAnchor(anchorId) }
    }

    val runningTasks by app.runner.tasks.collectAsStateWithLifecycle()
    val minimizedIds by FileOpHostCoordinator.minimizedTaskIds.collectAsStateWithLifecycle()
    val preferredId by FileOpHostCoordinator.preferredTaskId.collectAsStateWithLifecycle()
    val showPopover by FileOpHostCoordinator.showOperationsPopover.collectAsStateWithLifecycle()
    val minimizePulseEpoch by FileOpHostCoordinator.minimizePulseEpoch.collectAsStateWithLifecycle()
    val anchors by FileOpHostCoordinator.popoverAnchorsFlow.collectAsStateWithLifecycle()

    val isActiveAnchor = remember(anchors, anchorId) {
        FileOpHostCoordinator.isActivePopoverAnchor(anchorId)
    }

    val expandedSheetTaskId = remember(runningTasks, minimizedIds, preferredId) {
        FileOpHostCoordinator.activeSheetTaskId(runningTasks, minimizedIds, preferredId)
    }
    val indicatorTasks = remember(runningTasks, expandedSheetTaskId) {
        runningTasks.filterNot { it.id == expandedSheetTaskId }
    }

    var renderedTasks by remember { mutableStateOf(indicatorTasks) }
    var hadIndicatorTask by remember { mutableStateOf(false) }
    var lastIndicatorSeenAtMs by remember { mutableLongStateOf(0L) }
    var showCompletionCheck by remember { mutableStateOf(false) }

    LaunchedEffect(indicatorTasks, expandedSheetTaskId) {
        if (indicatorTasks.isNotEmpty()) {
            renderedTasks = indicatorTasks
            hadIndicatorTask = true
            lastIndicatorSeenAtMs = System.currentTimeMillis()
            showCompletionCheck = false
        } else if (expandedSheetTaskId != null) {
            hadIndicatorTask = false
            lastIndicatorSeenAtMs = 0L
            showCompletionCheck = false
        }
    }

    val currentIndicatorTasks by rememberUpdatedState(indicatorTasks)
    LaunchedEffect(app.runner) {
        app.runner.results.collect { result ->
            val recentlyTracked = hadIndicatorTask ||
                (lastIndicatorSeenAtMs > 0L && System.currentTimeMillis() - lastIndicatorSeenAtMs < COMPLETION_TRACKING_WINDOW_MS)
            if (result is OpResult.Success && recentlyTracked && currentIndicatorTasks.isEmpty()) {
                hadIndicatorTask = false
                lastIndicatorSeenAtMs = 0L
                showCompletionCheck = true
            } else if (result !is OpResult.Success && currentIndicatorTasks.isEmpty()) {
                hadIndicatorTask = false
                lastIndicatorSeenAtMs = 0L
                showCompletionCheck = false
            }
        }
    }

    LaunchedEffect(showCompletionCheck) {
        if (showCompletionCheck) {
            delay(COMPLETION_HOLD_MS)
            showCompletionCheck = false
        }
    }

    var lastPulseEpoch by remember { mutableLongStateOf(FileOpHostCoordinator.minimizePulseEpoch.value) }
    val pulseProgress = remember { Animatable(0f) }
    LaunchedEffect(minimizePulseEpoch) {
        if (minimizePulseEpoch > lastPulseEpoch) {
            lastPulseEpoch = minimizePulseEpoch
            pulseProgress.snapTo(0f)
            pulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing),
            )
            pulseProgress.snapTo(0f)
        }
    }

    val buttonVisible = indicatorTasks.isNotEmpty() || showCompletionCheck
    val popoverExpanded = showPopover && indicatorTasks.isNotEmpty() && isActiveAnchor

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = buttonVisible,
            enter = fadeIn(tween(150)) + scaleIn(
                initialScale = 0.62f,
                animationSpec = spring(
                    dampingRatio = 0.58f,
                    stiffness = Spring.StiffnessMedium,
                ),
            ),
            exit = fadeOut(tween(140)) + scaleOut(
                targetScale = 0.72f,
                animationSpec = tween(140, easing = FastOutSlowInEasing),
            ),
        ) {
            val cs = MaterialTheme.colorScheme
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val pressScale by animateFloatAsState(
                targetValue = if (pressed) 0.90f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "topBarOpsPress",
            )
            val activeBg by animateColorAsState(
                targetValue = if (popoverExpanded) {
                    cs.primaryContainer.copy(alpha = 0.65f)
                } else {
                    Color.Transparent
                },
                animationSpec = tween(160),
                label = "topBarOpsActiveBg",
            )

            val pulse = pulseProgress.value
            val pulseScale = if (pulse > 0f && pulse < 1f) {
                1f + (sin(pulse * PI).toFloat() * 0.16f)
            } else {
                1f
            }

            val single = renderedTasks.singleOrNull()
            val rawFraction = when {
                showCompletionCheck -> 1f
                single != null -> single.fraction
                else -> {
                    val known = renderedTasks.mapNotNull { it.fraction }
                    if (known.isEmpty()) null else known.average().toFloat().coerceIn(0f, 1f)
                }
            }
            val smoothFraction by animateFloatAsState(
                targetValue = rawFraction ?: 0f,
                animationSpec = tween(if (showCompletionCheck) 180 else 220),
                label = "topBarOpsProgress",
            )
            val doneLabel = stringResource(R.string.fileop_progress_done)
            val tooltipText = when {
                showCompletionCheck -> doneLabel
                single != null && rawFraction != null -> "${single.percentage}% · ${single.title}"
                single != null -> single.title
                else -> pluralStringResource(R.plurals.active_tasks, renderedTasks.size, renderedTasks.size)
            }
            val fallbackDesc = stringResource(R.string.op_progress_bubble_desc)

            val glyphState: TopBarGlyphState = when {
                showCompletionCheck -> TopBarGlyphState.Completed
                renderedTasks.size > 1 -> TopBarGlyphState.Multi(renderedTasks.size)
                else -> TopBarGlyphState.Single(single?.kind ?: OperationKind.Other)
            }

            TooltipBox(
                positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                    positioning = TooltipAnchorPosition.Below,
                    spacingBetweenTooltipAndAnchor = 6.dp,
                ),
                tooltip = {
                    if (!popoverExpanded) {
                        PlainTooltip(
                            shape = CircleShape,
                            containerColor = cs.surfaceContainerHighest,
                            contentColor = cs.onSurface,
                            tonalElevation = 4.dp,
                            shadowElevation = 4.dp,
                        ) {
                            Text(
                                text = tooltipText,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                state = rememberTooltipState(),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            val combined = pressScale * pulseScale
                            scaleX = combined
                            scaleY = combined
                        }
                        .clip(CircleShape)
                        .semantics { contentDescription = tooltipText.ifBlank { fallbackDesc } },
                    contentAlignment = Alignment.Center,
                ) {
                    if (pulse > 0f && pulse < 1f) {
                        Canvas(modifier = Modifier.size(44.dp)) {
                            val minRadius = 13.dp.toPx()
                            val maxRadius = size.minDimension / 2f
                            val radius = minRadius + (maxRadius - minRadius) * pulse
                            drawCircle(
                                color = cs.primary.copy(alpha = (1f - pulse) * 0.42f),
                                radius = radius,
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            if (indicatorTasks.isNotEmpty()) {
                                FileOpHostCoordinator.toggleOperationsPopover()
                            } else {
                                showCompletionCheck = false
                            }
                        },
                        interactionSource = interactionSource,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(activeBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (rawFraction != null) {
                                CircularProgressIndicator(
                                    progress = { smoothFraction },
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.5.dp,
                                    color = cs.primary,
                                    trackColor = cs.outlineVariant.copy(alpha = 0.45f),
                                )
                            } else {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.5.dp,
                                    color = cs.primary,
                                    trackColor = cs.outlineVariant.copy(alpha = 0.45f),
                                )
                            }

                            AnimatedContent(
                                targetState = glyphState,
                                transitionSpec = {
                                    (
                                        fadeIn(tween(140)) + scaleIn(
                                            initialScale = 0.55f,
                                            animationSpec = spring(
                                                dampingRatio = 0.6f,
                                                stiffness = Spring.StiffnessMedium,
                                            ),
                                        )
                                        ) togetherWith (
                                        fadeOut(tween(90)) + scaleOut(targetScale = 0.65f, animationSpec = tween(90))
                                        )
                                },
                                label = "topBarOpsGlyph",
                            ) { state ->
                                when (state) {
                                    TopBarGlyphState.Completed -> Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    is TopBarGlyphState.Multi -> Text(
                                        text = "${state.count}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = cs.primary,
                                        maxLines = 1,
                                    )
                                    is TopBarGlyphState.Single -> Icon(
                                        imageVector = operationGlyph(state.kind),
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        NautilusOperationsPopover(
            expanded = popoverExpanded,
            tasks = renderedTasks,
            onCancelTask = app.runner::cancel,
            onCancelAll = {
                FileOpHostCoordinator.closeOperationsPopover()
                app.runner.cancelAll()
            },
            onOpenArchiveTask = { taskId -> FileOpHostCoordinator.expandTask(taskId) },
            onDismiss = FileOpHostCoordinator::closeOperationsPopover,
        )
    }
}

@Composable
private fun NautilusOperationsPopover(
    expanded: Boolean,
    tasks: List<OpState.Running>,
    onCancelTask: (String) -> Unit,
    onCancelAll: () -> Unit,
    onOpenArchiveTask: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = expanded

    if (!visibleState.currentState && !visibleState.targetState) return

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val positionProvider = remember(density) {
        val verticalGapPx = with(density) { 6.dp.roundToPx() }
        val edgeMarginPx = with(density) { 12.dp.roundToPx() }
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val preferredX = if (layoutDirection == LayoutDirection.Rtl) {
                    anchorBounds.left
                } else {
                    anchorBounds.right - popupContentSize.width
                }
                val maxX = (windowSize.width - popupContentSize.width - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                val x = preferredX.coerceIn(edgeMarginPx, maxX)
                val y = (anchorBounds.bottom + verticalGapPx)
                    .coerceAtMost((windowSize.height - popupContentSize.height - edgeMarginPx).coerceAtLeast(edgeMarginPx))
                return IntOffset(x, y)
            }
        }
    }

    val pivotOrigin = remember(layoutDirection) {
        TransformOrigin(
            pivotFractionX = if (layoutDirection == LayoutDirection.Rtl) 0.12f else 0.88f,
            pivotFractionY = 0f,
        )
    }

    val cs = MaterialTheme.colorScheme
    val isDark = cs.surface.luminance() < 0.5f
    val containerColor = if (isDark) cs.surfaceContainerHighest else cs.surfaceContainerHigh
    val borderColor = if (isDark) cs.onSurface.copy(alpha = 0.12f) else cs.outlineVariant.copy(alpha = 0.45f)

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn(tween(150)) + scaleIn(
                initialScale = 0.82f,
                transformOrigin = pivotOrigin,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMedium,
                ),
            ),
            exit = fadeOut(tween(110)) + scaleOut(
                targetScale = 0.82f,
                transformOrigin = pivotOrigin,
                animationSpec = tween(130, easing = FastOutSlowInEasing),
            ),
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = containerColor,
                tonalElevation = 0.dp,
                shadowElevation = if (isDark) 6.dp else 8.dp,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .widthIn(min = 276.dp, max = 336.dp)
                    .padding(bottom = 4.dp),
            ) {
                Column(
                    modifier = Modifier.padding(top = 12.dp, bottom = 10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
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
                        if (tasks.size > 1) {
                            TextButton(
                                onClick = onCancelAll,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 40.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_cancel_all),
                                    color = cs.error,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        tasks.forEachIndexed { index, task ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = cs.outlineVariant.copy(alpha = 0.35f),
                                )
                            }
                            val canOpen = task.kind == OperationKind.Compress || task.kind == OperationKind.Extract
                            NautilusOperationRow(
                                task = task,
                                onCancel = { onCancelTask(task.id) },
                                onClick = if (canOpen) {
                                    { onOpenArchiveTask(task.id) }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NautilusOperationRow(
    task: OpState.Running,
    onCancel: () -> Unit,
    onClick: (() -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base }
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(cs.primaryContainer.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = operationGlyph(task.kind),
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(16.dp),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (onClick != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            val speedText = if (task.speedBytesPerSec > 0) " · ${formatSize(task.speedBytesPerSec)}/s" else ""
            val progressLabel = when {
                task.total > 0 -> "${task.percentage}%$speedText"
                speedText.isNotEmpty() -> speedText.removePrefix(" · ")
                else -> ""
            }
            if (progressLabel.isNotEmpty()) {
                Text(
                    text = progressLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = cs.primary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            val fraction = task.fraction
            if (fraction != null) {
                val animatedFraction by animateFloatAsState(
                    targetValue = fraction,
                    animationSpec = tween(200),
                    label = "popoverTaskProgress",
                )
                LinearProgressIndicator(
                    progress = { animatedFraction },
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(4.dp),
                    color = cs.primary,
                    trackColor = cs.outlineVariant.copy(alpha = 0.4f),
                    strokeCap = StrokeCap.Round,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(4.dp),
                    color = cs.primary,
                    trackColor = cs.outlineVariant.copy(alpha = 0.4f),
                    strokeCap = StrokeCap.Round,
                )
            }

            if (task.current.isNotEmpty()) {
                Text(
                    text = task.current,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        IconButton(
            onClick = onCancel,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.action_cancel_task),
                tint = cs.error,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun operationGlyph(kind: OperationKind) = when (kind) {
    OperationKind.Compress -> Icons.Rounded.Archive
    OperationKind.Extract -> Icons.Rounded.Unarchive
    OperationKind.Other -> Icons.Rounded.Sync
}
