package dev.neroices.zibzip.ui.fileops

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.R
import dev.neroices.zibzip.ZibZipApp
import dev.neroices.zibzip.domain.OpState
import dev.neroices.zibzip.domain.OperationKind
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

object FileOpHostCoordinator {
    internal data class HostEntry(val id: String, val priority: Int)

    private val entries = MutableStateFlow<List<HostEntry>>(emptyList())
    private val popoverAnchors = MutableStateFlow<List<HostEntry>>(emptyList())
    private val _minimizedTaskIds = MutableStateFlow<Set<String>>(emptySet())
    private val _preferredTaskId = MutableStateFlow<String?>(null)
    private val _showOperationsPopover = MutableStateFlow(false)
    private val _minimizePulseEpoch = MutableStateFlow(0L)

    internal val hostListFlow: StateFlow<List<HostEntry>> = entries.asStateFlow()
    internal val popoverAnchorsFlow: StateFlow<List<HostEntry>> = popoverAnchors.asStateFlow()
    val minimizedTaskIds: StateFlow<Set<String>> = _minimizedTaskIds.asStateFlow()
    val preferredTaskId: StateFlow<String?> = _preferredTaskId.asStateFlow()
    val showOperationsPopover: StateFlow<Boolean> = _showOperationsPopover.asStateFlow()
    val minimizePulseEpoch: StateFlow<Long> = _minimizePulseEpoch.asStateFlow()

    internal fun register(id: String, priority: Int) {
        entries.update { current -> current.filterNot { it.id == id } + HostEntry(id, priority) }
    }

    internal fun unregister(id: String) {
        entries.update { current -> current.filterNot { it.id == id } }
    }

    internal fun isActiveHost(id: String): Boolean {
        val current = entries.value
        val top = current.maxWithOrNull(compareBy<HostEntry> { it.priority }.thenBy { it.id })
        return top?.id == id
    }

    internal fun registerPopoverAnchor(id: String, priority: Int) {
        popoverAnchors.update { current -> current.filterNot { it.id == id } + HostEntry(id, priority) }
    }

    internal fun unregisterPopoverAnchor(id: String) {
        popoverAnchors.update { current -> current.filterNot { it.id == id } }
    }

    internal fun isActivePopoverAnchor(id: String): Boolean {
        val top = popoverAnchors.value.maxWithOrNull(compareBy<HostEntry> { it.priority }.thenBy { it.id })
        return top?.id == id
    }

    fun minimizeTask(taskId: String) {
        _showOperationsPopover.value = false
        _minimizedTaskIds.update { it + taskId }
        _preferredTaskId.update { if (it == taskId) null else it }
        _minimizePulseEpoch.update { it + 1L }
    }

    fun expandTask(taskId: String) {
        _showOperationsPopover.value = false
        _minimizedTaskIds.update { it - taskId }
        _preferredTaskId.value = taskId
    }

    fun openOperationsPopover() {
        _showOperationsPopover.value = true
    }

    fun closeOperationsPopover() {
        _showOperationsPopover.value = false
    }

    fun toggleOperationsPopover() {
        _showOperationsPopover.update { !it }
    }

    fun requestShowRunning(tasks: List<OpState.Running>) {
        val single = tasks.singleOrNull()
        if (single != null && (single.kind == OperationKind.Compress || single.kind == OperationKind.Extract)) {
            expandTask(single.id)
        } else if (tasks.isNotEmpty()) {
            openOperationsPopover()
        }
    }

    fun pruneInactive(activeIds: Set<String>) {
        _minimizedTaskIds.update { hidden -> hidden.intersect(activeIds) }
        _preferredTaskId.update { pref -> if (pref != null && pref in activeIds) pref else null }
        if (activeIds.isEmpty()) {
            _showOperationsPopover.value = false
        }
    }

    fun activeSheetTaskId(
        tasks: List<OpState.Running>,
        minimized: Set<String>,
        preferred: String?,
    ): String? {
        val eligible = tasks.filter {
            (it.kind == OperationKind.Compress || it.kind == OperationKind.Extract) &&
                it.id !in minimized
        }
        if (eligible.isEmpty()) return null
        if (preferred != null && eligible.any { it.id == preferred }) return preferred
        return eligible.last().id
    }
}

@Composable
fun FileOperationProgressHost(
    app: ZibZipApp,
    priority: Int = 0,
    onRetryPassword: ((Throwable) -> Boolean)? = null,
) {
    val hostId = remember { UUID.randomUUID().toString() }
    DisposableEffect(hostId, priority) {
        FileOpHostCoordinator.register(hostId, priority)
        onDispose { FileOpHostCoordinator.unregister(hostId) }
    }

    val hosts by FileOpHostCoordinator.hostListFlow.collectAsStateWithLifecycle()
    val minimizedIds by FileOpHostCoordinator.minimizedTaskIds.collectAsStateWithLifecycle()
    val preferredId by FileOpHostCoordinator.preferredTaskId.collectAsStateWithLifecycle()
    val tasks by app.runner.tasks.collectAsStateWithLifecycle()
    val failedTask by app.runner.failedTask.collectAsStateWithLifecycle()
    val conflict by app.runner.activeConflict.collectAsStateWithLifecycle()

    LaunchedEffect(tasks) {
        FileOpHostCoordinator.pruneInactive(tasks.mapTo(HashSet()) { it.id })
    }

    val isTopHost = remember(hosts, hostId) {
        FileOpHostCoordinator.isActiveHost(hostId)
    }
    if (!isTopHost) return

    val activeTask = remember(tasks, minimizedIds, preferredId) {
        val id = FileOpHostCoordinator.activeSheetTaskId(tasks, minimizedIds, preferredId)
        tasks.firstOrNull { it.id == id }
    }

    LaunchedEffect(failedTask, onRetryPassword) {
        val failed = failedTask ?: return@LaunchedEffect
        val err = failed.error ?: return@LaunchedEffect
        if (onRetryPassword != null && onRetryPassword(err)) {
            app.runner.clearFailedTask()
        }
    }

    when {
        conflict != null -> {
            val prompt = conflict ?: return
            ConflictSheet(
                prompt = prompt,
                onResolve = app.runner::resolveConflict,
            )
        }
        activeTask != null -> {
            ProgressSheet(
                title = activeTask.title,
                isExtracting = activeTask.kind == OperationKind.Extract,
                fraction = activeTask.fraction ?: 0f,
                doneBytes = activeTask.done,
                totalBytes = activeTask.total,
                speedBytesPerSec = activeTask.speedBytesPerSec,
                currentFile = activeTask.current,
                keepScreenOn = activeTask.keepScreenOn,
                onKeepScreenOnChange = { enabled ->
                    app.runner.setKeepScreenOn(activeTask.id, enabled)
                    app.settings.update { it.copy(keepScreenOn = enabled) }
                },
                paused = activeTask.paused,
                errorMessage = null,
                onCancel = { app.runner.cancel(activeTask.id) },
                onMinimize = { FileOpHostCoordinator.minimizeTask(activeTask.id) },
            )
        }
        failedTask != null -> {
            val failed = failedTask ?: return
            val resources = LocalResources.current
            val friendlyMessage = failed.error?.userMessage(resources) ?: failed.message
            ProgressSheet(
                title = failed.title,
                isExtracting = failed.kind == OperationKind.Extract,
                fraction = failed.fraction,
                doneBytes = failed.done,
                totalBytes = failed.total,
                speedBytesPerSec = 0L,
                currentFile = failed.current,
                keepScreenOn = false,
                onKeepScreenOnChange = null,
                paused = false,
                errorMessage = friendlyMessage,
                onCancel = app.runner::clearFailedTask,
                onMinimize = app.runner::clearFailedTask,
            )
        }
    }
}

@Composable
fun ProgressSheet(
    title: String,
    isExtracting: Boolean,
    fraction: Float,
    doneBytes: Long,
    totalBytes: Long,
    speedBytesPerSec: Long,
    currentFile: String,
    keepScreenOn: Boolean = false,
    onKeepScreenOnChange: ((Boolean) -> Unit)? = null,
    paused: Boolean = false,
    errorMessage: String? = null,
    onCancel: () -> Unit,
    onMinimize: () -> Unit,
) {
    val context = LocalContext.current
    val animationsOff = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    val clamped = fraction.coerceIn(0f, 1f)
    val smoothFraction by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = if (animationsOff) 0 else 220, easing = FastOutSlowInEasing),
        label = "progressSheetFraction",
    )
    val percent = floor(smoothFraction * 100f).toInt().coerceIn(0, 100)
    val eta = formatEtaSeconds(doneBytes, totalBytes, speedBytesPerSec)
    val percentColor by animateColorAsState(
        targetValue = if (errorMessage != null) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = if (animationsOff) 0 else 200),
        label = "progressPercentColor",
    )
    var renderedCurrentFile by remember { mutableStateOf(currentFile) }
    if (currentFile.isNotEmpty()) {
        renderedCurrentFile = currentFile
    }
    var renderedSpeed by remember { mutableStateOf(speedBytesPerSec) }
    if (speedBytesPerSec > 0L) {
        renderedSpeed = speedBytesPerSec
    }

    val subtitle = when {
        errorMessage != null -> errorMessage
        paused -> stringResource(R.string.fileop_progress_paused)
        totalBytes > 0L && doneBytes >= totalBytes -> stringResource(R.string.fileop_progress_done)
        totalBytes > 0L && eta != null -> stringResource(
            R.string.fileop_progress_of_eta,
            formatSize(doneBytes),
            formatSize(totalBytes),
            eta,
        )
        totalBytes > 0L -> stringResource(
            R.string.fileop_progress_of,
            formatSize(doneBytes),
            formatSize(totalBytes),
        )
        else -> null
    }

    val a11yDescription = when {
        errorMessage != null -> stringResource(R.string.fileop_progress_a11y_error, title, errorMessage)
        paused -> stringResource(R.string.fileop_progress_a11y_paused, title, percent)
        else -> stringResource(R.string.fileop_progress_a11y_running, title, percent)
    }

    FileOpBottomSheet(
        title = title,
        subtitle = subtitle,
        onDismiss = onMinimize,
        footer = { dismissAndThen ->
            AnimatedContent(
                targetState = errorMessage != null,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                label = "progressFooter",
            ) { hasError ->
                if (hasError) {
                    Button(
                        onClick = { dismissAndThen(onMinimize) },
                        shape = SheetButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.action_close))
                    }
                } else {
                    SheetActionBar(
                        secondaryLabel = stringResource(android.R.string.cancel),
                        onSecondaryClick = {
                            onCancel()
                            dismissAndThen {}
                        },
                        primaryLabel = stringResource(R.string.fileop_minimize),
                        onPrimaryClick = { dismissAndThen(onMinimize) },
                    )
                }
            }
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 44.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-1).sp,
                    fontFeatureSettings = "tnum",
                ),
                color = percentColor,
            )
            AnimatedVisibility(
                visible = speedBytesPerSec > 0L && errorMessage == null && !paused,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120)),
            ) {
                Text(
                    text = "${formatSize(renderedSpeed)}/s",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        ZibbyProgressStage(
            fraction = clamped,
            isExtracting = isExtracting,
            paused = paused,
            isError = errorMessage != null,
            a11yDescription = a11yDescription,
        )
        Spacer(Modifier.height(12.dp))
        AnimatedVisibility(
            visible = currentFile.isNotEmpty(),
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(140)) + fadeOut(tween(120)),
        ) {
            SheetRow(
                title = renderedCurrentFile,
                leadingIcon = Icons.Rounded.Description,
                showDivider = false,
            )
        }
        if (onKeepScreenOnChange != null && errorMessage == null) {
            SheetCheckboxRow(
                label = stringResource(R.string.archive_keep_screen_on),
                checked = keepScreenOn,
                onCheckedChange = onKeepScreenOnChange,
                showDivider = currentFile.isNotEmpty(),
            )
        }
    }
}

@Composable
internal fun ZibbyProgressStage(
    fraction: Float,
    isExtracting: Boolean,
    paused: Boolean,
    isError: Boolean,
    a11yDescription: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val animationsOff = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    val p = fraction.coerceIn(0f, 1f)
    val isDone = !isError && p >= 1f
    val activeMotion = !paused && !isError && !animationsOff && !isDone
    var elapsedSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(activeMotion) {
        if (!activeMotion) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    elapsedSec += dt
                }
                lastNanos = now
            }
        }
    }

    val smoothFraction by animateFloatAsState(
        targetValue = p,
        animationSpec = tween(durationMillis = if (animationsOff) 0 else 220, easing = FastOutSlowInEasing),
        label = "zibbyProgressSweep",
    )
    val waveStrength by animateFloatAsState(
        targetValue = if (activeMotion) 1f else 0f,
        animationSpec = tween(durationMillis = if (animationsOff) 0 else 240),
        label = "zibbyWaveStrength",
    )

    val cs = MaterialTheme.colorScheme
    val zibbyTint by animateColorAsState(
        targetValue = if (isError) cs.error else cs.primary,
        animationSpec = tween(durationMillis = if (animationsOff) 0 else 200),
        label = "zibbyTint",
    )
    val breathScale = 1f + sin(elapsedSec * 4f) * 0.025f * waveStrength
    val directionSign = if (isExtracting) -1f else 1f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(124.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(cs.surfaceContainer)
            .padding(horizontal = 12.dp)
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(current = p, range = 0f..1f)
                contentDescription = a11yDescription
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val ringRadius = 46.dp.toPx()
            val strokePx = 4.5.dp.toPx()

            drawCircle(
                color = cs.outlineVariant.copy(alpha = 0.45f),
                radius = ringRadius,
                center = Offset(cx, cy),
                style = Stroke(width = strokePx),
            )

            val sweepFraction = smoothFraction.coerceAtLeast(if (activeMotion) 0.03f else 0f)
            if (sweepFraction > 0f) {
                drawExpressiveHaloArc(
                    center = Offset(cx, cy),
                    radius = ringRadius,
                    sweepFraction = sweepFraction,
                    waveAmplitude = 1.8.dp.toPx() * waveStrength,
                    phase = elapsedSec * 4.2f * directionSign,
                    color = zibbyTint,
                    strokeWidth = strokePx,
                )
            }

            if (waveStrength > 0.01f) {
                drawOrbitingDocuments(
                    center = Offset(cx, cy),
                    ringRadius = ringRadius,
                    elapsedSec = elapsedSec,
                    isExtracting = isExtracting,
                    visibility = waveStrength,
                    bodyColor = cs.onSurfaceVariant,
                    foldColor = cs.outlineVariant,
                    lineColor = cs.surfaceContainer,
                )
            }
        }

        Box(
            modifier = Modifier.size(72.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_launcher_monochrome),
                contentDescription = null,
                tint = zibbyTint,
                modifier = Modifier
                    .requiredSize(72.dp * 1.58f)
                    .graphicsLayer {
                        scaleX = breathScale
                        scaleY = breathScale
                    },
            )

            val badgeIcon = when {
                isError -> Icons.Rounded.ErrorOutline
                paused -> Icons.Rounded.Pause
                isDone -> Icons.Rounded.Check
                else -> null
            }
            var renderedBadge by remember { mutableStateOf(badgeIcon) }
            if (badgeIcon != null) {
                renderedBadge = badgeIcon
            }
            val badgeBg by animateColorAsState(
                targetValue = when {
                    isError -> cs.errorContainer
                    isDone -> cs.primaryContainer
                    else -> cs.surfaceContainerHighest
                },
                animationSpec = tween(if (animationsOff) 0 else 180),
                label = "zibbyBadgeBg",
            )
            val badgeFg by animateColorAsState(
                targetValue = when {
                    isError -> cs.onErrorContainer
                    isDone -> cs.onPrimaryContainer
                    else -> cs.onSurface
                },
                animationSpec = tween(if (animationsOff) 0 else 180),
                label = "zibbyBadgeFg",
            )
            AnimatedVisibility(
                visible = badgeIcon != null,
                enter = fadeIn(tween(if (animationsOff) 0 else 140)) + scaleIn(
                    initialScale = 0.6f,
                    animationSpec = if (animationsOff) {
                        tween(0)
                    } else {
                        spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium)
                    },
                ),
                exit = fadeOut(tween(if (animationsOff) 0 else 100)) + scaleOut(
                    targetScale = 0.65f,
                    animationSpec = tween(if (animationsOff) 0 else 100),
                ),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp),
            ) {
                renderedBadge?.let { icon ->
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(badgeBg)
                            .border(2.dp, cs.surfaceContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawExpressiveHaloArc(
    center: Offset,
    radius: Float,
    sweepFraction: Float,
    waveAmplitude: Float,
    phase: Float,
    color: Color,
    strokeWidth: Float,
) {
    val totalAngle = (sweepFraction.coerceIn(0f, 1f) * 2.0 * PI)
    val steps = (sweepFraction * 96f).toInt().coerceAtLeast(12)
    val path = Path()
    for (i in 0..steps) {
        val t = i.toDouble() / steps.toDouble()
        val angle = -PI / 2.0 + t * totalAngle
        val envelope = if (sweepFraction < 0.99f) sin(PI * t).toFloat() else 1f
        val r = radius + waveAmplitude * envelope * sin(angle * 10.0 - phase).toFloat()
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawOrbitingDocuments(
    center: Offset,
    ringRadius: Float,
    elapsedSec: Float,
    isExtracting: Boolean,
    visibility: Float,
    bodyColor: Color,
    foldColor: Color,
    lineColor: Color,
) {
    val lanes = 4
    val reach = (size.width / 2f - 22.dp.toPx()).coerceAtLeast(ringRadius + 36.dp.toPx())
    val innerReach = ringRadius + 8.dp.toPx()

    for (i in 0 until lanes) {
        val side = if (i % 2 == 0) -1f else 1f
        val laneOffsetY = if (i < 2) -14.dp.toPx() else 14.dp.toPx()
        val raw = (elapsedSec * 0.55f + i / lanes.toFloat()) % 1f
        val u = if (isExtracting) raw else 1f - raw
        val eased = u * u * (3f - 2f * u)
        val x = center.x + side * (innerReach + (reach - innerReach) * eased)
        val y = center.y + laneOffsetY * eased - sin(PI * eased).toFloat() * 10.dp.toPx()
        val alpha = (sin(PI * eased).toFloat() * 1.15f).coerceIn(0f, 0.85f) * visibility
        val scaleFactor = 0.55f + 0.45f * eased
        val rotation = side * (1f - eased) * 18f
        drawTinySheetCard(
            centerX = x,
            centerY = y,
            scaleFactor = scaleFactor,
            rotationDegrees = rotation,
            bodyColor = bodyColor.copy(alpha = alpha),
            foldColor = foldColor.copy(alpha = alpha),
            lineColor = lineColor.copy(alpha = alpha),
        )
    }
}

private fun DrawScope.drawTinySheetCard(
    centerX: Float,
    centerY: Float,
    scaleFactor: Float,
    rotationDegrees: Float,
    bodyColor: Color,
    foldColor: Color,
    lineColor: Color,
) {
    val dp1 = 1.dp.toPx()
    translate(left = centerX, top = centerY) {
        rotate(degrees = rotationDegrees, pivot = Offset.Zero) {
            scale(scale = scaleFactor, pivot = Offset.Zero) {
                drawRoundRect(
                    color = bodyColor,
                    topLeft = Offset(-7f * dp1, -9f * dp1),
                    size = Size(14f * dp1, 18f * dp1),
                    cornerRadius = CornerRadius(3f * dp1, 3f * dp1),
                )
                val fold = Path().apply {
                    moveTo(1f * dp1, -9f * dp1)
                    lineTo(7f * dp1, -3f * dp1)
                    lineTo(1f * dp1, -3f * dp1)
                    close()
                }
                drawPath(path = fold, color = foldColor)
                drawRoundRect(
                    color = lineColor,
                    topLeft = Offset(-4f * dp1, 1f * dp1),
                    size = Size(8f * dp1, 1.8f * dp1),
                    cornerRadius = CornerRadius(1f * dp1, 1f * dp1),
                )
                drawRoundRect(
                    color = lineColor,
                    topLeft = Offset(-4f * dp1, 4.5f * dp1),
                    size = Size(5.5f * dp1, 1.8f * dp1),
                    cornerRadius = CornerRadius(1f * dp1, 1f * dp1),
                )
            }
        }
    }
}
