package dev.neroices.zibzip.ui.image

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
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
import kotlin.math.min
import kotlin.math.roundToInt

data class ImageCropArgs(val path: String, val rotation: Float = 0f)

internal const val CROP_CACHE_DIR = "crop"

internal data class CropBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

internal fun coverScale(bitmapW: Int, bitmapH: Int, cropSide: Float): Float =
    maxOf(cropSide / bitmapW, cropSide / bitmapH)

internal fun clampOffset(
    offset: Offset,
    viewportW: Int,
    viewportH: Int,
    bitmapW: Int,
    bitmapH: Int,
    drawScale: Float,
    cropSide: Float,
): Offset {
    if (viewportW <= 0 || viewportH <= 0 || drawScale <= 0f) return Offset.Zero
    val halfW = bitmapW * drawScale / 2f
    val halfH = bitmapH * drawScale / 2f
    val cropLeft = (viewportW - cropSide) / 2f
    val cropRight = cropLeft + cropSide
    val cropTop = (viewportH - cropSide) / 2f
    val cropBottom = cropTop + cropSide
    val minX = cropRight - viewportW / 2f - halfW
    val maxX = cropLeft - viewportW / 2f + halfW
    val minY = cropBottom - viewportH / 2f - halfH
    val maxY = cropTop - viewportH / 2f + halfH
    return Offset(offset.x.coerceIn(minX, maxX), offset.y.coerceIn(minY, maxY))
}

internal fun cropBounds(
    bitmapW: Int,
    bitmapH: Int,
    viewportW: Int,
    viewportH: Int,
    cropSide: Float,
    drawScale: Float,
    offset: Offset,
): CropBounds {
    val leftScreen = (viewportW - cropSide) / 2f
    val topScreen = (viewportH - cropSide) / 2f
    val centerX = viewportW / 2f + offset.x
    val centerY = viewportH / 2f + offset.y
    val left = (leftScreen - centerX) / drawScale + bitmapW / 2f
    val top = (topScreen - centerY) / drawScale + bitmapH / 2f
    val side = cropSide / drawScale
    val l = left.roundToInt().coerceIn(0, bitmapW - 1)
    val t = top.roundToInt().coerceIn(0, bitmapH - 1)
    val r = (left + side).roundToInt().coerceIn(l + 1, bitmapW)
    val b = (top + side).roundToInt().coerceIn(t + 1, bitmapH)
    val square = min(r - l, b - t)
    return CropBounds(l, t, l + square, t + square)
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
    var bitmap by remember(path, rotation) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(path, rotation) { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember(path) { mutableFloatStateOf(1f) }
    var offset by remember(path) { mutableStateOf(Offset.Zero) }
    val cropSide = min(viewport.width, viewport.height) * 0.82f

    LaunchedEffect(path, rotation) {
        loading = true
        val software = ImageLoader.loadBitmap(path, 2560, 2560)?.copy(Bitmap.Config.ARGB_8888, false)
        bitmap = software?.let { if (rotation % 360f == 0f) it else it.rotated(rotation) }
        zoom = 1f
        offset = Offset.Zero
        loading = false
    }

    BackHandler(enabled = !saving) { onCancel() }

    val drawScale = bitmap?.let { coverScale(it.width, it.height, cropSide) * zoom } ?: 1f
    val clamped = bitmap?.let {
        clampOffset(offset, viewport.width, viewport.height, it.width, it.height, drawScale, cropSide)
    } ?: Offset.Zero

    val applyCrop: () -> Unit = {
        val source = bitmap
        if (source != null && cropSide > 0f) {
            val bounds = cropBounds(
                bitmapW = source.width,
                bitmapH = source.height,
                viewportW = viewport.width,
                viewportH = viewport.height,
                cropSide = cropSide,
                drawScale = drawScale,
                offset = clamped,
            )
            saving = true
            scope.launch {
                val output = withContext(Dispatchers.IO) {
                    runCatching { saveCrop(context.cacheDir, source, bounds) }.getOrNull()
                }
                saving = false
                if (output != null) onCropped(output.absolutePath)
                else context.zibZipApp.toast(cropFailedMessage)
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0A0A0C))) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { viewport = it }
                .pointerInput(bitmap?.width, bitmap?.height, cropSide) {
                    val source = bitmap ?: return@pointerInput
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        val nextZoom = (zoom * gestureZoom).coerceIn(1f, 6f)
                        val nextScale = coverScale(source.width, source.height, cropSide) * nextZoom
                        offset = clampOffset(
                            offset = offset + pan,
                            viewportW = viewport.width,
                            viewportH = viewport.height,
                            bitmapW = source.width,
                            bitmapH = source.height,
                            drawScale = nextScale,
                            cropSide = cropSide,
                        )
                        zoom = nextZoom
                    }
                },
        ) {
            val source = bitmap
            if (source != null && cropSide > 0f) {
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
            if (cropSide > 0f) {
                val left = (size.width - cropSide) / 2f
                val top = (size.height - cropSide) / 2f
                val dim = Color.Black.copy(alpha = 0.55f)
                drawRect(dim, topLeft = Offset.Zero, size = Size(size.width, top))
                drawRect(dim, topLeft = Offset(0f, top + cropSide), size = Size(size.width, size.height - top - cropSide))
                drawRect(dim, topLeft = Offset(0f, top), size = Size(left, cropSide))
                drawRect(dim, topLeft = Offset(left + cropSide, top), size = Size(size.width - left - cropSide, cropSide))
                drawRect(
                    color = Color.White,
                    topLeft = Offset(left, top),
                    size = Size(cropSide, cropSide),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }

        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White,
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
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
            TextButton(onClick = applyCrop, enabled = bitmap != null && !loading && !saving) {
                Text(stringResource(R.string.action_done), color = Color.White)
            }
        }
    }
}

private fun Bitmap.rotated(degrees: Float): Bitmap {
    val matrix = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

private fun saveCrop(cacheDir: File, source: Bitmap, bounds: CropBounds): File {
    val cropped = Bitmap.createBitmap(source, bounds.left, bounds.top, bounds.width, bounds.height)
    val maxSide = 1024
    val scaled = if (maxOf(cropped.width, cropped.height) > maxSide) {
        val ratio = maxSide.toFloat() / maxOf(cropped.width, cropped.height)
        Bitmap.createScaledBitmap(
            cropped,
            (cropped.width * ratio).roundToInt().coerceAtLeast(1),
            (cropped.height * ratio).roundToInt().coerceAtLeast(1),
            true,
        )
    } else {
        cropped
    }
    val dir = File(cacheDir, CROP_CACHE_DIR).apply { mkdirs() }
    val file = File(dir, "crop_${System.currentTimeMillis()}.jpg")
    val opaque = if (scaled.hasAlpha()) {
        Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888).also { copy ->
            AndroidCanvas(copy).apply {
                drawColor(AndroidColor.WHITE)
                drawBitmap(scaled, 0f, 0f, null)
            }
        }
    } else {
        scaled
    }
    file.outputStream().use { output ->
        opaque.compress(Bitmap.CompressFormat.JPEG, 92, output)
    }
    return file
}
