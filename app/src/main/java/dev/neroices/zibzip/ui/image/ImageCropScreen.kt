package dev.neroices.zibzip.ui.image

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.R
import dev.neroices.zibzip.zibZipApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ImageCropArgs(val path: String, val rotation: Float = 0f)

internal const val CROP_CACHE_DIR = "crop"
private const val MIN_CROP_DP = 48f
private const val HANDLE_SLOP_DP = 24f

internal data class CropBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

internal enum class CropHandle(
    val movesLeft: Boolean = false,
    val movesTop: Boolean = false,
    val movesRight: Boolean = false,
    val movesBottom: Boolean = false,
) {
    TopLeft(movesLeft = true, movesTop = true),
    Top(movesTop = true),
    TopRight(movesTop = true, movesRight = true),
    Right(movesRight = true),
    BottomRight(movesRight = true, movesBottom = true),
    Bottom(movesBottom = true),
    BottomLeft(movesLeft = true, movesBottom = true),
    Left(movesLeft = true),
}

internal enum class CropPreset(val labelRes: Int) {
    Free(R.string.image_crop_preset_free),
    Original(R.string.image_crop_preset_original),
    Square(R.string.image_crop_preset_square),
    Landscape(R.string.image_crop_preset_landscape),
    Portrait(R.string.image_crop_preset_portrait),
    Wide(R.string.image_crop_preset_wide),
    Tall(R.string.image_crop_preset_tall),
    ;

    fun ratio(imageAspect: Float): Float? = when (this) {
        Free -> null
        Original -> imageAspect.takeIf { it > 0f }
        Square -> 1f
        Landscape -> 4f / 3f
        Portrait -> 3f / 4f
        Wide -> 16f / 9f
        Tall -> 9f / 16f
    }
}

internal enum class CropDragMode(val labelRes: Int) {
    Box(R.string.image_crop_mode_box),
    Pan(R.string.image_crop_mode_pan),
}

/** Scale that makes the whole bitmap fit inside the viewport. */
internal fun containScale(bitmapW: Int, bitmapH: Int, viewportW: Int, viewportH: Int): Float {
    if (bitmapW <= 0 || bitmapH <= 0 || viewportW <= 0 || viewportH <= 0) return 1f
    return min(viewportW.toFloat() / bitmapW, viewportH.toFloat() / bitmapH)
}

/** Where the bitmap is drawn on screen. */
internal fun imageRect(
    viewportW: Int,
    viewportH: Int,
    bitmapW: Int,
    bitmapH: Int,
    drawScale: Float,
    offset: Offset,
): Rect {
    val width = bitmapW * drawScale
    val height = bitmapH * drawScale
    val left = viewportW / 2f + offset.x - width / 2f
    val top = viewportH / 2f + offset.y - height / 2f
    return Rect(left, top, left + width, top + height)
}

/** Shifts [offset] so the drawn image still covers [crop]. */
internal fun clampOffset(
    offset: Offset,
    viewportW: Int,
    viewportH: Int,
    bitmapW: Int,
    bitmapH: Int,
    drawScale: Float,
    crop: Rect,
): Offset {
    if (viewportW <= 0 || viewportH <= 0 || drawScale <= 0f) return Offset.Zero
    val halfW = bitmapW * drawScale / 2f
    val halfH = bitmapH * drawScale / 2f
    val centerX = crop.center.x - viewportW / 2f
    val centerY = crop.center.y - viewportH / 2f
    // Float rounding can collapse a range to zero, so clamp the range itself.
    val rangeX = (halfW - crop.width / 2f).coerceAtLeast(0f)
    val rangeY = (halfH - crop.height / 2f).coerceAtLeast(0f)
    return Offset(
        offset.x.coerceIn(centerX - rangeX, centerX + rangeX),
        offset.y.coerceIn(centerY - rangeY, centerY + rangeY),
    )
}

/** Maps a screen-space crop rectangle to bitmap pixels. */
internal fun cropBounds(
    bitmapW: Int,
    bitmapH: Int,
    viewportW: Int,
    viewportH: Int,
    drawScale: Float,
    offset: Offset,
    crop: Rect,
): CropBounds {
    if (bitmapW <= 0 || bitmapH <= 0 || drawScale <= 0f) return CropBounds(0, 0, 1, 1)
    val image = imageRect(viewportW, viewportH, bitmapW, bitmapH, drawScale, offset)
    val left = ((crop.left - image.left) / drawScale).roundToInt().coerceIn(0, bitmapW - 1)
    val top = ((crop.top - image.top) / drawScale).roundToInt().coerceIn(0, bitmapH - 1)
    val right = ((crop.right - image.left) / drawScale).roundToInt().coerceIn(left + 1, bitmapW)
    val bottom = ((crop.bottom - image.top) / drawScale).roundToInt().coerceIn(top + 1, bitmapH)
    return CropBounds(left, top, right, bottom)
}

/** Largest centred rectangle with [aspect] that fits in [bounds]. */
internal fun fitAspect(bounds: Rect, aspect: Float?): Rect {
    if (aspect == null || aspect <= 0f || bounds.width <= 0f || bounds.height <= 0f) return bounds
    val width = min(bounds.width, bounds.height * aspect)
    val height = width / aspect
    return Rect(
        bounds.center.x - width / 2f,
        bounds.center.y - height / 2f,
        bounds.center.x + width / 2f,
        bounds.center.y + height / 2f,
    )
}

/** Starting box: the image's own aspect ratio inside most of the viewport. */
internal fun initialCrop(viewportW: Int, viewportH: Int, bitmapW: Int, bitmapH: Int): Rect {
    if (viewportW <= 0 || viewportH <= 0 || bitmapW <= 0 || bitmapH <= 0) return Rect.Zero
    val margin = 0.06f
    val bounds = Rect(
        viewportW * margin,
        viewportH * margin,
        viewportW * (1f - margin),
        viewportH * (1f - margin),
    )
    return fitAspect(bounds, bitmapW.toFloat() / bitmapH)
}

internal fun clampRect(rect: Rect, bounds: Rect): Rect {
    if (bounds.width <= 0f || bounds.height <= 0f) return Rect.Zero
    val width = rect.width.coerceAtMost(bounds.width)
    val height = rect.height.coerceAtMost(bounds.height)
    val left = rect.left.coerceIn(bounds.left, bounds.right - width)
    val top = rect.top.coerceIn(bounds.top, bounds.bottom - height)
    return Rect(left, top, left + width, top + height)
}

internal fun moveCrop(rect: Rect, delta: Offset, bounds: Rect): Rect {
    val dx = delta.x.coerceIn(min(bounds.left - rect.left, bounds.right - rect.right), max(bounds.left - rect.left, bounds.right - rect.right))
    val dy = delta.y.coerceIn(min(bounds.top - rect.top, bounds.bottom - rect.bottom), max(bounds.top - rect.top, bounds.bottom - rect.bottom))
    return Rect(rect.left + dx, rect.top + dy, rect.right + dx, rect.bottom + dy)
}

internal fun hitTest(rect: Rect, position: Offset, slop: Float): CropHandle? {
    val onLeft = abs(position.x - rect.left) <= slop
    val onRight = abs(position.x - rect.right) <= slop
    val onTop = abs(position.y - rect.top) <= slop
    val onBottom = abs(position.y - rect.bottom) <= slop
    val inX = position.x >= rect.left - slop && position.x <= rect.right + slop
    val inY = position.y >= rect.top - slop && position.y <= rect.bottom + slop
    return when {
        onLeft && onTop -> CropHandle.TopLeft
        onRight && onTop -> CropHandle.TopRight
        onLeft && onBottom -> CropHandle.BottomLeft
        onRight && onBottom -> CropHandle.BottomRight
        onLeft && inY -> CropHandle.Left
        onRight && inY -> CropHandle.Right
        onTop && inX -> CropHandle.Top
        onBottom && inX -> CropHandle.Bottom
        else -> null
    }
}

internal fun resizeCrop(
    rect: Rect,
    handle: CropHandle,
    delta: Offset,
    bounds: Rect,
    minSize: Float,
    aspect: Float?,
): Rect = if (aspect == null) {
    resizeCropFree(rect, handle, delta, bounds, minSize)
} else {
    resizeCropLocked(rect, handle, delta, bounds, minSize, aspect)
}

private fun resizeCropFree(rect: Rect, handle: CropHandle, delta: Offset, bounds: Rect, minSize: Float): Rect {
    var left = if (handle.movesLeft) rect.left + delta.x else rect.left
    var right = if (handle.movesRight) rect.right + delta.x else rect.right
    var top = if (handle.movesTop) rect.top + delta.y else rect.top
    var bottom = if (handle.movesBottom) rect.bottom + delta.y else rect.bottom

    if (handle.movesLeft) left = left.coerceIn(bounds.left, (right - minSize).coerceAtLeast(bounds.left))
    if (handle.movesRight) right = right.coerceIn((left + minSize).coerceAtMost(bounds.right), bounds.right)
    if (handle.movesTop) top = top.coerceIn(bounds.top, (bottom - minSize).coerceAtLeast(bounds.top))
    if (handle.movesBottom) bottom = bottom.coerceIn((top + minSize).coerceAtMost(bounds.bottom), bounds.bottom)
    return Rect(left, top, right, bottom)
}

private fun resizeCropLocked(
    rect: Rect,
    handle: CropHandle,
    delta: Offset,
    bounds: Rect,
    minSize: Float,
    aspect: Float,
): Rect {
    val dirX = when {
        handle.movesLeft -> -1
        handle.movesRight -> 1
        else -> 0
    }
    val dirY = when {
        handle.movesTop -> -1
        handle.movesBottom -> 1
        else -> 0
    }
    val anchorX = when (dirX) {
        -1 -> rect.right
        1 -> rect.left
        else -> rect.center.x
    }
    val anchorY = when (dirY) {
        -1 -> rect.bottom
        1 -> rect.top
        else -> rect.center.y
    }

    val wantedW = when {
        dirX != 0 -> rect.width + dirX * delta.x
        dirY != 0 -> (rect.height + dirY * delta.y) * aspect
        else -> rect.width
    }

    val maxWByX = when (dirX) {
        -1 -> anchorX - bounds.left
        1 -> bounds.right - anchorX
        else -> 2f * min(anchorX - bounds.left, bounds.right - anchorX)
    }
    val maxHByY = when (dirY) {
        -1 -> anchorY - bounds.top
        1 -> bounds.bottom - anchorY
        else -> 2f * min(anchorY - bounds.top, bounds.bottom - anchorY)
    }
    val maxW = min(maxWByX, maxHByY * aspect).coerceAtLeast(1f)
    val minW = min(max(minSize, minSize * aspect), maxW)
    val width = wantedW.coerceIn(minW, maxW)
    val height = width / aspect
    val left = when (dirX) {
        -1 -> anchorX - width
        1 -> anchorX
        else -> anchorX - width / 2f
    }
    val top = when (dirY) {
        -1 -> anchorY - height
        1 -> anchorY
        else -> anchorY - height / 2f
    }
    return Rect(left, top, left + width, top + height)
}

@Composable
fun ImageCropScreen(
    path: String,
    rotation: Float,
    onCancel: () -> Unit,
    onCropped: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cropFailedMessage = stringResource(R.string.image_crop_failed)
    val minCropSide = with(LocalDensity.current) { MIN_CROP_DP.dp.toPx() }

    var bitmap by remember(path, rotation) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(path, rotation) { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember(path) { mutableFloatStateOf(1f) }
    var offset by remember(path) { mutableStateOf(Offset.Zero) }
    var crop by remember(path, rotation) { mutableStateOf<Rect?>(null) }
    var preset by remember(path, rotation) { mutableStateOf(CropPreset.Original) }
    var dragMode by remember { mutableStateOf(CropDragMode.Box) }
    var hoverCursor by remember { mutableStateOf(PointerIcon.Default) }

    LaunchedEffect(path, rotation) {
        loading = true
        val software = ImageLoader.loadBitmap(path, 2560, 2560)?.copy(Bitmap.Config.ARGB_8888, false)
        bitmap = software?.let { if (rotation % 360f == 0f) it else it.rotated(rotation) }
        zoom = 1f
        offset = Offset.Zero
        crop = null
        preset = CropPreset.Original
        loading = false
    }

    BackHandler(enabled = !saving) { onCancel() }

    val bmp = bitmap
    val imageAspect = if (bmp != null) bmp.width.toFloat() / bmp.height else 1f
    val viewportRect = remember(viewport) { Rect(0f, 0f, viewport.width.toFloat(), viewport.height.toFloat()) }
    val defaultCrop = remember(bmp, viewport) {
        bmp?.let { initialCrop(viewport.width, viewport.height, it.width, it.height) }
    }
    val activeCrop = (crop ?: defaultCrop)?.let { clampRect(it, viewportRect) }
    val drawScale = bmp?.let { containScale(it.width, it.height, viewport.width, viewport.height) * zoom } ?: 1f
    val clamped = if (bmp != null && activeCrop != null) {
        clampOffset(offset, viewport.width, viewport.height, bmp.width, bmp.height, drawScale, activeCrop)
    } else {
        Offset.Zero
    }

    val applyCrop: () -> Unit = {
        val source = bitmap
        val target = activeCrop
        if (source != null && target != null && target.width >= 1f && target.height >= 1f) {
            val bounds = cropBounds(
                bitmapW = source.width,
                bitmapH = source.height,
                viewportW = viewport.width,
                viewportH = viewport.height,
                drawScale = drawScale,
                offset = clamped,
                crop = target,
            )
            saving = true
            scope.launch {
                val output = withContext(Dispatchers.IO) {
                    runCatching { saveCrop(context.cacheDir, source, bounds) }.getOrNull()
                }
                saving = false
                if (output != null) onCropped(output.absolutePath) else context.zibZipApp.toast(cropFailedMessage)
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0A0A0C))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCancel, enabled = !saving) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = Color.White,
                )
            }
            Text(
                text = stringResource(R.string.image_crop_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
            TextButton(onClick = applyCrop, enabled = bmp != null && !loading && !saving) {
                Text(stringResource(R.string.action_done), color = Color.White)
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .onSizeChanged { viewport = it }
                    .pointerHoverIcon(hoverCursor)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type != PointerEventType.Move) continue
                                val position = event.changes.firstOrNull()?.position ?: continue
                                val current = crop ?: defaultCropAt(bitmap, viewport) ?: continue
                                val box = clampRect(current, viewportBox(viewport))
                                hoverCursor = when {
                                    hitTest(box, position, HANDLE_SLOP_DP.dp.toPx()) != null -> PointerIcon.Crosshair
                                    else -> PointerIcon.Hand
                                }
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type != PointerEventType.Scroll) continue
                                val scroll = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                if (scroll == 0f) continue
                                val box = (crop ?: defaultCropAt(bitmap, viewport) ?: continue)
                                    .let { clampRect(it, viewportBox(viewport)) }
                                val source = bitmap ?: continue
                                val nextZoom = (zoom * if (scroll < 0f) 1.1f else 1f / 1.1f).coerceIn(1f, 6f)
                                val nextScale = containScale(source.width, source.height, viewport.width, viewport.height) * nextZoom
                                val nextOffset = clampOffset(
                                    offset, viewport.width, viewport.height, source.width, source.height, nextScale, box,
                                )
                                val imageBounds = imageRect(
                                    viewport.width, viewport.height, source.width, source.height, nextScale, nextOffset,
                                ).intersect(viewportBox(viewport))
                                zoom = nextZoom
                                offset = nextOffset
                                crop?.let { crop = clampRect(it, imageBounds) }
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val source = bitmap ?: return@awaitEachGesture
                            val view = viewport
                            if (view.width <= 0 || view.height <= 0) return@awaitEachGesture
                            val slop = HANDLE_SLOP_DP.dp.toPx()
                            val initial = crop ?: initialCrop(view.width, view.height, source.width, source.height)
                            val startScale = containScale(source.width, source.height, view.width, view.height) * zoom
                            val startOffset = clampOffset(
                                offset, view.width, view.height, source.width, source.height, startScale, initial,
                            )
                            val bounds = imageRect(
                                viewportW = view.width,
                                viewportH = view.height,
                                bitmapW = source.width,
                                bitmapH = source.height,
                                drawScale = startScale,
                                offset = startOffset,
                            ).intersect(viewportBox(view))
                            var working = clampRect(initial, bounds)
                            val handle = hitTest(working, down.position, slop)
                            val inside = working.contains(down.position)
                            val lockedAspect = preset.ratio(imageAspectOf(source))
                            var activity = dragActivityFor(handle, inside, dragMode)
                            var lastCentroid = Offset.Unspecified
                            var lastDistance = 0f
                            var transformed = false
                            var panOffset = startOffset

                            do {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.size >= 2) {
                                    transformed = true
                                    val a = pressed[0].position
                                    val b = pressed[1].position
                                    val centroid = (a + b) / 2f
                                    val distance = (a - b).getDistance()
                                    if (lastDistance > 0f && lastCentroid != Offset.Unspecified) {
                                        val nextZoom = (zoom * (distance / lastDistance)).coerceIn(1f, 6f)
                                        val nextScale = containScale(source.width, source.height, view.width, view.height) * nextZoom
                                        val nextOffset = clampOffset(
                                            offset + (centroid - lastCentroid),
                                            view.width, view.height, source.width, source.height, nextScale, working,
                                        )
                                        val imageBounds = imageRect(
                                            view.width, view.height, source.width, source.height, nextScale, nextOffset,
                                        ).intersect(viewportBox(view))
                                        offset = nextOffset
                                        zoom = nextZoom
                                        working = clampRect(working, imageBounds)
                                        crop = working
                                    }
                                    lastCentroid = centroid
                                    lastDistance = distance
                                } else if (pressed.size == 1 && !transformed) {
                                    val change = pressed.first()
                                    val delta = change.position - change.previousPosition
                                    if (delta != Offset.Zero) {
                                        when (val current = activity) {
                                            DragActivity.Move -> {
                                                working = moveCrop(working, delta, bounds)
                                                crop = working
                                            }
                                            is DragActivity.Resize -> {
                                                working = resizeCrop(working, current.handle, delta, bounds, minCropSide, lockedAspect)
                                                crop = working
                                            }
                                            DragActivity.Pan -> {
                                                val scale = containScale(source.width, source.height, view.width, view.height) * zoom
                                                panOffset = clampOffset(
                                                    panOffset + delta,
                                                    view.width, view.height, source.width, source.height, scale, working,
                                                )
                                                offset = panOffset
                                            }
                                        }
                                        change.consume()
                                    }
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    },
            ) {
                val source = bmp
                if (source != null) {
                    val drawW = source.width * drawScale
                    val drawH = source.height * drawScale
                    val centerX = size.width / 2f + clamped.x
                    val centerY = size.height / 2f + clamped.y
                    drawImage(
                        image = source.asImageBitmap(),
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(source.width, source.height),
                        dstOffset = IntOffset((centerX - drawW / 2f).roundToInt(), (centerY - drawH / 2f).roundToInt()),
                        dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
                        filterQuality = FilterQuality.Medium,
                    )
                }
                val box = activeCrop
                if (box != null && box.width > 0f && box.height > 0f) {
                    val dim = Color.Black.copy(alpha = 0.55f)
                    drawRect(dim, Offset.Zero, Size(size.width, box.top))
                    drawRect(dim, Offset(0f, box.bottom), Size(size.width, size.height - box.bottom))
                    drawRect(dim, Offset(0f, box.top), Size(box.left, box.height))
                    drawRect(dim, Offset(box.right, box.top), Size(size.width - box.right, box.height))
                    val gridColor = Color.White.copy(alpha = 0.45f)
                    val gridStroke = 1.dp.toPx()
                    for (i in 1..2) {
                        val x = box.left + box.width * i / 3f
                        drawLine(gridColor, Offset(x, box.top), Offset(x, box.bottom), gridStroke)
                        val y = box.top + box.height * i / 3f
                        drawLine(gridColor, Offset(box.left, y), Offset(box.right, y), gridStroke)
                    }
                    drawRect(Color.White, box.topLeft, box.size, style = Stroke(width = 2.dp.toPx()))

                    val stroke = 3.dp.toPx()
                    val arm = 20.dp.toPx()
                    fun corner(point: Offset, dx: Float, dy: Float) {
                        drawLine(Color.White, point, Offset(point.x + dx * arm, point.y), strokeWidth = stroke)
                        drawLine(Color.White, point, Offset(point.x, point.y + dy * arm), strokeWidth = stroke)
                    }
                    corner(Offset(box.left, box.top), 1f, 1f)
                    corner(Offset(box.right, box.top), -1f, 1f)
                    corner(Offset(box.left, box.bottom), 1f, -1f)
                    corner(Offset(box.right, box.bottom), -1f, -1f)

                    val dotRadius = 7.dp.toPx()
                    val dotOutline = 1.5.dp.toPx()
                    listOf(
                        Offset(box.left, box.top),
                        Offset(box.right, box.top),
                        Offset(box.left, box.bottom),
                        Offset(box.right, box.bottom),
                    ).forEach { point ->
                        drawCircle(Color.White, radius = dotRadius, center = point)
                        drawCircle(
                            color = Color(0x990A0A0C),
                            radius = dotRadius,
                            center = point,
                            style = Stroke(width = dotOutline),
                        )
                    }

                    val tick = 16.dp.toPx()
                    drawLine(Color.White, Offset(box.center.x - tick / 2f, box.top), Offset(box.center.x + tick / 2f, box.top), stroke)
                    drawLine(Color.White, Offset(box.center.x - tick / 2f, box.bottom), Offset(box.center.x + tick / 2f, box.bottom), stroke)
                    drawLine(Color.White, Offset(box.left, box.center.y - tick / 2f), Offset(box.left, box.center.y + tick / 2f), stroke)
                    drawLine(Color.White, Offset(box.right, box.center.y - tick / 2f), Offset(box.right, box.center.y + tick / 2f), stroke)
                }
            }

            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // The crop screen is always dark, so the chips can't use the app theme's colors.
            val chipColors = FilterChipDefaults.filterChipColors(
                containerColor = Color.White.copy(alpha = 0.08f),
                labelColor = Color.White.copy(alpha = 0.85f),
                selectedContainerColor = Color.White,
                selectedLabelColor = Color(0xFF0A0A0C),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CropPreset.entries.forEach { option ->
                    FilterChip(
                        selected = preset == option,
                        onClick = {
                            preset = option
                            val bounds = activeCrop ?: viewportRect
                            val imageBounds = if (bmp != null) {
                                imageRect(
                                    viewportW = viewport.width,
                                    viewportH = viewport.height,
                                    bitmapW = bmp.width,
                                    bitmapH = bmp.height,
                                    drawScale = drawScale,
                                    offset = clamped,
                                ).intersect(viewportRect)
                            } else {
                                viewportRect
                            }
                            crop = clampRect(fitAspect(bounds, option.ratio(imageAspect)), imageBounds)
                        },
                        label = { Text(stringResource(option.labelRes)) },
                        colors = chipColors,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CropDragMode.entries.forEach { option ->
                    FilterChip(
                        selected = dragMode == option,
                        onClick = { dragMode = option },
                        label = { Text(stringResource(option.labelRes)) },
                        colors = chipColors,
                    )
                }
            }
        }
    }
}

internal sealed interface DragActivity {
    data object Move : DragActivity
    data object Pan : DragActivity
    data class Resize(val handle: CropHandle) : DragActivity
}

internal fun dragActivityFor(handle: CropHandle?, inside: Boolean, mode: CropDragMode): DragActivity = when {
    handle != null -> DragActivity.Resize(handle)
    inside && mode == CropDragMode.Box -> DragActivity.Move
    else -> DragActivity.Pan
}

private fun viewportBox(viewport: IntSize): Rect =
    Rect(0f, 0f, viewport.width.toFloat(), viewport.height.toFloat())

private fun defaultCropAt(bitmap: Bitmap?, viewport: IntSize): Rect? {
    val source = bitmap ?: return null
    if (viewport.width <= 0 || viewport.height <= 0) return null
    return initialCrop(viewport.width, viewport.height, source.width, source.height)
}

private fun imageAspectOf(bitmap: Bitmap): Float =
    if (bitmap.height > 0) bitmap.width.toFloat() / bitmap.height else 1f

private fun Bitmap.rotated(degrees: Float): Bitmap {
    val matrix = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

private fun saveCrop(cacheDir: File, source: Bitmap, bounds: CropBounds): File {
    val cropped = Bitmap.createBitmap(source, bounds.left, bounds.top, bounds.width, bounds.height)
    val dir = File(cacheDir, CROP_CACHE_DIR).apply { mkdirs() }
    val file = File(dir, "crop_${System.currentTimeMillis()}.jpg")
    val opaque = if (cropped.hasAlpha()) {
        Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888).also { copy ->
            AndroidCanvas(copy).apply {
                drawColor(AndroidColor.WHITE)
                drawBitmap(cropped, 0f, 0f, null)
            }
        }
    } else {
        cropped
    }
    file.outputStream().use { output ->
        opaque.compress(Bitmap.CompressFormat.JPEG, 95, output)
    }
    return file
}
