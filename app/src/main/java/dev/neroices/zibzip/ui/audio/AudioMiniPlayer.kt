package dev.neroices.zibzip.ui.audio

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.audio.AudioPlaybackState
import dev.neroices.zibzip.audio.AudioPlayerController
import dev.neroices.zibzip.ui.components.FloatingBlurSurface
import dev.neroices.zibzip.ui.components.FloatingFabSize
import dev.neroices.zibzip.ui.components.LocalBlur
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class MiniPlayerDock {
    Expanded,
    Left,
    Right,
}

/** Single morphing overlay smoothly transitioning between the expanded audio card and docked mini pill. */
@Composable
fun AudioMiniPlayer(
    controller: AudioPlayerController,
    dock: MiniPlayerDock,
    dockSideForTransition: MiniPlayerDock,
    navBaseHeight: Dp,
    navFabAnchorBottom: Dp,
    onDockChange: (MiniPlayerDock) -> Unit,
    onMeasuredHeightPx: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    var lastNonNullState by remember { mutableStateOf<AudioPlaybackState?>(null) }
    if (state != null) {
        lastNonNullState = state
    }

    AnimatedVisibility(
        visible = state != null,
        enter = slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ) { height -> height / 3 } + scaleIn(
            initialScale = 0.9f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ) + fadeIn(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)),
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        ) { height -> height / 3 } + scaleOut(
            targetScale = 0.9f,
            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        ) + fadeOut(animationSpec = tween(durationMillis = 150)),
        modifier = modifier,
    ) {
        val playbackState = state ?: lastNonNullState
        if (playbackState != null) {
            MorphingAudioPlayerHost(
                state = playbackState,
                dock = dock,
                dockSideForTransition = dockSideForTransition,
                navBaseHeight = navBaseHeight,
                navFabAnchorBottom = navFabAnchorBottom,
                controller = controller,
                onDockChange = onDockChange,
                onMeasuredHeightPx = onMeasuredHeightPx,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MorphingAudioPlayerHost(
    state: AudioPlaybackState,
    dock: MiniPlayerDock,
    dockSideForTransition: MiniPlayerDock,
    navBaseHeight: Dp,
    navFabAnchorBottom: Dp,
    controller: AudioPlayerController,
    onDockChange: (MiniPlayerDock) -> Unit,
    onMeasuredHeightPx: (Int) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val hasLyrics = state.track.lyrics.isNotEmpty()
    val measuredHeightsByLyrics = remember { mutableStateMapOf<Boolean, Int>() }
    val measuredPx = measuredHeightsByLyrics[hasLyrics] ?: 0
    val expandedHeightDp = if (measuredPx > 0) {
        with(density) { measuredPx.toDp() }
    } else if (hasLyrics) {
        136.dp
    } else {
        110.dp
    }

    LaunchedEffect(measuredPx) {
        if (measuredPx > 0) onMeasuredHeightPx(measuredPx)
    }

    val morph = remember { Animatable(if (dock == MiniPlayerDock.Expanded) 0f else 1f) }
    val initialSide = if (dock == MiniPlayerDock.Right ||
        (dock == MiniPlayerDock.Expanded && dockSideForTransition == MiniPlayerDock.Right)
    ) {
        1f
    } else {
        0f
    }
    val side = remember { Animatable(initialSide) }
    val expandDragX = remember { Animatable(0f) }
    val dismissY = remember { Animatable(0f) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(state.sessionId) {
        activeJob?.cancel()
        expandDragX.snapTo(0f)
        dismissY.snapTo(0f)
    }

    LaunchedEffect(dock, dockSideForTransition) {
        activeJob?.cancel()
        val targetMorph = if (dock == MiniPlayerDock.Expanded) 0f else 1f
        if (dock != MiniPlayerDock.Expanded) {
            val targetSide = if (dock == MiniPlayerDock.Right) 1f else 0f
            launch {
                expandDragX.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
            launch {
                side.animateTo(
                    targetValue = targetSide,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
        } else {
            val originSide = if (dockSideForTransition == MiniPlayerDock.Right) 1f else 0f
            side.snapTo(originSide)
            launch {
                expandDragX.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
        }
        launch {
            morph.animateTo(
                targetValue = targetMorph,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    var isScrubbing by remember(state.sessionId) { mutableStateOf(false) }
    var scrubPosMs by remember(state.sessionId) { mutableIntStateOf(0) }
    val blur = LocalBlur.current
    val isDark = colorScheme.surface.luminance() < 0.5f
    val controlContainerColor = if (blur.enabled) {
        colorScheme.onSurface.copy(alpha = if (isDark) 0.13f else 0.09f)
    } else {
        colorScheme.surfaceContainerHighest
    }

    val rawProgress = if (state.durationMs > 0) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val ringProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 120),
        label = "miniRingProgress",
    )
    val activeColor = state.track.albumAccentColor?.let { Color(it) } ?: colorScheme.primary
    val animatedActiveColor by animateColorAsState(
        targetValue = activeColor,
        animationSpec = tween(durationMillis = 350),
        label = "playerAccentColor",
    )

    val dismissTargetPx = with(density) { 120.dp.toPx() }
    val dockThresholdPx = with(density) { 64.dp.toPx() }
    val dismissThresholdPx = with(density) { 54.dp.toPx() }
    val flipThresholdPx = with(density) { 56.dp.toPx() }
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomStart,
    ) {
        val overlayWidth = maxWidth
        val expandedWidth = (overlayWidth - 8.dp).coerceAtMost(352.dp).coerceAtLeast(FloatingFabSize)
        val expandedX = ((overlayWidth - expandedWidth) / 2f).coerceAtLeast(0.dp)
        val maxMiniX = (overlayWidth - FloatingFabSize).coerceAtLeast(0.dp)
        val overlayWidthPx = with(density) { overlayWidth.toPx() }
        val maxMiniPx = with(density) { maxMiniX.toPx() }

        val morphVal = morph.value.coerceIn(0f, 1f)
        val sideVal = side.value.coerceIn(0f, 1f)

        val currentWidth = lerp(expandedWidth, FloatingFabSize, morphVal)
        val currentHeight = lerp(expandedHeightDp, FloatingFabSize, morphVal)
        val currentCorner = lerp(24.dp, FloatingFabSize / 2f, morphVal)
        val currentWidthPx = with(density) { currentWidth.toPx() }
        val baseX = lerp(expandedX, maxMiniX * sideVal, morphVal)
        val rawTotalX = with(density) { baseX.toPx() + expandDragX.value * (1f - morphVal) }
        val maxCurrentX = (overlayWidthPx - currentWidthPx).coerceAtLeast(0f)
        val totalX = rawTotalX.coerceIn(0f, maxCurrentX)
        val maxExpandDragPx = ((overlayWidthPx - with(density) { expandedWidth.toPx() }) / 2f)
            .coerceAtLeast(dockThresholdPx * 1.4f)
        val expandedBottom = navBaseHeight + 24.dp
        val currentBottom = lerp(expandedBottom, navFabAnchorBottom, morphVal)

        val linearControlsAlpha = (1f - morphVal * 1.65f).coerceIn(0f, 1f)
        val controlsAlpha = linearControlsAlpha * linearControlsAlpha
        // Draw the progress ring only after the morphing container has settled into a circle.
        val ringAlpha = ((morphVal - 0.985f) / 0.015f).coerceIn(0f, 1f)
        val pausedOverlayAlpha = if (!state.isPlaying) ((morphVal - 0.94f) / 0.06f).coerceIn(0f, 1f) else 0f

        FloatingBlurSurface(
            shape = RoundedCornerShape(currentCorner),
            modifier = Modifier
                .padding(bottom = currentBottom)
                .offset { IntOffset(totalX.roundToInt(), dismissY.value.roundToInt()) }
                .size(width = currentWidth, height = currentHeight)
                .onGloballyPositioned { coordsRef[0] = it }
                .graphicsLayer {
                    val vertAlpha = if (dismissTargetPx > 0f) {
                        (1f - (dismissY.value / dismissTargetPx)).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                    alpha = vertAlpha
                }
                .pointerInput(state.sessionId, dock, maxMiniPx, maxExpandDragPx) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val context = PlayerGestureContext(
                            scope = scope,
                            touchSlop = touchSlop,
                            isExpanded = dock == MiniPlayerDock.Expanded,
                            dock = dock,
                            maxMiniPx = maxMiniPx,
                            maxExpandDragPx = maxExpandDragPx,
                            dockThresholdPx = dockThresholdPx,
                            flipThresholdPx = flipThresholdPx,
                            dismissThresholdPx = dismissThresholdPx,
                            dismissTargetPx = dismissTargetPx,
                            expandDragX = expandDragX,
                            side = side,
                            dismissY = dismissY,
                            sessionId = state.sessionId,
                            controller = controller,
                            readCoords = { coordsRef[0] },
                            onDockChange = onDockChange,
                            onAssignJob = { job -> activeJob = job },
                            onCancelJob = { activeJob?.cancel() },
                        )
                        handlePlayerPointerGesture(down = down, ctx = context)
                    }
                }
                .clip(RoundedCornerShape(currentCorner))
                .combinedClickable(
                    enabled = dock != MiniPlayerDock.Expanded,
                    onClick = { onDockChange(MiniPlayerDock.Expanded) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        controller.togglePlayPause()
                    },
                ),
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (controlsAlpha > 0.01f) {
                    ExpandedControlsPanel(
                        state = state,
                        controller = controller,
                        activeColor = activeColor,
                        controlContainerColor = controlContainerColor,
                        isScrubbing = isScrubbing,
                        scrubPosMs = scrubPosMs,
                        onScrubStart = {
                            isScrubbing = true
                            scrubPosMs = state.positionMs
                        },
                        onScrub = { scrubPosMs = it },
                        onScrubEnd = { finalPos ->
                            controller.seekTo(finalPos)
                            isScrubbing = false
                        },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .requiredWidth(expandedWidth)
                            .wrapContentHeight(unbounded = true, align = Alignment.Top)
                            .onSizeChanged {
                                if (it.height > 0 && dock == MiniPlayerDock.Expanded) {
                                    measuredHeightsByLyrics[hasLyrics] = it.height
                                }
                            }
                            .graphicsLayer {
                                val panelScale = 1f - 0.10f * morphVal
                                scaleX = panelScale
                                scaleY = panelScale
                                alpha = controlsAlpha
                            },
                    )
                }

                if (ringAlpha > 0.01f) {
                    MiniProgressRing(
                        progress = ringProgress,
                        activeColor = animatedActiveColor,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = ringAlpha },
                    )
                }

                PersistentArtworkTile(
                    state = state,
                    containerWidth = currentWidth,
                    containerHeight = currentHeight,
                    morphFraction = morphVal,
                    pausedOverlayAlpha = pausedOverlayAlpha,
                    containerColor = controlContainerColor,
                )
            }
        }
    }
}

private class PlayerGestureContext(
    val scope: CoroutineScope,
    val touchSlop: Float,
    val isExpanded: Boolean,
    val dock: MiniPlayerDock,
    val maxMiniPx: Float,
    val maxExpandDragPx: Float,
    val dockThresholdPx: Float,
    val flipThresholdPx: Float,
    val dismissThresholdPx: Float,
    val dismissTargetPx: Float,
    val expandDragX: Animatable<Float, AnimationVector1D>,
    val side: Animatable<Float, AnimationVector1D>,
    val dismissY: Animatable<Float, AnimationVector1D>,
    val sessionId: Long,
    val controller: AudioPlayerController,
    val readCoords: () -> LayoutCoordinates?,
    val onDockChange: (MiniPlayerDock) -> Unit,
    val onAssignJob: (Job) -> Unit,
    val onCancelJob: () -> Unit,
)

private suspend fun AwaitPointerEventScope.handlePlayerPointerGesture(
    down: androidx.compose.ui.input.pointer.PointerInputChange,
    ctx: PlayerGestureContext,
) {
    val startWindow = ctx.readCoords()?.takeIf { it.isAttached }?.localToWindow(down.position) ?: down.position
    val startExpandDragX = ctx.expandDragX.value
    val startMiniPx = ctx.side.value * ctx.maxMiniPx
    val startDismissY = ctx.dismissY.value

    var axis = 0
    var dragPosX = startExpandDragX
    var miniPosPx = startMiniPx
    var dragDownY = startDismissY
    var finished = false
    ctx.onCancelJob()

    try {
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            val curWindow = ctx.readCoords()?.takeIf { it.isAttached }?.localToWindow(change.position) ?: change.position
            val totalDx = curWindow.x - startWindow.x
            val totalDy = curWindow.y - startWindow.y

            if (!change.pressed) {
                finished = true
                finishPlayerGesture(
                    axis = axis,
                    dragPosX = dragPosX,
                    miniPosPx = miniPosPx,
                    dragDownY = dragDownY,
                    ctx = ctx,
                )
                break
            }

            if (axis == 0) {
                if (change.isConsumed) break
                if (abs(totalDx) > ctx.touchSlop || abs(totalDy) > ctx.touchSlop) {
                    axis = when {
                        abs(totalDx) > abs(totalDy) -> 1
                        totalDy > 0f -> 2
                        else -> -1
                    }
                    if (axis == -1) break
                    change.consume()
                }
            }

            if (axis == 1) {
                change.consume()
                dragPosX = (startExpandDragX + totalDx).coerceIn(-ctx.maxExpandDragPx, ctx.maxExpandDragPx)
                miniPosPx = (startMiniPx + totalDx).coerceIn(0f, ctx.maxMiniPx)
                applyHorizontalDrag(dragPosX, miniPosPx, ctx)
            } else if (axis == 2) {
                change.consume()
                dragDownY = (startDismissY + totalDy).coerceAtLeast(0f)
                val targetY = dragDownY
                ctx.scope.launch { ctx.dismissY.snapTo(targetY) }
            }
        }
    } finally {
        if (!finished && axis != 0 && axis != -1) {
            finishPlayerGesture(
                axis = axis,
                dragPosX = dragPosX,
                miniPosPx = miniPosPx,
                dragDownY = dragDownY,
                ctx = ctx,
            )
        }
    }
}

private fun applyHorizontalDrag(dragPosX: Float, miniPosPx: Float, ctx: PlayerGestureContext) {
    ctx.scope.launch {
        if (ctx.isExpanded) {
            ctx.expandDragX.snapTo(dragPosX)
        } else if (ctx.maxMiniPx > 0f) {
            ctx.side.snapTo((miniPosPx / ctx.maxMiniPx).coerceIn(0f, 1f))
        }
    }
}

private fun finishPlayerGesture(
    axis: Int,
    dragPosX: Float,
    miniPosPx: Float,
    dragDownY: Float,
    ctx: PlayerGestureContext,
) {
    when (axis) {
        1 -> {
            if (ctx.isExpanded) {
                when {
                    dragPosX < -ctx.dockThresholdPx -> ctx.onDockChange(MiniPlayerDock.Left)
                    dragPosX > ctx.dockThresholdPx -> ctx.onDockChange(MiniPlayerDock.Right)
                    else -> ctx.onAssignJob(
                        ctx.scope.launch {
                            ctx.expandDragX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            )
                        },
                    )
                }
            } else {
                val nextDock = when {
                    ctx.dock == MiniPlayerDock.Left && miniPosPx > ctx.flipThresholdPx -> MiniPlayerDock.Right
                    ctx.dock == MiniPlayerDock.Right && miniPosPx < ctx.maxMiniPx - ctx.flipThresholdPx -> MiniPlayerDock.Left
                    else -> ctx.dock
                }
                if (nextDock != ctx.dock) {
                    ctx.onDockChange(nextDock)
                } else {
                    val restSide = if (ctx.dock == MiniPlayerDock.Right) 1f else 0f
                    ctx.onAssignJob(
                        ctx.scope.launch {
                            ctx.side.animateTo(
                                targetValue = restSide,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            )
                        },
                    )
                }
            }
        }

        2 -> {
            if (dragDownY > ctx.dismissThresholdPx) {
                val targetSession = ctx.sessionId
                ctx.onAssignJob(
                    ctx.scope.launch {
                        val targetDistance = maxOf(ctx.dismissTargetPx, dragDownY + 80f)
                        ctx.dismissY.animateTo(
                            targetValue = targetDistance,
                            animationSpec = tween(durationMillis = 170, easing = FastOutLinearInEasing),
                        )
                        ctx.controller.stopAndClose(targetSession)
                    },
                )
            } else {
                ctx.onAssignJob(
                    ctx.scope.launch {
                        ctx.dismissY.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun PersistentArtworkTile(
    state: AudioPlaybackState,
    containerWidth: Dp,
    containerHeight: Dp,
    morphFraction: Float,
    pausedOverlayAlpha: Float,
    containerColor: Color,
) {
    val colorScheme = MaterialTheme.colorScheme
    val artSize = lerp(48.dp, 50.dp, morphFraction)
    val centerX = ((containerWidth - artSize) / 2f).coerceAtLeast(0.dp)
    val centerY = ((containerHeight - artSize) / 2f).coerceAtLeast(0.dp)
    val artX = lerp(16.dp, centerX, morphFraction)
    val artY = lerp(12.dp, centerY, morphFraction)
    val artCorner = lerp(12.dp, 25.dp, morphFraction)

    Box(
        modifier = Modifier
            .offset { IntOffset(artX.roundToPx(), artY.roundToPx()) }
            .size(artSize)
            .clip(RoundedCornerShape(artCorner))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        if (state.track.albumArt != null) {
            Image(
                bitmap = state.track.albumArt.asImageBitmap(),
                contentDescription = "Album art",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
        }

        if (pausedOverlayAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = pausedOverlayAlpha }
                    .background(Color.Black.copy(alpha = 0.42f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Paused",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniProgressRing(
    progress: Float,
    activeColor: Color,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f)
    Canvas(modifier = modifier) {
        val strokePx = 3.dp.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx),
        )
        drawArc(
            color = activeColor,
            startAngle = -90f,
            sweepAngle = 360f * progress,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun ExpandedControlsPanel(
    state: AudioPlaybackState,
    controller: AudioPlayerController,
    activeColor: Color,
    controlContainerColor: Color,
    isScrubbing: Boolean,
    scrubPosMs: Int,
    onScrubStart: () -> Unit,
    onScrub: (Int) -> Unit,
    onScrubEnd: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val lyrics = state.track.lyrics
    val hasLyrics = lyrics.isNotEmpty()
    val lyricsLookupPos = if (isScrubbing) scrubPosMs.toLong() else (state.positionMs + LYRICS_SYNC_LEAD_MS)
    val lyricDisplayState = rememberLyricDisplayState(state.track.path, lyrics, lyricsLookupPos)

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(modifier = Modifier.size(48.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 8.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                val displayTitle = state.track.title ?: state.track.name
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    color = colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 1200),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                        .height(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val displaySubtitle = state.track.artist?.takeIf { it.isNotBlank() } ?: "Unknown artist"
                    Text(
                        text = displaySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 1200),
                    )

                    androidx.compose.animation.AnimatedVisibility(
                        visible = isScrubbing,
                        enter = fadeIn(animationSpec = tween(120)),
                        exit = fadeOut(animationSpec = tween(120)),
                    ) {
                        val clamped = if (state.durationMs > 0) scrubPosMs.coerceIn(0, state.durationMs) else scrubPosMs.coerceAtLeast(0)
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color.Black.copy(alpha = 0.85f),
                        ) {
                            Text(
                                text = formatScrubBadgeTime(clamped),
                                color = Color.White,
                                fontSize = 12.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = FontFamily.Monospace,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = controller::previous,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = if (state.hasPrevious) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.38f),
                        modifier = Modifier.size(24.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(controlContainerColor)
                        .clickable(onClick = controller::togglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = colorScheme.onSurface,
                        modifier = Modifier.size(24.dp),
                    )
                }

                IconButton(
                    onClick = controller::next,
                    enabled = state.hasNext,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = if (state.hasNext) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.38f),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        if (hasLyrics) {
            LyricsTickerRow(lyricDisplayState = lyricDisplayState)
        }

        WavyScrubberBar(
            durationMs = state.durationMs,
            positionMs = if (isScrubbing) scrubPosMs else state.positionMs,
            isPlaying = state.isPlaying,
            isScrubbing = isScrubbing,
            activeColor = activeColor,
            onScrubStart = onScrubStart,
            onScrub = onScrub,
            onScrubEnd = onScrubEnd,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp)
                .height(24.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val currentTimestamp = formatAudioTimestamp(if (isScrubbing) scrubPosMs else state.positionMs)
            val durationTimestamp = if (state.durationMs > 0) formatAudioTimestamp(state.durationMs) else "--:--"

            Text(
                text = currentTimestamp,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isScrubbing) FontWeight.Medium else FontWeight.Normal,
                    fontFeatureSettings = "tnum",
                ),
                color = if (isScrubbing) colorScheme.primary else colorScheme.onSurfaceVariant,
            )

            Text(
                text = durationTimestamp,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun rememberLyricDisplayState(
    trackPath: String,
    lyrics: List<dev.neroices.zibzip.audio.LyricLine>,
    lyricsLookupPos: Long,
): LyricDisplayState {
    val activeLyricIndex = remember(trackPath, lyrics, lyricsLookupPos) {
        if (lyrics.isEmpty()) -1
        else lyrics.indexOfLast { it.timestampMs <= lyricsLookupPos }
    }
    return remember(trackPath, lyrics, lyricsLookupPos) {
        if (lyrics.isEmpty() || activeLyricIndex == -1) {
            LyricDisplayState(id = -1, text = "", isIdle = true, anchorTimeMs = 0L)
        } else {
            val currentLyric = lyrics[activeLyricIndex]
            val rawText = currentLyric.text.trim()
            val nextLyric = lyrics.getOrNull(activeLyricIndex + 1)
            val elapsed = lyricsLookupPos - currentLyric.timestampMs
            val isInterlude = when {
                rawText.isEmpty() -> true
                nextLyric != null -> nextLyric.timestampMs - currentLyric.timestampMs >= 9_000 && elapsed >= 6_500
                else -> elapsed >= 7_000
            }
            if (isInterlude) {
                val anchor = if (rawText.isEmpty()) currentLyric.timestampMs else currentLyric.timestampMs + 6_500L
                LyricDisplayState(id = 10_000 + activeLyricIndex, text = "", isIdle = true, anchorTimeMs = anchor)
            } else {
                LyricDisplayState(id = activeLyricIndex, text = rawText, isIdle = false, anchorTimeMs = currentLyric.timestampMs)
            }
        }
    }
}

@Composable
private fun LyricsTickerRow(lyricDisplayState: LyricDisplayState) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp)
            .height(20.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        AnimatedContent(
            targetState = lyricDisplayState,
            transitionSpec = {
                val isForward = targetState.anchorTimeMs >= initialState.anchorTimeMs
                if (isForward) {
                    (slideInVertically(animationSpec = tween(170, easing = FastOutSlowInEasing)) { h -> h } +
                        fadeIn(animationSpec = tween(130)))
                        .togetherWith(
                            slideOutVertically(animationSpec = tween(170, easing = FastOutSlowInEasing)) { h -> -h } +
                                fadeOut(animationSpec = tween(130)),
                        )
                } else {
                    (slideInVertically(animationSpec = tween(170, easing = FastOutSlowInEasing)) { h -> -h } +
                        fadeIn(animationSpec = tween(130)))
                        .togetherWith(
                            slideOutVertically(animationSpec = tween(170, easing = FastOutSlowInEasing)) { h -> h } +
                                fadeOut(animationSpec = tween(130)),
                        )
                }
            },
            label = "lyrics_scroll",
        ) { displayState ->
            if (displayState.isIdle) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "•••",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.5.sp,
                        ),
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = displayState.text,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .fillMaxWidth()
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            repeatDelayMillis = 1200,
                            initialDelayMillis = 800,
                            velocity = 32.dp,
                        ),
                )
            }
        }
    }
}

private fun formatScrubBadgeTime(ms: Int): String {
    val totalSec = ms / 1000
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private fun formatAudioTimestamp(ms: Int): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
    }
}

@Composable
private fun WavyScrubberBar(
    durationMs: Int,
    positionMs: Int,
    isPlaying: Boolean,
    isScrubbing: Boolean,
    activeColor: Color,
    onScrubStart: () -> Unit,
    onScrub: (Int) -> Unit,
    onScrubEnd: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current

    val progressFraction = if (durationMs > 0) {
        (positionMs.toDouble() / durationMs.toDouble()).coerceIn(0.0, 1.0).toFloat()
    } else 0f

    val animatedActiveColor by animateColorAsState(
        targetValue = activeColor,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "active_color",
    )
    val trackColor = animatedActiveColor.copy(alpha = 0.28f)

    val infiniteTransition = rememberInfiniteTransition(label = "wave_phase")
    val phaseFraction by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    val targetAmplitude = if (isPlaying && !isScrubbing && durationMs > 0) with(density) { 4.2.dp.toPx() } else 0f
    val animatedAmplitude by animateFloatAsState(
        targetValue = targetAmplitude,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessLow,
        ),
        label = "wave_amplitude",
    )

    val thumbHeight by animateFloatAsState(
        targetValue = if (isScrubbing) with(density) { 18.dp.toPx() } else with(density) { 14.dp.toPx() },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "thumb_height",
    )
    val thumbWidth by animateFloatAsState(
        targetValue = if (isScrubbing) with(density) { 5.dp.toPx() } else with(density) { 3.5.dp.toPx() },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "thumb_width",
    )

    val waveLengthPx = with(density) { 22.dp.toPx() }
    val strokeWidthPx = with(density) { 3.5.dp.toPx() }

    Box(
        modifier = modifier
            .pointerInput(durationMs) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val width = size.width.toDouble()
                    fun calculateMs(x: Float): Int {
                        if (width <= 0.0 || durationMs <= 0) return 0
                        val fraction = (x.toDouble() / width).coerceIn(0.0, 1.0)
                        return (fraction * durationMs.toDouble()).roundToInt()
                    }

                    onScrubStart()
                    var currentMs = calculateMs(down.position.x)
                    onScrub(currentMs)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            onScrubEnd(currentMs)
                            break
                        }
                        if (change.position.x != change.previousPosition.x) {
                            change.consume()
                            currentMs = calculateMs(change.position.x)
                            onScrub(currentMs)
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerY = size.height / 2f
            val activeWidth = (size.width * progressFraction).coerceIn(0f, size.width)

            if (activeWidth < size.width) {
                drawLine(
                    color = trackColor,
                    start = Offset(activeWidth, centerY),
                    end = Offset(size.width, centerY),
                    strokeWidth = strokeWidthPx,
                    cap = StrokeCap.Round,
                )
            }

            if (activeWidth > 0f) {
                val path = Path()
                val phaseOffset = phaseFraction * waveLengthPx
                val waveStart = -phaseOffset - waveLengthPx
                val waveEnd = activeWidth + waveLengthPx
                val dist = waveLengthPx / 2f

                path.moveTo(waveStart, centerY)
                var currentX = waveStart
                var waveSign = 1f
                val initialLead = (currentX / waveLengthPx).coerceIn(0f, 1f)
                var currentAmp = initialLead * animatedAmplitude * waveSign

                while (currentX < waveEnd) {
                    waveSign = -waveSign
                    val nextX = currentX + dist
                    val midX = currentX + dist / 2f
                    val leadIn = (nextX / waveLengthPx).coerceIn(0f, 1f)
                    val nextAmp = leadIn * animatedAmplitude * waveSign

                    path.cubicTo(
                        midX,
                        centerY + currentAmp,
                        midX,
                        centerY + nextAmp,
                        nextX,
                        centerY + nextAmp,
                    )
                    currentAmp = nextAmp
                    currentX = nextX
                }

                clipRect(left = 0f, top = 0f, right = activeWidth, bottom = size.height) {
                    drawPath(
                        path = path,
                        color = animatedActiveColor,
                        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round),
                    )
                }
            }

            drawLine(
                color = animatedActiveColor,
                start = Offset(activeWidth, centerY - thumbHeight / 2f),
                end = Offset(activeWidth, centerY + thumbHeight / 2f),
                strokeWidth = thumbWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

private data class LyricDisplayState(
    val id: Int,
    val text: String,
    val isIdle: Boolean,
    val anchorTimeMs: Long,
)

private const val LYRICS_SYNC_LEAD_MS = 150L
