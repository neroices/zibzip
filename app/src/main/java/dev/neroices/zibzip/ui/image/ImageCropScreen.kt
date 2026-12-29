package dev.neroices.zibzip.ui.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.media.MediaScannerConnection
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.ImageEditRecord
import dev.neroices.zibzip.data.NormalizedCropRect
import dev.neroices.zibzip.domain.ProtectedStoragePaths
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.components.ThumbnailLoader
import dev.neroices.zibzip.zibZipApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ImageCropArgs(val path: String, val rotation: Float = 0f)

sealed interface ImageCropResult {
    data class Overwritten(val path: String) : ImageCropResult
    data class SavedCopy(val path: String, val displayName: String) : ImageCropResult
    data class Restored(val path: String) : ImageCropResult
}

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
    onCropped: (ImageCropResult) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cropFailedMessage = stringResource(R.string.image_crop_failed)
    val restoreFailedMessage = stringResource(R.string.image_restore_failed)
    val minCropSide = with(LocalDensity.current) { MIN_CROP_DP.dp.toPx() }
    val targetFile = remember(path) { File(path) }
    val history = remember(context) { context.zibZipApp.imageEditHistory }
    val canOverwrite = remember(path, context) { isWritableLocalImage(context, targetFile) }

    var existingRecord by remember(path) { mutableStateOf<ImageEditRecord?>(null) }
    var sourcePath by remember(path) { mutableStateOf(path) }
    var effectiveRotation by remember(path, rotation) { mutableFloatStateOf(rotation) }
    var bitmap by remember(path, rotation) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(path, rotation) { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var showSaveOptions by remember { mutableStateOf(false) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var pendingNormalizedCrop by remember { mutableStateOf<NormalizedCropRect?>(null) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember(path) { mutableFloatStateOf(1f) }
    var offset by remember(path) { mutableStateOf(Offset.Zero) }
    var crop by remember(path, rotation) { mutableStateOf<Rect?>(null) }
    var restoredPreviousCrop by remember(path, rotation) { mutableStateOf(false) }
    var preset by remember(path, rotation) { mutableStateOf(CropPreset.Original) }
    var dragMode by remember { mutableStateOf(CropDragMode.Box) }

    LaunchedEffect(path, rotation) {
        loading = true
        val record = withContext(Dispatchers.IO) { history.findRecord(targetFile) }
        val resolvedSource = if (record != null) history.backupFileFor(record).absolutePath else path
        val resolvedRotation = if (record != null) {
            ((record.rotationDegrees + rotation) % 360f + 360f) % 360f
        } else {
            ((rotation % 360f) + 360f) % 360f
        }
        val software = ImageLoader.loadBitmap(resolvedSource, 2560, 2560)?.copy(Bitmap.Config.ARGB_8888, false)
        existingRecord = record
        sourcePath = resolvedSource
        effectiveRotation = resolvedRotation
        bitmap = software?.let { if (resolvedRotation == 0f) it else it.rotated(resolvedRotation) }
        zoom = 1f
        offset = Offset.Zero
        crop = null
        restoredPreviousCrop = false
        preset = if (record != null) CropPreset.Free else CropPreset.Original
        loading = false
    }

    LaunchedEffect(bitmap, viewport, existingRecord, restoredPreviousCrop) {
        val source = bitmap ?: return@LaunchedEffect
        val record = existingRecord ?: return@LaunchedEffect
        if (restoredPreviousCrop || viewport.width <= 0 || viewport.height <= 0) return@LaunchedEffect
        if (rotation % 360f == 0f && record.cropRect.isValid()) {
            val baseScale = containScale(source.width, source.height, viewport.width, viewport.height)
            val rect = rectFromNormalized(
                norm = record.cropRect,
                bitmapW = source.width,
                bitmapH = source.height,
                viewportW = viewport.width,
                viewportH = viewport.height,
                drawScale = baseScale,
                offset = Offset.Zero,
            )
            crop = clampRect(rect, viewportBox(viewport))
        }
        restoredPreviousCrop = true
    }

    BackHandler(enabled = !saving && !showSaveOptions && !showRestoreConfirm) { onCancel() }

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

    val executeSave: (overwrite: Boolean, norm: NormalizedCropRect) -> Unit = { overwrite, norm ->
        saving = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (overwrite) {
                        saveCropOverwrite(
                            context = context,
                            sourceFile = File(sourcePath),
                            targetFile = targetFile,
                            norm = norm,
                            rotationDegrees = effectiveRotation,
                        )
                    } else {
                        saveCropAsCopy(
                            context = context,
                            sourceFile = File(sourcePath),
                            targetFile = targetFile,
                            canWriteSibling = canOverwrite,
                            norm = norm,
                            rotationDegrees = effectiveRotation,
                        )
                    }
                }.getOrNull()
            }
            saving = false
            if (result != null) {
                onCropped(result)
            } else {
                context.zibZipApp.toast(cropFailedMessage)
            }
        }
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
            val norm = normalizedCropRectOf(bounds, source.width, source.height)
            if (canOverwrite) {
                pendingNormalizedCrop = norm
                showSaveOptions = true
            } else {
                executeSave(false, norm)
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
            if (existingRecord != null) {
                IconButton(onClick = { showRestoreConfirm = true }, enabled = !loading && !saving) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = stringResource(R.string.image_restore_original),
                        tint = Color.White,
                    )
                }
            }
            TextButton(onClick = applyCrop, enabled = bmp != null && !loading && !saving) {
                Text(stringResource(R.string.action_done), color = Color.White)
            }
        }

        CropCanvasStage(
            bitmap = bmp,
            viewport = viewport,
            crop = crop,
            activeCrop = activeCrop,
            drawScale = drawScale,
            zoom = zoom,
            offset = offset,
            clamped = clamped,
            preset = preset,
            dragMode = dragMode,
            minCropSide = minCropSide,
            loading = loading,
            onViewportChange = { viewport = it },
            onCropChange = { crop = it },
            onZoomChange = { zoom = it },
            onOffsetChange = { offset = it },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )

        CropBottomControls(
            preset = preset,
            dragMode = dragMode,
            onSelectPreset = { option ->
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
            onSelectDragMode = { dragMode = it },
        )
    }

    val pendingNorm = pendingNormalizedCrop
    if (showSaveOptions && pendingNorm != null) {
        CropSaveOptionsSheet(
            onDismiss = {
                showSaveOptions = false
                pendingNormalizedCrop = null
            },
            onSaveOverwrite = {
                showSaveOptions = false
                pendingNormalizedCrop = null
                executeSave(true, pendingNorm)
            },
            onSaveCopy = {
                showSaveOptions = false
                pendingNormalizedCrop = null
                executeSave(false, pendingNorm)
            },
        )
    }

    val recordForRestore = existingRecord
    if (showRestoreConfirm && recordForRestore != null) {
        RestoreOriginalSheet(
            originalSize = recordForRestore.originalSize,
            onDismiss = { showRestoreConfirm = false },
            onConfirm = {
                showRestoreConfirm = false
                saving = true
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        val restored = history.restoreOriginal(targetFile)
                        if (restored) {
                            ImageLoader.invalidate(targetFile.absolutePath)
                            ThumbnailLoader.invalidate(targetFile.absolutePath)
                            MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), null, null)
                        }
                        restored
                    }
                    saving = false
                    if (ok) {
                        onCropped(ImageCropResult.Restored(targetFile.absolutePath))
                    } else {
                        context.zibZipApp.toast(restoreFailedMessage)
                    }
                }
            },
        )
    }
}

@Composable
private fun CropCanvasStage(
    bitmap: Bitmap?,
    viewport: IntSize,
    crop: Rect?,
    activeCrop: Rect?,
    drawScale: Float,
    zoom: Float,
    offset: Offset,
    clamped: Offset,
    preset: CropPreset,
    dragMode: CropDragMode,
    minCropSide: Float,
    loading: Boolean,
    onViewportChange: (IntSize) -> Unit,
    onCropChange: (Rect) -> Unit,
    onZoomChange: (Float) -> Unit,
    onOffsetChange: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    var hoverCursor by remember { mutableStateOf(PointerIcon.Default) }
    val latestBitmap by androidx.compose.runtime.rememberUpdatedState(bitmap)
    val latestViewport by androidx.compose.runtime.rememberUpdatedState(viewport)
    val latestCrop by androidx.compose.runtime.rememberUpdatedState(crop)
    val latestZoom by androidx.compose.runtime.rememberUpdatedState(zoom)
    val latestOffset by androidx.compose.runtime.rememberUpdatedState(offset)
    val latestPreset by androidx.compose.runtime.rememberUpdatedState(preset)
    val latestDragMode by androidx.compose.runtime.rememberUpdatedState(dragMode)

    Box(modifier = modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged(onViewportChange)
                .pointerHoverIcon(hoverCursor)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type != PointerEventType.Move) continue
                            val position = event.changes.firstOrNull()?.position ?: continue
                            val view = latestViewport
                            val current = latestCrop ?: defaultCropAt(latestBitmap, view) ?: continue
                            val box = clampRect(current, viewportBox(view))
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
                            val view = latestViewport
                            val source = latestBitmap ?: continue
                            val box = (latestCrop ?: defaultCropAt(source, view) ?: continue)
                                .let { clampRect(it, viewportBox(view)) }
                            val nextZoom = (latestZoom * if (scroll < 0f) 1.1f else 1f / 1.1f).coerceIn(1f, 6f)
                            val nextScale = containScale(source.width, source.height, view.width, view.height) * nextZoom
                            val nextOffset = clampOffset(
                                latestOffset, view.width, view.height, source.width, source.height, nextScale, box,
                            )
                            val imageBounds = imageRect(
                                view.width, view.height, source.width, source.height, nextScale, nextOffset,
                            ).intersect(viewportBox(view))
                            onZoomChange(nextZoom)
                            onOffsetChange(nextOffset)
                            latestCrop?.let { onCropChange(clampRect(it, imageBounds)) }
                        }
                    }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val source = latestBitmap ?: return@awaitEachGesture
                        val view = latestViewport
                        if (view.width <= 0 || view.height <= 0) return@awaitEachGesture
                        val slop = HANDLE_SLOP_DP.dp.toPx()
                        val initial = latestCrop ?: initialCrop(view.width, view.height, source.width, source.height)
                        val startScale = containScale(source.width, source.height, view.width, view.height) * latestZoom
                        val startOffset = clampOffset(
                            latestOffset, view.width, view.height, source.width, source.height, startScale, initial,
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
                        val lockedAspect = latestPreset.ratio(imageAspectOf(source))
                        val activity = dragActivityFor(handle, inside, latestDragMode)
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
                                    val nextZoom = (latestZoom * (distance / lastDistance)).coerceIn(1f, 6f)
                                    val nextScale = containScale(source.width, source.height, view.width, view.height) * nextZoom
                                    val nextOffset = clampOffset(
                                        latestOffset + (centroid - lastCentroid),
                                        view.width, view.height, source.width, source.height, nextScale, working,
                                    )
                                    val imageBounds = imageRect(
                                        view.width, view.height, source.width, source.height, nextScale, nextOffset,
                                    ).intersect(viewportBox(view))
                                    onOffsetChange(nextOffset)
                                    onZoomChange(nextZoom)
                                    working = clampRect(working, imageBounds)
                                    onCropChange(working)
                                }
                                lastCentroid = centroid
                                lastDistance = distance
                            } else if (pressed.size == 1 && !transformed) {
                                val change = pressed.first()
                                val delta = change.position - change.previousPosition
                                if (delta != Offset.Zero) {
                                    when (activity) {
                                        DragActivity.Move -> {
                                            working = moveCrop(working, delta, bounds)
                                            onCropChange(working)
                                        }
                                        is DragActivity.Resize -> {
                                            working = resizeCrop(working, activity.handle, delta, bounds, minCropSide, lockedAspect)
                                            onCropChange(working)
                                        }
                                        DragActivity.Pan -> {
                                            val scale = containScale(source.width, source.height, view.width, view.height) * latestZoom
                                            panOffset = clampOffset(
                                                panOffset + delta,
                                                view.width, view.height, source.width, source.height, scale, working,
                                            )
                                            onOffsetChange(panOffset)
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
            if (bitmap != null) {
                val drawW = bitmap.width * drawScale
                val drawH = bitmap.height * drawScale
                val centerX = size.width / 2f + clamped.x
                val centerY = size.height / 2f + clamped.y
                drawImage(
                    image = bitmap.asImageBitmap(),
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(bitmap.width, bitmap.height),
                    dstOffset = IntOffset((centerX - drawW / 2f).roundToInt(), (centerY - drawH / 2f).roundToInt()),
                    dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
                    filterQuality = FilterQuality.Medium,
                )
            }
            val box = activeCrop
            if (box != null && box.width > 0f && box.height > 0f) {
                drawCropOverlay(box)
            }
        }

        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun CropBottomControls(
    preset: CropPreset,
    dragMode: CropDragMode,
    onSelectPreset: (CropPreset) -> Unit,
    onSelectDragMode: (CropDragMode) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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
                    onClick = { onSelectPreset(option) },
                    label = { Text(stringResource(option.labelRes)) },
                    colors = chipColors,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CropDragMode.entries.forEach { option ->
                FilterChip(
                    selected = dragMode == option,
                    onClick = { onSelectDragMode(option) },
                    label = { Text(stringResource(option.labelRes)) },
                    colors = chipColors,
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCropOverlay(box: Rect) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CropSaveOptionsSheet(
    onDismiss: () -> Unit,
    onSaveOverwrite: () -> Unit,
    onSaveCopy: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    var hiding by remember { mutableStateOf(false) }
    val dismissAndThen: (() -> Unit) -> Unit = { action ->
        if (!hiding) {
            hiding = true
            scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 440.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = cs.surfaceContainerLow,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                width = 32.dp,
                height = 4.dp,
                color = cs.outlineVariant.copy(alpha = 0.7f),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.image_crop_save_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            CropActionSheetRow(
                icon = Icons.Rounded.Save,
                title = stringResource(R.string.image_crop_save),
                subtitle = stringResource(R.string.image_crop_save_overwrite_subtitle),
                onClick = { dismissAndThen(onSaveOverwrite) },
            )
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))
            CropActionSheetRow(
                icon = Icons.Rounded.FileCopy,
                title = stringResource(R.string.image_crop_save_copy),
                subtitle = stringResource(R.string.image_crop_save_copy_subtitle),
                onClick = { dismissAndThen(onSaveCopy) },
            )
            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = { dismissAndThen(onDismiss) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, cs.outlineVariant),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    }
}

@Composable
private fun CropActionSheetRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(vertical = 12.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = cs.primary,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RestoreOriginalSheet(
    originalSize: Long,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    var hiding by remember { mutableStateOf(false) }
    val dismissAndThen: (() -> Unit) -> Unit = { action ->
        if (!hiding) {
            hiding = true
            scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 440.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = cs.surfaceContainerLow,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                width = 32.dp,
                height = 4.dp,
                color = cs.outlineVariant.copy(alpha = 0.7f),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.image_restore_confirm_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.image_restore_confirm_message, formatSize(originalSize)),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { dismissAndThen(onDismiss) },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
                Button(
                    onClick = { dismissAndThen(onConfirm) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.image_restore_original))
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

internal fun normalizedCropRectOf(bounds: CropBounds, bitmapW: Int, bitmapH: Int): NormalizedCropRect {
    val w = bitmapW.coerceAtLeast(1).toFloat()
    val h = bitmapH.coerceAtLeast(1).toFloat()
    return NormalizedCropRect(
        left = (bounds.left / w).coerceIn(0f, 1f),
        top = (bounds.top / h).coerceIn(0f, 1f),
        right = (bounds.right / w).coerceIn(0f, 1f),
        bottom = (bounds.bottom / h).coerceIn(0f, 1f),
    )
}

internal fun pixelCropBoundsOf(norm: NormalizedCropRect, fullW: Int, fullH: Int): CropBounds {
    val w = fullW.coerceAtLeast(1)
    val h = fullH.coerceAtLeast(1)
    val left = (norm.left * w).roundToInt().coerceIn(0, w - 1)
    val top = (norm.top * h).roundToInt().coerceIn(0, h - 1)
    val right = (norm.right * w).roundToInt().coerceIn(left + 1, w)
    val bottom = (norm.bottom * h).roundToInt().coerceIn(top + 1, h)
    return CropBounds(left, top, right, bottom)
}

internal fun rectFromNormalized(
    norm: NormalizedCropRect,
    bitmapW: Int,
    bitmapH: Int,
    viewportW: Int,
    viewportH: Int,
    drawScale: Float,
    offset: Offset,
): Rect {
    val img = imageRect(viewportW, viewportH, bitmapW, bitmapH, drawScale, offset)
    return Rect(
        left = img.left + norm.left * img.width,
        top = img.top + norm.top * img.height,
        right = img.left + norm.right * img.width,
        bottom = img.top + norm.bottom * img.height,
    )
}

internal fun uniqueCopyFile(targetFile: File): File {
    val parent = targetFile.parentFile ?: error("No parent directory for ${targetFile.path}")
    val ext = targetFile.extension
    val stem = targetFile.nameWithoutExtension
    val suffix = if (ext.isNotEmpty()) ".$ext" else ""
    var candidate = File(parent, "${stem}_cropped$suffix")
    var index = 2
    while (candidate.exists()) {
        candidate = File(parent, "${stem}_cropped_$index$suffix")
        index++
    }
    return candidate
}

private fun isWritableLocalImage(context: Context, file: File): Boolean {
    if (!file.isFile || !file.canWrite()) return false
    if (file.parentFile?.canWrite() != true) return false
    if (ProtectedStoragePaths.isRestrictedAndroidPath(file.path)) return false
    val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
    val cacheCanonical = runCatching { context.cacheDir.canonicalPath }.getOrDefault(context.cacheDir.absolutePath)
    return !canonical.startsWith(cacheCanonical + File.separator) && canonical != cacheCanonical
}

private fun compressFormatFor(fileName: String): Pair<Bitmap.CompressFormat, Boolean> {
    return when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "png" -> Bitmap.CompressFormat.PNG to true
        "webp" -> {
            val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            fmt to true
        }
        else -> Bitmap.CompressFormat.JPEG to false
    }
}

private fun encodeCroppedFullRes(
    sourceFile: File,
    outputFile: File,
    formatReferenceName: String,
    norm: NormalizedCropRect,
    rotationDegrees: Float,
) {
    val loaded = ImageLoader.loadFullResolution(sourceFile.absolutePath)
        ?: error("Unable to decode ${sourceFile.absolutePath}")
    val oriented = if (rotationDegrees % 360f == 0f) {
        loaded
    } else {
        loaded.rotated(rotationDegrees).also { if (it !== loaded) loaded.recycle() }
    }
    val bounds = pixelCropBoundsOf(norm, oriented.width, oriented.height)
    val cropped = Bitmap.createBitmap(oriented, bounds.left, bounds.top, bounds.width, bounds.height)
    if (cropped !== oriented) oriented.recycle()

    val (compressFormat, supportsAlpha) = compressFormatFor(formatReferenceName)
    val toWrite = if (!supportsAlpha && cropped.hasAlpha()) {
        Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888).also { opaque ->
            AndroidCanvas(opaque).apply {
                drawColor(AndroidColor.WHITE)
                drawBitmap(cropped, 0f, 0f, null)
            }
            cropped.recycle()
        }
    } else {
        cropped
    }
    try {
        outputFile.parentFile?.mkdirs()
        outputFile.outputStream().use { output ->
            toWrite.compress(compressFormat, 95, output)
        }
    } finally {
        toWrite.recycle()
    }
}

private fun saveCropOverwrite(
    context: Context,
    sourceFile: File,
    targetFile: File,
    norm: NormalizedCropRect,
    rotationDegrees: Float,
): ImageCropResult.Overwritten {
    val dir = File(context.cacheDir, CROP_CACHE_DIR).apply { mkdirs() }
    val tempFile = File(dir, "crop_edit_${System.currentTimeMillis()}.tmp")
    try {
        encodeCroppedFullRes(sourceFile, tempFile, targetFile.name, norm, rotationDegrees)
        context.zibZipApp.imageEditHistory.commitOverwrite(
            targetFile = targetFile,
            editedTempFile = tempFile,
            cropRect = norm,
            rotationDegrees = rotationDegrees,
        )
    } finally {
        tempFile.delete()
    }
    ImageLoader.invalidate(targetFile.absolutePath)
    ThumbnailLoader.invalidate(targetFile.absolutePath)
    MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), null, null)
    return ImageCropResult.Overwritten(targetFile.absolutePath)
}

private fun saveCropAsCopy(
    context: Context,
    sourceFile: File,
    targetFile: File,
    canWriteSibling: Boolean,
    norm: NormalizedCropRect,
    rotationDegrees: Float,
): ImageCropResult.SavedCopy {
    val dest = if (canWriteSibling) {
        uniqueCopyFile(targetFile)
    } else {
        val dir = File(context.cacheDir, CROP_CACHE_DIR).apply { mkdirs() }
        val ext = targetFile.extension.ifBlank { "jpg" }
        File(dir, "crop_${System.currentTimeMillis()}.$ext")
    }
    encodeCroppedFullRes(sourceFile, dest, dest.name, norm, rotationDegrees)
    if (canWriteSibling) {
        MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), null, null)
    }
    return ImageCropResult.SavedCopy(dest.absolutePath, dest.name)
}
